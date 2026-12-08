/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.helper.i18n.I18n;

public final class WhatsAppBridgeManager {

	private static final Logger logger = LogManager.getLogger(WhatsAppBridgeManager.class);

	private static final int PORT = Integer.getInteger("ptm.whatsapp.bridge.port", 9215);

	/** Anzahl der zuletzt vom Bridge-Prozess gelesenen Ausgabezeilen, die für Fehlermeldungen vorgehalten werden. */
	private static final int MAX_AUSGABE_ZEILEN = 40;

	private static volatile Process process;

	/** stdout/stderr (zusammengeführt) des zuletzt gestarteten Bridge-Prozesses, für Diagnose bei Fehlschlag. */
	private static final Deque<String> letzteAusgabe = new ArrayDeque<>();

	private WhatsAppBridgeManager() {
	}

	/** @return lokaler Port der Bridge; liest nur eine Konstante (keine Sperre) */
	static int port() {
		return PORT;
	}

	public static WhatsAppBridgeClient client() {
		return new WhatsAppBridgeClient(URI.create("http://127.0.0.1:" + PORT));
	}

	/**
	 * Liefert einen Client zu einer laufenden, aktuellen Bridge. Vorher wird die Bridge aus der Extension
	 * bereitgestellt (ggf. mit Neuinstallation, siehe {@link WhatsAppBridgeSetup#bridgeBereitstellen}). Eine noch
	 * laufende Bridge mit abweichendem Stempel – etwa aus einer älteren Plugin-Version, die das Beenden von
	 * LibreOffice überlebt hat – wird beendet und durch eine aktuelle ersetzt.
	 *
	 * @param fortschritt erhält die Installationsschritte, darf {@code null} sein
	 */
	public static synchronized WhatsAppBridgeClient starteOderVerbinde(Consumer<WhatsAppBridgeSetup.Schritt> fortschritt)
			throws WhatsAppBridgeException {
		Path node = WhatsAppBridgeSetup.nodePfadOderSetupNoetig();
		Path bridgeDir = WhatsAppBridgeSetup.bridgeBereitstellen(node, fortschritt);
		String stempel = stempel(bridgeDir);
		var client = client();
		Optional<WhatsAppBridgeStatus> laufend = statusFallsErreichbar(client);
		if (laufend.isPresent() && stempel.equals(laufend.get().stempel())) {
			return client;
		}
		if (laufend.isPresent()) {
			logger.info("Laufende WhatsApp-Bridge ist veraltet, starte aktuelle Bridge");
			beendeLaufendeBridge();
		}
		starten(node, bridgeDir.resolve(WhatsAppBridgeStempel.SKRIPT), stempel);
		warteBisErreichbar(client);
		WhatsAppStatusBeobachter.get().anstossen();
		return client;
	}

	private static void warteBisErreichbar(WhatsAppBridgeClient client) throws WhatsAppBridgeException {
		Process gestarteterProzess = process;
		long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (System.nanoTime() < ende) {
			if (istErreichbar(client)) {
				return;
			}
			if (!gestarteterProzess.isAlive()) {
				throw new WhatsAppBridgeException("WhatsApp-Bridge-Prozess wurde beendet (Exit-Code "
						+ gestarteterProzess.exitValue() + "), bevor Port " + PORT + " erreichbar war."
						+ ausgabeAnhang());
			}
			schlafe(300, "WhatsApp-Bridge-Start wurde unterbrochen");
		}
		throw new WhatsAppBridgeException("WhatsApp-Bridge wurde gestartet, antwortet aber nicht auf Port "
				+ PORT + "." + ausgabeAnhang());
	}

