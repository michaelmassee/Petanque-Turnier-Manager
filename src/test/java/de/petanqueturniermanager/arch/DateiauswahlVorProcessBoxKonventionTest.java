/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.arch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Quality Gate: Befehle, die eine Ordner- oder Dateiauswahl öffnen, laufen in
 * {@code ProtocolHandler.behandleDialogBefehl} – vor der ProcessBox. Im übrigen Dispatch-Zweig kommt die ProcessBox
 * zuerst in den Vordergrund, die Auswahl liegt dann unsichtbar darunter und der Befehl scheint „nichts zu tun“
 * (Download-Verzeichnis 2026-05, Training-Spielführer-Dateien 2026-12).
 */
class DateiauswahlVorProcessBoxKonventionTest {

	private static final Path PROTOCOL_HANDLER = Path
			.of("src/main/java/de/petanqueturniermanager/comp/ProtocolHandler.java");
	private static final Path TRAINING_BEFEHLE = Path
			.of("src/main/java/de/petanqueturniermanager/training/TrainingBefehle.java");

	/** Befehle mit Ordner- oder Dateiauswahl. */
	private static final List<String> BEFEHLE_MIT_AUSWAHL = List.of("CMD_TRAINING_DATEIEN_ERSTELLEN",
			"CMD_TRAINING_DATEIEN_EINLESEN", "CMD_EXPORT_VERZEICHNIS", "CMD_DOWNLOAD_EXTENSION");

	@Test
	void befehleMitAuswahlLaufenImDialogZweig() throws IOException {
		String quelle = Files.readString(PROTOCOL_HANDLER);
		String dialogZweig = methodenRumpf(quelle, "private boolean behandleDialogBefehl(");
		String dispatchZweig = methodenRumpf(quelle, "public void dispatch(URL url");

		for (String befehl : BEFEHLE_MIT_AUSWAHL) {
			assertThat(dialogZweig).as("%s im Dialog-Zweig", befehl).contains("case " + befehl);
			assertThat(dispatchZweig).as("%s nicht hinter der ProcessBox", befehl).doesNotContain("case " + befehl);
		}
	}

	/** Jede Training-Methode, die eine Auswahl öffnet, darf nicht aus dem Dispatch-Zweig aufgerufen werden. */
	@Test
	void trainingBefehleMitAuswahlNichtHinterDerProcessBox() throws IOException {
		String befehle = Files.readString(TRAINING_BEFEHLE);
		String dispatchZweig = methodenRumpf(Files.readString(PROTOCOL_HANDLER), "public void dispatch(URL url");
		Matcher methode = Pattern.compile("public static void (\\w+)\\(").matcher(befehle);
		int gefunden = 0;
		while (methode.find()) {
			String rumpf = methodenRumpf(befehle, methode.group(0));
			if (rumpf.contains("waehleOrdner(") || rumpf.contains("waehleDateien(")) {
				gefunden++;
				assertThat(dispatchZweig).as("TrainingBefehle.%s öffnet eine Auswahl", methode.group(1))
						.doesNotContain("TrainingBefehle." + methode.group(1) + "(");
			}
		}
		assertThat(gefunden).as("Methoden mit Auswahl in TrainingBefehle").isPositive();
	}

	/** Text vom Methodenkopf bis zur passenden schließenden Klammer. */
	private static String methodenRumpf(String quelle, String kopf) {
		int start = quelle.indexOf(kopf);
		assertThat(start).as("Methode %s", kopf).isNotNegative();
		int offen = quelle.indexOf('{', start);
		int tiefe = 0;
		for (int i = offen; i < quelle.length(); i++) {
			char zeichen = quelle.charAt(i);
			if (zeichen == '{') {
				tiefe++;
			} else if (zeichen == '}' && --tiefe == 0) {
				return quelle.substring(start, i + 1);
			}
		}
		throw new IllegalStateException("Methode nicht abgeschlossen: " + kopf);
	}
}
