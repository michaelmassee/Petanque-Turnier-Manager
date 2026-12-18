/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static java.util.Objects.requireNonNull;

import org.jspecify.annotations.Nullable;

/**
 * Darstellung und Kontakt eines Vereins (Dialog „Vereinsdaten“). Texte sind getrimmt, leer heißt „nicht
 * angegeben“; das Kürzel ist wie der Vereinsname bereinigt ({@link VereinsName}) und höchstens
 * {@value #MAX_KUERZEL} Zeichen lang.
 *
 * @param farbe Vereinsfarbe als RGB, {@code null} = keine
 */
public record VereinDaten(String kuerzel, @Nullable Integer farbe, String ansprechpartner, String email,
		String telefon, String webseite, String strasse, String plz, String ort) {

	public static final int MAX_KUERZEL = 10;

	public static final VereinDaten LEER = new VereinDaten("", null, "", "", "", "", "", "", "");

	public VereinDaten {
		String bereinigt = VereinsName.bereinige(requireNonNull(kuerzel));
		kuerzel = bereinigt.length() > MAX_KUERZEL ? bereinigt.substring(0, MAX_KUERZEL).strip() : bereinigt;
		ansprechpartner = requireNonNull(ansprechpartner).strip();
		email = requireNonNull(email).strip();
		telefon = requireNonNull(telefon).strip();
		webseite = requireNonNull(webseite).strip();
		strasse = requireNonNull(strasse).strip();
		plz = requireNonNull(plz).strip();
		ort = requireNonNull(ort).strip();
	}
}
