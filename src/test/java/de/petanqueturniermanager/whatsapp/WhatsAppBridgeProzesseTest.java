/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class WhatsAppBridgeProzesseTest {

	private static final Path WHATSAPP = Path.of("/home/anwender/.petanqueturniermanager/whatsapp");
	private static final Path SKRIPT = WHATSAPP.resolve("bridge").resolve("server.js");
	private static final Path RUNTIME = WHATSAPP.resolve("runtime");

	@Test
	void erkenntBridgeAnDerKommandozeile() {
		assertThat(WhatsAppBridgeProzesse.istBridgeProzess("/usr/bin/node", "/usr/bin/node " + SKRIPT,
				List.of(SKRIPT), RUNTIME)).isTrue();
	}

	@Test
	void anderesNodeSkriptIstKeineBridge() {
		assertThat(WhatsAppBridgeProzesse.istBridgeProzess("/usr/bin/node", "/usr/bin/node /home/anwender/app.js",
				List.of(SKRIPT), RUNTIME)).isFalse();
	}

	@Test
	void ohneKommandozeileZaehltNurDiePortableLaufzeit() {
		// Windows liefert für fremde Prozesse keine Kommandozeile
		String portablerNode = RUNTIME.resolve("node-v22.22.2-win-x64").resolve("node.exe").toString();

		assertThat(WhatsAppBridgeProzesse.istBridgeProzess(portablerNode, "", List.of(SKRIPT), RUNTIME)).isTrue();
		assertThat(WhatsAppBridgeProzesse.istBridgeProzess("/usr/bin/node", "", List.of(SKRIPT), RUNTIME)).isFalse();
		assertThat(WhatsAppBridgeProzesse.istBridgeProzess("", "", List.of(SKRIPT), RUNTIME)).isFalse();
	}

	@Test
	void portableLaufzeitMitFremdemSkriptIstKeineBridge() {
		String portablerNode = RUNTIME.resolve("node-v22.22.2-linux-x64").resolve("bin").resolve("node").toString();

		assertThat(WhatsAppBridgeProzesse.istBridgeProzess(portablerNode, portablerNode + " npm-cli.js ci",
				List.of(SKRIPT), RUNTIME)).isFalse();
	}
}
