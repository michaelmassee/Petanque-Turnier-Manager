/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.ERSTE_DATEN_ZEILE;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.LETZTE_SPALTE;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.MAX_ANZ_ANMELDUNGEN;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.SPALTE_EINGECHECKT;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.SPALTE_NACHNAME;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.SPALTE_NR;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.SPALTE_UEBERNOMMEN;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.SPALTE_VORNAME;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.STATUS_ZEILE;
import static de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten.ZAEHLER_ZEILE;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;

/**
 * Die beiden Zeilen über den Spaltenüberschriften der Mêlée-Anmeldung, analog zur Infozeile der Meldeliste:
 * <ul>
 * <li>{@link MeleeAnmeldungKonstanten#STATUS_ZEILE}: Turniersystem und gewählte Mêlée-Team-Bildung
 * ({@link MeleeTeamWahl}) – fester Text, neu geschrieben beim Blattaufbau und nach „Mêlée-Teams ändern“.</li>
 * <li>{@link MeleeAnmeldungKonstanten#ZAEHLER_ZEILE}: Angemeldet, Eingecheckt, Übernommen und Offen – eine Formel,
 * die bei jeder Eingabe mitrechnet. Gezählt werden nur Zeilen mit Vor- oder Nachnamen, wie beim Einlesen
 * ({@link MeleeAnmeldungZeile#hatNamen()}); Eingecheckt und Übernommen gelten bei jedem nicht leeren Inhalt
 * ({@link MeleeAnmeldungLeser}). Offen ist, was die nächste Übernahme verarbeitet: eingecheckt, nicht übernommen.</li>
 * </ul>
 * Beide Zeilen sind über alle Spalten verbunden.
 */
public final class MeleeAnmeldungStatusZeilen {

	private static final String STATUS_SCHRIFTFARBE = "00599d";
	private static final String ZAEHLER_TRENNER = "  ·  ";

	private MeleeAnmeldungStatusZeilen() {
	}

	/**
	 * Schreibt Status- und Zählerzeile. Entsperrt das Blatt dafür bei Bedarf – die Zeilen liegen außerhalb des
	 * editierbaren Bereichs.
	 */
	public static void schreibe(SheetHelper sheetHelper, XSpreadsheet xSheet, TurnierSystem turnierSystem,
			MeleeTeamWahl wahl) {
		BlattschutzManager.get().schreibeEntsperrt(xSheet, () -> {
			sheetHelper.setStringValueInCell(StringCellValue
					.from(xSheet, Position.from(SPALTE_NR, STATUS_ZEILE), statusText(turnierSystem, wahl))
					.setEndPosMergeSpalte(LETZTE_SPALTE).setCharWeight(FontWeight.BOLD)
					.setCharColor(STATUS_SCHRIFTFARBE).setHoriJustify(CellHoriJustify.LEFT)
					.setVertJustify(CellVertJustify2.CENTER).setShrinkToFit(true));
			sheetHelper.setFormulaInCell(StringCellValue
					.from(xSheet, Position.from(SPALTE_NR, ZAEHLER_ZEILE), zaehlerFormel())
					.setEndPosMergeSpalte(LETZTE_SPALTE).setHoriJustify(CellHoriJustify.LEFT)
					.setVertJustify(CellVertJustify2.CENTER).setShrinkToFit(true));
		});
	}

	/** UNO-frei: Text der Statuszeile. */
	static String statusText(TurnierSystem turnierSystem, MeleeTeamWahl wahl) {
		return I18n.get("melee.anmeldung.status.text", turnierSystem.getBezeichnung(), wahl.getBezeichnung());
	}

	/**
	 * UNO-frei: Formel der Zählerzeile, z.&nbsp;B. {@code ="Angemeldet "&SUMPRODUCT(…)&"  ·  Eingecheckt "&…}. Die
	 * Beschriftungen werden übersetzt eingesetzt; ODF-Funktionsnamen sind sprachunabhängig.
	 */
	static String zaehlerFormel() {
		String hatNamen = "((LEN(TRIM(" + bereich(SPALTE_VORNAME) + "))+LEN(TRIM(" + bereich(SPALTE_NACHNAME)
				+ ")))>0)";
		String eingecheckt = gesetzt(SPALTE_EINGECHECKT);
		String uebernommen = gesetzt(SPALTE_UEBERNOMMEN);
		String nichtUebernommen = "(LEN(TRIM(" + bereich(SPALTE_UEBERNOMMEN) + "))=0)";
		return "=" + zaehler("melee.anmeldung.zaehler.angemeldet", hatNamen, "") + "&\"" + ZAEHLER_TRENNER + "\"&"
				+ zaehler("melee.anmeldung.zaehler.eingecheckt", hatNamen, eingecheckt) + "&\"" + ZAEHLER_TRENNER
				+ "\"&" + zaehler("melee.anmeldung.zaehler.uebernommen", hatNamen, uebernommen) + "&\""
				+ ZAEHLER_TRENNER + "\"&"
				+ zaehler("melee.anmeldung.zaehler.offen", hatNamen, eingecheckt + "*" + nichtUebernommen);
	}

	private static String zaehler(String i18nKey, String hatNamen, String bedingung) {
		String produkt = bedingung.isEmpty() ? hatNamen + "*1" : hatNamen + "*" + bedingung;
		return "\"" + alsFormelText(I18n.get(i18nKey)) + " \"&SUMPRODUCT(" + produkt + ")";
	}

	private static String gesetzt(int spalte) {
		return "(LEN(TRIM(" + bereich(spalte) + "))>0)";
	}

	private static String bereich(int spalte) {
		return RangePosition.from(spalte, ERSTE_DATEN_ZEILE, spalte, ERSTE_DATEN_ZEILE + MAX_ANZ_ANMELDUNGEN - 1)
				.getAddressWith$();
	}

	/** Doppelte Anführungszeichen maskieren, damit eine Übersetzung den Formel-String nicht beendet. */
	private static String alsFormelText(String text) {
		return text.replace("\"", "\"\"");
	}
}
