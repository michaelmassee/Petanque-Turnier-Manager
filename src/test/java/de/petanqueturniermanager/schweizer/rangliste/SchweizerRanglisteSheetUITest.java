package de.petanqueturniermanager.schweizer.rangliste;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.frame.XModel;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetView;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellvalue.NumberCellValue;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.rangliste.RangListeSpalte;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerTurnierTestDaten;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerFreilosBuchholzModus;

/**
 * UI-Tests für das Schweizer Rangliste-Sheet.
 * Prüft die korrekte Befüllung aller Spalten nach Turniergenerierung.
 */
public class SchweizerRanglisteSheetUITest extends BaseCalcUITest {

	private static final Logger logger = LogManager.getLogger(SchweizerRanglisteSheetUITest.class);

	private static final int ANZ_TEAMS  = 16;
	private static final int ANZ_RUNDEN = 3;

	private SchweizerTurnierTestDaten testDaten;

	@BeforeEach
	public void setup() {
		testDaten = new SchweizerTurnierTestDaten(wkingSpreadsheet);
	}

	/** Liest alle Rangliste-Datenspalten (TEAM_NR bis PUNKTE_DIFF), ANZ_TEAMS Zeilen. */
	private RangeData ladeRanglisteDaten() throws GenerateException {
		XSpreadsheet rangliste = sheetHlp.findByName(SheetNamen.rangliste());
		assertThat(rangliste).as("Rangliste-Sheet muss vorhanden sein").isNotNull();

		RangePosition ranglisteRange = RangePosition.from(
				SchweizerRanglisteSheet.TEAM_NR_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE,
				SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE + ANZ_TEAMS - 1);
		return RangeHelper
				.from(rangliste, wkingSpreadsheet.getWorkingSpreadsheetDocument(), ranglisteRange)
				.getDataFromRange();
	}

