/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.sheetsync.NachziehModus;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachzieher;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;

/**
 * Supermelee: jeder Spieltag ist online ein eigenes Turnier. Mit einem neuen Spieltag werden die bisherigen Spieltage
 * online abgeschlossen ({@link PtmOnlineSpieltagAbschluss}) und getrennt, ihre Verbindungen archiviert; der neue
 * Spieltag muss mit einem neuen Online-Turnier verbunden werden. Scheitert Abschluss oder Trennen online (z.&nbsp;B. kein
 * Netz), wird trotzdem lokal archiviert und gewarnt – PTM-Online blockiert den Turnierbetrieb nie.
 * <p>
 * Zweistufig, beides synchron im SheetRunner des neuen Spieltags: {@link #erfasseEndstaende} erfasst den vollständigen
 * Endstand, solange der bisherige Spieltag noch aktiv ist (seine Rangliste lässt sich nur dann nachziehen);
 * {@link #trenneVorherigeSpieltage} sendet ihn nach dem Wechsel, schließt ab und trennt. Ohne die Erfassung stünde
 * online der Stand der letzten Hintergrundübertragung – ein Wechsel direkt nach dem letzten Ergebnis schlösse dann mit
 * veraltetem Endstand ab.
 */
public final class PtmOnlineSpieltagWechsel {

    private static final Logger logger = LogManager.getLogger(PtmOnlineSpieltagWechsel.class);

    private PtmOnlineSpieltagWechsel() {}

    /** Was das Abschließen eines Spieltags ergeben hat. */
    private record Abschluss(boolean erfolgt, Optional<String> warnung) {

        private static final Abschluss NICHT_ERFOLGT = new Abschluss(false, Optional.empty());
    }

    /**
     * Ergebnis der Endstand-Erfassung.
     *
     * @param fehler je Spieltag, dessen Endstand nicht erfasst werden konnte, der Grund; er wird dann nicht
     *               abgeschlossen, sonst stünde online ein veralteter Endstand
     */
    public record Endstaende(Map<Integer, String> fehler) {

        static final Endstaende KEINE = new Endstaende(Map.of());

        public Endstaende {
            fehler = Map.copyOf(fehler);
        }
    }

    /**
     * Erfasst den vollständigen Endstand aller noch verbundenen Spieltage vor {@code neuerSpieltag}. Muss vor dem
     * Wechsel laufen, solange der bisherige Spieltag noch aktiv ist.
     */
    public static Endstaende erfasseEndstaende(WorkingSpreadsheet ws, int neuerSpieltag) throws GenerateException {
        if (!de.petanqueturniermanager.comp.PtmOnlineAktivierung.istAktiv()) {
            return Endstaende.KEINE;
        }
        return erfasseEndstaende(ws, neuerSpieltag, new LibreOfficePtmOnlineSpeicher(ws.getxContext()).laden());
    }

    static Endstaende erfasseEndstaende(WorkingSpreadsheet ws, int neuerSpieltag,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config) throws GenerateException {
        Map<Integer, PtmOnlineVerbindung> verbindungen = new LinkedHashMap<>();
        for (int spieltag = 1; spieltag < neuerSpieltag; spieltag++) {
            Optional<PtmOnlineVerbindung> verbindung = PtmOnlineVerbindung.fuerSpieltag(ws, TurnierSystem.SUPERMELEE,
                    spieltag, () -> config);
            if (verbindung.isPresent()) {
                verbindungen.put(spieltag, verbindung.get());
            }
        }
        if (verbindungen.isEmpty()) {
            return Endstaende.KEINE;
        }
        Map<Integer, String> fehler = new LinkedHashMap<>();
        try {
            SheetSyncNachzieher.get().zieheNach(ws, NachziehModus.NUR_VORHANDENE);
        } catch (GenerateException e) {
            logger.warn("PTM-Online: Rangliste vor dem Spieltagwechsel nicht nachgezogen", e);
            verbindungen.keySet().forEach(spieltag -> fehler.put(spieltag, e.getMessage()));
            return new Endstaende(fehler);
        }
        verbindungen.forEach((spieltag, verbindung) -> erfasseEndstand(ws, spieltag, verbindung)
                .ifPresent(grund -> fehler.put(spieltag, grund)));
        return new Endstaende(fehler);
    }

