/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

import org.apache.commons.io.FileUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.helper.i18n.I18n;

public final class WhatsAppBridgeSetup {

	private static final Logger logger = LogManager.getLogger(WhatsAppBridgeSetup.class);

	static final String NODE_VERSION = System.getProperty("ptm.whatsapp.node.version", "22.22.2");
	// von @whiskeysockets/baileys per "engines" in package-lock.json gefordert
	private static final int MIN_NODE_MAJOR_VERSION = 20;
	private static final String DOWNLOAD_BASE_URL = System.getProperty("ptm.whatsapp.node.download.baseUrl",
			"https://nodejs.org/dist");
	private static final Duration VERSION_CHECK_TIMEOUT = Duration.ofSeconds(5);
	private static final Duration NPM_INSTALL_TIMEOUT = Duration.ofMinutes(5);
	private static final Duration TAR_ENTPACKEN_TIMEOUT = Duration.ofSeconds(60);
	private static final Duration TAR_PRUEFEN_TIMEOUT = Duration.ofSeconds(30);
	private static final Duration DOWNLOAD_VERBINDUNGS_TIMEOUT = Duration.ofSeconds(10);
	private static final Duration DOWNLOAD_TIMEOUT = Duration.ofMinutes(5);
	private static final int DOWNLOAD_VERSUCHE = 3;
	private static final Duration DOWNLOAD_WIEDERHOLUNG_PAUSE = Duration.ofSeconds(2);

	public enum Schritt {
		NODE_DOWNLOAD("whatsapp.chat.konfig.status.setup.node.download"),
		NODE_INSTALL("whatsapp.chat.konfig.status.setup.node.install"),
		BRIDGE_INSTALL("whatsapp.chat.konfig.status.setup.bridge.install"),
		BRIDGE_UPDATE("whatsapp.chat.konfig.status.setup.bridge.update"),
		FERTIG("whatsapp.chat.konfig.status.setup.fertig");

		private final String textSchluessel;

		Schritt(String textSchluessel) {
			this.textSchluessel = textSchluessel;
		}

		/** @return Anzeigetext des Schritts für Statuszeile bzw. ProcessBox */
		public String text() {
			return I18n.get(textSchluessel);
		}
	}

	record NodePaket(String os, String arch, String dateiname, String rootVerzeichnis, Path executableRelativ) {
		String url() {
			return DOWNLOAD_BASE_URL + "/v" + NODE_VERSION + "/" + dateiname;
		}
	}

	/** Anzahl laufender Einrichtungen (verschachtelt möglich); &gt; 0 heißt „wird eingerichtet“. */
	private static final AtomicInteger laufendeEinrichtungen = new AtomicInteger();

	private WhatsAppBridgeSetup() {
	}

	/**
	 * Ob gerade Node.js oder die Bridge installiert wird. Für die Statusanzeige der Sidebar; ohne Sperre lesbar.
	 */
	static boolean istEinrichtungAktiv() {
		return laufendeEinrichtungen.get() > 0;
	}

	private static void einrichtungBeginnt() {
		laufendeEinrichtungen.incrementAndGet();
		WhatsAppStatusBeobachter.get().anstossen();
	}

	private static void einrichtungEndet() {
		laufendeEinrichtungen.decrementAndGet();
		WhatsAppStatusBeobachter.get().anstossen();
	}

	static Path nodePfadOderSetupNoetig() throws WhatsAppBridgeException {
		return nodePfadOderSetupNoetig(WhatsAppBridgeManager.userConfigDir(), System.getenv("PATH"));
	}

	static Path nodePfadOderSetupNoetig(Path userConfigDir, String pathEnv) throws WhatsAppBridgeException {
		try {
			Path node = findeNode(userConfigDir, pathEnv);
			if (node != null) {
				return node;
			}
		} catch (IllegalStateException e) {
			throw new WhatsAppBridgeException(e.getMessage(), e);
		}
		throw new WhatsAppBridgeSetupRequiredException(
				"Node.js wurde nicht gefunden. Bitte WhatsApp-Unterstützung einrichten.");
	}

