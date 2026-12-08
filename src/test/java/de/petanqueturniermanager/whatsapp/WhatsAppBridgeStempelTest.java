/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WhatsAppBridgeStempelTest {

	@TempDir
	Path tempDir;

	private Path quelle;
	private Path ziel;

	@BeforeEach
	void setUp() throws IOException {
		quelle = Files.createDirectories(tempDir.resolve("quelle"));
		ziel = Files.createDirectories(tempDir.resolve("ziel"));
		schreibeBridge(quelle, "skript v1", "{\"lock\":1}");
		schreibeBridge(ziel, "skript v1", "{\"lock\":1}");
	}

	@Test
	void ohneStempelGeltenAbhaengigkeitenAlsVeraltet() throws IOException {
		// Installation aus einer Plugin-Version vor dem Stempel
		assertThat(WhatsAppBridgeStempel.abhaengigkeitenAktuell(quelle, ziel)).isFalse();
	}

	@Test
	void mitPassendemStempelSindAbhaengigkeitenAktuell() throws IOException {
		WhatsAppBridgeStempel.schreibeAbhaengigkeiten(ziel);

		assertThat(WhatsAppBridgeStempel.abhaengigkeitenAktuell(quelle, ziel)).isTrue();
	}

	@Test
	void neueLockDateiMachtAbhaengigkeitenVeraltet() throws IOException {
		WhatsAppBridgeStempel.schreibeAbhaengigkeiten(ziel);

		Files.writeString(quelle.resolve("package-lock.json"), "{\"lock\":2}");

		assertThat(WhatsAppBridgeStempel.abhaengigkeitenAktuell(quelle, ziel)).isFalse();
	}

	@Test
	void manuelleInstallationMitGleichenPaketdateienWirdErkannt() throws IOException {
		assertThat(WhatsAppBridgeStempel.gleicheAbhaengigkeiten(quelle, ziel)).isTrue();

		Files.writeString(ziel.resolve("package-lock.json"), "{\"lock\":0}");

		assertThat(WhatsAppBridgeStempel.gleicheAbhaengigkeiten(quelle, ziel)).isFalse();
	}

	@Test
	void geaendertesSkriptAendertNurDenGesamtStempel() throws IOException {
		String abhaengigkeitenVorher = WhatsAppBridgeStempel.abhaengigkeiten(quelle);
		String gesamtVorher = WhatsAppBridgeStempel.gesamt(quelle);

		Files.writeString(quelle.resolve("server.js"), "skript v2");

		assertThat(WhatsAppBridgeStempel.abhaengigkeiten(quelle)).isEqualTo(abhaengigkeitenVorher);
		assertThat(WhatsAppBridgeStempel.gesamt(quelle)).isNotEqualTo(gesamtVorher);
	}

	@Test
	void hinzugefuegteNpmrcAendertDieAbhaengigkeiten() throws IOException {
		String vorher = WhatsAppBridgeStempel.abhaengigkeiten(quelle);

		Files.writeString(quelle.resolve(".npmrc"), "");

		assertThat(WhatsAppBridgeStempel.abhaengigkeiten(quelle)).isNotEqualTo(vorher);
	}

	private static void schreibeBridge(Path dir, String skript, String lock) throws IOException {
		Files.writeString(dir.resolve("server.js"), skript);
		Files.writeString(dir.resolve("package.json"), "{\"name\":\"bridge\"}");
		Files.writeString(dir.resolve("package-lock.json"), lock);
	}
}
