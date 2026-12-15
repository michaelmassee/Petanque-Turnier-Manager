package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WikiWissenQuelleTest {

    private static final String SIDEBAR = """
            **Einstieg**
            [Home](Home)
            [Download](https://github.com/michaelmassee/Petanque-Turnier-Manager/releases)
            [Schweizer System](Schweizer-System)
            **Für Entwickler**
            [Entwicklungsumgebung](Entwicklungsumgebung)
            [Architektur: Threading](Architektur-Threading)
            """;
    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");

    @TempDir
    Path tempDir;

    private final List<URI> abrufe = new ArrayList<>();

    @Test
    void sidebarLiefertWikiSeitenOhneExterneLinksUndEntwicklerseiten() {
        Map<String, String> seiten = WikiWissenQuelle.seitenAusSidebar(SIDEBAR);

        assertThat(seiten).containsExactly(Map.entry("Home", "Home"), Map.entry("Schweizer-System", "Schweizer System"));
    }

    @Test
    void laedtSeitenUndLiestSieAusDemZwischenspeicher() throws InterruptedException {
        WikiWissenQuelle quelle = quelle(START, this::wiki);

        quelle.aktualisiereFallsVeraltet();

        assertThat(quelle.seiten()).extracting(WikiSeite::slug).containsExactly("Home", "Schweizer-System");
        assertThat(quelle.seiten().get(1).text()).isEqualTo("Inhalt Schweizer-System");
        assertThat(quelle.seiten().get(1).link())
                .hasToString("https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Schweizer-System");
        assertThat(abrufe).hasSize(3);
    }

    @Test
    void frischerZwischenspeicherWirdNichtErneutGeladen() throws InterruptedException {
        quelle(START, this::wiki).aktualisiereFallsVeraltet();
        abrufe.clear();

        quelle(START.plus(WikiWissenQuelle.GUELTIGKEIT.minusMinutes(1)), this::wiki).aktualisiereFallsVeraltet();

        assertThat(abrufe).isEmpty();
    }

    @Test
    void veralteterZwischenspeicherWirdNeuGeladen() throws InterruptedException {
        quelle(START, this::wiki).aktualisiereFallsVeraltet();
        abrufe.clear();

        quelle(START.plus(WikiWissenQuelle.GUELTIGKEIT.plusMinutes(1)), this::wiki).aktualisiereFallsVeraltet();

        assertThat(abrufe).isNotEmpty();
    }

    @Test
    void offlineBleibtDerAlteStandErhalten() throws InterruptedException {
        quelle(START, this::wiki).aktualisiereFallsVeraltet();
        WikiWissenQuelle offline = quelle(START.plus(WikiWissenQuelle.GUELTIGKEIT.plusHours(1)), uri -> {
            throw new IOException("offline");
        });

        offline.aktualisiereFallsVeraltet();

        assertThat(offline.seiten()).extracting(WikiSeite::slug).containsExactly("Home", "Schweizer-System");
    }

    @Test
    void ohneJedenStandSindKeineSeitenDa() throws InterruptedException {
        WikiWissenQuelle offline = quelle(START, uri -> {
            throw new IOException("offline");
        });

        offline.aktualisiereFallsVeraltet();

        assertThat(offline.seiten()).isEmpty();
    }

    private WikiWissenQuelle quelle(Instant jetzt, WikiWissenQuelle.SeitenAbruf abruf) {
        return new WikiWissenQuelle(tempDir.resolve("ki-wissen"), abruf, Clock.fixed(jetzt, ZoneOffset.UTC));
    }

    private String wiki(URI uri) {
        abrufe.add(uri);
        String datei = uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1);
        return datei.equals(WikiWissenQuelle.SIDEBAR + ".md") ? SIDEBAR : "Inhalt " + datei.replace(".md", "");
    }
}
