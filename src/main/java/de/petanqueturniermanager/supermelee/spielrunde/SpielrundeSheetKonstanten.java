package de.petanqueturniermanager.supermelee.spielrunde;

import java.util.List;

import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisBlattLayout;
import de.petanqueturniermanager.helper.i18n.SheetNamen;

/** Gemeinsame Konstanten für Supermelee-Spielrunden-Sheets. */
public interface SpielrundeSheetKonstanten {

	/**
	 * Gibt den lokalisierten Tabellennamen für eine Supermelee-Spielrunde zurück.
	 *
	 * @param spieltagNr Spieltagnummer
	 * @param rundeNr    Rundennummer
	 * @return lokalisierter Tabellenname
	 */
	static String sheetName(int spieltagNr, int rundeNr) {
		return SheetNamen.supermeleeSpielrunde(spieltagNr, rundeNr);
	}

	int ERSTE_DATEN_ZEILE = 2;
	int ERSTE_HEADER_ZEILE = ERSTE_DATEN_ZEILE - 2;
	int ZWEITE_HEADER_ZEILE = ERSTE_HEADER_ZEILE + 1;

	int NUMMER_SPALTE_RUNDESPIELPLAN = 0; // spalte A
	/**
	 * Anwurf „A“/„B“ je Begegnung ({@code AnwurfSpalte}). Gehört seit 5.40.56 fest zum Layout, bei ausgeschaltetem
	 * „Anwurf auslosen“ leer und ausgeblendet; ältere Blätter stellt {@code AnwurfSpalteEinfuegen} um.
	 */
	int ANWURF_SPALTE = NUMMER_SPALTE_RUNDESPIELPLAN + 1; // spalte B
	int ERSTE_SPALTE_RUNDESPIELPLAN = ANWURF_SPALTE + 1; // spalte C
	int ERSTE_SPALTE_ERGEBNISSE = ERSTE_SPALTE_RUNDESPIELPLAN + 6;
	int EINGABE_VALIDIERUNG_SPALTE = ERSTE_SPALTE_ERGEBNISSE + 2;
	int ERSTE_SPIELERNR_SPALTE = ERSTE_SPALTE_RUNDESPIELPLAN + 10; // spalte M + 5 Spalten
	int PAARUNG_CNTR_SPALTE = ERSTE_SPIELERNR_SPALTE - 1;
	int ERSTE_SPALTE_VERTIKALE_ERGEBNISSE = ERSTE_SPIELERNR_SPALTE + 7;
	int SPALTE_VERTIKALE_ERGEBNISSE_PLUS = ERSTE_SPALTE_VERTIKALE_ERGEBNISSE + 1;
	int SPALTE_VERTIKALE_ERGEBNISSE_MINUS = ERSTE_SPALTE_VERTIKALE_ERGEBNISSE + 2;
	int SPALTE_VERTIKALE_ERGEBNISSE_AB = ERSTE_SPALTE_VERTIKALE_ERGEBNISSE + 3;
	int SPALTE_VERTIKALE_ERGEBNISSE_BA_NR = ERSTE_SPALTE_VERTIKALE_ERGEBNISSE + 4;

	int LETZTE_SPALTE = ERSTE_SPIELERNR_SPALTE + 5;

	/** Lage der Paarungen (Spielernamen je Team) und Ergebnisse für die Prüfung vor der nächsten Runde. */
	ErgebnisBlattLayout ERGEBNIS_LAYOUT = new ErgebnisBlattLayout(ERSTE_DATEN_ZEILE, NUMMER_SPALTE_RUNDESPIELPLAN,
			ErgebnisBlattLayout.KEY_NR,
			List.of(ERSTE_SPALTE_RUNDESPIELPLAN, ERSTE_SPALTE_RUNDESPIELPLAN + 1, ERSTE_SPALTE_RUNDESPIELPLAN + 2),
			List.of(ERSTE_SPALTE_RUNDESPIELPLAN + 3, ERSTE_SPALTE_RUNDESPIELPLAN + 4, ERSTE_SPALTE_RUNDESPIELPLAN + 5),
			ERSTE_SPALTE_ERGEBNISSE, ERSTE_SPALTE_ERGEBNISSE + 1);
}
