/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import java.util.Arrays;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Wie Mêlée-Teams gebildet werden (E-53): Meldeliste-Formation und {@link MeleeAnmeldungModus} gemeinsam, mit
 * denselben vier Werten wie in PTM-Online. Die Modi ohne Freilos brauchen drei Spielerspalten und daher eine
 * Triplette-Meldeliste ({@link MeleeAnmeldungModus#passtZu}).
 */
public enum MeleeTeamWahl {

	DOUBLETTE(Formation.DOUBLETTE, MeleeAnmeldungModus.EINFACH, "melee.team.wahl.doublette"),
	TRIPLETTE(Formation.TRIPLETTE, MeleeAnmeldungModus.EINFACH, "melee.team.wahl.triplette"),
	OHNE_FREILOS_DOUBLETTEN(Formation.TRIPLETTE, MeleeAnmeldungModus.DOUBLETTE_OHNE_FREILOS,
			"melee.team.wahl.ohne.freilos.doubletten"),
	OHNE_FREILOS_TRIPLETTES(Formation.TRIPLETTE, MeleeAnmeldungModus.TRIPLETTE_OHNE_FREILOS,
			"melee.team.wahl.ohne.freilos.triplettes");

	private final Formation formation;
	private final MeleeAnmeldungModus modus;
	private final String i18nKey;

	MeleeTeamWahl(Formation formation, MeleeAnmeldungModus modus, String i18nKey) {
		this.formation = formation;
		this.modus = modus;
		this.i18nKey = i18nKey;
	}

	public Formation formation() {
		return formation;
	}

	public MeleeAnmeldungModus modus() {
		return modus;
	}

	public String getBezeichnung() {
		return I18n.get(i18nKey);
	}

	/**
	 * Wahl zu Formation und Modus eines Dokuments. Ein Modus ohne Freilos bei Doublette-Meldeliste (nicht übernehmbar)
	 * zählt als feste Doublette.
	 */
	public static MeleeTeamWahl aus(Formation formation, MeleeAnmeldungModus modus) {
		return Arrays.stream(values()).filter(wahl -> wahl.formation == formation && wahl.modus == modus).findFirst()
				.orElse(formation == Formation.TRIPLETTE ? TRIPLETTE : DOUBLETTE);
	}
}
