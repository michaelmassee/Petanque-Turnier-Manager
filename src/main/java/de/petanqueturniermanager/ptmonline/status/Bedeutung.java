/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

/** Wie wichtig ein erledigter Vorgang für die Turnierleitung ist. */
public enum Bedeutung {

    /** Laufende Übertragung (Rangliste, Spielrunde …): nur im Protokoll. */
    ROUTINE,
    /** Etwas, das die Turnierleitung wissen sollte (Meldungen angelegt, Ergebnisse übernommen …): auch „Zuletzt“. */
    NENNENSWERT
}
