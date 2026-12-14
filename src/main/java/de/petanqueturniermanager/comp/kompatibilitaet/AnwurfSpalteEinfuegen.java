/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.IndexOutOfBoundsException;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSheetCellCursor;
import com.sun.star.sheet.XSheetCondition;
import com.sun.star.sheet.XSheetConditionalEntries;
import com.sun.star.sheet.XUsedAreaCursor;
import com.sun.star.sheet.XCellRangeAddressable;
import com.sun.star.table.CellRangeAddress;
import com.sun.star.table.XCell;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXAbstractSpielrundeSheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheetKonstanten;
import de.petanqueturniermanager.supermelee.spielrunde.VertikaleErgebnisFormeln;

/**
 * 5.40.56: Spielrunden haben zwischen Bahn- bzw. Nummernspalte und Team A die Anwurf-Spalte ({@link AnwurfSpalte}):
 * Schweizer, Maastrichter-Vorrunden, Formule X und Supermêlée. In bestehenden Rundenblättern wird dort eine Spalte
 * eingefügt – Daten, Formate, Datengültigkeit, bedingte Formate, Druckbereich und Formelbezüge rücken mit. Die neue
 * Spalte bekommt den Kopf und bleibt ausgeblendet, weil in diesen Runden kein Anwurf ausgewürfelt wurde.
 * <p>
 * Calc zieht beim Einfügen Zellbezüge mit, aber keine festen Spaltennummern in {@code ADDRESS(…)}. Die gibt es in der
 * Fehlerregel „gleiche Werte“ der Ergebniszellen ({@code ADDRESS(ROW();n)}) und in den vertikalen Plus-/Minus-Formeln
 * der Supermêlée-Spielrunde; beide zieht der Schritt nach. Neue Blätter verwenden dort {@code COLUMN($X$1)}-Bezüge.
 * <p>
 * Erkannt wird das neue Layout am Kopf {@link AnwurfSpalte#SYMBOL} über der Anwurf-Spalte. Der Schritt schreibt ihn
 * selbst und ist dadurch idempotent.
 */
final class AnwurfSpalteEinfuegen implements DokumentMigration {

	/**
	 * Rundenblätter eines Systems.
	 *
	 * @param praefix        Präfix des Metadaten-Schlüssels
	 * @param nummerMuster   Rest des Schlüssels nach dem Präfix (grenzt z.&nbsp;B. den Supermêlée-Rundenplan aus)
	 * @param anwurfSpalte   Spalte der Anwurf-Spalte im neuen Layout
	 * @param ersteKopfZeile erste Kopfzeile, dort steht der Anwurf-Kopf
	 * @param nummerSpalte   Bahn- bzw. Nummernspalte, deren Kopffarbe übernommen wird
	 * @param ersteDatenZeile erste Datenzeile, ab der Formeln nachgezogen werden
	 * @param nacharbeit     systemspezifische Nacharbeit nach dem Einfügen
	 */
	record Rundenblatt(String praefix, Pattern nummerMuster, int anwurfSpalte, int ersteKopfZeile, int nummerSpalte,
			int ersteDatenZeile, Nacharbeit nacharbeit) {

		boolean istRundenSchluessel(String schluessel) {
			return schluessel.startsWith(praefix) && nummerMuster.matcher(schluessel.substring(praefix.length())).matches();
		}
	}

	/** Systemspezifische Nacharbeit an einem Rundenblatt nach dem Einfügen der Spalte. */
	@FunctionalInterface
	interface Nacharbeit {
		void an(SheetHelper sheetHelper, XSpreadsheet sheet);

		Nacharbeit KEINE = (sheetHelper, sheet) -> {
		};
	}

	/** Feste Spaltennummer in {@code ADDRESS(ROW();n)}, wie sie ältere Fehlerregeln der Ergebniszellen enthalten. */
	private static final Pattern ADRESS_SPALTENNUMMER = Pattern.compile("(ADDRESS\\(ROW\\(\\)\\s*[;,]\\s*)(\\d+)(\\s*\\))");

	private static final String BEDINGTE_FORMATIERUNG = "ConditionalFormat";

	private static final Pattern RUNDE_MIT_SUFFIX = Pattern
			.compile("\\d+" + Pattern.quote(SheetMetadataHelper.SCHLUESSEL_SUFFIX));
	private static final Pattern RUNDE_OHNE_SUFFIX = Pattern.compile("\\d+");
	private static final Pattern SPIELTAG_UND_RUNDE = Pattern
			.compile("\\d+_\\d+" + Pattern.quote(SheetMetadataHelper.SCHLUESSEL_SUFFIX));

