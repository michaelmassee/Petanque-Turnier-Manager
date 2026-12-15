/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;

/**
 * Lokaler Ersatz für den Anmeldungs-Endpunkt von PTM-Online in UITests: beantwortet jeden Aufruf von
 * {@code /api/sync/tournaments/<id>/registrations} mit einer festen Anmeldungsliste, zählt Online-Anlagen
 * (PUT) und kann Antworten zurückhalten, um einen Abbruch während eines Serveraufrufs zu testen.
 * Online-Anlagen, Status-Pushes ({@code /results}), Abschlüsse ({@code /finish}) und Trennungen
 * ({@code /disconnect}) werden für Prüfungen aufgezeichnet, ebenso die Live-Übertragung von Runden ({@code /rounds/<nr>}) und Rangliste
 * ({@code /ranking}), das Protokoll der Entscheidungen ({@code /decisions}) und die Verknüpfungen importierter
 * Anmeldungen mit ihrer lokalen UUID ({@code /registration-links}).
 */
final class PtmOnlineTestServer implements AutoCloseable {

    private static final long MAX_WARTEZEIT_SEKUNDEN = 30;
    private static final int HTTP_OK = 200;
    private static final int HTTP_FORBIDDEN = 403;
    private static final int HTTP_GONE = 410;

    private final HttpServer server;
    private final String anmeldungenJson;
    private final AtomicInteger anzahlOnlineAngelegt = new AtomicInteger();
    private final AtomicInteger anzahlGetrennt = new AtomicInteger();
    private final List<JsonObject> onlineAngelegt = new CopyOnWriteArrayList<>();
    private final List<JsonObject> gepushteErgebnisse = new CopyOnWriteArrayList<>();
    private final Map<Integer, JsonArray> runden = new ConcurrentSkipListMap<>();
    private final List<Integer> geloeschteRunden = new CopyOnWriteArrayList<>();
    private final List<JsonObject> entscheidungen = new CopyOnWriteArrayList<>();
    private final List<JsonObject> verknuepfungen = new CopyOnWriteArrayList<>();
    private final List<JsonObject> angelegte = new CopyOnWriteArrayList<>();
    private final List<JsonObject> anmeldungGeschlossen = new CopyOnWriteArrayList<>();
    private final List<JsonObject> abschluesse = new CopyOnWriteArrayList<>();
    private final List<String> turnierAufrufe = new CopyOnWriteArrayList<>();
    private final List<JsonObject> spieleinstellungen = new CopyOnWriteArrayList<>();
    private volatile String turnierStatus;
    private volatile JsonArray rangliste;
    private volatile boolean turnierGeloescht;
    private volatile boolean zugriffVerweigert;
    private final CountDownLatch abrufAngekommen = new CountDownLatch(1);
    private volatile CountDownLatch antwortFreigabe = new CountDownLatch(0);

