package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;

class TurnierKontextSammlerTest {

    @Test
    void nurDefinierteEinstellungenMitFestemWertebereichSindSendbar() {
        assertThat(TurnierKontextSammler.istSendbar(ConfigProperty.from(ConfigPropertyType.INTEGER, "Anzahl Bahnen")))
                .isTrue();
        assertThat(TurnierKontextSammler.istSendbar(ConfigProperty.from(ConfigPropertyType.BOOLEAN, "Anwurf")))
                .isTrue();
        assertThat(TurnierKontextSammler.istSendbar(AuswahlConfigProperty.from("Meldeliste Sortierung"))).isTrue();
        assertThat(TurnierKontextSammler.istSendbar(
                ConfigProperty.from(ConfigPropertyType.STRING, "Startzeit").kompaktesTextfeld())).isTrue();

        assertThat(TurnierKontextSammler.istSendbar(ConfigProperty.from(ConfigPropertyType.STRING, "Gruppe")))
                .as("Freitext").isFalse();
        assertThat(TurnierKontextSammler.istSendbar(HeaderFooterConfigProperty.from("Fußzeile links")))
                .as("Kopf-/Fußzeile").isFalse();
        assertThat(TurnierKontextSammler.istSendbar(ConfigProperty.from(ConfigPropertyType.COLOR, "Farbe")))
                .as("Farbe").isFalse();
        assertThat(TurnierKontextSammler.istSendbar(
                ConfigProperty.from(ConfigPropertyType.INTEGER, "Rangliste Signatur").intern()))
                .as("interner Zustand").isFalse();
    }

    @Test
    void nichtDefinierteDokumenteigenschaftenWieWhatsAppChatsWerdenNieGelesen() {
        Map<String, String> dokument = Map.of(
                "Anzahl Bahnen", "12",
                "WhatsApp Chat", "4915112345678@s.whatsapp.net",
                "Kontakt Telefon", "0151 12345678");
        List<ConfigProperty<?>> definiert = List.of(ConfigProperty.from(ConfigPropertyType.INTEGER, "Anzahl Bahnen"));

        Map<String, String> einstellungen = TurnierKontextSammler.waehleEinstellungen(definiert,
                name -> dokument.getOrDefault(name, ""));

        assertThat(einstellungen).containsExactly(Map.entry("Anzahl Bahnen", "12"));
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
