/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

/**
 * Eine Spielerzeile aus einer Spielführer-Datei.
 *
 * @param name      Name des Spielers
 * @param anwesend  in der Spalte „Anwesend“ steht etwas
 * @param formation Eintrag der Spalte „Formation“
 */
record TrainingDateiZeile(String name, boolean anwesend, String formation) {

	TrainingDateiZeile {
		name = requireNonNull(name).strip();
		formation = requireNonNull(formation).strip();
	}
}
