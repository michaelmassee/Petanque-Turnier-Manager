package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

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
}
