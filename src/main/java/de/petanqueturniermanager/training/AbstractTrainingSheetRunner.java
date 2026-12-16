/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;

/**
 * Gemeinsame Basis der Training-Befehle. Training hat bewusst weder Konfigurationsblatt noch
 * Blattschutz; das Blatt, auf dem ein Befehl arbeitet, liefert {@link #getXSpreadSheet()}.
 */
abstract class AbstractTrainingSheetRunner extends SheetRunner implements ISheet {

	protected AbstractTrainingSheetRunner(WorkingSpreadsheet workingSpreadsheet, String logPrefix) {
		super(workingSpreadsheet, TurnierSystem.TRAINING, logPrefix);
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return null;
	}

	@Override
	protected boolean isUpdateKonfigurationSheetBeforeDoRun() {
		return false;
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	protected XSpreadsheetDocument dokument() {
		return getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
	}

	protected XSpreadsheet stammspielerBlatt() throws GenerateException {
		return TrainingStammspielerBlatt.findeOderFehler(dokument());
	}
}
