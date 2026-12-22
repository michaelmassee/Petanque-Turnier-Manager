/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;

/**
 * Eine Doublette oder Triplette der Trainingsauslosung.
 *
 * @param mannschaft Mannschaft, zu der die Formation zählt (bei Stammspieler plus Gast die der Stammspieler)
 * @param mitglieder Spieler der Formation (2 oder 3; einer, wenn er allein spielfrei hat)
 * @param fest       {@code true}, wenn der Spielführer die Formation über die Spalte „Formation“ vorgegeben hat
 * @param gast       {@code true}, wenn die Formation nur aus Gastboulern besteht
 */
public record TrainingFormation(String mannschaft, List<TrainingTeilnehmer> mitglieder, boolean fest, boolean gast) {

	public static final int DOUBLETTE = 2;
	public static final int TRIPLETTE = 3;

	public TrainingFormation {
		mitglieder = List.copyOf(mitglieder);
	}

	/** Namen der Spieler in Formationsreihenfolge. */
	public List<String> spieler() {
		return mitglieder.stream().map(TrainingTeilnehmer::name).toList();
	}

	/** Spieler-Nr der Spieler in Formationsreihenfolge. */
	public List<Integer> spielerNr() {
		return mitglieder.stream().map(TrainingTeilnehmer::nr).toList();
	}

	public boolean istTriplette() {
		return mitglieder.size() == TRIPLETTE;
	}

	/** Vergleichsschlüssel der Mannschaft für die Gegnerwahl. */
	String mannschaftSchluessel() {
		return gast ? "" : TrainingTeilnehmer.normalisiere(mannschaft);
	}

	/**
	 * Vergleichsschlüssel der Formationsnummer; leer bei einer automatischen Formation. Ein dazugenommener Einzelner
	 * steht immer hinter den Spielern, die der Spielführer vorgegeben hat.
	 */
	String formationSchluessel() {
		return fest ? mitglieder.get(0).formationSchluessel() : "";
	}
}
