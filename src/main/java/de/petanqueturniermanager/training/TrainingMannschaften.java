/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Mannschaften des Blatts „Stammspieler“ (ohne Gäste) in der Reihenfolge ihres ersten Auftretens.
 * Schreibweisen, die sich nur in Groß-/Kleinschreibung oder Randleerzeichen unterscheiden, gelten als
 * dieselbe Mannschaft; maßgeblich ist die erste Schreibweise.
 */
final class TrainingMannschaften {

	private final Map<String, String> nachSchluessel = new LinkedHashMap<>();
	private final Map<String, List<String>> namen = new LinkedHashMap<>();

	TrainingMannschaften(List<TrainingStammspieler> stammspieler) {
		for (TrainingStammspieler spieler : stammspieler) {
			if (!spieler.istGast()) {
				String schluessel = TrainingStammspieler.namensSchluessel(spieler.mannschaft());
				nachSchluessel.putIfAbsent(schluessel, spieler.mannschaft());
				namen.computeIfAbsent(schluessel, s -> new ArrayList<>()).add(spieler.name());
			}
		}
	}

	boolean istLeer() {
		return nachSchluessel.isEmpty();
	}

	List<String> mannschaften() {
		return List.copyOf(nachSchluessel.values());
	}

	/** @return die Schreibweise des Stammspieler-Blatts, falls die Mannschaft dort vorkommt */
	Optional<String> finde(String mannschaft) {
		return Optional.ofNullable(nachSchluessel.get(TrainingStammspieler.namensSchluessel(mannschaft)));
	}

	List<String> spielerVon(String mannschaft) {
		return List.copyOf(namen.getOrDefault(TrainingStammspieler.namensSchluessel(mannschaft), List.of()));
	}
}
