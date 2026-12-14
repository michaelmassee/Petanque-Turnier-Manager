/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetTestDaten;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.ptmonline.live.LivePartie;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuellen;

/**
 * Formule X mit „Anwurf auslosen“: jede Begegnung bekommt „A“ oder „B“ in der Zebrafarbe der Zeile, der Live-Sync
 * liest den Anwurf mit. Ohne Einstellung bleibt die Spalte leer und ausgeblendet.
 */
class FormuleXAnwurfUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 8;
	private static final int ANZ_BEGEGNUNGEN = ANZ_TEAMS / 2;
	private static final int ERSTE_ZEILE = FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
	private static final int ANWURF = FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
	}

	@AfterEach
	public void resetRandom() {
		RandomSource.reset();
	}

	private XSpreadsheet ersteRunde(boolean anwurfAuslosen) throws Exception {
		new FormuleXMeldeListeSheetTestDaten(wkingSpreadsheet, ANZ_TEAMS).erstelleMeldelisteWithTestdaten();
		var spielrunde = new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet);
		spielrunde.getKonfigurationSheet().setAnwurfAuslosen(anwurfAuslosen);
		spielrunde.doRun();
		return spielrunde.getXSpreadSheet();
	}

	private List<String> anwurfJeZeile(XSpreadsheet sheet) {
		return IntStream.range(ERSTE_ZEILE, ERSTE_ZEILE + ANZ_BEGEGNUNGEN)
				.mapToObj(zeile -> sheetHlp.getTextFromCell(sheet, Position.from(ANWURF, zeile))).toList();
	}

	private static Object eigenschaft(XSpreadsheet sheet, int spalte, int zeile, String name) throws Exception {
		return Lo.qi(XPropertySet.class, sheet.getCellByPosition(spalte, zeile)).getPropertyValue(name);
	}

	private static boolean anwurfSpalteSichtbar(XSpreadsheet sheet) throws Exception {
		Object spalte = Lo.qi(XColumnRowRange.class, sheet).getColumns().getByIndex(ANWURF);
		return Boolean.TRUE.equals(Lo.qi(XPropertySet.class, spalte).getPropertyValue("IsVisible"));
	}

	@Test
	void mitAuslosungHatJedeBegegnungEinenAnwurfInDerZebrafarbe() throws Exception {
		XSpreadsheet sheet = ersteRunde(true);

		assertThat(anwurfJeZeile(sheet)).allMatch(kennung -> "A".equals(kennung) || "B".equals(kennung));
		assertThat(sheetHlp.getTextFromCell(sheet, Position.from(ANWURF, FormuleXAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE)))
				.isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(anwurfSpalteSichtbar(sheet)).isTrue();
		for (int zeile = ERSTE_ZEILE; zeile < ERSTE_ZEILE + ANZ_BEGEGNUNGEN; zeile++) {
			assertThat(eigenschaft(sheet, ANWURF, zeile, "CellBackColor")).as("Zeile %d", zeile).isEqualTo(
					eigenschaft(sheet, FormuleXAbstractSpielrundeSheet.TEAM_A_SPALTE, zeile, "CellBackColor"));
		}
	}

	@Test
	void liveSyncLiestDenAnwurf() throws Exception {
		XSpreadsheet sheet = ersteRunde(true);

		List<LivePartie> partien = LiveStandQuellen.fuer(wkingSpreadsheet, TurnierSystem.FORMULEX, null).orElseThrow()
				.lese().runden().getFirst().partien();

		assertThat(partien).extracting(LivePartie::anwurf).containsExactlyElementsOf(anwurfJeZeile(sheet));
	}

	@Test
	void ohneAuslosungIstDieSpalteLeerUndAusgeblendet() throws Exception {
		XSpreadsheet sheet = ersteRunde(false);

		assertThat(anwurfJeZeile(sheet)).allMatch(String::isBlank);
		assertThat(anwurfSpalteSichtbar(sheet)).isFalse();
	}
}
