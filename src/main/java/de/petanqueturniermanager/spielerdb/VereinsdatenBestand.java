/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;

/**
 * Vereinsdaten für Export und Import: Angaben und Logos je Verein. Im Export sind die Vereinsnummern die der DB,
 * beim Import die der Datei.
 */
public record VereinsdatenBestand(List<VereinDatenRepository.Eintrag> daten,
		List<VereinDatenRepository.LogoEintrag> logos) {

	/** Quellen ohne Vereinsdaten (CSV, Calc, ältere JSON). */
	public static final VereinsdatenBestand LEER = new VereinsdatenBestand(List.of(), List.of());

	public VereinsdatenBestand {
		daten = List.copyOf(daten);
		logos = List.copyOf(logos);
	}
}
