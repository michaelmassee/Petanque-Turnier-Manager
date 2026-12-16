/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Findet doppelte Namen. Verglichen wird ohne Randleerzeichen und ohne Groß-/Kleinschreibung; leere Namen zählen
 * nicht.
 */
final class TrainingNamenspruefung {

	/**
	 * Ein mehrfach vorkommender Name.
	 *
	 * @param name  Name in der Schreibweise seines zweiten Vorkommens
	 * @param index Position des zweiten Vorkommens in der geprüften Liste
	 */
	record Dublette(String name, int index) {
	}

	private TrainingNamenspruefung() {
	}

	/** @return das erste zweite Vorkommen eines Namens */
	static Optional<Dublette> ersteDublette(List<String> namen) {
		Set<String> gesehen = new HashSet<>();
		for (int index = 0; index < namen.size(); index++) {
			String name = namen.get(index);
			if (name != null && !name.isBlank() && !gesehen.add(TrainingStammspieler.namensSchluessel(name))) {
				return Optional.of(new Dublette(name, index));
			}
		}
		return Optional.empty();
	}

	/** @return der erste mehrfach vorkommende Name in der vorliegenden Schreibweise */
	static Optional<String> ersterDoppelterName(List<String> namen) {
		return ersteDublette(namen).map(Dublette::name);
	}
}