    /** @return Grund, wenn der Endstand nicht erfasst werden konnte */
    private static Optional<String> erfasseEndstand(WorkingSpreadsheet ws, int spieltag,
            PtmOnlineVerbindung verbindung) {
        try {
            AuftragsBestand bestand = PtmOnlineAuftraege.bestand(ws, verbindung.mapping(), spieltag);
            PtmOnlineEndstandErfassung.erfasse(ws, TurnierSystem.SUPERMELEE, verbindung, bestand,
                    verbindung.gebundenerClient());
            return Optional.empty();
        } catch (GenerateException e) {
            logger.warn("PTM-Online: Endstand von Spieltag {} nicht erfasst", spieltag, e);
            return Optional.of(e.getMessage());
        } catch (InterruptedException e) {
            logger.warn("PTM-Online: Erfassen des Endstands von Spieltag {} abgebrochen", spieltag, e);
            return Optional.of(I18n.get("msg.text.verarbeitung.abgebrochen"));
        }
    }

    /**
     * Sendet die erfassten Endstände, schließt alle noch verbundenen Spieltage vor {@code neuerSpieltag} online ab,
     * trennt sie und weist auf das Neu-Verbinden hin.
     */
    public static void trenneVorherigeSpieltage(WorkingSpreadsheet ws, int neuerSpieltag, Endstaende endstaende)
            throws GenerateException {
        if (!de.petanqueturniermanager.comp.PtmOnlineAktivierung.istAktiv()) return;
        trenneVorherigeSpieltage(ws, neuerSpieltag, new LibreOfficePtmOnlineSpeicher(ws.getxContext()).laden(),
                endstaende);
    }

    static void trenneVorherigeSpieltage(WorkingSpreadsheet ws, int neuerSpieltag,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, Endstaende endstaende) throws GenerateException {
        List<Integer> getrennt = new ArrayList<>();
        List<Integer> abgeschlossen = new ArrayList<>();
        List<String> warnungen = new ArrayList<>();
        for (int spieltag = 1; spieltag < neuerSpieltag; spieltag++) {
            PtmOnlineRegistrationMapping mapping = new PtmOnlineRegistrationMapping(ws, TurnierSystem.SUPERMELEE,
                    spieltag);
            if (mapping.getTournamentId().isEmpty()) {
                continue;
            }
            String erfassungsFehler = endstaende.fehler().get(spieltag);
            Abschluss abschluss = erfassungsFehler == null ? onlineAbschliessen(ws, config, mapping, spieltag)
                    : abschlussFehlgeschlagen(spieltag, erfassungsFehler);
            if (abschluss.erfolgt()) {
                abgeschlossen.add(spieltag);
            }
            abschluss.warnung().ifPresent(warnungen::add);
            onlineTrennen(ws, config, mapping, spieltag).ifPresent(warnungen::add);
            mapping.archivieren();
            getrennt.add(spieltag);
        }
        if (!getrennt.isEmpty()) {
            entferneOnlineIds(ws);
            zeigeHinweis(ws, getrennt, abgeschlossen, neuerSpieltag, warnungen);
        }
    }

    /**
     * Die Nr-Zellen tragen nur die Online-ID des aktuellen Spieltags; die der archivierten Spieltage braucht niemand
     * mehr. Der neue Spieltag schreibt beim Abgleich seine eigenen.
     */
    private static void entferneOnlineIds(WorkingSpreadsheet ws) throws GenerateException {
        Optional<MeldelisteZiel> ziel = MeldelisteZielFactory.fuerPtmOnline(ws);
        if (ziel.isEmpty()) {
            return;
        }
        Map<String, Optional<String>> ohneId = new LinkedHashMap<>();
        ziel.get().leseOnlineIdsProUuid().keySet().forEach(uuid -> ohneId.put(uuid, Optional.empty()));
        try {
            ziel.get().setzeOnlineIds(ohneId);
        } catch (MeldelisteZiel.MeldelisteSchreibException e) {
            logger.error("PTM-Online: Online-IDs der getrennten Spieltage nicht entfernt", e);
            throw new GenerateException(e.getMessage());
        }
    }

