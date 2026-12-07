/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.Optional;
import java.util.OptionalInt;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuelle;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuellen;

/**
 * Erfasst den vollständigen Endstand einer Bindung als Aufträge: Spieleinstellungen, alle Runden und die Rangliste –
 * unabhängig davon, was die Hintergrundübertragung bereits erfasst hat. Grundlage jedes Abschlusses, denn abgeschlossen
 * würde sonst der zuletzt übertragene, womöglich veraltete Stand.
 * <p>
 * Die abgeleiteten Blätter (Rangliste) muss der Aufrufer vorher nachziehen. Der Online-Zustand nennt die online
 * vorhandenen Runden, damit dort überzählige gelöscht werden; ohne Netz geht es ohne ihn weiter (der Versand scheitert
 * dann ohnehin).
 */
final class PtmOnlineEndstandErfassung {

    private static final Logger logger = LogManager.getLogger(PtmOnlineEndstandErfassung.class);

    private PtmOnlineEndstandErfassung() {}

    static void erfasse(WorkingSpreadsheet ws, TurnierSystem turnierSystem, PtmOnlineVerbindung verbindung,
            AuftragsBestand bestand, TournamentSyncClient client) throws GenerateException, InterruptedException {
        String tournamentId = verbindung.tournamentId();
        PtmOnlineLiveSync.vergessen(bestand, tournamentId);
        PtmOnlineSpieleinstellungen.vergessen(bestand, tournamentId);
        PtmOnlineSpieleinstellungen.erfasse(bestand, tournamentId,
                PtmOnlineSpieleinstellungen.lese(ws, turnierSystem));
        Optional<LiveStandQuelle> quelle = LiveStandQuellen.fuer(ws, turnierSystem, verbindung.spieltagNr());
        if (quelle.isPresent()) {
            PtmOnlineLiveSync.erfasse(bestand, tournamentId, PtmOnlineLiveSync.lese(verbindung, quelle.get()),
                    rundenOnline(client, tournamentId));
        }
    }

    private static OptionalInt rundenOnline(TournamentSyncClient client, String tournamentId)
            throws InterruptedException {
        try {
            return OptionalInt.of(client.fetchSyncStand(tournamentId).hoechsteRundeOnline());
        } catch (IOException e) {
            logger.info("PTM-Online: Online-Zustand vor dem Abschluss nicht abrufbar", e);
            return OptionalInt.empty();
        }
    }
}
