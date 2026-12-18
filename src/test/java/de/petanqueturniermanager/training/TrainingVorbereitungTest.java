/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

class TrainingVorbereitungTest {

	@Test
	void zeilenInReihenfolgeDerMannschaftenMitSpielerNrOhneAnwesenheit() {
		Map<String, List<SpielerMitVerein>> spieler = new LinkedHashMap<>();
		spieler.put("Überherrn 1", List.of(dbSpieler(3, "Anna", "Arm"), dbSpieler(1, "Bert", "Bach")));
		spieler.put("Überherrn 2", List.of(dbSpieler(2, "Carl", "Cord")));

		var vorbereitung = TrainingVorbereitung.aus(5, "Boulefreunde Überherrn", List.of(11, 12),
				List.of("Überherrn 1", "Überherrn 2", "Überherrn 3"), spieler);

		assertThat(vorbereitung.zeilen()).containsExactly(
				new TrainingTeilnehmerZeile("Überherrn 1", "Anna", "Arm", false, "", 3),
				new TrainingTeilnehmerZeile("Überherrn 1", "Bert", "Bach", false, "", 1),
				new TrainingTeilnehmerZeile("Überherrn 2", "Carl", "Cord", false, "", 2));
		assertThat(vorbereitung.mannschaftNrs()).containsExactly(11, 12);
		assertThat(vorbereitung.vereinsmannschaften()).containsExactly("Überherrn 1", "Überherrn 2", "Überherrn 3");
	}

	@Test
	void gemerkteMannschaftenWerdenFehlertolerantGelesen() {
		assertThat(TrainingBefehle.leseNummern(" 3, 7,x,,12")).containsExactlyInAnyOrder(3, 7, 12);
		assertThat(TrainingBefehle.leseNummern("")).isEmpty();
	}

	private static SpielerMitVerein dbSpieler(int nr, String vorname, String nachname) {
		return new SpielerMitVerein(nr, vorname, nachname, 5, "Boulefreunde Überherrn", List.of(), List.of(), null);
	}
}
