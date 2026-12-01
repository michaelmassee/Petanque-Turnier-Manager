/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Testhilfe für Mehr-Runden-Tests: Seit offene Ergebnisse die nächste Runde hart sperren, muss jede Runde
 * vollständige, eindeutige Ergebnisse haben, bevor die nächste ausgelost wird. Trägt dafür in alle Paarungen
 * ohne Ergebnis abwechselnd 13:7 und 7:13 ein. Bereits eingetragene Ergebnisse, Leer- und Freiloszeilen
 * bleiben unverändert; zusammenhängende offene Zeilen werden als Block geschrieben.
 */
public final class ErgebnisseEintragen {

	private static final int SIEGER_PUNKTE = 13;
	private static final int VERLIERER_PUNKTE = 7;

	private ErgebnisseEintragen() {
	}

	/**
	 * Trägt in alle Paarungen des Blatts ohne Ergebnis ein gültiges Ergebnis ein.
	 */
	public static void inAlleOffenenPaarungen(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet,
			ErgebnisBlattLayout layout) throws GenerateException {
		assertThat(sheet).as("Ergebnisblatt").isNotNull();
		assertThat(layout.ergebnisBSpalte()).as("Ergebnisspalten müssen nebeneinander liegen")
				.isEqualTo(layout.ergebnisASpalte() + 1);
		RangeData daten = RangeHelper.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(),
				layout.leseBereich(SheetHelper.letzteBelegteZeile(sheet))).getDataFromRange();

		RangeData block = new RangeData();
		int blockStartIndex = -1;
		for (int index = 0; index < daten.size(); index++) {
			if (istOffenePaarung(layout, daten.get(index))) {
				if (block.isEmpty()) {
					blockStartIndex = index;
				}
				RowData zeile = block.addNewRow();
				boolean teamAGewinnt = index % 2 == 0;
				zeile.newInt(teamAGewinnt ? SIEGER_PUNKTE : VERLIERER_PUNKTE);
				zeile.newInt(teamAGewinnt ? VERLIERER_PUNKTE : SIEGER_PUNKTE);
			} else if (!block.isEmpty()) {
				schreibe(workingSpreadsheet, sheet, layout, block, blockStartIndex);
				block = new RangeData();
			}
		}
		if (!block.isEmpty()) {
			schreibe(workingSpreadsheet, sheet, layout, block, blockStartIndex);
		}
	}

	private static boolean istOffenePaarung(ErgebnisBlattLayout layout, RowData zeile) {
		RangeData zeilenDaten = new RangeData();
		zeilenDaten.add(zeile);
		return layout.paarungen("", zeilenDaten).stream()
				.anyMatch(paarung -> !ErgebnisEingabe.istEingetragen(paarung.ergebnisA(), paarung.ergebnisB()));
	}

	private static void schreibe(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet, ErgebnisBlattLayout layout,
			RangeData block, int startIndex) throws GenerateException {
		Position start = Position.from(layout.ergebnisASpalte(), layout.ersteDatenZeile() + startIndex);
		RangeHelper.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(), block.getRangePosition(start))
				.setDataInRange(block);
	}
}
