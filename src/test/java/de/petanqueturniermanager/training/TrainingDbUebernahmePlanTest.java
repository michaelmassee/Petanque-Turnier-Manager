/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

class TrainingDbUebernahmePlanTest {

	private static final String GAST = TrainingStammspieler.gastBezeichnung();

	private static final List<TrainingStammspieler> BESTAND = List.of(
			new TrainingStammspieler("Überherrn 1", "Hans Müller", true, "A"),
			new TrainingStammspieler(GAST, "Gerd Gast", false, ""));

	@Test
	void ganzeMannschaft_wirdAngelegtUndIhreSpielerEingetragen() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND,
				List.of(new TrainingDbEintrag("Petra Klein", "Überherrn 2", true),
						new TrainingDbEintrag("Klaus Groß", "Überherrn 2", true)));

		assertThat(ergebnis.neueMannschaften()).containsExactly("Überherrn 2");
		assertThat(ergebnis.stammspieler()).endsWith(
				new TrainingStammspieler("Überherrn 2", "Petra Klein", false, ""),
				new TrainingStammspieler("Überherrn 2", "Klaus Groß", false, ""));
		assertThat(ergebnis.neueSpieler()).isEqualTo(2);
		assertThat(ergebnis.davonGaeste()).isZero();
	}

	@Test
	void einzelnerSpieler_kommtInSeineMannschaft_wennSieImBlattSteht() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND,
				List.of(new TrainingDbEintrag("Petra Klein", "ÜBERHERRN 1", false)));

		assertThat(ergebnis.neueMannschaften()).isEmpty();
		assertThat(ergebnis.stammspieler()).last()
				.as("Schreibweise des Blatts").isEqualTo(new TrainingStammspieler("Überherrn 1", "Petra Klein", false, ""));
	}

	@Test
	void einzelnerSpieler_ohneMannschaftOderMitFremderMannschaft_wirdGast() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND,
				List.of(new TrainingDbEintrag("Ohne Mannschaft", "", false),
						new TrainingDbEintrag("Aus Saarlouis", "Saarlouis 1", false)));

		assertThat(ergebnis.neueMannschaften()).as("einzeln legt keine Mannschaft an").isEmpty();
		assertThat(ergebnis.stammspieler()).endsWith(
				new TrainingStammspieler(GAST, "Ohne Mannschaft", false, ""),
				new TrainingStammspieler(GAST, "Aus Saarlouis", false, ""));
		assertThat(ergebnis.davonGaeste()).isEqualTo(2);
	}

	@Test
	void vorhandenerSpieler_bekommtNurDieDbMannschaft_anwesenheitBleibt() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1", "Überherrn 2"), BESTAND,
				List.of(new TrainingDbEintrag(" hans müller ", "Überherrn 2", false)));

		assertThat(ergebnis.stammspieler()).first()
				.as("Formation gilt nur in der alten Mannschaft und entfällt")
				.isEqualTo(new TrainingStammspieler("Überherrn 2", "Hans Müller", true, ""));
		assertThat(ergebnis.wechsel()).isEqualTo(1);
		assertThat(ergebnis.neueSpieler()).isZero();
	}

	@Test
	void vorhandenerSpieler_wirdNieZumGastHerabgestuft() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND,
				List.of(new TrainingDbEintrag("Hans Müller", "", false)));

		assertThat(ergebnis.stammspieler()).isEqualTo(BESTAND);
		assertThat(ergebnis.wechsel()).isZero();
	}

	@Test
	void gastWirdStammspieler_wennSeineMannschaftUebernommenWird() {
		var ergebnis = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND,
				List.of(new TrainingDbEintrag("Gerd Gast", "Überherrn 1", false)));

		assertThat(ergebnis.stammspieler()).contains(new TrainingStammspieler("Überherrn 1", "Gerd Gast", false, ""));
		assertThat(ergebnis.wechsel()).isEqualTo(1);
	}

	@Test
	void erneuteUebernahme_aendertNichts() {
		List<TrainingDbEintrag> eintraege = List.of(new TrainingDbEintrag("Petra Klein", "Überherrn 2", true),
				new TrainingDbEintrag("Ohne Mannschaft", "", false));

		var erste = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1"), BESTAND, eintraege);
		var zweite = TrainingDbUebernahmePlan.berechne(List.of("Überherrn 1", "Überherrn 2"), erste.stammspieler(),
				eintraege);

		assertThat(zweite.stammspieler()).isEqualTo(erste.stammspieler());
		assertThat(zweite.neueMannschaften()).isEmpty();
		assertThat(zweite.neueSpieler()).isZero();
		assertThat(zweite.wechsel()).isZero();
	}

	@Test
	void ziel_merktVorUndFragtNichtBeiVorhandenemNamen() {
		var ziel = new TrainingStammspielerZiel(BESTAND);

		ziel.schreibeBlock(List.of(dbSpieler("Petra", "Klein", "Überherrn 2")));
		ziel.uebernehmeMannschaft("Überherrn 3", List.of(dbSpieler("Klaus", "Groß", "Überherrn 3")));

		assertThat(ziel.fragtBeiVorhandenemNamen()).isFalse();
		assertThat(ziel.findeZeileMitName("hans müller")).as("Kopfzeile + 1-basiert").isEqualTo(2);
		assertThat(ziel.getVorhandeneSpielernamen()).containsExactly("Hans Müller", "Gerd Gast", "Petra Klein",
				"Klaus Groß");
		assertThat(ziel.vorgemerkt()).containsExactly(new TrainingDbEintrag("Petra Klein", "Überherrn 2", false),
				new TrainingDbEintrag("Klaus Groß", "Überherrn 3", true));
	}

	private static SpielerMitVerein dbSpieler(String vorname, String nachname, String mannschaft) {
		return new SpielerMitVerein(1, vorname, nachname, 1, "Boulefreunde Überherrn", List.of(), List.of(), null, 1,
				mannschaft);
	}
}
