/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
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
		assertThat(hinweise(List.of(zeile("A", "x", "1", "", "", 1), zeile("A", "", "1", "", "", 2),
				zeile("A", "x", "2", "", "", 3), zeile("A", "x", "2", "", "", 4), zeile("A", "x", "", "", "", 5),
				zeile("B", "x", "1", "", "", 6))))
				.containsExactly(
						new TrainingHinweis(Art.INFO, "Formation 1: nur 1 Anwesender, wird automatisch eingeteilt"),
						TrainingHinweis.KEINER, TrainingHinweis.KEINER, TrainingHinweis.KEINER, TrainingHinweis.KEINER,
						new TrainingHinweis(Art.INFO, "Formation 1: nur 1 Anwesender, wird automatisch eingeteilt"));
	}

	@Test
	void anwesenderOhneSpielerNrIstFehler_abwesenderNicht() {
		assertThat(hinweise(List.of(zeile("A", "x", "", "", "", 0), zeile("A", "", "", "", "", 0))))
				.containsExactly(new TrainingHinweis(Art.FEHLER_SPIELER, OHNE_NR), TrainingHinweis.KEINER);
	}

	@Test
	void fehlerGehenVorInfos_spielerVorWunsch() {
		List<TrainingHinweis> hinweise = hinweise(List.of(
				zeile("A", "x", "1", "B", "", 0), // ohne Nr, dazu ungültiger Wunsch
				zeile("A", "x", "2", "B", "", 1), // einziger der Formation: Wunschfehler statt Info
				zeile("B", "", "", "", "", 2)));

		assertThat(hinweise).extracting(TrainingHinweis::art).containsExactly(Art.FEHLER_SPIELER, Art.FEHLER_WUNSCH,
				Art.KEINER);
	}

	@Test
	void wartenderWunschIstInfo() {
		assertThat(hinweise(List.of(zeile("A", "x", "1", "B", "", 1), zeile("A", "x", "1", "", "", 2),
				zeile("B", "", "", "", "", 3))).get(0))
				.isEqualTo(new TrainingHinweis(Art.INFO, "Wunschgegner B: noch niemand anwesend"));
	}

	/** Leere Mannschaft und „Gast“ sind für die Auslosung dieselbe Mannschaft, also auch für die Prüfung. */
	@Test
	void zuGrosseFormationZaehltAlleGaesteZusammen() {
		TrainingHinweis zuGross = new TrainingHinweis(Art.FEHLER_FORMATION, "Formation 1: 4 Anwesende, höchstens 3");

		assertThat(hinweise(List.of(zeile("Gast", "x", "1", "", "", 1), zeile("Gast", "x", "1", "", "", 2),
				zeile("", "x", "1", "", "", 3), zeile("", "x", "1", "", "", 4), zeile("A", "x", "1", "", "", 5),
				zeile("A", "x", "1", "", "", 6), zeile("A", "x", "1", "", "", 7), zeile("A", "", "1", "", "", 8))))
				.containsExactly(zuGross, zuGross, zuGross, zuGross, TrainingHinweis.KEINER, TrainingHinweis.KEINER,
						TrainingHinweis.KEINER, TrainingHinweis.KEINER);
	}

	@Test
	void mehrfachAnwesenderSpielerIstFehlerInJedenDerZeilen() {
		TrainingHinweis mehrfach = new TrainingHinweis(Art.FEHLER_SPIELER,
				"Spieler steht mehrfach als anwesend im Blatt (Zeilen 3, 5)");

		assertThat(hinweise(List.of(zeile("A", "x", "", "", "", 1), zeile("A", "x", "", "", "", 2),
				zeile("B", "x", "", "", "", 1), zeile("B", "", "", "", "", 2))))
				.as("Nr 2 ist nur einmal anwesend")
				.containsExactly(mehrfach, TrainingHinweis.KEINER, mehrfach, TrainingHinweis.KEINER);
	}

	@Test
	void wenigerAlsVierAnwesendeStehtBeiDerErstenZeileOhneFehler() {
		TrainingHinweis zuWenige = new TrainingHinweis(Art.INFO, "Erst 3 anwesend, zum Auslosen mindestens 4");
		TrainingHinweis ohneNr = new TrainingHinweis(Art.FEHLER_SPIELER, OHNE_NR);

		assertThat(TrainingHinweise.aus(List.of(zeile("A", "", "", "", "", 1), zeile("A", "x", "", "", "", 0),
				zeile("A", "x", "", "", "", 2), zeile("A", "x", "", "", "", 3)), List.of()))
				.containsExactly(TrainingHinweis.KEINER, ohneNr, zuWenige, TrainingHinweis.KEINER);
		assertThat(TrainingHinweise.aus(List.of(zeile("A", "", "", "", "", 1)), List.of()))
				.as("vor dem Eintragen der Anwesenheit").containsExactly(TrainingHinweis.KEINER);
	}

	@Test
	void gespielterWunschIstInfo_nurWennZweiSpielerIhnGemeinsamHatten() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("A", "x", "1", "B", "", 1), zeile("A", "x", "1", "", "", 2),
				zeile("B", "x", "1", "", "", 3), zeile("B", "x", "1", "", "", 4));
		TrainingHinweis gespielt = new TrainingHinweis(Art.INFO,
				"Wunschgegner B schon gespielt; Eintrag löschen gibt ihn für andere frei");

		assertThat(TrainingHinweise.aus(zeilen, List.of(List.of("1.0:M|b|"), List.of("1.0:M|b|"))).get(0))
				.isEqualTo(gespielt);
		assertThat(TrainingHinweise.aus(zeilen, List.of(List.of("1.0:M|b|"), List.of("1.1:M|b|"))).get(0))
				.as("in verschiedenen Spielen").isEqualTo(TrainingHinweis.KEINER);
		assertThat(TrainingHinweise.aus(zeilen, List.of(List.of("1.0:M|b|1"), List.of("1.0:M|b|1"))).get(0))
				.as("anderer Wunsch").isEqualTo(TrainingHinweis.KEINER);
		assertThat(TrainingHinweise.aus(zeilen, List.of(List.of("1.0:M|b|"))).get(0)).as("nur einer")
				.isEqualTo(TrainingHinweis.KEINER);
	}

	@Test
	void calcFunktionLiestDieGespieltenWuensche() {
		String[][] bereich = { { "A", "Anna", "A", "x", "1", "B", "", "1" }, { "A", "Bert", "B", "x", "1", "", "", "2" },
				{ "B", "C", "C", "x", "1", "", "", "3" }, { "B", "D", "D", "x", "1", "", "", "4" } };
		String[][] gespielt = { { "1.0:M|c|\t2.1:M|b|" }, { "2.1:M|b|" }, { "" }, { null } };

		assertThat(TrainingHinweisFormel.art(1, bereich, null)).isZero();
		assertThat(TrainingHinweisFormel.text(1, bereich, gespielt)).startsWith("Wunschgegner B schon gespielt");
		assertThat(TrainingHinweisFormel.art(1, bereich, new String[0][])).as("nichts gemerkt").isZero();
	}

	@Test
	void calcFunktionenLiefernTextUndArtDerZeile() {
		String[][] bereich = { { "Linden 1", "Nico", "A", "x", "1", "Linden 2", "1", "1" },
				{ "Linden 1", "Basti", "B", "x", "1", "", "", "2" },
				{ "Linden 1", "Dagmar", "G", "x", "2", "Linden 2", "", "3" },
				{ "Linden 1", "Niklas", "H", "x", "2", null, null, "4" },
				{ "Linden 2", "Dietmar", "G", "x", "1", "", "", "5" }, { "Linden 2", "Sabine", "G", "x", "1", "", "", "6" },
				{ "Gast", "Von", "Hand", "x", "", "", "", "" }, { "Gast", "Gerd", "Gast", "x", "3", "", "", "8" } };

		assertThat(TrainingHinweisFormel.text(1, bereich, null)).isEmpty();
		assertThat(TrainingHinweisFormel.art(1, bereich, null)).isZero();
		assertThat(TrainingHinweisFormel.text(3, bereich, null))
				.isEqualTo("Linden 2 hat keine freie Formation mehr, schon Wunschgegner von Linden 1/1");
		assertThat(TrainingHinweisFormel.art(3, bereich, null)).isEqualTo(2);
		assertThat(TrainingHinweisFormel.text(7, bereich, null)).isEqualTo(OHNE_NR);
		assertThat(TrainingHinweisFormel.art(7, bereich, null)).isEqualTo(3);
		assertThat(TrainingHinweisFormel.art(8, bereich, null)).isEqualTo(1);
	}

	/** Das Ergebnis wird gemerkt; dasselbe, nachträglich geänderte Array darf nicht das alte liefern. */
	@Test
	void geaenderterBereichWirdNeuBerechnet() {
		String[][] bereich = { { "A", "Anna", "A", "x", "1", "", "", "1" }, { "A", "Bert", "B", "", "1", "", "", "2" },
				{ "A", "C", "C", "x", "", "", "", "3" }, { "A", "D", "D", "x", "", "", "", "4" },
				{ "A", "E", "E", "x", "", "", "", "5" } };
		assertThat(TrainingHinweisFormel.art(1, bereich, null)).isEqualTo(1);

		bereich[1][TrainingTeilnehmerBlatt.SPALTE_ANWESEND] = "x";

		assertThat(TrainingHinweisFormel.art(1, bereich, null)).isZero();
	}

	@Test
	void calcFunktionenOhnePassendeZeile() {
		String[][] bereich = { { "Linden 1" }, null };

		assertThat(TrainingHinweisFormel.text(1, bereich, null)).as("zu schmal").isEmpty();
		assertThat(TrainingHinweisFormel.text(2, bereich, null)).as("leere Zeile").isEmpty();
		assertThat(TrainingHinweisFormel.text(0, bereich, null)).as("vor dem Bereich").isEmpty();
		assertThat(TrainingHinweisFormel.art(3, bereich, null)).as("hinter dem Bereich").isZero();
		assertThat(TrainingHinweisFormel.text(1, null, null)).isEmpty();
	}

	@Test
	void formelnBeziehenSichAufDieEigeneZeile() {
		assertThat(TrainingHinweisFormel.formelText(14))
				.isEqualTo("PTM.TRAINING.HINWEIS(ROW($A3)-ROW($A$3)+1;$A$3:$H$15;$J$3:$J$15)");
		assertThat(TrainingHinweisFormel.bedingung(Art.FEHLER_WUNSCH, 14))
				.isEqualTo("PTM.TRAINING.HINWEISART(ROW($A3)-ROW($A$3)+1;$A$3:$H$15;$J$3:$J$15)=2");
		assertThat(TrainingHinweisFormel.fehlerBedingung(14)).endsWith("$J$15)>1");
	}

	/** Hinweise zu den Zeilen; vier weitere Anwesende sorgen dafür, dass genug Spieler da sind. */
	private static List<TrainingHinweis> hinweise(List<TrainingTeilnehmerZeile> zeilen) {
		List<TrainingTeilnehmerZeile> alle = new ArrayList<>(zeilen);
		for (int nr = 101; nr <= 104; nr++) {
			alle.add(zeile("Z", "x", "", "", "", nr));
		}
		return TrainingHinweise.aus(alle, List.of()).subList(0, zeilen.size());
	}

	private static TrainingTeilnehmerZeile zeile(String mannschaft, String anwesend, String formation, String gegner,
			String gegnerFormation, int nr) {
		return new TrainingTeilnehmerZeile(mannschaft, "Spieler", String.valueOf(nr), !anwesend.isEmpty(), formation,
				new TrainingWunschEintrag(gegner, gegnerFormation), nr);
	}
}
