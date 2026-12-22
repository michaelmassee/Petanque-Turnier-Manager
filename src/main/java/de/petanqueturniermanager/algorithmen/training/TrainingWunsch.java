/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static java.util.Objects.requireNonNull;

/**
 * Wunschgegner einer festen Formation. Je Formation gibt es höchstens einen Wunsch.
 *
 * @param von  die wünschende feste Formation
 * @param ziel der gewünschte Gegner: eine Mannschaft oder eine bestimmte feste Formation
 */
public record TrainingWunsch(TrainingFormationsBezug von, TrainingFormationsBezug ziel) {

	public TrainingWunsch {
		requireNonNull(von);
		requireNonNull(ziel);
	}

	/** Ob die Begegnung den Wunsch erfüllt, unabhängig davon, welche der beiden Formationen ihn hat. */
	boolean istErfuelltDurch(TrainingFormation a, TrainingFormation b) {
		return istErfuelltFuer(a, b) || istErfuelltFuer(b, a);
	}

	private boolean istErfuelltFuer(TrainingFormation wuenschende, TrainingFormation gegner) {
		return von.passtAuf(wuenschende) && ziel.passtAuf(gegner);
	}
}
