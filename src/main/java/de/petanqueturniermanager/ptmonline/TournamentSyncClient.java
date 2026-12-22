/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.AuftragsSender;
import de.petanqueturniermanager.ptmonline.auftrag.versand.SyncAntwort;
import de.petanqueturniermanager.ptmonline.dto.AnmeldungsAbruf;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungenDto;
import de.petanqueturniermanager.ptmonline.dto.KonfliktListeDto;
import de.petanqueturniermanager.ptmonline.dto.LiveMatchDto;
import de.petanqueturniermanager.ptmonline.dto.LiveKoWinnerDto;
import de.petanqueturniermanager.ptmonline.dto.LiveRankingEntryDto;
import de.petanqueturniermanager.ptmonline.dto.MeleeTeamDto;
import de.petanqueturniermanager.ptmonline.dto.NeueOnlineAnmeldung;
import de.petanqueturniermanager.ptmonline.dto.PersonDto;
import de.petanqueturniermanager.ptmonline.dto.RegistrationDto;
import de.petanqueturniermanager.ptmonline.dto.RegistrationResultDto;
import de.petanqueturniermanager.ptmonline.dto.ServerZuordnungDto;
import de.petanqueturniermanager.ptmonline.dto.SpieleinstellungenDto;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.ptmonline.dto.SyncStandDto;
import de.petanqueturniermanager.timer.TimerState;
import de.petanqueturniermanager.timer.TimerZustand;

/**
 * Client fuer die PTM-Online REST-API: legt Turniere an und gleicht Anmeldungen/Ergebnisse
 * zwischen dem lokalen Turnierdokument und PTM-Online bidirektional ab. Benoetigt einen von einem
 * PTM-Online-Administrator freigeschalteten API-Schluessel (siehe
 * {@link de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher}).
 */
public class TournamentSyncClient extends PtmOnlineHttpClient implements AuftragsSender {

    /**
     * Protokollversion dieses PTM: Schreibaufträge tragen Auftrags-ID und Schreibzähler (T-19, T-23). PTM-Online
     * speichert sie mit der Bindung und verlangt danach beides.
     */
    static final int PROTOKOLL_VERSION = 2;

    private static final Logger logger = LogManager.getLogger(TournamentSyncClient.class);

    /** Grenzen des Online-Timers (99:59, Bezeichnung bis 60 Zeichen); darüber lehnt PTM-Online ab. */
    private static final long TIMER_MAX_SEKUNDEN = 99L * 60 + 59;
    private static final int TIMER_LABEL_MAX = 60;
    private static final String TIMER_ZUSTAND = "state";
    private static final String TIMER_LAEUFT = "running";
    private static final String TIMER_RESTZEIT = "remainingSec";
    private static final String TIMER_HINTERGRUNDFARBE = "backgroundColor";
    /** Format der Hintergrundfarbe, das PTM-Online annimmt ({@code #rrggbb}). */
    private static final Pattern TIMER_FARBE = Pattern.compile("#[0-9a-fA-F]{6}");

    /** Liegt nach jedem {@code updated_at}: der Anmeldeabruf liefert damit nur den Turnierzustand. */
    static final Instant NACH_ALLEN_ANMELDUNGEN = Instant.parse("9999-12-31T00:00:00Z");

    public TournamentSyncClient(String baseUrl, String apiKey) {
        super(baseUrl, apiKey);
    }

    /** Client für alle schreibenden Aufrufe eines konkret gebundenen Turnierdokuments. */
    public TournamentSyncClient(String baseUrl, String apiKey, String syncDocumentId, String leaseToken) {
        super(HttpClient.newBuilder().connectTimeout(STANDARD_TIMEOUT).build(), baseUrl, apiKey, syncDocumentId,
                leaseToken);
    }

    /**
     * Lesender Client mit kurzem Zeitlimit für Abfragen, auf die der Turnierbetrieb warten muss (Rückfrage vor dem
     * Turnierstart): bei schlechtem Netz lieber schnell ohne Online-Daten weiter als lange blockieren.
     */
    public static TournamentSyncClient mitKurzemTimeout(String baseUrl, String apiKey, Duration timeout) {
        return new TournamentSyncClient(HttpClient.newBuilder().connectTimeout(timeout).build(), baseUrl, apiKey,
                timeout);
    }

