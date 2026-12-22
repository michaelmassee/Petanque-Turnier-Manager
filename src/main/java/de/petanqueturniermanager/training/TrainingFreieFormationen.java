/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;

/**
 * Die Formationen, die eine Mannschaft mit ihren Anwesenden heute stellen kann: feste Formationen mit mindestens zwei
 * Anwesenden und dazu automatische aus den übrigen. Deren Zahl steht erst beim Auslosen fest; gerechnet wird mit der
 * höchstmöglichen (ein Einzelner kann mit einem Gast spielen), damit kein erfüllbarer Wunsch abgelehnt wird.
 *
 * @param feste        Schlüssel der festen Formationen
 * @param automatische höchstmögliche Zahl automatischer Formationen
 */
record TrainingFreieFormationen(Set<String> feste, int automatische) {

	TrainingFreieFormationen {
		feste = Set.copyOf(feste);
	}

	/** @param anwesende die Formation je Anwesendem der Mannschaft; ohne Nummer für automatische Einteilung */
	static TrainingFreieFormationen aus(List<TrainingFormationsBezug> anwesende) {
		Map<String, Integer> spielerJeFormation = new HashMap<>();
		anwesende.stream().filter(TrainingFormationsBezug::istBestimmteFormation)
				.forEach(formation -> spielerJeFormation.merge(formation.schluessel(), 1, Integer::sum));
		spielerJeFormation.values().removeIf(anzahl -> anzahl < TrainingFormation.DOUBLETTE);
		int inFesten = spielerJeFormation.values().stream().mapToInt(Integer::intValue).sum();
		return new TrainingFreieFormationen(spielerJeFormation.keySet(), (anwesende.size() - inFesten + 1) / 2);
	}

	/**
	 * Ob jeder Wunsch eine eigene Formation dieser Mannschaft bekommen kann. Wünsche nach einer bestimmten Formation
	 * belegen genau diese (wenn sie anwesend ist), Wünsche ohne Nummer irgendeine andere als die eigene. Ist noch
	 * niemand aus der Mannschaft da, lässt sich das nicht entscheiden, und alle Wünsche bleiben möglich.
	 *
	 * @param wuensche Wünsche an diese Mannschaft, jede bestimmte Formation höchstens einmal
	 */
	boolean reichenFuer(List<TrainingWunsch> wuensche) {
		if (feste.isEmpty() && automatische == 0) {
			return true;
		}
		Set<String> frei = new HashSet<>(feste);
		wuensche.forEach(wunsch -> frei.remove(wunsch.ziel().schluessel()));
		List<TrainingWunsch> ohneNummer = wuensche.stream().filter(wunsch -> !wunsch.ziel().istBestimmteFormation())
				.toList();
		return ohneNummer.size() <= frei.size() + automatische
				&& ohneNummer.stream().allMatch(wunsch -> automatische > 0
						|| frei.stream().anyMatch(formation -> !formation.equals(wunsch.von().schluessel())));
	}
}
