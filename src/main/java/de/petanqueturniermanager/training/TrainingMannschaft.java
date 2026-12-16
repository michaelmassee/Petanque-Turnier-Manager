/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

/**
 * Eine Mannschaft des Blatts „Mannschaften“.
 *
 * @param uuid feste Identität aus der Nr-Zelle, bleibt beim Umbenennen und Sortieren erhalten
 * @param nr   angezeigte Nummer
 * @param name Name der Mannschaft
 */
record TrainingMannschaft(String uuid, int nr, String name) {
}
