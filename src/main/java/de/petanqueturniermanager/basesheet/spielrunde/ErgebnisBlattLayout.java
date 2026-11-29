/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.apache.commons.lang3.StringUtils;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Beschreibt, wo auf einem Spielrunden- bzw. Spielplanblatt die Paarungen und ihre Ergebnisse stehen.
 * <p>
 * Eine Zeile zählt nur als Paarung, wenn beide Teams belegt sind. Leere Zeilen, Überschriften und
 * Freilos-Zeilen (eine Teamseite leer) werden übersprungen – auch mitten im Datenbereich, damit
 * Gruppen-Überschriften oder Leerzeilen zwischen Blöcken die Prüfung nicht vorzeitig beenden.
 *
 * @param ersteDatenZeile   erste Zeile mit Paarungen
 * @param bezeichnungSpalte Spalte mit Bahn bzw. Spielnummer, {@link #KEINE_SPALTE} wenn nicht vorhanden
 * @param bezeichnungKey    I18n-Schlüssel des Präfixes vor dem Wert der Bezeichnung (z. B. „Nr.“), leer
 *                          für den reinen Zellwert
 * @param teamASpalten      Spalten, deren Inhalte zusammen Team A anzeigen (z. B. Spielernamen)
 * @param teamBSpalten      Spalten, deren Inhalte zusammen Team B anzeigen
 * @param ergebnisASpalte   Ergebnisspalte von Team A
 * @param ergebnisBSpalte   Ergebnisspalte von Team B
 */
public record ErgebnisBlattLayout(int ersteDatenZeile, int bezeichnungSpalte, String bezeichnungKey,
		List<Integer> teamASpalten, List<Integer> teamBSpalten, int ergebnisASpalte, int ergebnisBSpalte) {

	public static final int KEINE_SPALTE = -1;

	public static final String KEY_NR = "ergebnis.pruefung.nr";
	public static final String KEY_SPIEL = "ergebnis.pruefung.spiel";
	public static final String OHNE_PRAEFIX = "";

	private static final String TEAM_TRENNER = " / ";
	private static final CellData LEERE_ZELLE = new CellData("");

	public ErgebnisBlattLayout {
		checkArgument(ersteDatenZeile >= 0);
		checkNotNull(bezeichnungKey);
		checkArgument(!teamASpalten.isEmpty() && !teamBSpalten.isEmpty());
		teamASpalten = List.copyOf(teamASpalten);
		teamBSpalten = List.copyOf(teamBSpalten);
	}

	/**
	 * Layout mit je einer Spalte pro Team.
	 */
	public static ErgebnisBlattLayout einspaltig(int ersteDatenZeile, int bezeichnungSpalte, String bezeichnungKey,
			int teamASpalte, int teamBSpalte, int ergebnisASpalte, int ergebnisBSpalte) {
		return new ErgebnisBlattLayout(ersteDatenZeile, bezeichnungSpalte, bezeichnungKey, List.of(teamASpalte),
				List.of(teamBSpalte), ergebnisASpalte, ergebnisBSpalte);
	}

	/**
	 * Zu lesender Bereich, vom Beginn des Datenbereichs bis {@code letzteZeile}.
	 */
	public RangePosition leseBereich(int letzteZeile) {
		checkArgument(letzteZeile >= ersteDatenZeile);
		return RangePosition.from(ersteSpalte(), ersteDatenZeile, letzteSpalte(), letzteZeile);
	}

	/**
	 * Wandelt die über {@link #leseBereich(int)} gelesenen Zeilen in Paarungen um.
	 *
	 * @param blatt  Blattname für die Meldung
	 * @param daten  Zeilen ab {@link #ersteDatenZeile()}, erste Spalte = {@link #ersteSpalte()}
	 */
	public List<ErgebnisPaarung> paarungen(String blatt, RangeData daten) {
		checkNotNull(blatt);
		checkNotNull(daten);
		List<ErgebnisPaarung> paarungen = new ArrayList<>();
		for (RowData zeile : daten) {
			String teamA = teamAnzeige(zeile, teamASpalten);
			String teamB = teamAnzeige(zeile, teamBSpalten);
			if (teamA.isEmpty() || teamB.isEmpty()) {
				continue; // Leerzeile, Überschrift oder Freilos
			}
			paarungen.add(new ErgebnisPaarung(blatt, bezeichnung(zeile), teamA, teamB, zelle(zeile, ergebnisASpalte),
					zelle(zeile, ergebnisBSpalte)));
		}
		return paarungen;
	}

	int ersteSpalte() {
		return alleSpalten().min().orElseThrow();
	}

	int letzteSpalte() {
		return alleSpalten().max().orElseThrow();
	}

	private IntStream alleSpalten() {
		IntStream teams = IntStream.concat(teamASpalten.stream().mapToInt(Integer::intValue),
				teamBSpalten.stream().mapToInt(Integer::intValue));
		IntStream feste = bezeichnungSpalte == KEINE_SPALTE ? IntStream.of(ergebnisASpalte, ergebnisBSpalte)
				: IntStream.of(bezeichnungSpalte, ergebnisASpalte, ergebnisBSpalte);
		return IntStream.concat(teams, feste);
	}

	private String bezeichnung(RowData zeile) {
		if (bezeichnungSpalte == KEINE_SPALTE) {
			return "";
		}
		String wert = text(zelle(zeile, bezeichnungSpalte));
		if (wert.isEmpty() || bezeichnungKey.isEmpty()) {
			return wert;
		}
		return I18n.get(bezeichnungKey) + " " + wert;
	}

	private String teamAnzeige(RowData zeile, List<Integer> spalten) {
		List<String> teile = new ArrayList<>();
		for (int spalte : spalten) {
			String wert = text(zelle(zeile, spalte));
			if (!wert.isEmpty()) {
				teile.add(wert);
			}
		}
		return String.join(TEAM_TRENNER, teile);
	}

	private CellData zelle(RowData zeile, int spalte) {
		int index = spalte - ersteSpalte();
		return index < zeile.size() ? zeile.get(index) : LEERE_ZELLE;
	}

	private static String text(CellData zelle) {
		return StringUtils.trimToEmpty(zelle.getStringVal());
	}
}
