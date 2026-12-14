/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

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
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.ptmonline.live.LivePartie;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuellen;
import de.petanqueturniermanager.supermelee.meldeliste.TestSuperMeleeMeldeListeErstellen;

/**
 * Supermêlée mit „Anwurf auslosen“: jede Begegnung bekommt „A“ oder „B“ (ein Freilos gibt es nicht) in der Zebrafarbe
 * der Zeile, der Live-Sync liest den Anwurf mit. Ohne Einstellung bleibt die Spalte leer und ausgeblendet.
 */
class SupermeleeAnwurfUITest extends BaseCalcUITest implements SpielrundeSheetKonstanten {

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

	private SpielrundeSheet_Naechste ersteRunde(boolean anwurfAuslosen) throws Exception {
		new TestSuperMeleeMeldeListeErstellen(wkingSpreadsheet, doc).run();
		var spielrunde = new SpielrundeSheet_Naechste(wkingSpreadsheet);
		spielrunde.getKonfigurationSheet().setAnwurfAuslosen(anwurfAuslosen);
		spielrunde.run();
		return spielrunde;
	}

	private List<String> anwurfJeZeile(SpielrundeSheet_Naechste spielrunde) throws Exception {
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();
		int letzteZeile = spielrunde.letztePositionRechtsUnten().getZeile();
		return IntStream.rangeClosed(ERSTE_DATEN_ZEILE, letzteZeile)
				.mapToObj(zeile -> sheetHlp.getTextFromCell(sheet, Position.from(ANWURF_SPALTE, zeile))).toList();
	}

	private static Object hintergrund(XSpreadsheet sheet, int spalte, int zeile) throws Exception {
		return Lo.qi(XPropertySet.class, sheet.getCellByPosition(spalte, zeile)).getPropertyValue("CellBackColor");
	}

	private static boolean anwurfSpalteSichtbar(XSpreadsheet sheet) throws Exception {
		Object spalte = Lo.qi(XColumnRowRange.class, sheet).getColumns().getByIndex(ANWURF_SPALTE);
		return Boolean.TRUE.equals(Lo.qi(XPropertySet.class, spalte).getPropertyValue("IsVisible"));
	}

	@Test
	void mitAuslosungHatJedeBegegnungEinenAnwurfInDerZebrafarbe() throws Exception {
		SpielrundeSheet_Naechste spielrunde = ersteRunde(true);
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();

		List<String> anwurf = anwurfJeZeile(spielrunde);
		assertThat(anwurf).isNotEmpty().allMatch(kennung -> "A".equals(kennung) || "B".equals(kennung));
		assertThat(sheetHlp.getTextFromCell(sheet, Position.from(ANWURF_SPALTE, ERSTE_HEADER_ZEILE)))
				.isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(anwurfSpalteSichtbar(sheet)).isTrue();
		for (int zeile = ERSTE_DATEN_ZEILE; zeile < ERSTE_DATEN_ZEILE + anwurf.size(); zeile++) {
			assertThat(hintergrund(sheet, ANWURF_SPALTE, zeile)).as("Zeile %d", zeile)
					.isEqualTo(hintergrund(sheet, ERSTE_SPALTE_RUNDESPIELPLAN, zeile));
		}
	}

	@Test
	void liveSyncLiestDenAnwurf() throws Exception {
		SpielrundeSheet_Naechste spielrunde = ersteRunde(true);
		List<String> anwurf = anwurfJeZeile(spielrunde);

		List<LivePartie> partien = LiveStandQuellen
				.fuer(wkingSpreadsheet, TurnierSystem.SUPERMELEE, spielrunde.getSpielTag().getNr()).orElseThrow().lese()
				.runden().getFirst().partien();

		assertThat(partien).extracting(LivePartie::anwurf).containsExactlyElementsOf(anwurf);
	}

	@Test
	void ohneAuslosungIstDieSpalteLeerUndAusgeblendet() throws Exception {
		SpielrundeSheet_Naechste spielrunde = ersteRunde(false);

		assertThat(anwurfJeZeile(spielrunde)).allMatch(String::isBlank);
		assertThat(anwurfSpalteSichtbar(spielrunde.getXSpreadSheet())).isFalse();
	}
}
