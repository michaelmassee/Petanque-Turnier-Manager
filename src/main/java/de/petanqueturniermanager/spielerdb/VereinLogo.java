/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static java.util.Objects.requireNonNull;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Logo eines Vereins als Kopie der Bilddatei (PNG oder JPEG, höchstens {@value #MAX_BYTES} Bytes). Liegt in der
 * Spieler-DB, damit es mit Export und Sicherung auf einen anderen Rechner umzieht.
 */
public final class VereinLogo {

	public static final int MAX_BYTES = 1024 * 1024;
	public static final String MIME_PNG = "image/png";
	public static final String MIME_JPEG = "image/jpeg";

	private final String mimeTyp;
	private final byte[] daten;

	public VereinLogo(String mimeTyp, byte[] daten) {
		this.mimeTyp = requireNonNull(mimeTyp);
		this.daten = requireNonNull(daten).clone();
	}

	/** Der MIME-Typ zur Dateiendung, leer bei anderen Formaten als PNG und JPEG. */
	public static Optional<String> mimeTypZuDatei(String dateiname) {
		String klein = dateiname.toLowerCase(Locale.ROOT);
		if (klein.endsWith(".png")) {
			return Optional.of(MIME_PNG);
		}
		if (klein.endsWith(".jpg") || klein.endsWith(".jpeg")) {
			return Optional.of(MIME_JPEG);
		}
		return Optional.empty();
	}

	public String mimeTyp() {
		return mimeTyp;
	}

	public byte[] daten() {
		return daten.clone();
	}

	@Override
	public boolean equals(Object anderes) {
		return anderes instanceof VereinLogo logo && mimeTyp.equals(logo.mimeTyp) && Arrays.equals(daten, logo.daten);
	}

	@Override
	public int hashCode() {
		return 31 * mimeTyp.hashCode() + Arrays.hashCode(daten);
	}

	@Override
	public String toString() {
		return "VereinLogo[" + mimeTyp + ", " + daten.length + " Bytes]";
	}
}
