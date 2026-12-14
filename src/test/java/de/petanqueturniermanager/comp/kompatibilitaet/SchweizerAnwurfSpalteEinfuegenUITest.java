/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;

/**
 * Eine Schweizer Spielrunde im Layout vor 5.40.56 (ohne Anwurf-Spalte) bekommt die Spalte eingefügt: Kopf
 * {@link AnwurfSpalte#SYMBOL}, ausgeblendet, Paarungen und Ergebnisse rücken mit. Ein zweiter Lauf ändert nichts.
 */
class SchweizerAnwurfSpalteEinfuegenUITest extends BaseCalcUITest {

	private static final int ERSTE_ZEILE = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;

	private final SchweizerAnwurfSpalteEinfuegen schritt = new SchweizerAnwurfSpalteEinfuegen();

	/** Baut eine aktuelle Runde und entfernt die Anwurf-Spalte – das Layout vor 5.40.56. */
	private XSpreadsheet alteSpielrunde() throws Exception {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		var spielrunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
		spielrunde.doRun();
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();
		Lo.qi(XColumnRowRange.class, sheet).getColumns().removeByIndex(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
				1);
		return sheet;
	}

	private String text(XSpreadsheet sheet, int spalte, int zeile) {
		return sheetHlp.getTextFromCell(sheet, Position.from(spalte, zeile));
	}

	private static boolean anwurfSpalteSichtbar(XSpreadsheet sheet) throws Exception {
		Object spalte = Lo.qi(XColumnRowRange.class, sheet).getColumns()
				.getByIndex(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE);
		return Boolean.TRUE.equals(Lo.qi(XPropertySet.class, spalte).getPropertyValue("IsVisible"));
	}

	@Test
	void fuegtDieAnwurfSpalteEinUndBehaeltDiePaarungen() throws Exception {
		XSpreadsheet sheet = alteSpielrunde();
		String teamA = text(sheet, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE, ERSTE_ZEILE);
		assertThat(teamA).as("altes Layout: Team A direkt nach der Bahn").isNotBlank();
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isTrue();

		schritt.migriere(wkingSpreadsheet);

		assertThat(text(sheet, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, ERSTE_ZEILE)).isEqualTo(teamA);
		assertThat(text(sheet, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE, ERSTE_ZEILE)).isBlank();
		assertThat(text(sheet, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
				SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE)).isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(anwurfSpalteSichtbar(sheet)).isFalse();
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).as("umgestellt").isFalse();
	}

	@Test
	void zweiterLaufAendertNichts() throws Exception {
		XSpreadsheet sheet = alteSpielrunde();
		schritt.migriere(wkingSpreadsheet);
		String teamA = text(sheet, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, ERSTE_ZEILE);

		schritt.migriere(wkingSpreadsheet);

		assertThat(text(sheet, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, ERSTE_ZEILE)).isEqualTo(teamA);
	}

	@Test
	void aktuelleSpielrundeBrauchtKeineMigration() throws Exception {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isFalse();
	}
}
