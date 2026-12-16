/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Ein Trainingsspiel. Ohne Gegner hat die Formation spielfrei.
 *
 * @param nr      laufende Spielnummer ab 1
 * @param a       erste Formation
 * @param gegner  zweite Formation; {@code null} bei spielfrei
 */
public record TrainingSpiel(int nr, TrainingFormation a, @Nullable TrainingFormation gegner) {

	public Optional<TrainingFormation> b() {
		return Optional.ofNullable(gegner);
	}

	public boolean istSpielfrei() {
		return gegner == null;
	}

	public boolean istDoubletteGegenTriplette() {
		return gegner != null && a.istTriplette() != gegner.istTriplette();
	}

	public boolean istInnerhalbEinerMannschaft() {
		return gegner != null && !a.gast() && !gegner.gast()
				&& a.mannschaftSchluessel().equals(gegner.mannschaftSchluessel());
	}
}