	@Test
	public void ranglisteKannSpielernamenOderTeamnummerUnabhaengigVonDerSpielrundeAnzeigen()
			throws GenerateException {
		testDaten.generate(1, false);
		var konfiguration = testDaten.naechsteSpielrunde.getKonfigurationSheet();

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.NAME);
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
		assertThat(ladeRanglisteDaten())
				.extracting(zeile -> zeile.get(SchweizerRanglisteSheet.TEAM_NAME_SPALTE).getStringVal())
				.anySatisfy(name -> assertThat(name).startsWith("Team "));

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.SPIELERNAMEN);
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
		RangeData mitSpielernamen = ladeRanglisteDaten();
		assertThat(mitSpielernamen)
				.extracting(zeile -> zeile.get(SchweizerRanglisteSheet.TEAM_NAME_SPALTE).getStringVal())
				.anySatisfy(name -> assertThat(name).contains(" / "));

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.NR);
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
		for (RowData zeile : ladeRanglisteDaten()) {
			assertThat(zeile.get(SchweizerRanglisteSheet.TEAM_NAME_SPALTE).getStringVal())
					.isEqualTo(String.valueOf(zeile.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal()));
		}
	}

	/**
	 * Regression Issue #48: Das Update schrieb die Namen im neuen Modus, ließ aber die alte Überschrift stehen.
	 * Läuft unter Blattschutz, weil die Rangliste im Turniermodus gesperrt ist.
	 */
	@Test
	public void updatePfadSchreibtKopfPassendZurTeamAnzeige() throws GenerateException {
		testDaten.generate(1, false);
		var konfiguration = testDaten.naechsteSpielrunde.getKonfigurationSheet();
		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.NAME);
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.SPIELERNAMEN);
		mitKioskModus(TurnierSystem.SCHWEIZER, () -> new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(kopfDerNamensspalte()).isEqualTo(I18n.get("column.header.spieler"));
		assertThat(ladeRanglisteDaten())
				.extracting(zeile -> zeile.get(SchweizerRanglisteSheet.TEAM_NAME_SPALTE).getStringVal())
				.anySatisfy(name -> assertThat(name).contains(" / "));

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.NR);
		mitKioskModus(TurnierSystem.SCHWEIZER, () -> new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(istSpalteSichtbar(rangliste(), SchweizerRanglisteSheet.TEAM_NAME_SPALTE)).isFalse();

		konfiguration.setRanglisteTeamAnzeige(TeamAnzeige.NAME);
		mitKioskModus(TurnierSystem.SCHWEIZER, () -> new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(istSpalteSichtbar(rangliste(), SchweizerRanglisteSheet.TEAM_NAME_SPALTE)).isTrue();
		assertThat(kopfDerNamensspalte()).isEqualTo(I18n.get("column.header.teamname"));
	}

	private String kopfDerNamensspalte() throws GenerateException {
		return sheetHlp.getTextFromCell(rangliste(),
				Position.from(SchweizerRanglisteSheet.TEAM_NAME_SPALTE, SchweizerRanglisteSheet.HEADER_ZEILE));
	}

	private XSpreadsheet rangliste() throws GenerateException {
		return new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).getXSpreadSheet();
	}

	@Test
	public void testMitBuchholz_GrunddatenKorrekt() throws GenerateException {
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		assertThat(data).as("Rangliste muss " + ANZ_TEAMS + " Einträge haben").hasSize(ANZ_TEAMS);

		assertThat(data)
				.as("Siege müssen zwischen 0 und " + ANZ_RUNDEN + " liegen")
				.extracting(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1))
				.allSatisfy(siege -> assertThat(siege).isBetween(0, ANZ_RUNDEN));

		assertThat(data)
				.as("BHZ muss >= 0 sein")
				.extracting(row -> row.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1))
				.allSatisfy(bhz -> assertThat(bhz).isGreaterThanOrEqualTo(0.0));

		assertThat(data)
				.as("FBHZ muss >= 0 sein")
				.extracting(row -> row.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(-1))
				.allSatisfy(fbhz -> assertThat(fbhz).isGreaterThanOrEqualTo(0.0));

		assertThat(data)
				.as("PLATZ muss zwischen 1 und " + ANZ_TEAMS + " liegen")
				.extracting(row -> row.get(SchweizerRanglisteSheet.PLATZ_SPALTE).getIntVal(-1))
				.allSatisfy(platz -> assertThat(platz).isBetween(1, ANZ_TEAMS));

		assertThat(data)
				.as("TeamNr muss > 0 sein")
				.extracting(row -> row.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal(0))
				.allSatisfy(nr -> assertThat(nr).isGreaterThan(0));
	}

	@Test
	public void testPunkteDiffGleichPlusMinus() throws GenerateException {
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		for (int i = 0; i < data.size(); i++) {
			var row = data.get(i);
			int plus  = row.get(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE).getIntVal(0);
			int minus = row.get(SchweizerRanglisteSheet.PUNKTE_MINUS_SPALTE).getIntVal(0);
			int diff  = row.get(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE).getIntVal(Integer.MIN_VALUE);
			assertThat(diff)
					.as("Zeile %d: PunkteDiff muss PunktePlus - PunkteMinus sein", i + 1)
					.isEqualTo(plus - minus);
		}
	}

	@Test
	public void testSortierungNachSiege() throws GenerateException {
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		for (int i = 0; i < data.size() - 1; i++) {
			int siegeI    = data.get(i).get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0);
			int siegeIp1  = data.get(i + 1).get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0);
			assertThat(siegeI)
					.as("Zeile %d: Siege[i]=%d muss >= Siege[i+1]=%d sein", i + 1, siegeI, siegeIp1)
					.isGreaterThanOrEqualTo(siegeIp1);
		}
	}

	@Test
	public void testPlatzMonotonNichtFallend() throws GenerateException {
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		for (int i = 0; i < data.size() - 1; i++) {
			int platzI   = data.get(i).get(SchweizerRanglisteSheet.PLATZ_SPALTE).getIntVal(0);
			int platzIp1 = data.get(i + 1).get(SchweizerRanglisteSheet.PLATZ_SPALTE).getIntVal(0);
			assertThat(platzI)
					.as("Zeile %d: PLATZ[i]=%d muss <= PLATZ[i+1]=%d sein", i + 1, platzI, platzIp1)
					.isLessThanOrEqualTo(platzIp1);
		}
	}

	@Test
	public void testGleicherPlatzBeiGleichenKriterien() throws GenerateException {
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		for (int i = 0; i < data.size() - 1; i++) {
			var rowI   = data.get(i);
			var rowIp1 = data.get(i + 1);

			int siegeI   = rowI.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0);
			int siegeIp1 = rowIp1.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0);
			double bhzI    = rowI.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(0);
			double bhzIp1  = rowIp1.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(0);
			double fbhzI   = rowI.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(0);
			double fbhzIp1 = rowIp1.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(0);
			int diffI    = rowI.get(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE).getIntVal(0);
			int diffIp1  = rowIp1.get(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE).getIntVal(0);
			int plusI    = rowI.get(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE).getIntVal(0);
			int plusIp1  = rowIp1.get(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE).getIntVal(0);

			boolean alleGleich = siegeI == siegeIp1 && bhzI == bhzIp1
					&& fbhzI == fbhzIp1 && diffI == diffIp1 && plusI == plusIp1;
			if (alleGleich) {
				int platzI   = rowI.get(SchweizerRanglisteSheet.PLATZ_SPALTE).getIntVal(0);
				int platzIp1 = rowIp1.get(SchweizerRanglisteSheet.PLATZ_SPALTE).getIntVal(0);
				assertThat(platzI)
						.as("Zeile %d und %d: Alle Kriterien gleich → PLATZ muss gleich sein", i + 1, i + 2)
						.isEqualTo(platzIp1);
			}
		}
	}

	@Test
	public void testOhneBuchholz_BhzSpaltenNull() throws GenerateException {
		testDaten.naechsteSpielrunde.getKonfigurationSheet()
				.setRankingModus(de.petanqueturniermanager.schweizer.konfiguration.SchweizerRankingModus.OHNE_BUCHHOLZ);
		testDaten.generate();

		RangeData data = ladeRanglisteDaten();

		assertThat(data)
				.as("BHZ_SPALTE muss 0 sein bei OHNE_BUCHHOLZ")
				.extracting(row -> row.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1))
				.allSatisfy(bhz -> assertThat(bhz).isZero());

		assertThat(data)
				.as("FBHZ_SPALTE muss 0 sein bei OHNE_BUCHHOLZ")
				.extracting(row -> row.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(-1))
				.allSatisfy(fbhz -> assertThat(fbhz).isZero());

		assertThat(data)
				.as("Siege müssen befüllt sein")
				.extracting(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1))
				.allSatisfy(siege -> assertThat(siege).isBetween(0, ANZ_RUNDEN));
	}

	/**
	 * Prüft dass die Rangliste korrekt neu aufgebaut wird nachdem Ergebnisse direkt
	 * in der Spielrunde geändert wurden (dirty-Flag + manueller Rebuild).
	 * <p>
	 * Szenario:
	 * <ol>
	 *   <li>Vollständiges Turnier generieren (3 Runden + Rangliste)</li>
	 *   <li>Alle Ergebnis-Zellen der 1. Spielrunde auf 0 setzen</li>
	 *   <li>Rangliste neu aufbauen (simuliert Tab-Wechsel zur Rangliste)</li>
	 *   <li>Kein Team kann mehr als ANZ_RUNDEN-1 Siege haben (Runde 1 ergab 0:0)</li>
	 * </ol>
	 */
	@Test
	public void testLiveUpdate_NachErgebnisaenderung() throws GenerateException {
		testDaten.generate();

		// Siegesumme vor der Änderung – mindestens ein Team hat > 0 Siege
		int siegeSummeVorher = ladeRanglisteDaten().stream()
				.mapToInt(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0))
				.sum();
		assertThat(siegeSummeVorher)
				.as("Vor Änderung muss Siegesumme > 0 sein")
				.isGreaterThan(0);

		// 1. Spielrunde: alle Ergebnis-Zellen auf 0 setzen
		String rundeSheetName = "1. " + SchweizerAbstractSpielrundeSheet.SHEET_NAMEN;
		XSpreadsheet runde1 = sheetHlp.findByName(rundeSheetName);
		assertThat(runde1).as("1. Spielrunde muss existieren").isNotNull();
		nulleErgebnisse(runde1);

		// Rangliste aktualisieren – simuliert den Tab-Wechsel (Listener verwendet SchweizerRanglisteSheetUpdate)
		logger.info("testLiveUpdate: Starte doRun() – Thread='{}'", Thread.currentThread().getName());
		new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun();
		logger.info("testLiveUpdate: doRun() beendet – Thread='{}'", Thread.currentThread().getName());

		// Nach dem Nullen der 1. Runde darf kein Team mehr als ANZ_RUNDEN-1 Siege haben
		RangeData nachher = ladeRanglisteDaten();
		logger.info("testLiveUpdate: Rangliste nach Rebuild ({} Zeilen):", nachher.size());
		for (int i = 0; i < nachher.size(); i++) {
			var row = nachher.get(i);
			logger.info("  Zeile {}: TeamNr={}, Siege={}, BHZ={}, FBHZ={}, Punkte+={}, Punkte-={}, Diff={}",
					i + 1,
					row.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal(-1),
					row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1),
					row.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1),
					row.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(-1),
					row.get(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE).getIntVal(-1),
					row.get(SchweizerRanglisteSheet.PUNKTE_MINUS_SPALTE).getIntVal(-1),
					row.get(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE).getIntVal(-1));
		}
		assertThat(nachher)
				.as("Nach Nullen der 1. Runde darf kein Team mehr als %d Siege haben", ANZ_RUNDEN - 1)
				.extracting(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(Integer.MAX_VALUE))
				.allSatisfy(siege -> assertThat(siege).isLessThanOrEqualTo(ANZ_RUNDEN - 1));

		// Gesamtsiegezahl muss kleiner geworden sein
		int siegeSummeNachher = nachher.stream()
				.mapToInt(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0))
				.sum();
		logger.info("testLiveUpdate: siegeSummeVorher={}, siegeSummeNachher={}", siegeSummeVorher, siegeSummeNachher);
		assertThat(siegeSummeNachher)
				.as("Siegesumme muss nach Nullen der 1. Runde kleiner sein als vorher (%d)", siegeSummeVorher)
				.isLessThan(siegeSummeVorher);
	}

	/**
	 * Prüft dass ein direkter {@code doRun()}-Aufruf (ohne {@link SheetRunner#run()})
	 * das Rangliste-Sheet NICHT als aktives Sheet setzt.
	 * <p>
	 * Hintergrund: {@code setActiveSheet()} am Ende von {@code doRunIntern()} löst den
	 * {@code SelectionChangeListener} aus. Der {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncListener}
	 * prüft {@code SheetRunner.isRunning()} – ist dieses {@code false} (Direktaufruf),
	 * würde er sofort einen zweiten konkurrierenden {@code doRun()} starten und das Sheet
	 * korrumpieren. Der Fix: {@code setActiveSheet()} wird nur aufgerufen wenn
	 * {@code SheetRunner.isRunning() == true}.
	 */
	@Test
	public void testDirektAufruf_AktiviertNichtDasRanglisteSheet() throws GenerateException {
		testDaten.generate();

		// Explizit ein anderes Sheet aktivieren (≠ Rangliste)
		String rundeSheetName = "1. " + SchweizerAbstractSpielrundeSheet.SHEET_NAMEN;
		XSpreadsheet runde1 = sheetHlp.findByName(rundeSheetName);
		assertThat(runde1).as("1. Spielrunde muss existieren").isNotNull();
		sheetHlp.setActiveSheet(runde1);

		XSpreadsheet ranglisteSheet = sheetHlp.findByName(SheetNamen.rangliste());
		assertThat(ranglisteSheet).as("Rangliste muss vorhanden sein").isNotNull();

		// Sicherstellen: kein laufender SheetRunner (Direktaufruf-Szenario)
		assertThat(SheetRunner.isRunning())
				.as("isRunning muss false sein vor direktem doRun()")
				.isFalse();

		// Direktaufruf – isRunning bleibt false während des gesamten Aufrufs
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();

		// Das aktive Sheet darf NICHT die Rangliste sein.
		// Wäre sie es, hätte setActiveSheet() den SelectionChangeListener ausgelöst,
		// der (isRunning=false) sofort einen zweiten konkurrierenden doRun() startet.
		assertThat(aktivesSheet())
				.as("Direktes doRun() darf setActiveSheet() nicht aufrufen (würde SheetSyncListener triggern)")
				.isNotSameAs(ranglisteSheet);
	}

	/**
	 * Regression im Kiosk-Modus: Nach Ergebnis-Änderung in der 1. Spielrunde muss das
	 * {@link SchweizerRanglisteSheetUpdate#doRun()} auch unter aktivem TurnierModus +
	 * voll gesperrtem Rangliste-Sheet laufen, die Siegesumme reduzieren und den
	 * Blattschutz danach intakt lassen. Stellt den Lazy-Unprotect-Pfad in
	 * {@code RangeHelper.setDataInRange} pro UITest-Klasse sicher.
	 */
	@Test
	public void kioskModus_ranglisteUpdateAufGesperrtemSheet_funktioniert() throws GenerateException {
		testDaten.generate();

		String rundeSheetName = "1. " + SchweizerAbstractSpielrundeSheet.SHEET_NAMEN;
		XSpreadsheet runde1 = sheetHlp.findByName(rundeSheetName);
		assertThat(runde1).as("1. Spielrunde muss existieren").isNotNull();
		nulleErgebnisse(runde1);

		int siegeVorher = ladeRanglisteDaten().stream()
				.mapToInt(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0))
				.sum();

		mitKioskModus(TurnierSystem.SCHWEIZER, () ->
				new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun());

		int siegeNachher = ladeRanglisteDaten().stream()
				.mapToInt(row -> row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(0))
				.sum();
		assertThat(siegeNachher)
				.as("Siegesumme nach Kiosk-Update muss kleiner sein als vorher (%d)", siegeVorher)
				.isLessThan(siegeVorher);
	}

	/**
	 * Regressionstest: eine bereits gepaarte, aber noch nicht gespielte Folgerunde
	 * darf nicht in die BHZ/FBHZ-Berechnung einfließen.
	 * <p>
	 * Szenario: Nur Runde 1 wird mit Ergebnissen gefüllt, Runde 2 wird nur gepaart
	 * (keine Ergebnisse eingetragen). Nach Runde 1 hat jedes Team genau einen
	 * gespielten Gegner, daher muss BHZ = 1 - Siege gelten: Sieger (Siege=1) trafen
	 * auf einen Verlierer (Siege=0) → BHZ=0; Verlierer (Siege=0) trafen auf den
	 * Sieger (Siege=1) → BHZ=1. Vor dem Fix floss der noch ungespielte
	 * Runde-2-Gegner zusätzlich in die Summe ein.
	 */
	@Test
	public void testBuchholzIgnoriertUngespielteFolgerunde() throws GenerateException {
		testDaten.generate(1, false);
		testDaten.naechsteSpielrunde.doRun(); // Runde 2 nur paaren, keine Ergebnisse eintragen

		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();

		RangeData data = ladeRanglisteDaten();
		assertThat(data).hasSize(ANZ_TEAMS);

		for (RowData row : data) {
			int siege = row.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1);
			double bhz = row.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1);
			assertThat(bhz)
					.as("Nach Runde 1 (Runde 2 nur gepaart, ungespielt) muss BHZ = 1 - Siege(=%d) sein", siege)
					.isEqualTo(1.0 - siege);
		}
	}

	/**
	 * Regressionstest: Ein Freilos-Team (ungerade Teamanzahl) muss die konfigurierten
	 * Freispiel-Punkte (Default 13:7) in der Rangliste verbucht bekommen – nicht 0:0.
	 * <p>
	 * Vor dem Fix wurde bei einem Freilos nur der Sieg gezählt, die in der Spielrunde
	 * bereits vorbelegten Freispiel-Punkte aber nie in die Rangliste übernommen.
	 */
	@Test
	public void testFreilosBekommtFreispielPunkte() throws GenerateException {
		int anzTeamsUngerade = ANZ_TEAMS + 1;
		testDaten = new SchweizerTurnierTestDaten(wkingSpreadsheet, anzTeamsUngerade,
				TeamAnzeige.NR);
		testDaten.generate(1, true);

		int freispielPlus = testDaten.naechsteSpielrunde.getKonfigurationSheet().getFreispielPunktePlus();
		int freispielMinus = testDaten.naechsteSpielrunde.getKonfigurationSheet().getFreispielPunkteMinus();

		String rundeSheetName = "1. " + SchweizerAbstractSpielrundeSheet.SHEET_NAMEN;
		XSpreadsheet runde1 = sheetHlp.findByName(rundeSheetName);
		assertThat(runde1).as("1. Spielrunde muss existieren").isNotNull();
		int freilosTeamNr = ermittleFreilosTeamNr(runde1, anzTeamsUngerade);
		assertThat(freilosTeamNr).as("Bei ungerader Teamanzahl muss genau ein Freilos existieren").isGreaterThan(0);

		XSpreadsheet rangliste = sheetHlp.findByName(SheetNamen.rangliste());
		assertThat(rangliste).as("Rangliste-Sheet muss vorhanden sein").isNotNull();
		RangePosition ranglisteRange = RangePosition.from(
				SchweizerRanglisteSheet.TEAM_NR_SPALTE, SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE,
				SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE + anzTeamsUngerade - 1);
		RangeData data = RangeHelper
				.from(rangliste, wkingSpreadsheet.getWorkingSpreadsheetDocument(), ranglisteRange)
				.getDataFromRange();

		RowData freilosZeile = data.stream()
				.filter(row -> row.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal(-1) == freilosTeamNr)
				.findFirst()
				.orElseThrow();

		assertThat(freilosZeile.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1))
				.as("Freilos-Team muss als Sieg gezählt werden").isEqualTo(1);
		assertThat(freilosZeile.get(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE).getIntVal(-1))
				.as("Freilos-Team muss die konfigurierten Freispiel-Punkte+ (%d) verbucht bekommen", freispielPlus)
				.isEqualTo(freispielPlus);
		assertThat(freilosZeile.get(SchweizerRanglisteSheet.PUNKTE_MINUS_SPALTE).getIntVal(-1))
				.as("Freilos-Team muss die konfigurierten Freispiel-Punkte- (%d) verbucht bekommen", freispielMinus)
				.isEqualTo(freispielMinus);
		assertThat(freilosZeile.get(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE).getIntVal(Integer.MIN_VALUE))
				.as("Punkte-Differenz des Freilos-Teams muss Freispiel+ - Freispiel- sein")
				.isEqualTo(freispielPlus - freispielMinus);
	}

	/**
	 * Issue #18: Die Freilos-Spalte zeigt je Team die Runden mit Freilos („1, 3“), Teams ohne Freilos
	 * bleiben leer. Ist die Spalte eingeschaltet, ist sie bei ungerader Teamanzahl sichtbar.
	 */
	@Test
	public void testFreilosSpalteZeigtFreilosRunden() throws GenerateException {
		int anzTeamsUngerade = ANZ_TEAMS + 1;
		testDaten = new SchweizerTurnierTestDaten(wkingSpreadsheet, anzTeamsUngerade, TeamAnzeige.NR);
		testDaten.generate(ANZ_RUNDEN, true);
		testDaten.naechsteSpielrunde.getKonfigurationSheet().setRanglisteFreilosSpalteAnzeigen(true);

		Map<Integer, String> erwartet = erwarteteFreilosTexte(anzTeamsUngerade);
		assertThat(erwartet).as("Bei ungerader Teamanzahl muss es Freilose geben").isNotEmpty();

		var rangliste = new SchweizerRanglisteSheetUpdate(wkingSpreadsheet);
		rangliste.doRun();
		XSpreadsheet sheet = rangliste.getXSpreadSheet();
		assertThat(istSpalteSichtbar(sheet, rangliste.freilosSpalte()))
				.as("Freilos-Spalte muss bei vergebenem Freilos sichtbar sein").isTrue();
		assertThat(leseFreilosTexte(sheet, rangliste.freilosSpalte(), anzTeamsUngerade))
				.as("Freilos-Spalte muss je Team die Freilos-Runden zeigen")
				.isEqualTo(erwartet);
	}

	@Test
	public void testFreilosSpalteAusgeblendetOhneFreilos() throws GenerateException {
		testDaten.generate(1, true);

		var rangliste = new SchweizerRanglisteSheetUpdate(wkingSpreadsheet);
		assertThat(istSpalteSichtbar(rangliste.getXSpreadSheet(), rangliste.freilosSpalte()))
				.as("Bei gerader Teamanzahl gibt es kein Freilos – Spalte muss ausgeblendet sein").isFalse();
	}

	@Test
	public void testFreilosSpalteFolgtDerEinstellungImUpdatePfad() throws GenerateException {
		testDaten = new SchweizerTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS + 1, TeamAnzeige.NR);
		testDaten.generate(1, true);
		var konfiguration = testDaten.naechsteSpielrunde.getKonfigurationSheet();
		assertThat(konfiguration.isRanglisteFreilosSpalteAnzeigen()).as("Default der Einstellung").isFalse();
		var rangliste = new SchweizerRanglisteSheetUpdate(wkingSpreadsheet);
		rangliste.doRun();
		assertThat(istSpalteSichtbar(rangliste.getXSpreadSheet(), rangliste.freilosSpalte()))
				.as("Default aus – Spalte muss trotz Freilos ausgeblendet sein").isFalse();

		konfiguration.setRanglisteFreilosSpalteAnzeigen(true);
		rangliste = new SchweizerRanglisteSheetUpdate(wkingSpreadsheet);
		rangliste.doRun();
		assertThat(istSpalteSichtbar(rangliste.getXSpreadSheet(), rangliste.freilosSpalte()))
				.as("Einstellung an – Spalte muss sichtbar sein").isTrue();

		konfiguration.setRanglisteFreilosSpalteAnzeigen(false);
		rangliste = new SchweizerRanglisteSheetUpdate(wkingSpreadsheet);
		rangliste.doRun();
		assertThat(istSpalteSichtbar(rangliste.getXSpreadSheet(), rangliste.freilosSpalte()))
				.as("Einstellung wieder aus – Spalte muss ausgeblendet sein").isFalse();
	}

	/** Ermittelt aus allen Spielrunden TeamNr → erwarteter Text der Freilos-Spalte. */
	private Map<Integer, String> erwarteteFreilosTexte(int anzTeams) throws GenerateException {
		Map<Integer, String> erwartet = new HashMap<>();
		for (int runde = 1; runde <= ANZ_RUNDEN; runde++) {
			XSpreadsheet rundeSheet = sheetHlp.findByName(runde + ". " + SchweizerAbstractSpielrundeSheet.SHEET_NAMEN);
			assertThat(rundeSheet).as("%d. Spielrunde muss existieren", runde).isNotNull();
			int freilosTeamNr = ermittleFreilosTeamNr(rundeSheet, anzTeams);
			if (freilosTeamNr > 0) {
				erwartet.merge(freilosTeamNr, String.valueOf(runde), (alt, neu) -> alt + ", " + neu);
			}
		}
		return erwartet;
	}

	/** Liest TeamNr → Inhalt der Freilos-Spalte; leere Zellen werden ausgelassen. */
	private Map<Integer, String> leseFreilosTexte(XSpreadsheet sheet, int freilosSpalte, int anzTeams)
			throws GenerateException {
		RangePosition range = RangePosition.from(SchweizerRanglisteSheet.TEAM_NR_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE, freilosSpalte,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE + anzTeams - 1);
		Map<Integer, String> texte = new HashMap<>();
		for (RowData row : RangeHelper.from(sheet, wkingSpreadsheet.getWorkingSpreadsheetDocument(), range)
				.getDataFromRange()) {
			String text = row.get(freilosSpalte).getStringVal();
			if (text != null && !text.isEmpty()) {
				texte.put(row.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal(-1), text);
			}
		}
		return texte;
	}

	/**
	 * Regressionstest für den Punkte+-Tie-Break: Zwei Teams mit identischem Siege/BHZ/FBHZ/
	 * Punkte-Diff, aber unterschiedlichem Punkte+ dürfen NICHT denselben Platz bekommen.
	 * <p>
	 * Vor dem Fix fehlte {@code PUNKTE_PLUS_SPALTE} in {@link SchweizerRanglisteSheet#getRanglisteSpalten()},
	 * obwohl {@link de.petanqueturniermanager.algorithmen.schweizer.SchweizerSystem} Punkte+ bereits
	 * als letzten Tie-Break nach der Punktedifferenz einsortiert. Die Platz-Formel in
	 * {@link RangListeSpalte#upDateRanglisteSpalte()} verglich dadurch nur Siege/BHZ/FBHZ/Diff
	 * und vergab bei einem reinen Punkte+-Unterschied fälschlich denselben Platz.
	 */
	@Test
	public void testPlatzUnterscheidetSichBeiUnterschiedlichemPunktePlus() throws GenerateException {
		testDaten.generate();

		XSpreadsheet rangliste = sheetHlp.findByName(SheetNamen.rangliste());
		assertThat(rangliste).as("Rangliste-Sheet muss vorhanden sein").isNotNull();

		int zeile1 = SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE;
		int zeile2 = zeile1 + 1;

		// Zwei benachbarte Zeilen künstlich auf identisches Siege/BHZ/FBHZ/Diff setzen,
		// aber unterschiedliches Punkte+ (Punkte- passend angepasst, damit Diff gleich bleibt).
		setzeRanglisteZeile(rangliste, zeile1, 2, 3, 4, 20, 10);
		setzeRanglisteZeile(rangliste, zeile2, 2, 3, 4, 18, 8);

		new RangListeSpalte(SchweizerRanglisteSheet.PLATZ_SPALTE, new SchweizerRanglisteSheet(wkingSpreadsheet))
				.upDateRanglisteSpalte();
		wkingSpreadsheet.getxCalculatable().calculateAll();

		RangePosition platzRange = RangePosition.from(
				SchweizerRanglisteSheet.PLATZ_SPALTE, zeile1, SchweizerRanglisteSheet.PLATZ_SPALTE, zeile2);
		RangeData platzData = RangeHelper
				.from(rangliste, wkingSpreadsheet.getWorkingSpreadsheetDocument(), platzRange)
				.getDataFromRange();

		int platz1 = platzData.get(0).get(0).getIntVal(-1);
		int platz2 = platzData.get(1).get(0).getIntVal(-1);

		assertThat(platz1)
				.as("Gleiches Siege/BHZ/FBHZ/Diff, aber unterschiedliches Punkte+ (20 vs 18) muss zu unterschiedlichem Platz führen")
				.isNotEqualTo(platz2);
	}

	/** Schreibt Siege/BHZ/FBHZ/Punkte+/Punkte-/Diff einer einzelnen Rangliste-Zeile. */
	private void setzeRanglisteZeile(XSpreadsheet sheet, int zeile, int siege, int bhz, int fbhz,
			int punktePlus, int punkteMinus) {
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.SIEGE_SPALTE, zeile)).setValue(siege));
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.BHZ_SPALTE, zeile)).setValue(bhz));
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.FBHZ_SPALTE, zeile)).setValue(fbhz));
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE, zeile)).setValue(punktePlus));
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.PUNKTE_MINUS_SPALTE, zeile)).setValue(punkteMinus));
		sheetHlp.setNumberValueInCell(NumberCellValue.from(sheet, Position.from(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE, zeile)).setValue(punktePlus - punkteMinus));
	}

	/**
	 * Sucht in der Spielrunde die Zeile ohne Gegner-Team (Freilos) und liefert die
	 * TeamNr von Team A dieser Zeile, oder -1 falls keine gefunden wurde.
	 */
	private int ermittleFreilosTeamNr(XSpreadsheet rundeSheet, int anzTeams) throws GenerateException {
		RangePosition leseRange = RangePosition.from(
				SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE,
				SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE,
				SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + anzTeams);
		RangeData data = RangeHelper
				.from(rundeSheet, wkingSpreadsheet.getWorkingSpreadsheetDocument(), leseRange)
				.getDataFromRange();

		for (RowData row : data) {
			int nrA = row.get(0).getIntVal(-1);
			if (nrA <= 0) break;
			int nrB = row.get(1).getIntVal(-1);
			if (nrB <= 0) return nrA;
		}
		return -1;
	}

	/** Liefert das aktuell aktive Sheet des Dokuments über die UNO-View-API. */
	private XSpreadsheet aktivesSheet() {
		XSpreadsheetView view = Lo.qi(XSpreadsheetView.class,
				Lo.qi(XModel.class, doc).getCurrentController());
		return view != null ? view.getActiveSheet() : null;
	}

	/**
	 * Setzt alle Ergebnis-Zellen (ERG_TEAM_A und ERG_TEAM_B) in der gegebenen
	 * Spielrunde auf 0. Liest zuerst den Bereich, um die tatsächliche Zeilenzahl
	 * zu bestimmen.
	 */
	private void nulleErgebnisse(XSpreadsheet sheet) throws GenerateException {
		int startZeile = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
		RangePosition leseRange = RangePosition.from(
				SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, startZeile,
				SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE, startZeile + ANZ_TEAMS - 1);

		RangeData data = RangeHelper
				.from(sheet, wkingSpreadsheet.getWorkingSpreadsheetDocument(), leseRange)
				.getDataFromRange();

		for (int i = 0; i < data.size(); i++) {
			RowData row = data.get(i);
			if (row.isEmpty()) break;
			// Prüfen ob Zeile eine echte Paarung enthält (TeamNr A > 0 oder Teamname gesetzt)
			int nrA = row.get(0).getIntVal(0);
			if (nrA <= 0 && (row.get(0).getStringVal() == null || row.get(0).getStringVal().isBlank())) break;

			int zeile = startZeile + i;
			sheetHlp.setNumberValueInCell(
					NumberCellValue.from(sheet, Position.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE, zeile)).setValue(0));
			sheetHlp.setNumberValueInCell(
					NumberCellValue.from(sheet, Position.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE, zeile)).setValue(0));
		}
	}

	// ── Issue #38 Punkt 1: Freilos-Buchholz NEUTRAL ─────────────────────────────

	/**
	 * Neue Turniere starten mit Freilos-Buchholz NULL. Mit NEUTRAL hat das Freilos-Team nach Runde 1 (15 Teams, ein
	 * Freilos) BHZ 0 und FBHZ 1 wie jeder andere Sieger. Eine danach nur ausgeloste, ungespielte Runde 2 zählt nicht als
	 * gewertete Runde – sonst stiege die FBHZ von 1 auf 2.
	 */
	@Test
	public void testFreilosBuchholzNeutral_FreilosTeamWieSiegerUndUngespielteRundeZaehltNicht()
			throws GenerateException {
		int anzTeams = 15;
		var ungeradeTestDaten = new SchweizerTurnierTestDaten(wkingSpreadsheet, anzTeams, TeamAnzeige.NR);
		ungeradeTestDaten.generate(1, false);
		var konfig = ungeradeTestDaten.naechsteSpielrunde.getKonfigurationSheet();
		assertThat(konfig.getFreilosBuchholzModus())
				.as("Neu angelegtes Turnier muss Freilos-Buchholz NULL haben")
				.isEqualTo(SchweizerFreilosBuchholzModus.NULL);
		konfig.setFreilosBuchholzModus(SchweizerFreilosBuchholzModus.NEUTRAL);
		int freilosTeamNr = freilosTeamNr(1);

		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
		pruefeBuchholzNachRundeEins(anzTeams, freilosTeamNr);

		ungeradeTestDaten.naechsteSpielrunde.doRun(); // Runde 2 nur paaren, keine Ergebnisse
		new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
		RowData freilosZeile = ranglisteZeilen(anzTeams).stream()
				.filter(zeile -> zeile.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal() == freilosTeamNr)
				.findFirst().orElseThrow();
		assertThat(freilosZeile.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1))
				.as("Ungespielte Runde 2 darf den Freilos-Buchholz nicht erhöhen").isZero();
		assertThat(freilosZeile.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(-1)).isEqualTo(1.0);
	}

	private void pruefeBuchholzNachRundeEins(int anzTeams, int freilosTeamNr) throws GenerateException {
		var zeilen = ranglisteZeilen(anzTeams);
		assertThat(zeilen).hasSize(anzTeams);
		for (RowData zeile : zeilen) {
			int nr = zeile.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal();
			int siege = zeile.get(SchweizerRanglisteSheet.SIEGE_SPALTE).getIntVal(-1);
			assertThat(zeile.get(SchweizerRanglisteSheet.BHZ_SPALTE).getDoubleVal(-1))
					.as("Team %d (Freilos-Team %d): BHZ nach Runde 1", nr, freilosTeamNr).isEqualTo(1.0 - siege);
			assertThat(zeile.get(SchweizerRanglisteSheet.FBHZ_SPALTE).getDoubleVal(-1))
					.as("Team %d (Freilos-Team %d): FBHZ nach Runde 1 = Siege", nr, freilosTeamNr)
					.isEqualTo((double) siege);
		}
	}

	private List<RowData> ranglisteZeilen(int anzTeams) throws GenerateException {
		XSpreadsheet rangliste = sheetHlp.findByName(SheetNamen.rangliste());
		RangePosition bereich = RangePosition.from(SchweizerRanglisteSheet.TEAM_NR_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE, SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE,
				SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE + anzTeams - 1);
		return RangeHelper.from(rangliste, wkingSpreadsheet.getWorkingSpreadsheetDocument(), bereich)
				.getDataFromRange().stream()
				.filter(zeile -> zeile.get(SchweizerRanglisteSheet.TEAM_NR_SPALTE).getIntVal() > 0).toList();
	}

	private int freilosTeamNr(int runde) throws GenerateException {
		XSpreadsheet spielrunde = sheetHlp.findByName(SheetNamen.spielrunde(runde));
		RangePosition bereich = RangePosition.from(SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE,
				SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE + 1,
				SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + 99);
		return RangeHelper.from(spielrunde, wkingSpreadsheet.getWorkingSpreadsheetDocument(), bereich)
				.getDataFromRange().stream()
				.filter(zeile -> zeile.get(0).getIntVal() > 0 && zeile.get(1).getIntVal(0) <= 0)
				.mapToInt(zeile -> zeile.get(0).getIntVal()).findFirst().orElseThrow();
	}

}
