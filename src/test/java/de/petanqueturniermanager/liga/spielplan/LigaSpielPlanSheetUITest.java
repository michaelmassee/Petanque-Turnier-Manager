package de.petanqueturniermanager.liga.spielplan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XCalculatable;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.algorithmen.liga.DirektvergleichResult;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.liga.rangliste.LigaRanglisteDirektvergleichSheet;
import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.FehlerregelAuswertung;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.XPropertyHelper;
import de.petanqueturniermanager.helper.sheet.numberformat.NumberFormatHelper;
import de.petanqueturniermanager.helper.sheet.numberformat.UserNumberFormat;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.liga.rangliste.LigaTestMeldeListeErstellen;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.liga.rangliste.LigaRanglisteSheet;

/**
 * UITest fuer den Liga-Spielplan.<br>
 * 4 Teams: 3 Runden Hinrunde (HR-1..HR-6) + 3 Runden Rueckrunde (RR-1..RR-6) = 12 Datenzeilen.
 */
public class LigaSpielPlanSheetUITest extends BaseCalcUITest {

	private static final Logger logger = LogManager.getLogger(LigaSpielPlanSheetUITest.class);

	// private Konstanten aus LigaSpielPlanSheet nachgebaut
	private static final int SPIEL_NR_SPALTE = 0; // Spalte A
	private static final int NAME_A_SPALTE = 6; // ORT_SPALTE(5) + 1
	private static final int NAME_B_SPALTE = 7; // NAME_A_SPALTE + 1

	// private Konstanten aus LigaRanglisteSheet nachgebaut
	private static final int RANGLISTE_ERSTE_DATEN_ZEILE = 2;
	private static final int RANGLISTE_BEGEGNUNGEN_SPALTE = 11;

	// 4 Teams: 3 Runden x 2 Paarungen = 6 pro Halbzeit, x 2 Halbzeiten = 12 gesamt
	private static final int ANZ_HR_ZEILEN = 6;
	private static final int ANZ_DATEN_ZEILEN = ANZ_HR_ZEILEN * 2;

	@BeforeEach
	public void testMeldeListeErstellen() throws GenerateException {
		LigaTestMeldeListeErstellen testMeldeListeErstellen = new LigaTestMeldeListeErstellen(wkingSpreadsheet, doc);
		testMeldeListeErstellen.run();
	}

	/**
	 * Prueft, dass das Sheet "Spielplan" nach dem Erstellen existiert.
	 */
	@Test
	public void testSpielplanWirdErstellt() throws GenerateException {
		logger.info("testSpielplanWirdErstellt");
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();

		XSpreadsheet sheet = spielPlan.getXSpreadSheet();
		assertThat(sheet).as("Sheet 'Spielplan' muss existieren").isNotNull();
	}

	/**
	 * Prueft die Spielnummern-Spalte: HR-1 bis HR-6 (Hinrunde), dann RR-1 bis RR-6 (Rueckrunde).
	 */
	@Test
	public void testSpielplanNummern() throws GenerateException {
		logger.info("testSpielplanNummern");
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();

		int ersteZeile = LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE;
		int letzteZeile = ersteZeile + ANZ_DATEN_ZEILEN - 1;

		RangeData nummern = RangeHelper.from(spielPlan.getXSpreadSheet(),
				wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(SPIEL_NR_SPALTE, ersteZeile, SPIEL_NR_SPALTE, letzteZeile))
				.getDataFromRange();

		assertThat(nummern).as("Anzahl Datenzeilen").hasSize(ANZ_DATEN_ZEILEN);

		// Hinrunde: HR-1 bis HR-6
		for (int i = 0; i < ANZ_HR_ZEILEN; i++) {
			assertThat(nummern.get(i).get(0).getStringVal())
					.as("Hinrunde Zeile " + (i + 1))
					.isEqualTo("HR-" + (i + 1));
		}
		// Rueckrunde: RR-1 bis RR-6
		for (int i = 0; i < ANZ_HR_ZEILEN; i++) {
			assertThat(nummern.get(ANZ_HR_ZEILEN + i).get(0).getStringVal())
					.as("Rueckrunde Zeile " + (i + 1))
					.isEqualTo("RR-" + (i + 1));
		}
	}

