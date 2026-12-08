/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Findet und beendet Bridge-Prozesse, die PTM nicht selbst in dieser Sitzung gestartet hat.
 * <p>
 * Eine Bridge überlebt das Beenden von LibreOffice. Bridges ab Version 5.40.51 lassen sich über
 * {@code POST /shutdown} beenden; ältere kennen diesen Endpunkt nicht und werden hier über die Prozessliste
 * gefunden. Betroffen sind nur Node-Prozesse, die eines der Bridge-Skripte ausführen (Linux, macOS) oder aus der
 * von PTM installierten portablen Node-Laufzeit stammen (Windows liefert keine Kommandozeile fremder Prozesse).
 */
final class WhatsAppBridgeProzesse {

	private static final Logger logger = LogManager.getLogger(WhatsAppBridgeProzesse.class);

	private static final long BEENDEN_WARTEZEIT_SEKUNDEN = 5;

	private WhatsAppBridgeProzesse() {
	}

	/**
	 * @param skripte          bekannte Pfade der Bridge-{@code server.js}
	 * @param portableRuntime  Verzeichnis der von PTM installierten Node-Laufzeit
	 * @return Anzahl der beendeten Prozesse
	 */
	static int beendeFremdeBridges(List<Path> skripte, Path portableRuntime) {
		Predicate<ProcessHandle.Info> istBridge = info -> istBridgeProzess(info.command().orElse(""),
				info.commandLine().orElse(""), skripte, portableRuntime);
		List<ProcessHandle> bridges = ProcessHandle.allProcesses()
				.filter(p -> p.pid() != ProcessHandle.current().pid())
				.filter(p -> istBridge.test(p.info()))
				.toList();
		bridges.forEach(WhatsAppBridgeProzesse::beende);
		return bridges.size();
	}

	/**
	 * @param command     ausführbare Datei des Prozesses, leer wenn unbekannt
	 * @param commandLine komplette Kommandozeile, leer wenn das Betriebssystem sie nicht liefert
	 */
	static boolean istBridgeProzess(String command, String commandLine, List<Path> skripte, Path portableRuntime) {
		if (!commandLine.isEmpty()) {
			return skripte.stream().anyMatch(skript -> commandLine.contains(skript.toString()));
		}
		return !command.isEmpty() && Path.of(command).toAbsolutePath().normalize()
				.startsWith(portableRuntime.toAbsolutePath().normalize());
	}

	private static void beende(ProcessHandle prozess) {
		logger.info("Beende veraltete WhatsApp-Bridge (PID {})", prozess.pid());
		prozess.destroy();
		try {
			prozess.onExit().get(BEENDEN_WARTEZEIT_SEKUNDEN, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			logger.warn("WhatsApp-Bridge (PID {}) reagiert nicht, beende zwangsweise", prozess.pid(), e);
			prozess.destroyForcibly();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			prozess.destroyForcibly();
		} catch (ExecutionException e) {
			logger.warn("Warten auf Ende der WhatsApp-Bridge (PID {}) fehlgeschlagen", prozess.pid(), e);
		}
	}
}
