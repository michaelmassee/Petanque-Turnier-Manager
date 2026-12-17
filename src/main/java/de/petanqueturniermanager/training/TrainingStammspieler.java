/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

import java.util.Locale;

import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Eine Zeile des Blatts „Stammspieler“.
 *
 * @param mannschaft Mannschaft; leer oder „Gast“ kennzeichnet einen Gastbouler
 * @param name       Name des Spielers
 * @param anwesend   am Trainingstag anwesend
 * @param formation  Eintrag der Spalte „Formation“, leer für automatische Einteilung
 */
public record TrainingStammspieler(String mannschaft, String name, boolean anwesend, String formation) {

	public TrainingStammspieler {
		mannschaft = requireNonNull(mannschaft).strip();
		name = requireNonNull(name).strip();
		formation = requireNonNull(formation).strip();
	}

	/** Bezeichnung der Gastbouler in der Spalte „Mannschaft“. */
	public static String gastBezeichnung() {
		return I18n.get("training.mannschaft.gast");
	}

	public boolean istGast() {
		return mannschaft.isEmpty() || mannschaft.equalsIgnoreCase(gastBezeichnung());
	}

	/** Vergleichsschlüssel für Namen: ohne Randleerzeichen, Groß-/Kleinschreibung egal. */
	public static String namensSchluessel(String name) {
		return name.strip().toLowerCase(Locale.ROOT);
	}

	public String namensSchluessel() {
		return namensSchluessel(name);
	}

	public boolean gehoertZu(String andereMannschaft) {
		return !istGast() && namensSchluessel(mannschaft).equals(namensSchluessel(andereMannschaft));
	}

	public TrainingStammspieler mitAnwesenheit(boolean neuAnwesend, String neueFormation) {
		return new TrainingStammspieler(mannschaft, name, neuAnwesend, neueFormation);
	}

	/**
	 * Derselbe Spieler in einer anderen Mannschaft. Die Formation entfällt, weil Formationen nur innerhalb einer
	 * Mannschaft gelten; die Anwesenheit bleibt.
	 */
	public TrainingStammspieler inMannschaft(String neueMannschaft) {
		return new TrainingStammspieler(neueMannschaft, name, anwesend, "");
	}

	TrainingTeilnehmer alsTeilnehmer() {
		return istGast() ? TrainingTeilnehmer.gast(name, gastBezeichnung(), formation)
				: TrainingTeilnehmer.stammspieler(name, mannschaft, formation);
	}
}
