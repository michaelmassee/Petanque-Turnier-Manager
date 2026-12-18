/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingMannschaftenTest {

	private static final List<String> VEREIN = List.of("Überherrn 1", "Überherrn 2", "Überherrn 3");

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void propertyHinUndZurueck() {
		String wert = TrainingMannschaften.alsProperty(List.of("1. Mannschaft", "Damen, Mixed"));

		assertThat(TrainingMannschaften.ausProperty(wert)).containsExactly("1. Mannschaft", "Damen, Mixed");
		assertThat(TrainingMannschaften.ausProperty("")).isEmpty();
	}

	@Test
	void mannschaftenImBlattOhneGaesteJedeEinmal() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("1. Mannschaft", "A"), zeile("Gast", "B"),
				zeile("2. Mannschaft", "C"), zeile("1. MANNSCHAFT", "D"), zeile("", "E"));

		assertThat(TrainingMannschaften.imBlatt(zeilen)).containsExactly("1. Mannschaft", "2. Mannschaft");
	}

	@Test
	void auswahl_vereinsmannschaftenDannNurImBlattDannGast() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("überherrn 2", "A"), zeile("Altname", "B"));

		assertThat(TrainingMannschaften.auswahl(VEREIN, zeilen)).containsExactly("Überherrn 1", "Überherrn 2",
				"Überherrn 3", "Altname", "Gast");
	}

	@Test
	void auswahl_ohneGemerkteListe_ausDemBlatt() {
		assertThat(TrainingMannschaften.auswahl(List.of(), List.of(zeile("Überherrn 2", "A"))))
				.containsExactly("Überherrn 2", "Gast");
	}

	@Test
	void sortiere_nachVereinsreihenfolgeGaesteAmEndeInnerhalbStabil() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("Gast", "G"), zeile("Überherrn 2", "B1"),
				zeile("Überherrn 1", "A1"), zeile("Überherrn 2", "B2"), zeile("Überherrn 1", "A2"));

		assertThat(TrainingMannschaften.sortiere(zeilen, VEREIN)).extracting(TrainingTeilnehmerZeile::nachname)
				.containsExactly("A1", "A2", "B1", "B2", "G");
	}

	private static TrainingTeilnehmerZeile zeile(String mannschaft, String nachname) {
		return new TrainingTeilnehmerZeile(mannschaft, "Vor", nachname, false, "", 0);
	}
}