    private TournamentSyncClient(HttpClient httpClient, String baseUrl, String apiKey, Duration timeout) {
        super(httpClient, baseUrl, apiKey, null, null, timeout);
    }

    /**
     * Gebundener Client mit kurzem Zeitlimit für Schreibaufträge, auf die der Turnierstart warten muss: bei schlechtem
     * Netz lieber schnell ohne Online-Anlage weiter als lange blockieren.
     */
    static TournamentSyncClient gebundenMitKurzemTimeout(String baseUrl, String apiKey, String syncDocumentId,
            String leaseToken, Duration timeout) {
        return new TournamentSyncClient(HttpClient.newBuilder().connectTimeout(timeout).build(), baseUrl, apiKey,
                syncDocumentId, leaseToken, timeout);
    }

    private TournamentSyncClient(HttpClient httpClient, String baseUrl, String apiKey, String syncDocumentId,
            String leaseToken, Duration timeout) {
        super(httpClient, baseUrl, apiKey, syncDocumentId, leaseToken, timeout);
    }

    TournamentSyncClient(HttpClient httpClient, String baseUrl, String apiKey) {
        super(httpClient, baseUrl, apiKey);
    }

    /** Gebundener Client mit eigenem {@link HttpClient} (Tests). */
    TournamentSyncClient(HttpClient httpClient, String baseUrl, String apiKey, String syncDocumentId,
            String leaseToken) {
        super(httpClient, baseUrl, apiKey, syncDocumentId, leaseToken);
    }

    /**
     * Listet die Turniere, die der Besitzer des aktiven API-Keys verwalten darf (Owner oder
     * Editor) - Grundlage für die Auswahlliste "Mit Online-Turnier verbinden".
     */
    public List<OnlineTournamentDto> listTournaments() throws IOException, InterruptedException {
        JsonObject payload = leseAntwort(get("/api/sync/tournaments"));

        List<OnlineTournamentDto> turniere = new ArrayList<>();
        for (var element : pflichtArray(payload, "tournaments")) {
            turniere.add(GSON.fromJson(element, OnlineTournamentDto.class));
        }
        return turniere;
    }

