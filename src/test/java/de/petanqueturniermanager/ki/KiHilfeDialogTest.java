package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class KiHilfeDialogTest {

    @Test
    void ohneEntwurfKommtDieFrageZurueck() {
        assertThat(KiHilfeDialog.eingabeNachRuecknahme("Wie lose ich aus?", "  ")).isEqualTo("Wie lose ich aus?");
    }

    @Test
    void entwurfWirdBeiAbbruchOderFehlerNichtUeberschrieben() {
        assertThat(KiHilfeDialog.eingabeNachRuecknahme("Wie lose ich aus?", "Und wie drucke ich?\n"))
                .isEqualTo("Wie lose ich aus?\n\nUnd wie drucke ich?");
    }

    @Test
    void leererVerlaufZeigtHinweisWoWasErscheint() {
        assertThat(KiHilfeDialog.verlaufAlsText(List.of(), null, "Du", "KI", "Hier erscheint das Gespräch."))
                .isEqualTo("Hier erscheint das Gespräch.");
    }

    @Test
    void sprecherSindMarkiertUndJederAustauschAbgesetzt() {
        List<KiNachricht> verlauf = List.of(KiNachricht.frage("Frage 1"), KiNachricht.antwort("Antwort 1\n"),
                KiNachricht.frage("Frage 2"));

        String text = KiHilfeDialog.verlaufAlsText(verlauf, "Fehler", "Du", "KI", "leer");

        assertThat(text).isEqualTo("""
                ► Du
                Frage 1

                ► KI
                Antwort 1

                %s

                ► Du
                Frage 2

                Fehler
                """.formatted("─".repeat(40)));
    }
}
