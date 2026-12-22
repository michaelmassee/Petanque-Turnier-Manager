/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.sun.star.frame.InfobarType;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.NamensPruefung.Befund;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;

/** Für PTM-Online braucht jeder Spieler Vor- und Nachname mit je mindestens zwei Zeichen. */
class NamensPruefungTest {

    @BeforeAll
    static void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    @ParameterizedTest
    @CsvSource({ "Michael, Müller", "M., Müller", "Jo, Li", "Maria, van der Berg" })
    void vollstaendigeNamen(String vorname, String nachname) {
        assertThat(NamensPruefung.pruefe(Formation.TETE, List.of(spieler(vorname, nachname, 4)))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(emptyValue = "", value = {
            "Michael, '', Zeile 4: Michael (Nachname fehlt)",
            "'', Müller, Zeile 4: Müller (Vorname fehlt)",
            "M, Müller, Zeile 4: M Müller (Vorname zu kurz)",
            "Michael, M, Zeile 4: Michael M (Nachname zu kurz)",
            "M, '', 'Zeile 4: M (Vorname zu kurz, Nachname fehlt)'",
            "Michael Müller, '', Zeile 4: Michael Müller (Nachname fehlt – steht er in der Vorname-Spalte?)" })
    void unvollstaendigeNamenNennenZeileUndMangel(String vorname, String nachname, String erwartet) {
        List<Befund> befunde = NamensPruefung.pruefe(Formation.TETE, List.of(spieler(vorname, nachname, 4)));

        assertThat(befunde).singleElement().extracting(Befund::anzeige).isEqualTo(erwartet);
    }

    @Test
    void alleSpielerEinesTeamsWerdenGleichGeprueft() {
        List<MeldelisteSpielerDaten> dritterUnvollstaendig = List.of(spieler("Anna", "Adler", 4),
                spieler("Arno", "Amsel", 4), spieler("Ada", "", 4));

        assertThat(NamensPruefung.istVollstaendig(Formation.TRIPLETTE, dritterUnvollstaendig)).isFalse();
        assertThat(NamensPruefung.istVollstaendig(Formation.TRIPLETTE, dritterUnvollstaendig.subList(0, 2)))
                .as("Triplette zu zweit ist kein Namensfehler").isTrue();
    }

    @Test
    void nurTeamnameIstNieBetroffen() {
        assertThat(NamensPruefung.pruefe(Formation.NUR_TEAMNAME, List.of(spieler("A", "", 4)))).isEmpty();
        assertThat(NamensPruefung.istVollstaendig(Formation.NUR_TEAMNAME, List.of(spieler("A", "", 4)))).isTrue();
    }

    @Test
    void beiSupermeleeZaehltNurDerAktiveSpieltag() {
        MeldelisteZiel ziel = mock(MeldelisteZiel.class);
        when(ziel.getFormation()).thenReturn(Formation.TETE);
        when(ziel.leseAlleSpielerRoh()).thenReturn(List.of(spieler("Michael", "", 4), spieler("Petra", "", 5)));
        when(ziel.zeilenDesAktivenSpieltags()).thenReturn(Optional.of(Set.of(5)));

        assertThat(NamensPruefung.pruefe(ziel)).extracting(Befund::zeile1Basiert).containsExactly(5);
    }

    @Test
    void langeListeWirdGekuerzt() {
        List<Befund> befunde = NamensPruefung.pruefe(Formation.TETE,
                List.of(spieler("Anna", "", 4), spieler("Ben", "", 5), spieler("Clara", "", 6)));

        assertThat(NamensPruefung.liste(befunde, 2, "|"))
                .isEqualTo("Zeile 4: Anna (Nachname fehlt)|Zeile 5: Ben (Nachname fehlt)|…");
        assertThat(NamensPruefung.liste(befunde, 3, "|")).doesNotContain("…");
    }

    @Test
    void infoleisteIstGelbUndNenntDieBetroffenen() {
        Inhalt inhalt = PtmOnlineNamensHinweis.inhalt(
                NamensPruefung.pruefe(Formation.TETE, List.of(spieler("Anna", "", 1004))));

        assertThat(inhalt.typ()).isEqualTo(InfobarType.WARNING);
        assertThat(inhalt.text()).contains("Zeile 1004: Anna (Nachname fehlt)").doesNotContain("{0}");
    }

    private static MeldelisteSpielerDaten spieler(String vorname, String nachname, int zeile) {
        return new MeldelisteSpielerDaten(vorname, nachname, null, zeile);
    }
}