    /**
     * Verbindet das lokale Dokument mit einem bestehenden Online-Turnier (setzt serverseitig
     * {@code document_managed = 1}, ohne sonstige Metadaten zu ändern). Eine neue Bindung beginnt mit Schreibzähler
     * 0; die Wiederholung derselben Verbindung ({@code connectRequestId}) liefert den aktuellen Zählerstand (P-22).
     *
     * @param connectRequestId stabile ID dieses Verbindungsversuchs, vor dem Senden gespeichert
     * @param wiederherstellung ausdrückliche Bestätigung, ein bereits laufendes Turnier mit diesem Dokument
     *                          wiederherzustellen (E-03); ohne sie lehnt PTM-Online mit {@code recovery_required} ab
     */
    public SyncBindingDto connect(String tournamentId, String syncDocumentId, String leaseToken,
            String connectRequestId, boolean wiederherstellung) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("syncDocumentId", syncDocumentId);
        body.addProperty("leaseToken", leaseToken);
        body.addProperty("protocolVersion", PROTOKOLL_VERSION);
        body.addProperty("connectRequestId", connectRequestId);
        if (wiederherstellung) {
            body.addProperty("recovery", true);
        }
        HttpResponse<String> response = post("/api/sync/tournaments/" + encode(tournamentId) + "/connect", body.toString());
        return pruefeBindung(leseAntwort(response, SyncBindingDto.class), syncDocumentId);
    }

    private static SyncBindingDto pruefeBindung(SyncBindingDto binding, String syncDocumentId) throws IOException {
        if (binding == null || !binding.ok() || binding.syncDocumentId() == null
                || !syncDocumentId.equals(binding.syncDocumentId()) || binding.bindingRevision() < 1) {
            throw new IOException(I18n.get("ptmonline.fehler.server_ohne_dokumentbindung"));
        }
        return binding;
    }

    /**
     * Übernimmt ein Online-Turnier, das mit einem anderen Turnierdokument verbunden ist: das bisherige Dokument
     * verliert seine Bindung (Online-Turnier und Dokument sind immer 1:1 verbunden). {@code expectedBindingRevision}
     * stammt aus dem {@code document_bound}-Konflikt des vorangegangenen {@link #connect}.
     */
    public SyncBindingDto takeover(String tournamentId, String syncDocumentId, String leaseToken,
            long expectedBindingRevision, String takeoverRequestId, boolean wiederherstellung)
            throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("syncDocumentId", syncDocumentId);
        body.addProperty("leaseToken", leaseToken);
        body.addProperty("takeoverRequestId", takeoverRequestId);
        body.addProperty("expectedBindingRevision", expectedBindingRevision);
        body.addProperty("protocolVersion", PROTOKOLL_VERSION);
        if (wiederherstellung) {
            body.addProperty("recovery", true);
        }
        HttpResponse<String> response = post("/api/sync/tournaments/" + encode(tournamentId) + "/takeover",
                body.toString());
        return pruefeBindung(leseAntwort(response, SyncBindingDto.class), syncDocumentId);
    }

    /**
     * Holt den Anzeige-Schlüssel des Turniers (legt ihn beim ersten Abruf an). Mit ihm öffnet die Turnierseite
     * Spielplan und Rangliste ohne Anmeldung, z.&nbsp;B. auf einem Bildschirm vor Ort.
     */
    public String holeAnzeigeSchluessel(String tournamentId) throws IOException, InterruptedException {
        JsonObject payload = leseAntwort(post(turnierPfad(tournamentId) + "/display-link", "{}"));
        JsonElement schluessel = pflichtfeld(payload, "displayToken");
        if (!schluessel.isJsonPrimitive() || schluessel.getAsString().isBlank()) {
            throw unvollstaendigeAntwort("displayToken");
        }
        return schluessel.getAsString();
    }

    /**
     * Holt den Kurzlink zur Live-Turnierseite ({@code …/k/<code>}, legt ihn beim ersten Abruf an), zum Abtippen auf
     * einem Bildschirm vor Ort, etwa mit der Fernbedienung eines Fernsehers. Er führt zur selben Seite wie der lange
     * Link mit Anzeige-Schlüssel. Leer, wenn PTM-Online noch keine Kurzlinks kennt.
     */
    public Optional<String> holeKurzlink(String tournamentId) throws IOException, InterruptedException {
        JsonObject payload = leseAntwort(post(turnierPfad(tournamentId) + "/display-link", "{}"));
        JsonElement kurzlink = payload.get("shortUrl");
        if (kurzlink == null || !kurzlink.isJsonPrimitive() || kurzlink.getAsString().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(kurzlink.getAsString());
    }

    /**
     * Persönlicher Live-Link einer Meldung für ihren QR-Code (Turnierleitung im Turnierdokument). Ohne
     * {@code erneuern} der bestehende Link; mit {@code erneuern} ersetzt PTM-Online einen nicht wiederherstellbaren
     * und macht den alten ungültig.
     *
     * @throws PtmOnlineHttpException u.&nbsp;a. mit {@link PtmOnlineHttpException#istLiveAnsichtAus()},
     *                                {@link PtmOnlineHttpException#istMeldungNichtBestaetigt()} oder
     *                                {@link PtmOnlineHttpException#istLiveLinkNichtWiederherstellbar()}
     */
    public String holeLiveLink(String tournamentId, String registrationId, boolean erneuern)
            throws IOException, InterruptedException {
        String pfad = liveLinkPfad(tournamentId, registrationId);
        JsonObject payload = leseAntwort(erneuern ? post(pfad, "{}") : get(pfad));
        JsonElement url = pflichtfeld(payload, "url");
        if (!url.isJsonPrimitive() || url.getAsString().isBlank()) {
            throw unvollstaendigeAntwort("url");
        }
        return url.getAsString();
    }

    static String liveLinkPfad(String tournamentId, String registrationId) {
        return turnierPfad(tournamentId) + "/registrations/" + encode(registrationId) + "/live-link";
    }

    /**
     * Holt online eingegangene Anmeldungen eines Turniers, optional nur die seit {@code since}
     * geaenderten (fuer inkrementellen Abgleich).
     */
    public List<RegistrationDto> fetchRegistrations(String tournamentId, Instant since) throws IOException, InterruptedException {
        return fetchAbgleich(tournamentId, since).registrations();
    }

    /**
     * Wie {@link #fetchRegistrations}, zusätzlich mit der vollständigen Konfliktliste des Online-Turniers
     * (Doppelbelegungen von Konten und mögliche Dubletten, KP-06). Ein älterer Server ohne Konfliktliste liefert eine
     * leere.
     */
    public AnmeldungsAbruf fetchAbgleich(String tournamentId, Instant since) throws IOException, InterruptedException {
        String path = "/api/sync/tournaments/" + encode(tournamentId) + "/registrations";
        if (since != null) {
            path += "?since=" + encode(since.toString());
        }

        JsonObject payload = leseAntwort(get(path));

        List<RegistrationDto> registrations = new ArrayList<>();
        for (var element : pflichtArray(payload, "registrations")) {
            registrations.add(GSON.fromJson(element, RegistrationDto.class));
        }
        JsonElement konflikte = payload.get("conflicts");
        JsonElement stand = payload.get("tournament");
        return new AnmeldungsAbruf(registrations, konflikte != null && konflikte.isJsonObject()
                ? GSON.fromJson(konflikte, KonfliktListeDto.class) : KonfliktListeDto.leer(),
                stand != null && stand.isJsonObject() ? GSON.fromJson(stand, SyncStandDto.class) : null,
                leseCursor(payload));
    }

    /**
     * Der Cursor stammt von der Server-Uhr. Er – nicht die lokale Uhrzeit – ist der richtige {@code since}-Wert für
     * den nächsten Abruf: Geht die PC-Uhr vor, fielen Anmeldungen aus der Zwischenzeit sonst dauerhaft heraus.
     */
    private static Optional<Instant> leseCursor(JsonObject payload) {
        JsonElement cursor = payload.get("cursor");
        if (cursor == null || !cursor.isJsonPrimitive()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(cursor.getAsString()));
        } catch (DateTimeParseException e) {
            logger.warn("PTM-Online: Cursor {} nicht lesbar", cursor, e);
            return Optional.empty();
        }
    }

    /**
     * Zustand des Online-Turniers (Status, Anmeldeschluss, Online-Runden, Schreibzähler), ohne Anmeldungen: der
     * Abruf der Anmeldeliste mit einem Zeitpunkt weit in der Zukunft liefert nur den Turnierzustand – fest statt
     * relativ zur lokalen Uhr, die falsch gehen kann.
     */
    public SyncStandDto fetchSyncStand(String tournamentId) throws IOException, InterruptedException {
        String path = "/api/sync/tournaments/" + encode(tournamentId) + "/registrations?since="
                + encode(NACH_ALLEN_ANMELDUNGEN.toString());
        JsonElement stand = pflichtfeld(leseAntwort(get(path)), "tournament");
        if (!stand.isJsonObject()) {
            throw unvollstaendigeAntwort("tournament");
        }
        return GSON.fromJson(stand, SyncStandDto.class);
    }

    /** Serverseitig bekannte Zuordnungen lokale UUID ↔ Online-Anmeldung (T-21); braucht die Dokumentbindung. */
    public List<ServerZuordnungDto> fetchMapping(String tournamentId) throws IOException, InterruptedException {
        JsonObject payload = leseAntwort(get("/api/sync/tournaments/" + encode(tournamentId) + "/mapping"));
        List<ServerZuordnungDto> zuordnungen = new ArrayList<>();
        for (var element : pflichtArray(payload, "mappings")) {
            zuordnungen.add(GSON.fromJson(element, ServerZuordnungDto.class));
        }
        return zuordnungen;
    }

    /**
     * Offene Ergebnismeldungen von Spielern (E-27, E-28). Nur bei eingeschalteter Ergebnismeldung enthält die Antwort
     * Meldungen; sie nennt immer, ob die Meldung eingeschaltet ist und ob das Turnier läuft.
     */
    public ErgebnismeldungenDto fetchErgebnismeldungen(String tournamentId) throws IOException, InterruptedException {
        return leseAntwort(get(turnierPfad(tournamentId) + "/result-reports"), ErgebnismeldungenDto.class);
    }

    /**
     * Öffnet das Sofort-Signal des Turniers (WebSocket): PTM-Online meldet darüber jede Änderung mit ihrer Quelle,
     * siehe {@link PtmOnlineAenderungsKanal}. Nur ein gebundener Client (Dokumentbindung und Lease) wird angenommen.
     */
    CompletableFuture<WebSocket> oeffneAenderungsSignal(String tournamentId, WebSocket.Listener listener) {
        return oeffneWebSocket(aenderungsSignalPfad(tournamentId), listener);
    }

    static String aenderungsSignalPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/socket";
    }

    /** Sendet einen gezählten Schreibauftrag (siehe {@link PtmOnlineHttpClient#sendeAuftrag}). */
    @Override
    public SyncAntwort sende(SyncAuftrag auftrag) throws IOException, InterruptedException {
        return sendeAuftrag(auftrag);
    }

    // ── Pfade und Nutzlasten der Schreibaufträge ─────────────────────────────

    public static String trennenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/disconnect";
    }

    static String startPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/start";
    }

    static String abschlussPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/finish";
    }

    /**
     * Freigabelink des Online-Turniers.
     *
     * @param privat das Turnier ist privat; Teilnehmer öffnen seine Seite nur über den Freigabelink
     * @param aktiv  die Turnierseite ist für Teilnehmer erreichbar (öffentlich oder mit aktivem Freigabelink)
     */
    public record Freigabe(boolean privat, boolean aktiv) {

        /** Privat ohne aktiven Freigabelink: Teilnehmer könnten einen Link auf die Turnierseite nicht öffnen. */
        public boolean fehlt() {
            return privat && !aktiv;
        }
    }

    /** Ob das Turnier einen Freigabelink braucht und ob er aktiv ist (vor dem Abschluss mit Benachrichtigung). */
    public Freigabe holeFreigabe(String tournamentId) throws IOException, InterruptedException {
        return leseFreigabe(get(freigabelinkPfad(tournamentId)));
    }

    /** Aktiviert den Freigabelink eines privaten Turniers – nur auf ausdrücklichen Wunsch der Turnierleitung. */
    public Freigabe aktiviereFreigabelink(String tournamentId) throws IOException, InterruptedException {
        return leseFreigabe(post(freigabelinkPfad(tournamentId), "{}"));
    }

    static String freigabelinkPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/share-link";
    }

    private static Freigabe leseFreigabe(HttpResponse<String> response) throws IOException {
        JsonObject payload = leseAntwort(response);
        return new Freigabe(pflichtWahrheitswert(payload, "private"), pflichtWahrheitswert(payload, "active"));
    }

    private static boolean pflichtWahrheitswert(JsonObject payload, String feld) throws IOException {
        JsonElement wert = pflichtfeld(payload, feld);
        if (!wert.isJsonPrimitive() || !wert.getAsJsonPrimitive().isBoolean()) {
            throw unvollstaendigeAntwort(feld);
        }
        return wert.getAsBoolean();
    }

    /** Nutzlast des Turnierabschlusses; benachrichtigt wird nur zusammen mit der Veröffentlichung. */
    static String abschlussBody(boolean ranglisteVeroeffentlichen, boolean teilnehmerBenachrichtigen) {
        JsonObject body = new JsonObject();
        body.addProperty("publishRanking", ranglisteVeroeffentlichen);
        body.addProperty("notify", ranglisteVeroeffentlichen && teilnehmerBenachrichtigen);
        return body.toString();
    }

    static String anmeldungPfad(String tournamentId, String lokaleUuid) {
        return turnierPfad(tournamentId) + "/registrations/" + encode(lokaleUuid);
    }

    static String ergebnissePfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/results";
    }

    static String ranglistePfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/ranking";
    }

    static String spieleinstellungenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/settings";
    }

    static String anmeldungSchliessenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/registration-closed";
    }

    static String ankuendigungPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/announcement";
    }

    /** Nutzlast der Ankündigung; ein leerer Text löscht sie online. */
    static String ankuendigungBody(String text) {
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        return body.toString();
    }

    static String timerPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/timer";
    }

    /**
     * Nutzlast des Timers als absoluter Stand: {@code running} bzw. {@code paused} mit Restzeit, sonst
     * {@code stopped}. Ein abgelaufener Timer wird als laufend mit Restzeit 0 übertragen („Zeit abgelaufen“). Die
     * Hintergrundfarbe aus dem Timer-Dialog geht mit, damit PTM-Online den Timer wie die lokale Timer-Seite färbt.
     */
    static String timerBody(TimerState state, long dauerSekunden) {
        JsonObject body = new JsonObject();
        String zustand = switch (state.zustand()) {
            case LAEUFT, BEENDET -> TIMER_LAEUFT;
            case PAUSIERT -> "paused";
            case INAKTIV -> "stopped";
        };
        body.addProperty(TIMER_ZUSTAND, zustand);
        if (state.zustand() != TimerZustand.INAKTIV) {
            body.addProperty(TIMER_RESTZEIT, Math.clamp(state.sekunden(), 0, TIMER_MAX_SEKUNDEN));
        }
        if (dauerSekunden > 0 && dauerSekunden <= TIMER_MAX_SEKUNDEN) {
            body.addProperty("durationSec", dauerSekunden);
        }
        body.addProperty("label", StringUtils.left(StringUtils.defaultString(state.bezeichnung()), TIMER_LABEL_MAX));
        String farbe = state.hintergrundFarbe();
        if (farbe != null && TIMER_FARBE.matcher(farbe).matches()) {
            body.addProperty(TIMER_HINTERGRUNDFARBE, farbe.toLowerCase(Locale.ROOT));
        }
        return body.toString();
    }

    /**
     * Nutzlast eines laufenden Timers, die erst {@code verstrichen} nach ihrem Stand hinausgeht: PTM-Online rechnet das
     * Ende ab Eingang, die Restzeit wird daher um die verstrichene Zeit gekürzt.
     *
     * @return leer, wenn sich nichts ändert (Timer nicht laufend oder schon abgelaufen)
     */
    static Optional<String> timerBodyNachgestellt(String body, Duration verstrichen) {
        JsonObject timer = JsonParser.parseString(body).getAsJsonObject();
        JsonElement zustand = timer.get(TIMER_ZUSTAND);
        JsonElement restzeit = timer.get(TIMER_RESTZEIT);
        if (zustand == null || !TIMER_LAEUFT.equals(zustand.getAsString()) || restzeit == null
                || restzeit.getAsLong() == 0) {
            return Optional.empty();
        }
        timer.addProperty(TIMER_RESTZEIT, Math.max(0, restzeit.getAsLong() - verstrichen.toSeconds()));
        return Optional.of(timer.toString());
    }

    static String entscheidungenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/decisions";
    }

    static String verknuepfungenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/registration-links";
    }

    static String ergebnismeldungEntscheidungenPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/result-reports/decisions";
    }

    static String meleeTeamsPfad(String tournamentId) {
        return turnierPfad(tournamentId) + "/melee-teams";
    }

    /** Nutzlast des Turnierstarts mit dem lokalen Startzeitpunkt (P-26). */
    static String startBody(Instant lokalerStart) {
        JsonObject body = new JsonObject();
        body.addProperty("localStartedAt", lokalerStart.toString());
        return body.toString();
    }

    /**
     * Nutzlast einer Online-Anlage samt Teilnahme und Setzposition der neuen Meldung.
     *
     * @param dublettenSchutz automatische Anlage: PTM-Online lehnt ab ({@code possible_same_registration}), wenn eine
     *                        gleichnamige, noch nicht verknüpfte Online-Anmeldung besteht – die verknüpft der Abgleich
     */
    static String anlageBody(NeueOnlineAnmeldung anmeldung, String teilnahme, @Nullable Integer setzposition,
            boolean dublettenSchutz) {
        JsonObject body = alsJson(anmeldung);
        body.addProperty("participation", teilnahme);
        if (setzposition != null) {
            body.addProperty("seedingPosition", setzposition);
        }
        if (dublettenSchutz) {
            body.addProperty("holdIfSameRegistration", true);
        }
        return body.toString();
    }

    /** Felder einer Anmeldung, wie sie {@link #anlageBody} und {@link #aenderungBody} senden. */
    static JsonObject alsJson(NeueOnlineAnmeldung anmeldung) {
        return GSON.toJsonTree(anmeldung).getAsJsonObject();
    }

    /**
     * Nutzlast einer Besetzungsänderung aus dem Dokument (siehe PTM-Online {@code documentMaster}). {@code persons}
     * trägt je Slot die Benutzer-ID, die die Person zuletzt hatte; ohne ID gilt ein zuvor verknüpfter Slot als
     * Personenwechsel (T-17, T-18).
     */
    static String aenderungBody(NeueOnlineAnmeldung anmeldung, List<PersonDto> personen, String onlineRegistrationId,
            int expectedExecutionRevision) {
        JsonObject body = alsJson(anmeldung);
        body.add("persons", GSON.toJsonTree(personen));
        body.addProperty("documentMaster", true);
        body.addProperty("onlineRegistrationId", onlineRegistrationId);
        body.addProperty("expectedExecutionRevision", expectedExecutionRevision);
        return body.toString();
    }

    static String ergebnisseBody(List<RegistrationResultDto> results) {
        JsonArray registrationsArray = new JsonArray();
        results.stream().map(GSON::toJsonTree).forEach(registrationsArray::add);
        JsonObject body = new JsonObject();
        body.add("registrations", registrationsArray);
        return body.toString();
    }

    static String rundeBody(List<LiveMatchDto> matches) {
        JsonObject body = new JsonObject();
        body.add("matches", GSON.toJsonTree(matches));
        return body.toString();
    }

    /** Nicht gesetzte Einstellungen ({@code null}) fehlen im Body und bleiben online unverändert. */
    static String spieleinstellungenBody(SpieleinstellungenDto einstellungen) {
        return GSON.toJson(einstellungen);
    }

    /** Ranglisten-Snapshot, dazu die KO-Sieger ({@code koWinners}) – nur wenn es welche gibt. */
    static String ranglisteBody(List<LiveRankingEntryDto> entries, List<LiveKoWinnerDto> koWinners) {
        JsonObject body = new JsonObject();
        body.add("entries", GSON.toJsonTree(entries));
        if (!koWinners.isEmpty()) {
            body.add("koWinners", GSON.toJsonTree(koWinners));
        }
        return body.toString();
    }

    /** Stornierung einer zugeordneten Anmeldung; Namen und Personen bleiben online unverändert. */
    static String stornoBody(String onlineRegistrationId, int expectedExecutionRevision) {
        JsonObject body = new JsonObject();
        body.addProperty("onlineRegistrationId", onlineRegistrationId);
        body.addProperty("expectedExecutionRevision", expectedExecutionRevision);
        body.addProperty("status", "cancelled");
        return body.toString();
    }

    /** Entscheidungen der Turnierleitung fürs Online-Protokoll (lokale UUID und Online-ID, soweit bekannt). */
    static String entscheidungenBody(List<KonfliktSammlung.Protokoll> protokoll) {
        JsonArray decisions = new JsonArray();
        for (KonfliktSammlung.Protokoll eintrag : protokoll) {
            Optional<String> code = eintrag.entscheidung().serverCode();
            if (code.isEmpty()) {
                continue;
            }
            JsonObject decision = new JsonObject();
            decision.addProperty("decision", code.get());
            if (eintrag.onlineId() != null) {
                decision.addProperty("onlineRegistrationId", eintrag.onlineId());
            }
            if (eintrag.lokaleUuid() != null) {
                decision.addProperty("localRegistrationUuid", eintrag.lokaleUuid());
            }
            decisions.add(decision);
        }
        JsonObject body = new JsonObject();
        body.add("decisions", decisions);
        return body.toString();
    }

    /** Verknüpfungen Online-Anmeldung ↔ lokale UUID (T-21); {@code onlineIdProUuid} je lokaler UUID. */
    static String verknuepfungenBody(Map<String, String> onlineIdProUuid) {
        JsonArray links = new JsonArray();
        onlineIdProUuid.forEach((lokaleUuid, onlineId) -> {
            JsonObject link = new JsonObject();
            link.addProperty("onlineRegistrationId", onlineId);
            link.addProperty("localRegistrationUuid", lokaleUuid);
            links.add(link);
        });
        JsonObject body = new JsonObject();
        body.add("links", links);
        return body.toString();
    }

    /**
     * Entscheidungen der Turnierleitung über Ergebnismeldungen.
     *
     * @param uebernommenProMeldung je Meldungs-ID {@code true} = ins Dokument übernommen, {@code false} = verworfen
     */
    static String ergebnismeldungEntscheidungenBody(Map<String, Boolean> uebernommenProMeldung) {
        JsonArray decisions = new JsonArray();
        uebernommenProMeldung.forEach((id, uebernommen) -> {
            JsonObject decision = new JsonObject();
            decision.addProperty("id", id);
            decision.addProperty("decision", Boolean.TRUE.equals(uebernommen) ? "accepted" : "dismissed");
            decisions.add(decision);
        });
        JsonObject body = new JsonObject();
        body.add("decisions", decisions);
        return body.toString();
    }

    static String meleeTeamsBody(List<MeleeTeamDto> teams) {
        JsonObject body = new JsonObject();
        body.add("teams", GSON.toJsonTree(teams));
        return body.toString();
    }

    // ── Antworten der Schreibaufträge ────────────────────────────────────────

    /** Anmeldung aus der Antwort einer Anlage oder Änderung. */
    static RegistrationDto registrationAus(SyncAntwort antwort) throws IOException {
        JsonElement registration = pflichtfeld(leseAntwort(antwort.body(), JsonObject.class), "registration");
        if (!registration.isJsonObject()) {
            throw unvollstaendigeAntwort("registration");
        }
        return GSON.fromJson(registration, RegistrationDto.class);
    }

    /** Online-Stand der Anmeldung aus einer Ablehnung wegen {@code execution_conflict}; leer ohne. */
    static Optional<RegistrationDto> konfliktRegistrationAus(SyncAntwort antwort) {
        return antwort.detailObjekt("registration").map(registration -> GSON.fromJson(registration,
                RegistrationDto.class));
    }

    /** Ganzzahliges Pflichtfeld der Antwort (z.&nbsp;B. {@code updatedCount}). */
    static int zahlAus(SyncAntwort antwort, String feld) throws IOException {
        return pflichtZahl(leseAntwort(antwort.body(), JsonObject.class), feld);
    }

    /** Text-Liste der Antwort (z.&nbsp;B. {@code conflicts}); fehlt das Feld, ist sie leer. */
    static List<String> textListeAus(SyncAntwort antwort, String feld) throws IOException {
        JsonElement liste = leseAntwort(antwort.body(), JsonObject.class).get(feld);
        if (liste == null || !liste.isJsonArray()) {
            return List.of();
        }
        List<String> texte = new ArrayList<>();
        liste.getAsJsonArray().forEach(element -> texte.add(element.getAsString()));
        return texte;
    }

    private static String turnierPfad(String tournamentId) {
        return "/api/sync/tournaments/" + encode(tournamentId);
    }

    static String rundePfad(String tournamentId, int roundNumber) {
        return turnierPfad(tournamentId) + "/rounds/" + roundNumber;
    }

    private static int pflichtZahl(JsonObject payload, String feld) throws IOException {
        JsonElement wert = pflichtfeld(payload, feld);
        if (!wert.isJsonPrimitive() || !wert.getAsJsonPrimitive().isNumber()) {
            throw unvollstaendigeAntwort(feld);
        }
        return wert.getAsInt();
    }

    private static JsonObject leseAntwort(HttpResponse<String> response) throws IOException {
        return leseAntwort(response, JsonObject.class);
    }

    /**
     * Parst den Antwort-Body. Leere oder syntaktisch kaputte Antworten werden zu einer
     * {@link IOException}, damit Aufrufer sie wie jeden anderen Verbindungsfehler behandeln.
     */
    private static <T> T leseAntwort(HttpResponse<String> response, Class<T> typ) throws IOException {
        return leseAntwort(response.body(), typ);
    }

    private static <T> T leseAntwort(String antwort, Class<T> typ) throws IOException {
        T payload;
        try {
            payload = GSON.fromJson(antwort, typ);
        } catch (JsonParseException e) {
            throw new IOException(I18n.get("ptmonline.fehler.antwort_ungueltig"), e);
        }
        if (payload == null) {
            throw new IOException(I18n.get("ptmonline.fehler.antwort_ungueltig"));
        }
        return payload;
    }

    private static JsonElement pflichtfeld(JsonObject payload, String feld) throws IOException {
        JsonElement wert = payload.get(feld);
        if (wert == null || wert.isJsonNull()) {
            throw unvollstaendigeAntwort(feld);
        }
        return wert;
    }

    private static JsonArray pflichtArray(JsonObject payload, String feld) throws IOException {
        JsonElement wert = pflichtfeld(payload, feld);
        if (!wert.isJsonArray()) {
            throw unvollstaendigeAntwort(feld);
        }
        return wert.getAsJsonArray();
    }

    private static IOException unvollstaendigeAntwort(String feld) {
        return new IOException(I18n.get("ptmonline.fehler.antwort_unvollstaendig", feld));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
