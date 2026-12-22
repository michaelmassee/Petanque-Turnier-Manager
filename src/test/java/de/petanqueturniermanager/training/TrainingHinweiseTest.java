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
import de.petanqueturniermanager.training.TrainingHinweis.Art;

/** Hinweis je Zeile des Blatts „Teilnehmer“ und die Calc-Funktionen dazu. */
class TrainingHinweiseTest {

	private static final String OHNE_NR = "Nicht aus der Spieler-DB, bitte über die Spieler-DB übernehmen";

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void formationMitNurEinemAnwesendenIstNurEineInfo() {
		assertThat(TrainingHinweise.aus(List.of(zeile("A", "x", "1", "", "", 1), zeile("A", "", "1", "", "", 2),
				zeile("A", "x", "2", "", "", 3), zeile("A", "x", "2", "", "", 4), zeile("A", "x", "", "", "", 5),
				zeile("B", "x", "1", "", "", 6))))
				.containsExactly(
						new TrainingHinweis(Art.INFO, "Formation 1: nur 1 Anwesender, wird automatisch eingeteilt"),
						TrainingHinweis.KEINER, TrainingHinweis.KEINER, TrainingHinweis.KEINER, TrainingHinweis.KEINER,
						new TrainingHinweis(Art.INFO, "Formation 1: nur 1 Anwesender, wird automatisch eingeteilt"));
	}

	@Test
	void anwesenderOhneSpielerNrIstFehler_abwesenderNicht() {
		assertThat(TrainingHinweise.aus(List.of(zeile("A", "x", "", "", "", 0), zeile("A", "", "", "", "", 0))))
				.containsExactly(new TrainingHinweis(Art.FEHLER_SPIELER, OHNE_NR), TrainingHinweis.KEINER);
	}

	@Test
	void fehlerGehenVorInfos_spielerVorWunsch() {
		List<TrainingHinweis> hinweise = TrainingHinweise.aus(List.of(
				zeile("A", "x", "1", "B", "", 0), // ohne Nr, dazu ungültiger Wunsch
				zeile("A", "x", "2", "B", "", 1), // einziger der Formation: Wunschfehler statt Info
				zeile("B", "", "", "", "", 2)));

		assertThat(hinweise).extracting(TrainingHinweis::art).containsExactly(Art.FEHLER_SPIELER, Art.FEHLER_WUNSCH,
				Art.KEINER);
	}

	@Test
	void wartenderWunschIstInfo() {
		assertThat(TrainingHinweise.aus(List.of(zeile("A", "x", "1", "B", "", 1), zeile("A", "x", "1", "", "", 2),
				zeile("B", "", "", "", "", 3))).get(0))
				.isEqualTo(new TrainingHinweis(Art.INFO, "Wunschgegner B: noch niemand anwesend"));
	}

	@Test
	void calcFunktionenLiefernTextUndArtDerZeile() {
		String[][] bereich = { { "Linden 1", "Nico", "A", "x", "1", "Linden 2", "1", "1" },
				{ "Linden 1", "Basti", "B", "x", "1", "", "", "2" },
				{ "Linden 1", "Dagmar", "G", "x", "2", "Linden 2", "", "3" },
				{ "Linden 1", "Niklas", "H", "x", "2", null, null, "4" },
				{ "Linden 2", "Dietmar", "G", "x", "1", "", "", "5" }, { "Linden 2", "Sabine", "G", "x", "1", "", "", "6" },
				{ "Gast", "Von", "Hand", "x", "", "", "", "" }, { "Gast", "Gerd", "Gast", "x", "3", "", "", "8" } };

		assertThat(TrainingHinweisFormel.text(1, bereich)).isEmpty();
		assertThat(TrainingHinweisFormel.art(1, bereich)).isZero();
		assertThat(TrainingHinweisFormel.text(3, bereich))
				.isEqualTo("Linden 2 hat keine freie Formation mehr, schon Wunschgegner von Linden 1/1");
		assertThat(TrainingHinweisFormel.art(3, bereich)).isEqualTo(2);
		assertThat(TrainingHinweisFormel.text(7, bereich)).isEqualTo(OHNE_NR);
		assertThat(TrainingHinweisFormel.art(7, bereich)).isEqualTo(3);
		assertThat(TrainingHinweisFormel.art(8, bereich)).isEqualTo(1);
	}

	/** Das Ergebnis wird gemerkt; dasselbe, nachträglich geänderte Array darf nicht das alte liefern. */
	@Test
	void geaenderterBereichWirdNeuBerechnet() {
		String[][] bereich = { { "A", "Anna", "A", "x", "1", "", "", "1" }, { "A", "Bert", "B", "", "1", "", "", "2" } };
		assertThat(TrainingHinweisFormel.art(1, bereich)).isEqualTo(1);

		bereich[1][TrainingTeilnehmerBlatt.SPALTE_ANWESEND] = "x";

		assertThat(TrainingHinweisFormel.art(1, bereich)).isZero();
	}

	@Test
	void calcFunktionenOhnePassendeZeile() {
		String[][] bereich = { { "Linden 1" }, null };

		assertThat(TrainingHinweisFormel.text(1, bereich)).as("zu schmal").isEmpty();
		assertThat(TrainingHinweisFormel.text(2, bereich)).as("leere Zeile").isEmpty();
		assertThat(TrainingHinweisFormel.text(0, bereich)).as("vor dem Bereich").isEmpty();
		assertThat(TrainingHinweisFormel.art(3, bereich)).as("hinter dem Bereich").isZero();
		assertThat(TrainingHinweisFormel.text(1, null)).isEmpty();
	}

	@Test
	void formelnBeziehenSichAufDieEigeneZeile() {
		assertThat(TrainingHinweisFormel.formelText(14))
				.isEqualTo("PTM.TRAINING.HINWEIS(ROW($A3)-ROW($A$3)+1;$A$3:$H$15)");
		assertThat(TrainingHinweisFormel.bedingung(Art.FEHLER_WUNSCH, 14))
				.isEqualTo("PTM.TRAINING.HINWEISART(ROW($A3)-ROW($A$3)+1;$A$3:$H$15)=2");
		assertThat(TrainingHinweisFormel.fehlerBedingung(14)).endsWith("$H$15)>1");
	}

	private static TrainingTeilnehmerZeile zeile(String mannschaft, String anwesend, String formation, String gegner,
			String gegnerFormation, int nr) {
		return new TrainingTeilnehmerZeile(mannschaft, "Spieler", String.valueOf(nr), !anwesend.isEmpty(), formation,
				new TrainingWunschEintrag(gegner, gegnerFormation), nr);
	}
}