	/** Die Namensformeln tragen dieselbe UUID wie die ausgeblendeten Nummernzellen. */
	@Test
	public void testSpielplanTeamNamenViaUuid() throws GenerateException {
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();
		var namen = new de.petanqueturniermanager.liga.meldeliste.LigaMeldeListeSheetUpdate(wkingSpreadsheet)
				.leseTeamNamenMap();
		for (int seite = 0; seite < 2; seite++) {
			int zeile = LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE;
			Position nr = Position.from(seite == 0 ? LigaSpielPlanSheet.TEAM_A_NR_SPALTE : LigaSpielPlanSheet.TEAM_B_NR_SPALTE, zeile);
			Position name = Position.from(seite == 0 ? NAME_A_SPALTE : NAME_B_SPALTE, zeile);
			int nummer = sheetHlp.getIntFromCell(spielPlan.getXSpreadSheet(), nr);
			if (nummer > 0) {
				String uuid = de.petanqueturniermanager.basesheet.meldeliste.TeamUuidFormel
						.findeUuid(sheetHlp.getFormulaFromCell(spielPlan.getXSpreadSheet(), nr)).orElseThrow();
				assertThat(sheetHlp.getFormulaFromCell(spielPlan.getXSpreadSheet(), name))
						.containsIgnoringCase("PTMUUIDTEAMANZEIGE").contains(uuid).doesNotContain("VLOOKUP", "MATCH(");
				assertThat(sheetHlp.getTextFromCell(spielPlan.getXSpreadSheet(), name)).isEqualTo(namen.get(nummer));
			}
		}
	}

	/**
	 * Prueft, dass die Punkte-Formeln korrekt berechnen: 1 fuer den Gewinner, 0 fuer den Verlierer
	 * und leer wenn beide Siege-Zellen leer sind.
	 */
	@Test
	public void testSpielplanPunkteFormeln() throws GenerateException {
		logger.info("testSpielplanPunkteFormeln");
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();

		// Siege in die ersten drei Zeilen schreiben
		// Zeile 1: Team A gewinnt (SiegeA=1, SiegeB=0)
		// Zeile 2: Team B gewinnt (SiegeA=0, SiegeB=1)
		// Zeile 3: noch kein Ergebnis (SiegeA/SiegeB leer)
		// Zeile 4: ungültiger Gleichstand (Liga kennt kein Unentschieden)
		RangeData siege = new RangeData(new Object[][] { { 1, 0 }, { 0, 1 }, { "", "" }, { 2, 2 } });
		RangeHelper.from(spielPlan.getXSpreadSheet(), wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(LigaSpielPlanSheet.SPIELE_A_SPALTE,
						LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE,
						LigaSpielPlanSheet.SPIELE_B_SPALTE,
						LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE + 3))
				.setDataInRange(siege);
		Lo.qi(XCalculatable.class, doc).calculateAll();

		// Punkte-Formeln lesen
		RangeData punkte = RangeHelper.from(spielPlan.getXSpreadSheet(),
				wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(LigaSpielPlanSheet.PUNKTE_A_SPALTE,
						LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE,
						LigaSpielPlanSheet.PUNKTE_B_SPALTE,
						LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE + 3))
				.getDataFromRange();

		assertThat(punkte).as("Vier Ergebniszeilen erwartet").hasSize(4);
		// Zeile 1: Team A gewinnt
		assertThat(punkte.get(0).get(0).getIntVal()).as("Zeile 1: Punkte A (Gewinner)").isEqualTo(1);
		assertThat(punkte.get(0).get(1).getIntVal()).as("Zeile 1: Punkte B (Verlierer)").isEqualTo(0);
		// Zeile 2: Team B gewinnt
		assertThat(punkte.get(1).get(0).getIntVal()).as("Zeile 2: Punkte A (Verlierer)").isEqualTo(0);
		assertThat(punkte.get(1).get(1).getIntVal()).as("Zeile 2: Punkte B (Gewinner)").isEqualTo(1);
		// Zeile 3: noch kein Ergebnis
		assertThat(punkte.get(2).get(0).getStringVal()).as("Zeile 3: Punkte A leer").isEmpty();
		assertThat(punkte.get(2).get(1).getStringVal()).as("Zeile 3: Punkte B leer").isEmpty();
		// Zeile 4: Gleichstand wird nicht als 0 : 0 gewertet
		assertThat(punkte.get(3).get(0).getStringVal()).as("Zeile 4: Punkte A leer bei Gleichstand").isEmpty();
		assertThat(punkte.get(3).get(1).getStringVal()).as("Zeile 4: Punkte B leer bei Gleichstand").isEmpty();
	}

