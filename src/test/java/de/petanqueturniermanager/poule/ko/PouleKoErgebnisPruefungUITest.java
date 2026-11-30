/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.poule.ko;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.poule.PouleTurnierTestDaten;
import de.petanqueturniermanager.poule.vorrunde.AbstractPouleVorrundeSheet;

/**
 * Die KO-Runde prüft die Vorrunde auf fehlende Ergebnisse.
 */
public class PouleKoErgebnisPruefungUITest extends BaseCalcUITest {

	@Test
	public void vorrundeUnvollstaendig_koErstNachVollstaendigenErgebnissen() throws GenerateException {
		new PouleTurnierTestDaten(wkingSpreadsheet).generate();
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet,
				SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_POULE_VORRUNDE).orElse(null),
				AbstractPouleVorrundeSheet.ERGEBNIS_LAYOUT);

		new PouleKoSheet(wkingSpreadsheet).doRun();
		assertThat(koAVorhanden()).as("fehlendes Ergebnis sperrt: keine KO-Runde").isFalse();

		entfernt.wiederherstellen();
		new PouleKoSheet(wkingSpreadsheet).doRun();
		assertThat(koAVorhanden()).as("mit vollständigen Ergebnissen geht es weiter").isTrue();
	}

	private boolean koAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselPouleKo("A")).isPresent();
	}
}
