/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import com.sun.star.sheet.ConditionOperator;
import com.sun.star.util.CellProtection;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellstyle.HinweisFehlerStyle;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;

/**
 * Gemeinsame Formatierung der Training-Blätter. Eingabezellen tragen die Editierfarbe und sind entsperrt, alle anderen
 * Zellen bleiben gesperrt; im Turniermodus greift das über den Blattschutz ({@link TrainingBlattschutzKonfiguration}). Die
 * Farbkonstanten gelten für die Spielführer-Datei, ein eigenes Dokument ohne Training-Konfiguration; die Blätter des
 * Training-Dokuments nehmen die Farben aus der Konfiguration.
 */
final class TrainingFormat {

	static final int KOPF_FARBE = BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR;
	static final int ZEBRA_GERADE = BasePropertiesSpalte.DEFAULT_GERADE_BACK_COLOR;
	static final int ZEBRA_UNGERADE = BasePropertiesSpalte.DEFAULT_UNGERADE_BACK_COLOR;

	private TrainingFormat() {
	}

	/**
	 * Markiert Vor- und Nachname rot, wenn die Kombination mehrfach vorkommt – dieselbe Regel wie in der Meldeliste
	 * ({@link MeldeListeHelper#doppelteSpielerNamenFormel(int, int, int)}) – oder {@code weitereBedingung} (Formel,
	 * relativ zur ersten Datenzeile) wahr ist. Die Spalten müssen nebeneinander liegen.
	 */
	static void markiereFehlerhafteNamen(ISheet sheet, int vornameSpalte, int nachnameSpalte, int ersteDatenZeile,
			int letzteDatenZeile, String weitereBedingung) throws GenerateException {
		ConditionalFormatHelper regeln = ConditionalFormatHelper
				.from(sheet, RangePosition.from(vornameSpalte, ersteDatenZeile, nachnameSpalte, letzteDatenZeile))
				.clear().formula1(MeldeListeHelper.doppelteSpielerNamenFormel(vornameSpalte, nachnameSpalte,
						ersteDatenZeile))
				.operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset();
		regeln.formula1(weitereBedingung).operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset();
	}

	/** Ersetzt die bisherigen bedingten Formate: rote fette Schrift, solange {@code bedingung} wahr ist. */
	static void roteSchriftWenn(ISheet sheet, RangePosition bereich, String bedingung) throws GenerateException {
		ConditionalFormatHelper.from(sheet, bereich).clear().formula1(bedingung).operator(ConditionOperator.FORMULA)
				.style(new HinweisFehlerStyle()).applyAndDoReset();
	}

	/** Editierfarbe (nach den Fehlerregeln) und entsperrt. */
	private static void editierbar(ISheet sheet, RangePosition bereich) throws GenerateException {
		EditierbaresZelleFormatHelper.anwenden(sheet, bereich);
		setzeGesperrt(sheet, bereich, false);
	}

	/**
	 * Wie {@link #editierbar}, mit einer Fehlerregel davor: ersetzt die bisherigen bedingten Formate, die Zelle wird
	 * rot, solange {@code bedingung} (Formel, relativ zur linken oberen Zelle) wahr ist.
	 */
	static void editierbarMitFehlerregel(ISheet sheet, RangePosition bereich, String bedingung)
			throws GenerateException {
		ConditionalFormatHelper.from(sheet, bereich).clear().formula1(bedingung).operator(ConditionOperator.FORMULA)
				.styleIsFehler().applyAndDoReset();
		editierbar(sheet, bereich);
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
