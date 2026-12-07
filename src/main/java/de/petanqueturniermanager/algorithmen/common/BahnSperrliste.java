/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest die Liste gesperrter Bahnen in Bereichssyntax, z. B. {@code "4, 11, 20-22"}.
 * <p>
 * Einträge werden durch Komma, Semikolon oder Leerraum getrennt. Ein Eintrag ist eine Bahnnummer &gt;= 1 oder ein
 * Bereich {@code von-bis} mit {@code von <= bis}. Leerraum um den Bindestrich ist erlaubt.
 */
public final class BahnSperrliste {

	private static final Pattern TRENNER = Pattern.compile("[,;\\s]+");
	private static final Pattern BEREICH = Pattern.compile("\\s*(\\d{1,6})\\s*-\\s*(\\d{1,6})\\s*");
	private static final Pattern EINZELN = Pattern.compile("\\d{1,6}");
	private static final Pattern BINDESTRICH_MIT_LEERRAUM = Pattern.compile("\\s*-\\s*");

	private BahnSperrliste() {
		// Hilfsklasse
	}

	/**
	 * @param sperrliste Text aus der Konfiguration, {@code null} oder leer = keine Sperre
	 * @return gesperrte Bahnen aufsteigend
	 * @throws BahnSperrlisteException mit dem ersten nicht lesbaren Eintrag
	 */
	public static SortedSet<Integer> parse(String sperrliste) {
		SortedSet<Integer> gesperrt = new TreeSet<>();
		if (sperrliste == null || sperrliste.isBlank()) {
			return gesperrt;
		}
		String normalisiert = BINDESTRICH_MIT_LEERRAUM.matcher(sperrliste.strip()).replaceAll("-");
		for (String eintrag : TRENNER.split(normalisiert)) {
			if (!eintrag.isEmpty()) {
				fuegeEintragHinzu(eintrag, gesperrt);
			}
		}
		return gesperrt;
	}

	/** @return {@code true}, wenn {@link #parse(String)} den Text ohne Fehler liest */
	public static boolean istGueltig(String sperrliste) {
		try {
			parse(sperrliste);
			return true;
		} catch (BahnSperrlisteException e) {
			return false;
		}
	}

	private static void fuegeEintragHinzu(String eintrag, SortedSet<Integer> gesperrt) {
		Matcher bereich = BEREICH.matcher(eintrag);
		if (bereich.matches()) {
			int von = Integer.parseInt(bereich.group(1));
			int bis = Integer.parseInt(bereich.group(2));
			if (von < 1 || von > bis) {
				throw new BahnSperrlisteException(eintrag);
			}
			for (int bahn = von; bahn <= bis; bahn++) {
				gesperrt.add(bahn);
			}
		} else if (EINZELN.matcher(eintrag).matches()) {
			int bahn = Integer.parseInt(eintrag);
			if (bahn < 1) {
				throw new BahnSperrlisteException(eintrag);
			}
			gesperrt.add(bahn);
		} else {
			throw new BahnSperrlisteException(eintrag);
		}
	}
}
