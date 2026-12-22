/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzRegistry;
import de.petanqueturniermanager.helper.sheetsync.NachziehModus;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachzieher;
import de.petanqueturniermanager.onlinesync.sheet.PtmOnlineKonfliktSheet;
import de.petanqueturniermanager.toolbar.TurnierModus;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsArt;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungDto;
import de.petanqueturniermanager.ptmonline.dto.SyncStandDto;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuelle;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuellen;

/**
 * Dokument-Seite der Live-Übertragung (T-09): wendet die Ergebnisse gesendeter Aufträge im Dokument an und erfasst
 * neue Aufträge aus einem Snapshot – Check-in-Änderungen, Meldelisten-Änderungen, Live-Stand, ausstehender
 * Turnierstart. Als stiller
 * {@link SheetRunner}, damit „nur ein Lauf gleichzeitig“ gilt. Der Blattschutz-Scope beginnt erst vor einer
 * tatsächlichen Dokumentänderung; unveränderte Snapshots bleiben reine Lesezugriffe. Der Hintergrund-Thread des
 * {@link PtmOnlineLiveBeobachter} wartet darauf und sendet danach nur noch.
 */
final class PtmOnlineErfassungsRunner extends SheetRunner {

    /**
     * Was der Hintergrund zum Senden braucht, ohne das Dokument zu lesen.
     *
     * @param brauchtStand der Live-Stand wurde nicht erfasst, weil zuerst der Online-Zustand abzurufen ist
     * @param anwendung    angewendete Ergebnisse (für Hinweise an die Turnierleitung)
     * @param nachlauf     ein weiterer Lauf ist auch ohne Dokumentänderung nötig (gelöschte Meldungen bestätigen)
     */
    record Erfassung(PtmOnlineVerbindung verbindung, AuftragsBestand bestand, boolean pausiert, boolean brauchtStand,
            PtmOnlineAuftraege.Anwendung anwendung, boolean nachlauf) {
    }

    /**
     * Abruf des Online-Zustands eines Turniers durch den Hintergrund.
     *
     * @param stand        leer, wenn der Abruf gescheitert ist (z.&nbsp;B. ohne Netz)
     * @param vollstaendig {@code false}, wenn nur der Status per Huckepack nachgeführt wurde: Die übrigen Felder
     *                     (u.&nbsp;a. {@code runningResetAt}, Rundenzahl) können veraltet sein und taugen nicht für die
     *                     Entscheidung über einen nachzuholenden Start
     */
    record OnlineStandAbruf(String tournamentId, Optional<SyncStandDto> stand, boolean vollstaendig) {

        /** Vollständiger Abruf (oder gescheiterter Abruf). */
        OnlineStandAbruf(String tournamentId, Optional<SyncStandDto> stand) {
            this(tournamentId, stand, true);
        }

        /** Derselbe Stand mit per Huckepack gemeldetem Status; leer, wenn sich der Status nicht geändert hat. */
        Optional<OnlineStandAbruf> mitGemeldetemStatus(@Nullable String turnierStatus) {
            return stand.flatMap(bekannt -> bekannt.mitGemeldetemStatus(turnierStatus))
                    .map(neu -> new OnlineStandAbruf(tournamentId, Optional.of(neu), false));
        }

        /** Ob dieser Abruf für das Turnier bereits genau diesen Status kennt. */
        boolean kenntStatus(String turnierId, String status) {
            return tournamentId.equals(turnierId)
                    && stand.map(SyncStandDto::status).filter(status::equals).isPresent();
        }
    }

    /**
     * Zuletzt vom Hintergrund abgeholte offene Ergebnismeldungen eines Turniers (E-27, E-28).
     *
     * @param meldungen leer, wenn keine offen sind oder die Ergebnismeldung abgeschaltet ist
     */
    record ErgebnismeldungsAbruf(String tournamentId, List<ErgebnismeldungDto> meldungen) {

        ErgebnismeldungsAbruf {
            meldungen = List.copyOf(meldungen);
        }
    }

    private final PtmOnlineCheckin checkin;
    private final PtmOnlineMeldelistenSync meldelistenSync;
    private final @Nullable OnlineStandAbruf abruf;
    private final @Nullable ErgebnismeldungsAbruf meldungsAbruf;
    private volatile @Nullable Erfassung erfassung;
    /** Geschrieben in doRun(), gelesen im finally von SheetRunner.run() – derselbe Thread; volatile
     * macht die Sichtbarkeit unabhängig von dieser Annahme. */
    private volatile boolean schutzScopeGeoeffnet;

