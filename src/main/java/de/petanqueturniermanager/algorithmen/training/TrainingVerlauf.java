/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die bisherigen Runden eines Trainingstags, je Spieler über seine Spieler-Nr: wer schon miteinander, wer schon
 * gegeneinander gespielt, wer wie oft spielfrei und wer seinen Wunschgegner schon hatte. Grundlage für die Auslosung
 * der nächsten Runde.
 */
public final class TrainingVerlauf {

	/** Eine Formation, die in einer früheren Runde ihren Wunschgegner bekommen hat. */
	private record ErfuellterWunsch(List<Integer> spieler, String ziel) {
	}

	private final Map<Long, Integer> mitspieler = new HashMap<>();
	private final Map<Long, Integer> gegner = new HashMap<>();
	private final Map<Integer, Integer> spielfrei = new HashMap<>();
	private final List<ErfuellterWunsch> erfuellteWuensche = new ArrayList<>();
	private boolean leer = true;

	/** Ein Verlauf ohne Runden, für die erste Runde des Tages. */
	public static TrainingVerlauf leer() {
		return new TrainingVerlauf();
	}

	/**
	 * Trägt eine Begegnung einer früheren Runde ein.
	 *
	 * @param seiteA Spieler-Nr der ersten Formation
	 * @param seiteB Spieler-Nr der zweiten Formation; leer, wenn die erste Formation spielfrei hatte
	 */
	public void trageSpielEin(List<Integer> seiteA, List<Integer> seiteB) {
		if (seiteA.isEmpty()) {
			return;
		}
		leer = false;
		zaehlePartner(seiteA);
		zaehlePartner(seiteB);
		if (seiteB.isEmpty()) {
			seiteA.forEach(nr -> spielfrei.merge(nr, 1, Integer::sum));
			return;
		}
		for (int a : seiteA) {
			for (int b : seiteB) {
				gegner.merge(paar(a, b), 1, Integer::sum);
			}
		}
	}

	/** Trägt alle Begegnungen einer ausgelosten Runde ein. */
	public void trageEin(TrainingRunde runde) {
		for (TrainingSpiel spiel : runde.spiele()) {
			trageSpielEin(spiel.a().spielerNr(), spiel.b().map(TrainingFormation::spielerNr).orElse(List.of()));
		}
	}

	/**
	 * Trägt ein, dass eine Formation in einer früheren Runde ihren Wunschgegner bekommen hat.
	 *
	 * @param formation Spieler-Nr der wünschenden Formation
	 * @param ziel      {@link TrainingFormationsBezug#schluessel()} des Wunschgegners
	 */
	public void trageErfuelltenWunschEin(List<Integer> formation, String ziel) {
		erfuellteWuensche.add(new ErfuellterWunsch(List.copyOf(formation), ziel));
	}

	/** Ob mindestens {@code gemeinsame} dieser Spieler zusammen den Wunschgegner {@code ziel} schon hatten. */
	boolean istWunschErfuellt(List<Integer> spieler, String ziel, int gemeinsame) {
		return erfuellteWuensche.stream().filter(wunsch -> wunsch.ziel().equals(ziel))
				.anyMatch(wunsch -> wunsch.spieler().stream().filter(spieler::contains).count() >= gemeinsame);
	}

	public boolean istLeer() {
		return leer;
	}

	/** Wie oft die beiden Spieler schon in einer Formation standen. */
	public int mitspieler(int nrA, int nrB) {
		return mitspieler.getOrDefault(paar(nrA, nrB), 0);
	}

	/** Wie oft die beiden Spieler schon gegeneinander gespielt haben. */
	public int gegner(int nrA, int nrB) {
		return gegner.getOrDefault(paar(nrA, nrB), 0);
	}

	/** Wie oft der Spieler schon spielfrei hatte. */
	public int spielfrei(int nr) {
		return spielfrei.getOrDefault(nr, 0);
	}

	private void zaehlePartner(List<Integer> formation) {
		for (int i = 0; i < formation.size(); i++) {
			for (int j = i + 1; j < formation.size(); j++) {
				mitspieler.merge(paar(formation.get(i), formation.get(j)), 1, Integer::sum);
			}
		}
	}

	/** Reihenfolgeunabhängiger Schlüssel eines Spielerpaars. */
	private static long paar(int nrA, int nrB) {
		int kleiner = Math.min(nrA, nrB);
		int groesser = Math.max(nrA, nrB);
		return ((long) kleiner << Integer.SIZE) | (groesser & 0xFFFFFFFFL);
	}
}
