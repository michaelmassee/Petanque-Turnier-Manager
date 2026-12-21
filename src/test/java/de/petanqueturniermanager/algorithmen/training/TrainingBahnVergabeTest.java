/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.helper.random.RandomSource;

class TrainingBahnVergabeTest {

	private static final String EINS = "1. Mannschaft";
	private static final String ZWEI = "2. Mannschaft";
	private static final String DREI = "3. Mannschaft";
	private static final BahnVorrat DREIZEHN_OHNE_2 = new BahnVorrat(13, new TreeSet<>(Set.of(2)));

	@BeforeEach
	void setUp() {
		RandomSource.setSeed(42L);
	}

	@AfterEach
	void tearDown() {
		RandomSource.reset();
	}

	@Test
	void spiel1BevorzugtMannschaftADannBDannAufsteigend() {
		List<TrainingSpiel> spiele = List.of(spiel(EINS, ZWEI), spiel(DREI, EINS), spiel(DREI, ZWEI),
				spielfrei(EINS));

		List<Optional<Integer>> bahnen = TrainingBahnVergabe.vergib(spiele, 1, DREIZEHN_OHNE_2,
				Map.of("1. mannschaft", Set.of(10, 11), ZWEI, Set.of(1, 2, 3)), false);

		assertThat(bahnen).containsExactly(Optional.of(10), Optional.of(11), Optional.of(1), Optional.empty());
	}

	@Test
	void spiel2BevorzugtMannschaftB() {
		List<Optional<Integer>> bahnen = TrainingBahnVergabe.vergib(List.of(spiel(EINS, ZWEI)), 2, DREIZEHN_OHNE_2,
				Map.of(EINS, Set.of(10), ZWEI, Set.of(5)), false);

		assertThat(bahnen).containsExactly(Optional.of(5));
	}

	@Test
	void ohneBereichBekommtDieKleinsteUebrigeBahnUndGesperrteNie() {
		List<Optional<Integer>> bahnen = TrainingBahnVergabe.vergib(List.of(spiel(EINS, ZWEI), spiel(DREI, DREI)), 1,
				DREIZEHN_OHNE_2, Map.of(EINS, Set.of(1, 2)), false);

		assertThat(bahnen).containsExactly(Optional.of(1), Optional.of(3));
	}

	@Test
	void reichtDerVorratNichtGehtEsDarueberWeiter() {
		BahnVorrat zwei = new BahnVorrat(2, new TreeSet<>());
		List<Optional<Integer>> bahnen = TrainingBahnVergabe.vergib(
				List.of(spiel(EINS, ZWEI), spiel(DREI, DREI), spiel(DREI, DREI)), 1, zwei, Map.of(EINS, Set.of(2)),
				false);

		assertThat(bahnen).containsExactly(Optional.of(2), Optional.of(1), Optional.of(3));
	}

	@Test
	void zufaelligVerteiltNurUebrigeBahnenOhneDoppelte() {
		List<TrainingSpiel> spiele = List.of(spiel(EINS, ZWEI), spiel(DREI, DREI), spiel(DREI, DREI),
				spiel(DREI, DREI));

		List<Integer> bahnen = TrainingBahnVergabe.vergib(spiele, 1, DREIZEHN_OHNE_2, Map.of(EINS, Set.of(13)), true)
				.stream().map(Optional::orElseThrow).toList();

		assertThat(bahnen.get(0)).isEqualTo(13);
		assertThat(bahnen).doesNotHaveDuplicates().doesNotContain(2).allMatch(b -> b >= 1 && b <= 13);
	}

	@Test
	void ohneVorratZaehltAb1UndKenntDieBereiche() {
		List<Optional<Integer>> bahnen = TrainingBahnVergabe.vergib(List.of(spiel(EINS, ZWEI), spiel(DREI, DREI)), 1,
				BahnVorrat.OHNE, Map.of(EINS, Set.of(7)), false);

		assertThat(bahnen).containsExactly(Optional.of(7), Optional.of(1));
	}

	@Test
	void gaesteHabenKeinenBereich() {
		TrainingFormation gast = new TrainingFormation("Gast",
				List.of(TrainingTeilnehmer.gast(1, "G1", "Gast", ""), TrainingTeilnehmer.gast(2, "G2", "Gast", "")), false,
				true);
		TrainingSpiel spiel = new TrainingSpiel(1, gast, formation(ZWEI));

		assertThat(TrainingBahnVergabe.vergib(List.of(spiel), 1, DREIZEHN_OHNE_2, Map.of("Gast", Set.of(9)), false))
				.containsExactly(Optional.of(1));
	}

	private static TrainingSpiel spiel(String a, String b) {
		return new TrainingSpiel(1, formation(a), formation(b));
	}

	private static TrainingSpiel spielfrei(String a) {
		return new TrainingSpiel(1, formation(a), null);
	}

	private static TrainingFormation formation(String mannschaft) {
		return new TrainingFormation(mannschaft, List.of(TrainingTeilnehmer.stammspieler(1, mannschaft + " A", mannschaft, ""),
				TrainingTeilnehmer.stammspieler(2, mannschaft + " B", mannschaft, "")), false, false);
	}
}
