/*
 * Erstellung : 21.05.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.sheet;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyState;
import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.sheet.ConditionOperator;
import com.sun.star.sheet.XCellRangeAddressable;
import com.sun.star.table.CellAddress;
import com.sun.star.table.CellRangeAddress;

import de.petanqueturniermanager.addins.GlobalImpl;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellstyle.AbstractCellStyleDef;
import de.petanqueturniermanager.helper.cellstyle.CellStyleHelper;
import de.petanqueturniermanager.helper.cellstyle.FehlerStyle;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;

public class ConditionalFormatHelper extends BaseHelper {
	private static final Logger logger = LogManager.getLogger(ConditionalFormatHelper.class);

	public static final String FORMULA_ISEVEN_ROW = "ISEVEN(ROW())";
	public static final String FORMULA_ISODD_ROW = "ISODD(ROW())";
	public static final String FORMULA_CURRENT_CELL = "INDIRECT(ADDRESS(ROW();COLUMN()))";

	/** Reine Zebra-Formeln (normalisiert), die als bedingte Formatierung verboten sind. */
	private static final Set<String> REINE_ZEBRA_FORMELN = Set.of(FORMULA_ISEVEN_ROW, FORMULA_ISODD_ROW);

	public static String FORMULAISEVENANDEQUALTOINT_STR(int val) {
		return "AND(" + FORMULA_ISEVEN_ROW + ";" + FORMULA_CURRENT_CELL + "=" + val + ")";
	}

	public static String FORMULAISODDANDEQUALTOINT_STR(int val) {
		return "AND(" + FORMULA_ISODD_ROW + ";" + FORMULA_CURRENT_CELL + "=" + val + ")";
	}

	private final RangePosition rangePos;
	private boolean doClear = false;
	private ConditionOperator conditionOperator;
	private String formula1;
	private String formula2;
	private String styleName;

	private ConditionalFormatHelper(ISheet sheet, RangePosition rangePos) {
		super(sheet);
		this.rangePos = checkNotNull(rangePos);
	}

	public static ConditionalFormatHelper from(ISheet sheet, RangePosition rangePos) {
		return new ConditionalFormatHelper(sheet, rangePos);
	}

	/**
	 * Löscht alle bedingten Formatierungen auf dem angegebenen Bereich, ohne neue hinzuzufügen.
	 * <p>
	 * Iteriert zellenweise statt den Bereich als Ganzes zu behandeln: LO liest die Property
	 * {@code "ConditionalFormat"} für einen Range ueber {@code GetCurrentAttrsDeep()}, das nur dann ein
	 * auswertbares Ergebnis liefert, wenn die Zell-Attribute (inkl. Conditional-Format-Index) ueber den
	 * gesamten Range homogen sind. Ueberdeckt der Range mehrere zuvor mit unterschiedlichen Regeln
	 * belegte Sub-Ranges (z.B. mehrere Bahnnummer-Bloecke), bleibt die zurueckgegebene
	 * {@code XSheetConditionalEntries} sonst leer und alte Regeln werden faelschlich nicht geloescht.
	 */
	public static void clearOnly(ISheet sheet, RangePosition rangePos) {
		for (int spalte = rangePos.getStartSpalte(); spalte <= rangePos.getEndeSpalte(); spalte++) {
			for (int zeile = rangePos.getStartZeile(); zeile <= rangePos.getEndeZeile(); zeile++) {
				clearOnlyBereich(sheet, RangePosition.from(spalte, zeile, spalte, zeile));
			}
		}
	}

	/**
	 * Löscht alle bedingten Formatierungen auf dem angegebenen Bereich spaltenweise.
	 * <p>
	 * Schneller als {@link #clearOnly}, setzt aber voraus, dass jede einzelne Spalte des Bereichs
	 * homogen mit denselben Regeln belegt ist (z.B. Meldelisten, deren Regeln immer über die ganze
	 * Datenspalte gesetzt werden). Spalten untereinander dürfen sich unterscheiden.
	 *
	 * @param sheet    Sheet, auf dem gelöscht wird
	 * @param rangePos Zellbereich, dessen bedingte Formatierungen entfernt werden
	 */
	public static void clearSpaltenweise(ISheet sheet, RangePosition rangePos) {
		for (int spalte = rangePos.getStartSpalte(); spalte <= rangePos.getEndeSpalte(); spalte++) {
			clearOnlyBereich(sheet,
					RangePosition.from(spalte, rangePos.getStartZeile(), spalte, rangePos.getEndeZeile()));
		}
	}

	/**
	 * Prüft, ob eine Formel eine reine Zebra-Zeilenfarbe ({@code ISEVEN(ROW())} bzw.
	 * {@code ISODD(ROW())}) ohne weitere Bedingung ist.
	 * <p>
	 * Eine solche Grund-Zeilenfarbe darf nicht als bedingte Formatierung gesetzt werden: sie geht bei
	 * der HTML-Generierung verloren und verdeckt (wegen höherer Priorität) nachträglich angehängte
	 * Regeln wie die Editierfarbe. Zebra wird stattdessen direkt per
	 * {@link SheetHelper#faerbeZeilenAbwechselnd} geschrieben. Zusammengesetzte Bedingungen wie
	 * {@code AND(ISEVEN(ROW());…)} bleiben erlaubt.
	 *
	 * @param formel zu prüfende Formel, darf {@code null} sein
	 * @return {@code true}, wenn die Formel nur eine Gerade/Ungerade-Zeilenprüfung ist
	 */
	static boolean istReineZebraFormel(String formel) {
		if (formel == null) {
			return false;
		}
		String normalisiert = formel.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
		return REINE_ZEBRA_FORMELN.contains(normalisiert);
	}

	private static void clearOnlyBereich(ISheet sheet, RangePosition bereich) {
		try {
			RangeHelper rangeHelper = RangeHelper.from(sheet, bereich);
			XPropertySet xPropSet = rangeHelper.getPropertySet();
			com.sun.star.sheet.XSheetConditionalEntries xEntries = Lo.qi(
					com.sun.star.sheet.XSheetConditionalEntries.class,
					xPropSet.getPropertyValue("ConditionalFormat"));
			if (xEntries == null) {
				return;
			}
			xEntries.clear();
			// LO verwirft setPropertyValue("ConditionalFormat") lautlos bei tab-geschütztem Sheet
			BlattschutzManager.get().ensureUnprotectedInScope(rangeHelper.getSheet());
			xPropSet.setPropertyValue("ConditionalFormat", xEntries);
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
	}

	public ConditionalFormatHelper append() {
		doClear = false;
		return this;
	}

	public ConditionalFormatHelper clear() {
		doClear = true;
		return this;
	}

	public ConditionalFormatHelper operator(ConditionOperator conditionOperator) {
		this.conditionOperator = conditionOperator;
		return this;
	}

	public ConditionalFormatHelper formulaIsText() {
		formula1 = "ISTEXT(" + ConditionalFormatHelper.FORMULA_CURRENT_CELL + ")";
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formulaIsEvenAndEqualToInt(int val) {
		formula1 = FORMULAISEVENANDEQUALTOINT_STR(val);
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formulaIsOddAndEqualToInt(int val) {
		formula1 = FORMULAISODDANDEQUALTOINT_STR(val);
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formulaIsEvenRowAndBoolProp(String propKey) {
		formula1 = "AND(" + FORMULA_ISEVEN_ROW + ";" + GlobalImpl.FORMAT_PTM_BOOLEAN_PROPERTY(propKey) + ")";
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formulaIsOddRowAndBoolProp(String propKey) {
		formula1 = "AND(" + FORMULA_ISODD_ROW + ";" + GlobalImpl.FORMAT_PTM_BOOLEAN_PROPERTY(propKey) + ")";
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formulaBoolProp(String propKey) {
		formula1 = GlobalImpl.FORMAT_PTM_BOOLEAN_PROPERTY(propKey);
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	/**
	 * set ConditionOperator nach FORMULA
	 */

	public ConditionalFormatHelper isFormula() {
		conditionOperator = ConditionOperator.FORMULA;
		return this;
	}

	public ConditionalFormatHelper formula1(String formula1) {
		this.formula1 = formula1;
		return this;
	}

	public ConditionalFormatHelper formula2(String formula2) {
		this.formula2 = formula2;
		return this;
	}

	public ConditionalFormatHelper style(String styleName) {
		this.styleName = styleName;
		return this;
	}

	public ConditionalFormatHelper styleIsFehler() {
		FehlerStyle fehlerStyle = new FehlerStyle();
		// Kein Entsperren nötig: CellStyleHelper entsperrt selbst, und nur wenn sich der Stil ändert.
		CellStyleHelper.from(getISheet(), fehlerStyle).apply();
		styleName = fehlerStyle.getName();
		return this;
	}

	public ConditionalFormatHelper style(AbstractCellStyleDef cellStyleDef) {
		// add/update Style – CellStyleHelper entsperrt selbst, und nur wenn sich der Stil ändert.
		CellStyleHelper.from(getISheet(), cellStyleDef).apply();
		styleName = cellStyleDef.getName();
		return this;
	}

	/** Setzt alle Builder-Felder zurück auf den Ausgangszustand. */
	public void reset() {
		doClear = false;
		conditionOperator = null;
		formula1 = null;
		formula2 = null;
		styleName = null;
	}

	/**
	 * Formatierung anwenden und Builder zurücksetzen.<br>
	 * Fehler wenn irgend ein Sheet hat ein Lock.<br>
	 * Eine reine Zebra-Formel ({@link #istReineZebraFormel}) wird nicht geschrieben, sondern als
	 * Warnung geloggt und übersprungen – die Generierung läuft weiter.
	 *
	 * @return this (für Verkettung weiterer Aufrufe)
	 * @throws GenerateException bei UNO-API-Fehlern
	 */
	public ConditionalFormatHelper applyAndDoReset() throws GenerateException {
		checkNotNull(conditionOperator);
		checkNotNull(formula1);
		checkNotNull(styleName);
		if (istReineZebraFormel(formula1)) {
			// Bewusst kein Abbruch: die Sheet-Generierung muss weiterlaufen. Die verbotene Regel
			// wird nur übersprungen; der Konventionstest fängt den Fehler bereits beim Build.
			logger.warn("Zebra-Zeilenfarbe '{}' darf nicht als bedingte Formatierung gesetzt werden "
					+ "(geht beim HTML-Export verloren, verdeckt die Editierfarbe) - Regel übersprungen. "
					+ "Stattdessen SheetHelper.faerbeZeilenAbwechselnd verwenden. Range: {}",
					formula1, rangePos, new IllegalArgumentException(formula1));
			reset();
			return this;
		}

		RangeHelper rangeHelper = RangeHelper.from(getISheet(), rangePos);
		XPropertySet xPropSet = rangeHelper.getPropertySet();
		com.sun.star.sheet.XSheetConditionalEntries xEntries;
		try {
			xEntries = Lo.qi(com.sun.star.sheet.XSheetConditionalEntries.class,
					xPropSet.getPropertyValue("ConditionalFormat"));
			if (doClear) {
				xEntries.clear(); // clears all condition entries.
			}

			// create a condition and apply it to the range
			// https://www.openoffice.org/api/docs/common/ref/com/sun/star/sheet/XSheetConditionalEntries.html
			List<PropertyValue> bedingung = new ArrayList<>();
			bedingung.add(new PropertyValue("Operator", 0, conditionOperator, PropertyState.DIRECT_VALUE));
			// string Formula1 contains the value or formula for the operation.
			bedingung.add(new PropertyValue("Formula1", 0, formula1, PropertyState.DIRECT_VALUE));
			// Formula2: zweiter Wert für ConditionOperator::BETWEEN / NOT_BETWEEN.
			if (formula2 != null) {
				bedingung.add(new PropertyValue("Formula2", 0, formula2, PropertyState.DIRECT_VALUE));
			}
			// Relative Bezüge der Formel gelten ab der linken oberen Zelle des Bereichs. Ohne SourcePosition
			// rechnet LO sie ab A1 (sc/source/ui/unoobj/fmtuno.cxx) – z.B. "$B2" für eine Regel ab Zeile 2 läse
			// dann in jeder Zelle die nächste Zeile.
			CellRangeAddress bereich = Lo.qi(XCellRangeAddressable.class, rangeHelper.getCellRange()).getRangeAddress();
			bedingung.add(new PropertyValue("SourcePosition", 0,
					new CellAddress(bereich.Sheet, bereich.StartColumn, bereich.StartRow), PropertyState.DIRECT_VALUE));
			bedingung.add(new PropertyValue("StyleName", 0, styleName, PropertyState.DIRECT_VALUE));
			PropertyValue[] aCondition = bedingung.toArray(PropertyValue[]::new);
			xEntries.addNew(aCondition);
			// LO verwirft setPropertyValue("ConditionalFormat") lautlos bei tab-geschütztem Sheet
			// und löscht dabei den alten Eintrag – Scope sicherstellt dass Sheet entsperrt ist.
			BlattschutzManager.get().ensureUnprotectedInScope(rangeHelper.getSheet());
			xPropSet.setPropertyValue("ConditionalFormat", xEntries);
		} catch (RuntimeException e) {
			// LO verwirft setPropertyValue("ConditionalFormat") bei tab-geschütztem Sheet
			// teils lautlos, teils mit RuntimeException. Loggen, Verarbeitung weiterlaufen lassen.
			logger.warn(
					"Bedingte Formatierung konnte nicht gesetzt werden – ggf. LO-Einschränkung "
							+ "bei tab-geschütztem Sheet (sc/source/ui/unoobj). Range: {}, Style: {}, Ursache: {}",
					rangePos, styleName, e.getMessage());
		} catch (UnknownPropertyException | WrappedTargetException | PropertyVetoException e) {
			logger.error(e.getMessage(), e);
		}
		reset();
		return this;
	}

}
