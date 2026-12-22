/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.ptmonline.RegistrationImportTask.AbgleichErgebnis;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungenDto;
import de.petanqueturniermanager.ptmonline.status.Bedeutung;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;
import de.petanqueturniermanager.spielerdb.MeleeAnmeldungZiel;

/**
 * Abgleich der Meldungen mit PTM-Online. Die Meldeliste wird nach dem Import synchron im selben Runner aktualisiert, da
 * parallel kein zweiter Runner starten kann.
 * <ul>
 * <li>Manuell (Menü): normaler {@link SheetRunner} mit Statuszeilen in der ProcessBox, Abbruch über den Stop-Knopf,
 * eigenem Blattschutz-Scope, Zusammenfassung und Rückfragen.</li>
 * <li>Automatisch vor dem Turnierstart (E-40, {@link #automatisch}): läuft still im Lauf des Hintergrunds
 * ({@link PtmOnlineAnmeldungsUebernahme}) – ohne ProcessBox, Dialoge und Rückfragen. Hinweise stehen in Sidebar und
 * Protokoll, Konflikte wie beim manuellen Abgleich in der Konfliktliste.</li>
 * </ul>
 */
public final class PtmOnlineAbgleichSheetRunner extends SheetRunner implements PtmOnlineLiveAusloeser {

    /** Wer den Abgleich ausgelöst hat. */
    private enum Anlass {
        MANUELL, AUTOMATISCH
    }

    private static final int HOECHSTENS_UNVOLLSTAENDIGE_NAMEN = 15;

    private final Anlass anlass;
    private final @Nullable Integer spieltagNr;
    private final LibreOfficePtmOnlineSpeicher.Zugangsdaten config;
    private final PtmOnlineRegistrationMapping mapping;
    private final String tournamentId;
    private final MeldelisteZiel ziel;
    private volatile boolean abrufGescheitert;

    public PtmOnlineAbgleichSheetRunner(WorkingSpreadsheet ws, TurnierSystem turnierSystem,
            @Nullable Integer spieltagNr, LibreOfficePtmOnlineSpeicher.Zugangsdaten config,
            PtmOnlineRegistrationMapping mapping, String tournamentId, MeldelisteZiel ziel) {
        this(Anlass.MANUELL, ws, turnierSystem, spieltagNr, config, mapping, tournamentId, ziel);
    }

    private PtmOnlineAbgleichSheetRunner(Anlass anlass, WorkingSpreadsheet ws, TurnierSystem turnierSystem,
            @Nullable Integer spieltagNr, LibreOfficePtmOnlineSpeicher.Zugangsdaten config,
            PtmOnlineRegistrationMapping mapping, String tournamentId, MeldelisteZiel ziel) {
        super(ws, turnierSystem, "PTM-Online");
        this.anlass = anlass;
        this.spieltagNr = spieltagNr;
        this.config = config;
        this.mapping = mapping;
        this.tournamentId = tournamentId;
        this.ziel = ziel;
    }

    /**
     * Stiller Abgleich vor dem Turnierstart (E-40); läuft nur über {@link #fuehreInLaufendemRunnerAus()} im Lauf des
     * Hintergrunds.
     */
    static PtmOnlineAbgleichSheetRunner automatisch(WorkingSpreadsheet ws, PtmOnlineVerbindung verbindung,
            TurnierSystem turnierSystem) {
        return new PtmOnlineAbgleichSheetRunner(Anlass.AUTOMATISCH, ws, turnierSystem, verbindung.spieltagNr(),
                verbindung.config(), verbindung.mapping(), verbindung.tournamentId(), verbindung.ziel());
    }

    @Override
    protected IKonfigurationSheet getKonfigurationSheet() {
        return null;
    }

