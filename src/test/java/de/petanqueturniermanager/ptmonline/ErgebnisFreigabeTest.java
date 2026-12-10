/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Freigabemodus gemeldeter Ergebnisse (E-52): Werte für PTM-Online und Übernahme des älteren Schalters. */
class ErgebnisFreigabeTest {

    @Test
    void onlineWerteWiePtmOnline() {
        assertThat(ErgebnisFreigabe.SOFORT.onlineWert()).isEqualTo("immediate");
        assertThat(ErgebnisFreigabe.GEGNER.onlineWert()).isEqualTo("opponent");
        assertThat(ErgebnisFreigabe.TURNIERLEITUNG.onlineWert()).isEqualTo("director");
        assertThat(ErgebnisFreigabe.STANDARD).isEqualTo(ErgebnisFreigabe.SOFORT);
    }

    @Test
    void gespeicherteAuswahlGilt() {
        assertThat(ErgebnisFreigabe.aus("GEGNER", true)).isEqualTo(ErgebnisFreigabe.GEGNER);
        assertThat(ErgebnisFreigabe.aus("sofort", true)).isEqualTo(ErgebnisFreigabe.SOFORT);
    }

    /** Ältere Dokumente: Wie bisher eingetragen wurde, gilt weiter – „Turnierleitung prüft“ wird nicht still „sofort“. */
    @Test
    void ohneAuswahlGiltDerAeltereSchalter() {
        assertThat(ErgebnisFreigabe.aus("", true)).isEqualTo(ErgebnisFreigabe.TURNIERLEITUNG);
        assertThat(ErgebnisFreigabe.aus("", false)).isEqualTo(ErgebnisFreigabe.SOFORT);
        assertThat(ErgebnisFreigabe.aus("unbekannt", true)).isEqualTo(ErgebnisFreigabe.TURNIERLEITUNG);
    }
}
