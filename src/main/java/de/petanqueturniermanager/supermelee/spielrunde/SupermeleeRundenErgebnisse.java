/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisPaarung;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.supermelee.SpielTagNr;

/**
 * Liest die Paarungen einer Supermêlée-Spielrunde für die Prüfung vor der nächsten Runde bzw. dem nächsten
 * Spieltag.
 */
public final class SupermeleeRundenErgebnisse {

	private SupermeleeRundenErgebnisse() {
	}

	/**
	 * Paarungen der Spielrunde {@code rundeNr} am Spieltag {@code spieltag}; leer, wenn das Blatt fehlt.
	 */
	public static List<ErgebnisPaarung> runde(WorkingSpreadsheet workingSpreadsheet, SpielTagNr spieltag,
			int rundeNr) {
		return RundenErgebnisPruefung.leseBlatt(workingSpreadsheet, findeRunde(workingSpreadsheet, spieltag, rundeNr),
				SpielrundeSheetKonstanten.ERGEBNIS_LAYOUT);
	}

	/**
	 * Paarungen der letzten vorhandenen Spielrunde des Spieltags; leer, wenn es noch keine Runde gibt.
	 */
	public static List<ErgebnisPaarung> letzteRunde(WorkingSpreadsheet workingSpreadsheet, SpielTagNr spieltag) {
		checkNotNull(spieltag);
		int rundeNr = 0;
		while (findeRunde(workingSpreadsheet, spieltag, rundeNr + 1) != null) {
			rundeNr++;
		}
		return rundeNr == 0 ? List.of() : runde(workingSpreadsheet, spieltag, rundeNr);
	}

	private static XSpreadsheet findeRunde(WorkingSpreadsheet workingSpreadsheet, SpielTagNr spieltag, int rundeNr) {
		checkNotNull(workingSpreadsheet);
		return SheetMetadataHelper.findeSheetUndHeile(workingSpreadsheet.getWorkingSpreadsheetDocument(),
				SheetMetadataHelper.schluesselSupermeleeSpielrunde(spieltag.getNr(), rundeNr),
				SpielrundeSheetKonstanten.sheetName(spieltag.getNr(), rundeNr));
	}
}
