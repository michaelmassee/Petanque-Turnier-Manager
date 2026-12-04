/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveBeobachter;
import de.petanqueturniermanager.ptmonline.PtmOnlineRegistrationMapping;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;

/**
 * Regression: In einem Turnierdokument ohne PTM-Online-Verbindung waren alle PTM-Online-Menüpunkte aktiv. Jetzt ist
 * dort nur „Verbinden“ aktiv. Zwei Dokumente gleichzeitig offen, das unverbundene zuletzt geöffnet: Jedes Dokument
 * erhält den Status seiner eigenen Verbindung.
 */
class PtmOnlineMenuVerbindungUITest extends BaseCalcUITest {

	private static final String TURNIER_ID = "t1";

	private XSpreadsheetDocument unverbunden;
	private Object vorherigerKontext;

	@BeforeEach
	void verbundenesUndUnverbundenesTurnier() throws Exception {
		vorherigerKontext = ProtocolHandlerTestSupport.getSharedContext();
		ProtocolHandlerTestSupport.setSharedContext(starter.getxComponentContext());
		LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(
				new LibreOfficePtmOnlineSpeicher.Zugangsdaten("test", "http://127.0.0.1", true));

		new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(Formation.TETE, false, false);
		docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
				TurnierSystem.SCHWEIZER.getId());
		OnlineTournamentDto turnier = new OnlineTournamentDto();
		turnier.id = TURNIER_ID;
		turnier.name = "Testturnier";
		new PtmOnlineRegistrationMapping(wkingSpreadsheet, TurnierSystem.SCHWEIZER, null).verbinden(turnier,
				new SyncBindingDto(true, "e9e9caec-e0b1-4fe0-8fee-a229279b9f73", 1),
				"01234567890123456789012345678901");

		unverbunden = OfficeDocumentHelper.from(loader).createCalc();
		new DocumentPropertiesHelper(new WorkingSpreadsheet(starter.getxComponentContext(), unverbunden))
				.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, TurnierSystem.SCHWEIZER.getId());
	}

	@AfterEach
	void aufraeumen() throws Exception {
		if (unverbunden != null) {
			OfficeDocumentHelper.closeDoc(unverbunden);
		}
		PtmOnlineLiveBeobachter.zuruecksetzenFuerTest();
		LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(null);
		ProtocolHandlerTestSupport.setSharedContext(vorherigerKontext);
	}

	@Test
	void ohneVerbindungNurVerbindenAktiv() {
		assertThat(ProtocolHandler.istOnlineBefehlAktiv(ProtocolHandler.CMD_PTMONLINE_TURNIER_VERBINDEN, unverbunden))
				.as("Verbinden ohne Verbindung").isTrue();
		for (String befehl : verbindungsBefehle()) {
			assertThat(ProtocolHandler.istOnlineBefehlAktiv(befehl, unverbunden)).as("%s ohne Verbindung", befehl)
					.isFalse();
			assertThat(ProtocolHandler.istOnlineBefehlAktiv(befehl, doc)).as("%s im verbundenen Dokument", befehl)
					.isTrue();
		}
	}

	private static String[] verbindungsBefehle() {
		return new String[] { ProtocolHandler.CMD_PTMONLINE_VERBINDUNG_TRENNEN,
				ProtocolHandler.CMD_PTMONLINE_ANMELDUNGEN_IMPORTIEREN,
				ProtocolHandler.CMD_PTMONLINE_ZUORDNUNG_WIEDERHERSTELLEN,
				ProtocolHandler.CMD_PTMONLINE_SYNC_PAUSIEREN, ProtocolHandler.CMD_PTMONLINE_SYNC_FORTSETZEN,
				ProtocolHandler.CMD_PTMONLINE_KONFLIKTLISTE_OEFFNEN,
				ProtocolHandler.CMD_PTMONLINE_ERGEBNISMELDUNGEN_ABHOLEN,
				ProtocolHandler.CMD_PTMONLINE_IM_BROWSER_OEFFNEN, ProtocolHandler.CMD_PTMONLINE_TURNIERSEITE_OEFFNEN,
				ProtocolHandler.CMD_PTMONLINE_LIVE_QR_OEFFNEN, ProtocolHandler.CMD_PTMONLINE_KURZLINK_ANZEIGEN,
				ProtocolHandler.CMD_PTMONLINE_TURNIER_ABSCHLIESSEN };
	}
}
