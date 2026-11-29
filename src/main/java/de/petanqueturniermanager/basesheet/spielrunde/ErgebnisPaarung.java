/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;

import de.petanqueturniermanager.helper.sheet.rangedata.CellData;

/**
 * Eine gespielte Paarung, deren Ergebnis vor der nächsten Runde bzw. Phase vorliegen muss.
 *
 * @param blatt       Name des Blatts, auf dem die Paarung steht
 * @param bezeichnung Ort der Paarung im Blatt (z. B. „Bahn 3“, „Spiel HR-4“), leer wenn unbekannt
 * @param teamA       Anzeige von Team A
 * @param teamB       Anzeige von Team B
 * @param ergebnisA   Ergebniszelle von Team A
 * @param ergebnisB   Ergebniszelle von Team B
 */
public record ErgebnisPaarung(String blatt, String bezeichnung, String teamA, String teamB, CellData ergebnisA,
		CellData ergebnisB) {

	public ErgebnisPaarung {
		checkNotNull(blatt);
		checkNotNull(bezeichnung);
		checkNotNull(teamA);
		checkNotNull(teamB);
		checkNotNull(ergebnisA);
		checkNotNull(ergebnisB);
	}
}
