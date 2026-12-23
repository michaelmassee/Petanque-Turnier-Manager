/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.kaskade;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.kaskade.spielrunde.KaskadeSpielrundeSheet;

/**
 * Harte Sperre bei offenen Ergebnissen: vor der nächsten Kaskadenrunde und – Regression, vorher ungeprüft – vor
 * den KO-Feldern.
 */
public class KaskadeErgebnisPruefungUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 12;
	private static final int ANZ_KASKADEN = 2;

	@Test
	public void ersteKaskadenrundeUnvollstaendig_naechsteRundeErstNachVollstaendigenErgebnissen()
			throws GenerateException {
		var testDaten = new KaskadeTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_KASKADEN);
		testDaten.generate(1, false);
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet, kaskadenRunde(1),
				KaskadeSpielrundeSheet.ERGEBNIS_LAYOUT);

		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(kaskadenRundeVorhanden(2)).as("fehlendes Ergebnis sperrt: keine 2. Kaskadenrunde").isFalse();

		entfernt.wiederherstellen();
		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(kaskadenRundeVorhanden(2)).as("mit vollständigen Ergebnissen geht es weiter").isTrue();
	}

	@Test
	public void gleichstand_sperrtNaechsteKaskadenrunde() throws GenerateException {
		var testDaten = new KaskadeTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_KASKADEN);
		testDaten.generate(1, false);
		ErgebnisEntfernen.alsGleichstandInErsterPaarung(wkingSpreadsheet, kaskadenRunde(1),
				KaskadeSpielrundeSheet.ERGEBNIS_LAYOUT, 13);

		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(kaskadenRundeVorhanden(2)).as("Gleichstand sperrt: keine 2. Kaskadenrunde").isFalse();
	}

	@Test
	public void letzteKaskadenrundeUnvollstaendig_koFelderErstNachVollstaendigenErgebnissen()
			throws GenerateException {
		var testDaten = new KaskadeTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_KASKADEN);
		testDaten.generate(ANZ_KASKADEN, false);
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet, kaskadenRunde(ANZ_KASKADEN),
				KaskadeSpielrundeSheet.ERGEBNIS_LAYOUT);

		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(koFeldAVorhanden()).as("fehlendes Ergebnis sperrt: keine KO-Felder").isFalse();

		entfernt.wiederherstellen();
		testDaten.spielrundeSheet.naechsteRunde();
		assertThat(koFeldAVorhanden()).as("mit vollständigen Ergebnissen geht es weiter").isTrue();
	}

	@Test
	public void koFelderTragenGruppenUeberschrift() throws GenerateException {
		var testDaten = new KaskadeTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, ANZ_KASKADEN);
		testDaten.generate(ANZ_KASKADEN, false);
		testDaten.spielrundeSheet.naechsteRunde();

		assertThat(gruppenBanner("A")).isEqualTo(I18n.get("ko.turnierbaum.gruppe.header", "A"));
		assertThat(gruppenBanner("B")).isEqualTo(I18n.get("ko.turnierbaum.gruppe.header", "B"));
	}

	private XSpreadsheet kaskadenRunde(int rundeNr) {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselKaskadenRunde(rundeNr)).orElse(null);
	}

	private boolean kaskadenRundeVorhanden(int rundeNr) {
		return kaskadenRunde(rundeNr) != null;
	}

	private boolean koFeldAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselKaskadenFeld("A")).isPresent();
	}

	private String gruppenBanner(String buchstabe) {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselKaskadenFeld(buchstabe))
				.map(blatt -> sheetHlp.getTextFromCell(blatt, Position.from(0, 0))).orElse(null);
	}
}
