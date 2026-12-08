/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.whatsapp.WhatsAppStatusAnzeige.Zustand;

class WhatsAppStatusBeobachterTest {

	private HttpServer server;
	private final AtomicInteger anfragen = new AtomicInteger();
	private final AtomicBoolean chats = new AtomicBoolean(true);
	private final AtomicBoolean einrichtung = new AtomicBoolean(false);
	private WhatsAppStatusBeobachter beobachter;

	@BeforeEach
	void setUp() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@AfterEach
	void tearDown() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	void meldetVerbundeneBridgeNurBeiAenderung() throws IOException {
		starteServer(exchange -> antwort(exchange, "{\"status\":\"ready\",\"qr\":\"\",\"stamp\":\"s\"}"));
		List<Optional<WhatsAppStatusAnzeige>> meldungen = new ArrayList<>();
		beobachter = beobachterFuer(port());
		beobachter.empfaengerHinzufuegen(meldungen::add);

		beobachter.abfragen();
		beobachter.abfragen();

		assertThat(meldungen).hasSize(1);
		assertThat(meldungen.get(0)).map(WhatsAppStatusAnzeige::zustand).contains(Zustand.VERBUNDEN);
		assertThat(anfragen).hasValue(2);
	}

	@Test
	void haengendeBridgeBlockiertNichtUndGiltAlsReagiertNicht() throws IOException {
		starteServer(exchange -> {
			schlafe(5_000);
			antwort(exchange, "{\"status\":\"ready\"}");
		});
		beobachter = beobachterFuer(port());

		long start = System.nanoTime();
		beobachter.abfragen();
		long dauerMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

		assertThat(dauerMillis).isLessThan(2_500);
		assertThat(beobachter.aktuelleAnzeige()).map(WhatsAppStatusAnzeige::zustand).contains(Zustand.REAGIERT_NICHT);
	}

	@Test
	void geschlossenerPortHeisstNichtGestartet() throws IOException {
		beobachter = beobachterFuer(freierPort());

		beobachter.abfragen();

		assertThat(beobachter.aktuelleAnzeige()).map(WhatsAppStatusAnzeige::zustand)
				.contains(Zustand.NICHT_GESTARTET);
	}

	@Test
	void kaputteAntwortGiltAlsReagiertNicht() throws IOException {
		starteServer(exchange -> antwort(exchange, "kein json"));
		beobachter = beobachterFuer(port());

		beobachter.abfragen();

		assertThat(beobachter.aktuelleAnzeige()).map(WhatsAppStatusAnzeige::zustand).contains(Zustand.REAGIERT_NICHT);
	}

	@Test
	void ohneChatsWirdNichtAbgefragtUndNichtsAngezeigt() throws IOException {
		starteServer(exchange -> antwort(exchange, "{\"status\":\"ready\"}"));
		chats.set(false);
		beobachter = beobachterFuer(port());

		beobachter.abfragen();

		assertThat(beobachter.aktuelleAnzeige()).isEmpty();
		assertThat(anfragen).hasValue(0);
	}

	@Test
	void waehrendDerEinrichtungWirdNichtAbgefragt() throws IOException {
		starteServer(exchange -> antwort(exchange, "{\"status\":\"ready\"}"));
		einrichtung.set(true);
		beobachter = beobachterFuer(port());

		beobachter.abfragen();

		assertThat(beobachter.aktuelleAnzeige()).map(WhatsAppStatusAnzeige::zustand)
				.contains(Zustand.WIRD_EINGERICHTET);
		assertThat(anfragen).hasValue(0);
	}