	static final List<Rundenblatt> RUNDENBLAETTER = List.of(
			new Rundenblatt(SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_SPIELRUNDE_PREFIX, RUNDE_MIT_SUFFIX,
					SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE,
					SchweizerAbstractSpielrundeSheet.BAHN_NR_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE,
					Nacharbeit.KEINE),
			new Rundenblatt(SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX, RUNDE_MIT_SUFFIX,
					SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE,
					SchweizerAbstractSpielrundeSheet.BAHN_NR_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE,
					Nacharbeit.KEINE),
			new Rundenblatt(SheetMetadataHelper.SCHLUESSEL_FORMULEX_SPIELRUNDE_PREFIX, RUNDE_OHNE_SUFFIX,
					FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE, FormuleXAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE,
					FormuleXAbstractSpielrundeSheet.BAHN_NR_SPALTE, FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE,
					Nacharbeit.KEINE),
			new Rundenblatt(SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_SPIELRUNDE_PREFIX, SPIELTAG_UND_RUNDE,
					SpielrundeSheetKonstanten.ANWURF_SPALTE, SpielrundeSheetKonstanten.ERSTE_HEADER_ZEILE,
					SpielrundeSheetKonstanten.NUMMER_SPALTE_RUNDESPIELPLAN, SpielrundeSheetKonstanten.ERSTE_DATEN_ZEILE,
					AnwurfSpalteEinfuegen::supermeleePunkteFormelnNeuSchreiben));

