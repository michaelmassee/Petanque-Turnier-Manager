/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.meldeliste;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.awt.XTopWindow;
import com.sun.star.frame.XFrame;
import com.sun.star.frame.XInfobarProvider;
import com.sun.star.frame.XModel;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteBlockade;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Ein Hintergrundlauf scheitert in Dokument A am doppelten Namen: Die Infoleiste erscheint nur in A, auch wenn B den
 * Fokus hält, und verschwindet, sobald die Meldeliste ohne doppelten Namen geprüft wurde.
 * <p>
 * Voraussetzung: Extension muss via {@code ./gradlew reinstallExtension} installiert sein.
 */
@DisplayName("Infoleiste Meldeliste blockiert mit zwei Dokumenten")
class MeldelisteBlockadeMehrDokumenteUITest extends BaseCalcUITest {

	private XSpreadsheetDocument blockiert;
	private XSpreadsheetDocument anderes;

	@AfterEach
	void aufraeumen() {
		if (blockiert != null) {
			OfficeDocumentHelper.closeDoc(blockiert);
			blockiert = null;
		}
		if (anderes != null) {
			OfficeDocumentHelper.closeDoc(anderes);
			anderes = null;
		}
	}

	@Test
	@DisplayName("Doppelter Name im Hintergrund: Infoleiste nur im betroffenen Dokument, bis er bereinigt ist")
	void infoleisteNurImBetroffenenDokument() throws Exception {
		blockiert = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
		anderes = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
		WorkingSpreadsheet ws = new WorkingSpreadsheet(starter.getxComponentContext(), blockiert);
		SchweizerMeldeListeSheetNew meldeliste = new SchweizerMeldeListeSheetNew(ws);
		meldeliste.createMeldelisteWithParams(Formation.DOUBLETTE, false, false);
		// Aktuelle Version: nummerierte Meldungen ohne UUID gälten sonst als altes Dokument.
		new DocumentPropertiesHelper(ws).setStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION,
				ExtensionsHelper.from(ws.getxContext()).getVersionNummer());
		schreibeTeams(meldeliste, "Peter", "Schmidt");
		fokussiere(anderes);

		hintergrundUpdate(ws);

		XInfobarProvider leisten = leistenVon(blockiert);
		warteBis(() -> leisten.hasInfobar(MeldelisteBlockade.ID));
		assertThat(leisten.hasInfobar(MeldelisteBlockade.ID)).as("Infoleiste im betroffenen Dokument").isTrue();
		assertThat(leistenVon(anderes).hasInfobar(MeldelisteBlockade.ID))
				.as("das Dokument mit Fokus bleibt ohne Infoleiste").isFalse();

		schreibeTeams(meldeliste, "Klaus", "Weber");
		hintergrundUpdate(ws);

		warteBis(() -> !leisten.hasInfobar(MeldelisteBlockade.ID));
		assertThat(leisten.hasInfobar(MeldelisteBlockade.ID)).as("bereinigt, Infoleiste entfernt").isFalse();
	}

	/** Zwei Teams; der zweite Spieler von Team 2 entscheidet, ob es eine Dublette von Team 1 ist. */
	private void schreibeTeams(SchweizerMeldeListeSheetNew meldeliste, String vorname, String nachname)
			throws Exception {
		RangeData data = new RangeData();
		RowData team1 = data.addNewRow();
		team1.newInt(1);
		team1.newString("Anna");
		team1.newString("Müller");
		team1.newString("Peter");
		team1.newString("Schmidt");
		team1.newEmpty();
		team1.newInt(SchweizerListeDelegate.AKTIV_WERT_NIMMT_TEIL);
		RowData team2 = data.addNewRow();
		team2.newInt(2);
		team2.newString("Anna");
		team2.newString("Müller");
		team2.newString(vorname);
		team2.newString(nachname);
		team2.newEmpty();
		team2.newInt(SchweizerListeDelegate.AKTIV_WERT_NIMMT_TEIL);
		RangeHelper.from(meldeliste.getXSpreadSheet(), blockiert,
				data.getRangePosition(Position.from(0, SchweizerListeDelegate.ERSTE_DATEN_ZEILE))).setDataInRange(data);
	}

	private static void hintergrundUpdate(WorkingSpreadsheet ws) throws InterruptedException {
		SchweizerMeldeListeSheetUpdate update = new SchweizerMeldeListeSheetUpdate(ws);
		update.startSilent();
		update.join(TimeUnit.SECONDS.toMillis(30));
	}

	private static XInfobarProvider leistenVon(XSpreadsheetDocument dokument) {
		return Lo.qi(XInfobarProvider.class, Lo.qi(XModel.class, dokument).getCurrentController());
	}

	private static void fokussiere(XSpreadsheetDocument dokument) {
		XFrame frame = Lo.qi(XModel.class, dokument).getCurrentController().getFrame();
		frame.activate();
		XTopWindow topWindow = Lo.qi(XTopWindow.class, frame.getContainerWindow());
		if (topWindow != null) {
			topWindow.toFront();
		}
	}

	/** Die Leiste ändert sich über {@code LoMainThread.post}, also asynchron. */
	private static void warteBis(BooleanSupplier bedingung) {
		long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (!bedingung.getAsBoolean() && System.nanoTime() < ende) {
			try {
				Thread.sleep(100);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}
}
