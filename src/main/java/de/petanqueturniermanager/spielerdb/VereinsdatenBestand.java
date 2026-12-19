/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;

/**
 * Vereinsdaten für Export und Import: Angaben und Logos je Verein, Lieblingsbahnen je Vereinsmannschaft. Im Export
 * sind die Vereins- und Mannschaftsnummern die der DB, beim Import die der Datei.
 *
 * @param vollstaendig {@code true}, wenn die Quelle die Vereinsdaten aller ihrer Vereine und die Lieblingsbahnen
 *                     aller ihrer Mannschaften enthält: Was dann fehlt, ist in der Quelle leer, und „Aktualisieren“
 *                     entfernt es auch im Ziel. {@code false} bei Quellen ohne Vereinsdaten.
 */
public record VereinsdatenBestand(List<VereinDatenRepository.Eintrag> daten,
		List<VereinDatenRepository.LogoEintrag> logos, List<MannschaftsBahnen> mannschaftsBahnen,
		boolean vollstaendig) {

	/** Quellen ohne Vereinsdaten (CSV, Calc, ältere JSON). */
	public static final VereinsdatenBestand LEER = new VereinsdatenBestand(List.of(), List.of(), List.of(), false);

	public VereinsdatenBestand {
		daten = List.copyOf(daten);
		logos = List.copyOf(logos);
		mannschaftsBahnen = List.copyOf(mannschaftsBahnen);
	}
}
