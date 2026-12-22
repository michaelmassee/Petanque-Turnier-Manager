/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.algorithmen.training.TrainingVerlauf;
import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingWuenscheTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void einEintragGiltFuerDieFormation() {
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "", ""), zeile("Carl", "2. M", "", "", "")));

		assertThat(wuensche.fehler()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement().satisfies(wunsch -> {
			assertThat(wunsch.von().schluessel()).isEqualTo("M|1. m|1");
			assertThat(wunsch.ziel().schluessel()).isEqualTo("M|2. m|");
		});
	}

	@Test
	void gastUndEigeneMannschaftSindErlaubt() {
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "Gast", ""),
				zeile("Bert", "1. M", "2", "1. M", "1")));

		assertThat(wuensche.fehler()).isEmpty();
		assertThat(wuensche.gueltige()).extracting(wunsch -> wunsch.ziel().schluessel()).containsExactly("G||",
				"M|1. m|1");
	}

	@Test
	void jederUngueltigeEintragNenntSeinenGrund() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("OhneFormation", "1. M", "", "2. M", ""),
				zeile("OhneMannschaft", "1. M", "1", "", "1"), zeile("Eigene", "1. M", "2", "1. m", "2"),
				zeile("Unbekannt", "1. M", "3", "2. M", "9"), zeile("NichtDabei", "1. M", "4", "3. M", ""),
				abwesend("2. M", "1"));

		var wuensche = pruefe(zeilen);

		assertThat(wuensche.gueltige()).isEmpty();
		assertThat(wuensche.fehler()).containsOnly(entry(0, grund("ohne.formation")),
				entry(1, grund("ohne.mannschaft")), entry(2, grund("eigene.formation")),
				entry(3, grund("formation.unbekannt")), entry(4, "3. M nimmt heute nicht teil"));
		assertThat(wuensche.nichtBeruecksichtigt(zeilen)).containsExactly("OhneFormation", "OhneMannschaft", "Eigene",
				"Unbekannt", "NichtDabei");
	}

	@Test
	void beiVerschiedenenWuenschenGiltDerOberste() {
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "3. M", ""), zeile("Cora", "1. M", "1", "2. M", ""),
				abwesend("2. M", ""), abwesend("3. M", "")));

		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.ziel().mannschaft()).isEqualTo("2. M"));
		assertThat(wuensche.fehler()).containsOnly(entry(1, grund("verschieden")));
	}

	/** Der gemeldete Fall: Formation 1 und 2 von Linden 1 tragen beide Linden 2/1 ein. */
	@Test
	void vergebeneGegnerFormationBehaeltDieObersteFormation() {
		var wuensche = pruefe(List.of(zeile("Nico", "Linden 1", "1", "Linden 2", "1"),
				zeile("Basti", "Linden 1", "1", "Linden 2", "1"), zeile("Dagmar", "Linden 1", "2", "Linden 2", "1"),
				zeile("Niklas", "Linden 1", "2", "linden 2", "1"), zeile("Dietmar", "Linden 2", "1", "", ""),
				zeile("Sabine", "Linden 2", "1", "", "")));

		String vergeben = "Linden 2/1 ist schon Wunschgegner von Linden 1/1";
		assertThat(wuensche.fehler()).containsOnlyKeys(2, 3).containsEntry(2, vergeben);
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().formation()).isEqualTo("1"));
	}

	@Test
	void vergebenGiltAuchFuerGaesteUndUeberMannschaftenHinweg() {
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "Gast", "1"),
				zeile("Bert", "2. M", "1", "Gast", "1"), zeile("Gerd", "", "1", "", "")));

		assertThat(wuensche.fehler()).containsOnlyKeys(1);
	}

	/** Der gemeldete Fall: Linden 2 hat nur Formation 1, und die ist schon Wunschgegner von Linden 1/1. */
	@Test
	void mannschaftOhneFreieFormationKannNichtMehrGewuenschtWerden() {
		var wuensche = pruefe(List.of(zeile("Nico", "Linden 1", "1", "Linden 2", "1"),
				zeile("Basti", "Linden 1", "1", "", ""), zeile("Dagmar", "Linden 1", "2", "Linden 2", ""),
				zeile("Niklas", "Linden 1", "2", "", ""), zeile("Dietmar", "Linden 2", "1", "", ""),
				zeile("Sabine", "Linden 2", "1", "", "")));

		assertThat(wuensche.fehler()).containsOnly(
				entry(2, "Linden 2 hat keine freie Formation mehr, schon Wunschgegner von Linden 1/1"));
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().formation()).isEqualTo("1"));
	}

	@Test
	void auchUmgekehrt_mannschaftObenBestimmteFormationDarunter() {
		var wuensche = pruefe(mitGegnern(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "2", "2. M", "1")), "1", "1"));

		assertThat(wuensche.fehler()).containsOnlyKeys(1);
	}

	@Test
	void mannschaftIstSoOftWaehlbarWieSieFormationenHat() {
		List<TrainingTeilnehmerZeile> dreiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "2", "2. M", "1"), zeile("Cora", "3. M", "1", "2. M", ""));

		assertThat(pruefe(mitGegnern(dreiWuensche, "1", "1", "2", "2")).fehler())
				.containsOnly(entry(2, I18n.get("training.hinweis.wunsch.keine.freie.formation", "2. M",
						"1. M/1, 1. M/2")));
		assertThat(pruefe(mitGegnern(dreiWuensche, "1", "1", "2", "2", "3", "3")).fehler()).isEmpty();
	}

	@Test
	void spielerOhneFormationsnummerStellenWeitereFormationen() {
		List<TrainingTeilnehmerZeile> zweiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "1. M", "2", "2. M", ""));

		assertThat(pruefe(mitGegnern(zweiWuensche, "1", "1", "", "")).fehler()).isEmpty();
		assertThat(pruefe(mitGegnern(zweiWuensche, "1", "1", "")).fehler())
				.as("der Einzelne kann mit einem Gast spielen").isEmpty();
	}

	@Test
	void abwesendeStellenKeineFormation_ohneAnwesendeBleibtAllesOffen() {
		List<TrainingTeilnehmerZeile> zweiWuensche = List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "1. M", "2", "2. M", ""));
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>(mitGegnern(zweiWuensche, "1", "1"));
		zeilen.add(zeile("Carl", "2. M", "2", "", "").mitAnwesenheit(false, "2"));
		zeilen.add(zeile("Dora", "2. M", "2", "", "").mitAnwesenheit(false, "2"));
		assertThat(pruefe(zeilen).fehler()).as("Formation 2 ist nicht da").containsOnlyKeys(1);

		List<TrainingTeilnehmerZeile> niemandDa = zeilen.stream()
				.map(zeile -> zeile.gehoertZu("2. M") ? zeile.mitAnwesenheit(false, zeile.formation()) : zeile).toList();
		assertThat(pruefe(niemandDa).fehler()).isEmpty();
	}

	@Test
	void eigeneMannschaftZaehltOhneDieEigeneFormation() {
		// 1. M hat Formation 1 und 2; 2. M/1 bekommt 1. M/2, für 1. M/1 bleibt nur die eigene übrig
		var wuensche = pruefe(List.of(zeile("Anna", "2. M", "1", "1. M", "2"),
				zeile("Bert", "1. M", "1", "1. M", ""), zeile("Cora", "1. M", "1", "", ""),
				zeile("Dora", "1. M", "2", "", ""), zeile("Emil", "1. M", "2", "", "")));

		assertThat(wuensche.fehler()).containsOnlyKeys(1);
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
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "2. M", "1"),
				zeile("Bert", "2. M", "1", "3. M", "1"), zeile("Cora", "3. M", "1", "2. M", ""),
				zeile("Dora", "1. M", "2", "1. M", "3"), zeile("Emil", "1. M", "3", "1. M", "2"),
				zeile("Zweite", "2. M", "2", "", "")));

		assertThat(wuensche.fehler()).isEmpty();
	}

	@Test
	void abwesendeUndUngueltigeEintraegeVergebenNichts_danachIstDerGegnerFrei() {
		var ungueltigWeilVerschieden = zeile("Bert", "1. M", "1", "2. M", "1");
		var wuensche = pruefe(List.of(
				zeile("Abwesend", "1. M", "3", "2. M", "1").mitAnwesenheit(false, "3"),
				zeile("Anna", "1. M", "1", "3. M", ""), ungueltigWeilVerschieden, zeile("Cora", "1. M", "2", "2. M", "1"),
				zeile("Dora", "2. M", "1", "", ""), abwesend("3. M", "")));

		assertThat(wuensche.fehler()).containsOnly(entry(2, grund("verschieden")));
		assertThat(wuensche.gueltige()).extracting(wunsch -> wunsch.von().formation()).containsExactly("1", "2");
	}

	/** Ist der Partner nicht da, spielt die Formation nicht zusammen; der Wunsch gilt nicht und belegt keinen Gegner. */
	@Test
	void wunschEinerFormationMitNurEinemAnwesendenGiltNicht() {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>(List.of(zeile("Nico", "Linden 1", "1", "Linden 2", "1"),
				zeile("Basti", "Linden 1", "1", "", "").mitAnwesenheit(false, "1"),
				zeile("Dagmar", "Linden 1", "2", "Linden 2", "1"), zeile("Niklas", "Linden 1", "2", "", ""),
				zeile("Dietmar", "Linden 2", "1", "", ""), zeile("Sabine", "Linden 2", "1", "", "")));

		var ohneBasti = TrainingWuensche.aus(zeilen);
		assertThat(ohneBasti.fehler())
				.containsOnly(entry(0, "Formation 1 hat nur einen Anwesenden, der Wunschgegner gilt nicht"));
		assertThat(ohneBasti.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().formation()).as("Gegner ist frei").isEqualTo("2"));

		zeilen.set(1, zeilen.get(1).mitAnwesenheit(true, "1"));
		assertThat(TrainingWuensche.aus(zeilen).fehler()).as("Basti ist da: der oberste Wunsch gilt wieder")
				.containsOnlyKeys(2);
	}

	/** A wünscht B, B wünscht C, C wünscht B: Das gegenseitige Paar B und C geht vor, obwohl A oben steht. */
	@Test
	void gegenseitigerWunschGehtVorDerReihenfolge() {
		List<TrainingTeilnehmerZeile> mitNummer = List.of(zeile("Anna", "A", "1", "B", "1"),
				zeile("Bert", "B", "1", "C", "1"), zeile("Cora", "C", "1", "B", "1"));
		assertThat(pruefe(mitNummer).fehler()).containsOnly(entry(0, "B/1 ist schon Wunschgegner von C/1"));

		List<TrainingTeilnehmerZeile> ohneNummer = List.of(zeile("Anna", "A", "1", "B", ""),
				zeile("Bert", "B", "1", "C", ""), zeile("Cora", "C", "1", "B", ""));
		assertThat(pruefe(ohneNummer).fehler())
				.containsOnly(entry(0, "B hat keine freie Formation mehr, schon Wunschgegner von C/1"));
	}

	@Test
	void gegenseitigerWunschErreichtDieAuslosung() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		String[][] formationen = { { "A", "B", "1" }, { "B", "C", "1" }, { "C", "B", "1" }, { "D", "", "" } };
		int nr = 1;
		for (String[] formation : formationen) {
			for (int spieler = 0; spieler < 2; spieler++) {
				zeilen.add(new TrainingTeilnehmerZeile(formation[0], "Spieler", String.valueOf(nr), true, "1",
						new TrainingWunschEintrag(formation[1], formation[2]), nr++));
			}
		}

		var ergebnis = new TrainingsAuslosung().auslosen(1,
				zeilen.stream().map(TrainingTeilnehmerZeile::alsTeilnehmer).toList(),
				TrainingWuensche.aus(zeilen).gueltige(), TrainingVerlauf.leer());

		assertThat(ergebnis.erfuellteWuensche()).extracting(wunsch -> wunsch.von().mannschaft())
				.containsExactlyInAnyOrder("B", "C");
	}

	/**
	 * A/1 und B/1 passen zueinander, dann gehen A/2 und B/2 leer aus. Mit A/1–B/2 und A/2–B/1 sind alle vier Wünsche
	 * erfüllbar.
	 */
	@Test
	void moeglichstVieleGegenseitigePaareStattDesErstenPassenden() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("Anna", "A", "1", "B", ""), zeile("Bert", "B", "1", "A", ""),
				zeile("Cora", "A", "2", "B", "1"), zeile("Dora", "B", "2", "A", "1"),
				// kein Teil der Paare, will aber einen ihrer Gegner
				zeile("Emil", "C", "1", "B", "1"), zeile("Frida", "C", "2", "", ""));
		List<TrainingTeilnehmerZeile> umgekehrt = new ArrayList<>(zeilen);
		Collections.reverse(umgekehrt);

		assertThat(pruefe(zeilen).fehler()).containsOnly(entry(4, "B/1 ist schon Wunschgegner von A/2"));
		assertThat(pruefe(umgekehrt).fehler()).as("unabhängig von der Reihenfolge")
				.containsOnly(entry(1, "B/1 ist schon Wunschgegner von A/2"));
	}

	@Test
	void jedeFormationHoechstensInEinemGegenseitigenPaar() {
		// C/1 und C/2 wünschen B/1, B/1 wünscht irgendeine Formation von C: das obere Paar gilt
		var wuensche = pruefe(List.of(zeile("Cora", "C", "1", "B", "1"), zeile("Carl", "C", "2", "B", "1"),
				zeile("Bert", "B", "1", "C", "")));

		assertThat(wuensche.fehler()).containsOnly(entry(1, "B/1 ist schon Wunschgegner von C/1"));
	}

	@Test
	void mannschaftNichtImBlattIstFehler_gaesteNicht() {
		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "Linden 3", ""),
				zeile("Bert", "1. M", "2", "Linden 3", "1"), zeile("Cora", "1. M", "3", "Gast", "")));

		assertThat(wuensche.fehler()).containsOnly(entry(0, "Linden 3 nimmt heute nicht teil"),
				entry(1, "Linden 3 nimmt heute nicht teil"));
		assertThat(wuensche.infos()).containsOnly(entry(2, "Wunschgegner Gast: noch niemand anwesend"));
	}

	@Test
	void wartenderWunschIstGueltigMitInfo() {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "2", "3. M", "1"), abwesend("2. M", ""), abwesend("3. M", "1"),
				zeile("Einer", "3. M", "", "", ""));

		var wuensche = pruefe(zeilen);

		assertThat(wuensche.fehler()).isEmpty();
		assertThat(wuensche.gueltige()).hasSize(2);
		assertThat(wuensche.infos()).containsOnly(entry(0, "Wunschgegner 2. M: noch niemand anwesend"),
				entry(1, "Wunschgegner 3. M/1: noch nicht vollständig anwesend"));
	}

	@Test
	void vollstaendigerGegnerOhneInfo() {
		assertThat(pruefe(mitGegnern(List.of(zeile("Anna", "1. M", "1", "2. M", "1")), "1", "1")).infos()).isEmpty();
		assertThat(pruefe(mitGegnern(List.of(zeile("Anna", "1. M", "1", "2. M", "1")), "1", "")).infos())
				.as("nur einer der Gegner-Formation da").doesNotContainKey(1);
	}

	@Test
	void eigeneMannschaftOhneAndereFormationIstFehler() {
		List<TrainingTeilnehmerZeile> allein = List.of(zeile("Anna", "1. M", "1", "1. M", ""),
				zeile("Bert", "1. M", "1", "", ""), abwesend("1. M", "2"));
		assertThat(TrainingWuensche.aus(allein).fehler()).containsOnly(entry(0, "1. M hat keine andere Formation"));

		List<TrainingTeilnehmerZeile> mitFreien = new ArrayList<>(allein);
		mitFreien.add(zeile("Cora", "1. M", "", "", ""));
		mitFreien.add(zeile("Dora", "1. M", "", "", ""));
		assertThat(TrainingWuensche.aus(mitFreien).fehler()).isEmpty();
	}

	@Test
	void abwesenderGegnerIstGueltig_abwesenderWuenschenderZaehltNicht() {
		var abwesend = zeile("Carl", "2. M", "1", "1. M", "").mitAnwesenheit(false, "1");

		var wuensche = pruefe(List.of(zeile("Anna", "1. M", "1", "2. M", "1"), abwesend));

		assertThat(wuensche.fehler()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().mannschaft()).isEqualTo("1. M"));
	}

	/**
	 * Prüft die Zeilen; jede feste Formation mit nur einem Anwesenden bekommt am Ende einen Partner ohne Wunsch, damit
	 * die Tests je Formation nur eine Zeile brauchen. Die Zeilenindizes bleiben.
	 */
	private static TrainingWuensche pruefe(List<TrainingTeilnehmerZeile> zeilen) {
		List<TrainingTeilnehmerZeile> alle = new ArrayList<>(zeilen);
		TrainingAnwesende anwesende = TrainingAnwesende.aus(zeilen);
		zeilen.stream().filter(TrainingTeilnehmerZeile::anwesend).filter(zeile -> !zeile.formation().isEmpty())
				.filter(zeile -> !anwesende.istVollstaendig(zeile.formationsBezug()))
				.forEach(zeile -> alle.add(zeile("Partner", zeile.mannschaft(), zeile.formation(), "", "")));
		return TrainingWuensche.aus(alle);
	}

	private static TrainingTeilnehmerZeile abwesend(String mannschaft, String formation) {
		return zeile("Abwesend", mannschaft, formation, "", "").mitAnwesenheit(false, formation);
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
