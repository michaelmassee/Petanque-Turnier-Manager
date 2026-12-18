/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

/**
 * Ein im Spieler-DB-Dialog vorgemerkter Spieler, der am Trainingstag mitspielt.
 *
 * @param spielerNr    Nr des Spielers in der Spieler-DB
 * @param vorname      Vorname aus der Spieler-DB
 * @param nachname     Nachname aus der Spieler-DB
 * @param dbMannschaft Vereinsmannschaft des Spielers in der Spieler-DB, leer wenn er keine hat
 */
public record TrainingDbEintrag(int spielerNr, String vorname, String nachname, String dbMannschaft) {

	public TrainingDbEintrag {
		vorname = requireNonNull(vorname).strip();
		nachname = requireNonNull(nachname).strip();
		dbMannschaft = requireNonNull(dbMannschaft).strip();
	}

	/** „Vorname Nachname“. */
	public String name() {
		return (vorname + " " + nachname).strip();
	}
}
