/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

import java.util.Optional;

/**
 * Eine Spielerzeile aus einer Spielführer-Datei.
 *
 * @param vorname   Vorname des Spielers
 * @param nachname  Nachname des Spielers
 * @param anwesend  in der Spalte „Anwesend“ steht etwas
 * @param formation Eintrag der Spalte „Formation“
 * @param wunsch    Wunschgegner; fehlt bei Dateien aus älteren Plugin-Versionen, die diese Spalten nicht haben
 */
record TrainingDateiZeile(String vorname, String nachname, boolean anwesend, String formation,
		Optional<TrainingWunschEintrag> wunsch) {

	TrainingDateiZeile {
		vorname = requireNonNull(vorname).strip();
		nachname = requireNonNull(nachname).strip();
		formation = requireNonNull(formation).strip();
		requireNonNull(wunsch);
	}

	/** „Vorname Nachname“, Schlüssel für den Abgleich mit dem Blatt „Teilnehmer“. */
	String name() {
		return (vorname + " " + nachname).strip();
	}
}
