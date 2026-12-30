/*
 * Erstellung 14.04.2019 / Michael Massee
 */
package de.petanqueturniermanager.helper.sheet;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.container.XNamed;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheets;
import com.sun.star.table.XCell;
import com.sun.star.table.XCellRange;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Neuberechnung;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;

/**
 * @author Michael Massee
 *
 */
public class TurnierSheet {
	private static final Logger logger = LogManager.getLogger(TurnierSheet.class);
	// Bewusst Strong-Refs: TurnierSheet ist ein kurzlebiger Fluent-Helper.
	// WeakReference führt hier zu Heisenbugs zwischen verketteten Calls, weil der UNO-Proxy
	// nirgends sonst gehalten wird und vom GC zwischen from(...) und doFreeze() geclearet werden kann.
	private final XSpreadsheet xSpreadsheet;
	private final WorkingSpreadsheet workingSpreadsheet;

	private TurnierSheet(XSpreadsheet xSpreadsheet, WorkingSpreadsheet currentSpreadsheet) {
		this.xSpreadsheet = checkNotNull(xSpreadsheet);
		this.workingSpreadsheet = checkNotNull(currentSpreadsheet);
	}

	public static TurnierSheet from(XSpreadsheet xSpreadsheet, WorkingSpreadsheet currentSpreadsheet) {
		return new TurnierSheet(checkNotNull(xSpreadsheet), checkNotNull(currentSpreadsheet));
	}

	public static TurnierSheet from(String name, WorkingSpreadsheet currentSpreadsheet) throws GenerateException {
		XSpreadsheet xSpreadsheet = new SheetHelper(currentSpreadsheet).findByName(checkNotNull(name));
		if (xSpreadsheet == null) {
			throw new GenerateException(I18n.get("error.tabelle.nicht.vorhanden", name));
		}
		return new TurnierSheet(checkNotNull(xSpreadsheet), checkNotNull(currentSpreadsheet));
	}

	/**
	 * @param setActiv
	 */
	public TurnierSheet setActiv(boolean setActiv) {
		if (setActiv) {
			setActiv();
		}
		return this;
	}

	/**
	 * Zeigt dieses Blatt an. In einem {@linkplain Neuberechnung#eingabeschonend eingabeschonenden} Hintergrundlauf
	 * wirkungslos: Welches Blatt angezeigt wird, bestimmt dann allein der Anwender.
	 */
	public TurnierSheet setActiv() {
		if (Neuberechnung.istEingabeschonend()) {
			logger.trace("Blattaktivierung im Hintergrundlauf ausgelassen");
			return this;
		}
		if (logger.isTraceEnabled()) {
			logger.trace("Blattaktivierung BEGIN", new Throwable("Aufrufpfad der Blattaktivierung"));
		}
		workingSpreadsheet.getWorkingSpreadsheetView().setActiveSheet(xSpreadsheet);
		logger.trace("Blattaktivierung ENDE");
		return this;
	}

	/** Ob dieses Blatt gerade das aktive Blatt der Ansicht ist (Vergleich über den Blattindex). */
	public boolean istAktiv() {
		XSpreadsheet aktiv = workingSpreadsheet.getWorkingSpreadsheetView().getActiveSheet();
		return aktiv != null && SheetHelper.istGleichesBlatt(xSpreadsheet, aktiv);
	}

	/**
	 * Keine änderungen am sheet mehr erlaubt
	 *
	 */
	public TurnierSheet protect() {
		return protect(true);
	}

	/**
	 * grid nur auch aktuelle sheet ein oder ausschalten.<br>
	 * verwendet DispatchHelper<br>
	 * Sheet wird Aktiviert ! Im Hintergrundlauf (siehe {@link #setActiv()}) nur, wenn das Blatt schon angezeigt wird.
	 *
	 * @return
	 */
	public TurnierSheet toggleSheetGrid() {
		// sheet muss activ sein !
		setActiv();
		if (Neuberechnung.istEingabeschonend() && !istAktiv()) {
			return this;
		}

		// VB Code, mit Macro recorder aufgezeichnet
		// document = ThisComponent.CurrentController.Frame
		// dispatcher = createUnoService("com.sun.star.frame.DispatchHelper")
		// dispatcher.executeDispatch (document, ".uno: ToggleSheetGrid", "", 0, Array ())
		PropertyValue[] aArgs = new PropertyValue[0];
		workingSpreadsheet.executeDispatch(".uno:ToggleSheetGrid", "", 0, aArgs);
		return this;
	}

