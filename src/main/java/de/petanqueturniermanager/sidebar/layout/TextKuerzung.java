/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.layout;

import java.util.function.ToIntFunction;

/**
 * Kürzt einen einzeiligen Text auf eine Breite und hängt „…“ an. UNO-frei: Die Breite eines Textes liefert der
 * Aufrufer.
 *
 * @author Michael Massee
 */
public final class TextKuerzung {

	static final String ELLIPSE = "…";

	private TextKuerzung() {
	}

	/**
	 * @param text      vollständiger Text
	 * @param breite    verfügbare Breite, &lt;= 0 = unbekannt (Text bleibt ungekürzt)
	 * @param breiteVon Breite eines Textes in derselben Einheit wie {@code breite}
	 * @return der Text, wenn er passt; sonst der längste Anfang mit „…“, der passt; mindestens „…“
	 */
	public static String kuerze(String text, int breite, ToIntFunction<String> breiteVon) {
		if (breite <= 0 || text.isEmpty() || breiteVon.applyAsInt(text) <= breite) {
			return text;
		}
		int passt = 0;
		int zuLang = text.length();
		while (zuLang - passt > 1) {
			int mitte = (passt + zuLang) >>> 1;
			if (breiteVon.applyAsInt(gekuerzt(text, mitte)) <= breite) {
				passt = mitte;
			} else {
				zuLang = mitte;
			}
		}
		return gekuerzt(text, passt);
	}

	/** Die ersten {@code laenge} Zeichen mit „…“; trennt kein Surrogatpaar und keine Leerzeichen vor der Ellipse. */
	private static String gekuerzt(String text, int laenge) {
		int ende = laenge;
		if (ende > 0 && Character.isHighSurrogate(text.charAt(ende - 1))) {
			ende--;
		}
		return text.substring(0, ende).stripTrailing() + ELLIPSE;
	}
}
