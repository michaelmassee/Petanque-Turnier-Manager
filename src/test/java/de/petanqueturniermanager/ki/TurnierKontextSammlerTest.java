package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TurnierKontextSammlerTest {

    @Test
    void zugangsdatenUndInterneKennungenWerdenNichtGesendet() {
        assertThat(TurnierKontextSammler.istSendbar("Anzahl Bahnen")).isTrue();
        assertThat(TurnierKontextSammler.istSendbar("Spielrunde")).isTrue();
        assertThat(TurnierKontextSammler.istSendbar("PTM-Online Token")).isFalse();
        assertThat(TurnierKontextSammler.istSendbar("Upload Passwort")).isFalse();
        assertThat(TurnierKontextSammler.istSendbar("Rangliste Signatur")).isFalse();
        assertThat(TurnierKontextSammler.istSendbar("__intern")).isFalse();
    }

    @Test
    void langeWerteWerdenEinzeiligUndGekuerzt() {
        String gekuerzt = TurnierKontextSammler.gekuerzt("a\n b " + "x".repeat(300));

        assertThat(gekuerzt).startsWith("a b x").endsWith("…").hasSize(TurnierKontextSammler.MAX_WERTLAENGE + 1);
    }

    @Test
    void kontextTextEnthaeltSystemRundeBlaetterUndEinstellungenSortiert() {
        TurnierKontext kontext = new TurnierKontext("Schweizer", 3, 1, List.of("Meldeliste", "1. Spielrunde"),
                Map.of("Spielrunde", "3", "Anzahl Bahnen", "12"));

        assertThat(kontext.alsText())
                .contains("Turniersystem: Schweizer")
                .contains("Aktuelle Spielrunde: 3")
                .contains("Tabellenblaetter: Meldeliste, 1. Spielrunde")
                .containsSubsequence("- Anzahl Bahnen: 12", "- Spielrunde: 3");
    }
}
