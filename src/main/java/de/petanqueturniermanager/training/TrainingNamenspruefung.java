/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Findet doppelte Namen. Verglichen wird ohne Randleerzeichen und ohne Groß-/Kleinschreibung.
 */
final class TrainingNamenspruefung {

	private TrainingNamenspruefung() {
	}

	/** @return der erste mehrfach vorkommende Name in der vorliegenden Schreibweise */
	static Optional<String> ersterDoppelterName(List<String> namen) {
		Set<String> gesehen = new HashSet<>();
		return namen.stream().filter(name -> !gesehen.add(TrainingStammspieler.namensSchluessel(name)))
				.findFirst();
	}
}
