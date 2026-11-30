/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

/**
 * Über welchen Weg PTM-Online erreicht wurde oder scheiterte. Ein erfolgreicher Abruf beweist nicht, dass Änderungen
 * ankommen: Er beendet daher nur eine Störung beim Abrufen, nie eine beim Versand.
 */
public enum Kanal {

    /** Schreibaufträge (Spielrunde, Rangliste, Meldungen …). */
    VERSAND,
    /** Lesende Abrufe (Online-Stand, Ergebnismeldungen). */
    ABRUF
}