    @Override
    protected void doRun() throws GenerateException {
        if (anlass == Anlass.AUTOMATISCH) {
            gleicheAutomatischAb();
            return;
        }
        processBox().info(I18n.get("ptmonline.fortschritt.abgleich_start"));
        // Manueller Abgleich überträgt Live-Stand und Spieleinstellungen komplett neu, auch wenn sie unverändert
        // scheinen.
        XSpreadsheetDocument xDoc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
        PtmOnlineLiveSync.vergessen(xDoc, tournamentId);
        PtmOnlineSpieleinstellungen.vergessen(xDoc, tournamentId);
        if (ziel instanceof MeleeAnmeldungZiel) {
            // Mêlée-Anmeldung-Sheet anlegen, falls es fehlt – sonst hätten Online-Anmeldungen kein Ziel.
            zielAktualisieren();
        }
        String oid = PtmOnlineAktivitaeten.oid(xDoc);
        PtmOnlineAktivitaeten.begonnen(oid, I18n.get("sidebar.ptmonline.aktivitaet.abgleich"));
        AbgleichErgebnis ergebnis;
        try {
            ergebnis = gleicheAbMitDokumentstand();
        } catch (GenerateException e) {
            if (!SheetRunner.istAbbruch(e)) {
                PtmOnlineAktivitaeten.fehlgeschlagen(oid, I18n.get("sidebar.ptmonline.abgleich_fehlgeschlagen"));
            }
            throw e;
        } finally {
            PtmOnlineAktivitaeten.beendet(oid);
        }
        PtmOnlineAktivitaeten.uebertragen(oid, I18n.get("sidebar.ptmonline.abgleich_abgeschlossen"),
                Bedeutung.NENNENSWERT);
        zeigeErgebnis(ergebnis);
        if (ergebnis.schliessenAnbieten()) {
            bieteAnmeldungSchliessenAn();
        }
    }

    private AbgleichErgebnis gleicheAbMitDokumentstand() throws GenerateException {
        try {
            return gleicheAb();
        } catch (PtmOnlineDokumentGeforktException e) {
            getLogger().warn("PTM-Online: Abgleich angehalten, PTM-Online kennt neuere Aufträge dieses Dokuments", e);
            if (!PtmOnlineDokumentstand.frageUebernahme(getxContext())) {
                throw e;
            }
            uebernehmeDokumentstand();
            return gleicheAb();
        }
    }

    /**
     * Stiller Abgleich: Ohne Netz oder bei einem Fork bleibt alles, wie es ist – der Hintergrund versucht es erneut bzw.
     * hält den Versand an, die Sidebar zeigt den Zustand. Dialoge gibt es hier nie.
     */
    private void gleicheAutomatischAb() throws GenerateException {
        if (ziel instanceof MeleeAnmeldungZiel) {
            zielAktualisieren();
        }
        String oid = PtmOnlineAktivitaeten.oid(getWorkingSpreadsheet().getWorkingSpreadsheetDocument());
        PtmOnlineAktivitaeten.begonnen(oid, I18n.get("sidebar.ptmonline.aktivitaet.abgleich"));
        try {
            AbgleichErgebnis ergebnis = RegistrationImportTask.fuehreAbgleichDurch(config, mapping, bestand(),
                    tournamentId, ziel, this::zielAktualisieren, new ProtokollFortschritt(), this::ergebnismeldungen,
                    this::checkinAbgleichen);
            PtmOnlineAktivitaeten.erreicht(oid, Kanal.ABRUF);
            meldeAutomatischesErgebnis(oid, ergebnis);
        } catch (PtmOnlineDokumentGeforktException e) {
            getLogger().warn("PTM-Online: automatischer Abgleich angehalten, PTM-Online kennt neuere Aufträge", e);
            PtmOnlineAktivitaeten.angehalten(oid, new Halt(I18n.get("sidebar.ptmonline.halt.dokument_geforkt")));
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: automatischer Abgleich unterbrochen", e);
            throw verarbeitungAbgebrochen();
        } catch (IOException e) {
            Optional<PtmOnlineZugriffsfehler> zugriffsfehler = PtmOnlineZugriffsfehler.aus(e);
            if (zugriffsfehler.isPresent()) {
                // Kein erneuter Versuch: der Hintergrund hält an und meldet den Grund einmal.
                getLogger().debug("PTM-Online: automatischer Abgleich – Zugriff verweigert", e);
                PtmOnlineLiveBeobachter.zugriffVerweigert(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                        zugriffsfehler.get(), tournamentId, e.getMessage());
                return;
            }
            getLogger().info("PTM-Online: Online-Änderungen der Anmeldungen nicht abrufbar, neuer Versuch später", e);
            abrufGescheitert = true;
            PtmOnlineAktivitaeten.gestoert(oid, Kanal.ABRUF, PtmOnlineFehlerText.fuer(e), null, 0);
        } finally {
            PtmOnlineAktivitaeten.beendet(oid);
        }
    }

