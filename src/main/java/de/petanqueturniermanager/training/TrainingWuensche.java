/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;

/**
 * Liest die Wunschgegner aus den Zeilen des Blatts „Teilnehmer“. Es zählen die Einträge der Anwesenden; je Formation
 * gilt der oberste gültige. Ungültige Einträge brechen nichts ab: Das Blatt zeigt sie rot mit Grund
 * ({@link TrainingWunschFormeln}, gleiche Regeln), die Bilanz der Runde nennt die Spieler.
 *
 * @param gueltige             höchstens ein Wunsch je Formation
 * @param nichtBeruecksichtigt Namen der Spieler, deren Eintrag nicht berücksichtigt wird
 */
record TrainingWuensche(List<TrainingWunsch> gueltige, List<String> nichtBeruecksichtigt) {

	TrainingWuensche {
		gueltige = List.copyOf(gueltige);
		nichtBeruecksichtigt = List.copyOf(nichtBeruecksichtigt);
	}

	static TrainingWuensche aus(List<TrainingTeilnehmerZeile> teilnehmer) {
		Map<String, TrainingWunsch> jeFormation = new LinkedHashMap<>();
		List<String> nichtBeruecksichtigt = new ArrayList<>();
		for (TrainingTeilnehmerZeile zeile : teilnehmer) {
			if (!zeile.anwesend() || zeile.wunsch().istLeer()) {
				continue;
			}
			TrainingWunsch wunsch = alsWunsch(zeile);
			if (!istGueltig(wunsch, teilnehmer)) {
				nichtBeruecksichtigt.add(zeile.name());
				continue;
			}
			TrainingWunsch bisheriger = jeFormation.putIfAbsent(wunsch.von().schluessel(), wunsch);
			if (bisheriger != null && !bisheriger.ziel().schluessel().equals(wunsch.ziel().schluessel())) {
				nichtBeruecksichtigt.add(zeile.name());
			}
		}
		return new TrainingWuensche(List.copyOf(jeFormation.values()), nichtBeruecksichtigt);
	}

	private static TrainingWunsch alsWunsch(TrainingTeilnehmerZeile zeile) {
		TrainingWunschEintrag eintrag = zeile.wunsch();
		return new TrainingWunsch(formationVon(zeile),
				new TrainingFormationsBezug(eintrag.mannschaft(), eintrag.istGast(), eintrag.formation()));
	}

	private static TrainingFormationsBezug formationVon(TrainingTeilnehmerZeile zeile) {
		return new TrainingFormationsBezug(zeile.mannschaftOderGast(), zeile.istGast(), zeile.formation());
	}

	/**
	 * Der Wünschende hat eine Formation, der Gegner eine Mannschaft; eine bestimmte Gegner-Formation ist eine andere
	 * und im Blatt eingetragen – auch wenn ihre Spieler (noch) nicht anwesend sind.
	 */
	private static boolean istGueltig(TrainingWunsch wunsch, List<TrainingTeilnehmerZeile> teilnehmer) {
		if (!wunsch.von().istBestimmteFormation() || wunsch.ziel().mannschaft().isEmpty()) {
			return false;
		}
		String ziel = wunsch.ziel().schluessel();
		return !wunsch.ziel().istBestimmteFormation() || (!ziel.equals(wunsch.von().schluessel())
				&& teilnehmer.stream().anyMatch(zeile -> formationVon(zeile).schluessel().equals(ziel)));
	}
}
