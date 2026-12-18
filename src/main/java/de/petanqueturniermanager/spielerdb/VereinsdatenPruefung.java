/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.regex.Pattern;

/**
 * Einfache Formatprüfung für E-Mail und Webseite eines Vereins. Sie warnt nur; gespeichert wird auch eine Angabe,
 * die nicht passt. Leere Angaben gelten als in Ordnung.
 */
public final class VereinsdatenPruefung {

	private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s.]+");
	private static final Pattern WEBSEITE = Pattern.compile("(?i)(https?://)?[^\\s/.]+(\\.[^\\s/.]+)+(/\\S*)?");

	private VereinsdatenPruefung() {
	}

	public static boolean istEmailPlausibel(String email) {
		return email.isBlank() || EMAIL.matcher(email.strip()).matches();
	}

	public static boolean istWebseitePlausibel(String webseite) {
		return webseite.isBlank() || WEBSEITE.matcher(webseite.strip()).matches();
	}
}
