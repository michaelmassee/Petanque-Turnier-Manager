/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

import java.util.Locale;

import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Eine Zeile des Blatts „Teilnehmer“.
 *
 * @param mannschaft Vereinsmannschaft aus der Spieler-DB; „Gast“ kennzeichnet einen Gastbouler
 * @param vorname    Vorname aus der Spieler-DB
 * @param nachname   Nachname aus der Spieler-DB
 * @param anwesend   am Trainingstag anwesend
 * @param formation  Eintrag der Spalte „Formation“, leer für automatische Einteilung
 * @param spielerNr  Nr des Spielers in der Spieler-DB; {@link #OHNE_SPIELER_NR}, wenn die Zeile nicht aus der DB
 *                   stammt (von Hand eingetragen)
 */
public record TrainingTeilnehmerZeile(String mannschaft, String vorname, String nachname, boolean anwesend,
		String formation, int spielerNr) {

	/** Kennzeichnet eine Zeile ohne Spieler aus der DB; die DB vergibt Nummern ab 1. */
	public static final int OHNE_SPIELER_NR = 0;

	public TrainingTeilnehmerZeile {
		mannschaft = requireNonNull(mannschaft).strip();
		vorname = requireNonNull(vorname).strip();
		nachname = requireNonNull(nachname).strip();
		formation = requireNonNull(formation).strip();
	}

	/** „Vorname Nachname“, wie in Auslosung, Spielführer-Datei und Meldungen. */
	public String name() {
		return (vorname + " " + nachname).strip();
	}

	/** Bezeichnung der Gastbouler in der Spalte „Mannschaft“. */
	public static String gastBezeichnung() {
		return I18n.get("training.mannschaft.gast");
	}

	public boolean istGast() {
		return mannschaft.isEmpty() || mannschaft.equalsIgnoreCase(gastBezeichnung());
	}

	/** Die Mannschaft, für Gäste die Bezeichnung „Gast“ – auch wenn die Zelle leer ist. */
	public String mannschaftOderGast() {
		return istGast() ? gastBezeichnung() : mannschaft;
	}

	public boolean hatSpielerNr() {
		return spielerNr != OHNE_SPIELER_NR;
	}

	/** Vergleichsschlüssel für Namen: ohne Randleerzeichen, Groß-/Kleinschreibung egal. */
	public static String namensSchluessel(String name) {
		return name.strip().toLowerCase(Locale.ROOT);
	}

	public String namensSchluessel() {
		return namensSchluessel(name());
	}

	public boolean gehoertZu(String andereMannschaft) {
		return !istGast() && namensSchluessel(mannschaft).equals(namensSchluessel(andereMannschaft));
	}

	public TrainingTeilnehmerZeile mitAnwesenheit(boolean neuAnwesend, String neueFormation) {
		return new TrainingTeilnehmerZeile(mannschaft, vorname, nachname, neuAnwesend, neueFormation, spielerNr);
	}

	TrainingTeilnehmer alsTeilnehmer() {
		return istGast() ? TrainingTeilnehmer.gast(name(), gastBezeichnung(), formation)
				: TrainingTeilnehmer.stammspieler(name(), mannschaft, formation);
	}
}
