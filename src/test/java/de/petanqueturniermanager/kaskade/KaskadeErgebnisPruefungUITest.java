/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.kaskade;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.kaskade.spielrunde.KaskadeSpielrundeSheet;

/**
 * Regression: Auch vor den KO-Feldern wird die letzte Kaskadenrunde auf fehlende Ergebnisse geprüft – vorher
 * wurden die Felder ohne jede Prüfung erstellt.
 */
public class KaskadeErgebnisPruefungUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 12;
	private static final int ANZ_KASKADEN = 2;

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void letzteKaskadenrundeUnvollstaendig_koFelderErstNachVollstaendigenErgebnissen()
			throws GenerateException {
		var testDaten = new KaskadeTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_KASKADEN);
		testDaten.generate(ANZ_KASKADEN, false);
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet,
				SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselKaskadenRunde(ANZ_KASKADEN))
						.orElse(null),
				KaskadeSpielrundeSheet.ERGEBNIS_LAYOUT);

		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(koFeldAVorhanden()).as("ohne Bestätigung keine KO-Felder").isFalse();

		entfernt.wiederherstellen();
		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(koFeldAVorhanden()).as("vollständige Ergebnisse brauchen keine Rückfrage").isTrue();
	}

	private boolean koFeldAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselKaskadenFeld("A")).isPresent();
	}
}
