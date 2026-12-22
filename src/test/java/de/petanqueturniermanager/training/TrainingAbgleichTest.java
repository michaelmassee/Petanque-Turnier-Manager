/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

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
				List.of(new TrainingDateiZeile("", "hans müller ", true, "1", Optional.empty()),
						new TrainingDateiZeile("Petra", "Klein", false, "", Optional.empty())));

		assertThat(ergebnis.teilnehmer()).containsExactly(
				new TrainingTeilnehmerZeile("1. Mannschaft", "Hans", "Müller", true, "1", 1),
				new TrainingTeilnehmerZeile("1. Mannschaft", "Petra", "Klein", false, "", 2),
				new TrainingTeilnehmerZeile("2. Mannschaft", "Klaus", "Groß", true, "1", 3),
				new TrainingTeilnehmerZeile(GAST, "Gerd", "Gast", true, "", 4));
		assertThat(ergebnis.unbekannte()).isEmpty();
	}

	@Test
	void spielerDerMannschaftOhneZeileInDerDatei_bleibtUnveraendert() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Hans", "Müller", true, "1", Optional.empty())));

		assertThat(ergebnis.teilnehmer().get(1)).as("nach dem Erstellen der Datei dazugekommen")
				.isEqualTo(BESTAND.get(1));
	}

	@Test
	void umgesetzterSpieler_wirdNichtUebernommenSondernMitNeuerMannschaftGemeldet() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Klaus", "Groß", false, "3", Optional.empty()), new TrainingDateiZeile("Gerd", "Gast", false, "", Optional.empty())));

		assertThat(ergebnis.teilnehmer()).isEqualTo(BESTAND);
		assertThat(ergebnis.umgesetzte()).containsExactly("Klaus Groß (2. Mannschaft)", "Gerd Gast (" + GAST + ")");
		assertThat(ergebnis.unbekannte()).isEmpty();
	}

	@Test
	void unbekannteNamenWerdenNichtUebernommenSondernGemeldet() {
		var ergebnis = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Neu", "Ling", true, "", Optional.empty())));

		assertThat(ergebnis.teilnehmer()).isEqualTo(BESTAND);
		assertThat(ergebnis.unbekannte()).containsExactly("Neu Ling");
		assertThat(ergebnis.umgesetzte()).isEmpty();
	}

	@Test
	void erneutesUebernehmenAendertNichts() {
		List<TrainingDateiZeile> zeilen = List.of(new TrainingDateiZeile("Hans", "Müller", true, "1", Optional.empty()));

		var erstes = TrainingAbgleich.uebernehme(BESTAND, "1. Mannschaft", zeilen);
		var zweites = TrainingAbgleich.uebernehme(erstes.teilnehmer(), "1. Mannschaft", zeilen);

		assertThat(zweites.teilnehmer()).isEqualTo(erstes.teilnehmer());
	}

	@Test
	void dateiMitWunschgegnerSpaltenBestimmtDenWunsch_ohneSpaltenBleibtEr() {
		TrainingWunschEintrag imBlatt = new TrainingWunschEintrag("2. Mannschaft", "1");
		List<TrainingTeilnehmerZeile> bestand = List.of(BESTAND.get(0).mitWunsch(imBlatt),
				BESTAND.get(1).mitWunsch(imBlatt));

		var ergebnis = TrainingAbgleich.uebernehme(bestand, "1. Mannschaft",
				List.of(new TrainingDateiZeile("Hans", "Müller", true, "1", Optional.of(TrainingWunschEintrag.LEER)),
						new TrainingDateiZeile("Petra", "Klein", true, "2", Optional.empty())));

		assertThat(ergebnis.teilnehmer()).extracting(TrainingTeilnehmerZeile::wunsch)
				.containsExactly(TrainingWunschEintrag.LEER, imBlatt);
	}
}
