/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.model.IMeldung;
import de.petanqueturniermanager.model.IMeldungen;
import de.petanqueturniermanager.model.Spieler;
import de.petanqueturniermanager.model.SpielerMeldungen;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungDto;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungenDto;
import de.petanqueturniermanager.ptmonline.dto.MeleeTeamDto;
import de.petanqueturniermanager.ptmonline.status.Bedeutung;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.MeleeAnmeldungZiel;

/**
 * Gleicht bei jedem Spielrunden-Start die Meldeliste des Turnierdokuments automatisch mit dem
 * verbundenen PTM-Online-Turnier ab (Prinzip "Turnierdokument ist Master"). Wird synchron aus dem
 * jeweiligen {@code *SpielrundeSheetNaechste}-{@code SheetRunner} heraus aufgerufen.
 * <p>
 * Synchron läuft nur der lokale Teil: Nr-Formeln, lokale UUIDs, vor der ersten Runde die Übernahme online geänderter
 * Anmeldungen (Pflichtabruf, E-40) und der Vorabcheck mit kurzem Zeitlimit, und das Speichern der Schreibaufträge
 * ({@link PtmOnlineAuftraege}). Die erste Runde verwirft
 * ungesendete Aufträge der Anmeldephase und setzt {@code running} als nächsten Auftrag (KP-05); danach folgt der
 * vollständige Teilnahme-Stand. Beides entsteht erst, wenn der Aufrufer die erstellte Runde bestätigt
 * ({@link PtmOnlineTurnierstart}). Ebenso nimmt eine Folgerunde ein online zurückgesetztes oder abgeschlossenes
 * Turnier wieder auf ({@link Rundenstart#FOLGERUNDE}). Gesendet wird im Hintergrund ({@link PtmOnlineLiveBeobachter}) mit Wiederholung bei
 * Netzfehlern: die Auslosung wartet nie auf das Netz. Lokale Meldungen ohne Online-Zuordnung legt der Start vorher an;
 * spätere Nachmeldungen legt der Hintergrund-Abgleich auch nach dem Start an – das Dokument ist Master.
 * <p>
 * No-Op, wenn PTM-Online nicht konfiguriert oder das Dokument nicht verbunden ist. Bei pausiertem Sync entsteht vor
 * der ersten Runde nur auf ausdrücklichen Wunsch der Übergang zu {@code running} (P-58), sonst nichts.
 */
public final class PtmOnlineSpielrundeSync {

    private static final Logger logger = LogManager.getLogger(PtmOnlineSpielrundeSync.class);
    private static final int MAX_NAMEN_IN_RUECKFRAGE = 15;
    /** Online-Status, in denen ein Rundenstart das Turnier wieder aufnimmt ({@code running} senden). */
    private static final Set<String> ONLINE_STATUS_WIEDERAUFZUNEHMEN = Set.of("registration", "finished");

    private PtmOnlineSpielrundeSync() {}

    /**
     * Extrahiert die Team-/Spieler-Nummern aus einem {@link IMeldungen}-Ergebnis (z.&nbsp;B.
     * {@code TeamMeldungen} oder Supermelees {@code SpielerMeldungen}) — gemeinsamer Helfer für die
     * Aufrufer von {@link #abgleichen}, die ihre system-spezifische Meldeliste bereits kennen.
     */
    public static Set<Integer> nummern(IMeldungen<?, ?> meldungen) {
        return meldungen.getMeldungen().stream().map(IMeldung::getNr).collect(Collectors.toSet());
    }