	public static void vorbereitenWennMoeglich(Consumer<Schritt> fortschritt) throws WhatsAppBridgeException {
		Path node = nodePfadOderSetupNoetig();
		bridgeBereitstellen(node, fortschritt);
	}

	public static void installieren(Consumer<Schritt> fortschritt) throws WhatsAppBridgeException {
		einrichtungBeginnt();
		try {
			Path node = installierePortableNode(fortschritt);
			bridgeBereitstellen(node, fortschritt);
		} finally {
			einrichtungEndet();
		}
		fortschritt(fortschritt, Schritt.FERTIG);
	}

	static Path installierePortableNode(Consumer<Schritt> fortschritt) throws WhatsAppBridgeException {
		try {
			Path vorhandenerNode = findeNodeInRuntime(WhatsAppBridgeManager.userConfigDir());
			if (vorhandenerNode != null) {
				return vorhandenerNode;
			}
			NodePaket paket = paketFuerAktuellePlattform();
			Path runtimeDir = runtimeDir();
			Path zielDir = runtimeDir.resolve(paket.rootVerzeichnis());
			Path node = zielDir.resolve(paket.executableRelativ());
			Files.createDirectories(runtimeDir);
			Path download = runtimeDir.resolve(paket.dateiname());
			fortschritt(fortschritt, Schritt.NODE_DOWNLOAD);
			download(paket.url(), download);
			pruefePruefsumme(download, paket.dateiname());
			fortschritt(fortschritt, Schritt.NODE_INSTALL);
			if (paket.dateiname().endsWith(".zip")) {
				entpackeZip(download, runtimeDir);
			} else {
				entpackeTar(download, runtimeDir);
			}
			setzeAusfuehrbar(node);
			if (!istAusfuehrbarerNode(node)) {
				throw new WhatsAppBridgeException("Portable Node.js wurde installiert, kann aber nicht gestartet werden: " + node);
			}
			return node;
		} catch (IOException e) {
			throw new WhatsAppBridgeException("Portable Node.js konnte nicht installiert werden: " + e.getMessage(), e);
		} catch (IllegalStateException e) {
			throw new WhatsAppBridgeException(e.getMessage(), e);
		}
	}

