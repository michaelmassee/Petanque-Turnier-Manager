/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

class TrainingGastPlanTest {

	private static final String GAST = TrainingTeilnehmerZeile.gastBezeichnung();

	private static final List<TrainingTeilnehmerZeile> BESTAND = List.of(
			new TrainingTeilnehmerZeile("Überherrn 1", "Hans", "Müller", false, "", 1),
			new TrainingTeilnehmerZeile("Überherrn 2", "Klaus", "Groß", true, "1", 3),
			new TrainingTeilnehmerZeile(GAST, "Gerd", "Gast", true, "", 4));

	@Test
	void vorhandenerSpieler_wirdNurAufAnwesendGesetzt() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(1, "Hans", "Müller", "")));

		assertThat(ergebnis.teilnehmer().getFirst())
				.isEqualTo(new TrainingTeilnehmerZeile("Überherrn 1", "Hans", "Müller", true, "", 1));
		assertThat(ergebnis.jetztAnwesend()).isEqualTo(1);
		assertThat(ergebnis.neu()).isZero();
	}

	@Test
	void spielerEinerMannschaftImBlatt_kommtAnsEndeSeinerMannschaft() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND,
				List.of(new TrainingDbEintrag(7, "Petra", "Klein", "ÜBERHERRN 1")));

		assertThat(ergebnis.teilnehmer().get(1))
				.isEqualTo(new TrainingTeilnehmerZeile("Überherrn 1", "Petra", "Klein", true, "", 7));
		assertThat(ergebnis.davonGaeste()).isZero();
	}

	@Test
	void ohneMannschaftOderFremdeMannschaft_wirdGastAmEnde() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(8, "Ohne", "Team", ""),
				new TrainingDbEintrag(9, "Aus", "Saarlouis", "Saarlouis 1")));

		assertThat(ergebnis.teilnehmer()).endsWith(new TrainingTeilnehmerZeile(GAST, "Ohne", "Team", true, "", 8),
				new TrainingTeilnehmerZeile(GAST, "Aus", "Saarlouis", true, "", 9));
		assertThat(ergebnis.davonGaeste()).isEqualTo(2);
	}

	@Test
	void gleicherNameAberAndereSpielerNr_istEinAndererSpieler() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(10, "Gerd", "Gast", "")));

		assertThat(ergebnis.neu()).isEqualTo(1);
		assertThat(ergebnis.teilnehmer()).hasSize(BESTAND.size() + 1);
	}

	@Test
	void erneuteUebernahme_aendertNichts() {
		List<TrainingDbEintrag> eintraege = List.of(new TrainingDbEintrag(7, "Petra", "Klein", "Überherrn 1"),
				new TrainingDbEintrag(8, "Ohne", "Team", ""));

		var erste = TrainingGastPlan.berechne(BESTAND, eintraege);
		var zweite = TrainingGastPlan.berechne(erste.teilnehmer(), eintraege);

		assertThat(zweite.teilnehmer()).isEqualTo(erste.teilnehmer());
		assertThat(zweite.neu()).isZero();
	}

	@Test
	void ziel_merktVorUndZeigtNurAnwesendeAlsVorhanden() {
		var ziel = new TrainingTeilnehmerZiel(BESTAND);

		ziel.schreibeBlock(List.of(new SpielerMitVerein(7, "Petra", "Klein", 1,
				"Boulefreunde Überherrn", List.of(), List.of(), null, 2, "Überherrn 1")));

		assertThat(ziel.fragtBeiVorhandenemNamen()).isFalse();
		assertThat(ziel.getVorhandeneSpielernamen()).containsExactly("Klaus Groß", "Gerd Gast", "Petra Klein");
		assertThat(ziel.vorgemerkt()).containsExactly(new TrainingDbEintrag(7, "Petra", "Klein", "Überherrn 1"));
	}
}