	@Test
	void intervallWaechstBeiFehlversuchenUndFaelltNachErfolgZurueck() throws IOException {
		int port = freierPort();
		beobachter = beobachterFuer(port);
		assertThat(beobachter.intervall()).isEqualTo(WhatsAppStatusBeobachter.NORMALES_INTERVALL);

		fuehreAbfragenAus(3);
		assertThat(beobachter.intervall()).isEqualTo(Duration.ofSeconds(30));
		fuehreAbfragenAus(3);
		assertThat(beobachter.intervall()).isEqualTo(WhatsAppStatusBeobachter.MAX_INTERVALL);
		fuehreAbfragenAus(6);
		assertThat(beobachter.intervall()).isEqualTo(WhatsAppStatusBeobachter.MAX_INTERVALL);

		server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
		server.createContext("/status", exchange -> antwort(exchange, "{\"status\":\"ready\"}"));
		server.start();
		beobachter.abfragen();
		assertThat(beobachter.intervall()).isEqualTo(WhatsAppStatusBeobachter.NORMALES_INTERVALL);
	}

	@Test
	void abfrageThreadLaeuftNurMitEmpfaengern() throws Exception {
		starteServer(exchange -> antwort(exchange, "{\"status\":\"ready\"}"));
		beobachter = beobachterFuer(port());
		var gemeldet = new CountDownLatch(1);
		Consumer<Optional<WhatsAppStatusAnzeige>> empfaenger = anzeige -> gemeldet.countDown();

		beobachter.anmelden(empfaenger);
		boolean erhalten = gemeldet.await(5, TimeUnit.SECONDS);
		boolean liefDabei = beobachter.laeuft();
		beobachter.abmelden(empfaenger);

		assertThat(erhalten).isTrue();
		assertThat(liefDabei).isTrue();
		assertThat(beobachter.laeuft()).isFalse();
	}

	@Test
	void fehlerhafterEmpfaengerHaeltAndereNichtAuf() throws IOException {
		starteServer(exchange -> antwort(exchange, "{\"status\":\"ready\"}"));
		beobachter = beobachterFuer(port());
		List<Optional<WhatsAppStatusAnzeige>> meldungen = new CopyOnWriteArrayList<>();
		beobachter.empfaengerHinzufuegen(anzeige -> {
			throw new IllegalStateException("Panel kaputt");
		});
		beobachter.empfaengerHinzufuegen(meldungen::add);

		beobachter.abfragen();

		assertThat(meldungen).hasSize(1);
	}

	@Test
	void verbindungsfehlerWerdenRichtigUnterschieden() {
		var abgelehnt = new WhatsAppBridgeException("x", new java.net.ConnectException("refused"));
		var zeitUeber = new WhatsAppBridgeException("x", new java.net.http.HttpTimeoutException("timeout"));

		assertThat(WhatsAppStatusBeobachter.istNichtGestartet(abgelehnt)).isTrue();
		assertThat(WhatsAppStatusBeobachter.istNichtGestartet(zeitUeber)).isFalse();
		assertThat(WhatsAppStatusBeobachter.istNichtGestartet(new WhatsAppBridgeException("kaputt"))).isFalse();
	}

	private void fuehreAbfragenAus(int anzahl) {
		for (int i = 0; i < anzahl; i++) {
			beobachter.abfragen();
		}
	}

	private WhatsAppStatusBeobachter beobachterFuer(int port) {
		var client = new WhatsAppBridgeClient(
				HttpClient.newBuilder().connectTimeout(WhatsAppStatusBeobachter.VERBINDUNGS_TIMEOUT).build(),
				URI.create("http://127.0.0.1:" + port), WhatsAppStatusBeobachter.ANTWORT_TIMEOUT);
		return new WhatsAppStatusBeobachter(client, chats::get, einrichtung::get,
				WhatsAppStatusBeobachter.NORMALES_INTERVALL);
	}

	private void starteServer(com.sun.net.httpserver.HttpHandler handler) throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/status", exchange -> {
			anfragen.incrementAndGet();
			handler.handle(exchange);
		});
		server.start();
	}

	private int port() {
		return server.getAddress().getPort();
	}

	private static int freierPort() throws IOException {
		try (var socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

	private static void antwort(HttpExchange exchange, String json) throws IOException {
		byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().set("Content-Type", "application/json");
		exchange.sendResponseHeaders(200, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

	private static void schlafe(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
