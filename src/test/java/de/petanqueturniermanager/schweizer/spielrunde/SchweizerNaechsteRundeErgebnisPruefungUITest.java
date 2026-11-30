/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;

/**
 * Nächste Schweizer-Runde bei fehlenden Ergebnissen: harte Sperre – auch übersprungene Dialoge (im Test „Ja“)
 * erstellen keine Runde.
 */
public class SchweizerNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@Test
	public void fehlendeErgebnisse_sperrenNaechsteRunde() throws GenerateException {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("fehlende Ergebnisse sperren: keine zweite Runde").isFalse();
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselSchweizerSpielrunde(2)).isPresent();
	}
}
