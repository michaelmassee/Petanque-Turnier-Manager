/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;

/**
 * Eine Doublette oder Triplette der Trainingsauslosung.
 *
 * @param mannschaft Mannschaft, zu der die Formation zählt (bei Stammspieler plus Gast die der Stammspieler)
 * @param spieler    Namen der Spieler (2 oder 3)
 * @param fest       {@code true}, wenn der Spielführer die Formation über die Spalte „Formation“ vorgegeben hat
 * @param gast       {@code true}, wenn die Formation nur aus Gastboulern besteht
 */
public record TrainingFormation(String mannschaft, List<String> spieler, boolean fest, boolean gast) {

	public static final int DOUBLETTE = 2;
	public static final int TRIPLETTE = 3;

	public TrainingFormation {
		spieler = List.copyOf(spieler);
	}

	public boolean istTriplette() {
		return spieler.size() == TRIPLETTE;
	}

	/** Vergleichsschlüssel der Mannschaft für die Gegnerwahl. */
	String mannschaftSchluessel() {
		return gast ? "" : TrainingTeilnehmer.normalisiere(mannschaft);
	}
}
