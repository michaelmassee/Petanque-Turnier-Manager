package de.petanqueturniermanager.ki;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class WikiSeitenAuswahlTest {

    private static final WikiSeite HOME = new WikiSeite("Home", "Home", "Überblick über PTM");
    private static final WikiSeite VERGLEICH = new WikiSeite("Systemvergleich", "Systemvergleich", "Systeme im Vergleich");
    private static final WikiSeite SUPERMELEE = new WikiSeite("Supermelee", "Supermêlée", "Mêlée mit wechselnden Partnern");
    private static final WikiSeite SCHWEIZER = new WikiSeite("Schweizer-System", "Schweizer System",
            "Auslosung nach Punkten. Supermelee wird hier nur erwähnt.");
    private static final WikiSeite WHATSAPP = new WikiSeite("WhatsApp", "WhatsApp", "Nachrichten verschicken");
    private static final List<WikiSeite> ALLE = List.of(HOME, VERGLEICH, SUPERMELEE, SCHWEIZER, WHATSAPP);

    @Test
    void ueberblickIstImmerDabeiDanachPassendeSeitenNachPunkten() {
        List<WikiSeite> auswahl = WikiSeitenAuswahl.waehle(ALLE, "Wie lege ich eine Supermêlée an?", 40_000);

        assertThat(auswahl).extracting(WikiSeite::slug)
                .containsExactly("Home", "Systemvergleich", "Supermelee", "Schweizer-System");
    }

    @Test
    void seitenOhneTrefferBleibenDraussen() {
        List<WikiSeite> auswahl = WikiSeitenAuswahl.waehle(ALLE, "Wie lege ich eine Supermelee an?", 40_000);

        assertThat(auswahl).extracting(WikiSeite::slug).doesNotContain("WhatsApp");
    }

    @Test
    void budgetBegrenztDieGesamtlaenge() {
        WikiSeite lang = new WikiSeite("Supermelee", "Supermêlée", "x".repeat(10_000));

        List<WikiSeite> auswahl = WikiSeitenAuswahl.waehle(List.of(HOME, lang), "supermelee", 5_000);

        int gesamt = auswahl.stream().mapToInt(s -> s.text().length()).sum();
        assertThat(gesamt).isLessThanOrEqualTo(5_000);
        assertThat(auswahl).extracting(WikiSeite::slug).containsExactly("Home", "Supermelee");
    }

    @Test
    void stichwoerterOhneAkzenteUndFuellwoerter() {
        assertThat(WikiSeitenAuswahl.stichwoerter("Wie funktioniert die Mêlée-Anmeldung für Größe?"))
                .containsExactly("funktioniert", "melee", "anmeldung", "grosse");
    }
}
