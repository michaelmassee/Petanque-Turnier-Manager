/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class TrainingPaarungOptimiererTest {

	@Test
	void exakteOptimierungFindetDasMinimumAllerPaarungen() {
		Random zufall = new Random(7);
		for (int fall = 0; fall < 200; fall++) {
			int anzahl = 2 * (1 + zufall.nextInt(4));
			List<TrainingFormation> formationen = formationen(anzahl, zufall);
			TrainingVerlauf verlauf = zufaelligerVerlauf(formationen, zufall);
			TrainingPaarungOptimierer optimierer = new TrainingPaarungOptimierer(verlauf, TrainingWunschliste.leer(),
					new Random(fall));

			List<TrainingFormation[]> paarung = optimierer.paare(formationen, List::of, 1);

			assertThat(paarung).hasSize(anzahl / 2);
			assertThat(optimierer.kosten(paarung)).as("Fall %d", fall)
					.isEqualTo(minimumPerBruteForce(formationen, optimierer));
		}
	}

	@Test
	void tauschVerfahrenZiehtZweiEinzelneWiederholungenVierenInEinerBegegnungVor() {
		List<TrainingFormation> f = formationen(4, new Random(1));
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		verlauf.trageSpielEin(f.get(0).spielerNr(), f.get(1).spielerNr());
		verlauf.trageSpielEin(List.of(f.get(0).spielerNr().get(0)), List.of(f.get(2).spielerNr().get(0)));
		verlauf.trageSpielEin(List.of(f.get(1).spielerNr().get(0)), List.of(f.get(3).spielerNr().get(0)));
		verlauf.trageSpielEin(List.of(f.get(0).spielerNr().get(1)), List.of(f.get(3).spielerNr().get(1)));
		verlauf.trageSpielEin(List.of(f.get(1).spielerNr().get(1)), List.of(f.get(2).spielerNr().get(1)));
		TrainingPaarungOptimierer optimierer = new TrainingPaarungOptimierer(verlauf, TrainingWunschliste.leer(),
					new Random(1));
		List<TrainingFormation[]> start = List.of(new TrainingFormation[] { f.get(0), f.get(1) },
				new TrainingFormation[] { f.get(2), f.get(3) });

		List<TrainingFormation[]> verbessert = optimierer.verbessereDurchTausch(start);

		assertThat(verbessert.stream().mapToInt(p -> optimierer.gegnerpaare(p[0], p[1])).sum()).isEqualTo(2);
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	/** Doubletten und Tripletten aus zwei Mannschaften, Spieler-Nr fortlaufend. */
	private static List<TrainingFormation> formationen(int anzahl, Random zufall) {
		List<TrainingFormation> formationen = new ArrayList<>();
		int nr = 1;
		for (int i = 0; i < anzahl; i++) {
			String mannschaft = zufall.nextBoolean() ? "A" : "B";
			int groesse = zufall.nextBoolean() ? TrainingFormation.DOUBLETTE : TrainingFormation.TRIPLETTE;
			List<TrainingTeilnehmer> spieler = new ArrayList<>();
			for (int s = 0; s < groesse; s++) {
				spieler.add(TrainingTeilnehmer.stammspieler(nr, "S" + nr, mannschaft, ""));
				nr++;
			}
			formationen.add(new TrainingFormation(mannschaft, spieler, false, false));
		}
		return formationen;
	}

	private static TrainingVerlauf zufaelligerVerlauf(List<TrainingFormation> formationen, Random zufall) {
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		List<Integer> alle = formationen.stream().flatMap(f -> f.spielerNr().stream()).toList();
		for (int i = 0; i < alle.size(); i++) {
			for (int j = i + 1; j < alle.size(); j++) {
				if (zufall.nextInt(4) == 0) {
					verlauf.trageSpielEin(List.of(alle.get(i)), List.of(alle.get(j)));
				}
			}
		}
		return verlauf;
	}

	private static long minimumPerBruteForce(List<TrainingFormation> offen, TrainingPaarungOptimierer optimierer) {
		if (offen.isEmpty()) {
			return 0;
		}
		TrainingFormation erste = offen.get(0);
		long minimum = Long.MAX_VALUE;
		for (int i = 1; i < offen.size(); i++) {
			List<TrainingFormation> rest = new ArrayList<>(offen.subList(1, offen.size()));
			TrainingFormation zweite = rest.remove(i - 1);
			minimum = Math.min(minimum, optimierer.kosten(erste, zweite) + minimumPerBruteForce(rest, optimierer));
		}
		return minimum;
	}
}
