/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Bereinigt Vereinsnamen, bevor sie in die Spieler-DB kommen: Jede Art von Leerraum (Tabulator, Zeilenumbruch,
 * geschütztes Leerzeichen) wird zu einem Leerzeichen, mehrere Leerzeichen zu einem, Randleerzeichen entfallen.
 * Erlaubt sind Buchstaben (mit Umlauten und Akzenten), Ziffern, Leerzeichen und {@code . - & ' ’ / ( ) ,}; alle
 * anderen Zeichen – auch unsichtbare Steuer- und Formatzeichen sowie Emojis – werden entfernt.
 */
public final class VereinsName {

	private static final Pattern LEERRAUM = Pattern.compile("[\\s\\p{Z}]+");
	private static final Pattern NICHT_ERLAUBT = Pattern.compile("[^\\p{L}\\p{M}\\p{N} .\\-&'\u2019/(),]");

	private VereinsName() {
	}

	/** Der bereinigte Name; leer, wenn nichts Erlaubtes übrig bleibt. */
	public static String bereinige(String name) {
		String zusammengesetzt = Normalizer.normalize(name, Normalizer.Form.NFC);
		String ohneSonderzeichen = NICHT_ERLAUBT.matcher(LEERRAUM.matcher(zusammengesetzt).replaceAll(" "))
				.replaceAll("");
		return LEERRAUM.matcher(ohneSonderzeichen).replaceAll(" ").strip();
	}
}
