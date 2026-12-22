/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static java.util.Objects.requireNonNull;

/**
 * Verweis auf eine feste Formation einer Mannschaft oder – ohne Formationsnummer – auf irgendeine Formation dieser
 * Mannschaft.
 *
 * @param mannschaft Anzeigename der Mannschaft (bei Gästen die Bezeichnung der Gäste)
 * @param gast       {@code true}, wenn die Gäste gemeint sind
 * @param formation  Eintrag der Spalte „Formation“; leer für irgendeine Formation der Mannschaft
 */
public record TrainingFormationsBezug(String mannschaft, boolean gast, String formation) {

	public TrainingFormationsBezug {
		requireNonNull(mannschaft);
		requireNonNull(formation);
	}

	/** Ob eine bestimmte Formation gemeint ist und nicht nur die Mannschaft. */
	public boolean istBestimmteFormation() {
		return !formation.isBlank();
	}

	/** Eindeutiger, von der Sprache der Oberfläche unabhängiger Schlüssel. */
	public String schluessel() {
		return (gast ? "G|" : "M|" + TrainingTeilnehmer.normalisiere(mannschaft)) + "|"
				+ TrainingTeilnehmer.normalisiere(formation);
	}

	boolean passtAuf(TrainingFormation kandidat) {
		return gast == kandidat.gast() && mannschaftSchluessel().equals(kandidat.mannschaftSchluessel())
				&& (!istBestimmteFormation()
						|| TrainingTeilnehmer.normalisiere(formation).equals(kandidat.formationSchluessel()));
	}

	/** Ob der Spieler diese Formation eingetragen hat. */
	boolean enthaelt(TrainingTeilnehmer spieler) {
		return gast == spieler.gast() && mannschaftSchluessel().equals(spieler.mannschaftSchluessel())
				&& TrainingTeilnehmer.normalisiere(formation).equals(spieler.formationSchluessel());
	}

	private String mannschaftSchluessel() {
		return gast ? "" : TrainingTeilnehmer.normalisiere(mannschaft);
	}
}
