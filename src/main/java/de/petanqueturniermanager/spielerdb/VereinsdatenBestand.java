/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;
import java.util.Set;

/**
 * Vereinsdaten für Export und Import: Angaben und Logos je Verein, Lieblingsbahnen je Vereinsmannschaft. Im Export
 * sind die Vereins- und Mannschaftsnummern die der DB, beim Import die der Datei.
 *
 * @param vollstaendig {@code true}, wenn die Quelle die Vereinsdaten aller ihrer Vereine und die Lieblingsbahnen
 *                     aller ihrer Mannschaften enthält: Was dann fehlt, ist in der Quelle leer, und „Aktualisieren“
 *                     entfernt es auch im Ziel. {@code false} bei Quellen ohne Vereinsdaten.
 * @param logosUebersprungen  Vereine, deren Logo in der Quelle steht, aber unlesbar oder ungültig ist: Es fehlt in
 *                            {@code logos}, ist in der Quelle aber nicht leer – das Logo im Ziel bleibt.
 * @param bahnenUebersprungen Mannschaften, deren Lieblingsbahnen in der Quelle stehen, aber unlesbar sind: Sie
 *                            fehlen in {@code mannschaftsBahnen}, die Lieblingsbahnen im Ziel bleiben.
 */
public record VereinsdatenBestand(List<VereinDatenRepository.Eintrag> daten,
		List<VereinDatenRepository.LogoEintrag> logos, List<MannschaftsBahnen> mannschaftsBahnen,
		boolean vollstaendig, Set<Integer> logosUebersprungen, Set<Integer> bahnenUebersprungen) {

	/** Quellen ohne Vereinsdaten (CSV, Calc, ältere JSON). */
	public static final VereinsdatenBestand LEER = new VereinsdatenBestand(List.of(), List.of(), List.of(), false);

	public VereinsdatenBestand {
		daten = List.copyOf(daten);
		logos = List.copyOf(logos);
		mannschaftsBahnen = List.copyOf(mannschaftsBahnen);
		logosUebersprungen = Set.copyOf(logosUebersprungen);
		bahnenUebersprungen = Set.copyOf(bahnenUebersprungen);
	}

	/** Bestand, in dem nichts übersprungen wurde. */
	public VereinsdatenBestand(List<VereinDatenRepository.Eintrag> daten,
			List<VereinDatenRepository.LogoEintrag> logos, List<MannschaftsBahnen> mannschaftsBahnen,
			boolean vollstaendig) {
		this(daten, logos, mannschaftsBahnen, vollstaendig, Set.of(), Set.of());
	}
}