    /**
     * Sidebar statt Dialog: offene Fälle mit Verweis auf die Konfliktliste, sonst ob die Meldeliste geändert wurde.
     * Alle Hinweise stehen im Protokoll.
     */
    private void meldeAutomatischesErgebnis(String oid, AbgleichErgebnis ergebnis) {
        ergebnis.hinweise().forEach(hinweis -> getLogger().info("PTM-Online: automatischer Abgleich – {}", hinweis));
        if (!ergebnis.offeneFaelle().isEmpty()) {
            PtmOnlineAktivitaeten.erledigt(oid, I18n.get("ptmonline.hinweis.konfliktliste",
                    ergebnis.offeneFaelle().size(), SheetNamen.ptmOnlineKonflikte()), Bedeutung.NENNENSWERT);
        } else if (ergebnis.meldelisteGeaendert()) {
            PtmOnlineAktivitaeten.erledigt(oid, I18n.get("sidebar.ptmonline.online_aenderungen_uebernommen"),
                    Bedeutung.NENNENSWERT);
        }
    }

    /** Ob der letzte automatische Abgleich PTM-Online nicht erreicht hat; der Hintergrund versucht es dann erneut. */
    boolean isAbrufGescheitert() {
        return abrufGescheitert;
    }

    private AbgleichErgebnis gleicheAb() throws GenerateException {
        try {
            return RegistrationImportTask.fuehreAbgleichDurch(config, mapping, bestand(), tournamentId, ziel,
                    this::zielAktualisieren, new ProcessBoxFortschritt(), this::ergebnismeldungen, this::checkinAbgleichen);
        } catch (InterruptedException e) {
            // Stop-Knopf unterbricht den Thread, auch mitten in einem HTTP-Aufruf. Die Unterbrechung ist
            // damit vollständig als Abbruch behandelt; das Flag bleibt bewusst verbraucht, damit die
            // UNO-Aufräumaufrufe des SheetRunners nicht auf einem unterbrochenen Thread laufen.
            getLogger().debug("PTM-Online: Abgleich während eines Serveraufrufs abgebrochen", e);
            throw verarbeitungAbgebrochen();
        } catch (IOException e) {
            getLogger().error("PTM-Online: Abgleich der Meldungen fehlgeschlagen", e);
            throw new GenerateException(PtmOnlineFehlerText.fuer(e));
        }
    }

