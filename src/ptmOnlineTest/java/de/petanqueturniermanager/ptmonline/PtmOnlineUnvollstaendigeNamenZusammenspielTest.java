/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.PtmOnlineWebApi.Person;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.ui.PtmOnlineVerbindenTestZugang;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetUpdate;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

/**
 * Unvollständige Spielernamen gegen den lokal gestarteten Worker: Verbinden ist gesperrt, bei bestehender Verbindung
 * bleibt die Meldung lokal und geht nach der Korrektur von selbst online.
 */
class PtmOnlineUnvollstaendigeNamenZusammenspielTest extends BasePtmOnlineZusammenspielTest {

    private static final LocalDate IN_EINEM_MONAT = LocalDate.now().plusMonths(1);
    private static final Person LENA = Person.gast("Lena", "Lokal");
    private static final Person LARS_OHNE_NACHNAME = Person.gast("Lars", "");
    private static final Person LARS = Person.gast("Lars", "Lind");
    private static final Person[] TEAM_A = { Person.gast("Anna", "Adler"), Person.gast("Arno", "Amsel") };

    @Test
    void verbindenIstGesperrtBisDieNamenVollstaendigSind() throws Exception {
        turnierAnlegen(Formation.DOUBLETTE, IN_EINEM_MONAT);
        int zeile = lokaleMeldung(LENA, LARS_OHNE_NACHNAME);
        meldelisteAktualisieren();

        assertThat(PtmOnlineVerbindenTestZugang.verbinden(wkingSpreadsheet, system, spieltagNr,
                server.zugangsdaten(), turnier(), BasePtmOnlineZusammenspielTest::starteUndWarte)).isFalse();
        assertThat(new PtmOnlineRegistrationMapping(wkingSpreadsheet, system, spieltagNr).getTournamentId())
                .as("Dokument bleibt unverbunden").isEmpty();

        namenSetzen(zeile, LENA, LARS);
        verbinden();
        abgleichen();

        assertThat(onlineAnmeldungVon(LENA, LARS)).as("nach der Korrektur online").isNotNull();
    }

    @Test
    void unvollstaendigeNachmeldungBleibtLokalUndGehtNachDerKorrekturOnline() throws Exception {
        verbundenMitTeamA();
        lokaleMeldung(LENA, LARS_OHNE_NACHNAME);
        meldelisteAktualisieren();

        abgleichen();
        assertThat(onlineNamen()).as("nur das vollständige Team").containsExactly(namen(TEAM_A));
        assertThat(konfliktArten()).as("nicht gesendet, also auch nicht abgelehnt")
                .doesNotContain(KonfliktArt.AUFTRAG_ABGELEHNT);

        namenSetzen(zeile(LENA), LENA, LARS);
        anstossen();
        warteBis("korrigierte Nachmeldung online", () -> onlineNamen().contains(namen(LENA, LARS)));
    }

    @Test
    void gekuerzterNameEinerVerknuepftenMeldungLaesstDenOnlineStandUnveraendert() throws Exception {
        verbundenMitTeamA();
        int zeile = zeile(TEAM_A[0]);

        namenSetzen(zeile, TEAM_A[0], Person.gast("Arno", ""));
        abgleichen();
        assertThat(onlineNamen()).as("online bleibt der bisherige Name").containsExactly(namen(TEAM_A));

        Person arnold = Person.gast("Arno", "Arnold");
        namenSetzen(zeile, TEAM_A[0], arnold);
        abgleichen();
        assertThat(onlineNamen()).containsExactly(namen(TEAM_A[0], arnold));
    }

    @Test
    void abgelehnteMeldungGehtNachNamensaenderungOhneKonfliktlisteOnline() throws Exception {
        verbundenMitTeamA();
        online.anmelden(turnierId, LENA, LARS);
        lokaleMeldung(LENA, LARS);
        meldelisteAktualisieren();
        anstossen();
        warteBis("gleichnamige Anlage abgelehnt", this::hatAbgelehnten);

        Person ludwig = Person.gast("Ludwig", "Lind");
        namenSetzen(zeile(LENA), LENA, ludwig);
        anstossen();

        warteBis("mit neuem Namen online", () -> onlineNamen().contains(namen(LENA, ludwig)));
        assertThat(hatAbgelehnten()).as("Ablehnung erledigt").isFalse();
    }

    private void verbundenMitTeamA() throws Exception {
        turnierAnlegen(Formation.DOUBLETTE, IN_EINEM_MONAT);
        online.anmelden(turnierId, TEAM_A);
        verbinden();
        abgleichen();
    }

    private OnlineTournamentDto turnier() {
        OnlineTournamentDto turnier = new OnlineTournamentDto();
        turnier.id = turnierId;
        turnier.name = "E2E";
        turnier.type = onlineTyp;
        turnier.registrationType = anmeldeTyp;
        turnier.status = "registration";
        return turnier;
    }

    private List<Set<String>> onlineNamen() throws Exception {
        return online.anmeldungen(turnierId).stream().map(BasePtmOnlineZusammenspielTest::personen).toList();
    }

    private void namenSetzen(int zeile, Person... personen) throws Exception {
        List<SpielerMitVerein> spieler = List.of(personen).stream().map(person -> new SpielerMitVerein(0,
                person.vorname(), person.nachname(), null, null, List.of(), List.of(), null)).toList();
        wieImSheetRunner(() -> ziel.ersetzeSpielerNamen(zeile, spieler));
    }

    private void meldelisteAktualisieren() throws Exception {
        wieImSheetRunner(new SchweizerMeldeListeSheetUpdate(wkingSpreadsheet)::upDateSheet);
    }

    private void anstossen() {
        PtmOnlineLiveBeobachter.anstossen(wkingSpreadsheet.getWorkingSpreadsheetDocument());
    }

    private boolean hatAbgelehnten() {
        Optional<AuftragsBestand> bestand = PtmOnlineAuftraege.geladen(
                wkingSpreadsheet.getWorkingSpreadsheetDocument(), spieltagNr);
        return bestand.map(b -> !PtmOnlineAuftraege.abgelehnteFaelle(b).isEmpty()).orElse(false);
    }
}