    /**
     * @param abruf         letzter Abruf des Online-Zustands, {@code null} ohne
     * @param meldungsAbruf letzter Abruf der offenen Ergebnismeldungen, {@code null} ohne
     */
    PtmOnlineErfassungsRunner(WorkingSpreadsheet ws, TurnierSystem turnierSystem, PtmOnlineCheckin checkin,
            PtmOnlineMeldelistenSync meldelistenSync, @Nullable OnlineStandAbruf abruf,
            @Nullable ErgebnismeldungsAbruf meldungsAbruf) {
        super(ws, turnierSystem, "PTM-Online");
        this.checkin = checkin;
        this.meldelistenSync = meldelistenSync;
        this.abruf = abruf;
        this.meldungsAbruf = meldungsAbruf;
    }

    @Override
    protected IKonfigurationSheet getKonfigurationSheet() {
        return null;
    }

    @Override
    protected boolean isBlattschutzScopeBeforeDoRun() {
        return false;
    }

    @Override
    protected boolean isCloseBlattschutzScopeAfterDoRun() {
        return schutzScopeGeoeffnet;
    }

    /**
     * Öffnet höchstens einen Scope je Lauf; SheetRunner schließt ihn auch bei Fehlern. Nur das Anwenden von
     * Versandergebnissen ändert Blätter (Online-IDs in den Nr-Zellen); Auftragsbestand und Verbindungszustand stehen
     * in den Dokument-Properties und brauchen keinen Blattschutz-Scope.
     */
    private void oeffneSchutzScopeFuerErgebnisse(AuftragsBestand bestand) {
        if (!bestand.ergebnisseZumAnwenden().isEmpty()) {
            oeffneSchutzScope();
        }
    }

    private void oeffneSchutzScope() {
        if (schutzScopeGeoeffnet) {
            return;
        }
        if (TurnierModus.get().istAktiv(getWorkingSpreadsheet())) {
            BlattschutzRegistry.fuer(getTurnierSystem()).ifPresent(k -> {
                BlattschutzManager.get().beginCommandScope(k, getWorkingSpreadsheet());
                schutzScopeGeoeffnet = true;
            });
        }
    }

    /** Ergebnis des Laufs; leer, wenn das Dokument nicht verbunden ist. */
    Optional<Erfassung> erfassung() {
        return Optional.ofNullable(erfassung);
    }

