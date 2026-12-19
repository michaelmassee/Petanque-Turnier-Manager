/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.SheetNamen;

/**
 * Toolbar „Checkin“ im Training: Das Blatt „Teilnehmer“ ist die Anwesenheitsliste des Trainingstags. Es wird mit den
 * vorhandenen Einträgen neu geschrieben (Sortierung, Formate, Auswahllisten) und angezeigt – wie die Checkin-Liste
 * der Turniere.
 */
public class TrainingTeilnehmerAktualisieren extends AbstractTrainingSheetRunner {

	public TrainingTeilnehmerAktualisieren(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, "TrainingTeilnehmerAktualisieren");
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return teilnehmerBlatt();
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingTeilnehmer());
		XSpreadsheet blatt = teilnehmerBlatt();
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(blatt, dokument());
		TrainingTeilnehmerBlatt.schreibeDaten(this, teilnehmer, vereinsmannschaften());
		getSheetHelper().setActiveSheet(blatt);
	}
}
