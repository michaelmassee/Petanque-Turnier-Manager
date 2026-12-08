/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class WhatsAppBridgeStatusTest {

	@BeforeEach
	void setUp() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void abgelehnteVerbindungNenntCodeUndUpdateHinweis() {
		assertThat(WhatsAppBridgeStatus.beschreibe("disconnected:405"))
				.isEqualTo(I18n.get("whatsapp.bridge.status.abgelehnt", "405"))
				.contains("405")
				.contains("aktualisieren");
	}

	@Test
	void abmeldungWirdVerstaendlichBeschrieben() {
		assertThat(WhatsAppBridgeStatus.beschreibe("disconnected:logged_out"))
				.isEqualTo(I18n.get("whatsapp.bridge.status.abgemeldet"));
	}

	@Test
	void andereTrennungNenntDenCode() {
		assertThat(WhatsAppBridgeStatus.beschreibe("disconnected:428"))
				.isEqualTo(I18n.get("whatsapp.bridge.status.getrennt", "428"))
				.contains("428");
	}

	@Test
	void sonstigeZustaendeBleibenUnveraendert() {
		assertThat(WhatsAppBridgeStatus.beschreibe("starting")).isEqualTo("starting");
		assertThat(WhatsAppBridgeStatus.beschreibe("error:Timeout")).isEqualTo("error:Timeout");
		assertThat(WhatsAppBridgeStatus.beschreibe(null)).isEmpty();
	}

	@Test
	void beschreibungNutztDenStatusDesRecords() {
		var status = new WhatsAppBridgeStatus("disconnected:405", "", "");

		assertThat(status.beschreibung()).isEqualTo(WhatsAppBridgeStatus.beschreibe("disconnected:405"));
		assertThat(status.verbunden()).isFalse();
	}
}
