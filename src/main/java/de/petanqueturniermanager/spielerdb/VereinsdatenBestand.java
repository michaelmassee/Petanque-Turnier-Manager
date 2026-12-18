/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;
import java.util.Set;

/**
 * Vereinsdaten für Export und Import: Angaben und Logos je Verein und die beim Training-Start vorausgewählten
 * Mannschaften. Im Export sind die Nummern die der DB, beim Import die der Datei.
 */
public record VereinsdatenBestand(List<VereinDatenRepository.Eintrag> daten,
		List<VereinDatenRepository.LogoEintrag> logos, Set<Integer> vorausgewaehlteMannschaften) {

	/** Quellen ohne Vereinsdaten (CSV, Calc, ältere JSON). */
	public static final VereinsdatenBestand LEER = new VereinsdatenBestand(List.of(), List.of(), Set.of());

	public VereinsdatenBestand {
		daten = List.copyOf(daten);
		logos = List.copyOf(logos);
		vorausgewaehlteMannschaften = Set.copyOf(vorausgewaehlteMannschaften);
	}
}
