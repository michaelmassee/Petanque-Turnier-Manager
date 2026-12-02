/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import de.petanqueturniermanager.helper.i18n.I18n;

class PtmOnlineApiClientTest {

	private static final String WHOAMI = "/api/sync/whoami";

	private HttpServer server;
	private String baseUrl;

	@BeforeEach
	void setup() throws IOException {
		I18n.initFuerTest(Locale.GERMAN);
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.start();
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void teardown() {
		if (server != null) {
			server.stop(0);
		}
	}

	private PtmOnlineApiClient neuerClient() {
		return new PtmOnlineApiClient("ptm_testkey", baseUrl);
	}

	@Test
	void holeKontoLiefertSchluesselbezeichnungNameUndEmail() throws PtmOnlineException {
		registriereHandler(WHOAMI, "GET", 200, """
				{"keyLabel":"Laptop Turnierleitung","user":{"name":"Anna Adler","email":"anna@example.test"}}""");

		assertThat(neuerClient().holeKonto())
				.isEqualTo(new PtmOnlineKonto("Laptop Turnierleitung", "Anna Adler", "anna@example.test"));
	}

	@ParameterizedTest
	@ValueSource(ints = { 401, 403 })
	void holeKontoMeldetAbgelehntenSchluesselGesondert(int status) {
		registriereHandler(WHOAMI, "GET", status, "{\"error\":\"Invalid or inactive API key\"}");

		assertThatThrownBy(() -> neuerClient().holeKonto())
				.isInstanceOf(PtmOnlineSchluesselUngueltigException.class)
				.hasMessage(I18n.get("ptmonline.api.fehler.schluessel_ungueltig"));
	}

	@Test
	void holeKontoWirftBeiServerfehlerNichtAlsAbgelehntenSchluessel() {
		registriereHandler(WHOAMI, "GET", 500, "kaputt");

		assertThatThrownBy(() -> neuerClient().holeKonto())
				.isInstanceOf(PtmOnlineException.class)
				.isNotInstanceOf(PtmOnlineSchluesselUngueltigException.class)
				.hasMessageContaining("500");
	}

	@ParameterizedTest
	@ValueSource(strings = { "[]", "{}", "null", "kein json" })
	void holeKontoWirftBeiUnerwarteterAntwort(String antwort) {
		registriereHandler(WHOAMI, "GET", 200, antwort);

		assertThatThrownBy(() -> neuerClient().holeKonto())
				.isInstanceOf(PtmOnlineException.class)
				.hasMessage(I18n.get("ptmonline.api.fehler.antwort_ungueltig"));
	}

	@Test
	void holeKontoWirftBeiFehlendemApiKey() {
		var client = new PtmOnlineApiClient("", baseUrl);

		assertThatThrownBy(client::holeKonto)
				.isInstanceOf(PtmOnlineException.class)
				.hasMessageContaining("API-Key");
	}

	@Test
	void holeKontoWirftBeiFehlenderBasisUrl() {
		var client = new PtmOnlineApiClient("ptm_testkey", "");

		assertThatThrownBy(client::holeKonto)
				.isInstanceOf(PtmOnlineException.class)
				.hasMessageContaining("Basis-URL");
	}

	/** Ohne Protokoll warf {@code HttpRequest.newBuilder} eine ungeprüfte Exception; der Test blieb ohne Ergebnis. */
	@Test
	void holeKontoWirftBeiUngueltigerBasisUrl() {
		for (String ungueltig : new String[] { "ptmonline.org", "ftp://ptmonline.org", "https://", "http://exa mple" }) {
			var client = new PtmOnlineApiClient("ptm_testkey", ungueltig);

			assertThatThrownBy(client::holeKonto).as(ungueltig)
					.isInstanceOf(PtmOnlineException.class)
					.hasMessage(I18n.get("ptmonline.api.fehler.ungueltige_basis_url", ungueltig));
		}
	}

	@Test
	void holeKontoWirftBeiNetzwerkfehler() {
		server.stop(0);
		server = null;

		assertThatThrownBy(() -> neuerClient().holeKonto())
				.isInstanceOf(PtmOnlineException.class)
				.hasMessageContaining("Netzwerkfehler");
	}

	@Test
	void sendetAuthorizationHeaderMitApiKey() throws PtmOnlineException {
		AtomicReference<String> gesendeterHeader = new AtomicReference<>();
		server.createContext(WHOAMI, exchange -> {
			gesendeterHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
			antwortSenden(exchange, 200, "{\"keyLabel\":\"\",\"user\":{\"name\":\"\",\"email\":\"a@b.test\"}}");
		});

		neuerClient().holeKonto();

		assertThat(gesendeterHeader.get()).isEqualTo("Bearer ptm_testkey");
	}

	private void registriereHandler(String pfad, String erwarteteMethode, int status, String body) {
		server.createContext(pfad, exchange -> {
			if (!erwarteteMethode.equals(exchange.getRequestMethod())) {
				antwortSenden(exchange, 405, "");
				return;
			}
			antwortSenden(exchange, status, body);
		});
	}

	private static void antwortSenden(HttpExchange exchange, int status, String body) throws IOException {
		var bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream os = exchange.getResponseBody()) {
			os.write(bytes);
		}
	}
}
