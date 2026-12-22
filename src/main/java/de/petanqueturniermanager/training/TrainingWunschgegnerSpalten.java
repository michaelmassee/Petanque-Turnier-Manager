/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Optional;

import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Rüstet die Spalten „Wunschgegner“ und „Gegner-Formation“ in einem Blatt „Teilnehmer“ nach, das mit einer älteren
 * Plugin-Version angelegt wurde. Dort steht an ihrer Stelle die Spieler-Nr.
 */
public final class TrainingWunschgegnerSpalten {

	private static final int ANZAHL = TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION
			- TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER + 1;

	private TrainingWunschgegnerSpalten() {
	}

	/** Das Blatt „Teilnehmer“, wenn es die Spalten noch nicht hat. */
	public static Optional<XSpreadsheet> blattOhneSpalten(WorkingSpreadsheet ws) {
		return TrainingTeilnehmerBlatt.finde(ws.getWorkingSpreadsheetDocument())
				.filter(TrainingWunschgegnerSpalten::istAltesLayout);
	}

	/** Fügt die Spalten ein und schreibt Spaltenkopf und Zeilen mit unveränderten Einträgen neu. */
	public static void fuegeEin(WorkingSpreadsheet ws, XSpreadsheet blatt) throws GenerateException {
		Lo.qi(XColumnRowRange.class, blatt).getColumns().insertByIndex(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER,
				ANZAHL);
		TrainingDokumentBlatt sheet = new TrainingDokumentBlatt(ws, blatt);
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(blatt,
				ws.getWorkingSpreadsheetDocument());
		TrainingTeilnehmerBlatt.schreibeSpaltenkopf(sheet);
		TrainingTeilnehmerBlatt.schreibeDaten(sheet, teilnehmer, TrainingMannschaften.ausDokument(ws));
	}

	private static boolean istAltesLayout(XSpreadsheet blatt) {
		try {
			return istAltesLayout(blatt.getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER,
					TrainingTeilnehmerBlatt.ERSTE_KOPFZEILE).getFormula());
		} catch (IndexOutOfBoundsException e) {
			throw new IllegalStateException(e);
		}
	}

	/** UNO-frei: Steht dort, wo jetzt der Wunschgegner steht, noch die Überschrift der Spieler-Nr? */
	static boolean istAltesLayout(String ueberschrift) {
		return I18n.getInAllenSprachen("training.spalte.spieler.nr").contains(ueberschrift);
	}
}
