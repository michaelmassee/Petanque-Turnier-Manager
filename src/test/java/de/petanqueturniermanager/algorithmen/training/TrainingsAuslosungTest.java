/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.random.RandomSource;

class TrainingsAuslosungTest {

	private static final String GAST = "Gast";
	/** 7 Spieler lassen sich nicht in eine gerade Zahl von Doubletten/Tripletten aufteilen. */
	private static final int SIEBEN_GEHT_NICHT_AUF = 7;

	@BeforeEach
	void setUp() {
		RandomSource.setSeed(42L);
	}

	@AfterEach
	void tearDown() {
		RandomSource.reset();
	}

	@Test
	void volkersBeispielFuenfSpielerUndDreiGaesteNurDoubletten() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("3. Mannschaft", 5));
		anwesende.addAll(gaeste(3));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.spiele()).hasSize(2);
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(4);
		assertThat(ergebnis.anzahlTripletten()).isZero();
		long mannschaftsDoubletten = formationen(ergebnis).filter(f -> f.mannschaft().equals("3. Mannschaft"))
				.count();
		assertThat(mannschaftsDoubletten).as("ein Gast füllt die Mannschaft auf drei Doubletten auf").isEqualTo(3);
	}

	@Test
	void siebenunddreissigSpielerAlleSpielen() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>();
		anwesende.addAll(mannschaft("1. Mannschaft", 10));
		anwesende.addAll(mannschaft("2. Mannschaft", 9));
		anwesende.addAll(mannschaft("3. Mannschaft", 9));
		anwesende.addAll(mannschaft("4. Mannschaft", 4));
		anwesende.addAll(gaeste(5));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.hatSpielfrei()).isFalse();
		assertThat(ergebnis.anzahlDoubletteGegenTriplette()).isLessThanOrEqualTo(1);
		assertThat(ergebnis.anzahlInnerhalbEinerMannschaft()).isZero();
		assertThat(ergebnis.anzahlSpieler()).isEqualTo(37);
	}

	@Test
	void ungeradeFormationszahlWirdZuZweiTriplettenGegeneinander() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("1. Mannschaft", 10);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.spiele()).hasSize(2);
		assertThat(ergebnis.anzahlTripletten()).isEqualTo(2);
		assertThat(ergebnis.anzahlDoubletteGegenTriplette()).isZero();
	}

	@Test
	void gegnerBevorzugtAusAndererMannschaft() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 4));
		anwesende.addAll(mannschaft("B", 4));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.spiele()).hasSize(2);
		assertThat(ergebnis.anzahlInnerhalbEinerMannschaft()).isZero();
	}

	@Test
	void festeFormationBleibtZusammenAuchBeiAbweichenderSchreibweise() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 4));
		anwesende.add(TrainingTeilnehmer.stammspieler("Hans", "A", "1"));
		anwesende.add(TrainingTeilnehmer.stammspieler("Petra", " a ", " 1 "));
		anwesende.addAll(mannschaft("B", 2));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		List<TrainingFormation> feste = formationen(ergebnis).filter(TrainingFormation::fest).toList();
		assertThat(feste).singleElement().satisfies(f -> {
			assertThat(f.spieler()).containsExactlyInAnyOrder("Hans", "Petra");
			assertThat(f.mannschaft()).isEqualTo("A");
		});
	}

	@Test
	void gleicheFormationsnummerVerschiedenerMannschaftenWirdNichtZusammengelegt() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(
				TrainingTeilnehmer.stammspieler("A1", "A", "1"), TrainingTeilnehmer.stammspieler("A2", "A", "1"),
				TrainingTeilnehmer.stammspieler("B1", "B", "1"), TrainingTeilnehmer.stammspieler("B2", "B", "1"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(formationen(ergebnis).filter(TrainingFormation::fest)).hasSize(2)
				.allSatisfy(f -> assertThat(f.spieler()).allMatch(name -> name.startsWith(f.mannschaft())));
	}

	@Test
	void festeFormationMitMehrAlsDreiAnwesendenIstFehler() {
		List<TrainingTeilnehmer> anwesende = List.of(
				TrainingTeilnehmer.stammspieler("A1", "A", "7"), TrainingTeilnehmer.stammspieler("A2", "A", "7"),
				TrainingTeilnehmer.stammspieler("A3", "A", "7"), TrainingTeilnehmer.stammspieler("A4", "A", "7"));

		assertThatThrownBy(() -> auslosen(anwesende)).isInstanceOfSatisfying(TrainingAuslosungException.class, e -> {
			assertThat(e.grund()).isEqualTo(TrainingAuslosungException.Grund.FORMATION_ZU_GROSS);
			assertThat(e.mannschaft()).isEqualTo("A");
			assertThat(e.formation()).isEqualTo("7");
		});
	}

	@Test
	void festeFormationMitNurEinemAnwesendenWirdAutomatischEingeteilt() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 3));
		anwesende.add(TrainingTeilnehmer.stammspieler("Allein", "A", "2"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.ohneVollstaendigeFormation()).containsExactly("Allein");
		assertThat(formationen(ergebnis).filter(TrainingFormation::fest)).isEmpty();
	}

	@Test
	void nurFesteFormationenInUngeraderZahlErgebenSpielfrei() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(
				TrainingTeilnehmer.stammspieler("A1", "A", "1"), TrainingTeilnehmer.stammspieler("A2", "A", "1"),
				TrainingTeilnehmer.stammspieler("B1", "B", "1"), TrainingTeilnehmer.stammspieler("B2", "B", "1"),
				TrainingTeilnehmer.stammspieler("C1", "C", "1"), TrainingTeilnehmer.stammspieler("C2", "C", "1"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.spiele()).hasSize(2);
		assertThat(ergebnis.hatSpielfrei()).isTrue();
		assertThat(ergebnis.spiele().get(1).istSpielfrei()).as("spielfrei steht am Ende").isTrue();
	}

	@Test
	void vierAnwesendeErgebenEineDoubletteGegenDoublette() throws Exception {
		TrainingAuslosungErgebnis ergebnis = auslosen(mannschaft("A", 4));

		assertThat(ergebnis.spiele()).hasSize(1);
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(2);
	}

	@Test
	void fuenfAnwesendeErgebenDoubletteGegenTriplette() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("A", 5);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.spiele()).hasSize(1);
		assertThat(ergebnis.anzahlDoubletteGegenTriplette()).isEqualTo(1);
	}

	@Test
	void siebenAnwesendeGehenNichtAufEineDoubletteHatSpielfrei() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("A", SIEBEN_GEHT_NICHT_AUF);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.spiele()).hasSize(2);
		assertThat(ergebnis.spiele().get(0).istDoubletteGegenTriplette()).isTrue();
		assertThat(ergebnis.spiele().get(1).istSpielfrei()).isTrue();
	}

	@Test
	void wenigerAlsVierAnwesendeIstFehler() {
		assertThatThrownBy(() -> auslosen(mannschaft("A", 3))).isInstanceOfSatisfying(
				TrainingAuslosungException.class,
				e -> assertThat(e.grund()).isEqualTo(TrainingAuslosungException.Grund.ZU_WENIGE_ANWESENDE));
	}

	@Test
	void einzelneVerschiedenerMannschaftenBildenEineDoublette() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 4));
		anwesende.addAll(mannschaft("B", 1));
		anwesende.addAll(mannschaft("C", 1));
		anwesende.addAll(mannschaft("D", 2));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.anzahlTripletten()).isZero();
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(4);
	}

	@Test
	void einzelnerOhneDoubletteHoltSichEinenSpielerAusEinerTriplette() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("M2", 1));
		anwesende.addAll(mannschaft("M3", 3));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.hatSpielfrei()).as("vorher hatten beide spielfrei: %s", ergebnis).isFalse();
		assertThat(ergebnis.spiele()).hasSize(1);
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(2);
		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
	}

	@Test
	void vieleZufaelligeBesetzungenTeilenImmerAlleEin() throws Exception {
		for (long seed = 1; seed <= 300; seed++) {
			RandomSource.setSeed(seed);
			List<TrainingTeilnehmer> anwesende = new ArrayList<>();
			int mannschaften = 1 + RandomSource.nextInt(5);
			for (int m = 1; m <= mannschaften; m++) {
				anwesende.addAll(mannschaft("M" + m, RandomSource.nextInt(12)));
			}
			anwesende.addAll(gaeste(RandomSource.nextInt(6)));
			if (anwesende.size() < TrainingsAuslosung.MINDEST_ANWESENDE) {
				continue;
			}

			TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

			pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
			assertThat(ergebnis.hatSpielfrei()).as("Seed %d: %s", seed, ergebnis)
					.isEqualTo(anwesende.size() == SIEBEN_GEHT_NICHT_AUF);
			assertThat(ergebnis.anzahlDoubletteGegenTriplette()).as("Seed %d", seed).isLessThanOrEqualTo(1);
		}
	}

	@Test
	void einzelnerNebenFestenDoublettenStocktEineAuf() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(TrainingTeilnehmer.stammspieler("A1", "A", "1"),
				TrainingTeilnehmer.stammspieler("A2", "A", "1"), TrainingTeilnehmer.stammspieler("B1", "B", "1"),
				TrainingTeilnehmer.stammspieler("B2", "B", "1"), TrainingTeilnehmer.gast("Gerd", GAST, ""));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.hatSpielfrei()).as("%s", ergebnis).isFalse();
		assertThat(ergebnis.zuFesterFormation()).containsExactly("Gerd");
		assertThat(ergebnis.anzahlDoubletteGegenTriplette()).isEqualTo(1);
		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
	}

	@Test
	void einzelnerNebenEinzigerFesterTriplettePlusSpieltAlsZweiDoubletten() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(TrainingTeilnehmer.stammspieler("A1", "A", "1"),
				TrainingTeilnehmer.stammspieler("A2", "A", "1"), TrainingTeilnehmer.stammspieler("A3", "A", "1"),
				TrainingTeilnehmer.gast("Gerd", GAST, ""));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.hatSpielfrei()).as("vorher spielte niemand: %s", ergebnis).isFalse();
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(2);
		assertThat(ergebnis.zuFesterFormation()).containsExactly("Gerd");
		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
	}

	/**
	 * Zufällige Besetzungen mit festen Formationen (bis 3 je Nummer): alle genau einmal eingeteilt, gespielt wird
	 * immer, feste Formationen bleiben zusammen (außer der Teilung einer einzigen festen Triplette), höchstens ein
	 * Spieler kommt zu einer festen Formation dazu.
	 */
	@Test
	void vieleZufaelligeBesetzungenMitFestenFormationen() throws Exception {
		for (long seed = 1; seed <= 3000; seed++) {
			RandomSource.setSeed(seed);
			List<TrainingTeilnehmer> anwesende = new ArrayList<>();
			Map<String, List<String>> feste = new HashMap<>();
			int mannschaften = 1 + RandomSource.nextInt(5);
			for (int m = 1; m <= mannschaften; m++) {
				anwesende.addAll(mitFestenFormationen("M" + m, RandomSource.nextInt(12), false, feste));
			}
			anwesende.addAll(mitFestenFormationen(GAST, RandomSource.nextInt(8), true, feste));
			if (anwesende.size() < TrainingsAuslosung.MINDEST_ANWESENDE) {
				continue;
			}

			TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

			pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
			assertThat(ergebnis.spiele()).as("Seed %d: %s", seed, ergebnis).anyMatch(s -> !s.istSpielfrei());
			assertThat(ergebnis.zuFesterFormation()).as("Seed %d", seed).hasSizeLessThanOrEqualTo(1);
			boolean teilung = ergebnis.anzahlSpieler() == TrainingsAuslosung.MINDEST_ANWESENDE
					&& !ergebnis.zuFesterFormation().isEmpty();
			for (List<String> spieler : feste.values()) {
				if (spieler.size() >= TrainingFormation.DOUBLETTE && !teilung) {
					assertThat(formationen(ergebnis)).as("Seed %d: feste Formation %s in %s", seed, spieler, ergebnis)
							.anyMatch(f -> f.spieler().containsAll(spieler));
				}
			}
		}
	}

	// ── Hilfen ──────────────────────────────────────────────────────────────────────────────

	private static TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende)
			throws TrainingAuslosungException {
		return new TrainingsAuslosung().auslosen(anwesende);
	}

	private static List<TrainingTeilnehmer> mannschaft(String name, int anzahl) {
		List<TrainingTeilnehmer> spieler = new ArrayList<>();
		for (int i = 1; i <= anzahl; i++) {
			spieler.add(TrainingTeilnehmer.stammspieler(name + "-" + i, name, ""));
		}
		return spieler;
	}

	/** Etwa 30 % der Spieler bekommen eine Formation 1–3, höchstens 3 je Nummer; die Namen je Formation in {@code feste}. */
	private static List<TrainingTeilnehmer> mitFestenFormationen(String mannschaft, int anzahl, boolean gast,
			Map<String, List<String>> feste) {
		List<TrainingTeilnehmer> spieler = new ArrayList<>();
		for (int i = 1; i <= anzahl; i++) {
			String name = mannschaft + "-" + i;
			String formation = RandomSource.nextInt(10) < 3 ? String.valueOf(1 + RandomSource.nextInt(3)) : "";
			if (!formation.isEmpty()) {
				List<String> mitglieder = feste.computeIfAbsent(mannschaft + "#" + formation, k -> new ArrayList<>());
				if (mitglieder.size() < TrainingFormation.TRIPLETTE) {
					mitglieder.add(name);
				} else {
					formation = "";
				}
			}
			spieler.add(gast ? TrainingTeilnehmer.gast(name, GAST, formation)
					: TrainingTeilnehmer.stammspieler(name, mannschaft, formation));
		}
		return spieler;
	}

	private static List<TrainingTeilnehmer> gaeste(int anzahl) {
		List<TrainingTeilnehmer> gaeste = new ArrayList<>();
		for (int i = 1; i <= anzahl; i++) {
			gaeste.add(TrainingTeilnehmer.gast(GAST + "-" + i, GAST, ""));
		}
		return gaeste;
	}

	private static Stream<TrainingFormation> formationen(TrainingAuslosungErgebnis ergebnis) {
		return ergebnis.spiele().stream().flatMap(s -> Stream.concat(Stream.of(s.a()), s.b().stream()));
	}

	private static void pruefeAlleGenauEinmalEingeteilt(TrainingAuslosungErgebnis ergebnis,
			List<TrainingTeilnehmer> anwesende) {
		List<String> eingeteilt = formationen(ergebnis).flatMap(f -> f.spieler().stream()).toList();
		assertThat(eingeteilt).containsExactlyInAnyOrderElementsOf(
				anwesende.stream().map(TrainingTeilnehmer::name).toList());
		assertThat(formationen(ergebnis).filter(f -> !isSpielfreiFormation(ergebnis, f)))
				.allSatisfy(f -> assertThat(f.spieler().size()).isBetween(2, 3));
		for (int i = 0; i < ergebnis.spiele().size(); i++) {
			assertThat(ergebnis.spiele().get(i).nr()).isEqualTo(i + 1);
		}
	}

	private static boolean isSpielfreiFormation(TrainingAuslosungErgebnis ergebnis, TrainingFormation formation) {
		return ergebnis.spiele().stream().anyMatch(s -> s.istSpielfrei() && s.a() == formation);
	}
}
