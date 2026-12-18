/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class TrainingAbgleichTest {

	private static final String GAST = TrainingTeilnehmerZeile.gastBezeichnung();

	private static final List<TrainingTeilnehmerZeile> BESTAND = List.of(
			new TrainingTeilnehmerZeile("1. Mannschaft", "Hans", "Müller", false, "", 1),
			new TrainingTeilnehmerZeile("1. Mannschaft", "Petra", "Klein", true, "2", 2),
			new TrainingTeilnehmerZeile("2. Mannschaft", "Klaus", "Groß", true, "1", 3),
			new TrainingTeilnehmerZeile(GAST, "Gerd", "Gast", true, "", 4));

	@Test
	void dateiBestimmtAnwesenheitUndFormationIhrerMannschaft() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("", "hans müller ", true, "1")));

		assertThat(ergebnis.teilnehmer()).containsExactly(
				new TrainingTeilnehmerZeile("1. Mannschaft", "Hans", "Müller", true, "1", 1),
				new TrainingTeilnehmerZeile("1. Mannschaft", "Petra", "Klein", false, "", 2),
				new TrainingTeilnehmerZeile("2. Mannschaft", "Klaus", "Groß", true, "1", 3),
				new TrainingTeilnehmerZeile(GAST, "Gerd", "Gast", true, "", 4));
		assertThat(ergebnis.unbekannte()).isEmpty();
	}

	@Test
	void unbekannteNamenWerdenNichtUebernommenSondernGemeldet() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Neu", "Ling", true, ""), new TrainingDateiZeile("Klaus", "Groß", true, "")));

		assertThat(ergebnis.teilnehmer()).hasSize(BESTAND.size());
		assertThat(ergebnis.unbekannte()).as("auch ein Spieler einer anderen Mannschaft ist hier unbekannt")
				.containsExactly("Neu Ling", "Klaus Groß");
	}

	@Test
	void erneutesUebernehmenAendertNichts() {
		List<TrainingDateiZeile> zeilen = List.of(new TrainingDateiZeile("Hans", "Müller", true, "1"));

		var erstes = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft", zeilen);
		var zweites = TrainingAbgleich.uebernehme(erstes.teilnehmer(), "1. Mannschaft", zeilen);

		assertThat(zweites.teilnehmer()).isEqualTo(erstes.teilnehmer());
	}

	@Test
	void mannschaftenOhneGaesteInReihenfolgeDesBlatts() {
		assertThat(TrainingAbgleich.mannschaften(BESTAND)).containsExactly("1. Mannschaft", "2. Mannschaft");
	}
}
