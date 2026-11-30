/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Testhilfe für die Rundenprüfung: entfernt das erste eingetragene Ergebnis eines Blatts oder macht es zum
 * Gleichstand und kann das ursprüngliche Ergebnis wieder eintragen.
 */
public final class ErgebnisEntfernen {

	private final WorkingSpreadsheet workingSpreadsheet;
	private final XSpreadsheet sheet;
	private final ErgebnisBlattLayout layout;
	private final int zeile;
	private final int punkteA;
	private final int punkteB;

	private ErgebnisEntfernen(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet, ErgebnisBlattLayout layout,
			int zeile, int punkteA, int punkteB) {
		this.workingSpreadsheet = workingSpreadsheet;
		this.sheet = sheet;
		this.layout = layout;
		this.zeile = zeile;
		this.punkteA = punkteA;
		this.punkteB = punkteB;
	}

	/**
	 * Leert die Ergebniszellen der ersten Paarung mit eingetragenem Ergebnis.
	 */
	public static ErgebnisEntfernen ausErsterPaarung(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet,
			ErgebnisBlattLayout layout) {
		ErgebnisEntfernen gemerkt = merkeErstePaarung(workingSpreadsheet, sheet, layout);
		RangeHelper.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(), ergebnisBereich(layout, gemerkt.zeile))
				.clearRange();
		return gemerkt;
	}

	/**
	 * Trägt in die erste Paarung mit eingetragenem Ergebnis einen Gleichstand ein (beide Teams gleiche Punkte).
	 */
	public static ErgebnisEntfernen alsGleichstandInErsterPaarung(WorkingSpreadsheet workingSpreadsheet,
			XSpreadsheet sheet, ErgebnisBlattLayout layout, int punkte) throws GenerateException {
		ErgebnisEntfernen gemerkt = merkeErstePaarung(workingSpreadsheet, sheet, layout);
		gemerkt.schreibe(punkte, punkte);
		return gemerkt;
	}

	private static ErgebnisEntfernen merkeErstePaarung(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet,
			ErgebnisBlattLayout layout) {
		assertThat(sheet).as("Ergebnisblatt").isNotNull();
		RangeData daten = RangeHelper.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(),
				layout.leseBereich(SheetHelper.letzteBelegteZeile(sheet))).getDataFromRange();
		for (int index = 0; index < daten.size(); index++) {
			RangeData zeilenDaten = new RangeData();
			zeilenDaten.add(daten.get(index));
			for (ErgebnisPaarung paarung : layout.paarungen("", zeilenDaten)) {
				if (ErgebnisEingabe.istEingetragen(paarung.ergebnisA(), paarung.ergebnisB())) {
					return new ErgebnisEntfernen(workingSpreadsheet, sheet, layout, layout.ersteDatenZeile() + index,
							paarung.ergebnisA().getIntVal(), paarung.ergebnisB().getIntVal());
				}
			}
		}
		throw new AssertionError("Kein eingetragenes Ergebnis gefunden");
	}

	/**
	 * Trägt das ursprüngliche Ergebnis wieder ein.
	 */
	public void wiederherstellen() throws GenerateException {
		schreibe(punkteA, punkteB);
	}

	private void schreibe(int ergebnisA, int ergebnisB) throws GenerateException {
		RangeData daten = new RangeData();
		RowData row = daten.addNewRow();
		row.newInt(ergebnisA);
		row.newInt(ergebnisB);
		RangeHelper.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(),
				daten.getRangePosition(Position.from(layout.ergebnisASpalte(), zeile))).setDataInRange(daten);
	}

	private static RangePosition ergebnisBereich(ErgebnisBlattLayout layout, int zeile) {
		return RangePosition.from(layout.ergebnisASpalte(), zeile, layout.ergebnisBSpalte(), zeile);
	}
}