	/**
	 * Beendet die Bridge, die gerade auf dem Port antwortet – auch eine, die nicht in dieser LibreOffice-Sitzung
	 * gestartet wurde. Aktuelle Bridges beenden sich über {@code /shutdown}, ältere ohne diesen Endpunkt werden
	 * über die Prozessliste gesucht ({@link WhatsAppBridgeProzesse}).
	 */
	public static synchronized void beendeLaufendeBridge() throws WhatsAppBridgeException {
		beenden();
		var client = client();
		if (!istErreichbar(client)) {
			return;
		}
		try {
			client.shutdown();
		} catch (WhatsAppBridgeEndpunktFehltException e) {
			logger.info("WhatsApp-Bridge kennt /shutdown nicht, beende sie über die Prozessliste");
			logger.debug("Antwort der WhatsApp-Bridge auf /shutdown", e);
			Path whatsAppDir = userConfigDir().resolve("whatsapp");
			int beendet = WhatsAppBridgeProzesse.beendeFremdeBridges(
					List.of(bridgeSourceDir().resolve(WhatsAppBridgeStempel.SKRIPT),
							whatsAppDir.resolve("bridge").resolve(WhatsAppBridgeStempel.SKRIPT)),
					whatsAppDir.resolve("runtime"));
			logger.info("{} veraltete WhatsApp-Bridge-Prozesse beendet", beendet);
		} catch (WhatsAppBridgeException e) {
			logger.debug("WhatsApp-Bridge hat /shutdown nicht beantwortet (vermutlich schon beendet)", e);
		}
		long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (istErreichbar(client)) {
			if (System.nanoTime() > ende) {
				throw new WhatsAppBridgeException(I18n.get("whatsapp.bridge.alt.nicht.beendet"));
			}
			schlafe(300, "Beenden der WhatsApp-Bridge wurde unterbrochen");
		}
		WhatsAppStatusBeobachter.get().anstossen();
	}

	private static String stempel(Path bridgeDir) throws WhatsAppBridgeException {
		try {
			return WhatsAppBridgeStempel.gesamt(bridgeDir);
		} catch (IOException e) {
			throw new WhatsAppBridgeException("Stempel der WhatsApp-Bridge konnte nicht ermittelt werden: "
					+ e.getMessage(), e);
		}
	}

