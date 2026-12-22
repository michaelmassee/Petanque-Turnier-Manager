/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.ui;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.KonfigurationSingleton;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.onlinesync.OnlineTurnierAnlage;
import de.petanqueturniermanager.onlinesync.SpieltagKontext;
import de.petanqueturniermanager.ptmonline.ErgebnisFreigabe;
import de.petanqueturniermanager.ptmonline.NamensPruefung;
import de.petanqueturniermanager.ptmonline.PtmOnlineAuftraege;
import de.petanqueturniermanager.ptmonline.PtmOnlineFehlerText;
import de.petanqueturniermanager.ptmonline.PtmOnlineHttpException;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveBeobachter;
import de.petanqueturniermanager.ptmonline.PtmOnlineMeldelistenAnlage;
import de.petanqueturniermanager.ptmonline.PtmOnlineRegistrationMapping;
import de.petanqueturniermanager.ptmonline.PtmOnlineTrennung;
import de.petanqueturniermanager.ptmonline.TournamentSyncClient;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsArt;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.SyncAntwort;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;

/**
 * Verbindet das Dokument (bzw. den Spieltag) mit dem ausgewählten Online-Turnier – Server-Bindung, Blatt
 * „PTMOnline Sync“ und Freigabe des bisherigen Turniers in einem einzigen {@link SheetRunner}. Läuft bereits ein
 * anderer Runner, lehnt {@link #start()} ab, bevor der Server berührt wird: Online und Dokument können so nicht
 * auseinanderlaufen. Das bisherige Turnier wird nach der neuen Server-Bindung freigegeben; bricht der Lauf dabei ab,
 * wird die neue Bindung wieder gelöst und das Dokument bleibt mit dem bisherigen Turnier verbunden.
 * <p>
 * Ein leeres Dokument ({@link #fuerLeeresDokument}) bekommt im selben Lauf zuerst die zum Online-Turnier passende
 * Meldeliste ({@link PtmOnlineMeldelistenAnlage}); erst danach steht der Spieltag fest und es wird verbunden.
 * <p>
 * Beim ersten Verbinden eines Dokuments fragt der Runner die PTM-Online-Schalter ab ({@link
 * PtmOnlineErsteinstellungen}), bevor der Live-Stand zum ersten Mal übertragen wird.
 */
final class PtmOnlineVerbindenRunner extends SheetRunner {

    private static final int HTTP_NICHT_GEFUNDEN = 404;
    private static final int HTTP_KONFLIKT = 409;
    private static final int HOECHSTENS_UNVOLLSTAENDIGE_NAMEN = 15;

    private final LibreOfficePtmOnlineSpeicher.Zugangsdaten config;
    private final OnlineTournamentDto turnier;
    private final Optional<OnlineTurnierAnlage> anlage;
    private Integer spieltagNr;
    /** Wird vom aufrufenden Hintergrund-Thread nach {@code join()} gelesen. */
    private volatile boolean verbunden;

    PtmOnlineVerbindenRunner(WorkingSpreadsheet ws, TurnierSystem turnierSystem, Integer spieltagNrOderNull,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, OnlineTournamentDto turnier) {
        this(ws, turnierSystem, spieltagNrOderNull, config, turnier, Optional.empty());
    }

    private PtmOnlineVerbindenRunner(WorkingSpreadsheet ws, TurnierSystem turnierSystem, Integer spieltagNrOderNull,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, OnlineTournamentDto turnier,
            Optional<OnlineTurnierAnlage> anlage) {
        super(ws, turnierSystem, "PTM-Online");
        this.config = config;
        this.spieltagNr = spieltagNrOderNull;
        this.turnier = turnier;
        this.anlage = anlage;
    }

    /** Legt im leeren Dokument die Meldeliste für das Online-Turnier an und verbindet anschließend. */
    static PtmOnlineVerbindenRunner fuerLeeresDokument(WorkingSpreadsheet ws,
            LibreOfficePtmOnlineSpeicher.Zugangsdaten config, OnlineTournamentDto turnier,
            OnlineTurnierAnlage anlage) {
        return new PtmOnlineVerbindenRunner(ws, anlage.turnierSystem(), null, config, turnier, Optional.of(anlage));
    }

