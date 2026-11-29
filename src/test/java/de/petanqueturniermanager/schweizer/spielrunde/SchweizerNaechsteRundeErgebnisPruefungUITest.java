/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;

/**
 * Nächste Schweizer Runde bei fehlenden Ergebnissen: Rückfrage mit „Nein“ bricht ab, „Ja“ erstellt die Runde.
 */
public class SchweizerNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void fehlendeErgebnisse_neinBrichtAb_jaErstelltRunde() throws GenerateException {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("ohne Bestätigung keine zweite Runde").isFalse();

		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("nach Bestätigung entsteht die zweite Runde").isTrue();
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselSchweizerSpielrunde(2)).isPresent();
	}
}
