/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;

/**
 * Ein Blatt des Training-Dokuments für Schreibzugriffe ohne SheetRunner, etwa direkt aus dem Spieler-DB-Dialog
 * auf dem LO-Main-Thread. Es gibt keine ProcessBox; Fortschrittsmeldungen gehen nur ins Log.
 */
final class TrainingDokumentBlatt implements ISheet {

	private static final Logger logger = LogManager.getLogger(TrainingDokumentBlatt.class);

	private final WorkingSpreadsheet workingSpreadsheet;
	private final XSpreadsheet blatt;

	TrainingDokumentBlatt(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet blatt) {
		this.workingSpreadsheet = workingSpreadsheet;
		this.blatt = blatt;
	}

	@Override
	public SheetHelper getSheetHelper() {
		return new SheetHelper(workingSpreadsheet);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() {
		return blatt;
	}

	@Override
	public Logger getLogger() {
		return logger;
	}

	@Override
	public XComponentContext getxContext() {
		return workingSpreadsheet.getxContext();
	}

	@Override
	public WorkingSpreadsheet getWorkingSpreadsheet() {
		return workingSpreadsheet;
	}

	@Override
	public void processBoxinfo(String i18nKey, Object... args) {
		logger.debug("{} {}", i18nKey, args);
	}

	@Override
	public TurnierSheet getTurnierSheet() {
		return TurnierSheet.from(blatt, workingSpreadsheet);
	}
}
