/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingWuenscheTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void einEintragGiltFuerDieFormation() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "", ""), zeile("Carl", "2. M", "", "", "")));

		assertThat(wuensche.hinweise()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement().satisfies(wunsch -> {
			assertThat(wunsch.von().schluessel()).isEqualTo("M|1. m|1");
			assertThat(wunsch.ziel().schluessel()).isEqualTo("M|2. m|");
		});
	}

	@Test
	void gastUndEigeneMannschaftSindErlaubt() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "Gast", ""),
				zeile("Bert", "1. M", "2", "1. M", "1")));

		assertThat(wuensche.hinweise()).isEmpty();
		assertThat(wuensche.gueltige()).extracting(wunsch -> wunsch.ziel().schluessel()).containsExactly("G||",
				"M|1. m|1");
	}

	@Test
	void jederUngueltigeEintragNenntSeinenGrund() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("OhneFormation", "1. M", "", "2. M", ""),
				zeile("OhneMannschaft", "1. M", "1", "", "1"), zeile("Eigene", "1. M", "2", "1. m", "2"),
				zeile("Unbekannt", "1. M", "3", "2. M", "9"));

		var wuensche = TrainingWuensche.aus(zeilen);

		assertThat(wuensche.gueltige()).isEmpty();
		assertThat(wuensche.hinweise()).containsOnly(entry(0, grund("ohne.formation")),
				entry(1, grund("ohne.mannschaft")), entry(2, grund("eigene.formation")),
				entry(3, grund("formation.unbekannt")));
		assertThat(wuensche.nichtBeruecksichtigt(zeilen)).containsExactly("OhneFormation", "OhneMannschaft", "Eigene",
				"Unbekannt");
	}

	@Test
	void beiVerschiedenenWuenschenGiltDerOberste() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "3. M", ""), zeile("Cora", "1. M", "1", "2. M", "")));

		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.ziel().mannschaft()).isEqualTo("2. M"));
		assertThat(wuensche.hinweise()).containsOnly(entry(1, grund("verschieden")));
	}

	/** Der gemeldete Fall: Formation 1 und 2 von Linden 1 tragen beide Linden 2/1 ein. */
	@Test
	void vergebeneGegnerFormationBehaeltDieObersteFormation() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Nico", "Linden 1", "1", "Linden 2", "1"),
				zeile("Basti", "Linden 1", "1", "Linden 2", "1"), zeile("Dagmar", "Linden 1", "2", "Linden 2", "1"),
				zeile("Niklas", "Linden 1", "2", "linden 2", "1"), zeile("Dietmar", "Linden 2", "1", "", ""),
				zeile("Sabine", "Linden 2", "1", "", "")));

		String vergeben = "Linden 2/1 ist schon Wunschgegner von Linden 1/1";
		assertThat(wuensche.hinweise()).containsOnlyKeys(2, 3).containsEntry(2, vergeben);
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().formation()).isEqualTo("1"));
	}

	@Test
	void vergebenGiltAuchFuerGaesteUndUeberMannschaftenHinweg() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "Gast", "1"),
				zeile("Bert", "2. M", "1", "Gast", "1"), zeile("Gerd", "", "1", "", "")));

		assertThat(wuensche.hinweise()).containsOnlyKeys(1);
	}

	/** Der gemeldete Fall: Linden 2 hat nur Formation 1, und die ist schon Wunschgegner von Linden 1/1. */
	@Test
	void mannschaftOhneFreieFormationKannNichtMehrGewuenschtWerden() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Nico", "Linden 1", "1", "Linden 2", "1"),
				zeile("Basti", "Linden 1", "1", "", ""), zeile("Dagmar", "Linden 1", "2", "Linden 2", ""),
				zeile("Niklas", "Linden 1", "2", "", ""), zeile("Dietmar", "Linden 2", "1", "", ""),
				zeile("Sabine", "Linden 2", "1", "", "")));

		assertThat(wuensche.hinweise()).containsOnly(
				entry(2, "Linden 2 hat keine freie Formation mehr, schon Wunschgegner von Linden 1/1"));
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().formation()).isEqualTo("1"));
	}

	@Test
	void auchUmgekehrt_mannschaftObenBestimmteFormationDarunter() {
		var wuensche = TrainingWuensche.aus(mitGegnern(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "2", "2. M", "1")), "1", "1"));

		assertThat(wuensche.hinweise()).containsOnlyKeys(1);
	}

	@Test
	void mannschaftIstSoOftWaehlbarWieSieFormationenHat() {
		List<TrainingTeilnehmerZeile> dreiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "2", "2. M", "1"), zeile("Cora", "3. M", "1", "2. M", ""));

		assertThat(TrainingWuensche.aus(mitGegnern(dreiWuensche, "1", "1", "2", "2")).hinweise())
				.containsOnly(entry(2, I18n.get("training.hinweis.wunsch.keine.freie.formation", "2. M",
						"1. M/1, 1. M/2")));
		assertThat(TrainingWuensche.aus(mitGegnern(dreiWuensche, "1", "1", "2", "2", "3", "3")).hinweise()).isEmpty();
	}

	@Test
	void spielerOhneFormationsnummerStellenWeitereFormationen() {
		List<TrainingTeilnehmerZeile> zweiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "1. M", "2", "2. M", ""));

		assertThat(TrainingWuensche.aus(mitGegnern(zweiWuensche, "1", "1", "", "")).hinweise()).isEmpty();
		assertThat(TrainingWuensche.aus(mitGegnern(zweiWuensche, "1", "1", "")).hinweise())
				.as("der Einzelne kann mit einem Gast spielen").isEmpty();
	}

	@Test
	void abwesendeStellenKeineFormation_ohneAnwesendeBleibtAllesOffen() {
		List<TrainingTeilnehmerZeile> zweiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "1. M", "2", "2. M", ""));
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>(mitGegnern(zweiWuensche, "1", "1"));
		zeilen.add(zeile("Carl", "2. M", "2", "", "").mitAnwesenheit(false, "2"));
		zeilen.add(zeile("Dora", "2. M", "2", "", "").mitAnwesenheit(false, "2"));
		assertThat(TrainingWuensche.aus(zeilen).hinweise()).as("Formation 2 ist nicht da").containsOnlyKeys(1);

		List<TrainingTeilnehmerZeile> niemandDa = zeilen.stream()
				.map(zeile -> zeile.gehoertZu("2. M") ? zeile.mitAnwesenheit(false, zeile.formation()) : zeile).toList();
		assertThat(TrainingWuensche.aus(niemandDa).hinweise()).isEmpty();
	}

	@Test
	void eigeneMannschaftZaehltOhneDieEigeneFormation() {
		// 1. M hat Formation 1 und 2; 2. M/1 bekommt 1. M/2, für 1. M/1 bleibt nur die eigene übrig
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "2. M", "1", "1. M", "2"),
				zeile("Bert", "1. M", "1", "1. M", ""), zeile("Cora", "1. M", "1", "", ""),
				zeile("Dora", "1. M", "2", "", ""), zeile("Emil", "1. M", "2", "", "")));

		assertThat(wuensche.hinweise()).containsOnlyKeys(1);
	}

	/** Die Zeilen und dazu Anwesende der „2. M“ mit den angegebenen Formationen. */
	private static List<TrainingTeilnehmerZeile> mitGegnern(List<TrainingTeilnehmerZeile> zeilen,
			String... formationen) {
		List<TrainingTeilnehmerZeile> alle = new ArrayList<>(zeilen);
		for (String formation : formationen) {
			alle.add(zeile("Gegner", "2. M", formation, "", ""));
		}
		return alle;
	}

	@Test
	void gegnerMitEigenemAnderenWunschUndGegenseitigerWunschSindErlaubt() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "2. M", "1", "3. M", "1"), zeile("Cora", "3. M", "1", "2. M", ""),
				zeile("Dora", "1. M", "2", "1. M", "3"), zeile("Emil", "1. M", "3", "1. M", "2")));

		assertThat(wuensche.hinweise()).isEmpty();
	}

	@Test
	void abwesendeUndUngueltigeEintraegeVergebenNichts_danachIstDerGegnerFrei() {
		var ungueltigWeilVerschieden = zeile("Bert", "1. M", "1", "2. M", "1");
		var wuensche = TrainingWuensche.aus(List.of(
				zeile("Abwesend", "1. M", "3", "2. M", "1").mitAnwesenheit(false, "3"),
				zeile("Anna", "1. M", "1", "3. M", ""), ungueltigWeilVerschieden, zeile("Cora", "1. M", "2", "2. M", "1"),
				zeile("Dora", "2. M", "1", "", "")));

		assertThat(wuensche.hinweise()).containsOnly(entry(2, grund("verschieden")));
		assertThat(wuensche.gueltige()).extracting(wunsch -> wunsch.von().formation()).containsExactly("1", "2");
	}

	@Test
	void hinweisFormelLiestCalcBereich() {
		String[][] bereich = { { "Linden 1", "Nico", "A", "x", "1", "Linden 2", "1" },
				{ "Linden 1", "Dagmar", "G", "x", "2", "Linden 2", "1" }, { "Linden 2", "Dietmar", "G", "x", "1", null, "" } };

		assertThat(TrainingWunschHinweis.fuerZeile(1, bereich)).isEmpty();
		assertThat(TrainingWunschHinweis.fuerZeile(2, bereich))
				.isEqualTo("Linden 2/1 ist schon Wunschgegner von Linden 1/1");
		assertThat(TrainingWunschHinweis.fuerZeile(3, bereich)).isEmpty();
		assertThat(TrainingWunschHinweis.fuerZeile(4, bereich)).as("außerhalb").isEmpty();
		assertThat(TrainingWunschHinweis.fuerZeile(1, null)).isEmpty();
		assertThat(TrainingWunschHinweis.fuerZeile(1, new String[][] { { "Linden 1" } })).as("zu schmal").isEmpty();
	}

	@Test
	void hinweisFormelBeziehtSichAufDieEigeneZeile() {
		assertThat(TrainingWunschHinweis.formel(14))
				.isEqualTo("PTM.TRAINING.WUNSCHHINWEIS(ROW($A3)-ROW($A$3)+1;$A$3:$G$15)");
	}

	@Test
	void abwesenderGegnerIstGueltig_abwesenderWuenschenderZaehltNicht() {
		var abwesend = zeile("Carl", "2. M", "1", "1. M", "").mitAnwesenheit(false, "1");

		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", "1"), abwesend));

		assertThat(wuensche.hinweise()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().mannschaft()).isEqualTo("1. M"));
	}

	private static String grund(String schluessel) {
		return I18n.get("training.hinweis.wunsch." + schluessel);
	}

	private static TrainingTeilnehmerZeile zeile(String vorname, String mannschaft, String formation, String gegner,
			String gegnerFormation) {
		return new TrainingTeilnehmerZeile(mannschaft, vorname, "", true, formation,
				new TrainingWunschEintrag(gegner, gegnerFormation), 1);
	}
}
