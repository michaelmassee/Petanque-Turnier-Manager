package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class KiFehlerTextTest {

    @BeforeEach
    void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    @Test
    void abgelehnteAnfrageNenntStatusOhneApiBody() {
        String text = KiFehlerText.fuer(new KiApiException("Gemini", 400, "{\"error\":\"API key not valid\"}"));

        assertThat(text).contains("HTTP 400").contains("API-Key").doesNotContain("API key not valid");
    }

    @Test
    void kontingentUndAnbieterstoerungWerdenUnterschieden() {
        assertThat(KiFehlerText.fuer(new KiApiException("Claude", 429, ""))).contains("Kontingent");
        assertThat(KiFehlerText.fuer(new KiApiException("Claude", 503, ""))).contains("überlastet");
    }

    @Test
    void zeitueberschreitungUndVerbindungsfehler() {
        assertThat(KiFehlerText.fuer(new HttpTimeoutException("timeout"))).contains("nicht rechtzeitig");
        assertThat(KiFehlerText.fuer(new IOException(new ConnectException("refused")))).contains("Keine Verbindung");
    }

    @Test
    void leereAntwort() {
        assertThat(KiFehlerText.fuer(new KiLeereAntwortException())).contains("keine Antwort");
    }

    @Test
    void unbekannterFehlerNenntNurDenTyp() {
        assertThat(KiFehlerText.fuer(new NoClassDefFoundError("com/google/gson/Gson")))
                .contains("NoClassDefFoundError").doesNotContain("gson");
    }
}
