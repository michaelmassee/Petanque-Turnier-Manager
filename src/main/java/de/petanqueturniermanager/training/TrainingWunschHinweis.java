/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.Arrays;
import java.util.List;

import de.petanqueturniermanager.addins.GlobalImpl;

/**
 * Calc-Funktion {@code PTM.TRAINING.WUNSCHHINWEIS}: warum der Wunschgegner einer Zeile des Blatts „Teilnehmer“ nicht
 * berücksichtigt wird. Die Regeln stehen in {@link TrainingWuensche}. Die Funktion rechnet nur mit ihren Argumenten.
 */
public final class TrainingWunschHinweis {

	private TrainingWunschHinweis() {
	}

	/**
	 * @param zeile      1-basierte Zeile im Bereich
	 * @param teilnehmer Datenzeilen, Spalten „Mannschaft“ bis „Gegner-Formation“; leere Zellen auch {@code null}
	 * @return der Grund in Worten; leer, wenn der Eintrag gilt, keiner da ist oder die Zeile nicht im Bereich liegt
	 */
	public static String fuerZeile(int zeile, String[][] teilnehmer) {
		if (teilnehmer == null) {
			return "";
		}
		List<TrainingTeilnehmerZeile> zeilen = Arrays.stream(teilnehmer).map(TrainingWunschHinweis::alsZeile).toList();
		return TrainingWuensche.aus(zeilen).hinweise().getOrDefault(zeile - 1, "");
	}

	private static TrainingTeilnehmerZeile alsZeile(String[] zellen) {
		return new TrainingTeilnehmerZeile(text(zellen, TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_VORNAME),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_NACHNAME),
				!text(zellen, TrainingTeilnehmerBlatt.SPALTE_ANWESEND).isEmpty(),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_FORMATION),
				new TrainingWunschEintrag(text(zellen, TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER),
						text(zellen, TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION)),
				TrainingTeilnehmerZeile.OHNE_SPIELER_NR);
	}

	private static String text(String[] zellen, int spalte) {
		return zellen == null || spalte >= zellen.length || zellen[spalte] == null ? "" : zellen[spalte].strip();
	}

	/** Funktionsaufruf relativ zur ersten Datenzeile, ohne führendes {@code =}. */
	static String formel(int letzteDatenZeile) {
		String ersteZelle = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT);
		String mannschaften = TrainingTeilnehmerBlatt.spaltenBereich(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT,
				letzteDatenZeile);
		String gegnerFormationen = TrainingTeilnehmerBlatt
				.spaltenBereich(TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION, letzteDatenZeile);
		String ersteAdresse = mannschaften.substring(0, mannschaften.indexOf(':'));
		String letzteAdresse = gegnerFormationen.substring(gegnerFormationen.indexOf(':') + 1);
		return GlobalImpl.PTM_TRAINING_WUNSCHHINWEIS + "(ROW(" + ersteZelle + ")-ROW(" + ersteAdresse + ")+1;"
				+ ersteAdresse + ":" + letzteAdresse + ")";
	}

	/** Bedingung der Rotmarkierung: Der Wunschgegner der Zeile wird nicht berücksichtigt. */
	static String ungueltigBedingung(int letzteDatenZeile) {
		return formel(letzteDatenZeile) + "<>\"\"";
	}
}
