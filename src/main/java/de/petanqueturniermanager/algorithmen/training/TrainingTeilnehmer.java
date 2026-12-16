/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static java.util.Objects.requireNonNull;

import java.util.Locale;

/**
 * Ein anwesender Spieler eines Trainingstags.
 *
 * @param name       Anzeigename
 * @param mannschaft Mannschaft (bei Gästen die Anzeige-Bezeichnung der Gäste)
 * @param formation  Eintrag der Spalte „Formation“; leer, wenn der Spieler automatisch eingeteilt wird
 * @param gast       {@code true} für Gastbouler
 */
public record TrainingTeilnehmer(String name, String mannschaft, String formation, boolean gast) {

	public TrainingTeilnehmer {
		requireNonNull(name);
		requireNonNull(mannschaft);
		requireNonNull(formation);
	}

	public static TrainingTeilnehmer stammspieler(String name, String mannschaft, String formation) {
		return new TrainingTeilnehmer(name, mannschaft, formation, false);
	}

	public static TrainingTeilnehmer gast(String name, String gastBezeichnung, String formation) {
		return new TrainingTeilnehmer(name, gastBezeichnung, formation, true);
	}

	/** Vergleichsschlüssel der Mannschaft: ohne Randleerzeichen, Groß-/Kleinschreibung egal. */
	String mannschaftSchluessel() {
		return gast ? "" : normalisiere(mannschaft);
	}

	/** Vergleichsschlüssel der festen Formation; leer bei automatischer Einteilung. */
	String formationSchluessel() {
		return normalisiere(formation);
	}

	static String normalisiere(String text) {
		return text.strip().toLowerCase(Locale.ROOT);
	}
}