    @Override
    protected void doRun() throws GenerateException {
        schutzScopeGeoeffnet = false;
        erfassung = null;
        Optional<PtmOnlineVerbindung> verbindung;
        try {
            verbindung = PtmOnlineVerbindung.ermitteln(getWorkingSpreadsheet(), getTurnierSystem());
        } catch (IllegalStateException e) {
            // Zugangsdaten nicht lesbar, z. B. während LibreOffice beendet wird: im nächsten Durchlauf erneut.
            getLogger().warn("PTM-Online: Verbindung nicht ermittelbar, Erfassung übersprungen", e);
            return;
        }
        if (verbindung.isEmpty()) {
            aktualisiereNamensHinweis(List.of());
            return;
        }
        PtmOnlineVerbindung v = verbindung.get();
        OnlineStandAbruf passenderAbruf = abruf != null && abruf.tournamentId().equals(v.tournamentId()) ? abruf
                : null;
        PtmOnlineRegistrationMapping mapping = v.mapping();
        AuftragsBestand bestand = PtmOnlineAuftraege.bestand(getWorkingSpreadsheet(), mapping, v.spieltagNr());
        oeffneSchutzScopeFuerErgebnisse(bestand);
        PtmOnlineAuftraege.Anwendung anwendung = PtmOnlineAuftraege.anwenden(bestand, mapping);
        uebernehmeOnlineStatus(mapping, passenderAbruf);
        boolean pausiert = !PtmOnlineSpielrundeSync.istSyncAktiv(mapping);
        Optional<PtmOnlineTimer.Vormerkung> timer = erfasseTimer(bestand, v, pausiert);
        aktualisiereNamensHinweis(pausiert || !PtmOnlineAuftraege.nimmtAnlagenAn(mapping.getOnlineStatus())
                ? List.of() : NamensPruefung.pruefe(v.ziel()));
        boolean brauchtStand = false;
        boolean nachlauf = false;
        if (!pausiert) {
            // Ranglisten u. a. abgeleitete Blätter vor dem Lesen auf den Stand der Eingaben bringen – auch der
            // gerade angewendeten Online-Ergebnisse. Ohne Tab-Wechsel wären sie sonst veraltet.
            SheetSyncNachzieher.get().zieheNach(getWorkingSpreadsheet(), NachziehModus.NUR_VORHANDENE,
                    this::oeffneSchutzScope);
            startNachRundenstartVormerken(bestand, v, passenderAbruf);
            startNachholen(bestand, v);
            erfasseCheckin(bestand, v);
            // Das Dokument ist Master der Meldeliste: Namen, Teamnamen, neue und gelöschte Meldungen gehen online.
            nachlauf = meldelistenSync.erfasse(bestand, v);
            erfasseSpieleinstellungen(bestand, v);
            erfasseErgebnismeldungen(bestand, v);
            brauchtStand = !erfasseLiveStand(bestand, v, passenderAbruf);
        }
        try {
            // Gleich danach sendet der Hintergrund: Nachgestellte bzw. umgestellte Aufträge müssen vorher gespeichert sein.
            PtmOnlineAuftraege.vorHintergrundversandSpeichern(bestand, mapping, pausiert);
        } catch (InterruptedException e) {
            getLogger().debug("PTM-Online: Erfassung beim Warten auf einen laufenden Versand abgebrochen", e);
            throw verarbeitungAbgebrochen();
        }
        timer.ifPresent(stand -> PtmOnlineTimer.erfasst(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), stand));
        erfassung = new Erfassung(v, bestand, pausiert, brauchtStand, anwendung, nachlauf);
    }

    private void aktualisiereNamensHinweis(List<NamensPruefung.Befund> befunde) {
        PtmOnlineNamensHinweis.aktualisiere(getxContext(), getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                befunde);
    }

    /** Hält den zuletzt abgerufenen Status des Online-Turniers fest; schreibt nur bei Änderung. */
    private void uebernehmeOnlineStatus(PtmOnlineRegistrationMapping mapping, @Nullable OnlineStandAbruf standAbruf)
            throws GenerateException {
        Optional<String> status = standAbruf == null ? Optional.empty()
                : standAbruf.stand().map(SyncStandDto::status).filter(wert -> !wert.isBlank());
        if (status.isPresent() && !status.equals(mapping.getOnlineStatus())) {
            mapping.setOnlineStatus(status.get());
        }
    }

    /**
     * Online wurde der Start zurückgesetzt (E-23), im Dokument danach aber eine Folgerunde angelegt: Das ist der
     * ausdrückliche Rundenstart, der das Turnier wieder aufnimmt. Nötig, weil das Dokument vom Zurücksetzen oft erst
     * nach dem Anlegen der Runde erfährt – die Ablehnungen der Rundenübertragung nennen den Status nicht, erst der
     * danach abgerufene vollständige Online-Stand. Der Start wird als ausstehend vorgemerkt und gleich nachgeholt;
     * die abgelehnten Runden überträgt die nächste Erfassung komplett neu.
     */
    private void startNachRundenstartVormerken(AuftragsBestand bestand, PtmOnlineVerbindung verbindung,
            @Nullable OnlineStandAbruf standAbruf) throws GenerateException {
        if (standAbruf == null || !standAbruf.vollstaendig() || bestand.hatOffenen(AuftragsArt.START)) {
            return;
        }
        Optional<Instant> zurueckgesetzt = standAbruf.stand().flatMap(SyncStandDto::zurueckgesetztAm);
        if (zurueckgesetzt.isEmpty()) {
            return;
        }
        PtmOnlineRegistrationMapping mapping = verbindung.mapping();
        Optional<Instant> rundenstart = mapping.getLetzterRundenstart().filter(zurueckgesetzt.get()::isBefore);
        if (rundenstart.isEmpty() || mapping.getRunningAusstehendSeit().isPresent()) {
            return;
        }
        getLogger().info("PTM-Online: Folgerunde ({}) nach online zurückgesetztem Start ({}), Turnier wird wieder "
                + "aufgenommen", rundenstart.get(), zurueckgesetzt.get());
        mapping.setRunningAusstehendSeit(rundenstart.get());
        PtmOnlineLiveSync.vergessen(bestand, verbindung.tournamentId());
    }

    /**
     * Holt einen ausstehenden Übergang zu {@code running} nach (KP-05): nach einer Pause, oder wenn PTM-Online das
     * Turnier nicht als laufend kennt, obwohl lokal schon Runden gespielt werden (z.&nbsp;B. nach neuer Bindung).
     */
    private void startNachholen(AuftragsBestand bestand, PtmOnlineVerbindung verbindung) throws GenerateException {
        if (bestand.hatOffenen(AuftragsArt.START)) {
            return;
        }
        Optional<Instant> ausstehend = verbindung.mapping().getRunningAusstehendSeit();
        if (ausstehend.isPresent()) {
            vergissVerworfeneCheckins(verbindung, PtmOnlineAuftraege.start(bestand, verbindung.tournamentId(),
                    ausstehend.get(), I18n.get("ptmonline.auftrag.verworfen.turnierstart")));
        }
    }

    /**
     * Der Start verwirft ungesendete Teilnahme-Aufträge (KP-05). Ihr Check-in gälte sonst weiter als gemeldet, und es
     * entstünde kein Ersatz: lokal aktiv, online weiter nicht eingecheckt.
     */
    private void vergissVerworfeneCheckins(PtmOnlineVerbindung verbindung, List<SyncAuftrag> verworfen) {
        if (verworfen.stream().anyMatch(auftrag -> auftrag.art() == AuftragsArt.TEILNAHME)) {
            checkin.vergessen(verbindung.tournamentId());
        }
    }

    /**
     * Zuletzt bedienter Timer-Stand ({@link PtmOnlineTimer}); geht auch bei pausiertem Sync hinaus.
     *
     * @return der erfasste Stand; erst nach dem Speichern des Bestands als erledigt zu melden
     */
    private Optional<PtmOnlineTimer.Vormerkung> erfasseTimer(AuftragsBestand bestand, PtmOnlineVerbindung verbindung,
            boolean pausiert) {
        Optional<PtmOnlineTimer.Vormerkung> timer = PtmOnlineTimer
                .vorgemerkt(getWorkingSpreadsheet().getWorkingSpreadsheetDocument());
        timer.ifPresent(stand -> {
            PtmOnlineAuftraege.timer(bestand, verbindung.tournamentId(), stand.body(), stand.stand(), pausiert);
            getLogger().info("PTM-Online: Timer-Stand als Auftrag erfasst");
        });
        return timer;
    }

    private void erfasseCheckin(AuftragsBestand bestand, PtmOnlineVerbindung verbindung) throws GenerateException {
        Optional<PtmOnlineCheckin.Aenderung> aenderung = checkin.ermittle(verbindung.tournamentId(),
                PtmOnlineCheckin.leseStand(verbindung));
        if (aenderung.isEmpty()) {
            return;
        }
        PtmOnlineAuftraege.teilnahme(bestand, verbindung.tournamentId(), aenderung.get().auftrag().eintraege(),
                verbindung.mapping().getOnlineIdsProUuid(), verbindung.mapping().getExecutionRevisionenProUuid());
        checkin.bestaetigen(aenderung.get());
        getLogger().info("PTM-Online: {} geänderte Check-ins als Auftrag erfasst",
                aenderung.get().auftrag().eintraege().size());
    }

    /** Das Dokument ist Master: geänderte Spieleinstellungen gehen auch schon in der Anmeldephase nach Online. */
    private void erfasseSpieleinstellungen(AuftragsBestand bestand, PtmOnlineVerbindung verbindung) {
        if (PtmOnlineSpieleinstellungen.erfasse(bestand, verbindung.tournamentId(),
                PtmOnlineSpieleinstellungen.lese(getWorkingSpreadsheet(), getTurnierSystem()))) {
            getLogger().info("PTM-Online: geänderte Spieleinstellungen als Auftrag erfasst");
        }
    }

    /**
     * Ergebnismeldungen von Spielern (E-27): eingetragene Entscheidungen der Turnierleitung anwenden (bzw. Meldungen
     * direkt eintragen, falls in der Turnier-Konfiguration eingeschaltet) und den Block
     * „Ergebnis gemeldet“ der Konfliktliste auf den abgeholten Stand bringen. Vor dem Live-Stand, damit ein
     * übernommenes Ergebnis gleich mit übertragen wird.
     */
    private void erfasseErgebnismeldungen(AuftragsBestand bestand, PtmOnlineVerbindung verbindung)
            throws GenerateException {
        if (meldungsAbruf == null || !meldungsAbruf.tournamentId().equals(verbindung.tournamentId())) {
            return;
        }
        PtmOnlineKonfliktSheet konfliktListe = verbindung.mapping().konfliktListe();
        Map<String, String> eingetragen = konfliktListe.leseEntscheidungen();
        List<KonfliktFall> offen = PtmOnlineErgebnismeldungen.verarbeite(getWorkingSpreadsheet(), getTurnierSystem(),
                verbindung, bestand, meldungsAbruf.meldungen(),
                fall -> Entscheidung.aus(eingetragen.get(fall.schluessel()), fall.optionen()),
                PtmOnlineErgebnismeldungen.direktEintragen(getWorkingSpreadsheet()), this::oeffneSchutzScope);
        if (PtmOnlineErgebnismeldungen.aktualisiereKonfliktliste(konfliktListe, offen, false,
                this::oeffneSchutzScope)) {
            getLogger().info("PTM-Online: {} offene Ergebnismeldungen in der Konfliktliste", offen.size());
        }
    }

    /**
     * Ist noch kein Live-Stand erfasst (nach Öffnen, Verbinden oder Abgleich), wird zuerst der Online-Zustand
     * vollständig abgerufen: er nennt die online vorhandenen Runden (überzählige werden gelöscht), ob das Turnier
     * online läuft und ob sein Start dort zurückgesetzt wurde. Ein nur per Huckepack nachgeführter Stand reicht dafür
     * nicht.
     *
     * @param standAbruf Abruf des Online-Zustands dieses Turniers, {@code null} ohne
     * @return {@code false}, wenn zuerst der Online-Zustand abzurufen ist
     */
    private boolean erfasseLiveStand(AuftragsBestand bestand, PtmOnlineVerbindung verbindung,
            @Nullable OnlineStandAbruf standAbruf) throws GenerateException {
        Optional<LiveStandQuelle> quelle = LiveStandQuellen.fuer(getWorkingSpreadsheet(), getTurnierSystem(),
                verbindung.spieltagNr());
        if (quelle.isEmpty()) {
            return true;
        }
        boolean ersterStand = !PtmOnlineLiveSync.hatStand(bestand, verbindung.tournamentId());
        if (ersterStand && (standAbruf == null || !standAbruf.vollstaendig())) {
            return false;
        }
        Optional<SyncStandDto> onlineStand = standAbruf == null ? Optional.empty() : standAbruf.stand();
        PtmOnlineLiveSync.Momentaufnahme momentaufnahme = PtmOnlineLiveSync.lese(verbindung, quelle.get());
        if (ersterStand && !momentaufnahme.stand().runden().isEmpty() && !bestand.hatOffenen(AuftragsArt.START)
                && onlineStand.isPresent() && holeStartNach(bestand, verbindung, onlineStand.get())) {
            // Nach running erneut erfassen: Der Start hat den Check-in dieses Durchlaufs verworfen.
            erfasseCheckin(bestand, verbindung);
        }
        OptionalInt rundenOnline = onlineStand.map(stand -> OptionalInt.of(stand.hoechsteRundeOnline()))
                .orElse(OptionalInt.empty());
        PtmOnlineLiveSync.erfasse(bestand, verbindung.tournamentId(), momentaufnahme, rundenOnline);
        return true;
    }

    /**
     * Lokal laufen schon Runden, online ist das Turnier nicht laufend: Start nachholen (z.&nbsp;B. nach neuer
     * Bindung). Ein online abgeschlossenes oder ausdrücklich zurückgesetztes Turnier (E-23) wird nicht automatisch
     * wieder aufgenommen, nur durch einen Rundenstart.
     *
     * @return ob der Start nachgeholt wurde
     */
    private boolean holeStartNach(AuftragsBestand bestand, PtmOnlineVerbindung verbindung, SyncStandDto stand) {
        if (stand.istRunning() || stand.istAbgeschlossen()) {
            return false;
        }
        if (stand.istStartZurueckgesetzt()) {
            getLogger().info("PTM-Online: Turnierstart online zurückgesetzt ({}), wird nicht nachgeholt",
                    stand.runningResetAt());
            return false;
        }
        List<SyncAuftrag> verworfen = PtmOnlineAuftraege.start(bestand, verbindung.tournamentId(), Instant.now(),
                I18n.get("ptmonline.auftrag.verworfen.turnierstart"));
        vergissVerworfeneCheckins(verbindung, verworfen);
        getLogger().info("PTM-Online: Turnierstart nachgeholt (online nicht laufend), {} Aufträge verworfen",
                verworfen.size());
        return true;
    }
}
