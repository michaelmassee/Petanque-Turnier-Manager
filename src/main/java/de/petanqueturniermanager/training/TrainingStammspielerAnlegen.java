/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Menü „Stammspieler anlegen“: markiert das Dokument als Training und legt das Blatt „Stammspieler“
 * an. Ein vorhandenes Blatt wird nur aktiviert, nie überschrieben.
 */
public class TrainingStammspielerAnlegen extends AbstractTrainingSheetRunner {

	private static final int TAB_FARBE = TrainingStammspielerBlatt.KOPF_FARBE;
	/** Spaltenbreiten in 1/100 mm. */
	private static final int BREITE_MANNSCHAFT = 4500;
	private static final int BREITE_NAME = 6000;
	private static final int BREITE_KURZ = 2800;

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
		new DocumentPropertiesHelper(getWorkingSpreadsheet())
				.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, TurnierSystem.TRAINING.getId());

		NewSheet blatt = NewSheet.from(this, SheetNamen.trainingStammspieler(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_STAMMSPIELER).pos(DefaultSheetPos.TRAINING_STAMMSPIELER)
				.tabColor(TAB_FARBE).showGrid().useIfExist().setDocVersionWhenNew().setActiv().create();
		if (!blatt.isDidCreate()) {
			return;
		}
		TrainingStammspielerBlatt.schreibeKopf(this);
		XSpreadsheet sheet = getXSpreadSheet();
		getSheetHelper().setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_MANNSCHAFT, BREITE_MANNSCHAFT);
		getSheetHelper().setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_NAME, BREITE_NAME);
		getSheetHelper().setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_ANWESEND, BREITE_KURZ);
		getSheetHelper().setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_FORMATION, BREITE_KURZ);
	}
}
