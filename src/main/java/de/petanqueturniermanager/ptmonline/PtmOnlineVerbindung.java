/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.onlinesync.SpieltagKontext;
import de.petanqueturniermanager.onlinesync.speicher.PtmOnlineSyncSpeicher;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;

/**
 * Verbindung eines Turnierdokuments (bzw. bei Supermelee des aktiven Spieltags) mit einem PTM-Online-Turnier –
 * gemeinsame Grundlage für den Status-Abgleich beim Rundenstart und die Live-Übertragung.
 *
 * @param ziel       Sync-Ziel mit den lokalen PTM-Online-IDs (Meldeliste bzw. Mêlée-Anmeldung)
 * @param meldeliste Team-Meldeliste der Spielrunden; ohne Mêlée identisch mit {@code ziel}
 * @param spieltagNr Spieltag der Verbindung (nur Supermelee), sonst {@code null}
 */
record PtmOnlineVerbindung(LibreOfficePtmOnlineSpeicher.Zugangsdaten config, MeldelisteZiel ziel,
        MeldelisteZiel meldeliste, PtmOnlineRegistrationMapping mapping, String tournamentId,
        @Nullable Integer spieltagNr) {

    /** Rein lokale Vorprüfung: ohne Verbindung weder Zugangsdaten lesen noch einen Hintergrund-Runner starten. */
    static boolean hatVerbindung(WorkingSpreadsheet ws, TurnierSystem ts) throws GenerateException {
        return ts != TurnierSystem.KEIN
                && PtmOnlineSyncSpeicher.leseStatus(ws, SpieltagKontext.aktiverSpieltagOderNull(ws, ts)).verbunden();
    }

    /**
     * @return leer, wenn kein PTM-Online-Zugang eingerichtet, keine Meldeliste vorhanden oder das Dokument nicht
     *         verbunden ist
     * @throws GenerateException wenn die Verbindungsdaten nicht lesbar sind oder das verbundene Dokument
     *                           schreibgeschützt geöffnet ist
     */
    static Optional<PtmOnlineVerbindung> ermitteln(WorkingSpreadsheet ws, TurnierSystem ts) throws GenerateException {
        if (!de.petanqueturniermanager.comp.PtmOnlineAktivierung.istAktiv()) return Optional.empty();
        return fuerSpieltag(ws, ts, SpieltagKontext.aktiverSpieltagOderNull(ws, ts),
                () -> new LibreOfficePtmOnlineSpeicher(ws.getxContext()).laden());
    }

    /**
     * Wie {@link #ermitteln(WorkingSpreadsheet, TurnierSystem)}, aber für einen bestimmten (nicht unbedingt aktiven)
     * Spieltag und mit vorgegebenen Zugangsdaten.
     *
     * @param zugangsdaten werden erst gelesen, wenn eine Bindung besteht
     * @throws GenerateException wenn die Verbindungsdaten nicht lesbar sind oder das verbundene Dokument
     *                           schreibgeschützt geöffnet ist ({@link PtmOnlineSchreibschutz})
     */
    static Optional<PtmOnlineVerbindung> fuerSpieltag(WorkingSpreadsheet ws, TurnierSystem ts,
            @Nullable Integer spieltagNr, Supplier<LibreOfficePtmOnlineSpeicher.Zugangsdaten> zugangsdaten)
            throws GenerateException {
        PtmOnlineRegistrationMapping mapping = new PtmOnlineRegistrationMapping(ws, ts, spieltagNr);
        Optional<String> tournamentId = mapping.getTournamentId();
        if (tournamentId.isEmpty()) {
            return Optional.empty();
        }
        PtmOnlineSchreibschutz.pruefe(ws.getWorkingSpreadsheetDocument());
        LibreOfficePtmOnlineSpeicher.Zugangsdaten config = zugangsdaten.get();
        if (!config.isConfigured()) {
            return Optional.empty();
        }
        Optional<MeldelisteZiel> ziel = MeldelisteZielFactory.fuerPtmOnline(ws);
        Optional<MeldelisteZiel> meldeliste = MeldelisteZielFactory.fuerPtmOnlineMeldeliste(ws);
        if (ziel.isEmpty() || meldeliste.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PtmOnlineVerbindung(config, ziel.get(), meldeliste.get(), mapping,
                tournamentId.get(), spieltagNr));
    }

    /**
     * Client für die schreibenden Sync-Aufrufe dieses Dokuments (mit Dokumentbindung und Schreib-Lease).
     *
     * @throws GenerateException wenn die Dokumentbindung lokal unvollständig oder nicht lesbar ist
     */
    TournamentSyncClient gebundenerClient() throws GenerateException {
        return new TournamentSyncClient(config.baseUrl(), config.apiKey(), syncDocumentId(), leaseToken());
    }

    /**
     * Wie {@link #gebundenerClient()}, aber mit kurzem Zeitlimit je Anfrage – für Aufträge, auf die der Turnierstart
     * wartet.
     */
    TournamentSyncClient gebundenerClient(Duration timeout) throws GenerateException {
        return TournamentSyncClient.gebundenMitKurzemTimeout(config.baseUrl(), config.apiKey(), syncDocumentId(),
                leaseToken(), timeout);
    }

    private String syncDocumentId() throws GenerateException {
        return mapping.getSyncDocumentId().orElseThrow(PtmOnlineVerbindung::bindungUnvollstaendig);
    }

    private String leaseToken() throws GenerateException {
        return mapping.getLeaseToken().orElseThrow(PtmOnlineVerbindung::bindungUnvollstaendig);
    }

    private static GenerateException bindungUnvollstaendig() {
        return new GenerateException(I18n.get("ptmonline.fehler.dokumentbindung_unvollstaendig"));
    }
}