	/**
	 * Gleich viele Siege sind in der Liga ungültig: beide Siege-Zellen der Zeile werden rot markiert,
	 * gültige oder noch leere Ergebnisse nicht.
	 */
	@Test
	public void testSiegeGleichstandWirdRotMarkiert() throws Exception {
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();
		XSpreadsheet sheet = spielPlan.getXSpreadSheet();
		int ersteZeile = LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE;

		RangeData siege = new RangeData(new Object[][] { { 3, 2 }, { "", "" }, { 3, 3 } });
		RangeHelper.from(sheet, wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(LigaSpielPlanSheet.SPIELE_A_SPALTE, ersteZeile,
						LigaSpielPlanSheet.SPIELE_B_SPALTE, ersteZeile + 2))
				.setDataInRange(siege);
		Lo.qi(XCalculatable.class, doc).calculateAll();

		for (int spalte : new int[] { LigaSpielPlanSheet.SPIELE_A_SPALTE, LigaSpielPlanSheet.SPIELE_B_SPALTE }) {
			assertThat(FehlerregelAuswertung.greift(sheet, spalte, ersteZeile))
					.as("3 : 2 ist gültig, Spalte %d", spalte).isFalse();
			assertThat(FehlerregelAuswertung.greift(sheet, spalte, ersteZeile + 1))
					.as("leeres Ergebnis ist kein Fehler, Spalte %d", spalte).isFalse();
			assertThat(FehlerregelAuswertung.greift(sheet, spalte, ersteZeile + 2))
					.as("3 : 3 ist ungültig, Spalte %d", spalte).isTrue();
		}
	}

	/**
	 * Text, negative Zahlen und Kommazahlen bleiben stehen, werden aber rot markiert, ergeben keine Punkte und zählen
	 * nicht in der Rangliste.
	 */
	@Test
	public void testUngueltigeErgebnisseWerdenRotUndZaehlenNicht() throws Exception {
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();
		XSpreadsheet sheet = spielPlan.getXSpreadSheet();
		int ersteZeile = LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE;
		Object[][] ergebnisse = { { 3, 0, 44, 32 }, { "gfh", 3, 32, 44 }, { 2, -3, 32, 44 }, { 2.5, 3, 32, 44 },
				{ 2, 3, "kjk", 44 }, { 2, 3, 32, -1 }, { 2, 2, 44, 32 } };
		boolean[][] rot = { { false, false, false, false }, { true, false, false, false },
				{ false, true, false, false }, { true, false, false, false }, { false, false, true, false },
				{ false, false, false, true }, { true, true, false, false } };
		RangeHelper.from(sheet, wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(LigaSpielPlanSheet.SPIELE_A_SPALTE, ersteZeile,
						LigaSpielPlanSheet.SPIELPNKT_B_SPALTE, ersteZeile + ergebnisse.length - 1))
				.setDataInRange(new RangeData(ergebnisse));
		Lo.qi(XCalculatable.class, doc).calculateAll();

		for (int i = 0; i < ergebnisse.length; i++) {
			for (int spalte = 0; spalte < rot[i].length; spalte++) {
				assertThat(FehlerregelAuswertung.greift(sheet, LigaSpielPlanSheet.SPIELE_A_SPALTE + spalte,
						ersteZeile + i)).as("Zeile %d, Ergebnisspalte %d", i, spalte).isEqualTo(rot[i][spalte]);
			}
			String punkteHeim = sheetHlp.getTextFromCell(sheet,
					Position.from(LigaSpielPlanSheet.PUNKTE_A_SPALTE, ersteZeile + i));
			assertThat(punkteHeim).as("Punkte Heim, Zeile %d", i).isEqualTo(i == 0 ? "1" : "");
		}

		LigaRanglisteSheet rangliste = new LigaRanglisteSheet(wkingSpreadsheet);
		rangliste.run();
		int begegnungen = RangeHelper.from(rangliste.getXSpreadSheet(), wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				RangePosition.from(RANGLISTE_BEGEGNUNGEN_SPALTE, RANGLISTE_ERSTE_DATEN_ZEILE,
						RANGLISTE_BEGEGNUNGEN_SPALTE, RANGLISTE_ERSTE_DATEN_ZEILE + 3))
				.getDataFromRange().stream().mapToInt(zeile -> zeile.get(0).getIntVal(0)).sum();
		assertThat(begegnungen).as("Nur die gültige Begegnung zählt, je einmal für Heim und Gast").isEqualTo(2);

		LigaRanglisteDirektvergleichSheet direktvergleich = new LigaRanglisteDirektvergleichSheet(wkingSpreadsheet);
		direktvergleich.run();
		int ersteSpalte = LigaRanglisteDirektvergleichSheet.ERSTE_SPALTE_DIREKTVERGLEICH;
		int ersteTeamZeile = LigaRanglisteDirektvergleichSheet.TEAM_NR_HEADER_ZEILE + 1;
		List<Integer> gewertet = RangeHelper
				.from(direktvergleich.getXSpreadSheet(), wkingSpreadsheet.getWorkingSpreadsheetDocument(),
						RangePosition.from(ersteSpalte, ersteTeamZeile, ersteSpalte + 3, ersteTeamZeile + 3))
				.getDataFromRange().stream().flatMap(List::stream).filter(zelle -> zelle.getData() instanceof Number)
				.map(CellData::getIntVal).filter(code -> code != DirektvergleichResult.KEINERGEBNIS.getCode()).toList();
		assertThat(gewertet).as("Direktvergleich wertet dieselbe eine Begegnung wie die Rangliste")
				.containsExactlyInAnyOrder(DirektvergleichResult.GEWONNEN.getCode(),
						DirektvergleichResult.VERLOREN.getCode());
	}

