/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.status.Abhilfe;

@DisplayName("Verweigerter Zugriff auf PTM-Online")
class PtmOnlineZugriffsfehlerTest {

    @BeforeAll
    static void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    @Test
    @DisplayName("401 heißt Schlüssel ungültig, 403 kein Zugriff auf das Turnier")
    void unterscheidetSchluesselUndTurnierzugriff() {
        assertThat(PtmOnlineZugriffsfehler.aus(new PtmOnlineHttpException(401, "{\"error\":\"Invalid or inactive API key\"}")))
                .contains(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG);
        assertThat(PtmOnlineZugriffsfehler.aus(new PtmOnlineHttpException(403,
                "{\"error\":\"Zugriff verweigert\",\"details\":{\"code\":\"tournament_access_denied\"}}")))
                .contains(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF);
        assertThat(PtmOnlineZugriffsfehler.aus(new PtmOnlineHttpException(403, "{\"error\":\"Zugriff verweigert\"}")))
                .as("403 ohne Code").contains(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF);
    }

    @Test
    @DisplayName("Netz- und andere HTTP-Fehler sind keine Zugriffsfehler")
    void andereFehlerSindKeineZugriffsfehler() {
        assertThat(PtmOnlineZugriffsfehler.aus(new IOException("offline"))).isEmpty();
        assertThat(PtmOnlineZugriffsfehler.aus(new PtmOnlineHttpException(500, "kaputt"))).isEmpty();
        assertThat(PtmOnlineZugriffsfehler.aus(new PtmOnlineHttpException(404, "{}"))).isEmpty();
    }

    @Test
    @DisplayName("Versandstopps werden ihrem Zugriffsfehler zugeordnet")
    void ordnetVersandstoppsZu() {
        assertThat(PtmOnlineZugriffsfehler.aus(VersandStopp.SCHLUESSEL_UNGUELTIG))
                .contains(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG);
        assertThat(PtmOnlineZugriffsfehler.aus(VersandStopp.KEIN_TURNIERZUGRIFF))
                .contains(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF);
        assertThat(PtmOnlineZugriffsfehler.aus(VersandStopp.NETZ)).isEmpty();
        assertThatThrownBy(() -> PtmOnlineZugriffsfehler.meldungFuer(VersandStopp.SERVERFEHLER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Fehlertext der Menüaktionen nennt Grund und Abhilfe statt eines Verbindungsfehlers")
    void fehlertextNenntGrund() {
        String text = PtmOnlineFehlerText.fuer(new PtmOnlineHttpException(403, "{\"error\":\"Zugriff verweigert\"}"));

        assertThat(text).isEqualTo(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF.meldung())
                .doesNotContain("Zugriff verweigert");
    }

    @Test
    @DisplayName("Fremdes Turnier bietet Trennen und Zugangsdaten an, ungültiger Schlüssel nur die Zugangsdaten")
    void haltBietetPassendeAbhilfen() {
        assertThat(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF.halt().abhilfen())
                .containsExactly(Abhilfe.VERBINDUNG_TRENNEN, Abhilfe.ZUGANGSDATEN);
        assertThat(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG.halt().abhilfen())
                .containsExactly(Abhilfe.ZUGANGSDATEN);
    }

    @Test
    @DisplayName("Alle Texte sind vorhanden")
    void alleTexteVorhanden() {
        for (PtmOnlineZugriffsfehler fehler : PtmOnlineZugriffsfehler.values()) {
            assertThat(fehler.halt().grund()).doesNotStartWith("!").doesNotContain("sidebar.");
            assertThat(fehler.meldung()).doesNotStartWith("!").doesNotContain("ptmonline.fehler.");
            assertThat(fehler.nurLokalGetrennt()).contains(fehler.grund()).doesNotContain("{0}");
        }
    }
}
