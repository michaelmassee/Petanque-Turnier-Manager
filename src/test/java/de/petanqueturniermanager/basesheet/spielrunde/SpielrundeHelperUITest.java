package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.EmptyISheet;
import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Erstellung 13.04.2024 / Michael Massee
 */

public class SpielrundeHelperUITest extends BaseCalcUITest {

	private static final BahnBelegung OHNE_VORRAT = BahnBelegung.ganzeRunde(BahnVorrat.OHNE, Set.of());
	EmptyISheet emptyISheet;
	SpielrundeHintergrundFarbeGeradeStyle spielrundeHintergrundFarbeGeradeStyle;
	SpielrundeHintergrundFarbeUnGeradeStyle spielrundeHintergrundFarbeUnGeradeStyle;

	@BeforeEach
	public void beforeTestSpielrundeHelper() throws GenerateException {
		emptyISheet = new EmptyISheet(wkingSpreadsheet, TurnierSystem.SUPERMELEE, "testErsteSpalte");
		emptyISheet.initSheet();

		spielrundeHintergrundFarbeGeradeStyle = new SpielrundeHintergrundFarbeGeradeStyle(
				BasePropertiesSpalte.DEFAULT_GERADE_BACK_COLOR);

		spielrundeHintergrundFarbeUnGeradeStyle = new SpielrundeHintergrundFarbeUnGeradeStyle(
				BasePropertiesSpalte.DEFAULT_UNGERADE_BACK_COLOR);
	}

	@Test
	public void testErsteSpalte() throws IOException, GenerateException {

		// Prepare
		SpielrundeHelper spielrundeHelper = new SpielrundeHelper(emptyISheet, spielrundeHintergrundFarbeGeradeStyle,
				spielrundeHintergrundFarbeUnGeradeStyle);

		int erstZeile = 2;
		int letzteZeile = 11;
		int nrSpalte = 0;
		int headerZeile1 = 0;

		List<Integer> expectedList = IntStream.range(1, 11).boxed().collect(Collectors.toList()); // endExclusive !!!
		Integer[] expectedArray = expectedList.toArray(new Integer[0]);
		RangeData bahnNrData;

		// Run
		// random nummer
		spielrundeHelper.datenErsteSpalte(SpielrundeSpielbahn.R, erstZeile, letzteZeile, nrSpalte, headerZeile1,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR, OHNE_VORRAT);

		// Validate
		bahnNrData = validateErsteSpalte(nrSpalte, headerZeile1, erstZeile, letzteZeile, "Bahn");
		assertThat(bahnNrData).extracting(t -> t.get(0).getIntVal(-1)).containsAll(expectedList);

		// durchnummerieren
		spielrundeHelper.datenErsteSpalte(SpielrundeSpielbahn.N, erstZeile, letzteZeile, nrSpalte, headerZeile1,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR, OHNE_VORRAT);
		bahnNrData = validateErsteSpalte(nrSpalte, headerZeile1, erstZeile, letzteZeile, "Bahn");
		assertThat(bahnNrData).extracting(t -> t.get(0).getIntVal(-1)).containsExactly(expectedArray);

		spielrundeHelper.datenErsteSpalte(SpielrundeSpielbahn.L, erstZeile, letzteZeile, nrSpalte, headerZeile1,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR, OHNE_VORRAT);
		bahnNrData = validateErsteSpalte(nrSpalte, headerZeile1, erstZeile, letzteZeile, "Bahn");

		assertThat(bahnNrData).extracting(t -> t.get(0).getStringVal()).containsExactly("", "", "", "", "", "", "", "",
				"", ""); // 10 leere felder

		// Bahnvorrat: 10 Partien gleichmäßig über 20 Bahnen
		spielrundeHelper.datenErsteSpalte(SpielrundeSpielbahn.N, erstZeile, letzteZeile, nrSpalte, headerZeile1,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR,
				BahnBelegung.ganzeRunde(BahnVorrat.von(20, ""), Set.of()));
		bahnNrData = validateErsteSpalte(nrSpalte, headerZeile1, erstZeile, letzteZeile, "Bahn");
		assertThat(bahnNrData).extracting(t -> t.get(0).getIntVal(-1)).containsExactly(1, 3, 5, 7, 9, 12, 14, 16, 18,
				20);

		// nur laufende nummer
		spielrundeHelper.datenErsteSpalte(SpielrundeSpielbahn.X, erstZeile, letzteZeile, nrSpalte, headerZeile1,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR, OHNE_VORRAT);
		bahnNrData = validateErsteSpalte(nrSpalte, headerZeile1, erstZeile, letzteZeile, "#");
		assertThat(bahnNrData).extracting(t -> t.get(0).getIntVal(-1))
				.containsExactly(expectedList.toArray(new Integer[0]));
	}

	private RangeData validateErsteSpalte(int nrSpalte, int headerZeile1, int erstZeile, int letzteZeile,
			String headerSt) throws GenerateException {

		String headerVal = sheetHlp.getTextFromCell(emptyISheet.getXSpreadSheet(),
				Position.from(nrSpalte, headerZeile1));
		assertThat(headerVal).isNotNull().isNotEmpty().isEqualTo(headerSt);

		RangePosition bahnNrRange = RangePosition.from(nrSpalte, erstZeile, nrSpalte, letzteZeile);
		RangeData bahnNrData = RangeHelper.from(emptyISheet, bahnNrRange).getDataFromRange();
		assertThat(bahnNrData).isNotNull().isNotEmpty().hasSize(10);
		return bahnNrData;

	}

	/**
	 * Regression im Kiosk-Modus: SpielrundeHelper.datenErsteSpalte muss auch bei
	 * aktivem TurnierModus-Flag auf einem Ad-hoc-Sheet laufen.
	 */
	@Test
	public void kioskModus_datenErsteSpalteLaeuft() throws GenerateException {
		SpielrundeHelper spielrundeHelper = new SpielrundeHelper(emptyISheet,
				spielrundeHintergrundFarbeGeradeStyle, spielrundeHintergrundFarbeUnGeradeStyle);

		mitKioskModus(TurnierSystem.SUPERMELEE, () -> spielrundeHelper.datenErsteSpalte(
				SpielrundeSpielbahn.N, 2, 11, 0, 0,
				BasePropertiesSpalte.DEFAULT_HEADER_BACK_COLOR, OHNE_VORRAT));

		String headerVal = sheetHlp.getTextFromCell(emptyISheet.getXSpreadSheet(), Position.from(0, 0));
		assertThat(headerVal).isEqualTo("Bahn");
	}

}
