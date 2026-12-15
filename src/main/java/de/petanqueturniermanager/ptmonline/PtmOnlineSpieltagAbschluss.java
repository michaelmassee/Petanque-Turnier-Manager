/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsArt;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.auftrag.versand.SyncAntwort;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandErgebnis;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;

/**
 * Supermêlée-Spieltagwechsel: Schließt das Online-Turnier eines gespielten Spieltags ab, bevor es getrennt wird. Ohne
 * Abschluss bliebe es online „läuft“ und wäre nach dem Trennen bis zur Abschluss-Automatik von PTM-Online wieder
 * bearbeitbar, obwohl kein Dokument mehr Änderungen übernimmt.
 * <p>
 * Der Abschluss ist still: keine Endrangliste, keine Benachrichtigung. Zuerst gehen die noch offenen Aufträge der
 * Bindung hinaus (Endstand-Sperre wie beim manuellen Abschluss), denn nach dem Trennen nimmt PTM-Online sie nicht mehr
 * an. Ein offener Abschluss aus „Turnier online abschließen“ geht dabei mit und wird nicht ersetzt. Abgeschlossen wird
 * nur ein laufendes Turnier; der Abschluss muss vor dem Trennen kommen, weil PTM-Online ihn danach als „nicht aus dem
 * Dokument durchgeführt“ ablehnt. Läuft synchron im SheetRunner des neuen Spieltags.
 */
final class PtmOnlineSpieltagAbschluss {

    private static final Logger logger = LogManager.getLogger(PtmOnlineSpieltagAbschluss.class);

    /** PTM-Online: Das Turnier wird nicht aus einem Dokument durchgeführt (nie gestartet oder schon getrennt). */
    private static final String CODE_NICHT_AUS_DOKUMENT = "not_desktop_execution";

    /** Was der Abschluss bewirkt hat. */
    enum Ergebnis {
        /** Online abgeschlossen, dort nicht mehr bearbeitbar. */
        ABGESCHLOSSEN,
        /** Nichts abzuschließen: nicht gestartet, schon abgeschlossen, nicht mehr gebunden oder gelöscht. */
        NICHT_NOETIG
    }

    private PtmOnlineSpieltagAbschluss() {}

    /**
     * @throws GenerateException wenn PTM-Online den Endstand oder den Abschluss ablehnt
     * @throws IOException       wenn PTM-Online nicht erreichbar ist
     */
    static Ergebnis abschliessen(WorkingSpreadsheet ws, int spieltag, PtmOnlineRegistrationMapping mapping,
            TournamentSyncClient client) throws GenerateException, IOException, InterruptedException {
        String tournamentId = mapping.getTournamentId()
                .orElseThrow(() -> new GenerateException(I18n.get("ptmonline.fehler.turnier_nicht_verbunden")));
        AuftragsBestand bestand = PtmOnlineAuftraege.bestand(ws, mapping, spieltag);

        PtmOnlineAuftraege.SynchronerVersand endstand = PtmOnlineAuftraege.sendeSynchron(bestand, mapping, client,
                false);
        if (!istGesendet(endstand.stopp())) {
            return Ergebnis.NICHT_NOETIG;
        }
        pruefeEndstand(endstand.anwendung());
        if (endstand.anwendung().abschluss().isPresent()) {
            logger.info("PTM-Online: offener Abschluss von Spieltag {} gesendet", spieltag);
            return Ergebnis.ABGESCHLOSSEN;
        }
        if (!client.fetchSyncStand(tournamentId).istRunning()) {
            logger.info("PTM-Online: Spieltag {} läuft online nicht, kein Abschluss", spieltag);
            return Ergebnis.NICHT_NOETIG;
        }

        PtmOnlineAuftraege.abschluss(bestand, tournamentId, false, false);
        PtmOnlineAuftraege.SynchronerVersand versand = PtmOnlineAuftraege.sendeSynchron(bestand, mapping, client,
                false);
        if (!istGesendet(versand.stopp())) {
            return Ergebnis.NICHT_NOETIG;
        }
        Ergebnis ergebnis = bewerteAbschluss(versand.anwendung().abgelehnt(AuftragsArt.ABSCHLUSS));
        logger.info("PTM-Online: Spieltag {} beim Spieltagwechsel: {}", spieltag, ergebnis);
        return ergebnis;
    }

    /**
     * @return ob alles gesendet wurde; {@code false}, wenn das Online-Turnier nicht mehr an dieses Dokument gebunden
     *         oder gelöscht ist – dann gibt es nichts abzuschließen, das Trennen erledigt den Rest lokal
     */
    private static boolean istGesendet(VersandStopp stopp) throws GenerateException, IOException {
        return switch (stopp) {
            case FERTIG -> true;
            case BINDUNG_ABGELOEST, TURNIER_GELOESCHT -> false;
            case DOKUMENT_GEFORKT -> throw new PtmOnlineDokumentGeforktException();
            case SCHLUESSEL_UNGUELTIG, KEIN_TURNIERZUGRIFF -> throw new IOException(
                    PtmOnlineZugriffsfehler.meldungFuer(stopp));
            case NETZ, SERVERFEHLER -> throw new IOException(
                    I18n.get("ptmonline.fehler.abschluss_nicht_gesendet", stopp));
        };
    }

    /** Ein abgelehnter Endstand verhindert den Abschluss: Online stünde sonst ein veralteter Stand. */
    private static void pruefeEndstand(PtmOnlineAuftraege.Anwendung anwendung) throws GenerateException {
        Optional<VersandErgebnis> abgelehnt = anwendung.abgelehnteAuftraege().stream()
                .filter(ergebnis -> PtmOnlineAuftraege.ENDSTAND.contains(ergebnis.auftrag().art())).findFirst();
        if (abgelehnt.isPresent()) {
            SyncAntwort antwort = abgelehnt.get().antwort();
            throw new GenerateException(I18n.get("ptmonline.fehler.abschluss.endstand",
                    abgelehnt.get().auftrag().art().anzeige(), fehlertext(antwort)));
        }
    }

    private static Ergebnis bewerteAbschluss(Optional<VersandErgebnis> ablehnung) throws GenerateException {
        if (ablehnung.isEmpty()) {
            return Ergebnis.ABGESCHLOSSEN;
        }
        SyncAntwort antwort = ablehnung.get().antwort();
        if (antwort.code().filter(CODE_NICHT_AUS_DOKUMENT::equals).isPresent()) {
            return Ergebnis.NICHT_NOETIG;
        }
        throw new GenerateException(I18n.get("ptmonline.fehler.abschluss", fehlertext(antwort)));
    }

    private static String fehlertext(SyncAntwort antwort) {
        return antwort.fehlertext().orElse("HTTP " + antwort.status());
    }
}
