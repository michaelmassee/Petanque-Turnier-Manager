/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingSpielfuehrerDateiTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void dateinamen_sindEindeutigAuchWennNamenGleichErsetztWerden() {
		var dateinamen = TrainingSpielfuehrerDatei.dateinamen(List.of("Team A/B", "Team A_B", "Team A:B"));

		String erster = TrainingSpielfuehrerDatei.dateiname("Team A/B");
		String basis = erster.substring(0, erster.length() - TrainingSpielfuehrerDatei.ENDUNG.length());
		assertThat(dateinamen).containsExactly(Map.entry("Team A/B", erster),
				Map.entry("Team A_B", basis + " (2)" + TrainingSpielfuehrerDatei.ENDUNG),
				Map.entry("Team A:B", basis + " (3)" + TrainingSpielfuehrerDatei.ENDUNG));
	}

	@Test
	void dateinamen_unterscheidenNichtNachGrossKleinschreibung() {
		var dateinamen = TrainingSpielfuehrerDatei.dateinamen(List.of("Team A/b", "Team A_B"));

		assertThat(dateinamen.values()).doesNotHaveDuplicates()
				.allSatisfy(name -> assertThat(name).endsWith(TrainingSpielfuehrerDatei.ENDUNG));
		assertThat(dateinamen.get("Team A_B")).endsWith(" (2)" + TrainingSpielfuehrerDatei.ENDUNG);
	}

	@Test
	void dateinamen_ohneKollisionUnveraendert() {
		assertThat(TrainingSpielfuehrerDatei.dateinamen(List.of("Überherrn 1", "Überherrn 2")))
				.containsValues(TrainingSpielfuehrerDatei.dateiname("Überherrn 1"),
						TrainingSpielfuehrerDatei.dateiname("Überherrn 2"));
	}
}
