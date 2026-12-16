/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TrainingUmbenennungTest {

	private static final String UUID_A = "aaaaaaaa-0000-0000-0000-000000000001";
	private static final String UUID_B = "bbbbbbbb-0000-0000-0000-000000000002";

	@Test
	void umbenannteMannschaftWirdInDenSpielerzeilenNachgezogen() {
		List<TrainingStammspieler> spieler = List.of(new TrainingStammspieler("Herren", "Hans", true, "1"),
				new TrainingStammspieler(" herren ", "Klaus", false, ""),
				new TrainingStammspieler("Damen", "Petra", true, ""));

		var ergebnis = TrainingUmbenennung.wendeAn(spieler, Map.of(UUID_A, "Herren", UUID_B, "Damen"),
				List.of(new TrainingMannschaft(UUID_A, 1, "Herren 1"), new TrainingMannschaft(UUID_B, 2, "Damen")));

		assertThat(ergebnis.umgestellt()).isEqualTo(2);
		assertThat(ergebnis.stammspieler()).extracting(TrainingStammspieler::mannschaft)
				.containsExactly("Herren 1", "Herren 1", "Damen");
		assertThat(ergebnis.stammspieler().get(0)).isEqualTo(new TrainingStammspieler("Herren 1", "Hans", true, "1"));
	}

	@Test
	void getauschteNamenWerdenRichtigGetauscht() {
		List<TrainingStammspieler> spieler = List.of(new TrainingStammspieler("A", "Hans", true, ""),
				new TrainingStammspieler("B", "Petra", true, ""));

		var ergebnis = TrainingUmbenennung.wendeAn(spieler, Map.of(UUID_A, "A", UUID_B, "B"),
				List.of(new TrainingMannschaft(UUID_A, 1, "B"), new TrainingMannschaft(UUID_B, 2, "A")));

		assertThat(ergebnis.stammspieler()).extracting(TrainingStammspieler::mannschaft).containsExactly("B", "A");
	}

	@Test
	void ohneGemerkteNamenAendertSichNichts() {
		List<TrainingStammspieler> spieler = List.of(new TrainingStammspieler("A", "Hans", true, ""));

		var ergebnis = TrainingUmbenennung.wendeAn(spieler, TrainingUmbenennung.leseNamen(""),
				List.of(new TrainingMannschaft(UUID_A, 1, "B")));

		assertThat(ergebnis.umgestellt()).isZero();
		assertThat(ergebnis.stammspieler()).isEqualTo(spieler);
	}

	@Test
	void namenUeberlebenDieProperty() {
		String json = TrainingUmbenennung.alsJson(List.of(new TrainingMannschaft(UUID_A, 1, "Herren \"1\"")));

		assertThat(TrainingUmbenennung.leseNamen(json)).containsExactly(Map.entry(UUID_A, "Herren \"1\""));
		assertThat(TrainingUmbenennung.leseNamen("kein json")).isEmpty();
	}
}
