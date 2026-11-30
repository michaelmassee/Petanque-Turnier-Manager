/*
 * Erstellung 30.11.2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.formulex;

/**
 * Konfigurierte Spielpunkte, mit denen ein Freilos (BYE) in Formule X als Sieg gewertet wird
 * (Properties {@code Freispiel Punkte +} / {@code Freispiel Punkte -}).
 * <p>
 * Die Wertung ergibt sich wie bei einem gewonnenen Spiel aus Siegaufschlag, eigenen Punkten und Differenz,
 * siehe {@link FormuleX#getFreilosWertung(int, FreilosPunkte)}. {@code plus <= minus} ist zulässig: Das Freilos
 * zählt trotzdem als Sieg, die Differenz geht dann mit null oder negativ in die Wertung ein.
 *
 * @param plus  eigene Punkte des Freilos-Teams
 * @param minus kassierte Punkte des Freilos-Teams
 */
public record FreilosPunkte(int plus, int minus) {

	/** Standardwerte 13:0 – bei Siegaufschlag 100 ergibt das die klassischen 126 Wertungspunkte. */
	public static final FreilosPunkte STANDARD = new FreilosPunkte(13, 0);

	/**
	 * @return Wertungspunkte des Freilos ohne Siegaufschlag: {@code plus + (plus - minus)}
	 */
	int wertungOhneSiegaufschlag() {
		return plus + (plus - minus);
	}
}
