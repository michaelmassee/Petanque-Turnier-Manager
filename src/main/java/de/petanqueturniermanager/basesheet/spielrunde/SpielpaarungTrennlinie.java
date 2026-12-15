/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkArgument;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;

/**
 * Einheitliche senkrechte Linien der Spalten links der Spielpaarungen einer Spielrunde (Bahn/Nr und Anwurf bzw.
 * Gruppe und Nr): dünne Linien zwischen diesen Spalten, eine dicke Linie direkt vor Team A.
 * <p>
 * Die dicke Linie steht rechts der letzten Spalte vor Team A und zusätzlich links an Team A. Calc zeichnet an einer
 * Spaltengrenze die stärkere der beiden angrenzenden Linien und überspringt ausgeblendete Spalten – die Linie bleibt
 * so auch bei ausgeblendeter Anwurf-Spalte (ohne „Anwurf auslosen“) direkt vor Team A.
 * <p>
 * Muss nach allen Rahmen-Formatierungen der betroffenen Spalten aufgerufen werden; es werden nur die senkrechten
 * Linien geändert, alle übrigen Rahmenlinien bleiben erhalten.
 */
public final class SpielpaarungTrennlinie {

	private SpielpaarungTrennlinie() {
	}

	/**
	 * @param ersteSpalte erste Spalte links der Spielpaarungen (Bahn/Nr bzw. Gruppe)
	 * @param teamASpalte Spalte Team A; muss rechts von {@code ersteSpalte} liegen
	 * @param ersteZeile erste Zeile (Kopf), ab der die Linien gesetzt werden
	 * @param letzteZeile letzte Datenzeile (inklusive)
	 */
	public static void setzen(SheetHelper sheetHelper, XSpreadsheet sheet, int ersteSpalte, int teamASpalte,
			int ersteZeile, int letzteZeile) {
		checkArgument(teamASpalte > ersteSpalte);
		int letzteSpalteVorTeamA = teamASpalte - 1;
		for (int spalte = ersteSpalte; spalte < letzteSpalteVorTeamA; spalte++) {
			sheetHelper.setPropertyInRange(sheet, spaltenBereich(spalte, ersteZeile, letzteZeile), TABLE_BORDER2,
					BorderFactory.from().thinLn().forRight().toBorder());
		}
		sheetHelper.setPropertyInRange(sheet, spaltenBereich(letzteSpalteVorTeamA, ersteZeile, letzteZeile),
				TABLE_BORDER2, BorderFactory.from().boldLn().forRight().toBorder());
		sheetHelper.setPropertyInRange(sheet, spaltenBereich(teamASpalte, ersteZeile, letzteZeile), TABLE_BORDER2,
				BorderFactory.from().boldLn().forLeft().toBorder());
	}

	private static RangePosition spaltenBereich(int spalte, int ersteZeile, int letzteZeile) {
		return RangePosition.from(spalte, ersteZeile, spalte, letzteZeile);
	}
}