	private static void schlafe(long millis, String unterbrochenMeldung) throws WhatsAppBridgeException {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new WhatsAppBridgeException(unterbrochenMeldung, e);
		}
	}

	private static String ausgabeAnhang() {
		String ausgabe;
		synchronized (letzteAusgabe) {
			ausgabe = String.join("\n", letzteAusgabe);
		}
		return ausgabe.isBlank() ? "" : "\nAusgabe der Bridge:\n" + ausgabe;
	}

	private static boolean istErreichbar(WhatsAppBridgeClient client) {
		return statusFallsErreichbar(client).isPresent();
	}

	private static Optional<WhatsAppBridgeStatus> statusFallsErreichbar(WhatsAppBridgeClient client) {
		try {
			return Optional.of(client.status());
		} catch (WhatsAppBridgeException e) {
			logger.trace("WhatsApp-Bridge nicht erreichbar", e);
			return Optional.empty();
		}
	}

	private static synchronized void starten(Path node, Path script, String stempel) throws WhatsAppBridgeException {
		if (process != null && process.isAlive()) {
			beenden();
		}
		try {
			Path sessionDir = userConfigDir().resolve("whatsapp").resolve("session");
			Files.createDirectories(sessionDir);
			ProcessBuilder builder = new ProcessBuilder(node.toString(), script.toString());
			builder.environment().put("PTM_WA_PORT", String.valueOf(PORT));
			builder.environment().put("PTM_WA_SESSION_DIR", sessionDir.toString());
			builder.environment().put("PTM_WA_BRIDGE_STAMP", stempel);
			Path scriptDir = script.getParent();
			if (scriptDir != null) {
				builder.directory(scriptDir.toFile());
			}
			builder.redirectErrorStream(true);
			process = builder.start();
			synchronized (letzteAusgabe) {
				letzteAusgabe.clear();
			}
			leseAusgabeImHintergrund(process);
			logger.info("WhatsApp-Bridge gestartet: {} mit {}", script, node);
		} catch (IOException e) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge konnte nicht gestartet werden: "
					+ e.getMessage(), e);
		}
	}

	/**
	 * Beendet den laufenden Bridge-Prozess (falls vorhanden). Der nächste {@link #starteOderVerbinde(Consumer)}-Aufruf
	 * startet einen frischen Prozess, der mit der dann (leeren oder neuen) Session unter {@code PTM_WA_SESSION_DIR}
	 * verbindet.
	 */
	private static synchronized void beenden() {
		Process laufenderProzess = process;
		if (laufenderProzess == null) {
			return;
		}
		laufenderProzess.destroy();
		try {
			if (!laufenderProzess.waitFor(5, TimeUnit.SECONDS)) {
				laufenderProzess.destroyForcibly();
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			laufenderProzess.destroyForcibly();
		}
		process = null;
	}

	public static void vorbereiten(Consumer<WhatsAppBridgeSetup.Schritt> fortschritt) throws WhatsAppBridgeException {
		WhatsAppBridgeSetup.vorbereitenWennMoeglich(fortschritt);
	}

	public static void installieren(Consumer<WhatsAppBridgeSetup.Schritt> fortschritt) throws WhatsAppBridgeException {
		WhatsAppBridgeSetup.installieren(fortschritt);
	}

	/**
	 * Liest stdout/stderr des Bridge-Prozesses (per {@code redirectErrorStream} zusammengeführt) fortlaufend
	 * in einem Daemon-Thread mit. Ohne diesen Reader verschwindet die Ausgabe stillschweigend im Pipe-Puffer
	 * des Betriebssystems – bei einem Absturz (z.B. fehlende node_modules) blieb dem Anwender bisher nur der
	 * nichtssagende Timeout in {@link #starteOderVerbinde(Consumer)}, ohne die eigentliche Fehlerursache.
	 */
	private static void leseAusgabeImHintergrund(Process bridgeProcess) {
		Thread thread = new Thread(() -> {
			try (var reader = new BufferedReader(
					new InputStreamReader(bridgeProcess.getInputStream(), StandardCharsets.UTF_8))) {
				String zeile;
				while ((zeile = reader.readLine()) != null) {
					logger.debug("WhatsApp-Bridge: {}", zeile);
					synchronized (letzteAusgabe) {
						letzteAusgabe.addLast(zeile);
						while (letzteAusgabe.size() > MAX_AUSGABE_ZEILEN) {
							letzteAusgabe.removeFirst();
						}
					}
				}
			} catch (IOException e) {
				logger.debug("WhatsApp-Bridge-Ausgabe konnte nicht mehr gelesen werden (Prozess vermutlich beendet)", e);
			}
		}, "PTM-WhatsApp-Bridge-Ausgabe");
		thread.setDaemon(true);
		thread.start();
	}

	static Path bridgeSourceDir() {
		String override = System.getProperty("ptm.whatsapp.bridge.script", "");
		if (!override.isBlank()) {
			Path overridePfad = Path.of(override).toAbsolutePath().normalize();
			Path parent = overridePfad.getParent();
			return parent == null ? Path.of(".").toAbsolutePath().normalize() : parent;
		}
		Path projektPfad = Path.of("tools", "whatsapp-bridge").toAbsolutePath().normalize();
		if (Files.isRegularFile(projektPfad.resolve("server.js"))) {
			return projektPfad;
		}
		Path installPfad = installationsVerzeichnis().resolve("tools").resolve("whatsapp-bridge");
		return installPfad.toAbsolutePath().normalize();
	}

	private static Path installationsVerzeichnis() {
		try {
			URI codeSource = WhatsAppBridgeManager.class.getProtectionDomain()
					.getCodeSource()
					.getLocation()
					.toURI();
			Path pfad = Path.of(codeSource);
			Path parent = Files.isRegularFile(pfad) ? pfad.getParent() : pfad;
			return parent == null ? Path.of(".").toAbsolutePath() : parent;
		} catch (URISyntaxException | RuntimeException e) {
			logger.debug("Installationsverzeichnis der WhatsApp-Bridge konnte nicht ermittelt werden", e);
			return Path.of(".").toAbsolutePath();
		}
	}

	static Path userConfigDir() {
		String home = System.getProperty("user.home", ".");
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			String appData = System.getenv("APPDATA");
			if (appData != null && !appData.isBlank()) {
				return Path.of(appData, "PetanqueTurnierManager");
			}
		}
		return Path.of(home, ".petanqueturniermanager");
	}
}
