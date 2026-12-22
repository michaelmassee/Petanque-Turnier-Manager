/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

/**
 * Eintrag der Spalten „Wunschgegner“ und „Gegner-Formation“ eines Spielers; er gilt für seine feste Formation.
 *
 * @param mannschaft gewünschte Mannschaft oder „Gast“; leer ohne Wunsch
 * @param formation  gewünschte feste Formation dieser Mannschaft; leer für irgendeine
 */
public record TrainingWunschEintrag(String mannschaft, String formation) {

	static final TrainingWunschEintrag LEER = new TrainingWunschEintrag("", "");

	public TrainingWunschEintrag {
		mannschaft = TrainingTeilnehmerZeile.vereinheitlicheGast(requireNonNull(mannschaft).strip());
		formation = requireNonNull(formation).strip();
	}

	boolean istLeer() {
		return mannschaft.isEmpty() && formation.isEmpty();
	}

	boolean istGast() {
		return TrainingTeilnehmerZeile.istGastBezeichnung(mannschaft);
	}
}
