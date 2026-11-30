/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetTestDaten;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Nächste Formule-X-Runde bei fehlenden Ergebnissen: harte Sperre – auch übersprungene Dialoge (im Test „Ja“)
 * erstellen keine Runde.
 */
public class FormuleXNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@Test
	public void fehlendeErgebnisse_sperrenNaechsteRunde() throws GenerateException {
		new FormuleXMeldeListeSheetTestDaten(wkingSpreadsheet, 8).erstelleMeldelisteWithTestdaten();
		new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet).doRun();
		assertThat(runde2Vorhanden()).as("fehlende Ergebnisse sperren: keine zweite Runde").isFalse();
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselFormuleXSpielrunde(2)).isPresent();
	}
}
