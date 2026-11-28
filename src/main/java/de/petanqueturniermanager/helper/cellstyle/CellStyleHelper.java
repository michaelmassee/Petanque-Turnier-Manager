/*
 * Erstellung : 21.05.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.cellstyle;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.XPropertySet;
import com.sun.star.container.NoSuchElementException;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.uno.Exception;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;

public class CellStyleHelper {

	private static final Logger logger = LogManager.getLogger(CellStyleHelper.class);

	private final AbstractCellStyleDef cellStyleDef;
	/** Gesetzt wenn über {@link #from(ISheet, AbstractCellStyleDef)} erzeugt. */
	private final ISheet sheet;
	/** Gesetzt wenn über {@link #from(XSpreadsheetDocument, AbstractCellStyleDef)} erzeugt. */
	private final XSpreadsheetDocument spreadsheetDocument;

	private CellStyleHelper(ISheet sheet, AbstractCellStyleDef cellStyleDef) {
		this.sheet = sheet;
		this.spreadsheetDocument = null;
		this.cellStyleDef = cellStyleDef;
	}

	private CellStyleHelper(XSpreadsheetDocument spreadsheetDocument, AbstractCellStyleDef cellStyleDef) {
		this.sheet = null;
		this.spreadsheetDocument = spreadsheetDocument;
		this.cellStyleDef = cellStyleDef;
	}

	public static CellStyleHelper from(ISheet sheet, AbstractCellStyleDef cellStyleDef) {
		checkNotNull(sheet);
		checkNotNull(cellStyleDef);
		return new CellStyleHelper(sheet, cellStyleDef);
	}

	/**
	 * Erstellt einen CellStyleHelper direkt über das Dokument – für Kontexte ohne {@link ISheet}
	 * (z. B. {@code BlattschutzManager}).
	 */
	public static CellStyleHelper from(XSpreadsheetDocument doc, AbstractCellStyleDef cellStyleDef) {
		checkNotNull(doc);
		checkNotNull(cellStyleDef);
		return new CellStyleHelper(doc, cellStyleDef);
	}

	public CellStyleHelper apply() {
		checkNotNull(cellStyleDef);

		var currentSpreadsheetDocument = holeSpreadsheetDocument();
		checkNotNull(currentSpreadsheetDocument);
		applyAufDokument(currentSpreadsheetDocument);
		return this;
	}

	// -------------------------------------------------------------------------

	private XSpreadsheetDocument holeSpreadsheetDocument() {
		if (spreadsheetDocument != null) {
			return spreadsheetDocument;
		}
		checkNotNull(sheet);
		return sheet.getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
	}

	private void applyAufDokument(XSpreadsheetDocument currentSpreadsheetDocument) {
		try {
			var xCellStylesNA = holeZellstile(currentSpreadsheetDocument);
			var styleName = cellStyleDef.getName();
			var vorhandenerStil = xCellStylesNA.hasByName(styleName)
					? Lo.qi(XPropertySet.class, xCellStylesNA.getByName(styleName))
					: null;
			var aenderungen = ermittleAenderungen(vorhandenerStil);
			if (vorhandenerStil != null && aenderungen.isEmpty()) {
				// Stil ist aktuell: keine Blätter entsperren. Jedes protect/unprotect zeichnet in LO das ganze
				// Gitter neu und lässt eine gerade getippte Zelle kurz verschwinden.
				return;
			}
			schreibeStil(currentSpreadsheetDocument, xCellStylesNA, vorhandenerStil, aenderungen);
		} catch (Exception e) {
			getLogger().error(e.getMessage(), e);
		}
	}

	private static XNameContainer holeZellstile(XSpreadsheetDocument doc) throws Exception {
		var xFamiliesSupplier = Lo.qi(XStyleFamiliesSupplier.class, doc);
		return Lo.qi(XNameContainer.class, xFamiliesSupplier.getStyleFamilies().getByName("CellStyles"));
	}

	/**
	 * Liest nur: welche Properties der Definition weichen vom vorhandenen Stil ab? Ohne vorhandenen Stil sind alle
	 * Properties zu setzen.
	 */
	private Map<String, Object> ermittleAenderungen(XPropertySet vorhandenerStil) throws Exception {
		Map<String, Object> aenderungen = new LinkedHashMap<>();
		for (var eintrag : cellStyleDef.getCellProperties().entrySet()) {
			if (vorhandenerStil == null || weichtAb(vorhandenerStil, eintrag.getKey(), eintrag.getValue())) {
				aenderungen.put(eintrag.getKey(), eintrag.getValue());
			}
		}
		return aenderungen;
	}

	private static boolean weichtAb(XPropertySet stil, String propKey, Object neuerWert) throws Exception {
		return stil.getPropertySetInfo().hasPropertyByName(propKey)
				&& !Objects.equals(neuerWert, stil.getPropertyValue(propKey));
	}

	private void schreibeStil(XSpreadsheetDocument doc, XNameContainer xCellStylesNA, XPropertySet vorhandenerStil,
			Map<String, Object> aenderungen) throws Exception {
		var styleName = cellStyleDef.getName();
		// LO-Einschränkung (sc/source/ui/unoobj/styleuno.cxx): Zellstile können nicht
		// geändert werden, solange irgendein Sheet im Doc tab-geschützt ist. Daher
		// alle Sheets mit leerem Passwort temporär entsperren, Style schreiben,
		// danach Schutz wiederherstellen. Passwortgeschützte Sheets (durch User)
		// bleiben gesperrt – dort logged der Catch-Zweig.
		var temporaerEntsperrt = entsperreAlleSheetsMitLeeremPasswort(doc);
		try {
			var xPropSet = vorhandenerStil != null ? vorhandenerStil : legeStilAn(doc, xCellStylesNA, styleName);
			for (var eintrag : aenderungen.entrySet()) {
				if (xPropSet.getPropertySetInfo().hasPropertyByName(eintrag.getKey())) {
					xPropSet.setPropertyValue(eintrag.getKey(), eintrag.getValue());
				}
			}
		} catch (RuntimeException e) {
			if (temporaerEntsperrt.isEmpty()) {
				getLogger().error(e.getMessage(), e);
			} else {
				getLogger().warn(
						"Zellstil '{}' konnte nicht gesetzt werden – LO-Einschränkung: " +
						"Zellstile können nicht geändert werden, solange ein Sheet im Dokument " +
						"tab-geschützt ist. (sc/source/ui/unoobj/styleuno.cxx)",
						styleName, e);
			}
		} finally {
			schuetzeWiederMitLeeremPasswort(temporaerEntsperrt);
		}
	}

	private static XPropertySet legeStilAn(XSpreadsheetDocument doc, XNameContainer xCellStylesNA, String styleName)
			throws Exception {
		var xDocServiceManager = Lo.qi(XMultiServiceFactory.class, doc);
		var aCellStyle = xDocServiceManager.createInstance("com.sun.star.style.CellStyle");
		xCellStylesNA.insertByName(styleName, aCellStyle);
		return Lo.qi(XPropertySet.class, aCellStyle);
	}

	/**
	 * Entsperrt alle aktuell mit leerem Passwort geschützten Sheets im Dokument
	 * und gibt sie zur Wiederherstellung des Schutzes zurück.
	 * Sheets mit echtem Passwort bleiben unverändert gesperrt.
	 */
	private List<XProtectable> entsperreAlleSheetsMitLeeremPasswort(XSpreadsheetDocument doc) {
		List<XProtectable> entsperrt = new ArrayList<>();
		var sheets = doc.getSheets();
		for (var name : sheets.getElementNames()) {
			try {
				var xSheet = Lo.qi(XSpreadsheet.class, sheets.getByName(name));
				var xProt = Lo.qi(XProtectable.class, xSheet);
				if (xProt != null && xProt.isProtected()) {
					try {
						xProt.unprotect("");
						// Verifizieren: bei Passwortschutz schlägt unprotect("") still fehl
						if (!xProt.isProtected()) {
							entsperrt.add(xProt);
						}
					} catch (RuntimeException e) {
						getLogger().debug("Sheet '{}' mit Passwort – bleibt geschützt", name, e);
					}
				}
			} catch (NoSuchElementException | WrappedTargetException e) {
				getLogger().debug("Sheet '{}' nicht zugreifbar – übersprungen", name, e);
			}
		}
		return entsperrt;
	}

	private void schuetzeWiederMitLeeremPasswort(List<XProtectable> sheets) {
		for (var xProt : sheets) {
			try {
				xProt.protect("");
			} catch (RuntimeException e) {
				getLogger().warn("Sheet-Schutz konnte nicht wiederhergestellt werden: {}", e.getMessage(), e);
			}
		}
	}

	private Logger getLogger() {
		if (sheet != null) {
			return sheet.getLogger();
		}
		return logger;
	}

}
