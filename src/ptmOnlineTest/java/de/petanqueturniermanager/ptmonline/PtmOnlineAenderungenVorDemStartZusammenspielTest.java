/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.ptmonline.PtmOnlineWebApi.Person;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;

/**
 * Online-Pflege eines verbundenen Turniers bis zum Start (E-40) gegen den lokal gestarteten Worker: Korrekturen und
 * neue Anmeldungen der Turnierleitung kommen ohne „Abgleichen“ ins Dokument; die erste Runde übernimmt sie vorher
 * selbst und hält an, wenn sich die Teilnehmer dadurch geändert haben.
 */
class PtmOnlineAenderungenVorDemStartZusammenspielTest extends BasePtmOnlineZusammenspielTest {

    private static final LocalDate IN_EINEM_MONAT = LocalDate.now().plusMonths(1);
    private static final Person[] NACHZUEGLER = { Person.gast("Nora", "Nachtrag"), Person.gast("Nils", "Nachtrag"),
            Person.gast("Nele", "Nachtrag") };

    @Test
    void onlineKorrigierterNameKommtOhneAbgleichInsDokument() throws Exception {
        Map<String, Person[]> teams = verbundenMitTeams(2);
        String id = teams.keySet().iterator().next();
        Person erste = teams.get(id)[0];

        online.vornameSetzen(turnierId, id, "Korrigiert");

        warteBis("korrigierter Name in der Meldeliste",
                () -> ziel.findeZeileMitName("Korrigiert " + erste.nachname()) > 0);
        assertThat(ziel.findeZeileMitName(erste.name())).as("alter Name ersetzt").isNotPositive();
    }

    @Test
    void neueOnlineAnmeldungKommtOhneAbgleichInsDokument() throws Exception {
        verbundenMitTeams(2);

        online.anmelden(turnierId, NACHZUEGLER);

        warteBis("neue Anmeldung in der Meldeliste", () -> ziel.findeZeileMitName(NACHZUEGLER[0].name()) > 0);
    }

    @Test
    void ersteRundeUebernimmtNeueAnmeldungenUndHaeltAn() throws Exception {
        // Das Schweizer System lost ab sechs Teams aus.
        Map<String, Person[]> teams = verbundenMitTeams(6);
        for (Person[] team : teams.values()) {
            einchecken(zeile(team[0]));
        }
        // Ohne Hintergrund: nur der Pflichtabruf der ersten Runde kann die neue Anmeldung übernehmen.
        PtmOnlineLiveBeobachter.zuruecksetzenFuerTest();
        online.anmelden(turnierId, NACHZUEGLER);

        SchweizerSpielrundeSheetNaechste runde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
        runde.getKonfigurationSheet().setSpielrundeSpielbahn(SpielrundeSpielbahn.N);
        warteBisKeineVerarbeitungLaeuft();

        assertThatThrownBy(() -> wieImSheetRunner(runde::doRun)).as("erste Runde angehalten")
                .isInstanceOf(AssertionError.class).hasRootCauseInstanceOf(GenerateException.class);
        assertThat(runde.getXSpreadSheet()).as("keine Spielrunde").isNull();
        assertThat(ziel.findeZeileMitName(NACHZUEGLER[0].name())).as("neue Anmeldung übernommen").isPositive();

        assertThat(schweizerRundeAuslosen()).as("zweiter Start läuft durch").hasSize(teams.size());
    }

    /** Verbundenes Triplette-Turnier mit vollständigen, abgeglichenen Online-Anmeldungen; Online-ID → Team. */
    private Map<String, Person[]> verbundenMitTeams(int anzahl) throws Exception {
        turnierAnlegen(Formation.TRIPLETTE, IN_EINEM_MONAT);
        Map<String, Person[]> teams = vollstaendigeTeams(anzahl);
        verbinden();
        abgleichen();
        return teams;
    }
}
