/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import com.sun.star.sheet.ConditionOperator;
import com.sun.star.util.CellProtection;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;

/**
 * Aussehen der Training-Blätter wie in der Meldeliste. Training hat kein Konfigurationsblatt, deshalb gelten die
 * Standardfarben der Meldeliste. Eingabezellen tragen die Editierfarbe und sind entsperrt, alle anderen Zellen
 * bleiben gesperrt – das wirkt, sobald jemand den Blattschutz von Hand einschaltet.
 */
final class TrainingFormat {

	static final int KOPF_FARBE = BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR;
	static final int ZEBRA_GERADE = BasePropertiesSpalte.DEFAULT_GERADE_BACK_COLOR;
	static final int ZEBRA_UNGERADE = BasePropertiesSpalte.DEFAULT_UNGERADE_BACK_COLOR;
	/** Feste Zeile „Gast“ im Blatt „Mannschaften“: keine Eingabe, keine Zebrafarbe. */
	static final int GAST_FARBE = 0xD9D9D9;

	private TrainingFormat() {
	}

	/**
	 * Markiert einen Namen rot, der in {@code bereich} (eine Spalte) mehrfach steht. Groß-/Kleinschreibung zählt
	 * nicht. Ersetzt die bisherigen bedingten Formate des Bereichs, die Editierfarbe kommt danach.
	 */
	static void markiereDoppelteNamen(ISheet sheet, RangePosition bereich) throws GenerateException {
		String spalte = "$" + Position.from(bereich.getStartSpalte(), 0).getSpalteString();
		String aktuell = spalte + (bereich.getStartZeile() + 1);
		String alle = spalte + "$" + (bereich.getStartZeile() + 1) + ":" + spalte + "$" + (bereich.getEndeZeile() + 1);
		ConditionalFormatHelper.from(sheet, bereich).clear()
				.formula1("AND(" + aktuell + "<>\"\";COUNTIF(" + alle + ";" + aktuell + ")>1)")
				.operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset();
	}

	/** Editierfarbe (nach den Fehlerregeln) und entsperrt. */
	static void editierbar(ISheet sheet, RangePosition bereich) throws GenerateException {
		EditierbaresZelleFormatHelper.anwenden(sheet, bereich);
		setzeGesperrt(sheet, bereich, false);
	}

	/** Wie {@link #editierbar}, für Spalten ohne Fehlerregel: ersetzt die bisherigen bedingten Formate. */
	static void editierbarOhneFehlerregel(ISheet sheet, RangePosition bereich) throws GenerateException {
		ConditionalFormatHelper.clearSpaltenweise(sheet, bereich);
		editierbar(sheet, bereich);
	}

	/** Gesperrt, ohne Editierfarbe: Inhalte, die das Plugin pflegt. */
	static void gesperrt(ISheet sheet, RangePosition bereich) throws GenerateException {
		setzeGesperrt(sheet, bereich, true);
	}

	private static void setzeGesperrt(ISheet sheet, RangePosition bereich, boolean gesperrt)
			throws GenerateException {
		CellProtection schutz = new CellProtection();
		schutz.IsLocked = gesperrt;
		RangeHelper.from(sheet, bereich).setRangeProperties(RangeProperties.from().setCellProtection(schutz));
	}
}
