/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.Arrays;
import java.util.List;

import org.apache.commons.lang3.math.NumberUtils;

import de.petanqueturniermanager.addins.GlobalImpl;

/**
 * Calc-Funktionen {@code PTM.TRAINING.HINWEIS} (Text) und {@code PTM.TRAINING.HINWEISART} (Code für die Farbe) zu einer
 * Zeile des Blatts „Teilnehmer“. Die Regeln stehen in {@link TrainingHinweise}. Die Funktionen rechnen nur mit ihren
 * Argumenten.
 */
public final class TrainingHinweisFormel {

	/** Ergebnis für den zuletzt übergebenen Bereich: Calc fragt denselben Bereich für jede Zeile mehrfach ab. */
	private record Zuletzt(String[][] teilnehmer, String[][] erfuellteWuensche, List<TrainingHinweis> hinweise) {

		private boolean giltFuer(String[][] andereTeilnehmer, String[][] andereWuensche) {
			return Arrays.deepEquals(teilnehmer, andereTeilnehmer) && Arrays.deepEquals(erfuellteWuensche, andereWuensche);
		}
	}

	private static volatile Zuletzt zuletzt;

	private TrainingHinweisFormel() {
	}

	/**
	 * @param zeile      1-basierte Zeile im Bereich
	 * @param teilnehmer Datenzeilen, Spalten „Mannschaft“ bis „Spieler-Nr“; leere Zellen auch {@code null}
	 * @param erfuellteWuensche dieselben Zeilen der ausgeblendeten Spalte mit den schon gespielten Wunschgegnern
	 * @return der Hinweis in Worten; leer ohne Hinweis oder wenn die Zeile nicht im Bereich liegt
	 */
	public static String text(int zeile, String[][] teilnehmer, String[][] erfuellteWuensche) {
		return hinweis(zeile, teilnehmer, erfuellteWuensche).text();
	}

	/** Wie {@link #text}, aber der Code: 0 kein Hinweis, 1 Info, 2 Fehler im Wunschgegner, 3 beim Spieler, 4 in der Formation. */
	public static int art(int zeile, String[][] teilnehmer, String[][] erfuellteWuensche) {
		return hinweis(zeile, teilnehmer, erfuellteWuensche).art().code();
	}

	private static TrainingHinweis hinweis(int zeile, String[][] teilnehmer, String[][] erfuellteWuensche) {
		if (teilnehmer == null || zeile < 1 || zeile > teilnehmer.length) {
			return TrainingHinweis.KEINER;
		}
		Zuletzt bekannt = zuletzt;
		if (bekannt == null || !bekannt.giltFuer(teilnehmer, erfuellteWuensche)) {
			bekannt = new Zuletzt(kopie(teilnehmer), kopie(erfuellteWuensche),
					TrainingHinweise.aus(Arrays.stream(teilnehmer).map(TrainingHinweisFormel::alsZeile).toList(),
							erfuellteWuensche == null ? List.of() : Arrays.stream(erfuellteWuensche)
									.map(zellen -> TrainingRunden.erfuellteAusZelle(text(zellen, 0))).toList()));
			zuletzt = bekannt;
		}
		return bekannt.hinweise().get(zeile - 1);
	}

	private static String[][] kopie(String[][] bereich) {
		return bereich == null ? null
				: Arrays.stream(bereich).map(zellen -> zellen == null ? null : zellen.clone()).toArray(String[][]::new);
	}

	private static TrainingTeilnehmerZeile alsZeile(String[] zellen) {
		return new TrainingTeilnehmerZeile(text(zellen, TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_VORNAME),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_NACHNAME),
				!text(zellen, TrainingTeilnehmerBlatt.SPALTE_ANWESEND).isEmpty(),
				text(zellen, TrainingTeilnehmerBlatt.SPALTE_FORMATION),
				new TrainingWunschEintrag(text(zellen, TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER),
						text(zellen, TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION)),
				NumberUtils.toInt(text(zellen, TrainingTeilnehmerBlatt.SPALTE_SPIELER_NR),
						TrainingTeilnehmerZeile.OHNE_SPIELER_NR));
	}

	private static String text(String[] zellen, int spalte) {
		return zellen == null || spalte >= zellen.length || zellen[spalte] == null ? "" : zellen[spalte].strip();
	}

	// ── Formeln für das Blatt, relativ zur ersten Datenzeile, ohne führendes „=“ ─────────────────

	static String formelText(int letzteDatenZeile) {
		return GlobalImpl.PTM_TRAINING_HINWEIS + argumente(letzteDatenZeile);
	}

	/** Bedingung: Der Hinweis der Zeile hat diese Art. */
	static String bedingung(TrainingHinweis.Art art, int letzteDatenZeile) {
		return GlobalImpl.PTM_TRAINING_HINWEISART + argumente(letzteDatenZeile) + "=" + art.code();
	}

	/** Bedingung: Der Hinweis der Zeile ist ein Fehler. */
	static String fehlerBedingung(int letzteDatenZeile) {
		return GlobalImpl.PTM_TRAINING_HINWEISART + argumente(letzteDatenZeile) + ">" + TrainingHinweis.Art.INFO.code();
	}

	private static String argumente(int letzteDatenZeile) {
		String ersteZelle = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT);
		String mannschaften = TrainingTeilnehmerBlatt.spaltenBereich(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT,
				letzteDatenZeile);
		String spielerNrn = TrainingTeilnehmerBlatt.spaltenBereich(TrainingTeilnehmerBlatt.SPALTE_SPIELER_NR,
				letzteDatenZeile);
		String ersteAdresse = mannschaften.substring(0, mannschaften.indexOf(':'));
		String letzteAdresse = spielerNrn.substring(spielerNrn.indexOf(':') + 1);
		return "(ROW(" + ersteZelle + ")-ROW(" + ersteAdresse + ")+1;" + ersteAdresse + ":" + letzteAdresse + ";"
				+ TrainingTeilnehmerBlatt.spaltenBereich(TrainingTeilnehmerBlatt.SPALTE_ERFUELLTE_WUENSCHE,
						letzteDatenZeile)
				+ ")";
	}
}
