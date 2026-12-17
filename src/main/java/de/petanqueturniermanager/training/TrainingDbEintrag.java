/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

/**
 * Ein im Spieler-DB-Dialog vorgemerkter Spieler, der am Trainingstag mitspielt.
 *
 * @param spielerNr    Nr des Spielers in der Spieler-DB
 * @param name         „Vorname Nachname“
 * @param dbMannschaft Vereinsmannschaft des Spielers in der Spieler-DB, leer wenn er keine hat
 */
public record TrainingDbEintrag(int spielerNr, String name, String dbMannschaft) {

	public TrainingDbEintrag {
		name = requireNonNull(name).strip();
		dbMannschaft = requireNonNull(dbMannschaft).strip();
	}
}