    /**
     * @param rundenstart          Anlass: bei {@link Rundenstart#ERSTE_RUNDE} wird geprüft, ob online noch
     *                             bestätigte Meldungen fehlen (Rückfrage), und das Online-Turnier gestartet; bei
     *                             {@link Rundenstart#FOLGERUNDE} ein online nicht laufendes (zurückgesetztes oder
     *                             abgeschlossenes) Turnier wieder aufgenommen.
     * @param alleTeamNummern      Team-/Spieler-Nummern aller aktuell in der Meldeliste erfassten
     *                             Teams (entspricht der Zeilennummerierung, die auch
     *                             {@link PtmOnlineRegistrationMapping} als Team-Nr verwendet).
     * @param aktiveTeamNummern    Teilmenge davon: aktuell aktiv/teilnehmend.
     * @param ausgestiegeneTeamNummern
     *                             Teilmenge davon: ausgesetzt (Aktiv-Spalte = 2, nimmt nicht mehr
     *                             teil). Wird als Teilnahme {@link OnlineTeilnahme#AUSGESETZT}
     *                             gemeldet, der online verwaltete Anmeldestatus bleibt unverändert.
     *                             Teams, die weder aktiv noch ausgesetzt sind, gelten als
     *                             {@link OnlineTeilnahme#INAKTIV}.
     * @return bei Turnierstart oder Wiederaufnahme der vorgemerkte Start: Der Aufrufer bestätigt ihn erst, wenn die
     *         Runde erstellt ist ({@link PtmOnlineTurnierstart#bestaetigen()}); sonst entstehen weder Start- noch
     *         Teilnahme-Aufträge
     */
    public static PtmOnlineTurnierstart abgleichen(WorkingSpreadsheet ws, TurnierSystem ts, Rundenstart rundenstart,
            Set<Integer> alleTeamNummern, Set<Integer> aktiveTeamNummern, Set<Integer> ausgestiegeneTeamNummern)
            throws GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = verbindung(ws, ts);
        if (verbindung.isEmpty()) {
            return PtmOnlineTurnierstart.keiner();
        }
        return abgleichen(ws, ts, verbindung.get(), rundenstart, alleTeamNummern, aktiveTeamNummern,
                ausgestiegeneTeamNummern);
    }

    /**
     * Rundenstart-Abgleich für Systeme, deren Meldeliste „ausgestiegen“ (Aktiv-Spalte = 2) nicht als eigene
     * Meldungsmenge liefert (KO, JGJ, Poule, Kaskade, Trip-Tête): Ausgestiegene werden aus der Aktiv-Spalte
     * gelesen, sofern das System sie nicht ohnehin als aktiv führt. Sonst wie {@link #abgleichen}.
     *
     * @param alleMeldungen   alle Meldungen der Meldeliste
     * @param aktiveMeldungen die Meldungen, die das System in der Runde tatsächlich spielen lässt
     * @return wie {@link #abgleichen}: der erst nach erstellter Runde zu bestätigende Start
     */
    public static PtmOnlineTurnierstart turnierstartAbgleichen(WorkingSpreadsheet ws, TurnierSystem ts,
            Rundenstart rundenstart, IMeldungen<?, ?> alleMeldungen, IMeldungen<?, ?> aktiveMeldungen)
            throws GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = verbindung(ws, ts);
        if (verbindung.isEmpty()) {
            return PtmOnlineTurnierstart.keiner();
        }
        Set<Integer> aktive = nummern(aktiveMeldungen);
        Set<Integer> ausgestiegene = ausgestiegeneTeamNummern(verbindung.get().meldeliste());
        ausgestiegene.removeAll(aktive);
        return abgleichen(ws, ts, verbindung.get(), rundenstart, nummern(alleMeldungen), aktive, ausgestiegene);
    }

    private static Set<Integer> ausgestiegeneTeamNummern(MeldelisteZiel ziel) {
        return new HashSet<>(TeilnahmeNummern.ausAktivSpalte(ziel).ausgesetzt());
    }

    /**
     * Synchron: vor der ersten Runde die Rückfragen. Ohne Start entstehen die Schreibaufträge sofort,
     * mit Start (erste Runde oder Wiederaufnahme) erst mit seiner Bestätigung – ein Start ohne erstellte Runde beendet
     * sonst online die Anmeldung.
     */
    private static PtmOnlineTurnierstart abgleichen(WorkingSpreadsheet ws, TurnierSystem ts,
            PtmOnlineVerbindung verbindung, Rundenstart rundenstart, Set<Integer> alleTeamNummern,
            Set<Integer> aktiveTeamNummern, Set<Integer> ausgestiegeneTeamNummern) throws GenerateException {
        boolean pausiert = !istSyncAktiv(verbindung.mapping());
        if (rundenstart == Rundenstart.FOLGERUNDE && !pausiert) {
            offeneErgebnismeldungenBestaetigt(ws.getxContext(), verbindung);
        }
        Turnierbeginn beginn = switch (rundenstart) {
            case ERSTE_RUNDE -> turnierbeginn(ws, ts, verbindung, pausiert);
            case FOLGERUNDE -> wiederaufnahme(verbindung.mapping(), pausiert);
            case KEINER -> null;
        };

        // Teilnahme-Stand jetzt lesen: so wie er vor der Auslosung galt.
        Teilnahme teilnahme = pausiert ? null
                : leseTeilnahme(verbindung, alleTeamNummern, aktiveTeamNummern, ausgestiegeneTeamNummern);
        PtmOnlineTurnierstart.Erfassung erfassung = () -> erfasseAuftraege(ws, verbindung, beginn, teilnahme);
        boolean folgerunde = rundenstart == Rundenstart.FOLGERUNDE;
        if (beginn != null) {
            return PtmOnlineTurnierstart.vorgemerkt(() -> {
                erfassung.erfasse();
                merkeRundenstart(verbindung, folgerunde);
            });
        }
        erfassung.erfasse();
        return folgerunde ? PtmOnlineTurnierstart.vorgemerkt(() -> merkeRundenstart(verbindung, true))
                : PtmOnlineTurnierstart.keiner();
    }

    /**
     * Hält eine erstellte Folgerunde fest: Erfährt das Dokument erst danach, dass der Start online zurückgesetzt wurde
     * (die Ablehnungen nennen den Status nicht), holt die Erfassung den Start nach, sofern die Runde jünger ist als
     * das Zurücksetzen ({@link PtmOnlineErfassungsRunner}).
     */
    private static void merkeRundenstart(PtmOnlineVerbindung verbindung, boolean folgerunde)
            throws GenerateException {
        if (folgerunde) {
            verbindung.mapping().setLetzterRundenstart(Instant.now());
        }
    }

    /**
     * Erste Runde: bei pausiertem Sync Rückfrage, ob {@code running} trotzdem gesendet wird. Sonst zuerst die online
     * geänderten Anmeldungen übernehmen (Pflichtabruf), dann die noch nicht online angelegten lokalen Meldungen anlegen,
     * danach der Vorabcheck.
     */
    private static Turnierbeginn turnierbeginn(WorkingSpreadsheet ws, TurnierSystem ts,
            PtmOnlineVerbindung verbindung, boolean pausiert) throws GenerateException {
        XComponentContext ctx = ws.getxContext();
        if (pausiert) {
            return new Turnierbeginn(nurStartSendenTrotzPause(ctx), false, false, true);
        }
        uebernimmOnlineAenderungen(ws, ts, verbindung);
        legeLokaleMeldungenOnlineAn(ws, verbindung);
        return new Turnierbeginn(true, vorabcheckBestaetigt(ctx, verbindung), false, false);
    }

    /**
     * Pflichtabruf vor der ersten Runde (E-40): Mit dem Start sperrt PTM-Online die Meldeliste, Änderungen der
     * Turnierleitung von dort müssen also vorher im Dokument stehen. Übernommen wird wie beim manuellen Abgleich.
     * <ul>
     * <li>PTM-Online nicht erreichbar: kein Abgleich; die Rückfrage des Vorabchecks klärt, ob ohne ihn gestartet wird.</li>
     * <li>Online-Änderungen ließen sich nicht übernehmen (Konfliktliste): keine Runde.</li>
     * <li>Neue, entfernte oder wieder bestätigte Meldungen: keine Runde – neue Meldungen sind noch nicht eingecheckt,
     * und die Turnierleitung soll die geänderte Meldeliste vor der Auslosung sehen. Der nächste Start läuft dann
     * durch.</li>
     * </ul>
     */
    private static void uebernimmOnlineAenderungen(WorkingSpreadsheet ws, TurnierSystem ts,
            PtmOnlineVerbindung verbindung) throws GenerateException {
        if (!istErreichbar(verbindung)) {
            return;
        }
        ProcessBox.from().info(I18n.get("ptmonline.processbox.online_aenderungen_uebernehmen"));
        RegistrationImportTask.AbgleichErgebnis ergebnis;
        try {
            ergebnis = RegistrationImportTask.fuehreAbgleichDurch(verbindung.config(), verbindung.mapping(),
                    PtmOnlineAuftraege.bestand(ws, verbindung.mapping(), verbindung.spieltagNr()),
                    verbindung.tournamentId(), verbindung.ziel(),
                    () -> MeldelisteZielFactory.aktualisiereZielSynchron(ws, ts, verbindung.ziel()),
                    new RundenstartFortschritt(), (sammlung, bestand) -> List.of(), (stand, bestand) -> false);
        } catch (InterruptedException e) {
            logger.debug("PTM-Online: Übernahme der Online-Änderungen vor dem Turnierstart abgebrochen", e);
            throw SheetRunner.verarbeitungAbgebrochen();
        } catch (IOException e) {
            logger.warn("PTM-Online: Online-Änderungen vor dem Turnierstart nicht übernommen", e);
            return;
        }
        pruefeUebernahme(ergebnis);
    }

    /** Kurzer Vorabtest, damit der Pflichtabruf ohne Netz nicht die vollen Zeitlimits des Abgleichs abwartet. */
    private static boolean istErreichbar(PtmOnlineVerbindung verbindung) throws GenerateException {
        try {
            TournamentSyncClient.mitKurzemTimeout(verbindung.config().baseUrl(), verbindung.config().apiKey(),
                    RegistrationImportTask.TIMEOUT_VOR_TURNIERSTART).fetchSyncStand(verbindung.tournamentId());
            return true;
        } catch (InterruptedException e) {
            logger.debug("PTM-Online: Erreichbarkeitsprüfung vor dem Turnierstart abgebrochen", e);
            throw SheetRunner.verarbeitungAbgebrochen();
        } catch (IOException e) {
            logger.info("PTM-Online: vor dem Turnierstart nicht erreichbar, Pflichtabruf entfällt", e);
            return false;
        }
    }

    /** Hält die erste Runde an, solange Online-Änderungen offen sind oder sich die Teilnehmer geändert haben. */
    static void pruefeUebernahme(RegistrationImportTask.AbgleichErgebnis ergebnis) throws GenerateException {
        String hinweise = String.join("\n\n", ergebnis.hinweise());
        if (ergebnis.onlineAenderungenOffen()) {
            throw new GenerateException(I18n.get("ptmonline.rundenstart.online_aenderungen_offen", hinweise), true);
        }
        if (ergebnis.teilnehmerGeaendert()) {
            throw new GenerateException(I18n.get("ptmonline.rundenstart.meldeliste_aktualisiert", hinweise), true);
        }
        if (ergebnis.meldelisteGeaendert()) {
            ProcessBox.from().info(I18n.get("ptmonline.processbox.online_aenderungen_uebernommen"));
        }
    }

    /** Statuszeilen des Pflichtabrufs in der ProcessBox des Rundenstarts, Abbruch über dessen Stop-Knopf. */
    private static final class RundenstartFortschritt implements AbgleichFortschritt {

        @Override
        public void status(String text) {
            ProcessBox.from().info(text);
        }

        @Override
        public void pruefeAbbruch() throws GenerateException {
            SheetRunner.testDoCancelTask();
        }
    }

    /**
     * Lokal erfasste Meldungen ohne Online-Anlage gehen vor {@code running} hinaus: Der Start schließt die Anmeldung,
     * danach lehnt PTM-Online jede Anlage ab, und die Online-Runde bliebe für diese Meldungen leer. Der
     * Hintergrund-Abgleich erfasst neue Meldungen erst, wenn sie eine lokale UUID tragen – die vergibt oft erst das
     * „Meldeliste aktualisieren“ des Rundenstarts. Gesendet wird synchron mit kurzem Zeitlimit; ohne Netz bleiben die
     * Meldungen lokal (KP-05), die Auslosung läuft trotzdem.
     */
    private static void legeLokaleMeldungenOnlineAn(WorkingSpreadsheet ws, PtmOnlineVerbindung verbindung)
            throws GenerateException {
        PtmOnlineRegistrationMapping mapping = verbindung.mapping();
        AuftragsBestand bestand = PtmOnlineAuftraege.bestand(ws, mapping, verbindung.spieltagNr());
        int anzahl = PtmOnlineMeldelistenSync.erfasseAnlagen(bestand, verbindung);
        if (anzahl == 0) {
            return;
        }
        ProcessBox.from().info(I18n.get("ptmonline.processbox.lokale_meldungen_anlegen", anzahl));
        String oid = PtmOnlineAktivitaeten.oid(ws.getWorkingSpreadsheetDocument());
        PtmOnlineAktivitaeten.begonnen(oid, I18n.get("sidebar.ptmonline.aktivitaet.turnierstart", anzahl));
        try {
            PtmOnlineAuftraege.SynchronerVersand versand = PtmOnlineAuftraege.sendeSynchron(bestand, mapping,
                    verbindung.gebundenerClient(RegistrationImportTask.TIMEOUT_VOR_TURNIERSTART), false);
            logger.info("PTM-Online: {} lokale Meldungen vor dem Turnierstart angelegt, {} angenommen, Versand {}",
                    anzahl, versand.anwendung().angelegt(), versand.stopp());
            meldeTurnierstartAnlage(oid, anzahl, versand);
        } catch (InterruptedException e) {
            logger.debug("PTM-Online: Online-Anlage vor Turnierstart abgebrochen", e);
            throw SheetRunner.verarbeitungAbgebrochen();
        } finally {
            PtmOnlineAktivitaeten.beendet(oid);
        }
    }

    /** Ergebnis der Online-Anlage vor dem Turnierstart für Sidebar und Infoleiste. */
    private static void meldeTurnierstartAnlage(String oid, int anzahl, PtmOnlineAuftraege.SynchronerVersand versand) {
        int angelegt = versand.anwendung().angelegt();
        if (angelegt > 0) {
            PtmOnlineAktivitaeten.erledigt(oid, I18n.get("sidebar.ptmonline.turnierstart_angelegt", angelegt),
                    Bedeutung.NENNENSWERT);
        }
        if (versand.stopp().spaeterErneut()) {
            PtmOnlineAktivitaeten.gestoert(oid, Kanal.VERSAND, PtmOnlineVersandBericht.grund(versand.stopp()), null,
                    anzahl - angelegt);
        } else if (versand.stopp() == VersandStopp.FERTIG) {
            PtmOnlineAktivitaeten.erreicht(oid, Kanal.VERSAND);
        }
    }

    /**
     * Folgerunde: Ist das Turnier online nicht laufend (dort zurückgesetzt, E-23, oder abgeschlossen), nimmt dieser
     * ausdrückliche Rundenstart es wieder auf – ohne Rückfragen, bei pausiertem Sync erst beim Fortsetzen. Sonst
     * {@code null}: kein Start nötig, oder der Online-Status ist (noch) unbekannt.
     */
    private static @Nullable Turnierbeginn wiederaufnahme(PtmOnlineRegistrationMapping mapping, boolean pausiert)
            throws GenerateException {
        Optional<String> onlineStatus = mapping.getOnlineStatus();
        if (onlineStatus.filter(ONLINE_STATUS_WIEDERAUFZUNEHMEN::contains).isEmpty()) {
            return null;
        }
        logger.info("PTM-Online: Turnier online '{}', neuer Rundenstart nimmt es wieder auf", onlineStatus.get());
        return new Turnierbeginn(!pausiert, false, true, false);
    }

    /**
     * Start-Entscheidung zum Rundenstart.
     *
     * @param startSenden    {@code running} sofort senden; bei pausiertem Sync nur auf Wunsch, sonst bleibt der Start
     *                       ausstehend bis zum Fortsetzen
     * @param trotzBefunden  trotz fehlender Meldungen oder Ausschlussgründe gestartet (wird protokolliert)
     * @param wiederaufnahme ein online zurückgesetztes oder abgeschlossenes Turnier wird wieder aufgenommen: der
     *                       Live-Stand wird danach komplett neu übertragen, weil der Start ungesendete Aufträge verwirft
     * @param trotzPause     Start bei pausiertem Sync: {@code running} geht allein vor älteren Aufträgen hinaus
     */
    private record Turnierbeginn(boolean startSenden, boolean trotzBefunden, boolean wiederaufnahme,
            boolean trotzPause) {
    }

    /**
     * Gelesener Teilnahme-Stand der Meldeliste.
     *
     * @param meleeTeams Teamzuordnung bei Mêlée-Anmeldung, sonst leer
     */
    private record Teilnahme(PtmOnlineStatusAuftrag status, List<MeleeTeamDto> meleeTeams) {
    }

    private static Teilnahme leseTeilnahme(PtmOnlineVerbindung verbindung, Set<Integer> alleTeamNummern,
            Set<Integer> aktiveTeamNummern, Set<Integer> ausgestiegeneTeamNummern) throws GenerateException {
        MeldelisteZiel ziel = verbindung.ziel();
        String tournamentId = verbindung.tournamentId();
        PtmOnlineStatusAuftrag status = statusAuftrag(ziel, tournamentId,
                lokaleMeldungen(ziel, alleTeamNummern, aktiveTeamNummern, ausgestiegeneTeamNummern));
        if (!(ziel instanceof MeleeAnmeldungZiel melee)) {
            return new Teilnahme(status, List.of());
        }
        return new Teilnahme(status, meleeTeams(tournamentId, teamUuidProNr(verbindung.meldeliste()),
                MeleeTeilnahme.zeilenProTeam(melee.leseMeleeZeilen(), spielerProTeam(verbindung.meldeliste())),
                lokaleUuids(melee, melee.leseMeleeZeilen().stream().map(zeile -> zeile.zeile() + 1).toList()),
                verbindung.mapping().getOnlineIdsProUuid()));
    }

    /**
     * @param beginn    nur bei Turnierstart oder Wiederaufnahme
     * @param teilnahme {@code null} bei pausiertem Sync
     */
    private static void erfasseAuftraege(WorkingSpreadsheet ws, PtmOnlineVerbindung verbindung,
            @Nullable Turnierbeginn beginn, @Nullable Teilnahme teilnahme) throws GenerateException {
        PtmOnlineRegistrationMapping mapping = verbindung.mapping();
        String tournamentId = verbindung.tournamentId();
        AuftragsBestand bestand = PtmOnlineAuftraege.bestand(ws, mapping, verbindung.spieltagNr());
        if (beginn != null) {
            erfasseStart(bestand, mapping, tournamentId, beginn);
        }
        if (teilnahme != null) {
            Map<String, String> onlineIds = mapping.getOnlineIdsProUuid();
            PtmOnlineAuftraege.teilnahme(bestand, tournamentId, teilnahme.status().eintraege(),
                    onlineIds, mapping.getExecutionRevisionenProUuid());
            PtmOnlineAuftraege.meleeTeams(bestand, tournamentId, teilnahme.meleeTeams());
            PtmOnlineLiveBeobachter.teilnahmeErfasst(ws.getWorkingSpreadsheetDocument(), mapping, teilnahme.status(),
                    onlineIds);
        }
        PtmOnlineAuftraege.speichern(bestand, mapping);
        PtmOnlineLiveBeobachter.anstossen(ws.getWorkingSpreadsheetDocument());
    }

    private static void erfasseStart(AuftragsBestand bestand, PtmOnlineRegistrationMapping mapping,
            String tournamentId, Turnierbeginn beginn) throws GenerateException {
        Instant lokalerStart = Instant.now();
        mapping.setRunningAusstehendSeit(lokalerStart);
        if (!beginn.startSenden()) {
            return;
        }
        String grund = I18n.get("ptmonline.auftrag.verworfen.turnierstart");
        List<SyncAuftrag> verworfen = beginn.trotzPause()
                ? PtmOnlineAuftraege.startTrotzPause(bestand, tournamentId, lokalerStart, grund)
                : PtmOnlineAuftraege.start(bestand, tournamentId, lokalerStart, grund);
        if (!verworfen.isEmpty()) {
            logger.info("PTM-Online: {} ungesendete Aufträge beim Turnierstart verworfen", verworfen.size());
        }
        if (beginn.wiederaufnahme()) {
            // Verworfene oder abgelehnte Runden-/Ranglistenaufträge: nächste Erfassung überträgt alles neu.
            PtmOnlineLiveSync.vergessen(bestand, tournamentId);
        }
        // Nach running, damit der Start der erste Schreibvorgang bleibt (KP-05).
        if (beginn.trotzBefunden()) {
            PtmOnlineAuftraege.entscheidungen(bestand, tournamentId,
                    List.of(new KonfliktSammlung.Protokoll(Entscheidung.TROTZDEM_STARTEN, null, null)));
        }
    }

    /**
     * Pausierter Sync vor der ersten Runde (P-58): Die Online-Anmeldung bliebe offen. Auf Wunsch wird trotz Pause nur
     * der Übergang zu {@code running} gesendet; alle übrigen Übertragungen bleiben pausiert. Sonst bleibt
     * {@code running} ausstehend und wird beim Fortsetzen zuerst gesendet.
     *
     * @return {@code true}, wenn {@code running} sofort gesendet werden soll
     */
    private static boolean nurStartSendenTrotzPause(XComponentContext ctx) {
        return MessageBox.from(ctx, MessageBoxTypeEnum.WARN_YES_NO)
                .caption(I18n.get("ptmonline.frage.pause_start.titel"))
                .message(I18n.get("ptmonline.frage.pause_start")).show() == MessageBoxResult.YES;
    }

    /**
     * Teilnahme und Setzposition je Meldung im Sync-Ziel. Ohne Mêlée entspricht jede Meldung einem Team der
     * Meldeliste. Bei Mêlée-Anmeldung sind die Online-Anmeldungen Einzelspieler: jeder erhält die Teilnahme
     * seines lokal gemischten Teams ({@link MeleeTeilnahme}). Gemeldet wird immer die lokale Setzposition – das
     * Turnierdokument ist Master, eine lokal leere Setzposition löscht die online gepflegte.
     */
    static List<LokaleOnlineMeldung> lokaleMeldungen(MeldelisteZiel ziel, Set<Integer> alle, Set<Integer> aktive,
            Set<Integer> ausgestiegen) {
        if (ziel instanceof MeleeAnmeldungZiel melee) {
            return MeleeTeilnahme.ermittle(melee.leseMeleeZeilen(), aktive, ausgestiegen);
        }
        Map<Integer, Integer> zeileProTeam = zeileProTeam(ziel);
        return alle.stream()
                .filter(zeileProTeam::containsKey)
                .map(teamNr -> teamMeldung(ziel, zeileProTeam.get(teamNr), teamNr,
                        OnlineTeilnahme.aus(aktive.contains(teamNr), ausgestiegen.contains(teamNr))))
                .toList();
    }

    private static LokaleOnlineMeldung teamMeldung(MeldelisteZiel ziel, int zeile, int teamNr,
            OnlineTeilnahme teilnahme) {
        OptionalInt setzposition = ziel.getSetzpositionAusZeile(zeile);
        return new LokaleOnlineMeldung(zeile, teilnahme, setzposition.isPresent() ? setzposition.getAsInt() : null,
                teamNr);
    }

    /**
     * Mêlée-Teams mit den Online-IDs ihrer Spieler (KP-18). Die Team-UUID ist die der Meldeliste (Nr-Zelle); sie bleibt
     * beim Team, wenn sich Nummer, Name oder Mitglieder ändern. Spieler ohne Online-Zuordnung fehlen, Teams ohne einen
     * zugeordneten Spieler entfallen.
     *
     * @param teamUuidProNr Team-UUID der Meldeliste je aktueller Team-Nr
     * @param zeilenProTeam Mêlée-Zeilen (1-basiert) je Team-Nr
     * @param uuidProZeile  Mêlée-UUID je Zeile der Mêlée-Anmeldung
     * @param onlineIds     Online-ID je Mêlée-UUID
     */
    static List<MeleeTeamDto> meleeTeams(String tournamentId, Map<Integer, String> teamUuidProNr,
            Map<Integer, List<Integer>> zeilenProTeam, Map<Integer, String> uuidProZeile, Map<String, String> onlineIds) {
        List<MeleeTeamDto> teams = new ArrayList<>();
        zeilenProTeam.forEach((teamNr, zeilen) -> {
            List<String> registrationIds = zeilen.stream().map(uuidProZeile::get).filter(Objects::nonNull)
                    .map(onlineIds::get).filter(Objects::nonNull).distinct().toList();
            if (!registrationIds.isEmpty()) {
                String teamUuid = teamUuidProNr.getOrDefault(teamNr, meleeTeamUuid(tournamentId, teamNr));
                teams.add(new MeleeTeamDto(teamUuid, registrationIds));
            }
        });
        return teams;
    }

    /** Team-UUID der Meldeliste (Nr-Zelle) je aktueller Team-Nr. */
    static Map<Integer, String> teamUuidProNr(MeldelisteZiel meldeliste) throws GenerateException {
        Map<Integer, Integer> zeileProTeam = zeileProTeam(meldeliste);
        Map<Integer, String> uuidProZeile;
        try {
            uuidProZeile = meldeliste.leseLokaleUuids(zeileProTeam.values());
        } catch (MeldelisteZiel.MeldelisteSchreibException e) {
            throw new GenerateException(e.getMessage());
        }
        Map<Integer, String> ergebnis = new LinkedHashMap<>();
        zeileProTeam.forEach((teamNr, zeile) -> {
            String uuid = uuidProZeile.get(zeile);
            if (uuid != null) {
                ergebnis.put(teamNr, uuid);
            }
        });
        return ergebnis;
    }

    /**
     * Nur Rückfall für eine Meldung ohne Team-UUID (Meldeliste noch nicht aktualisiert): aus der Nummer abgeleitet und
     * daher nicht stabil gegen „Teamnummer ändern“.
     */
    static String meleeTeamUuid(String tournamentId, int teamNr) {
        return UUID.nameUUIDFromBytes(("ptm-melee-team|" + tournamentId + "|" + teamNr)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    static Map<Integer, List<MeldelisteSpielerDaten>> spielerProTeam(MeldelisteZiel meldeliste) {
        Map<Integer, List<MeldelisteSpielerDaten>> ergebnis = new LinkedHashMap<>();
        for (MeldelisteSpielerDaten spieler : meldeliste.leseAlleSpielerRoh()) {
            int teamNr = meldeliste.getTeamNrAusZeile(spieler.zeile1Basiert());
            if (teamNr > 0) {
                ergebnis.computeIfAbsent(teamNr, ignored -> new ArrayList<>()).add(spieler);
            }
        }
        return ergebnis;
    }

    /**
     * Pausierter Sync: die Spielrunde entsteht normal, aber ohne Rückfrage, Online-Start und Status-Push. Ist der
     * Zustand nicht lesbar, wird wie bisher synchronisiert.
     */
    static boolean istSyncAktiv(PtmOnlineRegistrationMapping mapping) {
        try {
            if (mapping.istPausiert()) {
                logger.info("PTM-Online: Sync pausiert, Rundenstart-Abgleich übersprungen");
                return false;
            }
        } catch (GenerateException e) {
            logger.warn("PTM-Online: Pausenzustand nicht lesbar, synchronisiere", e);
        }
        return true;
    }

    /**
     * Verbindungsdaten des Dokuments, leer wenn nicht verbunden. Nicht lesbare Verbindungsdaten werden gemeldet und
     * wie „nicht verbunden“ behandelt – der Online-Abgleich darf den Turnierbetrieb nie blockieren.
     */
    private static Optional<PtmOnlineVerbindung> verbindung(WorkingSpreadsheet ws, TurnierSystem ts) {
        try {
            return PtmOnlineVerbindung.ermitteln(ws, ts);
        } catch (GenerateException e) {
            logger.error("PTM-Online: Verbindungsdaten lesen fehlgeschlagen", e);
            zeigeFehlerSammlung(ws.getxContext(), List.of(e.getMessage()));
            return Optional.empty();
        }
    }

    /**
     * Vorabcheck vor der ersten Runde (E-04, E-05, KP-05, A-29): Die Turnierleitung bestätigt ausdrücklich, dass mit der
     * Runde die Online-Anmeldung geschlossen wird – mit der Liste bestätigter Online-Meldungen, die in der Meldeliste
     * fehlen, und den offenen Ausschlussgründen (Konto doppelt angemeldet, online storniert trotz Check-in,
     * unvollständige Teams, Mêlée-Spieler ohne Team) und Spielern mit unvollständigem Namen. Die lokalen Gründe kennt
     * das Dokument auch ohne Netz. Ist PTM-Online nicht erreichbar, nennt die Rückfrage den letzten erfolgreichen Abgleich; die Bestätigung wird im
     * Sync-Zustand protokolliert (P-25). Übernommen hat bereits der Pflichtabruf ({@link #uebernimmOnlineAenderungen});
 * war PTM-Online dafür nicht erreichbar, klärt diese Rückfrage, ob ohne ihn gestartet wird.
     * <p>
     * Ohne Befund und bei online bereits geschlossener Anmeldung entfällt die Rückfrage: Der Start schließt dann nichts
     * mehr, worauf hinzuweisen wäre (E-23).
     *
     * @return ob trotz fehlender Meldungen oder offener Ausschlussgründe gestartet wird; ohne Bestätigung wird die
     *         Runde abgebrochen
     */
    private static boolean vorabcheckBestaetigt(XComponentContext ctx, PtmOnlineVerbindung verbindung)
            throws GenerateException {
        PtmOnlineRegistrationMapping mapping = verbindung.mapping();
        MessageBoxResult antwort;
        boolean befunde;
        List<NamensPruefung.Befund> unvollstaendig = NamensPruefung.pruefe(verbindung.ziel());
        try {
            RegistrationImportTask.Vorabcheck check = RegistrationImportTask.pruefeVorTurnierstart(
                    verbindung.config(), mapping, verbindung.tournamentId(), verbindung.ziel());
            // Nach der Prüfung: sie hat die Doppelbelegungen eines Kontos aktualisiert.
            List<String> ausschluss = RegistrationImportTask.lokaleAusschlussgruende(mapping, verbindung.ziel());
            befunde = !check.fehlend().isEmpty() || !ausschluss.isEmpty() || !unvollstaendig.isEmpty();
            if (!brauchtStartRueckfrage(befunde, check.anmeldungOnlineGeschlossen())) {
                logger.info("PTM-Online: Vorabcheck ohne Befund, Anmeldung online geschlossen – Start ohne Rückfrage");
                return false;
            }
            antwort = MessageBox.from(ctx, MessageBoxTypeEnum.WARN_YES_NO).caption(vorabcheckTitel(befunde))
                    .message(vorabcheckText(check.fehlend(), ausschluss, unvollstaendig)).show();
        } catch (IOException e) {
            logger.warn("PTM-Online: Online-Meldungen vor Turnierstart nicht prüfbar", e);
            Optional<Instant> letzterSync = mapping.getLastSync();
            String offline = I18n.get("ptmonline.frage.turnierstart_offline", netzwerkFehlerText(e),
                    letzterSync.map(PtmOnlineSpielrundeSync::zeitpunktText)
                            .orElse(I18n.get("ptmonline.letzter_sync.nie")));
            List<String> lokaleGruende = RegistrationImportTask.lokaleAusschlussgruende(mapping, verbindung.ziel());
            String gruende = befundText(List.of(), lokaleGruende, unvollstaendig);
            befunde = !gruende.isEmpty();
            antwort = MessageBox.from(ctx, MessageBoxTypeEnum.WARN_YES_NO)
                    .caption(I18n.get("ptmonline.frage.fehlende_meldungen.titel"))
                    .message(befunde ? gruende + "\n\n" + offline : offline)
                    .show();
            if (antwort == MessageBoxResult.YES) {
                mapping.protokolliereOfflineBestaetigung(Instant.now(), letzterSync.orElse(null));
            }
        } catch (InterruptedException e) {
            logger.debug("PTM-Online: Prüfung vor Turnierstart abgebrochen", e);
            throw SheetRunner.verarbeitungAbgebrochen();
        }
        if (antwort != MessageBoxResult.YES) {
            throw SheetRunner.verarbeitungAbgebrochen();
        }
        return befunde;
    }

    /**
     * Vor jeder weiteren Runde (E-52, Q9): Liegen noch offene Ergebnismeldungen vor – zu prüfen, strittig oder auf den
     * Gegner wartend –, fragt PTM nach, statt die Auslosung zu sperren. Wer trotzdem auslost: Meldungen, die auf den
     * Gegner warten, gelten danach als bestätigt (PTM-Online, sobald die neue Runde ankommt) und werden bei leerer
     * Ergebniszelle in die alte Runde eingetragen; strittige bleiben in der Konfliktliste. Ist PTM-Online nicht
     * erreichbar, wird ohne Rückfrage ausgelost – eine Prüfung ohne Stand hielte die Turnierleitung nur auf.
     */
    private static void offeneErgebnismeldungenBestaetigt(XComponentContext ctx, PtmOnlineVerbindung verbindung)
            throws GenerateException {
        ErgebnismeldungenDto abruf;
        try {
            abruf = new TournamentSyncClient(verbindung.config().baseUrl(), verbindung.config().apiKey())
                    .fetchErgebnismeldungen(verbindung.tournamentId());
        } catch (IOException e) {
            logger.warn("PTM-Online: Offene Ergebnismeldungen vor der nächsten Runde nicht prüfbar", e);
            return;
        } catch (InterruptedException e) {
            logger.debug("PTM-Online: Prüfung der Ergebnismeldungen vor der nächsten Runde abgebrochen", e);
            throw SheetRunner.verarbeitungAbgebrochen();
        }
        OffeneErgebnismeldungen offen = OffeneErgebnismeldungen.aus(abruf);
        if (offen.keine()) {
            return;
        }
        MessageBoxResult antwort = MessageBox.from(ctx, MessageBoxTypeEnum.WARN_YES_NO)
                .caption(I18n.get("ptmonline.frage.offene_ergebnismeldungen.titel"))
                .message(I18n.get("ptmonline.frage.offene_ergebnismeldungen", offen.gesamt(), offen.strittig(),
                        offen.wartenAufGegner()))
                .show();
        if (antwort != MessageBoxResult.YES) {
            throw SheetRunner.verarbeitungAbgebrochen();
        }
        logger.info("PTM-Online: Nächste Runde trotz {} offener Ergebnismeldungen ausgelost ({} strittig, {} warten auf "
                + "den Gegner)", offen.gesamt(), offen.strittig(), offen.wartenAufGegner());
    }

    /**
     * Zahl der offenen Ergebnismeldungen für die Rückfrage vor der nächsten Runde. Nur bei eingeschalteter
     * Ergebnismeldung; ohne sie liefert PTM-Online keine Meldungen.
     */
    record OffeneErgebnismeldungen(int gesamt, int strittig, int wartenAufGegner) {

        static OffeneErgebnismeldungen aus(ErgebnismeldungenDto abruf) {
            if (!abruf.enabled()) {
                return new OffeneErgebnismeldungen(0, 0, 0);
            }
            int strittig = (int) abruf.reports().stream().filter(ErgebnismeldungDto::istStrittig).count();
            int warten = Math.max(abruf.awaitingOpponentCount(), 0);
            return new OffeneErgebnismeldungen(abruf.reports().size() + warten, strittig, warten);
        }

        boolean keine() {
            return gesamt == 0;
        }
    }

    /**
     * Ohne gesperrte Meldungen (P-30, P-42): Doppelbelegung eines Kontos, solange nicht als verschiedene Personen
     * aufgelöst, und unvollständige Teams. Eingecheckt bleiben sie, nur ausgelost werden sie nicht; die
     * Turnierleitung erfährt, welche Meldungen warum fehlen. Ohne Verbindung oder bei Mêlée-Anmeldung (die Teams
     * entstehen lokal) unverändert.
     */
    public static TeamMeldungen ohneGesperrte(WorkingSpreadsheet ws, TurnierSystem ts, TeamMeldungen meldungen) {
        Map<Integer, String> gesperrt = gesperrteNummern(ws, ts);
        if (gesperrt.isEmpty()) {
            return meldungen;
        }
        List<String> entfernt = new ArrayList<>();
        TeamMeldungen auslosbar = ohne(meldungen, gesperrt, entfernt);
        zeigeGesperrte(ws.getxContext(), entfernt);
        return auslosbar;
    }

    /**
     * Meldungen ohne die gesperrten Nummern, Reihenfolge unverändert.
     *
     * @param entfernt erhält den Grund je entfernter Meldung
     */
    static TeamMeldungen ohne(TeamMeldungen meldungen, Map<Integer, String> gesperrt, List<String> entfernt) {
        TeamMeldungen auslosbar = new TeamMeldungen();
        for (Team team : meldungen.teams()) {
            String grund = gesperrt.get(team.getNr());
            if (grund == null) {
                auslosbar.addTeamWennNichtVorhanden(team);
            } else {
                entfernt.add(grund);
            }
        }
        return entfernt.isEmpty() ? meldungen : auslosbar;
    }

    /** Wie {@link #ohneGesperrte(WorkingSpreadsheet, TurnierSystem, TeamMeldungen)} für Supermêlée-Spieler. */
    public static SpielerMeldungen ohneGesperrte(WorkingSpreadsheet ws, TurnierSystem ts, SpielerMeldungen meldungen) {
        Map<Integer, String> gesperrt = gesperrteNummern(ws, ts);
        List<String> entfernt = new ArrayList<>();
        for (Spieler spieler : new ArrayList<>(meldungen.spieler())) {
            String grund = gesperrt.get(spieler.getNr());
            if (grund != null) {
                meldungen.removeSpieler(spieler);
                entfernt.add(grund);
            }
        }
        zeigeGesperrte(ws.getxContext(), entfernt);
        return meldungen;
    }

    /** Gesperrte Team- bzw. Spielernummern mit Grund; leer ohne Verbindung und bei Mêlée-Anmeldung. */
    static Map<Integer, String> gesperrteNummern(WorkingSpreadsheet ws, TurnierSystem ts) {
        Optional<PtmOnlineVerbindung> verbindung = verbindung(ws, ts);
        if (verbindung.isEmpty() || verbindung.get().ziel() instanceof MeleeAnmeldungZiel) {
            return Map.of();
        }
        MeldelisteZiel ziel = verbindung.get().ziel();
        Map<Integer, String> nummern = new LinkedHashMap<>();
        try {
            RegistrationImportTask.gesperrteZeilen(verbindung.get().mapping(), ziel)
                    .forEach((zeile, grund) -> nummern.put(ziel.getTeamNrAusZeile(zeile), grund));
        } catch (GenerateException e) {
            // Die Auslosung darf an PTM-Online nie scheitern: ohne lesbaren Stand wird nichts gesperrt.
            logger.error("PTM-Online: gesperrte Meldungen nicht ermittelbar, Auslosung ohne Sperre", e);
            return Map.of();
        }
        nummern.remove(-1);
        return nummern;
    }

    private static void zeigeGesperrte(XComponentContext ctx, List<String> entfernt) {
        if (entfernt.isEmpty()) {
            return;
        }
        logger.info("PTM-Online: {} gesperrte Meldungen nicht ausgelost", entfernt.size());
        MessageBox.from(ctx, MessageBoxTypeEnum.WARN_OK).caption(I18n.get("ptmonline.auslosung.gesperrt.titel"))
                .message(I18n.get("ptmonline.auslosung.gesperrt", namensListe(entfernt))).show();
    }

    /**
     * Rückfrage vor dem Start nur bei einem Befund oder solange online noch angemeldet werden kann – dann schließt der
     * Start die Anmeldung, und die Turnierleitung muss das bestätigen (E-23).
     */
    static boolean brauchtStartRueckfrage(boolean befunde, boolean anmeldungOnlineGeschlossen) {
        return befunde || !anmeldungOnlineGeschlossen;
    }

    /** Titel der Startrückfrage: „Online-Meldungen fehlen“ nur bei einem Befund, sonst „Turnier starten“. */
    static String vorabcheckTitel(boolean befunde) {
        return I18n.get(befunde ? "ptmonline.frage.fehlende_meldungen.titel" : "ptmonline.frage.turnierstart.titel");
    }

    /**
     * Text der Startrückfrage: ohne Befunde die schlichte Bestätigung, sonst fehlende Meldungen, Ausschlussgründe und
     * Spieler, die wegen unvollständiger Namen online fehlen – ausgelost werden sie trotzdem.
     */
    static String vorabcheckText(List<String> fehlend, List<String> ausschluss,
            List<NamensPruefung.Befund> unvollstaendig) {
        if (ausschluss.isEmpty() && unvollstaendig.isEmpty()) {
            return fehlend.isEmpty() ? I18n.get("ptmonline.frage.turnierstart")
                    : I18n.get("ptmonline.frage.fehlende_meldungen", fehlend.size(), namensListe(fehlend));
        }
        return I18n.get("ptmonline.frage.vorabcheck", befundText(fehlend, ausschluss, unvollstaendig));
    }

    private static String befundText(List<String> fehlend, List<String> ausschluss,
            List<NamensPruefung.Befund> unvollstaendig) {
        List<String> abschnitte = new ArrayList<>();
        if (!fehlend.isEmpty()) {
            abschnitte.add(I18n.get("ptmonline.vorabcheck.fehlend", fehlend.size(), namensListe(fehlend)));
        }
        if (!ausschluss.isEmpty()) {
            abschnitte.add(I18n.get("ptmonline.vorabcheck.ausschluss", namensListe(ausschluss)));
        }
        if (!unvollstaendig.isEmpty()) {
            abschnitte.add(I18n.get("ptmonline.namen.nicht_uebertragen",
                    NamensPruefung.liste(unvollstaendig, MAX_NAMEN_IN_RUECKFRAGE, "\n")));
        }
        return String.join("\n\n", abschnitte);
    }

    private static String zeitpunktText(Instant zeitpunkt) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault())
                .format(zeitpunkt);
    }

    private static String namensListe(List<String> namen) {
        if (namen.size() <= MAX_NAMEN_IN_RUECKFRAGE) {
            return String.join("\n", namen);
        }
        return String.join("\n", namen.subList(0, MAX_NAMEN_IN_RUECKFRAGE)) + "\n…";
    }

    /**
     * Teilnahme und Setzposition aller lokalen Meldungen mit ihren lokalen UUIDs (fehlende werden angelegt). Läuft im
     * SheetRunner; der daraus erzeugte Auftrag braucht das Dokument nicht mehr.
     */
    static PtmOnlineStatusAuftrag statusAuftrag(MeldelisteZiel ziel, String tournamentId,
            List<LokaleOnlineMeldung> meldungen) throws GenerateException {
        Map<Integer, String> uuidProZeile = lokaleUuids(ziel, meldungen.stream()
                .map(LokaleOnlineMeldung::zeile1Basiert).filter(zeile -> zeile > 0).toList());
        List<PtmOnlineStatusAuftrag.Eintrag> eintraege = new ArrayList<>();
        for (LokaleOnlineMeldung meldung : meldungen) {
            String uuid = uuidProZeile.get(meldung.zeile1Basiert());
            if (uuid != null) {
                eintraege.add(new PtmOnlineStatusAuftrag.Eintrag(uuid, meldung.teilnahme(), meldung.seedingPosition(),
                        meldung.teamNummer()));
            }
        }
        return new PtmOnlineStatusAuftrag(tournamentId, eintraege);
    }

    static Map<Integer, Integer> zeileProTeam(MeldelisteZiel ziel) {
        Map<Integer, Integer> ergebnis = new LinkedHashMap<>();
        for (MeldelisteSpielerDaten spieler : ziel.leseAlleSpielerRoh()) {
            int teamNr = ziel.getTeamNrAusZeile(spieler.zeile1Basiert());
            if (teamNr > 0) {
                ergebnis.putIfAbsent(teamNr, spieler.zeile1Basiert());
            }
        }
        return ergebnis;
    }

    /** Lokale UUIDs der Zeilen in einem Block; fehlende werden angelegt. */
    static Map<Integer, String> lokaleUuids(MeldelisteZiel ziel, Collection<Integer> zeilen1Basiert)
            throws GenerateException {
        try {
            return ziel.getOderErzeugeLokaleUuids(zeilen1Basiert);
        } catch (MeldelisteZiel.MeldelisteSchreibException e) {
            throw new GenerateException(e.getMessage());
        }
    }

    private static String netzwerkFehlerText(Exception e) {
        if (e instanceof PtmOnlineHttpException http && http.istBindungAbgeloest()) {
            return I18n.get("ptmonline.fehler.bindung_abgeloest");
        }
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    static void zeigeFehlerSammlung(XComponentContext ctx, List<String> fehler) {
        LoMainThread.post(ctx, () -> MessageBox.from(ctx, MessageBoxTypeEnum.WARN_OK)
                .caption(I18n.get("ptmonline.fehler.titel"))
                .message(I18n.get("ptmonline.fehler.rundenstart_abgleich", String.join("\n", fehler)))
                .show());
    }
}
