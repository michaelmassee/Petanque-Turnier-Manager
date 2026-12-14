/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

import static de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE;
import static de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheetKonstanten.ERSTE_SPALTE_VERTIKALE_ERGEBNISSE;

import de.petanqueturniermanager.helper.position.Position;

/**
 * Formeln der vertikalen Ergebnisspalten einer Supermêlée-Spielrunde: je Spieler eine Zeile mit den Plus- bzw.
 * Minuspunkten seiner Begegnung. Die Spalten stehen als {@code COLUMN($X$1)}-Bezug in der Formel statt als feste Zahl –
 * so zieht Calc sie beim Einfügen einer Spalte mit (z.&nbsp;B. der Anwurf-Spalte).
 */
public final class VertikaleErgebnisFormeln {

	private static final String PUNKTE_FORMEL = "IF(INDIRECT(ADDRESS(ROW();%s;4;1))>0;"
			+ "INDIRECT(ADDRESS(((ROW( )+3)/6)+2;IF(ISODD(ROUNDDOWN((ROW())/3)+2);%s;%s);4;1));\"\")";

	private VertikaleErgebnisFormeln() {
	}

	/** Pluspunkte: Ergebnis der eigenen Seite (A-Spieler: Ergebnis A, B-Spieler: Ergebnis B). */
	public static String pluspunkte() {
		return punkte(ERSTE_SPALTE_ERGEBNISSE, ERSTE_SPALTE_ERGEBNISSE + 1);
	}

	/** Minuspunkte: Ergebnis der Gegenseite. */
	public static String minuspunkte() {
		return punkte(ERSTE_SPALTE_ERGEBNISSE + 1, ERSTE_SPALTE_ERGEBNISSE);
	}

	private static String punkte(int ergebnisSpalteTeamA, int ergebnisSpalteTeamB) {
		return String.format(PUNKTE_FORMEL, spalte(ERSTE_SPALTE_VERTIKALE_ERGEBNISSE),
				spalte(ergebnisSpalteTeamA), spalte(ergebnisSpalteTeamB));
	}

	/** 1-basierte Spaltennummer als Bezug, z.&nbsp;B. {@code COLUMN($T$1)}. */
	private static String spalte(int spalte) {
		return "COLUMN(" + Position.from(spalte, 0).getAddressWith$() + ")";
	}
}
