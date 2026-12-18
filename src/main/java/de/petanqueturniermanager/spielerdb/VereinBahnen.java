/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static java.util.Objects.requireNonNull;

/**
 * Bahnen auf dem Platz eines Vereins; Vorbelegung des Bahnvorrats neuer Dokumente.
 *
 * @param anzahl    Anzahl Bahnen, 0 = nicht angegeben
 * @param gesperrte gesperrte Bahnen in Bereichssyntax, z.&nbsp;B. {@code "4, 11, 20-22"}
 */
public record VereinBahnen(int anzahl, String gesperrte) {

	public static final VereinBahnen KEINE = new VereinBahnen(0, "");

	public VereinBahnen {
		anzahl = Math.max(0, anzahl);
		gesperrte = requireNonNull(gesperrte).strip();
	}

	public boolean istAngegeben() {
		return anzahl > 0;
	}
}
