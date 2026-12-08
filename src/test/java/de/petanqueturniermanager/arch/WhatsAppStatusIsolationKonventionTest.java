/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.arch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Quality Gate: Die WhatsApp-Statusabfrage für die Sidebar ({@code WhatsAppStatusBeobachter}) darf den Turnierbetrieb
 * nie stören. Sie läuft in einem eigenen Thread und darf daher nichts benutzen, was Dokument, UI oder die Bridge
 * selbst beeinflusst oder blockieren kann.
 * <p>
 * Geprüft wird der Quelltext auf verbotene Bezüge (Kommentare ausgenommen):
 * <ul>
 * <li>kein UNO/VCL, kein Dokument, kein {@code SheetRunner}, keine Neuberechnung;</li>
 * <li>keine Methoden des {@code WhatsAppBridgeManager}, die dessen Sperre nehmen oder die Bridge starten/beenden;</li>
 * <li>keine Meldungsfenster, keine ProcessBox, kein Logging oberhalb von DEBUG.</li>
 * </ul>
 */
class WhatsAppStatusIsolationKonventionTest {

	private static final Path QUELLE = Path.of(
			"src/main/java/de/petanqueturniermanager/whatsapp/WhatsAppStatusBeobachter.java");

	/** Verbotenes Muster → Begründung. */
	private static final Map<String, String> VERBOTEN = Map.ofEntries(
			Map.entry("com.sun.star", "kein UNO/VCL im Abfrage-Thread"),
			Map.entry("UnoRuntime", "kein UNO im Abfrage-Thread"),
			Map.entry("LoMainThread", "Marshalling ist Sache der Empfänger (Sidebar), nicht der Abfrage"),
			Map.entry("WorkingSpreadsheet", "kein Dokumentzugriff"),
			Map.entry("DocumentHelper", "kein Dokumentzugriff"),
			Map.entry("SheetRunner", "keine Turnierläufe anstoßen"),
			Map.entry("XCalculatable", "keine Neuberechnung"),
			Map.entry("Neuberechnung", "keine Neuberechnung"),
			Map.entry("starteOderVerbinde", "die Statusabfrage startet die Bridge nie"),
			Map.entry("beendeLaufendeBridge", "die Statusabfrage beendet die Bridge nie"),
			Map.entry("bridgeBereitstellen", "keine Installation aus der Statusabfrage"),
			Map.entry("installieren(", "keine Installation aus der Statusabfrage"),
			Map.entry("vorbereiten(", "keine Installation aus der Statusabfrage"),
			Map.entry("synchronized (WhatsAppBridgeManager", "nie die Sperre des Managers nehmen"),
			Map.entry("MessageBox", "keine Meldungsfenster"),
			Map.entry("processBox", "keine ProcessBox"),
			Map.entry("ProcessBox", "keine ProcessBox"),
			Map.entry("logger.info", "kein Log-Spam: nur DEBUG"),
			Map.entry("logger.warn", "kein Log-Spam: nur DEBUG"),
			Map.entry("logger.error", "kein Log-Spam: nur DEBUG"));

	@Test
	void statusabfrageIstVomTurnierbetriebIsoliert() throws IOException {
		List<String> verstoesse = new ArrayList<>();
		List<String> zeilen = Files.readAllLines(QUELLE, StandardCharsets.UTF_8);
		for (int i = 0; i < zeilen.size(); i++) {
			String code = ohneKommentar(zeilen.get(i));
			int zeilenNr = i + 1;
			VERBOTEN.forEach((muster, grund) -> {
				if (code.contains(muster)) {
					verstoesse.add(QUELLE.getFileName() + ":" + zeilenNr + ": '" + muster + "' – " + grund);
				}
			});
		}

		assertThat(verstoesse)
				.as("Die WhatsApp-Statusabfrage der Sidebar darf den Turnierbetrieb nie stören.")
				.isEmpty();
	}

	@Test
	void abfrageThreadIstDaemonUndEndetOhneEmpfaenger() throws IOException {
		String quelltext = Files.readString(QUELLE, StandardCharsets.UTF_8);

		assertThat(quelltext)
				.as("Abfrage-Thread muss ein Daemon-Thread sein und ohne Empfänger beendet werden")
				.contains("setDaemon(true)")
				.contains("shutdownNow()");
	}

	/** Entfernt Zeilenkommentare und JavaDoc-/Blockkommentarzeilen. */
	private static String ohneKommentar(String zeile) {
		String getrimmt = zeile.strip();
		if (getrimmt.startsWith("*") || getrimmt.startsWith("/*") || getrimmt.startsWith("//")) {
			return "";
		}
		int kommentar = zeile.indexOf("//");
		return kommentar >= 0 ? zeile.substring(0, kommentar) : zeile;
	}
}
