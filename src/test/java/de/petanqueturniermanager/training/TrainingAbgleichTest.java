/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class TrainingAbgleichTest {

	private static final List<TrainingStammspieler> BESTAND = List.of(
			new TrainingStammspieler("1. Mannschaft", "Hans Müller", false, ""),
			new TrainingStammspieler("1. Mannschaft", "Petra Klein", true, "2"),
			new TrainingStammspieler("2. Mannschaft", "Klaus Groß", true, "1"),
			new TrainingStammspieler("", "Gerd Gast", true, ""));

	@Test
	void dateiBestimmtAnwesenheitUndFormationIhrerMannschaft() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile(" hans müller ", true, "1")));

		assertThat(ergebnis.stammspieler()).containsExactly(
				new TrainingStammspieler("1. Mannschaft", "Hans Müller", true, "1"),
				new TrainingStammspieler("1. Mannschaft", "Petra Klein", false, ""),
				new TrainingStammspieler("2. Mannschaft", "Klaus Groß", true, "1"),
				new TrainingStammspieler("", "Gerd Gast", true, ""));
		assertThat(ergebnis.neueSpieler()).isZero();
	}

	@Test
	void neueNamenWerdenAngehaengt() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Neu Ling", true, "")));

		assertThat(ergebnis.neueSpieler()).isEqualTo(1);
		assertThat(ergebnis.stammspieler()).hasSize(5)
				.last().isEqualTo(new TrainingStammspieler("1. Mannschaft", "Neu Ling", true, ""));
	}

	@Test
	void erneutesUebernehmenAendertNichts() {
		List<TrainingDateiZeile> zeilen = List.of(new TrainingDateiZeile("Hans Müller", true, "1"),
				new TrainingDateiZeile("Neu Ling", false, ""));

		var erstes = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft", zeilen);
		var zweites = TrainingAbgleich.uebernehme(erstes.stammspieler(), "1. Mannschaft", zeilen);

		assertThat(zweites.stammspieler()).isEqualTo(erstes.stammspieler());
		assertThat(zweites.neueSpieler()).isZero();
	}

	@Test
	void mannschaftWirdZuerstUeberUuidDannUeberNamenGefunden() {
		var eins = new TrainingMannschaft("aaaaaaaa-0000-0000-0000-000000000001", 1, "1. Mannschaft");
		var zwei = new TrainingMannschaft("bbbbbbbb-0000-0000-0000-000000000002", 2, "2. Mannschaft");
		var mannschaften = new TrainingMannschaften(List.of(eins, zwei), BESTAND);

		assertThat(mannschaften.finde("BBBBBBBB-0000-0000-0000-000000000002", "1. Mannschaft")).contains(zwei);
		assertThat(mannschaften.finde("", " 1. MANNSCHAFT ")).contains(eins);
		assertThat(mannschaften.finde("cccccccc-0000-0000-0000-000000000003", "1. Mannschaft")).contains(eins);
		assertThat(mannschaften.finde("", "3. Mannschaft")).isEmpty();
		assertThat(mannschaften.spielerVon(eins)).containsExactly("Hans Müller", "Petra Klein");
	}

	@Test
	void doppelterNameWirdOhneGrossKleinschreibungErkannt() {
		assertThat(TrainingNamenspruefung.ersterDoppelterName(List.of("Hans", "Petra", " hans "))).contains(" hans ");
		assertThat(TrainingNamenspruefung.ersterDoppelterName(List.of("Hans", "Petra"))).isEmpty();
	}

	@Test
	void dubletteNenntDiePositionUndUebergehtLeereNamen() {
		assertThat(TrainingNamenspruefung.ersteDublette(List.of("", "Hans", " ", "", "HANS")))
				.contains(new TrainingNamenspruefung.Dublette("HANS", 4));
	}
}
