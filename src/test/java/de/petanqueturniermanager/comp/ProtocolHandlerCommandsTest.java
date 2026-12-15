package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Prüft, dass alle ptm:-Commands in den XCU-Dateien als Konstante in
 * {@link ProtocolHandler} definiert sind – und umgekehrt. Ausgenommen sind die Einträge des PTM-Online-Untermenüs,
 * das {@link PtmOnlineMenuController} zur Laufzeit aufbaut.
 */
public class ProtocolHandlerCommandsTest {

	private static final Pattern PTM_PATTERN = Pattern.compile("ptm:([\\w]+)");
	/** Kommandos ohne Menüeintrag; die Zugangsdaten öffnet nur eine Schaltfläche der PTM-Online-Infoleiste. */
	private static final Set<String> VERSTECKTE_COMMANDS_OHNE_XCU = Set.of(
			ProtocolHandler.CMD_TRIPTETE_KONFIGURATION,
			ProtocolHandler.CMD_PTMONLINE_ZUGANGSDATEN);

	/** Alle CMD_*-Konstanten aus ProtocolHandler per Reflection einlesen. */
	private Set<String> constantValues() throws IllegalAccessException {
		Set<String> values = new HashSet<>();
		for (Field field : ProtocolHandler.class.getDeclaredFields()) {
			if (Modifier.isStatic(field.getModifiers())
					&& Modifier.isFinal(field.getModifiers())
					&& field.getType() == String.class
					&& field.getName().startsWith("CMD_")) {
				values.add((String) field.get(null));
			}
		}
		return values;
	}

	/** Alle ptm:-Commands aus sämtlichen XCU-Dateien im registry-Verzeichnis. */
	private Set<String> xcuCommands() throws Exception {
		Set<String> commands = new HashSet<>();
		Path registryDir = Paths.get("registry");
		try (Stream<Path> files = Files.walk(registryDir)) {
			files.filter(p -> p.toString().endsWith(".xcu")).forEach(xcu -> {
				try {
					String content = Files.readString(xcu);
					Matcher m = PTM_PATTERN.matcher(content);
					while (m.find()) {
						String cmd = m.group(1);
						if (!"*".equals(cmd)) {
							commands.add(cmd);
						}
					}
				} catch (Exception e) {
					throw new RuntimeException("Fehler beim Lesen von " + xcu, e);
				}
			});
		}
		return commands;
	}

	@Test
	void alleXcuCommandsHabenEineKonstante() throws Exception {
		Set<String> constants = constantValues();
		Set<String> xcu = xcuCommands();

		Set<String> nichtInKonstanten = new HashSet<>(xcu);
		nichtInKonstanten.removeAll(constants);

		assertThat(nichtInKonstanten)
				.as("XCU-Commands ohne CMD_-Konstante in ProtocolHandler")
				.isEmpty();
	}

	@Test
	void alleKonstantenHabenEinenXcuEintrag() throws Exception {
		Set<String> constants = constantValues();
		Set<String> xcu = xcuCommands();

		Set<String> nichtInXcu = new HashSet<>(constants);
		nichtInXcu.removeAll(xcu);
		nichtInXcu.removeAll(VERSTECKTE_COMMANDS_OHNE_XCU);
		nichtInXcu.removeAll(PtmOnlineMenuController.BEFEHLE);

		assertThat(nichtInXcu)
				.as("CMD_-Konstanten ohne ptm:-Eintrag in XCU-Dateien")
				.isEmpty();
	}

	@Test
	void ptmOnlineUntermenueHaengtAmMenueController() throws Exception {
		assertThat(xcuCommands())
				.as("Das PTM-Online-Untermenü braucht seinen Einstieg in der XCU")
				.contains(ProtocolHandler.CMD_PTMONLINE_MENU);
	}

	@Test
	void toolbarDruckenIstInDruckvorschauErlaubt() {
		assertThat(ProtocolHandler.darfDispatchInDruckvorschauAusfuehren(ProtocolHandler.CMD_TOOLBAR_DRUCKEN))
				.as("Drucken aus der PTM-Toolbar muss auch in der LibreOffice-Druckvorschau ausführbar bleiben")
				.isTrue();

		assertThat(ProtocolHandler.darfDispatchInDruckvorschauAusfuehren(ProtocolHandler.CMD_TOOLBAR_WEITER))
				.as("PTM-Sheet-Aktionen bleiben in der Druckvorschau blockiert")
				.isFalse();
	}

	@Test
	void siegergeldCommandIstInEnableLogikRegistriert() throws Exception {
		String source = Files.readString(Paths.get(
				"src/main/java/de/petanqueturniermanager/comp/ProtocolHandler.java"));

		// isEnabled(...) ist private und benoetigt einen echten XSpreadsheetDocument-Kontext,
		// daher hier nur ein Quelltext-Check statt eines echten Verhaltenstests. Siegergeld
		// ist als freier Rechner bewusst unabhängig vom aktiven Turniersystem verfügbar.
		assertThat(source)
				.as("Siegergeld muss im Menü unabhängig vom Turniersystem aktiv sein")
				.containsPattern("case\\s+CMD_SIEGERGELD_BERECHNEN\\s*"
						+ "(?:(?!case\\s)[\\s\\S])*?"
						+ "->\\s*true");
	}
}
