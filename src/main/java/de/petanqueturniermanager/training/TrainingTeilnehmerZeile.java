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
 * @param mannschaft Vereinsmannschaft aus der Spieler-DB; „Gast“ (in jeder mitgelieferten Sprache) oder leer kennzeichnet
 *                   einen Gastbouler. Eine Gast-Bezeichnung einer anderen Sprache wird auf die aktuelle vereinheitlicht.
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

	private static final String GAST_SCHLUESSEL = "training.mannschaft.gast";

	public TrainingTeilnehmerZeile {
		mannschaft = requireNonNull(mannschaft).strip();
		if (istGastBezeichnung(mannschaft)) {
			mannschaft = gastBezeichnung();
		}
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
		return I18n.get(GAST_SCHLUESSEL);
	}

	/**
	 * Ob der Text eine Gast-Bezeichnung ist – in jeder mitgelieferten Sprache, damit ein unter deutscher Oberfläche
	 * eingetragener „Gast“ auch nach einem Sprachwechsel als Gast gilt.
	 */
	private static boolean istGastBezeichnung(String text) {
		return I18n.getInAllenSprachen(GAST_SCHLUESSEL).stream().anyMatch(text::equalsIgnoreCase);
	}

	public boolean istGast() {
		return mannschaft.isEmpty() || istGastBezeichnung(mannschaft);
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
		return istGast() ? TrainingTeilnehmer.gast(spielerNr, name(), gastBezeichnung(), formation)
				: TrainingTeilnehmer.stammspieler(spielerNr, name(), mannschaft, formation);
	}
}
