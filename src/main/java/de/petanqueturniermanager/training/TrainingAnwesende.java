/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;

/**
 * Wer heute da ist, je Formation und je Mannschaft.
 *
 * @param jeFormation  Zahl der Anwesenden je Schlüssel einer festen Formation
 * @param jeMannschaft mögliche Formationen je Schlüssel einer Mannschaft mit Anwesenden
 */
record TrainingAnwesende(Map<String, Long> jeFormation, Map<String, TrainingFreieFormationen> jeMannschaft) {

	TrainingAnwesende {
		jeFormation = Map.copyOf(jeFormation);
		jeMannschaft = Map.copyOf(jeMannschaft);
	}

	static TrainingAnwesende aus(List<TrainingTeilnehmerZeile> teilnehmer) {
		List<TrainingFormationsBezug> anwesende = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::formationsBezug).toList();
		return new TrainingAnwesende(
				anwesende.stream().filter(TrainingFormationsBezug::istBestimmteFormation).collect(
						Collectors.groupingBy(TrainingFormationsBezug::schluessel, Collectors.counting())),
				anwesende.stream().collect(Collectors.groupingBy(TrainingAnwesende::mannschaftSchluessel,
						Collectors.collectingAndThen(Collectors.toList(), TrainingFreieFormationen::aus))));
	}

	/** Ob von der festen Formation mindestens zwei Spieler da sind, sie also zusammen spielt. */
	boolean istVollstaendig(TrainingFormationsBezug formation) {
		return anzahl(formation) >= TrainingFormation.DOUBLETTE;
	}

	/** Anwesende der festen Formation; 0 ohne Formationsnummer. Alle Gäste zählen als eine Mannschaft. */
	long anzahl(TrainingFormationsBezug formation) {
		return jeFormation.getOrDefault(formation.schluessel(), 0L);
	}

	static String mannschaftSchluessel(TrainingFormationsBezug formation) {
		return new TrainingFormationsBezug(formation.mannschaft(), formation.gast(), "").schluessel();
	}
}
