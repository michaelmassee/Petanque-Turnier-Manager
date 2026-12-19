/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

class TrainingGastPlanTest {

	private static final String GAST = TrainingTeilnehmerZeile.gastBezeichnung();

	private static final List<TrainingTeilnehmerZeile> BESTAND = List.of(
			new TrainingTeilnehmerZeile("Überherrn 1", "Hans", "Müller", false, "", 1),
			new TrainingTeilnehmerZeile("Überherrn 2", "Klaus", "Groß", true, "1", 3),
			new TrainingTeilnehmerZeile(GAST, "Gerd", "Gast", true, "", 4));

	/** Vereinsmannschaften; „Überherrn 3“ hat am Trainingstag keine Zeilen. */
	private static final List<String> VEREIN = List.of("Überherrn 1", "Überherrn 2", "Überherrn 3");
	private static final int EIGENER_VEREIN = 1;

	@Test
	void vorhandenerSpieler_wirdNurAufAnwesendGesetzt() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(1, "Hans", "Müller", "")),
				VEREIN);

		assertThat(ergebnis.teilnehmer().getFirst())
				.isEqualTo(new TrainingTeilnehmerZeile("Überherrn 1", "Hans", "Müller", true, "", 1));
		assertThat(ergebnis.jetztAnwesend()).isEqualTo(1);
		assertThat(ergebnis.neu()).isZero();
	}

	@Test
	void spielerEinerMannschaftImBlatt_kommtAnsEndeSeinerMannschaft() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND,
				List.of(new TrainingDbEintrag(7, "Petra", "Klein", "ÜBERHERRN 1")), VEREIN);

		assertThat(ergebnis.teilnehmer().get(1))
				.isEqualTo(new TrainingTeilnehmerZeile("Überherrn 1", "Petra", "Klein", true, "", 7));
		assertThat(ergebnis.davonGaeste()).isZero();
	}

	@Test
	void ohneMannschaftOderFremdeMannschaft_wirdGastAmEnde() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(8, "Ohne", "Team", ""),
				new TrainingDbEintrag(9, "Aus", "Saarlouis", "Saarlouis 1")), VEREIN);

		assertThat(ergebnis.teilnehmer()).endsWith(new TrainingTeilnehmerZeile(GAST, "Ohne", "Team", true, "", 8),
				new TrainingTeilnehmerZeile(GAST, "Aus", "Saarlouis", true, "", 9));
		assertThat(ergebnis.davonGaeste()).isEqualTo(2);
	}

	@Test
	void spielerEinerVereinsmannschaftOhneZeilen_kommtMitSeinerMannschaftAnsEnde() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND,
				List.of(new TrainingDbEintrag(11, "Rita", "Drei", "überherrn 3")), VEREIN);

		assertThat(ergebnis.teilnehmer()).endsWith(new TrainingTeilnehmerZeile("Überherrn 3", "Rita", "Drei", true, "", 11));
		assertThat(ergebnis.davonGaeste()).isZero();
		assertThat(ergebnis.neu()).isEqualTo(1);
	}

	@Test
	void umgesetzterSpieler_bleibtInSeinerNeuenMannschaft() {
		List<TrainingTeilnehmerZeile> umgesetzt = List.of(
				new TrainingTeilnehmerZeile("Überherrn 2", "Hans", "Müller", false, "", 1));

		var ergebnis = TrainingGastPlan.berechne(umgesetzt, List.of(new TrainingDbEintrag(1, "Hans", "Müller",
				"Überherrn 1")), VEREIN);

		assertThat(ergebnis.teilnehmer())
				.containsExactly(new TrainingTeilnehmerZeile("Überherrn 2", "Hans", "Müller", true, "", 1));
	}

	@Test
	void gleicherNameAberAndereSpielerNr_istEinAndererSpieler() {
		var ergebnis = TrainingGastPlan.berechne(BESTAND, List.of(new TrainingDbEintrag(10, "Gerd", "Gast", "")), VEREIN);

		assertThat(ergebnis.neu()).isEqualTo(1);
		assertThat(ergebnis.teilnehmer()).hasSize(BESTAND.size() + 1);
	}

	@Test
	void erneuteUebernahme_aendertNichts() {
		List<TrainingDbEintrag> eintraege = List.of(new TrainingDbEintrag(7, "Petra", "Klein", "Überherrn 1"),
				new TrainingDbEintrag(8, "Ohne", "Team", ""));

		var erste = TrainingGastPlan.berechne(BESTAND, eintraege, VEREIN);
		var zweite = TrainingGastPlan.berechne(erste.teilnehmer(), eintraege, VEREIN);

		assertThat(zweite.teilnehmer()).isEqualTo(erste.teilnehmer());
		assertThat(zweite.neu()).isZero();
	}

	@Test
	void ziel_traegtSofortEinUndZeigtNurAnwesendeAlsVorhanden() throws Exception {
		List<List<TrainingDbEintrag>> eingetragen = new ArrayList<>();
		var ziel = new TrainingTeilnehmerZiel(BESTAND, EIGENER_VEREIN, eintraege -> {
			eingetragen.add(eintraege);
			return TrainingGastPlan.berechne(BESTAND, eintraege, VEREIN).teilnehmer();
		});
		assertThat(ziel.getVorhandeneSpielernamen()).containsExactly("Klaus Groß", "Gerd Gast");

		int anzahl = ziel.schreibeBlock(List.of(new SpielerMitVerein(7, "Petra", "Klein", 1,
				"Boulefreunde Überherrn", List.of(), List.of(), null, 2, "Überherrn 1")));

		assertThat(anzahl).isEqualTo(1);
		assertThat(eingetragen).as("beim Doppelklick, nicht erst beim Schließen")
				.containsExactly(List.of(new TrainingDbEintrag(7, "Petra", "Klein", "Überherrn 1")));
		assertThat(ziel.fragtBeiVorhandenemNamen()).isFalse();
		assertThat(ziel.getVorhandeneSpielernamen()).containsExactlyInAnyOrder("Klaus Groß", "Gerd Gast",
				"Petra Klein");
	}

	@Test
	void ziel_gastAusFremdemVereinMitGleichnamigerMannschaft_bleibtGast() throws Exception {
		List<List<TrainingDbEintrag>> eingetragen = new ArrayList<>();
		var ziel = new TrainingTeilnehmerZiel(BESTAND, EIGENER_VEREIN, eintraege -> {
			eingetragen.add(eintraege);
			return TrainingGastPlan.berechne(BESTAND, eintraege, VEREIN).teilnehmer();
		});

		ziel.schreibeBlock(List.of(new SpielerMitVerein(30, "Fritz", "Fremd", EIGENER_VEREIN + 1, "Fremder Verein",
				List.of(), List.of(), null, 9, "Überherrn 1")));

		assertThat(eingetragen).containsExactly(List.of(new TrainingDbEintrag(30, "Fritz", "Fremd", "")));
	}
}
