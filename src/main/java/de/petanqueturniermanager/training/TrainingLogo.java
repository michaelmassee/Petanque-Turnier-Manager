/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.Optional;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.spielerdb.MeinVereinVorgaben;
import de.petanqueturniermanager.spielerdb.VereinLogo;

/**
 * Logo von „Mein Verein“ für die Druckkopfzeile der Blätter „Teilnehmer“ und „Training Auslosung“; ohne Logo
 * bleibt die Kopfzeile wie bisher.
 */
public final class TrainingLogo {

	private TrainingLogo() {
	}

	public static Optional<byte[]> vonMeinVerein() {
		return MeinVereinVorgaben.logo(GlobalProperties.get().getMeinVerein()).map(VereinLogo::daten);
	}
}