	//

	/**
	 * Keine änderungen mehr erlaubt wenn protect = true<br>
	 * <br>
	 * 16.04.2019 <br>
	 * BUG ? lo = 6.2.2 ? Style lassen sich nicht mehr ändern wenn irgendein sheet is protected
	 *
	 * @param protect true/false
	 */
	TurnierSheet protect(boolean protect) {
		// XProtectable xProtectable = Lo.qi(XProtectable.class, xSpreadsheet);
		// if (protect) {
		// xProtectable.protect("");
		// } else {
		// xProtectable.unprotect("");
		// }
		return this;
	}

	public boolean isProtected() {
		XProtectable xProtectable = queryInterfaceXSpreadsheet(XProtectable.class);
		return xProtectable.isProtected();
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
	 * @param color int val. convert from hex z.b. Integer.valueOf(0x003399), Integer.parseInt("003399", 16)
	 */
	public TurnierSheet tabColor(int color) {
		if (color > 0) {
			XPropertySet xPropSet = Lo.qi(com.sun.star.beans.XPropertySet.class, xSpreadsheet);
			if (xPropSet != null) {
				try {
					xPropSet.setPropertyValue("TabColor", Integer.valueOf(color));
				} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
						| WrappedTargetException e) {
					logger.error(e.getMessage(), e);
				}
			}
		}
		return this;
	}

	/**
	 * 1. in google nach begriff "color chooser" suchen. -> Color chooser verwenden, hex code ohne #<br>
	 * 2. Color chooser in Zelle verwenden-> hex code kopieren <br>
	 *
	 * @param hex, 6 stellige farbcode, ohne # oder sonstige vorzeichen !
	 */
	public TurnierSheet tabColor(String hex) {
		if (StringUtils.isNotBlank(hex)) {
			tabColor(Integer.parseInt(hex, 16));
		}
		return this;
	}

	public XCellRange getCellRangeByPosition(RangePosition range) {
		checkNotNull(range);
		try {
			return xSpreadsheet.getCellRangeByPosition(range.getStartSpalte(), range.getStartZeile(),
					range.getEndeSpalte(), range.getEndeZeile());
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return null;
	}

	public <C> C queryInterfaceXSpreadsheet(Class<C> clazz) {
		return Lo.qi(clazz, xSpreadsheet);
	}

	public <C> C queryInterfaceSpreadsheetView(Class<C> clazz) {
		return Lo.qi(clazz, workingSpreadsheet.getWorkingSpreadsheetView());
	}

	// iSheetNr = oMySheet.RangeAddress.Sheet
	// https://forum.openoffice.org/en/forum/viewtopic.php?t=86514
	// https://github.com/KWARC/Sally/blob/9950c9e54e11d80073fa4c19377ce6e1a50fd112/LibreAlex/source/info/kwarc/sally/AlexLibre/Sally/SCUtil.java
	// https://wiki.openoffice.org/wiki/Documentation/DevGuide/Spreadsheets/Capabilities_of_SheetCellRanges_Container
	// https://wiki.openoffice.org/wiki/Documentation/DevGuide/Spreadsheets/Cell_Ranges_and_Cells_Container

	public int getSheetPosition() {
		XSpreadsheets xSpreadsheets = workingSpreadsheet.getWorkingSpreadsheetDocument().getSheets();
		XIndexAccess xIndexAccess = Lo.qi(XIndexAccess.class, xSpreadsheets);
		int anzSheets = xIndexAccess.getCount();
		String thisSheetName = getName();
		int retIdx = -1;

		try {
			for (int index = 0; index < anzSheets; index++) {
				XSpreadsheet xSpreadsheet = Lo.qi(XSpreadsheet.class, xIndexAccess.getByIndex(index));
				XNamed xsheetname = Lo.qi(XNamed.class, xSpreadsheet);
				if (Objects.equals(thisSheetName, xsheetname.getName())) {
					retIdx = index;
					break;
				}
			}
		} catch (IndexOutOfBoundsException | WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}

		return retIdx;
	}

	public String getName() {
		XNamed xsheetname = Lo.qi(XNamed.class, xSpreadsheet);
		return xsheetname.getName();
	}

	public XCell getCell(Position pos) {
		checkNotNull(pos);
		XCell xCell = null;
		try {
			xCell = xSpreadsheet.getCellByPosition(pos.getColumn(), pos.getRow());
		} catch (IndexOutOfBoundsException e) {
			logger.error(e.getMessage(), e);
		}
		return xCell;
	}

}
