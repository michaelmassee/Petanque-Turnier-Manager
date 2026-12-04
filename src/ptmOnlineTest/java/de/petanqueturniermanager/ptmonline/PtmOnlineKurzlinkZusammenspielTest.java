/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.HttpURLConnection;
import java.net.URI;
import java.time.LocalDate;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;

/**
 * „Kurzlink für Bildschirm anzeigen“ gegen den lokal gestarteten Worker: PTM holt über die Sync-API den Kurzlink der
 * Live-Turnierseite. Er bleibt beim erneuten Abruf gleich und leitet auf dieselbe Seite weiter wie „Live-Turnierseite
 * öffnen“ (Turnierseite mit Anzeige-Schlüssel).
 */
class PtmOnlineKurzlinkZusammenspielTest extends BasePtmOnlineZusammenspielTest {

    private static final LocalDate IN_EINEM_MONAT = LocalDate.now().plusMonths(1);

    @Test
    void kurzlinkLeitetAufDieLiveTurnierseiteMitAnzeigeSchluesselWeiter() throws Exception {
        turnierAnlegen(Formation.DOUBLETTE, IN_EINEM_MONAT);
        verbinden();
        TournamentSyncClient client = new TournamentSyncClient(server.baseUrl(), server.apiKey());

        String kurzlink = client.holeKurzlink(turnierId).orElseThrow();
        assertThat(kurzlink).as("Kurzlink").matches(Pattern.quote(server.baseUrl()) + "/k/[a-z0-9]{6}");
        assertThat(client.holeKurzlink(turnierId)).as("erneuter Abruf ändert den Kurzlink nicht").contains(kurzlink);

        HttpURLConnection verbindung = (HttpURLConnection) URI.create(kurzlink).toURL().openConnection();
        verbindung.setInstanceFollowRedirects(false);
        try {
            assertThat(verbindung.getResponseCode()).as("Weiterleitung").isEqualTo(HttpURLConnection.HTTP_MOVED_TEMP);
            String schluessel = client.holeAnzeigeSchluessel(turnierId);
            assertThat(verbindung.getHeaderField("Location")).as("Ziel wie „Live-Turnierseite öffnen“")
                    .isEqualTo(server.baseUrl() + "/turnierseite/" + turnierId + "?share=" + schluessel);
        } finally {
            verbindung.disconnect();
        }
    }
}
