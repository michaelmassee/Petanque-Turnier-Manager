/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.spielrunde;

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
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;

/**
 * Mit „Anwurf auslosen“ bekommt jede Begegnung der neuen Spielrunde „A“ oder „B“, das Freilos keinen Anwurf; die
 * Spalte ist sichtbar und der Live-Sync liest den Anwurf mit. Ohne die Einstellung bleibt die Spalte leer und
 * ausgeblendet.
 */
class SchweizerAnwurfUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 7;
	private static final int ANZ_BEGEGNUNGEN = ANZ_TEAMS / 2;
	private static final int FREILOS_ZEILE = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + ANZ_BEGEGNUNGEN;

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
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, ANZ_TEAMS).doRun();
		var spielrunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
		spielrunde.getKonfigurationSheet().setAnwurfAuslosen(anwurfAuslosen);
		spielrunde.doRun();
		return spielrunde.getXSpreadSheet();
	}

	private List<String> anwurfJeZeile(XSpreadsheet sheet) {
		return IntStream.rangeClosed(SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, FREILOS_ZEILE)
				.mapToObj(zeile -> sheetHlp.getTextFromCell(sheet,
						Position.from(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE, zeile)))
				.toList();
	}

	private static boolean anwurfSpalteSichtbar(XSpreadsheet sheet) throws Exception {
		Object spalte = Lo.qi(XColumnRowRange.class, sheet).getColumns()
				.getByIndex(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE);
		return Boolean.TRUE.equals(Lo.qi(XPropertySet.class, spalte).getPropertyValue("IsVisible"));
	}

	@Test
	void mitAuslosungHatJedeBegegnungEinenAnwurf() throws Exception {
		XSpreadsheet sheet = ersteRunde(true);

		List<String> anwurf = anwurfJeZeile(sheet);
		assertThat(anwurf.subList(0, ANZ_BEGEGNUNGEN)).allMatch(kennung -> "A".equals(kennung) || "B".equals(kennung));
		assertThat(anwurf.get(ANZ_BEGEGNUNGEN)).as("Freilos ohne Anwurf").isBlank();
		assertThat(sheetHlp.getTextFromCell(sheet, Position.from(SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
				SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE))).isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(anwurfSpalteSichtbar(sheet)).isTrue();
	}

	@Test
	void liveSyncLiestDenAnwurf() throws Exception {
		XSpreadsheet sheet = ersteRunde(true);
		List<String> anwurf = anwurfJeZeile(sheet);

		List<LivePartie> partien = LiveStandQuellen.fuer(wkingSpreadsheet, TurnierSystem.SCHWEIZER, null)
				.orElseThrow().lese().runden().getFirst().partien();

		assertThat(partien).extracting(LivePartie::anwurf).containsExactlyElementsOf(
				anwurf.stream().map(kennung -> kennung.isBlank() ? null : kennung).toList());
	}

	@Test
	void ohneAuslosungIstDieSpalteLeerUndAusgeblendet() throws Exception {
		XSpreadsheet sheet = ersteRunde(false);

		assertThat(anwurfJeZeile(sheet)).allMatch(String::isBlank);
		assertThat(anwurfSpalteSichtbar(sheet)).isFalse();
	}
}