    /**
     * Der Stand dieses Dokuments gilt: Server-Zähler übernehmen, damit der wiederholte Abgleich durchgeht; der
     * Hintergrund überträgt danach Runden, Rangliste und Einstellungen vollständig.
     */
    private void uebernehmeDokumentstand() throws GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = PtmOnlineVerbindung.ermitteln(getWorkingSpreadsheet(),
                getTurnierSystem());
        if (verbindung.isEmpty()) {
            throw new GenerateException(I18n.get("ptmonline.fehler.dokumentbindung_unvollstaendig"));
        }
        try {
            PtmOnlineDokumentstand.uebernehme(bestand(), verbindung.get().gebundenerClient(), tournamentId);
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Übernahme des Dokumentstands abgebrochen", e);
            throw verarbeitungAbgebrochen();
        } catch (IOException e) {
            getLogger().error("PTM-Online: Zählerstand für die Übernahme nicht abrufbar", e);
            throw new GenerateException(PtmOnlineFehlerText.fuer(e));
        }
        PtmOnlineLiveBeobachter.bindungErneuert(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                tournamentId);
    }

    private AuftragsBestand bestand() throws GenerateException {
        return PtmOnlineAuftraege.bestand(getWorkingSpreadsheet(), mapping, spieltagNr);
    }

    /**
     * Vorbeugung vor dem Check-in (KP-05): Auf Wunsch schließt PTM die Online-Anmeldung, damit bis zum Rundenstart
     * keine Anmeldungen mehr eingehen. Ohne Netz bleibt der Auftrag gespeichert und wird nachgeholt.
     */
    private void bieteAnmeldungSchliessenAn() throws GenerateException {
        MessageBoxResult antwort = MessageBox.from(getxContext(), MessageBoxTypeEnum.QUESTION_YES_NO)
                .caption(I18n.get("ptmonline.frage.anmeldung_schliessen.titel"))
                .message(I18n.get("ptmonline.frage.anmeldung_schliessen")).show();
        if (antwort != MessageBoxResult.YES) {
            return;
        }
        try {
            if (RegistrationImportTask.schliesseOnlineAnmeldung(config, mapping, bestand(), tournamentId)) {
                processBox().info(I18n.get("ptmonline.erfolg.anmeldung_geschlossen"));
            } else {
                processBox().fehler(I18n.get("ptmonline.hinweis.anmeldung_schliessen_abgelehnt"));
            }
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Schließen der Online-Anmeldung abgebrochen", e);
            throw verarbeitungAbgebrochen();
        } catch (IOException e) {
            getLogger().warn("PTM-Online: Online-Anmeldung nicht geschlossen, Auftrag wird nachgeholt", e);
            processBox().fehler(I18n.get("ptmonline.hinweis.anmeldung_schliessen_nachgeholt", PtmOnlineFehlerText.fuer(e)));
        }
    }

    /**
     * Holt die offenen Ergebnismeldungen von Spielern und wendet eingetragene Entscheidungen an (E-27). Ist PTM-Online
     * nicht erreichbar oder kennt die Meldungen noch nicht, läuft der Abgleich ohne sie weiter.
     */
    private List<KonfliktFall> ergebnismeldungen(KonfliktSammlung sammlung, AuftragsBestand bestand)
            throws InterruptedException, GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = PtmOnlineVerbindung.ermitteln(getWorkingSpreadsheet(),
                getTurnierSystem());
        if (verbindung.isEmpty()) {
            return List.of();
        }
        ErgebnismeldungenDto abruf;
        try {
            abruf = new TournamentSyncClient(config.baseUrl(), config.apiKey()).fetchErgebnismeldungen(tournamentId);
        } catch (IOException e) {
            getLogger().warn("PTM-Online: Ergebnismeldungen nicht abrufbar, Abgleich ohne sie", e);
            return List.of();
        }
        PtmOnlineLiveBeobachter.ergebnismeldungenAbgeholt(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                tournamentId, abruf);
        return PtmOnlineErgebnismeldungen.verarbeite(getWorkingSpreadsheet(), getTurnierSystem(), verbindung.get(),
                bestand, abruf.reports(), sammlung::entscheidung,
                PtmOnlineErgebnismeldungen.direktEintragen(getWorkingSpreadsheet()), () -> {
                    // Der Abgleich läuft bereits im Blattschutz-Scope des SheetRunners.
                });
    }

    /**
     * Setzt Online-Teilnahme und Teamnummer auf den Check-in-Stand des Dokuments (E-28) und meldet diesen Stand der
     * Check-in-Erkennung des Hintergrunds als bekannt, damit sie ihn nicht erneut sendet.
     */
    private boolean checkinAbgleichen(Map<String, OnlineMeldungsStand> onlineStandProOnlineId, AuftragsBestand bestand)
            throws GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = PtmOnlineVerbindung.ermitteln(getWorkingSpreadsheet(),
                getTurnierSystem());
        if (verbindung.isEmpty()) {
            return false;
        }
        List<PtmOnlineStatusAuftrag.Eintrag> lokal = PtmOnlineCheckin.leseStand(verbindung.get());
        Map<String, String> onlineIds = mapping.getOnlineIdsProUuid();
        List<PtmOnlineStatusAuftrag.Eintrag> abweichend = PtmOnlineCheckin.abweichendVonOnline(lokal, onlineIds,
                onlineStandProOnlineId);
        boolean erfasst = PtmOnlineAuftraege.teilnahme(bestand, tournamentId, abweichend, onlineIds,
                mapping.getExecutionRevisionenProUuid()).isPresent();
        if (erfasst) {
            getLogger().info("PTM-Online: Abgleich setzt {} abweichende Check-ins online auf den Stand des Dokuments",
                    abweichend.size());
        }
        PtmOnlineLiveBeobachter.teilnahmeErfasst(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), mapping,
                new PtmOnlineStatusAuftrag(tournamentId, lokal), onlineIds);
        return erfasst;
    }

    private void zielAktualisieren() throws GenerateException {
        MeldelisteZielFactory.aktualisiereZielSynchron(getWorkingSpreadsheet(), getTurnierSystem(), ziel);
    }

    private void zeigeErgebnis(AbgleichErgebnis ergebnis) {
        String zusammenfassung = I18n.get("ptmonline.erfolg.anmeldungen_abgeglichen",
                ergebnis.importErgebnis().importiert(), ergebnis.onlineAngelegt());
        processBox().info(zusammenfassung);
        List<String> hinweise = new ArrayList<>(ergebnis.hinweise());
        List<NamensPruefung.Befund> unvollstaendig = NamensPruefung.pruefe(ziel);
        if (!unvollstaendig.isEmpty()) {
            hinweise.add(I18n.get("ptmonline.namen.nicht_uebertragen",
                    NamensPruefung.liste(unvollstaendig, HOECHSTENS_UNVOLLSTAENDIGE_NAMEN, "\n")));
        }
        if (hinweise.isEmpty()) {
            return;
        }
        hinweise.forEach(hinweis -> processBox().fehler(hinweis));
        List<String> absaetze = new ArrayList<>();
        absaetze.add(zusammenfassung);
        absaetze.addAll(hinweise);
        MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_OK)
                .caption(I18n.get("ptmonline.menu.toplevel"))
                .message(String.join("\n\n", absaetze))
                .show();
    }

    /** Stiller Abgleich: Statuszeilen nur ins Protokoll; abgebrochen wird über die Unterbrechung des Threads. */
    private final class ProtokollFortschritt implements AbgleichFortschritt {

        @Override
        public void status(String text) {
            getLogger().debug("PTM-Online: {}", text);
        }

        @Override
        public void pruefeAbbruch() throws GenerateException {
            if (Thread.interrupted()) {
                throw verarbeitungAbgebrochen();
            }
        }
    }

    /** Statuszeilen in die ProcessBox, Abbruchpunkte über den SheetRunner-Stop-Knopf. */
    private final class ProcessBoxFortschritt implements AbgleichFortschritt {

        @Override
        public void status(String text) {
            processBox().info(text);
        }

        @Override
        public void pruefeAbbruch() throws GenerateException {
            if (Thread.interrupted()) {
                throw verarbeitungAbgebrochen();
            }
        }
    }
}
