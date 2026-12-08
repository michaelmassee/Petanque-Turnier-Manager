/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/**
 * Fingerabdrücke der WhatsApp-Bridge-Dateien.
 * <p>
 * Die Bridge wird aus der Extension ins Benutzerprofil kopiert, ihre {@code node_modules} dort per {@code npm ci}
 * installiert. Damit ein Plugin-Update auch neue Abhängigkeiten (z.B. eine neue Baileys-Version) ausrollt,
 * vergleicht PTM zwei Fingerabdrücke:
 * <ul>
 * <li>{@link #abhaengigkeiten(Path)} über {@code package.json}, {@code package-lock.json} und {@code .npmrc} – wird
 * nach erfolgreicher Installation als Stempeldatei abgelegt; weicht er ab, muss neu installiert werden.</li>
 * <li>{@link #gesamt(Path)} zusätzlich über die Skripte ({@link #SKRIPTE}) – wird der laufenden Bridge übergeben und von ihr in
 * {@code /status} gemeldet; weicht er ab, läuft noch eine veraltete Bridge.</li>
 * </ul>
 */
final class WhatsAppBridgeStempel {

	/** Einstiegsskript der Bridge. */
	static final String SKRIPT = "server.js";
	/** Alle Skripte der Bridge; ändern sich nur diese, genügt Kopieren ohne Neuinstallation. */
	static final List<String> SKRIPTE = List.of(SKRIPT, "gesendete-nachrichten.js");
	static final List<String> ABHAENGIGKEITS_DATEIEN = List.of("package.json", "package-lock.json", ".npmrc");
	static final String STEMPEL_DATEI = ".ptm-abhaengigkeiten";

	private WhatsAppBridgeStempel() {
	}

	static String abhaengigkeiten(Path bridgeDir) throws IOException {
		return hash(bridgeDir, ABHAENGIGKEITS_DATEIEN);
	}

	static String gesamt(Path bridgeDir) throws IOException {
		return hash(bridgeDir, Stream.concat(SKRIPTE.stream(), ABHAENGIGKEITS_DATEIEN.stream()).toList());
	}

	/**
	 * @return {@code true}, wenn in {@code zielDir} genau die Abhängigkeiten von {@code quellDir} installiert sind
	 */
	static boolean abhaengigkeitenAktuell(Path quellDir, Path zielDir) throws IOException {
		Path stempelDatei = zielDir.resolve(STEMPEL_DATEI);
		if (!Files.isRegularFile(stempelDatei)) {
			return false;
		}
		String installiert = Files.readString(stempelDatei, StandardCharsets.UTF_8).strip();
		return installiert.equals(abhaengigkeiten(quellDir));
	}

	/**
	 * @return {@code true}, wenn {@code zielDir} dieselben Paketdateien wie {@code quellDir} enthält – unabhängig
	 *         davon, ob dort schon ein Stempel liegt (z.B. nach einer manuellen Installation)
	 */
	static boolean gleicheAbhaengigkeiten(Path quellDir, Path zielDir) throws IOException {
		return abhaengigkeiten(quellDir).equals(abhaengigkeiten(zielDir));
	}

	static void schreibeAbhaengigkeiten(Path bridgeDir) throws IOException {
		Files.writeString(bridgeDir.resolve(STEMPEL_DATEI), abhaengigkeiten(bridgeDir), StandardCharsets.UTF_8);
	}

	/**
	 * Hasht Dateiname und Inhalt jeder Datei; fehlende optionale Dateien gehen als „fehlt“ ein, damit Hinzufügen
	 * oder Entfernen einer Datei den Fingerabdruck ebenfalls ändert.
	 */
	private static String hash(Path dir, List<String> dateien) throws IOException {
		MessageDigest digest = sha256();
		for (String name : dateien) {
			digest.update(name.getBytes(StandardCharsets.UTF_8));
			digest.update((byte) 0);
			Path datei = dir.resolve(name);
			if (Files.isRegularFile(datei)) {
				digest.update(Files.readAllBytes(datei));
			} else {
				digest.update("fehlt".getBytes(StandardCharsets.UTF_8));
			}
			digest.update((byte) 0);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static MessageDigest sha256() throws IOException {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IOException("SHA-256 ist nicht verfügbar", e);
		}
	}
}
