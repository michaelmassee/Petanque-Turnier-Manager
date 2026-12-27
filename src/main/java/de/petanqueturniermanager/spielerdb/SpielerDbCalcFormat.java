/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;

/**
 * Blattnamen und Kopfzeilen der Spieler-DB als Calc-Dokument, symmetrisch verwendet von {@code SpielerDbCalcExporter}
 * und {@code SpielerDbCalcImportReader}. Die Namen gehören zum Dateiformat und werden daher nicht übersetzt.
 */
public final class SpielerDbCalcFormat {

	/**
	 * Blatt mit fester Kopfzeile.
	 *
	 * @param name   Name des Blatts
	 * @param spalten Überschriften ab Spalte A
	 */
	public record Blatt(String name, List<String> spalten) {

		public Blatt {
			spalten = List.copyOf(spalten);
		}

		/** Index der Spalte mit dieser Überschrift. */
		public int spalte(String ueberschrift) {
			int index = spalten.indexOf(ueberschrift);
			if (index < 0) {
				throw new IllegalArgumentException("Blatt " + name + " hat keine Spalte " + ueberschrift);
			}
			return index;
		}
	}

	public static final Blatt SPIELER = new Blatt("Spieler",
			List.of("nr", "vorname", "nachname", "vereinNr", "vereinName", "lizenznr"));

	/** {@link #SPIELER} mit der Mannschaft jedes Spielers; nur, wenn auch die Mannschaften im Dokument stehen. */
	public static final Blatt SPIELER_MIT_MANNSCHAFT = new Blatt(SPIELER.name(),
			List.of("nr", "vorname", "nachname", "vereinNr", "vereinName", "lizenznr", "mannschaftNr",
					"mannschaftName"));

	public static final Blatt VEREINE = new Blatt("Vereine", List.of("nr", "name"));

	public static final Blatt MANNSCHAFTEN = new Blatt("Mannschaften",
			List.of("nr", "name", "vereinNr", "vereinName", "lieblingsbahnen"));

	/** Vereinsdaten ohne Logo: Bilddaten passen nicht in eine Zelle. */
	public static final Blatt VEREINSDATEN = new Blatt("Vereinsdaten",
			List.of("vereinNr", "vereinName", "kuerzel", "farbe", "ansprechpartner", "email", "telefon", "webseite",
					"strasse", "plz", "ort", "anzahlBahnen", "gesperrteBahnen"));

	public static final Blatt LABELS = new Blatt("Labels", List.of("nr", "name"));

	public static final Blatt SPIELER_LABELS = new Blatt("SpielerLabels", List.of("spielerNr", "labelNr"));

	private SpielerDbCalcFormat() {
	}
}