	@Test
	public void testUhrzeitSpalteIstAlsStundeMinuteFormatiert() throws GenerateException {
		logger.info("testUhrzeitSpalteIstAlsStundeMinuteFormatiert");
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();

		int erwartetesFormat = NumberFormatHelper.from(wkingSpreadsheet.getWorkingSpreadsheetDocument())
				.getIdx(UserNumberFormat.TIME);
		Object gesetztesFormat = XPropertyHelper.from(
				sheetHlp.getCell(spielPlan.getXSpreadSheet(),
						Position.from(LigaSpielPlanSheet.UHRZEIT_SPALTE,
								LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE)),
				wkingSpreadsheet.getWorkingSpreadsheetDocument())
				.getProperty(ICommonProperties.NUMBERFORMAT);

		assertThat(gesetztesFormat).as("Uhrzeit-Spalte muss als HH:mm formatiert sein")
				.isEqualTo(erwartetesFormat);
	}

	@Test
	public void testDatumSpalteIstAlsTagMonatJahrKurzFormatiert() throws GenerateException {
		logger.info("testDatumSpalteIstAlsTagMonatJahrKurzFormatiert");
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();

		int erwartetesFormat = NumberFormatHelper.from(wkingSpreadsheet.getWorkingSpreadsheetDocument())
				.getIdx(UserNumberFormat.DATE_SHORT);
		Object gesetztesFormat = XPropertyHelper.from(
				sheetHlp.getCell(spielPlan.getXSpreadSheet(),
						Position.from(LigaSpielPlanSheet.DATUM_SPALTE,
								LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE)),
				wkingSpreadsheet.getWorkingSpreadsheetDocument())
				.getProperty(ICommonProperties.NUMBERFORMAT);

		assertThat(gesetztesFormat).as("Datum-Spalte muss als dd.mm.yy formatiert sein")
				.isEqualTo(erwartetesFormat);
	}

	/**
	 * Regression im Kiosk-Modus: nach Erstaufbau muss ein erneuter
	 * {@link LigaSpielPlanSheet#run()} unter aktivem TurnierModus + Liga-Blattschutz
	 * sauber durchlaufen.
	 */
	@Test
	public void kioskModus_spielplanRebuildUnterSchutz() throws GenerateException {
		LigaSpielPlanSheet spielPlan = new LigaSpielPlanSheet(wkingSpreadsheet);
		spielPlan.run();
		assertThat(spielPlan.getXSpreadSheet()).isNotNull();

		mitKioskModus(TurnierSystem.LIGA, () -> new LigaSpielPlanSheet(wkingSpreadsheet).run());

		assertThat(sheetHlp.findByName(de.petanqueturniermanager.helper.i18n.SheetNamen.spielplan()))
				.as("Spielplan muss nach Kiosk-Rebuild weiterhin existieren")
				.isNotNull();
	}
}
