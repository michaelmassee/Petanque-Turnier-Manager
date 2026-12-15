package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KiAntwortBereinigungTest {

    @Test
    void entferntUeberschriftenFettKursivUndCode() {
        String antwort = """
                ## Neue Runde
                Klicke auf **Spielrunde neu** und dann *Weiter*. Die Formel `PTM.ALG.X` hilft.
                """;

        assertThat(KiAntwortBereinigung.bereinige(antwort))
                .isEqualTo("Neue Runde\nKlicke auf Spielrunde neu und dann Weiter. Die Formel PTM.ALG.X hilft.");
    }

    @Test
    void linksWerdenZuTextMitUrl() {
        assertThat(KiAntwortBereinigung.bereinige("Quelle: [Supermêlée](https://example.test/Supermelee)"))
                .isEqualTo("Quelle: Supermêlée (https://example.test/Supermelee)");
    }

    @Test
    void aufzaehlungenBleibenAlsBindestrichListe() {
        assertThat(KiAntwortBereinigung.bereinige("* erstens\n+ zweitens\n- drittens"))
                .isEqualTo("- erstens\n- zweitens\n- drittens");
    }

    @Test
    void codeblockZeilenUndUeberzaehligeLeerzeilenVerschwinden() {
        assertThat(KiAntwortBereinigung.bereinige("```\nA\n```\n\n\n\nB"))
                .isEqualTo("A\n\nB");
    }

    @Test
    void sternchenInRechnungenBleiben() {
        assertThat(KiAntwortBereinigung.bereinige("13 * 2 = 26")).isEqualTo("13 * 2 = 26");
    }
}
