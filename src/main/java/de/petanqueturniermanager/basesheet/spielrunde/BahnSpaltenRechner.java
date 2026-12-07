/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import java.util.Iterator;
import java.util.List;
import java.util.stream.IntStream;

import de.petanqueturniermanager.algorithmen.common.BahnVerteiler;
import de.petanqueturniermanager.algorithmen.common.BahnVerteiler.BahnVergabe;
import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Berechnet die Werte der Bahn-/Nummernspalte einer Spielrunde, UNO-frei.
 * <ul>
 * <li>{@link SpielrundeSpielbahn#X}: laufende Paarungsnummer, je Durchgang ab 1.</li>
 * <li>{@link SpielrundeSpielbahn#L}: leer, der Anwender trägt die Bahnen selbst ein.</li>
 * <li>{@link SpielrundeSpielbahn#N}: Bahnen aus dem {@link BahnVorrat}, aufsteigend.</li>
 * <li>{@link SpielrundeSpielbahn#R}: dieselben Bahnen, zufällig verteilt.</li>
 * </ul>
 * Jeder Durchgang belegt die Bahnen neu aus dem Vorrat. Freilos-Zeilen bleiben leer und belegen keine Bahn.
 */
final class BahnSpaltenRechner {

	/**
	 * @param daten           eine Zeile je Paarung
	 * @param anzahlUeberlauf Partien ohne freie Bahn (bekommen Nummern hinter dem Vorrat)
	 */
	record BahnSpalte(RangeData daten, int anzahlUeberlauf) {

		/** @return größte eingetragene Nummer, 0 bei leerer Spalte */
		int groessteNummer() {
			return daten.stream().mapToInt(zeile -> zeile.get(0).getIntVal(0)).max().orElse(0);
		}
	}

	private BahnSpaltenRechner() {
		// Hilfsklasse
	}

	static BahnSpalte berechne(SpielrundeSpielbahn modus, int anzPaarungen, BahnBelegung belegung) {
		RangeData daten = new RangeData();
		int anzahlUeberlauf = 0;
		int index = 0;
		for (int groesse : belegung.durchgaengeFuer(anzPaarungen)) {
			int ende = index + groesse;
			int anzPartien = (int) IntStream.range(index, ende).filter(i -> !belegung.freilosIndizes().contains(i))
					.count();
			BahnVergabe vergabe = vergabe(modus, belegung.vorrat(), anzPartien);
			anzahlUeberlauf += vergabe.anzahlUeberlauf();
			Iterator<Integer> bahnen = vergabe.bahnen().iterator();
			for (; index < ende; index++) {
				RowData zeile = daten.addNewRow();
				if (modus == SpielrundeSpielbahn.L || belegung.freilosIndizes().contains(index)) {
					zeile.newEmpty();
				} else {
					zeile.newInt(bahnen.next());
				}
			}
		}
		return new BahnSpalte(daten, anzahlUeberlauf);
	}

	private static BahnVergabe vergabe(SpielrundeSpielbahn modus, BahnVorrat vorrat, int anzPartien) {
		return switch (modus) {
			case X -> BahnVerteiler.aufsteigend(BahnVorrat.OHNE, anzPartien);
			case L -> new BahnVergabe(List.of(), 0);
			case N -> BahnVerteiler.aufsteigend(vorrat, anzPartien);
			case R -> BahnVerteiler.zufaellig(vorrat, anzPartien);
		};
	}
}
