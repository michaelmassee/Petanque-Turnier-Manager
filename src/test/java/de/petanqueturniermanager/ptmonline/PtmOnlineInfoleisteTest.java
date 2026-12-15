/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.frame.InfobarType;

import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet;

/** Inhalt der PTM-Online-Infoleiste, ohne LibreOffice. */
@DisplayName("PTM-Online-Infoleiste: Inhalt")
class PtmOnlineInfoleisteTest {

    @BeforeAll
    static void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    @DisplayName("Ohne Problem keine Infoleiste")
    void ohneProblemLeer() {
        PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(Clock.fixed(START, ZoneOffset.UTC));

        assertThat(PtmOnlineInfoleiste.inhalt(aktivitaet.ansicht())).isEmpty();
    }

    @Test
    @DisplayName("Verweigerter Turnierzugriff: rot, mit Trennen und Zugangsdaten")
    void keinTurnierzugriffMitKnoepfen() {
        PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(Clock.fixed(START, ZoneOffset.UTC));
        aktivitaet.angehalten(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF.halt());

        Inhalt inhalt = PtmOnlineInfoleiste.inhalt(aktivitaet.ansicht()).orElseThrow();

        assertThat(inhalt.typ()).isEqualTo(InfobarType.DANGER);
        assertThat(inhalt.text()).isEqualTo(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF.halt().grund());
        assertThat(inhalt.knoepfe()).extracting(Knopf::kommando).containsExactly(
                ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_PTMONLINE_VERBINDUNG_TRENNEN,
                ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_PTMONLINE_ZUGANGSDATEN);
        assertThat(inhalt.knoepfe()).extracting(Knopf::beschriftung)
                .allSatisfy(text -> assertThat(text).doesNotStartWith("!").doesNotContain("ptmonline."));
    }

    @Test
    @DisplayName("Halt ohne Abhilfe: rot, ohne Schaltflächen")
    void haltOhneAbhilfe() {
        PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(Clock.fixed(START, ZoneOffset.UTC));
        aktivitaet.angehalten(new Halt("Anderes Dokument hat übernommen"));

        Inhalt inhalt = PtmOnlineInfoleiste.inhalt(aktivitaet.ansicht()).orElseThrow();

        assertThat(inhalt.typ()).isEqualTo(InfobarType.DANGER);
        assertThat(inhalt.knoepfe()).isEmpty();
    }

    @Test
    @DisplayName("Lange Störung: gelb, ohne Schaltflächen")
    void stoerungOhneKnoepfe() {
        VerstellbareUhr uhr = new VerstellbareUhr();
        PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(uhr);
        aktivitaet.gestoert(Kanal.VERSAND, "Keine Verbindung", null, 3);
        uhr.vor(PtmOnlineDokumentAktivitaet.INFOLEISTE_AB);

        Inhalt inhalt = PtmOnlineInfoleiste.inhalt(aktivitaet.ansicht()).orElseThrow();

        assertThat(inhalt).isEqualTo(new Inhalt(inhalt.titel(), "Keine Verbindung", InfobarType.WARNING, List.of()));
    }

    private static final class VerstellbareUhr extends Clock {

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
}