	/**
	 * Stellt die Bridge aus der Extension lauffähig bereit und liefert ihr Verzeichnis.
	 * <p>
	 * Im Entwicklungsbaum mit eigenen {@code node_modules} wird direkt dieser verwendet. Sonst liegt die Bridge im
	 * Benutzerprofil: Sind dort genau die Abhängigkeiten der Extension installiert (Stempel), wird nur
	 * {@code server.js} aktualisiert. Andernfalls wird die Bridge im Nebenordner {@code bridge-neu} komplett neu
	 * installiert und erst nach Erfolg gegen den bisherigen Ordner getauscht. Schlägt die Installation fehl (z.B. ohne
	 * Internet), wird die bisherige Bridge unverändert weiter benutzt, sofern sie vollständig ist; der Nebenordner
	 * bleibt liegen und kann manuell mit {@code npm ci --omit=dev} fertig installiert werden.
	 */
	static Path bridgeBereitstellen(Path node, Consumer<Schritt> fortschritt) throws WhatsAppBridgeException {
		Path sourceDir = WhatsAppBridgeManager.bridgeSourceDir();
		if (!Files.isRegularFile(sourceDir.resolve(WhatsAppBridgeStempel.SKRIPT))) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge-Skript nicht gefunden: "
					+ sourceDir.resolve(WhatsAppBridgeStempel.SKRIPT));
		}
		if (bridgeAbhaengigkeitenVorhanden(sourceDir)) {
			return sourceDir;
		}
		Path whatsAppDir = WhatsAppBridgeManager.userConfigDir().resolve("whatsapp");
		Path bridgeDir = whatsAppDir.resolve("bridge");
		if (istPassendInstalliert(sourceDir, bridgeDir)) {
			kopiereBridgeDateienOderMelde(sourceDir, bridgeDir, List.of(WhatsAppBridgeStempel.SKRIPT));
			return bridgeDir;
		}
		fortschritt(fortschritt, Files.isDirectory(bridgeDir) ? Schritt.BRIDGE_UPDATE : Schritt.BRIDGE_INSTALL);
		einrichtungBeginnt();
		try {
			return installiereUndTausche(node, sourceDir, whatsAppDir, bridgeDir);
		} finally {
			einrichtungEndet();
		}
	}

	private static Path installiereUndTausche(Path node, Path sourceDir, Path whatsAppDir, Path bridgeDir)
			throws WhatsAppBridgeException {
		Path nebenordner = whatsAppDir.resolve("bridge-neu");
		try {
			installiereImNebenordner(node, sourceDir, nebenordner);
		} catch (WhatsAppBridgeException e) {
			if (!bridgeAbhaengigkeitenVorhanden(bridgeDir)) {
				throw e;
			}
			logger.warn("Neue WhatsApp-Bridge konnte nicht installiert werden, verwende die bisherige in {}", bridgeDir, e);
			return bridgeDir;
		}
		WhatsAppBridgeManager.beendeLaufendeBridge();
		try {
			tausche(nebenordner, bridgeDir, whatsAppDir.resolve("bridge-alt"));
		} catch (IOException e) {
			throw new WhatsAppBridgeException("Die neue WhatsApp-Bridge konnte nicht übernommen werden: "
					+ e.getMessage(), e);
		}
		logger.info("WhatsApp-Bridge in {} installiert", bridgeDir);
		return bridgeDir;
	}

	/**
	 * Abhängigkeiten in {@code bridgeDir} passen zur Extension: laut Stempel oder – nach einer manuellen Installation
	 * ohne Stempel – laut identischer Paketdateien. Im zweiten Fall wird der Stempel nachgetragen.
	 */
	private static boolean istPassendInstalliert(Path sourceDir, Path bridgeDir) throws WhatsAppBridgeException {
		if (!bridgeAbhaengigkeitenVorhanden(bridgeDir)) {
			return false;
		}
		try {
			if (WhatsAppBridgeStempel.abhaengigkeitenAktuell(sourceDir, bridgeDir)) {
				return true;
			}
			if (!WhatsAppBridgeStempel.gleicheAbhaengigkeiten(sourceDir, bridgeDir)) {
				return false;
			}
			logger.info("Manuell installierte WhatsApp-Bridge in {} übernommen", bridgeDir);
			WhatsAppBridgeStempel.schreibeAbhaengigkeiten(bridgeDir);
			return true;
		} catch (IOException e) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge konnte nicht geprüft werden: " + e.getMessage(), e);
		}
	}

	private static void installiereImNebenordner(Path node, Path sourceDir, Path nebenordner)
			throws WhatsAppBridgeException {
		if (istPassendInstalliert(sourceDir, nebenordner)) {
			kopiereBridgeDateienOderMelde(sourceDir, nebenordner, List.of(WhatsAppBridgeStempel.SKRIPT));
			return;
		}
		try {
			loescheVerzeichnis(nebenordner);
			Files.createDirectories(nebenordner);
			kopiereBridgeDateien(sourceDir, nebenordner, alleBridgeDateien());
		} catch (IOException e) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge konnte nicht in den Benutzerordner kopiert werden: "
					+ e.getMessage(), e);
		}
		installiereBridgeAbhaengigkeiten(node, nebenordner);
		if (!bridgeAbhaengigkeitenVorhanden(nebenordner)) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge-Abhängigkeiten wurden nicht vollständig installiert: "
					+ nebenordner.resolve("node_modules"));
		}
		try {
			WhatsAppBridgeStempel.schreibeAbhaengigkeiten(nebenordner);
		} catch (IOException e) {
			throw new WhatsAppBridgeException("Stempel der WhatsApp-Bridge konnte nicht geschrieben werden: "
					+ e.getMessage(), e);
		}
	}

	/**
	 * Ersetzt {@code ziel} durch {@code neu}. Das bisherige Ziel wird erst nach erfolgreichem Umbenennen gelöscht;
	 * scheitert der zweite Schritt, wird es zurückgeholt.
	 */
	static void tausche(Path neu, Path ziel, Path sicherung) throws IOException {
		loescheVerzeichnis(sicherung);
		boolean zielVorhanden = Files.isDirectory(ziel);
		if (zielVorhanden) {
			Files.move(ziel, sicherung);
		}
		try {
			Files.move(neu, ziel);
		} catch (IOException e) {
			if (zielVorhanden) {
				Files.move(sicherung, ziel);
			}
			throw e;
		}
		loescheVerzeichnis(sicherung);
	}

	private static List<String> alleBridgeDateien() {
		return Stream.concat(Stream.of(WhatsAppBridgeStempel.SKRIPT),
				WhatsAppBridgeStempel.ABHAENGIGKEITS_DATEIEN.stream()).toList();
	}

	private static void kopiereBridgeDateienOderMelde(Path quellDir, Path zielDir, List<String> dateien)
			throws WhatsAppBridgeException {
		try {
			kopiereBridgeDateien(quellDir, zielDir, dateien);
		} catch (IOException e) {
			throw new WhatsAppBridgeException("WhatsApp-Bridge konnte nicht in den Benutzerordner kopiert werden: "
					+ e.getMessage(), e);
		}
	}

	private static void kopiereBridgeDateien(Path quellDir, Path zielDir, List<String> dateien) throws IOException {
		for (String name : dateien) {
			Path quelle = quellDir.resolve(name);
			Path ziel = zielDir.resolve(name);
			if (!Files.isRegularFile(quelle)) {
				Files.deleteIfExists(ziel);
			} else if (!Files.isRegularFile(ziel) || Files.mismatch(quelle, ziel) != -1L) {
				Files.copy(quelle, ziel, StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	private static void loescheVerzeichnis(Path verzeichnis) throws IOException {
		if (Files.exists(verzeichnis)) {
			FileUtils.deleteDirectory(verzeichnis.toFile());
		}
	}

	/**
	 * {@code npm ci} installiert exakt den Stand der {@code package-lock.json}; ohne Lock-Datei (nur in alten
	 * Entwicklungsständen denkbar) bleibt nur {@code npm install}.
	 */
	private static void installiereBridgeAbhaengigkeiten(Path node, Path bridgeDir) throws WhatsAppBridgeException {
		Path npm = findeNpm(node);
		if (npm == null) {
			throw new WhatsAppBridgeException("npm wurde nicht gefunden. Die WhatsApp-Bridge kann nicht installiert werden.");
		}
		String befehl = Files.isRegularFile(bridgeDir.resolve("package-lock.json")) ? "ci" : "install";
		ProcessBuilder builder = new ProcessBuilder(npm.toString(), befehl, "--omit=dev", "--no-audit", "--no-fund");
		builder.directory(bridgeDir.toFile());
		builder.redirectErrorStream(true);
		ergaenzeNodeBinInPath(builder, node);
		try {
			Process process = builder.start();
			TimeoutWaechter waechter = new TimeoutWaechter(process, NPM_INSTALL_TIMEOUT);
			String ausgabe = liesAusgabe(process.getInputStream());
			process.waitFor();
			waechter.stoppen();
			if (waechter.zeitUeberschritten()) {
				throw new WhatsAppBridgeException("npm " + befehl + " für die WhatsApp-Bridge hat zu lange gedauert.");
			}
			if (process.exitValue() != 0) {
				throw new WhatsAppBridgeException("WhatsApp-Bridge-Abhängigkeiten konnten nicht installiert werden (Exit-Code "
						+ process.exitValue() + ").\n" + ausgabe);
			}
		} catch (IOException e) {
			throw new WhatsAppBridgeException("npm konnte nicht gestartet werden: " + e.getMessage(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new WhatsAppBridgeException("Installation der WhatsApp-Bridge wurde unterbrochen", e);
		}
	}

	/**
	 * npm ruft intern node über das Shebang "#!/usr/bin/env node" auf – env sucht node dabei über
	 * PATH, nicht relativ zum aufgerufenen npm-Skript. Ohne diese Ergänzung schlägt npm install mit
	 * portablem Node.js fehl ("env: node: Datei oder Verzeichnis nicht gefunden"), sobald das
	 * Node-Verzeichnis nicht bereits im PATH der LibreOffice-Umgebung liegt.
	 */
	private static void ergaenzeNodeBinInPath(ProcessBuilder builder, Path node) {
		Path nodeBinDir = node.toAbsolutePath().getParent();
		if (nodeBinDir == null) {
			return;
		}
		String bisherigerPath = builder.environment().getOrDefault("PATH", "");
		String neuerPath = bisherigerPath.isBlank() ? nodeBinDir.toString()
				: nodeBinDir + java.io.File.pathSeparator + bisherigerPath;
		builder.environment().put("PATH", neuerPath);
	}

	private static Path findeNode(Path userConfigDir, String pathEnv) {
		String override = System.getProperty("ptm.whatsapp.node.path", "");
		if (!override.isBlank() && istAusfuehrbarerNode(Path.of(override))) {
			return Path.of(override);
		}
		String envOverride = System.getenv("PTM_WHATSAPP_NODE");
		if (envOverride != null && !envOverride.isBlank() && istAusfuehrbarerNode(Path.of(envOverride))) {
			return Path.of(envOverride);
		}
		Path runtimeNode = findeNodeInRuntime(userConfigDir);
		if (runtimeNode != null) {
			return runtimeNode;
		}
		return findeInPath("node", pathEnv);
	}

	private static Path findeNodeInRuntime(Path userConfigDir) {
		Path runtime = userConfigDir.resolve("whatsapp").resolve("runtime");
		NodePaket paket = paketFuerAktuellePlattform();
		Path node = runtime.resolve(paket.rootVerzeichnis()).resolve(paket.executableRelativ());
		return istAusfuehrbarerNode(node) ? node : null;
	}

	private static Path findeNpm(Path node) {
		Path parent = node.toAbsolutePath().getParent();
		if (parent != null) {
			String npmName = istWindows() ? "npm.cmd" : "npm";
			Path nebenNode = parent.resolve(npmName);
			if (Files.isRegularFile(nebenNode)) {
				return nebenNode;
			}
		}
		return findeInPath("npm", System.getenv("PATH"));
	}

	private static Path findeInPath(String name, String pathEnv) {
		if (pathEnv == null || pathEnv.isBlank()) {
			return null;
		}
		String[] namen = istWindows() ? new String[] { name + ".exe", name + ".cmd", name + ".bat", name }
				: new String[] { name };
		for (String verzeichnis : pathEnv.split(java.io.File.pathSeparator)) {
			if (verzeichnis.isBlank()) {
				continue;
			}
			for (String kandidatName : namen) {
				Path kandidat = Path.of(verzeichnis, kandidatName);
				if (istAusfuehrbarerNodeName(name, kandidatName) && istAusfuehrbarerNode(kandidat)) {
					return kandidat;
				}
				if (!"node".equals(name) && Files.isRegularFile(kandidat)) {
					return kandidat;
				}
			}
		}
		return null;
	}

	private static boolean istAusfuehrbarerNodeName(String name, String kandidatName) {
		return "node".equals(name) && kandidatName.toLowerCase(Locale.ROOT).startsWith("node");
	}

	private static boolean istAusfuehrbarerNode(Path node) {
		if (!Files.isRegularFile(node)) {
			return false;
		}
		ProcessBuilder builder = new ProcessBuilder(node.toString(), "--version");
		builder.redirectErrorStream(true);
		try {
			Process process = builder.start();
			TimeoutWaechter waechter = new TimeoutWaechter(process, VERSION_CHECK_TIMEOUT);
			String ausgabe = liesAusgabe(process.getInputStream());
			process.waitFor();
			waechter.stoppen();
			if (waechter.zeitUeberschritten() || process.exitValue() != 0) {
				return false;
			}
			return erfuelltNodeMindestversion(ausgabe);
		} catch (IOException e) {
			logger.debug("Node-Kandidat konnte nicht gestartet werden: {}", node, e);
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	static boolean erfuelltNodeMindestversion(String versionsAusgabe) {
		String ersteZeile = versionsAusgabe.lines().findFirst().orElse("").trim();
		String ohnePraefix = ersteZeile.startsWith("v") ? ersteZeile.substring(1) : ersteZeile;
		int punkt = ohnePraefix.indexOf('.');
		String major = punkt >= 0 ? ohnePraefix.substring(0, punkt) : ohnePraefix;
		try {
			return Integer.parseInt(major) >= MIN_NODE_MAJOR_VERSION;
		} catch (NumberFormatException e) {
			logger.debug("Node-Version konnte nicht ermittelt werden aus: '{}'", versionsAusgabe);
			return false;
		}
	}

	static boolean bridgeAbhaengigkeitenVorhanden(Path bridgeDir) {
		Path nodeModules = bridgeDir.resolve("node_modules");
		return Files.isDirectory(nodeModules.resolve("@whiskeysockets").resolve("baileys"))
				&& Files.isDirectory(nodeModules.resolve("express"))
				&& Files.isDirectory(nodeModules.resolve("qrcode"))
				&& Files.isDirectory(nodeModules.resolve("pino"));
	}

	static NodePaket paketFuerAktuellePlattform() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String arch = normalisierteArchitektur(System.getProperty("os.arch", ""));
		try {
			if (os.contains("win")) {
				return paket("win", arch, ".zip", Path.of("node.exe"));
			}
			if (os.contains("mac") || os.contains("darwin")) {
				return paket("darwin", arch, ".tar.gz", Path.of("bin", "node"));
			}
			if (os.contains("linux")) {
				return paket("linux", arch, ".tar.xz", Path.of("bin", "node"));
			}
			throw new IllegalStateException("Nicht unterstützte WhatsApp-Node-Plattform: " + os + " / " + arch);
		} catch (IllegalStateException e) {
			throw new IllegalStateException("WhatsApp-Unterstützung kann für diese Plattform nicht automatisch eingerichtet werden: "
					+ os + " / " + arch, e);
		}
	}

	private static NodePaket paket(String os, String arch, String endung, Path executableRelativ) {
		String root = "node-v" + NODE_VERSION + "-" + os + "-" + arch;
		return new NodePaket(os, arch, root + endung, root, executableRelativ);
	}

	private static String normalisierteArchitektur(String arch) {
		String wert = arch.toLowerCase(Locale.ROOT);
		if (wert.equals("amd64") || wert.equals("x86_64")) {
			return "x64";
		}
		if (wert.equals("aarch64") || wert.equals("arm64")) {
			return "arm64";
		}
		throw new IllegalStateException("Nicht unterstützte WhatsApp-Node-Architektur: " + arch);
	}

	private static void download(String url, Path ziel) throws IOException {
		try {
			mitWiederholung("Download von " + url, () -> {
				HttpClient client = HttpClient.newBuilder()
						.version(HttpClient.Version.HTTP_1_1)
						.connectTimeout(DOWNLOAD_VERBINDUNGS_TIMEOUT)
						.build();
				HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(DOWNLOAD_TIMEOUT).GET().build();
				HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
				if (response.statusCode() != 200) {
					throw new IOException("Download fehlgeschlagen (HTTP " + response.statusCode() + "): " + url);
				}
				try (InputStream eingang = response.body()) {
					Files.copy(eingang, ziel, StandardCopyOption.REPLACE_EXISTING);
				}
				return null;
			});
		} catch (IOException e) {
			if (Thread.currentThread().isInterrupted()) {
				throw e;
			}
			throw new IOException("Verbindung zu " + url + " fehlgeschlagen nach " + DOWNLOAD_VERSUCHE
					+ " Versuchen (evtl. Firewall/Proxy oder SSL/TLS-Zertifikatsproblem): " + e.getMessage(), e);
		}
	}

	private static void pruefePruefsumme(Path datei, String dateiname) throws IOException, WhatsAppBridgeException {
		String checksummenUrl = DOWNLOAD_BASE_URL + "/v" + NODE_VERSION + "/SHASUMS256.txt";
		String erwarteterHash = ladeErwarteteChecksumme(checksummenUrl, dateiname);
		String tatsaechlicherHash = sha256Hex(datei);
		if (!erwarteterHash.equalsIgnoreCase(tatsaechlicherHash)) {
			Files.deleteIfExists(datei);
			throw new WhatsAppBridgeException(
					"Prüfsumme von " + dateiname + " stimmt nicht überein. Download wurde verworfen.");
		}
	}

	private static String ladeErwarteteChecksumme(String url, String dateiname) throws IOException {
		try {
			return mitWiederholung("Laden der Prüfsummen von " + url, () -> {
				HttpClient client = HttpClient.newBuilder()
						.version(HttpClient.Version.HTTP_1_1)
						.connectTimeout(DOWNLOAD_VERBINDUNGS_TIMEOUT)
						.build();
				HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(DOWNLOAD_TIMEOUT).GET().build();
				HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (response.statusCode() != 200) {
					throw new IOException("Prüfsummen konnten nicht geladen werden (HTTP " + response.statusCode() + "): " + url);
				}
				return response.body().lines()
						.map(String::trim)
						.filter(zeile -> zeile.endsWith(dateiname))
						.map(zeile -> zeile.split("\\s+")[0])
						.findFirst()
						.orElseThrow(() -> new IOException("Keine Prüfsumme für " + dateiname + " gefunden in " + url));
			});
		} catch (IOException e) {
			if (Thread.currentThread().isInterrupted()) {
				throw e;
			}
			throw new IOException("Verbindung zu " + url + " fehlgeschlagen nach " + DOWNLOAD_VERSUCHE + " Versuchen: "
					+ e.getMessage(), e);
		}
	}

	@FunctionalInterface
	private interface WiederholbareAktion<T> {
		T ausfuehren() throws IOException, InterruptedException;
	}

	private static <T> T mitWiederholung(String beschreibung, WiederholbareAktion<T> aktion) throws IOException {
		IOException letzterFehler = null;
		for (int versuch = 1; versuch <= DOWNLOAD_VERSUCHE; versuch++) {
			try {
				return aktion.ausfuehren();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IOException(beschreibung + " wurde unterbrochen", e);
			} catch (IOException e) {
				letzterFehler = e;
				logger.warn("{} fehlgeschlagen (Versuch {}/{}): {}", beschreibung, versuch, DOWNLOAD_VERSUCHE, e.getMessage());
				if (versuch < DOWNLOAD_VERSUCHE) {
					pausiereVorWiederholung(beschreibung);
				}
			}
		}
		throw letzterFehler;
	}

	private static void pausiereVorWiederholung(String beschreibung) throws IOException {
		try {
			Thread.sleep(DOWNLOAD_WIEDERHOLUNG_PAUSE.toMillis());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException(beschreibung + " wurde beim Warten auf Wiederholung unterbrochen", e);
		}
	}

	private static String sha256Hex(Path datei) throws IOException {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			try (InputStream in = Files.newInputStream(datei)) {
				byte[] puffer = new byte[8192];
				int gelesen;
				while ((gelesen = in.read(puffer)) != -1) {
					digest.update(puffer, 0, gelesen);
				}
			}
			return HexFormat.of().formatHex(digest.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IOException("SHA-256 ist nicht verfügbar", e);
		}
	}

	static void entpackeZip(Path zip, Path zielDir) throws IOException {
		try (ZipInputStream zipInput = new ZipInputStream(Files.newInputStream(zip))) {
			ZipEntry entry;
			while ((entry = zipInput.getNextEntry()) != null) {
				Path ziel = sicheresZiel(zielDir, entry.getName());
				if (entry.isDirectory()) {
					Files.createDirectories(ziel);
				} else {
					Path parent = ziel.getParent();
					if (parent != null) {
						Files.createDirectories(parent);
					}
					Files.copy(zipInput, ziel, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	private static void entpackeTar(Path archiv, Path zielDir) throws IOException, WhatsAppBridgeException {
		pruefeTarEintraege(archiv, zielDir);
		ProcessBuilder builder = new ProcessBuilder("tar", "-xf", archiv.toString(), "-C", zielDir.toString());
		builder.redirectErrorStream(true);
		try {
			Process process = builder.start();
			TimeoutWaechter waechter = new TimeoutWaechter(process, TAR_ENTPACKEN_TIMEOUT);
			String ausgabe = liesAusgabe(process.getInputStream());
			process.waitFor();
			waechter.stoppen();
			if (waechter.zeitUeberschritten()) {
				throw new WhatsAppBridgeException("Node.js-Archiv konnte nicht entpackt werden: tar hat zu lange gedauert.");
			}
			if (process.exitValue() != 0) {
				throw new WhatsAppBridgeException("Node.js-Archiv konnte nicht entpackt werden (tar Exit-Code "
						+ process.exitValue() + ").\n" + ausgabe);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new WhatsAppBridgeException("Entpacken der Node.js-Runtime wurde unterbrochen", e);
		}
	}

	private static void pruefeTarEintraege(Path archiv, Path zielDir) throws IOException, WhatsAppBridgeException {
		ProcessBuilder builder = new ProcessBuilder("tar", "-tf", archiv.toString());
		builder.redirectErrorStream(true);
		try {
			Process process = builder.start();
			TimeoutWaechter waechter = new TimeoutWaechter(process, TAR_PRUEFEN_TIMEOUT);
			try (BufferedReader reader = new BufferedReader(
					new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
				String zeile;
				while ((zeile = reader.readLine()) != null) {
					if (!zeile.isBlank()) {
						sicheresZiel(zielDir, zeile);
					}
				}
			}
			process.waitFor();
			waechter.stoppen();
			if (waechter.zeitUeberschritten() || process.exitValue() != 0) {
				throw new WhatsAppBridgeException("Node.js-Archiv konnte nicht geprüft werden.");
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new WhatsAppBridgeException("Prüfung der Node.js-Runtime wurde unterbrochen", e);
		}
	}

	private static Path sicheresZiel(Path zielDir, String entryName) throws IOException {
		Path ziel = zielDir.resolve(entryName).normalize();
		if (!ziel.startsWith(zielDir.normalize()) || Path.of(entryName).isAbsolute() || entryName.contains("..")) {
			throw new IOException("Unsicherer Archiv-Eintrag: " + entryName);
		}
		return ziel;
	}

	private static void setzeAusfuehrbar(Path node) {
		try {
			if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
				Files.setPosixFilePermissions(node, EnumSet.of(PosixFilePermission.OWNER_READ,
						PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE,
						PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_EXECUTE,
						PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_EXECUTE));
			}
		} catch (IOException | UnsupportedOperationException e) {
			logger.debug("Ausführbar-Bit für portable Node.js konnte nicht gesetzt werden: {}", node, e);
		}
	}

	private static boolean istWindows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	private static Path runtimeDir() {
		return WhatsAppBridgeManager.userConfigDir().resolve("whatsapp").resolve("runtime");
	}

	/**
	 * Erzwingt einen Prozess-Timeout unabhängig vom (potenziell blockierenden) Lesen der Prozessausgabe:
	 * ein Wächter-Thread wartet parallel mit {@link Process#waitFor(long, TimeUnit)} und beendet den
	 * Prozess bei Überschreitung zwangsweise, damit ein blockierendes {@code readLine()} im Aufrufer-Thread
	 * nicht das komplette Timeout aushebelt.
	 */
	private static final class TimeoutWaechter {
		private final Thread thread;
		private volatile boolean zeitUeberschritten;

		TimeoutWaechter(Process process, Duration timeout) {
			this.thread = new Thread(() -> {
				try {
					if (!process.waitFor(timeout.toSeconds(), TimeUnit.SECONDS)) {
						zeitUeberschritten = true;
						process.destroyForcibly();
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}, "whatsapp-setup-watchdog");
			thread.setDaemon(true);
			thread.start();
		}

		boolean zeitUeberschritten() {
			return zeitUeberschritten;
		}

		void stoppen() {
			thread.interrupt();
		}
	}

	private static void fortschritt(Consumer<Schritt> fortschritt, Schritt schritt) {
		if (fortschritt != null) {
			fortschritt.accept(Objects.requireNonNull(schritt));
		}
	}

	private static String liesAusgabe(InputStream inputStream) throws IOException {
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
			StringBuilder builder = new StringBuilder();
			String zeile;
			while ((zeile = reader.readLine()) != null) {
				if (builder.length() < 8000) {
					builder.append(zeile).append('\n');
				}
			}
			return builder.toString();
		}
	}
}
