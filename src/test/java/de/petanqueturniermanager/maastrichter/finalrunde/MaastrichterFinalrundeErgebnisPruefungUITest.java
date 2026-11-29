/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.maastrichter.finalrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.maastrichter.MaastrichterTurnierTestDaten;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;

/**
 * Die Finalrunde prüft alle Vorrunden – auch eine frühere, nicht nur die letzte.
 */
public class MaastrichterFinalrundeErgebnisPruefungUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 25;
	private static final int ANZ_VORRUNDEN = 3;
	private static final int GRUPPEN_GROESSE = 16;

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void ergebnisInErsterVorrundeFehlt_finalrundeErstNachVollstaendigenErgebnissen() throws GenerateException {
		new MaastrichterTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_VORRUNDEN, GRUPPEN_GROESSE)
				.generate(ANZ_VORRUNDEN, false);
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet,
				SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselMaastrichterVorrunde(1)).orElse(null),
				SchweizerAbstractSpielrundeSheet.ERGEBNIS_LAYOUT);

		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new MaastrichterFinalrundeSheet(wkingSpreadsheet).doRun();
		assertThat(finaleAVorhanden()).as("ohne Bestätigung keine Finalrunde").isFalse();

		entfernt.wiederherstellen();
		new MaastrichterFinalrundeSheet(wkingSpreadsheet).doRun();
		assertThat(finaleAVorhanden()).as("vollständige Ergebnisse brauchen keine Rückfrage").isTrue();
	}

	private boolean finaleAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselMaastrichterFinalrunde("A"))
				.isPresent();
	}
}
