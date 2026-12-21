/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.random.RandomSource;

class TrainingsAuslosungTest {

	private static final String GAST = "Gast";
	/** 7 Spieler lassen sich nicht in eine gerade Zahl von Doubletten/Tripletten aufteilen. */
	private static final int SIEBEN_GEHT_NICHT_AUF = 7;
	private static final AtomicInteger NAECHSTE_NR = new AtomicInteger();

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
		assertThat(ergebnis.runde().spiele()).hasSize(2);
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
		assertThat(ergebnis.runde().hatSpielfrei()).isFalse();
		assertThat(ergebnis.runde().anzahlDoubletteGegenTriplette()).isLessThanOrEqualTo(1);
		assertThat(ergebnis.runde().anzahlInnerhalbEinerMannschaft()).isZero();
		assertThat(ergebnis.anzahlSpieler()).isEqualTo(37);
	}

	@Test
	void ungeradeFormationszahlWirdZuZweiTriplettenGegeneinander() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("1. Mannschaft", 10);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.runde().spiele()).hasSize(2);
		assertThat(ergebnis.anzahlTripletten()).isEqualTo(2);
		assertThat(ergebnis.runde().anzahlDoubletteGegenTriplette()).isZero();
	}

	@Test
	void gegnerBevorzugtAusAndererMannschaft() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 4));
		anwesende.addAll(mannschaft("B", 4));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.runde().spiele()).hasSize(2);
		assertThat(ergebnis.runde().anzahlInnerhalbEinerMannschaft()).isZero();
	}

	@Test
	void festeFormationBleibtZusammenAuchBeiAbweichenderSchreibweise() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 4));
		anwesende.add(stamm("Hans", "A", "1"));
		anwesende.add(stamm("Petra", " a ", " 1 "));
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
				stamm("A1", "A", "1"), stamm("A2", "A", "1"),
				stamm("B1", "B", "1"), stamm("B2", "B", "1"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(formationen(ergebnis).filter(TrainingFormation::fest)).hasSize(2)
				.allSatisfy(f -> assertThat(f.spieler()).allMatch(name -> name.startsWith(f.mannschaft())));
	}

	@Test
	void festeFormationMitMehrAlsDreiAnwesendenIstFehler() {
		List<TrainingTeilnehmer> anwesende = List.of(
				stamm("A1", "A", "7"), stamm("A2", "A", "7"),
				stamm("A3", "A", "7"), stamm("A4", "A", "7"));

		assertThatThrownBy(() -> auslosen(anwesende)).isInstanceOfSatisfying(TrainingAuslosungException.class, e -> {
			assertThat(e.grund()).isEqualTo(TrainingAuslosungException.Grund.FORMATION_ZU_GROSS);
			assertThat(e.mannschaft()).isEqualTo("A");
			assertThat(e.formation()).isEqualTo("7");
		});
	}

	@Test
	void festeFormationMitNurEinemAnwesendenWirdAutomatischEingeteilt() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(mannschaft("A", 3));
		anwesende.add(stamm("Allein", "A", "2"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.ohneVollstaendigeFormation()).containsExactly("Allein");
		assertThat(formationen(ergebnis).filter(TrainingFormation::fest)).isEmpty();
	}

	@Test
	void nurFesteFormationenInUngeraderZahlErgebenSpielfrei() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(
				stamm("A1", "A", "1"), stamm("A2", "A", "1"),
				stamm("B1", "B", "1"), stamm("B2", "B", "1"),
				stamm("C1", "C", "1"), stamm("C2", "C", "1"));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.runde().spiele()).hasSize(2);
		assertThat(ergebnis.runde().hatSpielfrei()).isTrue();
		assertThat(ergebnis.runde().spiele().get(1).istSpielfrei()).as("spielfrei steht am Ende").isTrue();
	}

	@Test
	void vierAnwesendeErgebenEineDoubletteGegenDoublette() throws Exception {
		TrainingAuslosungErgebnis ergebnis = auslosen(mannschaft("A", 4));

		assertThat(ergebnis.runde().spiele()).hasSize(1);
		assertThat(ergebnis.anzahlDoubletten()).isEqualTo(2);
	}

	@Test
	void fuenfAnwesendeErgebenDoubletteGegenTriplette() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("A", 5);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.runde().spiele()).hasSize(1);
		assertThat(ergebnis.runde().anzahlDoubletteGegenTriplette()).isEqualTo(1);
	}

	@Test
	void siebenAnwesendeGehenNichtAufEineDoubletteHatSpielfrei() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("A", SIEBEN_GEHT_NICHT_AUF);

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
		assertThat(ergebnis.runde().spiele()).hasSize(2);
		assertThat(ergebnis.runde().spiele().get(0).istDoubletteGegenTriplette()).isTrue();
		assertThat(ergebnis.runde().spiele().get(1).istSpielfrei()).isTrue();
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

		assertThat(ergebnis.runde().hatSpielfrei()).as("vorher hatten beide spielfrei: %s", ergebnis).isFalse();
		assertThat(ergebnis.runde().spiele()).hasSize(1);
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
			assertThat(ergebnis.runde().hatSpielfrei()).as("Seed %d: %s", seed, ergebnis)
					.isEqualTo(anwesende.size() == SIEBEN_GEHT_NICHT_AUF);
			assertThat(ergebnis.runde().anzahlDoubletteGegenTriplette()).as("Seed %d", seed).isLessThanOrEqualTo(1);
		}
	}

	@Test
	void einzelnerNebenFestenDoublettenStocktEineAuf() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(stamm("A1", "A", "1"),
				stamm("A2", "A", "1"), stamm("B1", "B", "1"),
				stamm("B2", "B", "1"), gast("Gerd", GAST, ""));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.runde().hatSpielfrei()).as("%s", ergebnis).isFalse();
		assertThat(ergebnis.zuFesterFormation()).containsExactly("Gerd");
		assertThat(ergebnis.runde().anzahlDoubletteGegenTriplette()).isEqualTo(1);
		pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
	}

	@Test
	void einzelnerNebenEinzigerFesterTriplettePlusSpieltAlsZweiDoubletten() throws Exception {
		List<TrainingTeilnehmer> anwesende = List.of(stamm("A1", "A", "1"),
				stamm("A2", "A", "1"), stamm("A3", "A", "1"),
				gast("Gerd", GAST, ""));

		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		assertThat(ergebnis.runde().hatSpielfrei()).as("vorher spielte niemand: %s", ergebnis).isFalse();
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
			assertThat(ergebnis.runde().spiele()).as("Seed %d: %s", seed, ergebnis).anyMatch(s -> !s.istSpielfrei());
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

	// ── Runden mit Historie ─────────────────────────────────────────────────────────────────

	@Test
	void zweiteRundeVermeidetGegnerUndMitspielerDerErsten() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>();
		for (int nr = 1; nr <= 4; nr++) {
			anwesende.addAll(mannschaft(nr + ". Mannschaft", 4));
		}
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		TrainingRunde erste = auslosen(anwesende).runde();
		verlauf.trageEin(erste);

		TrainingAuslosungErgebnis zweite = new TrainingsAuslosung().auslosen(2, anwesende, verlauf);

		assertThat(zweite.runde().nr()).isEqualTo(2);
		assertThat(zweite.runde().mitspielerWiederholungen()).isZero();
		assertThat(zweite.runde().gegnerWiederholungen()).isZero();
		assertThat(zweite.runde().anzahlInnerhalbEinerMannschaft()).isZero();
		pruefeAlleGenauEinmalEingeteilt(zweite, anwesende);
		for (TrainingSpiel spiel : zweite.runde().spiele()) {
			assertThat(paareInFormation(spiel.a())).noneMatch(p -> verlauf.mitspieler(p[0], p[1]) > 0);
			spiel.b().ifPresent(b -> assertThat(gegnerPaare(spiel.a(), b)).noneMatch(p -> verlauf.gegner(p[0], p[1]) > 0));
		}
	}

	@Test
	void vierSpielerDerselbenMannschaftWechselnDieMitspielerBisAlleDurchSind() throws Exception {
		List<TrainingTeilnehmer> anwesende = mannschaft("A", 4);
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		List<TrainingRunde> runden = new ArrayList<>();
		for (int nr = 1; nr <= 4; nr++) {
			TrainingRunde runde = new TrainingsAuslosung().auslosen(nr, anwesende, verlauf).runde();
			verlauf.trageEin(runde);
			runden.add(runde);
		}

		assertThat(runden).extracting(TrainingRunde::mitspielerWiederholungen).as("drei Aufteilungen gibt es")
				.containsExactly(0, 0, 0, 2);
		assertThat(runden.get(1).gegnerWiederholungen()).as("bei vier Spielern unvermeidbar").isEqualTo(2);
	}

	/**
	 * Gezählt werden wiederholte Spielerpaare, nicht wiederholte Begegnungen: Eine Begegnung mit vier bekannten
	 * Gegnerpaaren ist schlechter als zwei Begegnungen mit je einem.
	 */
	@Test
	void minimiertWiederholteGegnerpaareNichtWiederholteBegegnungen() throws Exception {
		List<TrainingTeilnehmer> a = festeFormationen("A", 2);
		List<TrainingTeilnehmer> b = festeFormationen("B", 2);
		List<TrainingTeilnehmer> c = festeFormationen("C", 2);
		List<TrainingTeilnehmer> d = festeFormationen("D", 2);
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageSpielEin(nummern(a), nummern(b));
		verlauf.trageSpielEin(List.of(a.get(0).nr()), List.of(c.get(0).nr()));
		verlauf.trageSpielEin(List.of(b.get(0).nr()), List.of(d.get(0).nr()));
		verlauf.trageSpielEin(List.of(a.get(1).nr()), List.of(d.get(1).nr()));
		verlauf.trageSpielEin(List.of(b.get(1).nr()), List.of(c.get(1).nr()));
		List<TrainingTeilnehmer> anwesende = Stream.of(a, b, c, d).flatMap(List::stream).toList();

		for (long seed = 1; seed <= 20; seed++) {
			RandomSource.setSeed(seed);
			TrainingRunde runde = new TrainingsAuslosung().auslosen(2, anwesende, verlauf).runde();

			assertThat(runde.gegnerWiederholungen()).as("Seed %d: %s", seed, runde).isEqualTo(2);
		}
	}

	/** Wie in der Supermêlée-Spielrunde: D–D, dann D–T (Doublette auf Seite A), dann T–T, spielfrei am Ende. */
	@Test
	void begegnungenSortiertNachTeamgroesseWieSupermelee() throws Exception {
		for (long seed = 1; seed <= 300; seed++) {
			RandomSource.setSeed(seed);
			Map<String, List<String>> feste = new HashMap<>();
			List<TrainingTeilnehmer> anwesende = new ArrayList<>();
			int anzahlMannschaften = 1 + RandomSource.nextInt(4);
			for (int nr = 1; nr <= anzahlMannschaften; nr++) {
				anwesende.addAll(mitFestenFormationen(nr + ". Mannschaft", 1 + RandomSource.nextInt(11), false, feste));
			}
			anwesende.addAll(mitFestenFormationen(GAST, RandomSource.nextInt(4), true, feste));
			if (anwesende.size() < TrainingsAuslosung.MINDEST_ANWESENDE) {
				continue;
			}

			List<TrainingSpiel> spiele = auslosen(anwesende).runde().spiele();

			List<Integer> rang = spiele.stream().map(TrainingsAuslosungTest::rangWieSupermelee).toList();
			assertThat(rang).as("Seed %d: %s", seed, spiele).isSorted();
			assertThat(spiele).as("Seed %d", seed).filteredOn(TrainingSpiel::istDoubletteGegenTriplette)
					.allSatisfy(s -> assertThat(s.a().istTriplette()).as("Doublette auf Seite A").isFalse());
		}
	}

	@Test
	void festeFormationZaehltNichtAlsMitspielerWiederholung() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>(festeFormationen("A", 2));
		anwesende.addAll(festeFormationen("B", 2));
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageEin(auslosen(anwesende).runde());

		TrainingAuslosungErgebnis zweite = new TrainingsAuslosung().auslosen(2, anwesende, verlauf);

		assertThat(zweite.runde().mitspielerWiederholungen()).isZero();
		assertThat(zweite.formationen()).allMatch(TrainingFormation::fest);
		assertThat(zweite.runde().gegnerWiederholungen()).as("nur zwei Formationen").isEqualTo(4);
	}

	@Test
	void spielfreiWechseltVonRundeZuRunde() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>();
		for (int formation = 1; formation <= 3; formation++) {
			for (int spieler = 1; spieler <= TrainingFormation.DOUBLETTE; spieler++) {
				anwesende.add(stamm("A-" + formation + "-" + spieler, "A", String.valueOf(formation)));
			}
		}
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		Set<String> spielfrei = new HashSet<>();
		for (int nr = 1; nr <= 3; nr++) {
			TrainingRunde runde = new TrainingsAuslosung().auslosen(nr, anwesende, verlauf).runde();
			verlauf.trageEin(runde);
			assertThat(spielfreie(runde)).as("Runde %d", nr).hasSize(1);
			assertThat(runde.spiele().get(runde.spiele().size() - 1).istSpielfrei()).as("spielfrei steht am Ende")
					.isTrue();
			spielfreie(runde).forEach(f -> spielfrei.add(f.spieler().get(0)));
		}
		assertThat(spielfrei).as("jede Formation hatte einmal spielfrei").hasSize(3);
	}

	@Test
	void zuspaetkommerUndAbgemeldeteWerdenInDerNaechstenRundeBeruecksichtigt() throws Exception {
		List<TrainingTeilnehmer> mannschaft = mannschaft("A", 9);
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageEin(auslosen(mannschaft.subList(0, 8)).runde());
		List<TrainingTeilnehmer> zweiteRunde = new ArrayList<>(mannschaft.subList(1, 9));
		zweiteRunde.addAll(gaeste(1));

		TrainingAuslosungErgebnis ergebnis = new TrainingsAuslosung().auslosen(2, zweiteRunde, verlauf);

		pruefeAlleGenauEinmalEingeteilt(ergebnis, zweiteRunde);
		assertThat(ergebnis.runde().hatSpielfrei()).isFalse();
	}

	@Test
	void vieleZufaelligeTageMitMehrerenRunden() throws Exception {
		for (long seed = 1; seed <= 100; seed++) {
			RandomSource.setSeed(seed);
			Map<String, List<String>> feste = new HashMap<>();
			List<TrainingTeilnehmer> alle = new ArrayList<>();
			int anzahlMannschaften = 1 + RandomSource.nextInt(4);
			for (int nr = 1; nr <= anzahlMannschaften; nr++) {
				alle.addAll(mitFestenFormationen(nr + ". Mannschaft", 2 + RandomSource.nextInt(9), false, feste));
			}
			alle.addAll(mitFestenFormationen(GAST, RandomSource.nextInt(4), true, feste));
			TrainingVerlauf verlauf = TrainingVerlauf.leer();
			for (int runde = 1; runde <= 4; runde++) {
				List<TrainingTeilnehmer> anwesende = new ArrayList<>(alle.stream()
						.filter(t -> RandomSource.nextInt(10) > 0).toList());
				if (anwesende.size() < TrainingsAuslosung.MINDEST_ANWESENDE) {
					continue;
				}

				TrainingAuslosungErgebnis ergebnis = new TrainingsAuslosung().auslosen(runde, anwesende, verlauf);

				pruefeAlleGenauEinmalEingeteilt(ergebnis, anwesende);
				assertThat(ergebnis.runde().spiele()).as("Seed %d, Runde %d", seed, runde)
						.anyMatch(s -> !s.istSpielfrei());
				verlauf.trageEin(ergebnis.runde());
			}
		}
	}

	@Test
	void tripletteGegenDoublette_vermeidetUnnoetigeSpieleInnerhalbEinerMannschaft() throws Exception {
		List<TrainingTeilnehmer> anwesende = new ArrayList<>();
		anwesende.addAll(festeFormationen("A", 3, 2, 2));
		anwesende.addAll(festeFormationen("B", 3, 3, 2));

		for (long seed = 0; seed < 50; seed++) {
			RandomSource.setSeed(seed);
			TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

			assertThat(ergebnis.runde().spiele()).as("Seed %d", seed).hasSize(3)
					.noneMatch(TrainingSpiel::istInnerhalbEinerMannschaft);
		}
	}

	@Test
	void rundennummerUnterEinsIstEinProgrammfehler() {
		assertThatThrownBy(() -> new TrainingsAuslosung().auslosen(0, mannschaft("A", 4), TrainingVerlauf.leer()))
				.isInstanceOf(IllegalArgumentException.class);
	}

	// ── Hilfen ──────────────────────────────────────────────────────────────────────────────

	private static TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende)
			throws TrainingAuslosungException {
		return new TrainingsAuslosung().auslosen(1, anwesende, TrainingVerlauf.leer());
	}

	private static List<TrainingTeilnehmer> mannschaft(String name, int anzahl) {
		List<TrainingTeilnehmer> spieler = new ArrayList<>();
		for (int i = 1; i <= anzahl; i++) {
			spieler.add(stamm(name + "-" + i, name, ""));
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
			spieler.add(gast ? gast(name, GAST, formation)
					: stamm(name, mannschaft, formation));
		}
		return spieler;
	}

	/** Eine Mannschaft, deren Spieler vollständig auf feste Formationen der angegebenen Größen verteilt sind. */
	private static List<TrainingTeilnehmer> festeFormationen(String mannschaft, int... groessen) {
		List<TrainingTeilnehmer> spieler = new ArrayList<>();
		for (int formation = 1; formation <= groessen.length; formation++) {
			for (int i = 1; i <= groessen[formation - 1]; i++) {
				spieler.add(stamm(mannschaft + "-" + formation + "-" + i, mannschaft,
						String.valueOf(formation)));
			}
		}
		return spieler;
	}

	private static List<TrainingTeilnehmer> gaeste(int anzahl) {
		List<TrainingTeilnehmer> gaeste = new ArrayList<>();
		for (int i = 1; i <= anzahl; i++) {
			gaeste.add(gast(GAST + "-" + i, GAST, ""));
		}
		return gaeste;
	}

	private static Stream<TrainingFormation> formationen(TrainingAuslosungErgebnis ergebnis) {
		return ergebnis.formationen();
	}

	private static List<TrainingFormation> spielfreie(TrainingRunde runde) {
		return runde.spiele().stream().filter(TrainingSpiel::istSpielfrei).map(TrainingSpiel::a).toList();
	}

	private static List<int[]> paareInFormation(TrainingFormation formation) {
		List<Integer> nr = formation.spielerNr();
		List<int[]> paare = new ArrayList<>();
		for (int i = 0; i < nr.size(); i++) {
			for (int j = i + 1; j < nr.size(); j++) {
				paare.add(new int[] { nr.get(i), nr.get(j) });
			}
		}
		return paare;
	}

	private static List<int[]> gegnerPaare(TrainingFormation a, TrainingFormation b) {
		List<int[]> paare = new ArrayList<>();
		for (int x : a.spielerNr()) {
			for (int y : b.spielerNr()) {
				paare.add(new int[] { x, y });
			}
		}
		return paare;
	}

	/** 0 = D–D, 1 = D–T, 2 = T–T, 3 = spielfrei. */
	private static int rangWieSupermelee(TrainingSpiel spiel) {
		if (spiel.istSpielfrei()) {
			return 3;
		}
		return (spiel.a().istTriplette() ? 1 : 0) + (spiel.b().orElseThrow().istTriplette() ? 1 : 0);
	}

	private static List<Integer> nummern(List<TrainingTeilnehmer> spieler) {
		return spieler.stream().map(TrainingTeilnehmer::nr).toList();
	}

	/** Stammspieler mit fortlaufender Spieler-Nr. */
	private static TrainingTeilnehmer stamm(String name, String mannschaft, String formation) {
		return TrainingTeilnehmer.stammspieler(NAECHSTE_NR.incrementAndGet(), name, mannschaft, formation);
	}

	/** Gast mit fortlaufender Spieler-Nr. */
	private static TrainingTeilnehmer gast(String name, String gastBezeichnung, String formation) {
		return TrainingTeilnehmer.gast(NAECHSTE_NR.incrementAndGet(), name, gastBezeichnung, formation);
	}

	private static void pruefeAlleGenauEinmalEingeteilt(TrainingAuslosungErgebnis ergebnis,
			List<TrainingTeilnehmer> anwesende) {
		List<String> eingeteilt = formationen(ergebnis).flatMap(f -> f.spieler().stream()).toList();
		assertThat(eingeteilt).containsExactlyInAnyOrderElementsOf(
				anwesende.stream().map(TrainingTeilnehmer::name).toList());
		assertThat(formationen(ergebnis).filter(f -> !isSpielfreiFormation(ergebnis, f)))
				.allSatisfy(f -> assertThat(f.spieler().size()).isBetween(2, 3));
		for (int i = 0; i < ergebnis.runde().spiele().size(); i++) {
			assertThat(ergebnis.runde().spiele().get(i).nr()).isEqualTo(i + 1);
		}
	}

	private static boolean isSpielfreiFormation(TrainingAuslosungErgebnis ergebnis, TrainingFormation formation) {
		return ergebnis.runde().spiele().stream().anyMatch(s -> s.istSpielfrei() && s.a() == formation);
	}
}
