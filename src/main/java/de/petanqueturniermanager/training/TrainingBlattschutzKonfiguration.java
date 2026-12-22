/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.cellstyle.CellStyleHelper;
import de.petanqueturniermanager.helper.cellstyle.EditierbareZelleHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.EditierbareZelleHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.IBlattschutzKonfiguration;
import de.petanqueturniermanager.helper.sheet.blattschutz.SheetSchutzInfo;

/**
 * Blattschutz des Trainings im Turniermodus, wie bei den Turnieren nur bei eingeschaltetem Turniermodus.
 * <ul>
 * <li><b>Teilnehmer:</b> Mannschaft (umsetzen), Anwesend, Formation und Wunschgegner</li>
 * <li><b>Rundenblätter „Training n. Runde“:</b> vollständig gesperrt; korrigiert wird über „Teilnehmer“ und neues
 * Auslosen</li>
 * </ul>
 */
public final class TrainingBlattschutzKonfiguration implements IBlattschutzKonfiguration {

	private static final TrainingBlattschutzKonfiguration INSTANCE = new TrainingBlattschutzKonfiguration();

	private TrainingBlattschutzKonfiguration() {
	}

	public static TrainingBlattschutzKonfiguration get() {
		return INSTANCE;
	}

	/** Die Blätter des Trainings: „Teilnehmer“ und alle Rundenblätter, soweit vorhanden. */
	static List<XSpreadsheet> blaetter(XSpreadsheetDocument dokument) {
		List<XSpreadsheet> blaetter = new ArrayList<>();
		TrainingTeilnehmerBlatt.finde(dokument).ifPresent(blaetter::add);
		blaetter.addAll(TrainingRunden.alle(dokument));
		return blaetter;
	}

	@Override
	public void zelleStylesAktualisieren(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		CellStyleHelper.from(dokument, new EditierbareZelleHintergrundFarbeGeradeStyle(
				EditierbaresZelleFormatHelper.EDITIERBAR_GERADE_FARBE)).apply();
		CellStyleHelper.from(dokument, new EditierbareZelleHintergrundFarbeUnGeradeStyle(
				EditierbaresZelleFormatHelper.EDITIERBAR_UNGERADE_FARBE)).apply();
	}

	@Override
	public List<SheetSchutzInfo> berechneSchutzInfos(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		List<SheetSchutzInfo> infos = new ArrayList<>();
		TrainingTeilnehmerBlatt.finde(dokument).ifPresent(blatt -> infos.add(SheetSchutzInfo
				.mitEditierbarenBereichen(blatt, teilnehmerBereiche(TrainingTeilnehmerBlatt.lese(blatt, dokument).size()))));
		TrainingRunden.alle(dokument).forEach(blatt -> infos.add(SheetSchutzInfo.vollGesperrt(blatt)));
		return infos;
	}

	static List<RangePosition> teilnehmerBereiche(int anzahlZeilen) {
		if (anzahlZeilen == 0) {
			return List.of();
		}
		int ersteZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		int letzteZeile = ersteZeile + anzahlZeilen - 1;
		return List.of(
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, ersteZeile,
						TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, letzteZeile),
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, ersteZeile,
						TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION, letzteZeile));
	}
}
