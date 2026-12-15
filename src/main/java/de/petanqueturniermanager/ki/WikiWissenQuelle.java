/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Lädt das PTM-Handbuch (GitHub-Wiki) als Markdown und hält es auf der Festplatte vor.
 * <p>
 * Die Seitenliste kommt aus der Wiki-Sidebar ({@code _Sidebar.md}), neue Wiki-Seiten sind damit ohne
 * Plugin-Update verfügbar. Seiten für Entwickler bleiben draußen. Der Zwischenspeicher gilt
 * {@link #GUELTIGKEIT}; ist das Netz nicht erreichbar, bleibt der alte Stand in Gebrauch.
 * <p>
 * Aktualisierungen laufen über eine gemeinsame Sperre: Eine Frage, die während der Hintergrund-
 * Aktualisierung beim Öffnen des Dialogs gestellt wird, wartet auf deren Ergebnis, statt das Wiki
 * ein zweites Mal zu laden.
 */
public final class WikiWissenQuelle {

    private static final Logger logger = LogManager.getLogger(WikiWissenQuelle.class);

    static final URI ROH_BASIS = URI.create("https://raw.githubusercontent.com/wiki/michaelmassee/Petanque-Turnier-Manager/");
    static final String SIDEBAR = "_Sidebar";
    static final Duration GUELTIGKEIT = Duration.ofHours(24);
    private static final Duration ABRUF_TIMEOUT = Duration.ofSeconds(20);
    private static final String STAND_DATEI = "stand.txt";
    private static final String TITEL_DATEI = "titel.txt";
    private static final String ENDUNG = ".md";
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\(([^)\\s]+)\\)");
    private static final Pattern GUELTIGER_SLUG = Pattern.compile("[A-Za-z0-9._-]+");
    private static final List<String> ENTWICKLER_PRAEFIXE = List.of("Architektur-", "Entwicklungsumgebung");
    private static final Object SPERRE = new Object();

    /** Lädt eine Wiki-Datei als Text. */
    @FunctionalInterface
    interface SeitenAbruf {
        String lade(URI uri) throws IOException, InterruptedException;
    }

    private final Path ordner;
    private final SeitenAbruf abruf;
    private final Clock uhr;

    WikiWissenQuelle(Path ordner, SeitenAbruf abruf, Clock uhr) {
        this.ordner = ordner;
        this.abruf = abruf;
        this.uhr = uhr;
    }

    public static WikiWissenQuelle standard() {
        Path ordner = Path.of(System.getProperty("user.home"), ".petanqueturniermanager", "ki-wissen");
        return new WikiWissenQuelle(ordner, httpAbruf(), Clock.systemUTC());
    }

    /**
     * Aktualisiert den Zwischenspeicher, falls er fehlt oder älter als {@link #GUELTIGKEIT} ist.
     * Netzfehler werden geloggt und ändern nichts am vorhandenen Stand.
     */
    public void aktualisiereFallsVeraltet() throws InterruptedException {
        synchronized (SPERRE) {
            if (!istVeraltet()) {
                return;
            }
            try {
                aktualisiere();
            } catch (IOException | RuntimeException e) {
                logger.warn("PTM-Handbuch konnte nicht geladen werden, verwende vorhandenen Stand: {}",
                        e.getMessage(), e);
            }
        }
    }

    /** Alle Seiten aus dem Zwischenspeicher; leer, wenn noch nie etwas geladen wurde. */
    public List<WikiSeite> seiten() {
        synchronized (SPERRE) {
            Map<String, String> titel = leseTitel();
            List<WikiSeite> seiten = new ArrayList<>();
            titel.forEach((slug, anzeigeName) -> {
                Path datei = ordner.resolve(slug + ENDUNG);
                if (Files.isRegularFile(datei)) {
                    seiten.add(new WikiSeite(slug, anzeigeName, leseDatei(datei)));
                }
            });
            return List.copyOf(seiten);
        }
    }

    boolean istVeraltet() {
        Path stand = ordner.resolve(STAND_DATEI);
        if (!Files.isRegularFile(stand)) {
            return true;
        }
        try {
            Instant geladen = Instant.parse(leseDatei(stand).trim());
            return geladen.plus(GUELTIGKEIT).isBefore(uhr.instant());
        } catch (DateTimeParseException | UncheckedIOException e) {
            logger.debug("Stand des PTM-Handbuchs nicht lesbar, lade neu", e);
            return true;
        }
    }

    /**
     * Lädt Sidebar und alle verlinkten Seiten in einen frischen Ordner und tauscht ihn erst danach
     * gegen den bisherigen – ein abgebrochener Abruf lässt den alten Stand unberührt.
     */
    private void aktualisiere() throws IOException, InterruptedException {
        Map<String, String> titel = seitenAusSidebar(abruf.lade(rohUri(SIDEBAR)));
        if (titel.isEmpty()) {
            throw new IOException("Wiki-Sidebar enthält keine Seiten");
        }
        Path neu = Files.createDirectories(ordner.resolveSibling(ordner.getFileName() + ".neu"));
        leereOrdner(neu);
        StringBuilder titelZeilen = new StringBuilder();
        for (Map.Entry<String, String> eintrag : titel.entrySet()) {
            Files.writeString(neu.resolve(eintrag.getKey() + ENDUNG), abruf.lade(rohUri(eintrag.getKey())),
                    StandardCharsets.UTF_8);
            titelZeilen.append(eintrag.getKey()).append('\t').append(eintrag.getValue()).append('\n');
        }
        Files.writeString(neu.resolve(TITEL_DATEI), titelZeilen, StandardCharsets.UTF_8);
        Files.writeString(neu.resolve(STAND_DATEI), uhr.instant().toString(), StandardCharsets.UTF_8);
        ersetzeOrdner(neu);
        logger.info("PTM-Handbuch aktualisiert: {} Seiten", titel.size());
    }

    /** Wiki-Seiten aus der Sidebar in Anzeigereihenfolge, Slug → Titel, ohne externe Links und Entwicklerseiten. */
    static Map<String, String> seitenAusSidebar(String sidebar) {
        Map<String, String> seiten = new LinkedHashMap<>();
        Matcher treffer = LINK.matcher(sidebar);
        while (treffer.find()) {
            String slug = treffer.group(2);
            if (GUELTIGER_SLUG.matcher(slug).matches() && !istEntwicklerSeite(slug)) {
                seiten.putIfAbsent(slug, treffer.group(1).trim());
            }
        }
        return seiten;
    }

    private static boolean istEntwicklerSeite(String slug) {
        return ENTWICKLER_PRAEFIXE.stream().anyMatch(slug::startsWith);
    }

    private static URI rohUri(String slug) {
        return ROH_BASIS.resolve(slug + ENDUNG);
    }

    private Map<String, String> leseTitel() {
        Path datei = ordner.resolve(TITEL_DATEI);
        Map<String, String> titel = new LinkedHashMap<>();
        if (!Files.isRegularFile(datei)) {
            return titel;
        }
        for (String zeile : leseDatei(datei).split("\n")) {
            String[] teile = zeile.split("\t", 2);
            if (teile.length == 2 && GUELTIGER_SLUG.matcher(teile[0]).matches()) {
                titel.put(teile[0], teile[1]);
            }
        }
        return titel;
    }

    private void ersetzeOrdner(Path neu) throws IOException {
        if (Files.isDirectory(ordner)) {
            leereOrdner(ordner);
            Files.delete(ordner);
        }
        Files.move(neu, ordner, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void leereOrdner(Path verzeichnis) throws IOException {
        try (Stream<Path> dateien = Files.list(verzeichnis)) {
            for (Path datei : dateien.toList()) {
                Files.delete(datei);
            }
        }
    }

    private static String leseDatei(Path datei) {
        try {
            return Files.readString(datei, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static SeitenAbruf httpAbruf() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(ABRUF_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return uri -> {
            HttpRequest anfrage = HttpRequest.newBuilder(uri)
                    .timeout(ABRUF_TIMEOUT)
                    .header("User-Agent", "PetanqueTurnierManager")
                    .GET()
                    .build();
            HttpResponse<String> antwort = client.send(anfrage, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (antwort.statusCode() != 200) {
                throw new IOException("HTTP " + antwort.statusCode() + " für " + uri);
            }
            return antwort.body();
        };
    }
}