    /**
     * Ohne Zugang oder vollständige Dokumentbindung wird nicht abgeschlossen; davor warnt bereits das Trennen.
     */
    private static Abschluss onlineAbschliessen(WorkingSpreadsheet ws,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, PtmOnlineRegistrationMapping mapping, int spieltag) {
        if (!config.isConfigured()) {
            return Abschluss.NICHT_ERFOLGT;
        }
        try {
            Optional<String> documentId = mapping.getSyncDocumentId();
            Optional<String> leaseToken = mapping.getLeaseToken();
            if (documentId.isEmpty() || leaseToken.isEmpty()) {
                return Abschluss.NICHT_ERFOLGT;
            }
            TournamentSyncClient client = new TournamentSyncClient(config.baseUrl(), config.apiKey(),
                    documentId.get(), leaseToken.get());
            PtmOnlineSpieltagAbschluss.Ergebnis ergebnis = PtmOnlineSpieltagAbschluss.abschliessen(ws, spieltag,
                    mapping, client);
            return new Abschluss(ergebnis == PtmOnlineSpieltagAbschluss.Ergebnis.ABGESCHLOSSEN, Optional.empty());
        } catch (GenerateException e) {
            logger.warn("PTM-Online: Spieltag {} online nicht abgeschlossen", spieltag, e);
            return abschlussFehlgeschlagen(spieltag, e.getMessage());
        } catch (IOException e) {
            logger.warn("PTM-Online: Spieltag {} online nicht abgeschlossen", spieltag, e);
            return abschlussFehlgeschlagen(spieltag, PtmOnlineFehlerText.fuer(e));
        } catch (InterruptedException e) {
            // Abbruch nur des Server-Aufrufs: der neue Spieltag steht bereits, getrennt und archiviert wird trotzdem.
            logger.warn("PTM-Online: Abschluss von Spieltag {} abgebrochen", spieltag, e);
            return abschlussFehlgeschlagen(spieltag, I18n.get("msg.text.verarbeitung.abgebrochen"));
        }
    }

    private static Abschluss abschlussFehlgeschlagen(int spieltag, String grund) {
        return new Abschluss(false,
                Optional.of(I18n.get("ptmonline.spieltag.abschliessen.fehlgeschlagen", spieltag, grund)));
    }

    /** @return Warnung, wenn das Online-Turnier nicht getrennt werden konnte */
    private static Optional<String> onlineTrennen(WorkingSpreadsheet ws,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, PtmOnlineRegistrationMapping mapping, int spieltag) {
        if (!config.isConfigured()) {
            return Optional.of(I18n.get("ptmonline.spieltag.trennen.fehlgeschlagen", spieltag,
                    I18n.get("ptmonline.fehler.nicht_konfiguriert")));
        }
        try {
            return PtmOnlineTrennung.online(ws, spieltag, config, mapping)
                    .map(fehler -> I18n.get("ptmonline.spieltag.trennen.fehlgeschlagen", spieltag, fehler.grund()));
        } catch (GenerateException e) {
            logger.warn("PTM-Online: Spieltag {} online nicht getrennt", spieltag, e);
            return Optional.of(I18n.get("ptmonline.spieltag.trennen.fehlgeschlagen", spieltag, e.getMessage()));
        } catch (IOException e) {
            logger.warn("PTM-Online: Spieltag {} online nicht getrennt", spieltag, e);
            return Optional.of(I18n.get("ptmonline.spieltag.trennen.fehlgeschlagen", spieltag,
                    PtmOnlineFehlerText.fuer(e)));
        } catch (InterruptedException e) {
            // Abbruch nur des Server-Aufrufs: der neue Spieltag steht bereits, lokal wird trotzdem archiviert.
            logger.warn("PTM-Online: Trennen von Spieltag {} abgebrochen", spieltag, e);
            return Optional.of(I18n.get("ptmonline.spieltag.trennen.fehlgeschlagen", spieltag,
                    I18n.get("msg.text.verarbeitung.abgebrochen")));
        }
    }

    private static void zeigeHinweis(WorkingSpreadsheet ws, List<Integer> getrennt, List<Integer> abgeschlossen,
            int neuerSpieltag, List<String> warnungen) {
        List<String> absaetze = new ArrayList<>();
        absaetze.add(I18n.get("ptmonline.spieltag.getrennt", aufzaehlung(getrennt), neuerSpieltag));
        if (!abgeschlossen.isEmpty()) {
            absaetze.add(I18n.get("ptmonline.spieltag.abgeschlossen", aufzaehlung(abgeschlossen)));
        }
        absaetze.addAll(warnungen);
        MessageBox.from(ws.getxContext(), warnungen.isEmpty() ? MessageBoxTypeEnum.INFO_OK : MessageBoxTypeEnum.WARN_OK)
                .caption(I18n.get("ptmonline.menu.toplevel"))
                .message(String.join("\n\n", absaetze))
                .show();
    }

    private static String aufzaehlung(List<Integer> spieltage) {
        return String.join(", ", spieltage.stream().map(String::valueOf).toList());
    }
}
