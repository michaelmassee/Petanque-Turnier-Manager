/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.XCell;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;

/**
 * 5.40.56: Schweizer Spielrunden und Maastrichter Vorrunden haben zwischen Bahn und Team A die Anwurf-Spalte
 * ({@link AnwurfSpalte}). In bestehenden Rundenblättern wird dort eine Spalte eingefügt – Daten, Formate,
 * Datengültigkeit, bedingte Formate, Druckbereich und Formelbezüge rücken mit. Die neue Spalte bekommt den Kopf und
 * bleibt ausgeblendet, weil in diesen Runden kein Anwurf ausgewürfelt wurde.
 * <p>
 * Erkannt wird das neue Layout am Kopf {@link AnwurfSpalte#SYMBOL} über der Anwurf-Spalte. Der Schritt schreibt ihn
 * selbst und ist dadurch idempotent.
 */
final class SchweizerAnwurfSpalteEinfuegen implements DokumentMigration {

	private static final List<String> RUNDEN_PRAEFIXE = List.of(
			SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_SPIELRUNDE_PREFIX,
			SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX);

	/** Schlüssel eines Rundenblatts: Präfix, Rundennummer, Suffix (nicht die Vorrunden-Rangliste). */
	private static final Pattern RUNDEN_NUMMER = Pattern.compile("\\d+" + Pattern.quote(SheetMetadataHelper.SCHLUESSEL_SUFFIX));

	@Override
	public String abVersion() {
		return "5.40.56";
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
		SheetHelper sheetHelper = new SheetHelper(ws);
		for (XSpreadsheet sheet : blaetterImAltenLayout(ws)) {
			BlattschutzManager.get().mitFallbackEntsperrt(sheet, () -> spalteEinfuegen(sheetHelper, sheet));
		}
	}

	private static void spalteEinfuegen(SheetHelper sheetHelper, XSpreadsheet sheet) {
		Integer kopfFarbe = kopfFarbe(sheet);
		Lo.qi(XColumnRowRange.class, sheet).getColumns().insertByIndex(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
				1);
		AnwurfSpalte.kopfUndBreite(sheetHelper, sheet, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
				SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE, kopfFarbe, false);
	}

	/** Hintergrund des Bahn-Kopfs, damit der neue Kopf zur übrigen Kopfzeile passt. */
	private static Integer kopfFarbe(XSpreadsheet sheet) {
		try {
			Object farbe = Lo.qi(XPropertySet.class, zelle(sheet, SchweizerAbstractSpielrundeSheet.BAHN_NR_SPALTE))
					.getPropertyValue(ICommonProperties.CELL_BACK_COLOR);
			return farbe instanceof Integer wert ? wert : null;
		} catch (com.sun.star.uno.Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static List<XSpreadsheet> blaetterImAltenLayout(WorkingSpreadsheet ws) {
		XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
		return RUNDEN_PRAEFIXE.stream()
				.flatMap(praefix -> Arrays.stream(SheetMetadataHelper.getSchluesselMitPrefix(xDoc, praefix))
						.filter(schluessel -> istRundenSchluessel(praefix, schluessel)))
				.map(schluessel -> SheetMetadataHelper.findeSheet(xDoc, schluessel))
				.flatMap(Optional::stream)
				.filter(sheet -> istAltesLayout(zelle(sheet, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE).getFormula()))
				.toList();
	}

	/** UNO-frei: Ist der Schlüssel der eines Rundenblatts (und nicht z.&nbsp;B. der Vorrunden-Rangliste)? */
	static boolean istRundenSchluessel(String praefix, String schluessel) {
		return schluessel.startsWith(praefix) && RUNDEN_NUMMER.matcher(schluessel.substring(praefix.length())).matches();
	}

	/** UNO-frei: Steht über der Anwurf-Spalte noch nicht deren Kopf? */
	static boolean istAltesLayout(String inhaltErsteKopfZeileAnwurfSpalte) {
		return !AnwurfSpalte.SYMBOL.equals(inhaltErsteKopfZeileAnwurfSpalte);
	}

	private static XCell zelle(XSpreadsheet sheet, int spalte) {
		try {
			return sheet.getCellByPosition(spalte, SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE);
		} catch (IndexOutOfBoundsException e) {
			throw new IllegalStateException(e);
		}
	}
}
