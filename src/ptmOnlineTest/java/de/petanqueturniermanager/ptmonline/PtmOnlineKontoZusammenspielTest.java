/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.onlinesync.PtmOnlineKonto;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoErgebnis;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoPruefung;
import de.petanqueturniermanager.onlinesync.PtmOnlineZugang;

/**
 * Kontoabfrage der Optionsseite „PTM Online“ gegen den lokal gestarteten Worker: Der Rechner erfährt, mit welchem
 * Konto und welchem Schlüssel er verbunden ist; ein unbekannter Schlüssel wird als ungültig erkannt.
 */
class PtmOnlineKontoZusammenspielTest extends BasePtmOnlineZusammenspielTest {

    @Test
    void kontoUndSchluesselbezeichnungDesVerbundenenRechners() {
        PtmOnlineKontoErgebnis ergebnis = PtmOnlineKontoPruefung.pruefe(server.apiKey(), server.baseUrl(),
                Clock.systemUTC());

        assertThat(ergebnis).isInstanceOfSatisfying(PtmOnlineKontoErgebnis.Bestaetigt.class,
                bestaetigt -> {
                    assertThat(bestaetigt.nachweis().konto())
                            .isEqualTo(new PtmOnlineKonto("PTM E2E", "E2E Leitung", "e2e-leitung@example.test"));
                    assertThat(bestaetigt.nachweis()
                            .gehoertZu(new PtmOnlineZugang(server.apiKey(), server.baseUrl()))).isTrue();
                });
    }

    @Test
    void unbekannterSchluesselIstUngueltig() {
        PtmOnlineKontoErgebnis ergebnis = PtmOnlineKontoPruefung.pruefe("ptm_unbekannt_" + server.apiKey(),
                server.baseUrl(), Clock.systemUTC());

        assertThat(ergebnis).isInstanceOf(PtmOnlineKontoErgebnis.SchluesselUngueltig.class);
    }
}
