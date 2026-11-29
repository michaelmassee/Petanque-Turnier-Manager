/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetTestDaten;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Nächste Formule-X-Runde bei fehlenden Ergebnissen: Rückfrage mit „Nein“ bricht ab, „Ja“ erstellt die Runde.
 */
public class FormuleXNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void fehlendeErgebnisse_neinBrichtAb_jaErstelltRunde() throws GenerateException {
		new FormuleXMeldeListeSheetTestDaten(wkingSpreadsheet, 8).erstelleMeldelisteWithTestdaten();
		new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("ohne Bestätigung keine zweite Runde").isFalse();

		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
		new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("nach Bestätigung entsteht die zweite Runde").isTrue();
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselFormuleXSpielrunde(2)).isPresent();
	}
}
