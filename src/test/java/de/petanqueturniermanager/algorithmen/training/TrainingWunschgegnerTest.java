/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import de.petanqueturniermanager.helper.random.RandomSource;

/** Wunschgegner fester Formationen in der Trainingsauslosung. */
class TrainingWunschgegnerTest {

	private static final int LAEUFE = 40;

	private int naechsteNr = 1;

	@AfterEach
	void tearDown() {
		RandomSource.reset();
	}

	@Test
	void bestimmteFormationWirdImmerGegner() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2, 2));
		anwesende.addAll(feste("B", 2, 3, 3));
		TrainingWunsch wunsch = wunsch("A", "1", "B", "2");

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			var ergebnis = auslosen(anwesende, List.of(wunsch), TrainingVerlauf.leer());

			assertThat(gegnerVon(ergebnis, "A", "1")).as("auch Doublette gegen Triplette").isEqualTo("B/2");
			assertThat(ergebnis.erfuellteWuensche()).containsExactly(wunsch);
			assertThat(ergebnis.offeneWuensche()).isEmpty();
		}
	}

	@Test
	void mannschaftAlsZielUndEigeneMannschaft() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2, 2));
		anwesende.addAll(feste("B", 2, 2));
		anwesende.addAll(feste("C", 2, 2));

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			assertThat(gegnerVon(auslosen(anwesende, List.of(wunsch("A", "1", "C", "")), TrainingVerlauf.leer()), "A",
					"1")).startsWith("C/");
			assertThat(gegnerVon(auslosen(anwesende, List.of(wunsch("A", "1", "A", "2")), TrainingVerlauf.leer()), "A",
					"1")).isEqualTo("A/2");
		}
	}

	@Test
	void gaesteAlsWunschgegner() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2, 2));
		anwesende.addAll(feste("B", 2));
		anwesende.add(TrainingTeilnehmer.gast(naechsteNr++, "G1", "Gast", ""));
		anwesende.add(TrainingTeilnehmer.gast(naechsteNr++, "G2", "Gast", ""));
		TrainingWunsch wunsch = new TrainingWunsch(new TrainingFormationsBezug("A", false, "1"),
				new TrainingFormationsBezug("Gast", true, ""));

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			assertThat(auslosen(anwesende, List.of(wunsch), TrainingVerlauf.leer()).erfuellteWuensche()).hasSize(1);
		}
	}

	@Test
	void gegenseitigerWunschVorEinseitigem() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2));
		anwesende.addAll(feste("B", 2));
		anwesende.addAll(feste("C", 2));
		anwesende.addAll(feste("D", 2));
		List<TrainingWunsch> wuensche = List.of(wunsch("C", "1", "A", ""), wunsch("D", "1", "B", ""),
				wunsch("A", "1", "B", ""), wunsch("B", "1", "A", ""));

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			var ergebnis = auslosen(anwesende, wuensche, TrainingVerlauf.leer());

			assertThat(gegnerVon(ergebnis, "A", "1")).isEqualTo("B/1");
			assertThat(ergebnis.offeneWuensche()).containsExactly(wuensche.get(0), wuensche.get(1));
		}
	}

	@Test
	void erfuellterWunschGiltNurEinmalAmTag_offenerBleibt() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2));
		anwesende.addAll(feste("B", 2));
		anwesende.addAll(feste("C", 2));
		anwesende.addAll(feste("D", 2));
		// A und C wollen gegen B: einer in Runde 1, der andere in Runde 2, danach niemand mehr
		List<TrainingWunsch> wuensche = List.of(wunsch("A", "1", "B", ""), wunsch("C", "1", "B", "1"));

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			TrainingVerlauf verlauf = TrainingVerlauf.leer();
			var runde1 = auslosen(anwesende, wuensche, verlauf);
			trageEin(verlauf, runde1);
			var runde2 = auslosen(anwesende, wuensche, verlauf);
			trageEin(verlauf, runde2);
			var runde3 = auslosen(anwesende, wuensche, verlauf);

			assertThat(runde1.erfuellteWuensche()).hasSize(1);
			assertThat(runde2.erfuellteWuensche()).isEqualTo(runde1.offeneWuensche()).hasSize(1);
			assertThat(runde2.offeneWuensche()).isEmpty();
			assertThat(runde3.erfuellteWuensche()).isEmpty();
			assertThat(runde3.offeneWuensche()).isEmpty();
			assertThat(gegnerVon(runde3, "B", "1")).as("wieder normal, ohne Wiederholung").isEqualTo("D/1");
		}
	}

	@Test
	void zufaelligeFruehereBegegnungErfuelltDenWunschNicht() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2));
		anwesende.addAll(feste("B", 2));
		anwesende.addAll(feste("C", 2));
		anwesende.addAll(feste("D", 2));
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageSpielEin(List.of(1, 2), List.of(3, 4));
		verlauf.trageSpielEin(List.of(5, 6), List.of(7, 8));
		RandomSource.setSeed(1);

		assertThat(gegnerVon(auslosen(anwesende, List.of(wunsch("A", "1", "B", "")), verlauf), "A", "1"))
				.as("Wunsch vor Gegner-Wiederholung").isEqualTo("B/1");
	}

	@Test
	void geaenderterWunschUndAndereSpielerSindNeueWuensche() {
		List<TrainingTeilnehmer> anwesende = feste("A", 3);
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageErfuelltenWunschEin(List.of(1, 2), "M|b|");

		assertThat(TrainingWunschliste.offene(List.of(wunsch("A", "1", "B", "")), anwesende, verlauf).istLeer())
				.as("zwei gemeinsame Spieler").isTrue();
		assertThat(TrainingWunschliste.offene(List.of(wunsch("A", "1", "C", "")), anwesende, verlauf).istLeer())
				.as("anderes Ziel").isFalse();
		assertThat(TrainingWunschliste.offene(List.of(wunsch("A", "1", "B", "")), anwesende.subList(1, 3), verlauf)
				.istLeer()).as("nur ein gemeinsamer Spieler").isFalse();
	}

	@Test
	void spielfreiTrifftWederWunschNochWunschgegner() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2));
		anwesende.addAll(feste("B", 2));
		anwesende.addAll(feste("C", 2));
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageSpielEin(List.of(5, 6), List.of());
		verlauf.trageSpielEin(List.of(1, 2), List.of(3, 4));

		for (int seed = 0; seed < LAEUFE; seed++) {
			RandomSource.setSeed(seed);
			var ergebnis = auslosen(anwesende, List.of(wunsch("A", "1", "B", "")), verlauf);

			assertThat(ergebnis.erfuellteWuensche()).as("C hat wieder spielfrei, obwohl schon einmal").hasSize(1);
		}
	}

	@Test
	void abwesenderGegnerLaesstDenWunschOffen() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(feste("A", 2));
		anwesende.addAll(feste("B", 2));
		RandomSource.setSeed(1);

		var ergebnis = auslosen(anwesende, List.of(wunsch("A", "1", "C", "")), TrainingVerlauf.leer());

		assertThat(ergebnis.runde().spiele()).hasSize(1);
		assertThat(ergebnis.offeneWuensche()).hasSize(1);
	}

	/** Oberhalb der exakten Optimierung: 40 Formationen, je Kette a→b→c→d sind zwei Wünsche erfüllbar. */
	@Test
	@Timeout(60)
	void vieleFormationenErfuellenMoeglichstVieleWuensche() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>();
		List<TrainingWunsch> wuensche = new ArrayList<>();
		for (int kette = 0; kette < 10; kette++) {
			anwesende.addAll(feste("M" + kette, 2, 2, 2, 2));
			for (int formation = 1; formation <= 3; formation++) {
				wuensche.add(wunsch("M" + kette, String.valueOf(formation), "M" + kette,
						String.valueOf(formation + 1)));
			}
		}
		RandomSource.setSeed(7);

		var ergebnis = auslosen(anwesende, wuensche, TrainingVerlauf.leer());

		assertThat(ergebnis.erfuellteWuensche()).hasSize(20);
	}

	/** Je Vierergruppe sind zwei gegenseitige Begegnungen möglich; wer X1–Y1 paart, verschenkt eine. */
	@Test
	@Timeout(60)
	void moeglichstVieleGegenseitigeWuenscheBeiWenigenUndVielenFormationen() throws Exception {
		for (int gruppen : new int[] { 1, 3, 12 }) {
			List<TrainingTeilnehmer> anwesende = new ArrayList<>();
			List<TrainingWunsch> wuensche = new ArrayList<>();
			for (int gruppe = 0; gruppe < gruppen; gruppe++) {
				String x = "X" + gruppe;
				String y = "Y" + gruppe;
				anwesende.addAll(feste(x, 2, 2));
				anwesende.addAll(feste(y, 2, 2));
				wuensche.addAll(List.of(wunsch(x, "1", y, ""), wunsch(y, "1", x, ""), wunsch(x, "2", y, "1"),
						wunsch(y, "2", x, "1")));
			}
			RandomSource.setSeed(gruppen);

			var ergebnis = auslosen(anwesende, wuensche, TrainingVerlauf.leer());

			assertThat(ergebnis.offeneWuensche()).as("%d Formationen", gruppen * 4).isEmpty();
		}
	}

	/** Beliebige Besetzungen und Wünsche: jeder spielt oder hat spielfrei, jeder Wunsch ist erfüllt oder offen. */
	@Test
	void zufaelligeWuenscheTeilenImmerAlleEin() throws Exception {
		RandomSource.setSeed(99);
		for (int fall = 0; fall < 200; fall++) {
			List<TrainingTeilnehmer> anwesende = new ArrayList<>();
			Map<String, TrainingWunsch> wuensche = new HashMap<>();
			int mannschaften = 1 + RandomSource.nextInt(4);
			for (int m = 0; m < mannschaften; m++) {
				anwesende.addAll(feste("M" + m, 2 + RandomSource.nextInt(2), 2));
				for (int frei = RandomSource.nextInt(5); frei > 0; frei--) {
					anwesende.add(TrainingTeilnehmer.stammspieler(naechsteNr, "S" + naechsteNr++, "M" + m, ""));
				}
				wuensche.put("M" + m, wunsch("M" + m, "1", "M" + RandomSource.nextInt(mannschaften), ""));
			}

			var ergebnis = auslosen(anwesende, List.copyOf(wuensche.values()), TrainingVerlauf.leer());

			Set<Integer> eingeteilt = new HashSet<>();
			ergebnis.formationen().flatMap(f -> f.spielerNr().stream()).forEach(nr -> assertThat(eingeteilt.add(nr))
					.isTrue());
			assertThat(eingeteilt).hasSize(anwesende.size());
			assertThat(ergebnis.erfuellteWuensche().size() + ergebnis.offeneWuensche().size())
					.isEqualTo(wuensche.size());
		}
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	private static TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende,
			List<TrainingWunsch> wuensche, TrainingVerlauf verlauf) throws TrainingAuslosungException {
		return new TrainingsAuslosung().auslosen(1, anwesende, wuensche, verlauf);
	}

	private static void trageEin(TrainingVerlauf verlauf, TrainingAuslosungErgebnis ergebnis) {
		verlauf.trageEin(ergebnis.runde());
		ergebnis.formationen().forEach(formation -> ergebnis.erfuellterWunschVon(formation).ifPresent(
				wunsch -> verlauf.trageErfuelltenWunschEin(formation.spielerNr(), wunsch.ziel().schluessel())));
	}

	private static TrainingWunsch wunsch(String mannschaft, String formation, String gegner, String gegnerFormation) {
		return new TrainingWunsch(new TrainingFormationsBezug(mannschaft, false, formation),
				new TrainingFormationsBezug(gegner, false, gegnerFormation));
	}

	/** Gegner der festen Formation als „Mannschaft/Nummer“. */
	private static String gegnerVon(TrainingAuslosungErgebnis ergebnis, String mannschaft, String formation) {
		TrainingFormationsBezug gesucht = new TrainingFormationsBezug(mannschaft, false, formation);
		for (TrainingSpiel spiel : ergebnis.runde().spiele()) {
			if (spiel.istSpielfrei()) {
				continue;
			}
			TrainingFormation b = spiel.b().orElseThrow();
			if (gesucht.passtAuf(spiel.a())) {
				return b.mannschaft() + "/" + b.formationSchluessel();
			}
			if (gesucht.passtAuf(b)) {
				return spiel.a().mannschaft() + "/" + spiel.a().formationSchluessel();
			}
		}
		return "spielfrei";
	}

	/** Feste Formationen 1, 2, … der angegebenen Größen; Spieler-Nr fortlaufend ab 1. */
	private List<TrainingTeilnehmer> feste(String mannschaft, int... groessen) {
		List<TrainingTeilnehmer> spieler = new ArrayList<>();
		for (int formation = 1; formation <= groessen.length; formation++) {
			for (int i = 0; i < groessen[formation - 1]; i++) {
				spieler.add(TrainingTeilnehmer.stammspieler(naechsteNr, "S" + naechsteNr++, mannschaft,
						String.valueOf(formation)));
			}
		}
		return spieler;
	}
}
