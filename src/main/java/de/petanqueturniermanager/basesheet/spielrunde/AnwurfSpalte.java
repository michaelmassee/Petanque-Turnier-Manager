/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import java.util.List;
import java.util.stream.IntStream;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.algorithmen.common.Anwurf;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.model.TeamPaarung;

import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_WEIGHT;

/**
 * Schmale Spalte „Anwurf“ einer Spielrunde direkt vor Team A: je Begegnung „A“ oder „B“, beim Freilos leer. Die
 * Spalte gehört fest zum Layout; ist „Anwurf auslosen“ beim Erzeugen der Runde aus, bleibt sie leer und ausgeblendet.
 * <p>
 * Kopf und Werte sind in Plugin und PTM-Online gleich: Überschrift {@link #SYMBOL} mit dem Kommentar „Anwurf“, Werte
 * {@link Anwurf#A}/{@link Anwurf#B}.
 */
public final class AnwurfSpalte {

	/** Überschrift der Spalte (die Sau); erklärt durch einen Zellkommentar. */
	public static final String SYMBOL = "●";

	/** Breite für einen Buchstaben, in 1/100 mm. */
	static final int BREITE = 700;

	private static final int CHAR_HEIGHT_KOPF = 14;
	private static final int CHAR_HEIGHT_DATEN = 14;

	private AnwurfSpalte() {
	}

	/**
	 * Würfelt für jede Begegnung den Anwurf aus; ein Freilos bekommt keinen. Ohne „Anwurf auslosen“ bleiben alle Werte
	 * leer, und es wird nicht gewürfelt – die Zufallsfolge der Auslosung bleibt dadurch unverändert.
	 *
	 * @return je Paarung die Kennung „A“/„B“ bzw. ein leerer Text
	 */
	public static List<String> wuerfle(List<TeamPaarung> paarungen, boolean anwurfAuslosen) {
		return paarungen.stream()
				.map(paarung -> anwurfAuslosen && paarung.hasB() ? Anwurf.wuerfle().name() : "")
				.toList();
	}

	/**
	 * Würfelt für Begegnungen ohne Freilos (Supermêlée), sonst wie {@link #wuerfle(List, boolean)}.
	 *
	 * @return je Begegnung die Kennung „A“/„B“ bzw. ein leerer Text
	 */
	public static List<String> wuerfle(int anzahlBegegnungen, boolean anwurfAuslosen) {
		return IntStream.range(0, anzahlBegegnungen).mapToObj(nr -> anwurfAuslosen ? Anwurf.wuerfle().name() : "")
				.toList();
	}

	/**
	 * Schreibt den Kopf (über beide Kopfzeilen verbunden), setzt die Breite und blendet die Spalte ein oder aus.
	 *
	 * @param sichtbar {@code true}, wenn „Anwurf auslosen“ beim Erzeugen der Runde aktiv war
	 */
	public static void kopfUndBreite(SheetHelper sheetHelper, XSpreadsheet sheet, int spalte, int ersteKopfZeile,
			Integer kopfFarbe, boolean sichtbar) {
		sheetHelper.setStringValueInCell(
				kopf(sheet, Position.from(spalte, ersteKopfZeile), kopfFarbe).setEndPosMergeZeilePlus(1));
		sheetHelper.setColumnWidth(sheet, spalte, BREITE);
		sheetHelper.setColumnVisible(sheet, spalte, sichtbar);
	}

	/**
	 * Kopf einer Anwurf-Spalte im KO-Turnierbaum: nur in der Zeile der Spaltenüberschriften, darüber steht der
	 * Rundentitel. Der Baum hat die Spalte nur, wenn „Anwurf auslosen“ beim Erzeugen aktiv war.
	 *
	 * @param schriftFarbe Schriftfarbe als Hex-Text, passend zu den übrigen Spaltenüberschriften des Baums
	 */
	public static void baumKopfUndBreite(SheetHelper sheetHelper, XSpreadsheet sheet, Position kopfZelle,
			int kopfFarbe, String schriftFarbe) {
		sheetHelper.setStringValueInCell(kopf(sheet, kopfZelle, kopfFarbe).setCharColor(schriftFarbe));
		sheetHelper.setColumnWidth(sheet, kopfZelle.getSpalte(), BREITE);
	}

	/**
	 * Zelle eines Teams im KO-Turnierbaum: {@link #SYMBOL} beim Team mit dem Anwurf, sonst leer. Team A und Team B
	 * einer Partie stehen im Baum in verschiedenen Zeilen, deshalb markiert das Symbol die Zeile statt „A“/„B“.
	 */
	public static StringCellValue baumZelle(XSpreadsheet sheet, Position zelle, boolean hatAnwurf, int hintergrund) {
		return StringCellValue.from(sheet, zelle, hatAnwurf ? SYMBOL : "").setCellBackColor(hintergrund)
				.setBorder(BorderFactory.from().allThin().toBorder()).setHoriJustify(CellHoriJustify.CENTER)
				.setVertJustify(CellVertJustify2.CENTER).setCharHeight(CHAR_HEIGHT_DATEN)
				.setCharWeight(FontWeight.BOLD);
	}

	private static StringCellValue kopf(XSpreadsheet sheet, Position zelle, Integer kopfFarbe) {
		return StringCellValue.from(sheet, zelle).setVertJustify(CellVertJustify2.CENTER)
				.setHoriJustify(CellHoriJustify.CENTER).setBorder(BorderFactory.from().allThin().toBorder())
				.setCellBackColor(kopfFarbe).setCharHeight(CHAR_HEIGHT_KOPF).setValue(SYMBOL)
				.setComment(I18n.get("spielrunde.spalte.anwurf.kommentar"));
	}

	/** Formatiert die Werte: fett und zentriert. */
	public static void datenFormatieren(SheetHelper sheetHelper, XSpreadsheet sheet, RangePosition datenBereich) {
		sheetHelper.setPropertyInRange(sheet, datenBereich, CHAR_HEIGHT, CHAR_HEIGHT_DATEN);
		sheetHelper.setPropertyInRange(sheet, datenBereich, CHAR_WEIGHT, FontWeight.BOLD);
	}
}
