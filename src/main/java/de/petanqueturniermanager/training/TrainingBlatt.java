/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import org.apache.logging.log4j.Logger;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;

/**
 * Ein bestimmtes Blatt im Namen eines Training-Befehls: Ein Befehl liest und schreibt mehrere Blätter
 * (Mannschaften, Stammspieler, Auslosung), {@link ISheet#getXSpreadSheet()} liefert aber nur eines.
 */
final class TrainingBlatt implements ISheet {

	private final ISheet befehl;
	private final XSpreadsheet blatt;

	TrainingBlatt(ISheet befehl, XSpreadsheet blatt) {
		this.befehl = befehl;
		this.blatt = blatt;
	}

	@Override
	public SheetHelper getSheetHelper() throws GenerateException {
		return befehl.getSheetHelper();
	}

	@Override
	public XSpreadsheet getXSpreadSheet() {
		return blatt;
	}

	@Override
	public Logger getLogger() {
		return befehl.getLogger();
	}

	@Override
	public XComponentContext getxContext() {
		return befehl.getxContext();
	}

	@Override
	public WorkingSpreadsheet getWorkingSpreadsheet() {
		return befehl.getWorkingSpreadsheet();
	}

	@Override
	public void processBoxinfo(String i18nKey, Object... args) {
		befehl.processBoxinfo(i18nKey, args);
	}

	@Override
	public TurnierSheet getTurnierSheet() {
		return TurnierSheet.from(blatt, getWorkingSpreadsheet());
	}
}