    /** Ob der letzte Lauf das Dokument verbunden hat; nur nach {@code start()} + {@code join()} aussagekräftig. */
    boolean istVerbunden() {
        return verbunden;
    }

    @Override
    protected IKonfigurationSheet getKonfigurationSheet() {
        return null;
    }

    @Override
    protected void doRun() throws GenerateException {
        if (anlage.isPresent()) {
            legeMeldelisteAn(anlage.get());
            try {
                verbinde();
            } catch (GenerateException e) {
                if (istAbbruch(e)) {
                    throw e;
                }
                getLogger().warn("PTM-Online: Meldeliste angelegt, Verbinden fehlgeschlagen", e);
                throw new GenerateException(I18n.get("ptmonline.leeres_dokument.verbinden_fehlgeschlagen",
                        e.getMessage()));
            }
        } else {
            pruefeNamen();
            verbinde();
        }
    }

    /**
     * Verbunden wird erst mit vollständigen Namen ({@link NamensPruefung}). Steht vor dem ersten Serveraufruf: Online
     * und im Dokument hat sich dann noch nichts geändert.
     */
    private void pruefeNamen() throws GenerateException {
        Optional<MeldelisteZiel> ziel = MeldelisteZielFactory.fuerPtmOnline(getWorkingSpreadsheet());
        if (ziel.isEmpty()) {
            return;
        }
        List<NamensPruefung.Befund> unvollstaendig = NamensPruefung.pruefe(ziel.get());
        if (!unvollstaendig.isEmpty()) {
            getLogger().info("PTM-Online: nicht verbunden, {} Spieler mit unvollständigem Namen",
                    unvollstaendig.size());
            throw new GenerateException(I18n.get("ptmonline.namen.verbinden_gesperrt",
                    NamensPruefung.liste(unvollstaendig, HOECHSTENS_UNVOLLSTAENDIGE_NAMEN, "\n")), true);
        }
    }

    private void legeMeldelisteAn(OnlineTurnierAnlage onlineAnlage) throws GenerateException {
        PtmOnlineMeldelistenAnlage.legeAn(getWorkingSpreadsheet(), onlineAnlage);
        // Erst die neue Meldeliste legt den Spieltag fest (Supermêlée: Spieltag 1).
        spieltagNr = SpieltagKontext.aktiverSpieltagOderNull(getWorkingSpreadsheet(), getTurnierSystem());
        processBox().info(I18n.get("ptmonline.leeres_dokument.meldeliste_angelegt",
                StringUtils.defaultString(turnier.name), getTurnierSystem().getBezeichnung()));
    }

