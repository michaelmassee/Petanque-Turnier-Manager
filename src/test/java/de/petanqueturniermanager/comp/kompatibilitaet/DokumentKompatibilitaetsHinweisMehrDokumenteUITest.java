/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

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
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;

/**
 * Die Infoleiste zur Dokument-Version gehört zum geöffneten Dokument: Ist parallel ein passendes Dokument offen und hält
 * es den Fokus, erscheint die Leiste trotzdem nur im unpassenden.
 * <p>
 * Voraussetzung: Extension muss via {@code ./gradlew reinstallExtension} installiert sein.
 */
@DisplayName("Infoleiste Dokument-Version mit zwei Dokumenten")
class DokumentKompatibilitaetsHinweisMehrDokumenteUITest extends BaseCalcUITest {

	private static final String NEUERE_VERSION = "99.0.0";

	private XSpreadsheetDocument unpassend;
	private XSpreadsheetDocument passend;

	@AfterEach
	void aufraeumen() {
		if (unpassend != null) {
			OfficeDocumentHelper.closeDoc(unpassend);
			unpassend = null;
		}
		if (passend != null) {
			OfficeDocumentHelper.closeDoc(passend);
			passend = null;
		}
	}

	@Test
	@DisplayName("Neueres Dokument zeigt die Infoleiste, das passende mit Fokus nicht")
	void infoleisteNurImUnpassendenDokument() {
		unpassend = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
		passend = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
		alsTurnier(unpassend, NEUERE_VERSION);
		alsTurnier(passend, ExtensionsHelper.from(starter.getxComponentContext()).getVersionNummer());
		fokussiere(passend);

		DokumentKompatibilitaetsHinweis hinweis = new DokumentKompatibilitaetsHinweis(starter.getxComponentContext());
		hinweis.onLoad(unpassend);
		hinweis.onLoad(passend);

		XInfobarProvider leistenUnpassend = leistenVon(unpassend);
		warteBis(() -> leistenUnpassend.hasInfobar(DokumentKompatibilitaetsHinweis.ID));
		assertThat(leistenUnpassend.hasInfobar(DokumentKompatibilitaetsHinweis.ID))
				.as("Infoleiste im neueren Dokument trotz Fokus auf dem anderen").isTrue();
		assertThat(leistenVon(passend).hasInfobar(DokumentKompatibilitaetsHinweis.ID))
				.as("passendes Dokument bleibt ohne Infoleiste").isFalse();
	}

	private static void alsTurnier(XSpreadsheetDocument dokument, String version) {
		DocumentPropertiesHelper eigenschaften = new DocumentPropertiesHelper(dokument);
		eigenschaften.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
				TurnierSystem.SCHWEIZER.getId());
		eigenschaften.setStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION, version);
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

	/** Die Leiste erscheint über {@code LoMainThread.post}, also asynchron. */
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
