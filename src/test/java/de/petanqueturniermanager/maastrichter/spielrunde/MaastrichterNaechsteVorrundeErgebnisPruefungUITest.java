/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.maastrichter.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.maastrichter.MaastrichterTurnierTestDaten;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;

/**
 * Nächste Maastrichter Vorrunde: Fehlende Ergebnisse und Gleichstände sperren hart – auch übersprungene Dialoge
 * (im Test „Ja“) erstellen keine Vorrunde.
 */
public class MaastrichterNaechsteVorrundeErgebnisPruefungUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 12;
	private static final int ANZ_VORRUNDEN = 3;
	private static final int GRUPPEN_GROESSE = 16;

	@Test
	public void ergebnisFehlt_naechsteVorrundeErstNachVollstaendigenErgebnissen() throws GenerateException {
		erzeugeErsteVorrunde();
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet, vorrunde(1),
				SchweizerAbstractSpielrundeSheet.ERGEBNIS_LAYOUT);

		new MaastrichterSpielrundeSheetNaechste(wkingSpreadsheet).erstelleNaechsteVorrunde();
		assertThat(vorrunde(2)).as("fehlendes Ergebnis sperrt: keine 2. Vorrunde").isNull();

		entfernt.wiederherstellen();
		new MaastrichterSpielrundeSheetNaechste(wkingSpreadsheet).erstelleNaechsteVorrunde();
		assertThat(vorrunde(2)).as("mit vollständigen Ergebnissen geht es weiter").isNotNull();
	}

	@Test
	public void gleichstand_sperrtNaechsteVorrunde() throws GenerateException {
		erzeugeErsteVorrunde();
		ErgebnisEntfernen.alsGleichstandInErsterPaarung(wkingSpreadsheet, vorrunde(1),
				SchweizerAbstractSpielrundeSheet.ERGEBNIS_LAYOUT, 13);

		new MaastrichterSpielrundeSheetNaechste(wkingSpreadsheet).erstelleNaechsteVorrunde();
		assertThat(vorrunde(2)).as("Gleichstand sperrt: keine 2. Vorrunde").isNull();
	}

	private void erzeugeErsteVorrunde() throws GenerateException {
		new MaastrichterTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_VORRUNDEN, GRUPPEN_GROESSE).generate(1, false);
	}

	private XSpreadsheet vorrunde(int nr) {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselMaastrichterVorrunde(nr)).orElse(null);
	}
}
