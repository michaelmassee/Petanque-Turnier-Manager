/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Stoerung;

@DisplayName("PTM-Online-Aktivitätsstand eines Dokuments")
class PtmOnlineDokumentAktivitaetTest {

    private static final Instant START = Instant.parse("2026-11-30T10:00:00Z");

    /** Uhr, die nur auf Anweisung vorrückt. */
    private static final class TestUhr extends Clock {

        private Instant jetzt = START;

        void vor(Duration dauer) {
            jetzt = jetzt.plus(dauer);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return jetzt;
        }
    }

    private final TestUhr uhr = new TestUhr();
    private final PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(uhr);

    @Test
    @DisplayName("Ohne Aktivität ist die Ansicht leer")
    void leer() {
        Ansicht ansicht = aktivitaet.ansicht();

        assertThat(ansicht.aktivitaet()).isEmpty();
        assertThat(ansicht.zuletzt()).isEmpty();
        assertThat(ansicht.letzteUebertragung()).isEmpty();
        assertThat(ansicht.stoerung()).isEmpty();
        assertThat(ansicht.halt()).isEmpty();
        assertThat(ansicht.protokoll()).isEmpty();
        assertThat(ansicht.infoleiste()).isFalse();
        assertThat(aktivitaet.naechsteAenderung()).isEmpty();
    }

    @Test
    @DisplayName("Laufender Vorgang erscheint erst nach 500 ms")
    void aktivitaetMitMindestdauer() {
        aktivitaet.begonnen("Sende Rangliste …");
        assertThat(aktivitaet.ansicht().aktivitaet()).as("sofort").isEmpty();
        assertThat(aktivitaet.naechsteAenderung()).contains(Duration.ofMillis(500));

        uhr.vor(Duration.ofMillis(499));
        assertThat(aktivitaet.ansicht().aktivitaet()).as("knapp davor").isEmpty();

        uhr.vor(Duration.ofMillis(1));
        assertThat(aktivitaet.ansicht().aktivitaet()).contains("Sende Rangliste …");
        assertThat(aktivitaet.naechsteAenderung()).as("schon sichtbar").isEmpty();

        aktivitaet.beendet();
        assertThat(aktivitaet.ansicht().aktivitaet()).isEmpty();
    }

    @Test
    @DisplayName("Nur nennenswerte Vorgänge erscheinen als „Zuletzt“")
    void zuletztNurNennenswert() {
        aktivitaet.erledigt("12 Meldungen online angelegt", Bedeutung.NENNENSWERT);
        uhr.vor(Duration.ofMinutes(1));
        aktivitaet.erledigt("Rangliste übertragen", Bedeutung.ROUTINE);

        assertThat(aktivitaet.ansicht().zuletzt()).hasValueSatisfying(vermerk -> {
            assertThat(vermerk.text()).isEqualTo("12 Meldungen online angelegt");
            assertThat(vermerk.zeitpunkt()).isEqualTo(START);
        });
        assertThat(aktivitaet.ansicht().protokoll()).extracting(ProtokollEintrag::text)
                .containsExactly("Rangliste übertragen", "12 Meldungen online angelegt");
    }

    @Test
    @DisplayName("Gleiche Erfolge kurz hintereinander werden zusammengefasst")
    void gleicheErfolgeZusammengefasst() {
        for (int i = 0; i < 5; i++) {
            aktivitaet.erledigt("Rangliste übertragen", Bedeutung.ROUTINE);
            uhr.vor(Duration.ofSeconds(10));
        }

        assertThat(aktivitaet.ansicht().protokoll()).singleElement().satisfies(eintrag -> assertThat(
                eintrag.zeitpunkt()).as("jüngster Zeitpunkt").isEqualTo(START.plus(Duration.ofSeconds(40))));

        uhr.vor(PtmOnlineDokumentAktivitaet.ZUSAMMENFASSEN_INNERHALB);
        aktivitaet.erledigt("Rangliste übertragen", Bedeutung.ROUTINE);
        assertThat(aktivitaet.ansicht().protokoll()).as("nach längerer Pause neuer Eintrag").hasSize(2);
    }

    @Test
    @DisplayName("Protokoll hält höchstens fünf Einträge, neuester zuerst")
    void protokollBegrenzt() {
        for (int i = 1; i <= 7; i++) {
            aktivitaet.erledigt("Vorgang " + i, Bedeutung.ROUTINE);
        }

        assertThat(aktivitaet.ansicht().protokoll()).extracting(ProtokollEintrag::text)
                .containsExactly("Vorgang 7", "Vorgang 6", "Vorgang 5", "Vorgang 4", "Vorgang 3");
    }