    PtmOnlineTestServer(String turnierId, String anmeldungenJson) throws IOException {
        this.anmeldungenJson = anmeldungenJson;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/sync/tournaments/" + turnierId + "/registrations", this::beantworte);
        server.createContext("/api/sync/tournaments/" + turnierId + "/results", this::ergebnisseAnnehmen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/disconnect", this::trennen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/finish", this::abschliessen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/rounds/", this::runde);
        server.createContext("/api/sync/tournaments/" + turnierId + "/ranking", this::ranglisteAnnehmen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/settings", this::spieleinstellungenAnnehmen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/decisions", this::entscheidungenAnnehmen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/registration-closed", this::anmeldungSchliessen);
        server.createContext("/api/sync/tournaments/" + turnierId + "/registration-links", this::verknuepfungenAnnehmen);
        server.start();
    }

    LibreOfficePtmOnlineSpeicher.Zugangsdaten zugangsdaten() {
        return new LibreOfficePtmOnlineSpeicher.Zugangsdaten("ptm_test",
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    int anzahlOnlineAngelegt() {
        return anzahlOnlineAngelegt.get();
    }

    /** Request-Bodies der Online-Anlagen (PUT), in Eingangsreihenfolge. */
    List<JsonObject> onlineAngelegt() {
        return List.copyOf(onlineAngelegt);
    }

    /** Ab jetzt antwortet der Server wie PTM-Online nach dem Löschen des Turniers (410 mit Löschnachweis). */
    void turnierLoeschen() {
        turnierGeloescht = true;
    }

    /** Ab jetzt antwortet der Server beim Trennen wie für ein Turnier eines anderen Kontos (403). */
    void zugriffVerweigern() {
        zugriffVerweigert = true;
    }

    int anzahlGetrennt() {
        return anzahlGetrennt.get();
    }

    /**
     * Ab jetzt nennt der Anmeldungsabruf den Turnierzustand mit diesem Status ({@code registration}, {@code running},
     * {@code finished}); ohne Aufruf fehlt der Zustand in der Antwort.
     */
    void turnierStatusSetzen(String status) {
        turnierStatus = status;
    }

    /** Request-Bodies der gesendeten Spieleinstellungen, in Eingangsreihenfolge. */
    List<JsonObject> spieleinstellungen() {
        return List.copyOf(spieleinstellungen);
    }

    /** Request-Bodies aller Abschlüsse ({@code /finish}), in Eingangsreihenfolge. */
    List<JsonObject> abschluesse() {
        return List.copyOf(abschluesse);
    }

    /** Abschlüsse und Trennungen als {@code finish}/{@code disconnect}, in Eingangsreihenfolge. */
    List<String> turnierAufrufe() {
        return List.copyOf(turnierAufrufe);
    }

    /** Alle per {@code /results} gepushten Einträge, in Eingangsreihenfolge. */
    List<JsonObject> gepushteErgebnisse() {
        return List.copyOf(gepushteErgebnisse);
    }

    /** Zuletzt übertragene Partien je Rundennummer (PUT), ohne gelöschte Runden. */
    Map<Integer, JsonArray> runden() {
        return Map.copyOf(runden);
    }

    /** Rundennummern aller DELETE-Aufrufe, in Eingangsreihenfolge. */
    List<Integer> geloeschteRunden() {
        return List.copyOf(geloeschteRunden);
    }

    /** Bodies aller Aufrufe zum Schließen bzw. Öffnen der Online-Anmeldung, in Eingangsreihenfolge. */
    List<JsonObject> anmeldungGeschlossen() {
        return List.copyOf(anmeldungGeschlossen);
    }

    /** Alle protokollierten Entscheidungen, in Eingangsreihenfolge. */
    List<JsonObject> entscheidungen() {
        return List.copyOf(entscheidungen);
    }

    /** Alle gemeldeten Verknüpfungen Online-Anmeldung ↔ lokale UUID, in Eingangsreihenfolge. */
    List<JsonObject> verknuepfungen() {
        return List.copyOf(verknuepfungen);
    }

    /** Zuletzt übertragene Rangliste, {@code null} wenn keine übertragen wurde. */
    JsonArray rangliste() {
        return rangliste;
    }

    /** Hält alle folgenden Antworten zurück, bis {@link #close()} aufgerufen wird. */
    void antwortenZurueckhalten() {
        antwortFreigabe = new CountDownLatch(1);
    }

    boolean warteAufErstenAbruf() throws InterruptedException {
        return abrufAngekommen.await(MAX_WARTEZEIT_SEKUNDEN, TimeUnit.SECONDS);
    }

    @Override
    public void close() {
        antwortFreigabe.countDown();
        server.stop(0);
    }

    private void beantworte(HttpExchange exchange) throws IOException {
        abrufAngekommen.countDown();
        try {
            antwortFreigabe.await(MAX_WARTEZEIT_SEKUNDEN, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if ("PUT".equals(exchange.getRequestMethod())) {
            antworte(exchange, angelegteAnmeldung(exchange));
            return;
        }
        antworte(exchange, anmeldungenMitAngelegten());
    }

    /** Die festen Anmeldungen und – wie bei PTM-Online – die inzwischen online angelegten. */
    private String anmeldungenMitAngelegten() {
        JsonObject antwort = JsonParser.parseString(anmeldungenJson).getAsJsonObject();
        if (!angelegte.isEmpty()) {
            JsonArray registrations = antwort.getAsJsonArray("registrations");
            angelegte.forEach(registrations::add);
        }
        if (turnierStatus != null) {
            JsonObject turnier = new JsonObject();
            turnier.addProperty("status", turnierStatus);
            antwort.add("tournament", turnier);
        }
        return antwort.toString();
    }

    /** Antwort wie PTM-Online: die angelegte Anmeldung mit neuer Online-Id und den gesendeten Namen. */
    private String angelegteAnmeldung(HttpExchange exchange) throws IOException {
        JsonObject anmeldung = leseBody(exchange).getAsJsonObject();
        onlineAngelegt.add(anmeldung);
        JsonObject registration = anmeldung.deepCopy();
        registration.addProperty("id", "online-" + anzahlOnlineAngelegt.incrementAndGet());
        registration.addProperty("status", "confirmed");
        registration.addProperty("executionRevision", 1);
        angelegte.add(registration);
        JsonObject antwort = new JsonObject();
        antwort.add("registration", registration);
        return antwort.toString();
    }

    private void ergebnisseAnnehmen(HttpExchange exchange) throws IOException {
        JsonArray registrations = leseBody(exchange).getAsJsonObject().getAsJsonArray("registrations");
        registrations.forEach(eintrag -> gepushteErgebnisse.add(eintrag.getAsJsonObject()));
        JsonObject antwort = new JsonObject();
        antwort.addProperty("updatedCount", registrations.size());
        antworte(exchange, antwort.toString());
    }

    private void trennen(HttpExchange exchange) throws IOException {
        if (turnierGeloescht) {
            antworte(exchange, HTTP_GONE,
                    "{\"error\":\"Turnier gelöscht\",\"details\":{\"code\":\"tournament_deleted\"}}");
            return;
        }
        if (zugriffVerweigert) {
            antworte(exchange, HTTP_FORBIDDEN,
                    "{\"error\":\"Zugriff verweigert\",\"details\":{\"code\":\"tournament_access_denied\"}}");
            return;
        }
        anzahlGetrennt.incrementAndGet();
        turnierAufrufe.add("disconnect");
        antworte(exchange, "{\"ok\":true}");
    }

    /** Wie PTM-Online: setzt den Status auf „abgeschlossen“, ohne Endrangliste und Benachrichtigung. */
    private void abschliessen(HttpExchange exchange) throws IOException {
        abschluesse.add(leseBody(exchange).getAsJsonObject());
        turnierAufrufe.add("finish");
        turnierStatus = "finished";
        JsonObject antwort = new JsonObject();
        antwort.addProperty("finished", true);
        antwort.addProperty("rankingPublished", false);
        antwort.addProperty("mailed", false);
        antwort.addProperty("alreadyMailed", false);
        antworte(exchange, antwort.toString());
    }

    /** PUT ersetzt die Runde, DELETE entfernt sie – wie PTM-Online. */
    private void runde(HttpExchange exchange) throws IOException {
        String pfad = exchange.getRequestURI().getPath();
        int nr = Integer.parseInt(pfad.substring(pfad.lastIndexOf('/') + 1));
        JsonObject antwort = new JsonObject();
        if ("DELETE".equals(exchange.getRequestMethod())) {
            geloeschteRunden.add(nr);
            antwort.addProperty("ok", true);
            antwort.addProperty("deleted", runden.remove(nr) != null);
        } else {
            JsonArray matches = leseBody(exchange).getAsJsonObject().getAsJsonArray("matches");
            antwort.addProperty("created", runden.put(nr, matches) == null);
            antwort.addProperty("roundNumber", nr);
            antwort.addProperty("matchCount", matches.size());
        }
        antworte(exchange, antwort.toString());
    }

    private void ranglisteAnnehmen(HttpExchange exchange) throws IOException {
        rangliste = leseBody(exchange).getAsJsonObject().getAsJsonArray("entries");
        JsonObject antwort = new JsonObject();
        antwort.addProperty("entryCount", rangliste.size());
        antworte(exchange, antwort.toString());
    }

    private void spieleinstellungenAnnehmen(HttpExchange exchange) throws IOException {
        spieleinstellungen.add(leseBody(exchange).getAsJsonObject());
        antworte(exchange, "{\"ok\":true}");
    }

    private void anmeldungSchliessen(HttpExchange exchange) throws IOException {
        JsonObject body = leseBody(exchange).getAsJsonObject();
        anmeldungGeschlossen.add(body);
        JsonObject antwort = new JsonObject();
        antwort.add("registrationClosed", body.get("closed"));
        antworte(exchange, antwort.toString());
    }

    private void entscheidungenAnnehmen(HttpExchange exchange) throws IOException {
        JsonArray decisions = leseBody(exchange).getAsJsonObject().getAsJsonArray("decisions");
        decisions.forEach(eintrag -> entscheidungen.add(eintrag.getAsJsonObject()));
        JsonObject antwort = new JsonObject();
        antwort.addProperty("recorded", decisions.size());
        antworte(exchange, antwort.toString());
    }

    /** Wie PTM-Online: jede gemeldete Verknüpfung gilt als gesetzt, ohne Unbekannte oder Konflikte. */
    private void verknuepfungenAnnehmen(HttpExchange exchange) throws IOException {
        JsonArray links = leseBody(exchange).getAsJsonObject().getAsJsonArray("links");
        links.forEach(eintrag -> verknuepfungen.add(eintrag.getAsJsonObject()));
        JsonObject antwort = new JsonObject();
        antwort.addProperty("linked", links.size());
        antwort.add("unknown", new JsonArray());
        antwort.add("conflicts", new JsonArray());
        antworte(exchange, antwort.toString());
    }

    private static JsonElement leseBody(HttpExchange exchange) throws IOException {
        return JsonParser.parseString(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    private static void antworte(HttpExchange exchange, String json) throws IOException {
        antworte(exchange, HTTP_OK, json);
    }

    private static void antworte(HttpExchange exchange, int status, String json) throws IOException {
        byte[] antwort = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, antwort.length);
        try (OutputStream body = exchange.getResponseBody()) {
            body.write(antwort);
        }
    }
}
