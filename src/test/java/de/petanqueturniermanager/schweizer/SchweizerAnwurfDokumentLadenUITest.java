/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TeamUuidFormel;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.schweizer.rangliste.SchweizerRanglisteSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;

/**
 * Ein unter LibreOffice 7.4 gespeichertes Schweizer-Turnier mit „Anwurf auslosen“ (zwei Runden) bleibt nach dem
 * Öffnen auswertbar: Die Anwurf-Werte „A“/„B“ vor Team A werden nicht als Mannschaft gelesen.
 */
public class SchweizerAnwurfDokumentLadenUITest extends BaseCalcUITest {

	private static final String DOKUMENT = "anwurf_nach_neu_laden.ods";
	private static final String RUNDE_1 = "1. Spielrunde";
	private static final RangePosition KOPF_BIS_ERSTE_PARTIE = RangePosition.from(
			SchweizerAbstractSpielrundeSheet.BAHN_NR_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE,
			SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE);

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		OfficeDocumentHelper.closeDoc(doc);
		doc = ladeDokument();
		wkingSpreadsheet = new WorkingSpreadsheet(starter.getxComponentContext(), doc);
		sheetHlp = new SheetHelper(starter.getxComponentContext(), doc);
		docPropHelper = new DocumentPropertiesHelper(wkingSpreadsheet);
	}

	@Test
	public void ranglisteNachDemOeffnenOhneFehler() throws InterruptedException {
		SchweizerRanglisteSheet rangliste = new SchweizerRanglisteSheet(wkingSpreadsheet);
		rangliste.start();
		rangliste.join();

		assertThat(rangliste.isLetzterLaufFehlgeschlagen()).as("Rangliste nach dem Öffnen").isFalse();
		pruefeLayoutRunde1();
	}

	private void pruefeLayoutRunde1() {
		XSpreadsheet runde = sheetHlp.findByName(RUNDE_1);
		String[][] formeln = sheetHlp.getFormulaArrayFromRange(runde, KOPF_BIS_ERSTE_PARTIE);
		String[] kopf = formeln[SchweizerAbstractSpielrundeSheet.ERSTE_HEADER_ZEILE];
		String[] erstePartie = formeln[SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE];
		assertThat(kopf[SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE]).as("Anwurf-Kopf")
				.isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(erstePartie[SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE]).as("Anwurf der ersten Partie")
				.isIn("A", "B");
		assertThat(TeamUuidFormel.findeUuid(erstePartie[SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE]))
				.as("Team A mit UUID").isPresent();
		assertThat(TeamUuidFormel.findeUuid(erstePartie[SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE]))
				.as("Team B mit UUID").isPresent();
	}

	private XSpreadsheetDocument ladeDokument() {
		try (InputStream quelle = getClass().getResourceAsStream(DOKUMENT)) {
			assertThat(quelle).as("Testdokument " + DOKUMENT).isNotNull();
			Path ziel = Files.createTempFile("ptm-anwurf-", ".ods");
			ziel.toFile().deleteOnExit();
			Files.copy(quelle, ziel, StandardCopyOption.REPLACE_EXISTING);
			PropertyValue versteckt = new PropertyValue();
			versteckt.Name = "Hidden";
			versteckt.Value = Boolean.parseBoolean(System.getProperty("uitest.headless", "false"));
			XComponent geladen = loader.loadComponentFromURL(ziel.toUri().toString(), "_blank", 0,
					new PropertyValue[] { versteckt });
			return Lo.qi(XSpreadsheetDocument.class, geladen);
		} catch (IOException | com.sun.star.uno.Exception e) {
			throw new IllegalStateException("Testdokument " + DOKUMENT + " nicht ladbar", e);
		}
	}
}
