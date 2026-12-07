/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import java.util.List;
import java.util.Set;

import de.petanqueturniermanager.algorithmen.common.BahnVorrat;

/**
 * Rahmen für die Bahnspalte einer Spielrunde: welche Bahnen es gibt, wie die Runde in Durchgänge aufgeteilt ist und
 * welche Paarungen Freilose sind (sie belegen keine Bahn).
 *
 * @param vorrat         vorhandene Bahnen, {@link BahnVorrat#OHNE} = lückenlos ab 1
 * @param durchgaenge    Größe jedes Durchgangs in Zeilen (Freilose mitgezählt); leer = die ganze Runde ist ein
 *                       Durchgang
 * @param freilosIndizes 0-basierte Zeilenindizes der Freilos-Paarungen
 */
public record BahnBelegung(BahnVorrat vorrat, List<Integer> durchgaenge, Set<Integer> freilosIndizes) {

	public BahnBelegung {
		durchgaenge = List.copyOf(durchgaenge);
		freilosIndizes = Set.copyOf(freilosIndizes);
	}

	/** Ganze Runde ohne Durchgänge. */
	public static BahnBelegung ganzeRunde(BahnVorrat vorrat, Set<Integer> freilosIndizes) {
		return new BahnBelegung(vorrat, List.of(), freilosIndizes);
	}

	/** @return {@code true}, wenn die Runde in mehr als einen Durchgang aufgeteilt ist */
	public boolean hatMehrereDurchgaenge() {
		return durchgaenge.size() > 1;
	}

	/** @return Durchgang-Größen; ohne Aufteilung ein einziger Durchgang über alle {@code anzPaarungen} */
	List<Integer> durchgaengeFuer(int anzPaarungen) {
		return durchgaenge.isEmpty() ? List.of(anzPaarungen) : durchgaenge;
	}
}