    @Test
    @DisplayName("Störung: Infoleiste erst nach zwei Minuten, Beginn bleibt bei Wiederholungen")
    void stoerungMitSchwelle() {
        assertThat(aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", START.plusSeconds(3), 3)).as("neue Phase").isTrue();
        assertThat(aktivitaet.ansicht().infoleiste()).isFalse();
        assertThat(aktivitaet.naechsteAenderung()).contains(PtmOnlineDokumentAktivitaet.INFOLEISTE_AB);

        uhr.vor(Duration.ofMinutes(1));
        assertThat(aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", START.plusSeconds(66), 4)).as("gleiche Phase").isFalse();
        assertThat(aktivitaet.ansicht().stoerung()).hasValueSatisfying(stoerung -> {
            assertThat(stoerung.seit()).isEqualTo(START);
            assertThat(stoerung.wartend()).isEqualTo(4);
            assertThat(stoerung.naechsterVersuch()).contains(START.plusSeconds(66));
        });
        assertThat(aktivitaet.ansicht().protokoll()).as("Wiederholung ohne neuen Eintrag").hasSize(1);
        assertThat(aktivitaet.ansicht().infoleiste()).isFalse();

        uhr.vor(Duration.ofMinutes(1));
        assertThat(aktivitaet.ansicht().infoleiste()).isTrue();
    }

    @Test
    @DisplayName("Erfolgreicher Versand beendet die Störung und setzt die letzte Übertragung")
    void versandBeendetStoerung() {
        aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 0);
        uhr.vor(Duration.ofMinutes(3));

        assertThat(aktivitaet.erreicht(Kanal.VERSAND)).isTrue();
        assertThat(aktivitaet.ansicht().stoerung()).isEmpty();
        assertThat(aktivitaet.ansicht().infoleiste()).isFalse();
        assertThat(aktivitaet.ansicht().letzteUebertragung()).contains(START.plus(Duration.ofMinutes(3)));
        assertThat(aktivitaet.erreicht(Kanal.VERSAND)).as("ohne Störung").isFalse();
    }

    @Test
    @DisplayName("Erfolgreiche Abrufe verdecken keine scheiternden Übertragungen")
    void abrufBeendetKeineVersandstoerung() {
        aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 3);
        for (int minute = 1; minute <= 4; minute++) {
            uhr.vor(Duration.ofMinutes(1));
            assertThat(aktivitaet.erreicht(Kanal.ABRUF)).as("Abruf in Minute %d", minute).isFalse();
            aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 3);
        }

        Ansicht ansicht = aktivitaet.ansicht();
        assertThat(ansicht.stoerung()).hasValueSatisfying(stoerung -> {
            assertThat(stoerung.seit()).as("Phase läuft seit dem ersten Fehlschlag").isEqualTo(START);
            assertThat(stoerung.wartend()).isEqualTo(3);
        });
        assertThat(ansicht.infoleiste()).as("nach vier Minuten").isTrue();
        assertThat(ansicht.letzteUebertragung()).as("ein Abruf ist keine Übertragung").isEmpty();
    }

    @Test
    @DisplayName("Ein gescheiterter Abruf überschreibt keine Versandstörung, ein Abruf beendet seine eigene")
    void abrufstoerung() {
        aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 2);
        assertThat(aktivitaet.gestoert(Kanal.ABRUF, "Abruf gescheitert", null, 0)).isFalse();
        assertThat(aktivitaet.ansicht().stoerung()).map(Stoerung::grund).contains("Keine Verbindung");

        aktivitaet.erreicht(Kanal.VERSAND);
        assertThat(aktivitaet.gestoert(Kanal.ABRUF, "Abruf gescheitert", null, 0)).as("neue Phase").isTrue();
        assertThat(aktivitaet.erreicht(Kanal.ABRUF)).isTrue();
        assertThat(aktivitaet.ansicht().stoerung()).isEmpty();
    }

    @Test
    @DisplayName("Endgültiger Halt verlangt sofort die Infoleiste, bis er aufgehoben wird")
    void haltSofortInfoleiste() {
        aktivitaet.begonnen("Sende Rangliste …");
        aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 0);

        assertThat(aktivitaet.angehalten(new Halt("Turnier gelöscht"))).isTrue();
        assertThat(aktivitaet.angehalten(new Halt("Turnier gelöscht"))).as("schon angehalten").isFalse();
        Ansicht ansicht = aktivitaet.ansicht();
        assertThat(ansicht.halt().map(Halt::grund)).contains("Turnier gelöscht");
        assertThat(ansicht.stoerung()).isEmpty();
        assertThat(ansicht.infoleiste()).isTrue();
        assertThat(aktivitaet.naechsteAenderung()).isEmpty();

        aktivitaet.haltAufgehoben();
        assertThat(aktivitaet.ansicht().halt()).isEmpty();
        assertThat(aktivitaet.ansicht().infoleiste()).isFalse();
    }

    @Test
    @DisplayName("Fehler werden nie mit Erfolgen zusammengefasst")
    void fehlerNichtZusammengefasst() {
        aktivitaet.fehlgeschlagen("Abgleich fehlgeschlagen");
        aktivitaet.fehlgeschlagen("Abgleich fehlgeschlagen");

        assertThat(aktivitaet.ansicht().protokoll()).hasSize(2).allMatch(ProtokollEintrag::fehler);
    }
}
