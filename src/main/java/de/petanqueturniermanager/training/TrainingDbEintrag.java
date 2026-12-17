/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

/**
 * Ein aus der Spieler-DB zur Übernahme in die Stammspieler vorgemerkter Spieler.
 *
 * @param name               „Vorname Nachname“
 * @param dbMannschaft       Vereinsmannschaft des Spielers in der Spieler-DB, leer wenn er keine hat
 * @param mannschaftAnlegen  übernommen über „Ganze Mannschaft übernehmen“: Die Mannschaft wird im Blatt
 *                           „Mannschaften“ angelegt, falls sie fehlt
 */
public record TrainingDbEintrag(String name, String dbMannschaft, boolean mannschaftAnlegen) {

	public TrainingDbEintrag {
		name = requireNonNull(name).strip();
		dbMannschaft = requireNonNull(dbMannschaft).strip();
	}
}
