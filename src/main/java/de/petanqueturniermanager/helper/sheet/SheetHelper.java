/*
 * Erstellung : 10.03.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.sheet;

import static com.google.common.base.Preconditions.checkNotNull;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.NoSuchElementException;
import com.sun.star.container.XIndexAccess;
import com.sun.star.container.XNamed;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.sheet.FillDirection;
import com.sun.star.sheet.CellFlags;
import com.sun.star.sheet.XCellAddressable;
import com.sun.star.sheet.XCellRangeAddressable;
import com.sun.star.sheet.XCellRangeFormula;
import com.sun.star.sheet.XCellSeries;
import com.sun.star.sheet.XCellRangesQuery;
import com.sun.star.sheet.XFunctionAccess;
import com.sun.star.sheet.XSheetCellCursor;
import com.sun.star.sheet.XSheetCellRangeContainer;
import com.sun.star.sheet.XSheetCellRanges;
import com.sun.star.sheet.XSheetAnnotations;
import com.sun.star.sheet.XSheetAnnotationsSupplier;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSpreadsheets;
import com.sun.star.sheet.XUsedAreaCursor;
import com.sun.star.table.CellAddress;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellRangeAddress;
import com.sun.star.table.XCell;
import com.sun.star.table.XCellRange;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.table.XTableColumns;
import com.sun.star.table.XTableRows;
import com.sun.star.text.XText;
import com.sun.star.uno.Any;
import com.sun.star.uno.Exception;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.XMergeable;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.cellvalue.AbstractCellValueWithSheet;
import de.petanqueturniermanager.helper.cellvalue.NumberCellValue;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.ColumnProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.RowProperties;
import de.petanqueturniermanager.helper.position.FillAutoPosition;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.numberformat.NumberFormatHelper;

// welcher service ???
// https://www.openoffice.org/api/docs/common/ref/com/sun/star/lang/XComponent-xref.html

public class SheetHelper {

	private static final Logger logger = LogManager.getLogger(SheetHelper.class);

	private final WorkingSpreadsheet currentSpreadsheet;

	public SheetHelper(WorkingSpreadsheet currentSpreadsheet) {
		this.currentSpreadsheet = checkNotNull(currentSpreadsheet);
	}

	public SheetHelper(XComponentContext xContext, XSpreadsheetDocument xSpreadsheetDocument) {
		WorkingSpreadsheet wkingSpreadsheet = new WorkingSpreadsheet(xContext, xSpreadsheetDocument);
		this.currentSpreadsheet = checkNotNull(wkingSpreadsheet);
	}

	/**
	 * Neuer Name fuer Tabelle.<br>
	 * Hinweis alle verweisse in Formule, etc auf diese Tabelle werden mit umbenant.
	 * 
	 * @param xSheet
	 * @param newName
	 * @return true wenn rename okay
	 */

	public boolean reNameSheet(XSpreadsheet xSheet, String newName) {
		boolean renameOk = false;
		XNamed xNamed = Lo.qi(XNamed.class, xSheet);

		if (xNamed != null) {
			xNamed.setName(newName);
			renameOk = true;
		}
		return renameOk;
	}

	/**
	 * @param sheetName
	 * @return null when not found
	 */
	public XSpreadsheet findByName(String sheetName) {
		checkNotNull(sheetName);
		XSpreadsheet foundSpreadsheet = null;
		XSpreadsheets sheets = getSheets();

		if (sheets != null) {
			try {
				if (sheets.hasByName(sheetName)) {
					Any currentDoc = (Any) sheets.getByName(sheetName);
					foundSpreadsheet = (XSpreadsheet) currentDoc.getObject();
				}
			} catch (NoSuchElementException | WrappedTargetException e) {
				// ignore
			}
		}
		return foundSpreadsheet;
	}

	/**
	 * @param sheetName
	 * @return the index of Sheet by name. -1 when not found
	 */
	public int getIdxByName(String sheetName) {
		int sheetPosition = -1;
		XSpreadsheet xSpreadsheet = findByName(sheetName);
		if (xSpreadsheet != null) {
			sheetPosition = TurnierSheet.from(xSpreadsheet, currentSpreadsheet).getSheetPosition();
		}
		return sheetPosition;
	}

	// return the spreadsheet with the specified index (0-based)
	public XSpreadsheet getSheetByIdx(int index) {
		XSpreadsheets sheets = getSheets();
		XSpreadsheet sheet = null;
		try {
			XIndexAccess xSheetsIdx = Lo.qi(XIndexAccess.class, sheets);
			// must convert since XSpreadsheet is a named container
			sheet = Lo.qi(XSpreadsheet.class, xSheetsIdx.getByIndex(index));
		} catch (Exception e) {
			logger.error(String.format("Could not access spreadsheet: %d", index));
		}
		return sheet;
	}

	public int getAnzSheets() {
		XSpreadsheets sheets = getSheets();
		return sheets.getElementNames().length;
	}

	/**
	 * mit empty list
	 */
	public void removeAllSheetsExclude() {
		removeAllSheetsExclude(new String[] {});
	}

	public void removeAllSheetsExclude(String sheetNameNotToRemove) {
		removeAllSheetsExclude(new String[] { sheetNameNotToRemove });
	}

	public void removeAllSheetsExclude(String[] sheetNamesNotToRemove) {
		XSpreadsheets sheets = getSheets();
		List<String> sheetNamesNotToRemoveList = java.util.Arrays.asList(sheetNamesNotToRemove);

		List<String> notToRemoveVorhanden = sheetNamesNotToRemoveList.stream()
				.filter(shName -> findByName(shName) != null).toList();

		// Mindestens ein Sheet muss stehen bleiben
		if (notToRemoveVorhanden.isEmpty()) {
			notToRemoveVorhanden = java.util.Arrays.asList("leer");
			newIfNotExist("leer", (short) 1);
		}

		for (String sheetName : sheets.getElementNames()) {
			if (!notToRemoveVorhanden.contains(sheetName)) {
				removeSheet(sheetName);
			}
		}
	}

	public void removeSheet(String sheetName) {
		checkNotNull(sheetName);
		XSpreadsheets sheets = getSheets();
		try {
			sheets.removeByName(sheetName);
		} catch (NoSuchElementException | WrappedTargetException e) {
			// ignore
		}
		SheetMetadataHelper.bereinigeVerwaisteMetadaten(currentSpreadsheet.getWorkingSpreadsheetDocument());
	}

	public void entferneLeeresDefaultSheetWennMoeglich(String neuErstelltesSheetName) {
		checkNotNull(neuErstelltesSheetName);
		XSpreadsheets sheets = getSheets();
		String[] sheetNamen = sheets.getElementNames();
		if (sheetNamen.length != 2) {
			return;
		}

		for (String sheetName : sheetNamen) {
			if (neuErstelltesSheetName.equals(sheetName)) {
				continue;
			}
			XSpreadsheet kandidat = findByName(sheetName);
			if (kandidat == null || !istSheetInhaltlichLeer(kandidat)) {
				continue;
			}
			try {
				removeSheet(sheetName);
				logger.debug("Leeres Default-Sheet '{}' entfernt", sheetName);
			} catch (java.lang.RuntimeException e) {
				logger.warn("Leeres Default-Sheet '{}' konnte nicht entfernt werden: {}", sheetName,
						e.getMessage());
			}
		}
	}

	private boolean istSheetInhaltlichLeer(XSpreadsheet sheet) {
		XCellRangesQuery query = Lo.qi(XCellRangesQuery.class, sheet);
		if (query == null) {
			return false;
		}
		short inhaltsFlags = (short) (CellFlags.VALUE | CellFlags.DATETIME | CellFlags.STRING
				| CellFlags.ANNOTATION | CellFlags.FORMULA | CellFlags.OBJECTS);
		XSheetCellRanges ranges = query.queryContentCells(inhaltsFlags);
		return ranges == null || ranges.getRangeAddresses().length == 0;
	}

	public XSpreadsheet newIfNotExist(String sheetName, int pos) {
		return newIfNotExist(sheetName, (short) pos, null);
	}

	public XSpreadsheet newIfNotExist(String sheetName, short pos) {
		return newIfNotExist(sheetName, pos, null);
	}

	public XSpreadsheet newIfNotExist(String sheetName, short pos, String tabColor) {
		checkNotNull(sheetName);
		XSpreadsheet currSpreadsheet = null;
		XSpreadsheets sheets = getSheets();

		if (sheets != null) {
			if (!sheets.hasByName(sheetName)) {
				sheets.insertNewByName(sheetName, pos);

				if (tabColor != null) {
					currSpreadsheet = findByName(sheetName);
					setTabColor(currSpreadsheet, tabColor);
				}
			}
			currSpreadsheet = findByName(sheetName);
		}
		return currSpreadsheet;
	}

	/**
	 * @return null wenn kein getCurrentSpreadsheetDocument
	 */

	public XSpreadsheets getSheets() {
		checkNotNull(currentSpreadsheet, "currentSpreadsheet==null");
		checkNotNull(currentSpreadsheet.getWorkingSpreadsheetDocument(), "WorkingSpreadsheetDocument==null");

		return currentSpreadsheet.getWorkingSpreadsheetDocument().getSheets();
	}

	public XCell setNumberValueInCell(NumberCellValue numberCellValue) {
		checkNotNull(numberCellValue);
		XCell xCell = setValInCell(numberCellValue.getSheet(), numberCellValue.getPos(), numberCellValue.getValue());
		handleAbstractCellValue(numberCellValue, xCell);
		return xCell;
	}

	public XCell setValInCell(XSpreadsheet sheet, Position pos, int val) {
		return setValInCell(sheet, pos, (double) val);
	}

	public XCell setValInCell(XSpreadsheet sheet, Position pos, double val) {
		checkNotNull(sheet, "Sheet = null");
		checkNotNull(pos);
		XCell xCell = null;
		try {
			xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());
			xCell.setValue(val);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return xCell;
	}

	public XCell setValInCell(XSpreadsheet sheet, Position pos, NumberCellValue cellValue) {
		checkNotNull(sheet);
		checkNotNull(pos);
		return setValInCell(sheet, pos, cellValue.getValue());
	}

	public XCell setFormulaInCell(StringCellValue stringVal) {
		checkNotNull(stringVal);

		XCell xCell = null;
		xCell = setFormulaInCell(stringVal.getSheet(), stringVal.getPos(), stringVal.getValue());

		handleAbstractCellValue(stringVal, xCell);
		return xCell;
	}

	public XCell setFormulaInCell(XSpreadsheet sheet, Position pos, String formula) {
		checkNotNull(sheet);
		checkNotNull(pos);
		checkNotNull(formula);

		if (formula.isBlank()) {
			logger.warn("setFormulaInCell: leere Formel bei {}", pos);
			return null;
		}

		XCell xCell = null;
		try {
			xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());

			formula = formula.trim();
			xCell.setFormula(formula.startsWith("=") ? formula : "=" + formula);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return xCell;
	}

	/**
	 * Schreibt ein Formel-Array in einem einzigen UNO-Call in den angegebenen Bereich
	 * (statt zellenweise per {@link #setFormulaInCell}). Wie dort wird ein fehlendes
	 * führendes {@code =} automatisch ergänzt – {@link XCellRangeFormula#setFormulaArray}
	 * schreibt einen String ohne {@code =} sonst als reinen Text statt als Formel.
	 * Leere Strings bleiben leer (keine Formel für diese Zelle).
	 *
	 * @param sheet    Tabellenblatt
	 * @param rangePos Zielbereich, Dimension muss zu {@code formulas} passen
	 * @param formulas Formel-Strings je Zeile/Spalte, mit oder ohne führendes {@code =}
	 */
	public void setFormulaArrayInRange(XSpreadsheet sheet, RangePosition rangePos, String[][] formulas) {
		checkNotNull(sheet);
		checkNotNull(rangePos);
		checkNotNull(formulas);

		String[][] formelnMit = new String[formulas.length][];
		for (int zeile = 0; zeile < formulas.length; zeile++) {
			String[] quellZeile = formulas[zeile];
			String[] zielZeile = new String[quellZeile.length];
			for (int spalte = 0; spalte < quellZeile.length; spalte++) {
				String formel = quellZeile[spalte];
				zielZeile[spalte] = StringUtils.isBlank(formel) || formel.startsWith("=") ? formel : "=" + formel;
			}
			formelnMit[zeile] = zielZeile;
		}

		try {
			XCellRange xCellRange = sheet.getCellRangeByPosition(rangePos.getStartSpalte(), rangePos.getStartZeile(),
					rangePos.getEndeSpalte(), rangePos.getEndeZeile());
			XCellRangeFormula xRangeFormula = Lo.qi(XCellRangeFormula.class, xCellRange);
			xRangeFormula.setFormulaArray(formelnMit);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
	}

	/**
	 * Liest die Formeln eines Bereichs in einem einzigen UNO-Call – Gegenstück zu
	 * {@link #setFormulaArrayInRange}. Formelzellen liefern ihre Formel mit führendem {@code =},
	 * Wertzellen ihren Inhalt als Text, leere Zellen einen leeren String.
	 *
	 * @return Formel-Strings je Zeile/Spalte, leeres Array bei ungültigem Bereich
	 */
	public String[][] getFormulaArrayFromRange(XSpreadsheet sheet, RangePosition rangePos) {
		checkNotNull(sheet);
		checkNotNull(rangePos);
		try {
			XCellRange xCellRange = sheet.getCellRangeByPosition(rangePos.getStartSpalte(), rangePos.getStartZeile(),
					rangePos.getEndeSpalte(), rangePos.getEndeZeile());
			return Lo.qi(XCellRangeFormula.class, xCellRange).getFormulaArray();
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
			return new String[0][0];
		}
	}

	/**
	 * Prüft einen Zellbereich (nach einem vorangegangenen {@code calculateAll()}) auf Formel-
	 * Berechnungsfehler – z.B. {@code #NAME?}, wenn eine PTM-Add-in-Funktion in dieser
	 * LibreOffice-Installation nicht aufgelöst werden kann – und wirft dann eine sprechende,
	 * übersetzte {@link GenerateException} statt den Fehler unbemerkt zu lassen, sodass er
	 * erst als schwer verständlicher Folgefehler (z.B. NullPointerException beim Auswerten
	 * angeblich leerer Zellen) an anderer Stelle sichtbar wird. Turniersystem-unabhängig
	 * nutzbar von jedem Aufrufer, der Formeln schreibt und danach neu berechnet.
	 *
	 * @param sheet    Tabellenblatt
	 * @param rangePos zu prüfender Bereich
	 * @throws GenerateException wenn mindestens eine Zelle im Bereich einen Berechnungsfehler hat
	 */
	public void pruefeBereichAufFormelFehler(XSpreadsheet sheet, RangePosition rangePos) throws GenerateException {
		checkNotNull(sheet);
		checkNotNull(rangePos);

		try {
			for (int zeile = rangePos.getStartZeile(); zeile <= rangePos.getEndeZeile(); zeile++) {
				for (int spalte = rangePos.getStartSpalte(); spalte <= rangePos.getEndeSpalte(); spalte++) {
					XCell xCell = sheet.getCellByPosition(spalte, zeile);
					if (xCell != null && xCell.getError() != 0) {
						throw new GenerateException(I18n.get("sheethelper.fehler.formelfehler"));
					}
				}
			}
		} catch (IndexOutOfBoundsException e) {
			throw new java.lang.IllegalArgumentException("rangePos liegt außerhalb des Sheet-Bereichs: " + rangePos, e);
		}
	}

	public String getFormulaFromCell(XSpreadsheet sheet, Position pos) {
		checkNotNull(sheet);
		checkNotNull(pos);
		String ret = null;

		XCell xCell = null;
		try {
			xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());
			ret = xCell.getFormula();
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return ret;
	}

	/**
	 * nur die Zelle formatieren
	 *
	 * @param cellVal
	 * @return
	 */
	public XCell setFormatInCell(AbstractCellValueWithSheet<?, ?> cellVal) {
		checkNotNull(cellVal);
		checkNotNull(cellVal.getSheet());
		checkNotNull(cellVal.getPos());

		XCell xCell = null;
		try {
			xCell = cellVal.getSheet().getCellByPosition(cellVal.getPos().getSpalte(), cellVal.getPos().getZeile());
			handleAbstractCellValue(cellVal, xCell);
		} catch (IndexOutOfBoundsException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
		}
		return xCell;
	}

	// StringCellValue
	public XCell setStringValueInCell(StringCellValue stringVal) {
		checkNotNull(stringVal);
		XCell xCell = null;
		xCell = setStringValueInCell(stringVal.getSheet(), stringVal.getPos(), stringVal.getValue(),
				stringVal.isUeberschreiben());
		handleAbstractCellValue(stringVal, xCell);

		return xCell;
	}

	private void handleAbstractCellValue(AbstractCellValueWithSheet<?, ?> cellVal, XCell xCell) {
		checkNotNull(cellVal);
		checkNotNull(xCell);

		// zellen merge ?
		if (cellVal.getPos() != null && cellVal.getEndPosMerge() != null) {
			mergeRange(cellVal.getSheet(), RangePosition.from(cellVal.getPos(), cellVal.getEndPosMerge()));
		}

		// kommentar ?
		if (cellVal.getPos() != null && cellVal.hasComment()) {
			setCommentInCell(cellVal.getSheet(), xCell, cellVal.getComment());
		}

		// fill
		if (cellVal.getFillAuto() != null) {
			FillAutoPosition fillAuto = cellVal.getFillAuto();
			fillAuto(cellVal.getSheet(), RangePosition.from(cellVal.getPos(), cellVal.getFillAuto()),
					fillAuto.getFillDirection());
		}

		// Achtung: reihenfolge nicht ändern !
		// 1. Spalte Properties ?
		if (!cellVal.getColumnProperties().isEmpty()) {
			setColumnProperties(cellVal.getSheet(), cellVal.getPos().getSpalte(), cellVal.getColumnProperties());
		}

		// 2. zeile Properties ?
		if (!cellVal.getRowProperties().isEmpty()) {
			setRowProperties(cellVal.getSheet(), cellVal.getPos().getZeile(), cellVal.getRowProperties());
		}

		// 3. Zellen Properties ?
		if (!cellVal.getCellProperties().isEmpty()) {
			XPropertySet xPropSetCell = getCellPropertySet(xCell);
			setProperties(xPropSetCell, cellVal.getCellProperties());
		}
	}

	public void fillAuto(XSpreadsheet sheet, RangePosition rangePos, FillDirection fillDirection) {
		try {
			XCellRange xCellRange = sheet.getCellRangeByPosition(rangePos.getStartSpalte(), rangePos.getStartZeile(),
					rangePos.getEndeSpalte(), rangePos.getEndeZeile());
			XCellSeries xCellSeries = Lo.qi(XCellSeries.class, xCellRange);
			// fillAuto(com.sun.star.sheet.FillDirection arg0, int arg1);
			// nFillDirection	specifies the direction to fill the rows/columns of the range.
			// nSourceCount	contains the number of cells in each row/column used to constitute the fill algorithm.
			xCellSeries.fillAuto(fillDirection, 1);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
	}

	/**
	 * for Junit Mock
	 */
	@VisibleForTesting
	<C> C queryInterface(Class<C> clazz, Object arg) {
		return Lo.qi(clazz, arg);
	}

	/**
	 * @param sheet
	 * @param spalte,column, 0 = erste spalte = A
	 * @param zeile,row, 0 = erste zeile
	 * @param ueberschreiben, true = dann wird der vorhandene inhalt überschrieben, false = nur wenn leer dann wert schreiben. <br>
	 * leer = null, leer string, oder nur leerzeichen
	 * @return XCell
	 */
	@VisibleForTesting
	XCell setStringValueInCell(XSpreadsheet sheet, Position pos, String val, boolean ueberschreiben) {
		checkNotNull(sheet);
		checkNotNull(pos);
		checkNotNull(val);

		XCell xCell = null;
		try {
			xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());
			XText xText = queryInterface(XText.class, xCell);
			if (ueberschreiben || StringUtils.isBlank(xText.getString())) {
				xText.setString(val);
			}
		} catch (IndexOutOfBoundsException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
		}
		return xCell;
	}

	public Integer getIntFromCell(ISheet iSheet, Position pos) throws GenerateException {
		return getIntFromCell(checkNotNull(iSheet).getXSpreadSheet(), pos);
	}

	/**
	 * @param sheet
	 * @param spalte,column, 0 = erste spalte = A
	 * @param zeile,row, 0 = erste zeile
	 * @return -1 when not found
	 */
	public Integer getIntFromCell(XSpreadsheet sheet, Position pos) {
		checkNotNull(sheet);
		checkNotNull(pos);

		// Convert a String to an int, returning a default value if the conversion fails.
		return NumberUtils.toInt(getTextFromCell(sheet, pos), -1);
	}

	/**
	 * @param sheet
	 * @param spalte,column, 0 = erste spalte = A
	 * @param zeile,row, 0 = erste zeile
	 * @return timed textval, null when not found
	 */
	public String getTextFromCell(XSpreadsheet sheet, Position pos) {
		checkNotNull(sheet);
		checkNotNull(pos);

		XText xText = getXTextFromCell(sheet, pos);
		if (xText != null && xText.getString() != null) {
			return xText.getString().trim();
		}
		return null;
	}

	public XText getXTextFromCell(XSpreadsheet sheet, Position pos) {
		checkNotNull(sheet);
		checkNotNull(pos);

		XText xText = null;
		try {
			XCell xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());
			xText = Lo.qi(XText.class, xCell);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return xText;
	}

	public String getAddressFromCellAsString(XCell xCell) {
		checkNotNull(xCell);

		XCellAddressable xCellAddr = Lo.qi(XCellAddressable.class, xCell);
		CellAddress aAddress = xCellAddr.getCellAddress();
		return getAddressFromColumnRow(Position.from(aAddress.Column, aAddress.Row));
	}

	/**
	 * @param column = spalte, erste spalte = 0
	 * @param row = zeile, erste zeile = 0
	 * @return "A2"
	 */
	public String getAddressFromColumnRow(Position pos) {
		checkNotNull(pos);
		try {
			XFunctionAccess xFuncAcc = currentSpreadsheet.createInstanceMCF(XFunctionAccess.class,
					"com.sun.star.sheet.FunctionAccess");
			// https://wiki.openoffice.org/wiki/Documentation/How_Tos/Calc:_ADDRESS_function
			// put the data in a array
			Object[] data = { pos.getRow() + 1, pos.getColumn() + 1, 4, 1 };
			Object addressString = xFuncAcc.callFunction("ADDRESS", data);
			if (addressString != null) {
				return addressString.toString();
			}
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}
		return null;
	}

	/**
	 * @see TurnierSheet.from(xSheet, currentSpreadsheet).setActiv()
	 * @param spreadsheet
	 */

	public void setActiveSheet(XSpreadsheet spreadsheet) {
		TurnierSheet.from(spreadsheet, currentSpreadsheet).setActiv();
	}

	/**
	 * 1. in google nach begriff "color chooser" suchen. -> Color chooser verwenden, hex code ohne #<br>
	 * 2. Color chooser in Zelle verwenden-> hex code kopieren <br>
	 *
	 * @see TurnierSheet.from(xSheet, currentSpreadsheet).tabColor
	 * @param xSheet
	 * @param hex, 6 stellige farbcode, ohne # oder sonstige vorzeichen !
	 */

	public void setTabColor(XSpreadsheet xSheet, String hex) {
		TurnierSheet.from(xSheet, currentSpreadsheet).tabColor(hex);
	}

	/**
	 * 1. in google nach begriff "color chooser" suchen. -> Color chooser verwenden, hex code ohne #<br>
	 * 2. Color chooser in Zelle verwenden-> hex code kopieren und <br>
	 * setTabColor(XSpreadsheet xSheet, String hex) verwenden <br>
	 * <br>
	 * Property TabColor in Sheet <br>
	 * list of properties <br>
	 * https://api.libreoffice.org/docs/idl/ref/servicecom_1_1sun_1_1star_1_1sheet_1_1Spreadsheet.html#details
	 *
	 * @param xSheet
	 * @param color int val. convert from hex z.b. Integer.valueOf(0x003399), Integer.parseInt("003399", 16)
	 */
	@Deprecated(since = "01.04.2023")
	public void setTabColor(XSpreadsheet xSheet, int color) {
		TurnierSheet.from(xSheet, currentSpreadsheet).tabColor(color);
	}

	public XCellRange mergeRange(XSpreadsheet sheet, RangePosition rangePosition) {
		XCellRange xCellRange = null;
		try {
			xCellRange = sheet.getCellRangeByPosition(rangePosition.getStartSpalte(), rangePosition.getStartZeile(),
					rangePosition.getEndeSpalte(), rangePosition.getEndeZeile());
			XMergeable xMerge = Lo.qi(com.sun.star.util.XMergeable.class, xCellRange);
			xMerge.merge(true);
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return xCellRange;
	}

	// zeile
	public Object getRow(XSpreadsheet sheet, int zeile) {
		checkNotNull(sheet);
		Object aColumnObj = null;
		try {
			// spalte, zeile
			XCellRange xCellRange = sheet.getCellRangeByPosition(0, zeile, 1, zeile);
			XColumnRowRange xColRowRange = Lo.qi(XColumnRowRange.class, xCellRange);
			XTableRows rows = xColRowRange.getRows();
			aColumnObj = rows.getByIndex(0);
		} catch (IndexOutOfBoundsException | WrappedTargetException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
		}
		return aColumnObj;
	}

	// spalte
	public Object getColumn(XSpreadsheet sheet, int spalte) {
		checkNotNull(sheet);
		Object aColumnObj = null;
		try {
			// spalte, zeile
			XCellRange xCellRange = sheet.getCellRangeByPosition(spalte, 0, spalte, 1);
			XColumnRowRange xColRowRange = Lo.qi(XColumnRowRange.class, xCellRange);
			XTableColumns columns = xColRowRange.getColumns();
			aColumnObj = columns.getByIndex(0);
		} catch (IndexOutOfBoundsException | WrappedTargetException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
		}
		return aColumnObj;
	}

	public XPropertySet setRowProperties(XSpreadsheet sheet, int spalte, RowProperties properties) {
		checkNotNull(sheet);
		checkNotNull(properties);
		XPropertySet xPropSet = getRowPropertySet(sheet, spalte);
		setProperties(xPropSet, properties);
		return xPropSet;
	}

	// zeile
	public XPropertySet setRowProperty(XSpreadsheet sheet, int zeile, String key, Object val) {
		XPropertySet xPropSet = getRowPropertySet(sheet, zeile);
		if (xPropSet != null) {
			setProperty(xPropSet, key, val);
		}
		return xPropSet;
	}

	// zeile
	public XPropertySet getRowPropertySet(XSpreadsheet sheet, int zeile) {
		checkNotNull(sheet);
		Object aRowObj = getRow(sheet, zeile);
		XPropertySet xPropSet = null;
		if (aRowObj != null) {
			xPropSet = Lo.qi(XPropertySet.class, aRowObj);
		}
		return xPropSet;
	}

	public XPropertySet setColumnProperties(ISheet sheet, int spalte, ColumnProperties properties)
			throws GenerateException {
		return setColumnProperties(checkNotNull(sheet).getXSpreadSheet(), spalte, properties);
	}

	// ColumnProperties
	public XPropertySet setColumnProperties(XSpreadsheet sheet, int spalte, ColumnProperties properties) {
		checkNotNull(sheet);
		checkNotNull(properties);
		XPropertySet xPropSet = getColumnPropertySet(sheet, spalte);
		setProperties(xPropSet, properties);
		return xPropSet;
	}

	// spalte
	public XPropertySet setColumnProperty(XSpreadsheet sheet, int spalte, String key, Object val) {
		checkNotNull(sheet);
		XPropertySet xPropSet = getColumnPropertySet(sheet, spalte);
		if (xPropSet != null) {
			setProperty(xPropSet, key, val);
		}
		return xPropSet;
	}

	// spalte
	public XPropertySet getColumnPropertySet(XSpreadsheet sheet, int spalte) {
		checkNotNull(sheet);
		Object aColumnObj = getColumn(sheet, spalte);
		XPropertySet xPropSet = null;
		if (aColumnObj != null) {
			xPropSet = Lo.qi(XPropertySet.class, aColumnObj);
		}
		return xPropSet;
	}

	public void setProperties(XPropertySet xPropSet, CellProperties properties) {
		properties.forEach((key, value) -> setProperty(xPropSet, key, value));

		// Sonderbehandelung fuer NumberFormat, analog XPropertyHelper#setProperties: userNumberFormat
		// wird nicht in die Property-Map eingetragen, sondern muss erst per NumberFormatHelper in
		// einen Format-Index im Dokument aufgeloest werden.
		if (properties.getUserNumberFormat() != null) {
			int idx = NumberFormatHelper.from(currentSpreadsheet.getWorkingSpreadsheetDocument())
					.getIdx(properties.getUserNumberFormat());
			if (idx > -1) {
				setProperty(xPropSet, ICommonProperties.NUMBERFORMAT, Integer.valueOf(idx));
			}
		}
	}

	public void setProperties(XPropertySet xPropSet, Map<String, Object> properties) {
		properties.forEach((key, value) -> setProperty(xPropSet, key, value));
	}

	public void setProperty(XPropertySet xPropSet, String key, Object val) {
		checkNotNull(key);
		checkNotNull(val);
		checkNotNull(xPropSet);

		try {
			xPropSet.setPropertyValue(key, val);
		} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			logger.error(MessageFormat.format("Property ''{0}'' = ''{1}''\r{2}", key, val, e.getMessage()), e);
		}
	}

	/**
	 * example properties <br>
	 *
	 * @see #setPropertyInCell(XSpreadsheet, Position, String, Object)
	 * @param sheet
	 * @param pos
	 * @param name
	 * @param val
	 * @return xcellrange, null when error
	 */

	public XCellRange setPropertyInRange(XSpreadsheet sheet, RangePosition pos, String key, Object val) {
		checkNotNull(sheet);
		checkNotNull(pos);
		checkNotNull(key);
		checkNotNull(val);
		CellProperties properties = CellProperties.from();
		properties.put(key, val);
		return setPropertiesInRange(sheet, pos, properties);
	}

	public XCellRange setPropertiesInRange(ISheet iSheet, RangePosition pos, CellProperties properties)
			throws GenerateException {
		return setPropertiesInRange(checkNotNull(iSheet).getXSpreadSheet(), pos, properties);
	}

	public XCellRange setPropertiesInRange(XSpreadsheet sheet, RangePosition pos, CellProperties properties) {
		checkNotNull(sheet);
		checkNotNull(pos);
		checkNotNull(properties);

		XCellRange xCellRange = null;
		try {
			// // spalte, zeile,spalte, zeile
			xCellRange = sheet.getCellRangeByPosition(pos.getStartSpalte(), pos.getStartZeile(), pos.getEndeSpalte(),
					pos.getEndeZeile());

			XPropertySet xPropSet = Lo.qi(XPropertySet.class, xCellRange);
			setProperties(xPropSet, properties);
		} catch (IndexOutOfBoundsException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
		}
		return xCellRange;
	}

	/**
	 * Setzt eine Property auf mehrere Bereiche in einem einzigen UNO-Call.
	 * <p>
	 * Wird intern als {@code com.sun.star.sheet.SheetCellRanges}-Multi-Range
	 * zusammengefasst – statt N Einzelaufrufe gibt es genau eins.
	 * Für {@code TableBorder2} u.ä. wirkt die Property pro Sub-Range
	 * (jeder Sub-Range erhält Außen-/Innenrahmen separat).
	 */
	public void setPropertyInMultipleRanges(ISheet iSheet, List<RangePosition> ranges, String key, Object val)
			throws GenerateException {
		checkNotNull(iSheet);
		checkNotNull(ranges);
		checkNotNull(key);
		checkNotNull(val);
		if (ranges.isEmpty()) {
			return;
		}

		XSpreadsheet xSheet = iSheet.getXSpreadSheet();
		short sheetIdx;
		try {
			RangePosition any = ranges.get(0);
			XCellRange rng = xSheet.getCellRangeByPosition(any.getStartSpalte(), any.getStartZeile(),
					any.getEndeSpalte(), any.getEndeZeile());
			sheetIdx = Lo.qi(XCellRangeAddressable.class, rng).getRangeAddress().Sheet;
		} catch (IndexOutOfBoundsException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
			return;
		}

		XSpreadsheetDocument doc = iSheet.getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
		XMultiServiceFactory factory = Lo.qi(XMultiServiceFactory.class, doc);
		if (factory == null) {
			logger.error("XMultiServiceFactory==null in setPropertyInMultipleRanges");
			return;
		}

		XSheetCellRanges multiRange;
		try {
			multiRange = Lo.qi(XSheetCellRanges.class,
					factory.createInstance("com.sun.star.sheet.SheetCellRanges"));
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
			return;
		}
		XSheetCellRangeContainer container = Lo.qi(XSheetCellRangeContainer.class, multiRange);
		for (RangePosition pos : ranges) {
			container.addRangeAddress(new CellRangeAddress(sheetIdx, pos.getStartSpalte(),
					pos.getStartZeile(), pos.getEndeSpalte(), pos.getEndeZeile()), false);
		}

		try {
			Lo.qi(XPropertySet.class, multiRange).setPropertyValue(key, val);
		} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			logger.error(MessageFormat.format("Property ''{0}'' = ''{1}''\r{2}", key, val, e.getMessage()), e);
		}
	}

	/**
	 * Ob zwei Blatt-Referenzen desselben Dokuments dasselbe Blatt meinen. Nicht über Objektidentität
	 * ({@code UnoRuntime.areSame}): Calc liefert z.&nbsp;B. bei {@code XSpreadsheetView.getActiveSheet()} bei jedem Aufruf
	 * ein neues Blatt-Objekt ({@code sc/source/ui/unoobj/viewuno.cxx}, {@code ScTabViewObj::getActiveScSheet}).
	 * Maßgeblich ist daher der Blattindex.
	 */
	public static boolean istGleichesBlatt(XSpreadsheet erstes, XSpreadsheet zweites) {
		XCellRangeAddressable erstesBlatt = Lo.qi(XCellRangeAddressable.class, erstes);
		XCellRangeAddressable zweitesBlatt = Lo.qi(XCellRangeAddressable.class, zweites);
		return erstesBlatt != null && zweitesBlatt != null
				&& erstesBlatt.getRangeAddress().Sheet == zweitesBlatt.getRangeAddress().Sheet;
	}

	/**
	 * Letzte Zeile (0-basiert) des Blatts, die Inhalt trägt. Calc ermittelt das über {@code GetTableArea} nur aus
	 * Zellinhalten, reine Formatierung zählt nicht ({@code sc/source/ui/unoobj/cursuno.cxx},
	 * {@code ScCellCursorObj::gotoEndOfUsedArea}). Ersetzt feste Lesegrenzen, die große Blätter abschneiden.
	 *
	 * @return letzte belegte Zeile, {@code 0} bei leerem Blatt
	 */
	public static int letzteBelegteZeile(XSpreadsheet sheet) {
		XSheetCellCursor cursor = sheet.createCursor();
		Lo.qi(XUsedAreaCursor.class, cursor).gotoEndOfUsedArea(false);
		return Lo.qi(XCellRangeAddressable.class, cursor).getRangeAddress().EndRow;
	}

	/**
	 * Färbt Zeilen im angegebenen Bereich abwechselnd direkt (nicht via bedingte Formatierung).<br>
	 * Gerade Zeilen (ROW()-basiert, 1-indiziert) erhalten {@code geradeFarbe}, ungerade {@code ungeradeFarbe}.
	 * Bereits korrekt gefärbte Zeilengruppen bleiben unangetastet.
	 *
	 * @param iSheet        Ziel-Sheet
	 * @param range         Zielbereich
	 * @param geradeFarbe   Farbe für gerade Zeilennummern (ROW()-basiert, 1-indiziert)
	 * @param ungeradeFarbe Farbe für ungerade Zeilennummern
	 */
	public static void faerbeZeilenAbwechselnd(ISheet iSheet, RangePosition range,
			int geradeFarbe, int ungeradeFarbe) throws GenerateException {
		faerbeZeilenAbwechselnd(iSheet.getXSpreadSheet(), iSheet.getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
				range, geradeFarbe, ungeradeFarbe);
	}

	/**
	 * Wie {@link #faerbeZeilenAbwechselnd(ISheet, RangePosition, int, int)}, für Blätter ohne {@link ISheet}, etwa in
	 * einem selbst erzeugten Dokument.
	 *
	 * @param doc Dokument, zu dem {@code xSheet} gehört
	 */
	public static void faerbeZeilenAbwechselnd(XSpreadsheet xSheet, XSpreadsheetDocument doc, RangePosition range,
			int geradeFarbe, int ungeradeFarbe) {
		for (ZebraTeil teil : zebraTeile(xSheet, doc, range, geradeFarbe, ungeradeFarbe)) {
			if (!hatHintergrund(teil)) {
				setzeHintergrund(teil);
			}
		}
	}

	/**
	 * Prüft rein lesend, ob {@link #faerbeZeilenAbwechselnd} im Bereich etwas schreiben müsste.
	 * <p>
	 * Pro Farbe genügt ein Lesezugriff auf einen Multi-Range-Container, unabhängig von der
	 * Zeilenanzahl. Ein nicht nutzbarer Bereich oder ein bereits geschlossenes Dokument gilt als
	 * nicht reparaturbedürftig, weil auch das Färben dort nichts schreiben würde.
	 *
	 * @return {@code true}, wenn mindestens eine Zeilengruppe nicht die Soll-Farbe hat
	 */
	public static boolean brauchtZebraReparatur(ISheet iSheet, RangePosition range,
			int geradeFarbe, int ungeradeFarbe) throws GenerateException {
		try {
			return zebraTeile(iSheet.getXSpreadSheet(), iSheet.getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
					range, geradeFarbe, ungeradeFarbe).stream()
					.anyMatch(teil -> !hatHintergrund(teil));
		} catch (DisposedException e) {
			logger.debug("Zebra-Prüfung übersprungen: Dokument bereits geschlossen", e);
			return false;
		}
	}

	/** Alle Zeilen einer Farbe im Zebra-Bereich als ein Multi-Range samt Soll-Farbe. */
	private record ZebraTeil(XSheetCellRanges ranges, int sollFarbe) {
	}

	/**
	 * Zerlegt den Bereich in die Zeilengruppen für gerade und ungerade Zeilennummern.
	 * Einzige Stelle, die die Zuordnung Zeile → Farbe festlegt.
	 *
	 * @return nicht-leere Zeilengruppen; leer, wenn der Bereich nicht nutzbar ist
	 */
	private static List<ZebraTeil> zebraTeile(XSpreadsheet xSheet, XSpreadsheetDocument doc, RangePosition range,
			int geradeFarbe, int ungeradeFarbe) {
		int startSpalte = range.getStartSpalte();
		int endSpalte = range.getEndeSpalte();
		int startZeile = range.getStartZeile();
		int endZeile = range.getEndeZeile();
		if (endZeile < startZeile) {
			return List.of();
		}

		short sheetIdx;
		try {
			XCellRange fullRange = xSheet.getCellRangeByPosition(startSpalte, startZeile, endSpalte, endZeile);
			sheetIdx = Lo.qi(XCellRangeAddressable.class, fullRange).getRangeAddress().Sheet;
		} catch (IndexOutOfBoundsException | IllegalArgumentException e) {
			logger.error(e.getMessage(), e);
			return List.of();
		} catch (DisposedException e) {
			logger.debug("Zebra-Formatierung übersprungen: Dokument bereits geschlossen", e);
			return List.of();
		} catch (RuntimeException e) {
			logger.warn("Zebra-Formatierung übersprungen: Zielbereich nicht nutzbar", e);
			return List.of();
		}

		XMultiServiceFactory factory = Lo.qi(XMultiServiceFactory.class, doc);
		if (factory == null) {
			logger.error("XMultiServiceFactory==null bei der Zebra-Formatierung");
			return List.of();
		}

		XSheetCellRanges geradeRanges;
		XSheetCellRanges ungeradeRanges;
		try {
			geradeRanges = Lo.qi(XSheetCellRanges.class,
					factory.createInstance("com.sun.star.sheet.SheetCellRanges"));
			ungeradeRanges = Lo.qi(XSheetCellRanges.class,
					factory.createInstance("com.sun.star.sheet.SheetCellRanges"));
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
			return List.of();
		}

		XSheetCellRangeContainer geradeContainer = Lo.qi(XSheetCellRangeContainer.class, geradeRanges);
		XSheetCellRangeContainer ungeradeContainer = Lo.qi(XSheetCellRangeContainer.class, ungeradeRanges);
		boolean hatGerade = false;
		boolean hatUngerade = false;
		for (int zeile = startZeile; zeile <= endZeile; zeile++) {
			// zeile ist 0-basiert; ROW()-Formel wäre zeile+1 (1-basiert)
			CellRangeAddress addr = new CellRangeAddress(sheetIdx, startSpalte, zeile, endSpalte, zeile);
			if ((zeile & 1) == 1) {
				geradeContainer.addRangeAddress(addr, false);
				hatGerade = true;
			} else {
				ungeradeContainer.addRangeAddress(addr, false);
				hatUngerade = true;
			}
		}

		var teile = new ArrayList<ZebraTeil>(2);
		if (hatGerade) {
			teile.add(new ZebraTeil(geradeRanges, geradeFarbe));
		}
		if (hatUngerade) {
			teile.add(new ZebraTeil(ungeradeRanges, ungeradeFarbe));
		}
		return teile;
	}

	/**
	 * {@code getPropertyValue("CellBackColor")} liefert bei durchgehend einheitlicher Farbe genau
	 * diese, bei gemischten Farben {@code -1}.
	 *
	 * @return {@code true}, wenn alle Zellen der Zeilengruppe die Soll-Farbe haben; bei einem
	 *         Lesefehler {@code false}, damit der Schreibpfad greift
	 */
	private static boolean hatHintergrund(ZebraTeil teil) {
		try {
			return Lo.qi(XPropertySet.class, teil.ranges()).getPropertyValue("CellBackColor") instanceof Integer istFarbe
					&& istFarbe == teil.sollFarbe();
		} catch (UnknownPropertyException | WrappedTargetException e) {
			logger.warn("Hintergrundfarbe konnte nicht gelesen werden", e);
			return false;
		}
	}

	private static void setzeHintergrund(ZebraTeil teil) {
		try {
			Lo.qi(XPropertySet.class, teil.ranges()).setPropertyValue("CellBackColor", teil.sollFarbe());
		} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}
	}

	/**
	 * @return xcell, null whenn error or not found
	 */
	public XCell setPropertyInCell(XSpreadsheet sheet, Position pos, String name, Object val) {
		checkNotNull(sheet);
		checkNotNull(pos);
		checkNotNull(name);
		checkNotNull(val);

		XCell xCell = null;
		try {
			xCell = sheet.getCellByPosition(pos.getSpalte(), pos.getZeile());
			XPropertySet xPropSet = Lo.qi(XPropertySet.class, xCell);
			xPropSet.setPropertyValue(name, val);
		} catch (IndexOutOfBoundsException | IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			logger.error(
					String.format("%n***** Fehler beim Property in Zelle:%s=%s *****%n%s", name, val, e.getMessage()),
					e);
		}
		return xCell;
	}

	public XPropertySet setColumnCellHoriJustify(XSpreadsheet sheet, Position pos, CellHoriJustify cellHoriJustify) {
		return setColumnCellHoriJustify(sheet, pos.getSpalte(), cellHoriJustify);
	}

	/*
	 * use setColumnProperties(sheet, spalte, ColumnProperties.from().setHoriJustify(cellHoriJustify));
	 *
	 * @deprecated
	 */
	@Deprecated(since = "01.40.2023")
	public XPropertySet setColumnCellHoriJustify(XSpreadsheet sheet, int spalte, CellHoriJustify cellHoriJustify) {
		checkNotNull(sheet);
		// HoriJustify ,VertJustify ,Orientation
		return setColumnProperties(sheet, spalte, ColumnProperties.from().setHoriJustify(cellHoriJustify));
	}

	public XPropertySet setColumnWidth(XSpreadsheet sheet, Position pos, int width) {
		checkNotNull(sheet);
		return setColumnWidth(sheet, pos.getSpalte(), width);
	}

	/**
	 * Achtung: LibreOffice ignoriert {@code width == 0} (die Spalte behält ihre Breite). Zum
	 * Ausblenden {@link #setColumnVisible(XSpreadsheet, int, boolean)} verwenden.
	 */
	public XPropertySet setColumnWidth(XSpreadsheet sheet, int spalte, int width) {
		checkNotNull(sheet);
		return setColumnProperty(sheet, spalte, "Width", Integer.valueOf(width));
	}

	/** Blendet eine Spalte ein bzw. aus (über {@code IsVisible}, da Breite 0 wirkungslos ist). */
	public XPropertySet setColumnVisible(XSpreadsheet sheet, int spalte, boolean sichtbar) {
		return setColumnProperty(sheet, spalte, ColumnProperties.ISVISIBLE, Boolean.valueOf(sichtbar));
	}

	/** Standard-Marge für optimale Spaltenbreite: 0,2 cm (200 × 1/100 mm). */
	public static final int OPTIMALE_BREITE_MARGE = 200;

	/** Standard-Marge für optimale Zeilenhöhe: 0,1 cm (100 × 1/100 mm). */
	public static final int OPTIMALE_HOEHE_MARGE = 100;

	/**
	 * Setzt die Spalte auf optimale Breite und addiert anschließend die angegebene Marge.
	 *
	 * @param sheet  das Sheet
	 * @param spalte Spaltenindex (0-basiert)
	 * @param marge  zusätzliche Breite in 1/100 mm (z. B. 200 = 2 mm = 0,2 cm)
	 */
	public void setOptimaleBreitePlusMarge(XSpreadsheet sheet, int spalte, int marge) {
		checkNotNull(sheet);
		var xPropSet = getColumnPropertySet(sheet, spalte);
		if (xPropSet == null) {
			return;
		}
		setProperty(xPropSet, "OptimalWidth", Boolean.TRUE);
		try {
			int breite = (int) xPropSet.getPropertyValue("Width");
			setProperty(xPropSet, "Width", Integer.valueOf(breite + marge));
		} catch (UnknownPropertyException | WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}
	}

	/**
	 * Setzt die Zeile auf optimale Höhe und addiert anschließend die angegebene Marge.
	 *
	 * @param sheet das Sheet
	 * @param zeile Zeilenindex (0-basiert)
	 * @param marge zusätzliche Höhe in 1/100 mm (z. B. 100 = 1 mm = 0,1 cm)
	 */
	public void setOptimaleHoehePlusMarge(XSpreadsheet sheet, int zeile, int marge) {
		checkNotNull(sheet);
		var xPropSet = getRowPropertySet(sheet, zeile);
		if (xPropSet == null) {
			return;
		}
		setProperty(xPropSet, "OptimalHeight", Boolean.TRUE);
		try {
			int hoehe = (int) xPropSet.getPropertyValue("Height");
			setProperty(xPropSet, "Height", Integer.valueOf(hoehe + marge));
		} catch (UnknownPropertyException | WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}
	}

	/**
	 * Setzt alle Spalten im Bereich [ersteSpalte..letzteSpalte] auf optimale Breite + Standard-Marge
	 * und alle Zeilen im Bereich [ersteZeile..letzteZeile] auf optimale Höhe + Standard-Marge.
	 *
	 * @param sheet        das Sheet
	 * @param ersteZeile   erste Zeile (0-basiert, inklusiv)
	 * @param letzteZeile  letzte Zeile (0-basiert, inklusiv)
	 * @param ersteSpalte  erste Spalte (0-basiert, inklusiv)
	 * @param letzteSpalte letzte Spalte (0-basiert, inklusiv)
	 */
	public void setOptimaleBreiteUndHoeheAlles(XSpreadsheet sheet,
			int ersteZeile, int letzteZeile, int ersteSpalte, int letzteSpalte) {
		checkNotNull(sheet);
		for (int spalte = ersteSpalte; spalte <= letzteSpalte; spalte++) {
			setOptimaleBreitePlusMarge(sheet, spalte, OPTIMALE_BREITE_MARGE);
		}
		for (int zeile = ersteZeile; zeile <= letzteZeile; zeile++) {
			setOptimaleHoehePlusMarge(sheet, zeile, OPTIMALE_HOEHE_MARGE);
		}
	}

	public XCell getCell(XSpreadsheet xSheet, Position pos) {
		checkNotNull(xSheet);
		checkNotNull(pos);
		return TurnierSheet.from(xSheet, currentSpreadsheet).getCell(pos);
	}

	/**
	 * @param xCell
	 * @param key
	 * @return null when not found
	 */

	public Object getCellProperty(XSpreadsheet xSheet, Position pos, String key) {
		checkNotNull(xSheet);
		checkNotNull(pos);
		checkNotNull(key);
		Object val = null;
		XCell cell = getCell(xSheet, pos);

		if (cell != null) {
			val = getCellProperty(cell, key);
		}

		return val;
	}

	/**
	 * @param xCell
	 * @param key
	 * @return null when not found
	 */
	public Object getCellProperty(XCell xCell, String key) {
		checkNotNull(xCell);
		checkNotNull(key);
		Object val = null;
		XPropertySet cellPropertySet = getCellPropertySet(xCell);
		try {
			val = cellPropertySet.getPropertyValue(key);
		} catch (UnknownPropertyException | WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}
		return val;
	}

	public XPropertySet getCellPropertySet(XCell xCell) {
		checkNotNull(xCell);
		return Lo.qi(XPropertySet.class, xCell);
	}

	public void setCommentInCell(XSpreadsheet xSheet, Position pos, String text) {
		XCell xCell = getCell(xSheet, pos);
		if (xCell != null) {
			setCommentInCell(xSheet, xCell, text);
		}
	}

	public void setCommentInCell(XSpreadsheet xSheet, XCell xCell, String text) {
		checkNotNull(xSheet);
		checkNotNull(text);
		checkNotNull(xCell);

		// create the CellAddress struct
		XCellAddressable xCellAddr = Lo.qi(XCellAddressable.class, xCell);
		CellAddress aAddress = xCellAddr.getCellAddress();

		// insert an annotation
		XSheetAnnotationsSupplier xAnnotationsSupp = Lo.qi(XSheetAnnotationsSupplier.class, xSheet);
		XSheetAnnotations xAnnotations = xAnnotationsSupp.getAnnotations();
		xAnnotations.insertNew(aAddress, text);

	}

	/**
	 * Cellinhalt löschen
	 *
	 * @param xSheet
	 * @param from
	 */
	public void clearValInCell(XSpreadsheet sheet, Position pos) {
		checkNotNull(sheet, "Sheet = null");
		checkNotNull(pos);
		setStringValueInCell(sheet, pos, "", true);
	}

}
