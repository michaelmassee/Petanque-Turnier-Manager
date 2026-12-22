/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import java.util.List;
import java.util.function.BiPredicate;

import de.petanqueturniermanager.algorithmen.common.WiederholungsarmePaarung.GegnerWahl;

/**
 * Bildet aus beliebig vielen Teilnehmern möglichst viele erwünschte Paare; wer keines abbekommt, bleibt übrig. Exakt über
 * {@link WiederholungsarmePaarung}: Ein nicht erwünschtes Paar zählt dort als zu vermeidende „Wiederholung“.
 */
public final class MaximalePaarung {

	private MaximalePaarung() {
	}

	/**
	 * @param anzahl     Anzahl Teilnehmer, als Index 0..anzahl-1; vorn stehende werden unter gleich guten bevorzugt
	 * @param erwuenscht ob zwei Teilnehmer ein Paar bilden dürfen, symmetrisch
	 * @return die größtmögliche Zahl erwünschter Paare, je Paar zwei Indizes
	 */
	public static List<int[]> paare(int anzahl, BiPredicate<Integer, Integer> erwuenscht) {
		// Bei ungerader Zahl ein Platzhalter, der mit niemandem ein erwünschtes Paar bildet
		int gerade = anzahl + anzahl % 2;
		return WiederholungsarmePaarung
				.paare(gerade, (a, b) -> a >= anzahl || b >= anzahl || !erwuenscht.test(a, b),
						GegnerWahl.NAECHSTER_IN_RANGLISTE)
				.stream().filter(paar -> !paar.wiederholung()).map(paar -> new int[] { paar.a(), paar.b() }).toList();
	}
}
