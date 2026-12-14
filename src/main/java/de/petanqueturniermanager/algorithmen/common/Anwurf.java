/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import de.petanqueturniermanager.helper.random.RandomSource;

/**
 * Welches Team einer Begegnung die erste Aufnahme hat: Es wirft die Sau aus und spielt die erste Kugel. Mit der
 * Einstellung „Anwurf auslosen“ würfelt PTM das beim Erzeugen einer Spielrunde je Teambegegnung aus, statt dass an
 * der Bahn eine Münze geworfen wird. Ein Freilos hat keinen Anwurf.
 * <p>
 * Die Kennung ({@link #name()}) ist in Plugin und PTM-Online gleich und bezieht sich auf die Seiten „A“ und „B“ der
 * Spielrunde.
 */
public enum Anwurf {

	/** Team A hat die erste Aufnahme. */
	A,

	/** Team B hat die erste Aufnahme. */
	B;

	/** Würfelt den Anwurf einer Begegnung aus, beide Seiten gleich wahrscheinlich ({@link RandomSource}). */
	public static Anwurf wuerfle() {
		return RandomSource.nextInt(2) == 0 ? A : B;
	}
}
