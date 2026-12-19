/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static java.util.Objects.requireNonNull;

/**
 * Lieblingsbahnen einer Vereinsmannschaft, z.&nbsp;B. „1-3“ oder „4, 5, 6“, in der Schreibweise der Bahn-Sperrliste
 * ({@link de.petanqueturniermanager.algorithmen.common.BahnSperrliste}). Das Training vergibt diese Bahnen bevorzugt
 * an Spiele der Mannschaft.
 *
 * @param mannschaftNr NR der Vereinsmannschaft (im Export die der DB, beim Import die der Datei)
 * @param bahnen       Bahnbereich, nie leer
 */
public record MannschaftsBahnen(int mannschaftNr, String bahnen) {

	public MannschaftsBahnen {
		requireNonNull(bahnen);
	}
}