    private void verbinde() throws GenerateException {
        PtmOnlineRegistrationMapping mapping = new PtmOnlineRegistrationMapping(getWorkingSpreadsheet(),
                getTurnierSystem(), spieltagNr);
        Optional<SyncBindingDto> binding;
        try {
            binding = PtmOnlineAuftraege.unterVersandsperre(getWorkingSpreadsheet(), mapping, spieltagNr,
                    () -> verbindeUndSpeichere(mapping));
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Verbinden beim Warten auf einen laufenden Versand abgebrochen", e);
            throw verarbeitungAbgebrochen();
        }
        if (binding.isEmpty()) {
            return;
        }
        frageErsteinstellungen();
        PtmOnlineLiveBeobachter.bindungErneuert(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), turnier.id);
        verbunden = true;
        if (anlage.isPresent()) {
            // Der anschließende Abgleich meldet das Ergebnis; eine zweite Box davor wäre nur ein Klick mehr.
            processBox().info(I18n.get("ptmonline.erfolg.turnier_verbunden", turnier.name));
            return;
        }
        MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK)
                .caption(I18n.get("ptmonline.menu.toplevel"))
                .message(I18n.get("ptmonline.erfolg.turnier_verbunden", turnier.name))
                .show();
    }

    /**
     * Verbindet online und trägt die neue Bindung im Dokument ein. Läuft unter der Versandsperre ({@link
     * PtmOnlineAuftraege#unterVersandsperre}): Ein Hintergrundversand der alten Bindung zwischen Server-Antwort und
     * {@link PtmOnlineAuftraege#neueBindung} bekäme sonst denselben Schreibzähler wie der nächste neue Auftrag. Ein
     * laufender Hintergrundversand wartet dafür auch während der Rückfragen zu Übernahme und Wiederherstellung.
     *
     * @return leer, wenn der Nutzer abgebrochen hat
     */
    private Optional<SyncBindingDto> verbindeUndSpeichere(PtmOnlineRegistrationMapping mapping)
            throws GenerateException {
        LokaleBindung bisherige = LokaleBindung.aus(mapping);
        Verbindungsversuch versuch = bereiteVersuchVor(mapping, bisherige);
        String syncDocumentId = versuch.syncDocumentId();
        String leaseToken = versuch.leaseToken();
        String connectRequestId = versuch.connectRequestId();
        TournamentSyncClient client = new TournamentSyncClient(config.baseUrl(), config.apiKey());

        Optional<SyncBindingDto> binding = serverAufruf(
                () -> verbindeOderUebernehme(client, syncDocumentId, leaseToken, connectRequestId));
        if (binding.isEmpty()) {
            getLogger().info("PTM-Online: Verbinden von Turnier {} vom Nutzer abgebrochen", turnier.id);
            return binding;
        }
        getLogger().info("PTM-Online: Turnier {} verbunden (Server-Aufruf ok)", turnier.id);

        if (bisherige.istVerbundenMitAnderem(turnier.id)) {
            try {
                gibBisherigesTurnierFrei(mapping);
            } catch (GenerateException | RuntimeException e) {
                // Lokal bleibt das bisherige Turnier eingetragen: Die neue Bindung darf online nicht verwaisen.
                getLogger().info("PTM-Online: Turnierwechsel abgebrochen, gebe Turnier {} wieder frei", turnier.id);
                gibBindungFrei(turnier.id, syncDocumentId, leaseToken, binding.get().writeCounter());
                throw e;
            }
        }
        boolean anderesTurnier = !turnier.id.equals(bisherige.turnierId());
        try {
            mapping.verbinden(turnier, binding.get(), leaseToken);
            PtmOnlineAuftraege.neueBindung(getWorkingSpreadsheet(), mapping, spieltagNr,
                    binding.get().writeCounter(), anderesTurnier, I18n.get("ptmonline.auftrag.verworfen.neue_bindung"));
            mapping.verbindungsversuchAbgeschlossen();
        } catch (GenerateException | RuntimeException e) {
            getLogger().error("PTM-Online: Verbindung im Dokument speichern fehlgeschlagen", e);
            if (anderesTurnier) {
                gibBindungFrei(turnier.id, syncDocumentId, leaseToken, binding.get().writeCounter());
            }
            throw new GenerateException(I18n.get("ptmonline.sheet.fehler.anlegen"));
        }
        return binding;
    }

    /**
     * Legt Dokument-Identität und Verbindungs-ID fest und speichert sie samt Zielturnier vor dem Senden – auch beim
     * ersten Verbinden. Sonst erzeugte eine Wiederholung nach verlorener Antwort neue IDs und liefe gegen die eigene,
     * schon angelegte Bindung (document_bound). Galt ein unbeantworteter Versuch einem anderen Turnier, das lokal nicht
     * eingetragen ist, ist es online womöglich trotzdem an dieses Dokument gebunden und wird zuerst freigegeben.
     */
    private Verbindungsversuch bereiteVersuchVor(PtmOnlineRegistrationMapping mapping, LokaleBindung bisherige)
            throws GenerateException {
        // Das Dokument behält seine Identität: ein erneutes Verbinden läuft dann nicht gegen die eigene Bindung.
        String syncDocumentId = bisherige.syncDocumentId().orElseGet(() -> UUID.randomUUID().toString());
        String leaseToken = bisherige.leaseToken().orElseGet(() -> UUID.randomUUID().toString() + UUID.randomUUID());
        Optional<String> offenesZiel = mapping.getVerbindungsZiel();
        boolean anderesZiel = offenesZiel.filter(ziel -> !ziel.equals(turnier.id)).isPresent();
        if (anderesZiel && !offenesZiel.get().equals(bisherige.turnierId())) {
            gibUnbestaetigteBindungFrei(offenesZiel.get(), syncDocumentId, leaseToken);
        }
        // Stabile ID des Verbindungsversuchs: eine Wiederholung nach verlorener Antwort ist dieselbe Verbindung (P-22).
        String connectRequestId = anderesZiel ? UUID.randomUUID().toString()
                : mapping.getConnectRequestId().orElseGet(() -> UUID.randomUUID().toString());
        mapping.merkeVerbindungsversuch(syncDocumentId, leaseToken, connectRequestId, turnier.id);
        return new Verbindungsversuch(syncDocumentId, leaseToken, connectRequestId);
    }

    /**
     * Gibt das Ziel eines unbeantworteten Verbindungsversuchs frei. Eine dabei entstandene Bindung ist neu und steht
     * daher auf Schreibzähler 0. Antwortet PTM-Online mit 409 (keine oder eine fremde Bindung) oder 404 (Turnier
     * gelöscht), war das Turnier nicht an dieses Dokument gebunden. Ist PTM-Online nicht erreichbar oder scheitert die
     * Freigabe anders, bricht das Verbinden ab: Das Ziel bleibt vermerkt und wird beim nächsten Versuch erneut
     * freigegeben.
     */
    private void gibUnbestaetigteBindungFrei(String zielTurnierId, String syncDocumentId, String leaseToken)
            throws GenerateException {
        getLogger().info("PTM-Online: unbestätigter Verbindungsversuch zu Turnier {}, gebe es vorsorglich frei",
                zielTurnierId);
        SyncAntwort antwort = serverAufruf(() -> new TournamentSyncClient(config.baseUrl(), config.apiKey(),
                syncDocumentId, leaseToken).sende(trennenAuftrag(zielTurnierId, 0)));
        if (!antwort.erfolgreich() && antwort.status() != HTTP_NICHT_GEFUNDEN && antwort.status() != HTTP_KONFLIKT) {
            getLogger().warn("PTM-Online: Freigabe von Turnier {} gescheitert (HTTP {})", zielTurnierId,
                    antwort.status());
            throw new GenerateException(
                    PtmOnlineFehlerText.fuer(new PtmOnlineHttpException(antwort.status(), antwort.body())));
        }
        protokolliereFreigabe(zielTurnierId, antwort);
    }

    /**
     * Einmal je Dokument: PTM-Online-Schalter abfragen. Geschrieben wird ohne TurnierEvent – der Runner läuft nicht auf
     * dem Main-Thread, und {@code bindungErneuert} überträgt den Stand danach ohnehin vollständig. Der Merker wird
     * auch bei Abbrechen gesetzt; die Schalter bleiben dann auf ihrem Stand (Default an).
     */
    private void frageErsteinstellungen() throws GenerateException {
        WorkingSpreadsheet ws = getWorkingSpreadsheet();
        Set<String> vorhanden = PtmOnlineErsteinstellungen
                .vorhandeneSchalter(KonfigurationSingleton.getKonfigProperties(ws));
        boolean schonAbgefragt = DocumentPropertiesHelper.nurLesend(() -> new DocumentPropertiesHelper(ws)
                .getBooleanProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERSTEINSTELLUNGEN_ABGEFRAGT, false));
        if (!PtmOnlineErsteinstellungen.istAbzufragen(schonAbgefragt, vorhanden)) {
            return;
        }
        PtmOnlineErsteinstellungen.Auswahl vorbelegung = DocumentPropertiesHelper.nurLesend(() -> {
            DocumentPropertiesHelper properties = new DocumentPropertiesHelper(ws);
            return PtmOnlineErsteinstellungen.vorbelegung(properties::getBooleanProperty,
                    ErgebnisFreigabe.ausDokument(ws));
        });
        Optional<PtmOnlineErsteinstellungen.Auswahl> auswahl = PtmOnlineErsteinstellungenDialog.zeigen(ws,
                turnier.name, vorbelegung, vorhanden);
        DocumentPropertiesHelper properties = new DocumentPropertiesHelper(ws);
        auswahl.ifPresent(gewaehlt -> PtmOnlineErsteinstellungen.uebernehmen(gewaehlt, vorhanden,
                properties::setBooleanPropertyOhneEvent, freigabe -> properties.setStringPropertyOhneEvent(
                        BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE, freigabe.getKey())));
        properties.setBooleanPropertyOhneEvent(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERSTEINSTELLUNGEN_ABGEFRAGT,
                true);
        getLogger().info("PTM-Online: Ersteinstellungen für Turnier {} {}", turnier.id,
                auswahl.map(gewaehlt -> "übernommen: " + gewaehlt).orElse("nicht geändert"));
    }

    /**
     * Verbindet; ist das Online-Turnier bereits mit einem anderen Dokument verbunden, wird nach Rückfrage
     * übernommen – das andere Dokument verliert seine Bindung. Läuft das Turnier online schon, ist beides nur als
     * ausdrückliche Wiederherstellung zulässig (E-03, P-32).
     *
     * @return leer, wenn der Nutzer Übernahme oder Wiederherstellung ablehnt
     */
    private Optional<SyncBindingDto> verbindeOderUebernehme(TournamentSyncClient client, String syncDocumentId,
            String leaseToken, String connectRequestId) throws IOException, InterruptedException {
        try {
            return Optional.of(client.connect(turnier.id, syncDocumentId, leaseToken, connectRequestId, false));
        } catch (PtmOnlineHttpException e) {
            if (e.istWiederherstellungNoetig()) {
                return bestaetigeWiederherstellung(e.rundenOnline()) ? Optional.of(
                        client.connect(turnier.id, syncDocumentId, leaseToken, connectRequestId, true))
                        : Optional.empty();
            }
            OptionalLong bindingRevision = e.bindingRevision();
            if (!e.istAnderesDokumentGebunden() || bindingRevision.isEmpty()) {
                throw e;
            }
            getLogger().info("PTM-Online: Turnier {} ist mit einem anderen Dokument verbunden, frage nach Übernahme",
                    turnier.id);
            MessageBoxResult antwort = MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
                    .caption(I18n.get("ptmonline.menu.toplevel"))
                    .message(I18n.get("ptmonline.frage.verbindung_uebernehmen", StringUtils.defaultString(turnier.name)))
                    .show();
            if (antwort != MessageBoxResult.YES) {
                return Optional.empty();
            }
            return uebernehme(client, syncDocumentId, leaseToken, bindingRevision.getAsLong());
        }
    }

    private Optional<SyncBindingDto> uebernehme(TournamentSyncClient client, String syncDocumentId,
            String leaseToken, long bindingRevision) throws IOException, InterruptedException {
        String takeoverRequestId = UUID.randomUUID().toString();
        try {
            return Optional.of(client.takeover(turnier.id, syncDocumentId, leaseToken, bindingRevision,
                    takeoverRequestId, false));
        } catch (PtmOnlineHttpException e) {
            if (!e.istWiederherstellungNoetig()) {
                throw e;
            }
            return bestaetigeWiederherstellung(e.rundenOnline()) ? Optional.of(client.takeover(turnier.id,
                    syncDocumentId, leaseToken, bindingRevision, takeoverRequestId, true)) : Optional.empty();
        }
    }

    /**
     * Das Online-Turnier läuft bereits: dieses Dokument wird es als Wiederherstellung übernehmen. Die Rückfrage nennt
     * die online vorhandenen Runden; sie werden beim nächsten Rundenpush durch den Stand dieses Dokuments ersetzt
     * (KP-08, P-32).
     */
    private boolean bestaetigeWiederherstellung(int rundenOnline) {
        return MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
                .caption(I18n.get("ptmonline.frage.wiederherstellung.titel"))
                .message(I18n.get("ptmonline.frage.wiederherstellung", StringUtils.defaultString(turnier.name),
                        rundenOnline))
                .show() == MessageBoxResult.YES;
    }

    /**
     * Online und Dokument sind immer 1:1 verbunden: wechselt das Dokument das Online-Turnier, wird das bisherige
     * online freigegeben – noch mit der bisherigen Bindung und ihrem Schreibzähler. Scheitert das (z.&nbsp;B. weil es
     * inzwischen ein anderes Dokument übernommen hat), bleibt die neue Verbindung trotzdem bestehen – das bisherige
     * Turnier gehört dann ohnehin nicht mehr zu diesem Dokument.
     */
    private void gibBisherigesTurnierFrei(PtmOnlineRegistrationMapping mapping) throws GenerateException {
        try {
            PtmOnlineTrennung.online(getWorkingSpreadsheet(), spieltagNr, config, mapping);
        } catch (GenerateException | IOException e) {
            getLogger().warn("PTM-Online: bisheriges Turnier konnte nicht freigegeben werden", e);
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Freigabe des bisherigen Turniers abgebrochen", e);
            throw verarbeitungAbgebrochen();
        }
    }

    /** Gibt eine gerade erzeugte Bindung wieder frei, die nicht im Dokument eingetragen wird. */
    private void gibBindungFrei(String tournamentId, String syncDocumentId, String leaseToken, long writeCounter)
            throws GenerateException {
        try {
            SyncAntwort antwort = new TournamentSyncClient(config.baseUrl(), config.apiKey(), syncDocumentId,
                    leaseToken).sende(trennenAuftrag(tournamentId, writeCounter));
            protokolliereFreigabe(tournamentId, antwort);
        } catch (IOException e) {
            getLogger().warn("PTM-Online: Turnier {} konnte nicht freigegeben werden", tournamentId, e);
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Freigabe von Turnier {} abgebrochen", tournamentId, e);
            throw verarbeitungAbgebrochen();
        }
    }

    private static SyncAuftrag trennenAuftrag(String tournamentId, long writeCounter) {
        return new SyncAuftrag(UUID.randomUUID().toString(), writeCounter + 1, AuftragsArt.TRENNEN, "POST",
                TournamentSyncClient.trennenPfad(tournamentId), "{}", "{}");
    }

    private void protokolliereFreigabe(String tournamentId, SyncAntwort antwort) {
        if (antwort.erfolgreich()) {
            getLogger().info("PTM-Online: Turnier {} freigegeben", tournamentId);
        } else {
            getLogger().warn("PTM-Online: Turnier {} nicht freigegeben (HTTP {})", tournamentId, antwort.status());
        }
    }

    /**
     * Netzwerkfehler werden zur Anwendermeldung des Runners. Eine Unterbrechung (Stop-Knopf) gilt als Abbruch;
     * das Interrupt-Flag bleibt verbraucht, damit die UNO-Aufräumaufrufe nicht auf einem unterbrochenen Thread laufen.
     */
    private <T> T serverAufruf(ServerAufruf<T> aufruf) throws GenerateException {
        try {
            return aufruf.ausfuehren();
        } catch (IOException e) {
            getLogger().error("PTM-Online: Turnier verbinden fehlgeschlagen", e);
            throw new GenerateException(PtmOnlineFehlerText.fuer(e));
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Verbinden während eines Serveraufrufs abgebrochen", e);
            throw verarbeitungAbgebrochen();
        }
    }

    @FunctionalInterface
    private interface ServerAufruf<T> {
        T ausfuehren() throws IOException, InterruptedException;
    }

    /** Dokument-Identität und ID eines Verbindungsversuchs, vor dem Senden gespeichert. */
    private record Verbindungsversuch(String syncDocumentId, String leaseToken, String connectRequestId) {
    }

    /** Bisherige Verbindung dieses Dokuments (bzw. Spieltags) laut Sync-Zustand, jeweils leer ohne. */
    private record LokaleBindung(Optional<String> turnierIdOpt, Optional<String> syncDocumentId,
            Optional<String> leaseToken) {

        static LokaleBindung aus(PtmOnlineRegistrationMapping mapping) throws GenerateException {
            return new LokaleBindung(mapping.getTournamentId(), mapping.getSyncDocumentId(), mapping.getLeaseToken());
        }

        String turnierId() {
            return turnierIdOpt.orElse(null);
        }

        boolean istVerbundenMitAnderem(String turnierId) {
            return turnierIdOpt.isPresent() && !turnierIdOpt.get().equals(turnierId);
        }
    }
}
