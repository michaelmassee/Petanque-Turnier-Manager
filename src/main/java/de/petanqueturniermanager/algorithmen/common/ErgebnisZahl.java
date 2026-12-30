/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import java.util.Arrays;

import com.google.common.math.DoubleMath;

/**
 * Gültigkeit eingetragener Ergebniszahlen (Siege, Spielpunkte): leer – noch kein Ergebnis – oder eine ganze Zahl ab 0.
 * Text, negative Zahlen und Kommazahlen bleiben im Blatt rot stehen und dürfen nirgends gewertet werden. Rangliste und
 * Direktvergleich nutzen dieselbe Prüfung, damit sie sich nicht widersprechen.
 */
public final class ErgebnisZahl {

	private ErgebnisZahl() {
	}

	/** @param zellwerte Werte, wie Calc sie liefert: {@code Number}, {@code String} oder {@code null} */
	public static boolean sindGueltig(Object... zellwerte) {
		return Arrays.stream(zellwerte).allMatch(ErgebnisZahl::istGueltig);
	}

	/** Ob keiner der Werte über dem Höchstwert liegt; leer und Text zählen als 0. */
	public static boolean sindHoechstens(int hoechstwert, Object... zellwerte) {
		return Arrays.stream(zellwerte).mapToInt(ErgebnisZahl::alsZahl).allMatch(zahl -> zahl <= hoechstwert);
	}

	private static boolean istGueltig(Object zellwert) {
		if (zellwert instanceof Number zahl) {
			return zahl.doubleValue() >= 0 && DoubleMath.isMathematicalInteger(zahl.doubleValue());
		}
		return zellwert == null || "".equals(zellwert);
	}

	/** Zahlenwert der Zelle; leer und Text ergeben 0. */
	public static int alsZahl(Object zellwert) {
		return zellwert instanceof Number zahl ? zahl.intValue() : 0;
	}
}