	/** Ein Rundenblatt im alten Layout samt seiner Lage. */
	private record AltesBlatt(XSpreadsheet sheet, Rundenblatt layout) {
	}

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
		for (AltesBlatt blatt : blaetterImAltenLayout(ws)) {
			BlattschutzManager.get().mitFallbackEntsperrt(blatt.sheet(), () -> spalteEinfuegen(sheetHelper, blatt));
		}
	}

	private static void spalteEinfuegen(SheetHelper sheetHelper, AltesBlatt blatt) {
		Rundenblatt layout = blatt.layout();
		Integer kopfFarbe = kopfFarbe(blatt.sheet(), layout);
		Lo.qi(XColumnRowRange.class, blatt.sheet()).getColumns().insertByIndex(layout.anwurfSpalte(), 1);
		AnwurfSpalte.kopfUndBreite(sheetHelper, blatt.sheet(), layout.anwurfSpalte(), layout.ersteKopfZeile(),
				kopfFarbe, false);
		regelnNachziehen(blatt.sheet(), layout);
		layout.nacharbeit().an(sheetHelper, blatt.sheet());
	}

	/** Zieht feste Spaltennummern in den bedingten Formatierungen rechts der eingefügten Spalte nach. */
	private static void regelnNachziehen(XSpreadsheet sheet, Rundenblatt layout) {
		XSheetCellCursor cursor = sheet.createCursor();
		Lo.qi(XUsedAreaCursor.class, cursor).gotoEndOfUsedArea(false);
		CellRangeAddress belegt = Lo.qi(XCellRangeAddressable.class, cursor).getRangeAddress();
		for (int zeile = layout.ersteDatenZeile(); zeile <= belegt.EndRow; zeile++) {
			for (int spalte = layout.anwurfSpalte() + 1; spalte <= belegt.EndColumn; spalte++) {
				regelnNachziehen(zelle(sheet, spalte, zeile), layout.anwurfSpalte());
			}
		}
	}

	private static void regelnNachziehen(XCell zelle, int eingefuegteSpalte) {
		try {
			XPropertySet eigenschaften = Lo.qi(XPropertySet.class, zelle);
			XSheetConditionalEntries regeln = Lo.qi(XSheetConditionalEntries.class,
					eigenschaften.getPropertyValue(BEDINGTE_FORMATIERUNG));
			boolean geaendert = false;
			for (int i = 0; i < regeln.getCount(); i++) {
				XSheetCondition regel = Lo.qi(XSheetCondition.class, regeln.getByIndex(i));
				String formel1 = verschiebeSpaltenNummern(regel.getFormula1(), eingefuegteSpalte);
				String formel2 = verschiebeSpaltenNummern(regel.getFormula2(), eingefuegteSpalte);
				if (!formel1.equals(regel.getFormula1()) || !formel2.equals(regel.getFormula2())) {
					regel.setFormula1(formel1);
					regel.setFormula2(formel2);
					geaendert = true;
				}
			}
			if (geaendert) {
				eigenschaften.setPropertyValue(BEDINGTE_FORMATIERUNG, regeln);
			}
		} catch (com.sun.star.uno.Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * UNO-frei: erhöht jede feste Spaltennummer {@code n} in {@code ADDRESS(ROW();n)}, die rechts der eingefügten Spalte
	 * liegt, um eins.
	 *
	 * @param eingefuegteSpalte 0-basierte Spalte, an der eingefügt wurde
	 */
	static String verschiebeSpaltenNummern(String formel, int eingefuegteSpalte) {
		Matcher treffer = ADRESS_SPALTENNUMMER.matcher(formel);
		StringBuilder ergebnis = new StringBuilder();
		while (treffer.find()) {
			int nummer = Integer.parseInt(treffer.group(2));
			int neueNummer = nummer > eingefuegteSpalte ? nummer + 1 : nummer;
			treffer.appendReplacement(ergebnis,
					Matcher.quoteReplacement(treffer.group(1) + neueNummer + treffer.group(3)));
		}
		treffer.appendTail(ergebnis);
		return ergebnis.toString();
	}

	/**
	 * Supermêlée: Die vertikalen Plus-/Minus-Formeln enthielten feste Spaltennummern. Jede belegte Zeile bekommt die
	 * aktuelle Formel mit {@code COLUMN($X$1)}-Bezügen.
	 */
	private static void supermeleePunkteFormelnNeuSchreiben(SheetHelper sheetHelper, XSpreadsheet sheet) {
		int letzteZeile = SheetHelper.letzteBelegteZeile(sheet);
		if (letzteZeile < SpielrundeSheetKonstanten.ERSTE_DATEN_ZEILE) {
			return;
		}
		RangePosition bereich = RangePosition.from(SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_PLUS,
				SpielrundeSheetKonstanten.ERSTE_DATEN_ZEILE, SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_MINUS,
				letzteZeile);
		String[][] formeln = sheetHelper.getFormulaArrayFromRange(sheet, bereich);
		for (String[] zeile : formeln) {
			if (!zeile[0].isBlank()) {
				zeile[0] = VertikaleErgebnisFormeln.pluspunkte();
				zeile[1] = VertikaleErgebnisFormeln.minuspunkte();
			}
		}
		sheetHelper.setFormulaArrayInRange(sheet, bereich, formeln);
	}

	/** Hintergrund des Bahn- bzw. Nummernkopfs, damit der neue Kopf zur übrigen Kopfzeile passt. */
	private static Integer kopfFarbe(XSpreadsheet sheet, Rundenblatt layout) {
		try {
			Object farbe = Lo.qi(XPropertySet.class, zelle(sheet, layout.nummerSpalte(), layout.ersteKopfZeile()))
					.getPropertyValue(ICommonProperties.CELL_BACK_COLOR);
			return farbe instanceof Integer wert ? wert : null;
		} catch (com.sun.star.uno.Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static List<AltesBlatt> blaetterImAltenLayout(WorkingSpreadsheet ws) {
		XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
		return RUNDENBLAETTER.stream()
				.flatMap(layout -> Arrays.stream(SheetMetadataHelper.getSchluesselMitPrefix(xDoc, layout.praefix()))
						.filter(layout::istRundenSchluessel)
						.map(schluessel -> SheetMetadataHelper.findeSheet(xDoc, schluessel))
						.flatMap(Optional::stream)
						.map(sheet -> new AltesBlatt(sheet, layout)))
				.filter(blatt -> istAltesLayout(zelle(blatt.sheet(), blatt.layout().anwurfSpalte(),
						blatt.layout().ersteKopfZeile()).getFormula()))
				.toList();
	}

	/** UNO-frei: Steht über der Anwurf-Spalte noch nicht deren Kopf? */
	static boolean istAltesLayout(String inhaltErsteKopfZeileAnwurfSpalte) {
		return !AnwurfSpalte.SYMBOL.equals(inhaltErsteKopfZeileAnwurfSpalte);
	}

	private static XCell zelle(XSpreadsheet sheet, int spalte, int zeile) {
		try {
			return sheet.getCellByPosition(spalte, zeile);
		} catch (IndexOutOfBoundsException e) {
			throw new IllegalStateException(e);
		}
	}
}
