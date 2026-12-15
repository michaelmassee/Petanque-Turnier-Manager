/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

/**
 * Antwort der KI-Hilfe.
 *
 * @param text         bereinigter Antworttext
 * @param ohneHandbuch {@code true}, wenn kein Handbuch vorlag und die KI ohne PTM-Dokumentation geantwortet hat
 */
public record KiHilfeAntwort(String text, boolean ohneHandbuch) {
}
