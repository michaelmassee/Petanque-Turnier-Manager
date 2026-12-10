/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;

/**
 * 5.40.53: Die Mêlée-Anmeldung hat über den Spaltenüberschriften eine Status- und eine Zählerzeile
 * ({@code MeleeAnmeldungStatusZeilen}); Überschriften und Daten stehen deshalb zwei Zeilen tiefer. In bestehenden
 * Mêlée-Anmeldung-Blättern werden oben zwei leere Zeilen eingefügt – Daten, Formate, Datengültigkeit und bedingte
 * Formate rücken mit. Die Zeilen selbst füllt der nächste Blattaufbau, „Mêlée-Teams ändern“ oder die Übernahme.
 * <p>
 * Erkannt wird das alte Layout an der Überschrift „Übernommen“ in der ersten Zeile; im neuen Layout ist diese Zelle
 * Teil der verbundenen Statuszeile und leer. Dadurch ist der Schritt idempotent.
 */
final class MeleeAnmeldungStatusZeilenEinfuegen implements DokumentMigration {

	/** Zeile der Spaltenüberschriften vor 5.40.53. */
	private static final int ALTE_KOPF_ZEILE = 0;

	@Override
	public String abVersion() {
		return "5.40.53";
	}

	@Override
	public boolean istMigrierbar() {
		return true;
	}

	@Override
	public boolean istNoetigOhneVersion(WorkingSpreadsheet ws) {
		return !blaetterImAltenLayout(ws).isEmpty();
	}

	@Override
	public void migriere(WorkingSpreadsheet ws) {
		for (XSpreadsheet sheet : blaetterImAltenLayout(ws)) {
			BlattschutzManager.get().mitFallbackEntsperrt(sheet, () -> Lo.qi(XColumnRowRange.class, sheet).getRows()
					.insertByIndex(MeleeAnmeldungKonstanten.STATUS_ZEILE, MeleeAnmeldungKonstanten.ANZ_STATUS_ZEILEN));
		}
	}

	private static List<XSpreadsheet> blaetterImAltenLayout(WorkingSpreadsheet ws) {
		XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
		return MeleeAnmeldungKonstanten.ALLE_METADATEN_SCHLUESSEL.stream()
				.flatMap(schluessel -> SheetMetadataHelper.findeSheet(xDoc, schluessel).stream())
				.filter(MeleeAnmeldungStatusZeilenEinfuegen::istAltesLayout).toList();
	}

	private static boolean istAltesLayout(XSpreadsheet sheet) {
		try {
			return istAltesLayout(sheet.getCellByPosition(MeleeAnmeldungKonstanten.SPALTE_UEBERNOMMEN, ALTE_KOPF_ZEILE)
					.getFormula());
		} catch (IndexOutOfBoundsException e) {
			throw new IllegalStateException(e);
		}
	}

	/** UNO-frei: Steht in der ersten Zeile über der Übernommen-Spalte noch eine Überschrift? */
	static boolean istAltesLayout(String inhaltErsteZeileSpalteUebernommen) {
		return StringUtils.isNotBlank(inhaltErsteZeileSpalteUebernommen);
	}
}
