/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.SheetNamen;

/**
 * Menü „Stammspieler anlegen“: markiert das Dokument als Training und legt die Blätter „Mannschaften“ und
 * „Stammspieler“ an. Vorhandene Blätter werden nie überschrieben; fehlende Teile (Gast-Zeile, Nummern,
 * Auswahllisten, Formate) werden ergänzt.
 */
public class TrainingStammspielerAnlegen extends AbstractTrainingSheetRunner {

	public TrainingStammspielerAnlegen(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, "TrainingStammspieler");
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return stammspielerBlatt();
	}

	@Override
	protected void doRun() throws GenerateException {
		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingStammspieler());
		legeBlaetterAn();
	}
}
