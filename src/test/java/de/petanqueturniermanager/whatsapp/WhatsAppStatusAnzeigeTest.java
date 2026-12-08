/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.whatsapp.WhatsAppStatusAnzeige.Symbol;
import de.petanqueturniermanager.whatsapp.WhatsAppStatusAnzeige.Zustand;

class WhatsAppStatusAnzeigeTest {

	@BeforeEach
	void setUp() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void verbundeneBridgeIstGruen() {
		var anzeige = WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("ready", "", "s"));

		assertThat(anzeige.zustand()).isEqualTo(Zustand.VERBUNDEN);
		assertThat(anzeige.symbol()).isEqualTo(Symbol.VERBUNDEN);
		assertThat(anzeige.text()).isEqualTo("WhatsApp: verbunden");
	}

	@Test
	void qrCodeUndAbmeldungVerlangenAnmeldung() {
		assertThat(WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("qr", "2@abc", "")).zustand())
				.isEqualTo(Zustand.ANMELDUNG_NOETIG);
		var abgemeldet = WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("disconnected:logged_out", "", ""));
		assertThat(abgemeldet.zustand()).isEqualTo(Zustand.ANMELDUNG_NOETIG);
		assertThat(abgemeldet.symbol()).isEqualTo(Symbol.WARNUNG);
		assertThat(abgemeldet.tooltip()).contains("Login / QR-Code");
	}

	@Test
	void abgelehnteVerbindungIstRotMitUpdateHinweis() {
		var anzeige = WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("disconnected:405", "", ""));

		assertThat(anzeige.zustand()).isEqualTo(Zustand.ABGELEHNT);
		assertThat(anzeige.symbol()).isEqualTo(Symbol.FEHLER);
		assertThat(anzeige.tooltip()).contains("405").contains("aktualisieren");
	}

	@Test
	void fehlerDerBridgeStehtImTooltip() {
		var anzeige = WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("error:ENOTFOUND web.whatsapp.com", "", ""));

		assertThat(anzeige.zustand()).isEqualTo(Zustand.FEHLER);
		assertThat(anzeige.tooltip()).contains("ENOTFOUND web.whatsapp.com");
	}

	@Test
	void startUndNeuversuchGeltenAlsVerbindungsaufbau() {
		assertThat(WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("starting", "", "")).zustand())
				.isEqualTo(Zustand.VERBINDET);
		assertThat(WhatsAppStatusAnzeige.aus(new WhatsAppBridgeStatus("disconnected:428", "", "")).zustand())
				.isEqualTo(Zustand.VERBINDET);
	}

	@Test
	void nichtGestarteteBridgeIstNeutralGrau() {
		var anzeige = WhatsAppStatusAnzeige.von(Zustand.NICHT_GESTARTET);

		assertThat(anzeige.symbol()).isEqualTo(Symbol.INAKTIV);
		assertThat(anzeige.symbol().pfad()).isEqualTo("sidebar/whatsapp-inaktiv-20px.png");
	}

	@Test
	void jederZustandHatTextUndTooltip() {
		for (Zustand zustand : Zustand.values()) {
			var anzeige = new WhatsAppStatusAnzeige(zustand, "x");
			assertThat(anzeige.text()).as(zustand.name()).startsWith("WhatsApp:").doesNotContain("sidebar.info");
			assertThat(anzeige.tooltip()).as(zustand.name()).isNotBlank().doesNotContain("sidebar.info");
		}
	}
}
