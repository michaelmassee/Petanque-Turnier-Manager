/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static java.util.Objects.requireNonNull;

import java.util.Locale;

/**
 * Ein anwesender Spieler eines Trainingstags.
 *
 * @param nr         Spieler-Nr aus der Spieler-DB; identifiziert den Spieler über die Runden des Tages
 * @param name       Anzeigename
 * @param mannschaft Mannschaft (bei Gästen die Anzeige-Bezeichnung der Gäste)
 * @param formation  Eintrag der Spalte „Formation“; leer, wenn der Spieler automatisch eingeteilt wird
 * @param gast       {@code true} für Gastbouler
 */
public record TrainingTeilnehmer(int nr, String name, String mannschaft, String formation, boolean gast) {

	public TrainingTeilnehmer {
		requireNonNull(name);
		requireNonNull(mannschaft);
		requireNonNull(formation);
	}

	public static TrainingTeilnehmer stammspieler(int nr, String name, String mannschaft, String formation) {
		return new TrainingTeilnehmer(nr, name, mannschaft, formation, false);
	}

	public static TrainingTeilnehmer gast(int nr, String name, String gastBezeichnung, String formation) {
		return new TrainingTeilnehmer(nr, name, gastBezeichnung, formation, true);
	}

	/** Vergleichsschlüssel der Mannschaft: ohne Randleerzeichen, Groß-/Kleinschreibung egal. */
	String mannschaftSchluessel() {
		return gast ? "" : normalisiere(mannschaft);
	}

	/** Vergleichsschlüssel der festen Formation; leer bei automatischer Einteilung. */
	String formationSchluessel() {
		return normalisiere(formation);
	}

	/** Ob beide dieselbe feste Formation eingetragen haben, also gewollt zusammen spielen. */
	boolean istFesterPartnerVon(TrainingTeilnehmer anderer) {
		return !formationSchluessel().isEmpty() && formationSchluessel().equals(anderer.formationSchluessel())
				&& mannschaftSchluessel().equals(anderer.mannschaftSchluessel());
	}

	static String normalisiere(String text) {
		return text.strip().toLowerCase(Locale.ROOT);
	}
}
