package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.petanqueturniermanager.helper.i18n.I18n;

class KiHilfeServiceTest {

    private static final String SIDEBAR = "[Home](Home)\n[Supermêlée](Supermelee)\n[WhatsApp](WhatsApp)";
    private static final TurnierKontext KONTEXT = new TurnierKontext("Supermêlée", 2, 1, List.of("Meldeliste"),
            Map.of("Anzahl Bahnen", "8"));

    @TempDir
    Path tempDir;

    private final List<KiAnfrage> anfragen = new ArrayList<>();
    private String antwort = "**Antwort**";

    @BeforeEach
    void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    @Test
    void schicktPassendeHandbuchseitenKontextUndVersionMitUndBereinigtDieAntwort()
            throws IOException, InterruptedException {
        KiHilfeAntwort ergebnis = service(wiki()).beantworte(List.of(KiNachricht.frage("Wie geht Supermelee?")),
                "5.40.60", KONTEXT);

        assertThat(ergebnis.text()).isEqualTo("Antwort");
        assertThat(ergebnis.ohneHandbuch()).isFalse();
        String system = anfragen.getFirst().systemText();
        assertThat(system)
                .contains("Antworte auf Deutsch")
                .contains("Installierte Plugin-Version: 5.40.60")
                .contains("- Anzahl Bahnen: 8")
                .contains("=== Supermêlée (https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Supermelee) ===")
                .doesNotContain("WhatsApp (");
    }

    @Test
    void ohneTurnierdatenSagtDerPromptDasAusdruecklich() throws IOException, InterruptedException {
        service(wiki()).beantworte(List.of(KiNachricht.frage("Frage")), "5.40.60", null);

        assertThat(anfragen.getFirst().systemText()).contains("Senden von Turnierdaten abgeschaltet");
    }

    @Test
    void ohneHandbuchWirdDasGemeldet() throws IOException, InterruptedException {
        WikiWissenQuelle offline = new WikiWissenQuelle(tempDir, uri -> {
            throw new IOException("offline");
        }, Clock.systemUTC());

        KiHilfeAntwort ergebnis = service(offline).beantworte(List.of(KiNachricht.frage("Frage")), "5.40.60", null);

        assertThat(ergebnis.ohneHandbuch()).isTrue();
        assertThat(anfragen.getFirst().systemText()).contains("Das Handbuch ist nicht erreichbar");
    }

    @Test
    void leereAntwortIstEinFehler() {
        antwort = "  ";

        assertThatThrownBy(() -> service(wiki()).beantworte(List.of(KiNachricht.frage("Frage")), "5.40.60", null))
                .isInstanceOf(KiLeereAntwortException.class);
    }

    @Test
    void verlaufWirdAufDieLetztenWortwechselGekuerztUndBeginntMitEinerFrage() {
        List<KiNachricht> verlauf = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            verlauf.add(KiNachricht.frage("Frage " + i));
            verlauf.add(KiNachricht.antwort("Antwort " + i));
        }
        verlauf.add(KiNachricht.frage("Neue Frage"));

        List<KiNachricht> gekuerzt = KiHilfeService.gekuerzterVerlauf(verlauf);

        assertThat(gekuerzt).hasSize(2 * KiHilfeService.MAX_WORTWECHSEL - 1);
        assertThat(gekuerzt.getFirst().rolle()).isEqualTo(KiNachricht.Rolle.NUTZER);
        assertThat(gekuerzt.getLast().text()).isEqualTo("Neue Frage");
    }

    private KiHilfeService service(WikiWissenQuelle wissen) {
        KiClient client = new KiClient() {
            @Override
            public String erstelleAntwort(KiAnfrage anfrage) {
                anfragen.add(anfrage);
                return antwort;
            }

            @Override
            public List<String> listeModelle() {
                return List.of();
            }
        };
        return new KiHilfeService(client, wissen);
    }

    private WikiWissenQuelle wiki() {
        return new WikiWissenQuelle(tempDir, uri -> {
            String datei = uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1);
            return datei.equals("_Sidebar.md") ? SIDEBAR : "Seite " + datei;
        }, Clock.systemUTC());
    }
}
