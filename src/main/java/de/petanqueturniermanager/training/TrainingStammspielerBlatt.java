/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Lesen und Schreiben des Blatts „Stammspieler“: Spalten Mannschaft | Name | Anwesend | Formation,
 * Kopfzeile in Zeile 1, Daten ab Zeile 2.
 */
final class TrainingStammspielerBlatt {

	static final int SPALTE_MANNSCHAFT = 0;
	static final int SPALTE_NAME = 1;
	static final int SPALTE_ANWESEND = 2;
	static final int SPALTE_FORMATION = 3;
	static final int ZEILE_KOPF = 0;
	static final int ERSTE_DATENZEILE = 1;
	/** Obergrenze der gelesenen Datenzeilen. */
	static final int MAX_DATENZEILEN = 2000;

	/** Markierung für „anwesend“ beim Zurückschreiben und einziger Wert der Auswahl. */
	static final String ANWESEND_MARKE = "x";

	static final DatengueltigkeitHelper.Meldungen MANNSCHAFT_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.mannschaft.eingabe.titel", "training.gueltigkeit.mannschaft.eingabe",
			"training.gueltigkeit.mannschaft.fehler.titel", "training.gueltigkeit.mannschaft.fehler",
			"training.spalte.mannschaft");
	static final DatengueltigkeitHelper.Meldungen ANWESEND_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.anwesend.eingabe.titel", "training.gueltigkeit.anwesend.eingabe",
			"training.gueltigkeit.anwesend.fehler.titel", "training.gueltigkeit.anwesend.fehler",
			"training.spalte.anwesend");

	private TrainingStammspielerBlatt() {
	}

	static Optional<XSpreadsheet> finde(XSpreadsheetDocument dokument) {
		return SheetMetadataHelper.findeSheet(dokument, SheetMetadataHelper.SCHLUESSEL_TRAINING_STAMMSPIELER);
	}

	static XSpreadsheet findeOderFehler(XSpreadsheetDocument dokument) throws GenerateException {
		return finde(dokument).orElseThrow(() -> new GenerateException(
				I18n.get("training.fehler.kein.stammspieler", SheetNamen.trainingStammspieler()), true));
	}

	static List<TrainingStammspieler> lese(XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		RangeData daten = RangeHelper.from(blatt, dokument, datenBereich(MAX_DATENZEILEN)).getDataFromRange();
		List<TrainingStammspieler> stammspieler = new ArrayList<>();
		for (RowData zeile : daten) {
			String name = text(zeile, SPALTE_NAME);
			if (!name.isEmpty()) {
				stammspieler.add(new TrainingStammspieler(text(zeile, SPALTE_MANNSCHAFT), name,
						!text(zeile, SPALTE_ANWESEND).isEmpty(), text(zeile, SPALTE_FORMATION)));
			}
		}
		return stammspieler;
	}

	/**
	 * Bricht ab, wenn ein Name mehrfach vorkommt; die Auslosung und das Einlesen könnten die Spieler
	 * sonst nicht unterscheiden. Liest die Namensspalte samt Leerzeilen, damit die Meldung die Zeile nennt.
	 */
	static void pruefeDoppelteNamen(XSpreadsheet blatt, XSpreadsheetDocument dokument) throws GenerateException {
		RangeData daten = RangeHelper.from(blatt, dokument, spalte(SPALTE_NAME)).getDataFromRange();
		List<String> namen = new ArrayList<>();
		for (RowData zeile : daten) {
			namen.add(text(zeile, 0));
		}
		Optional<TrainingNamenspruefung.Dublette> dublette = TrainingNamenspruefung.ersteDublette(namen);
		if (dublette.isPresent()) {
			throw new GenerateException(I18n.get("training.fehler.doppelter.name", dublette.get().name(),
					SheetNamen.trainingStammspieler(), ERSTE_DATENZEILE + dublette.get().index() + 1), true);
		}
	}

	static void schreibeKopf(ISheet sheet) throws GenerateException {
		RowData kopf = new RowData();
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		kopf.newString(I18n.get("training.spalte.name"));
		kopf.newString(I18n.get("training.spalte.anwesend"));
		kopf.newString(I18n.get("training.spalte.formation"));
		RangeData daten = new RangeData();
		daten.add(kopf);
		RangeHelper.from(sheet, RangePosition.from(SPALTE_MANNSCHAFT, ZEILE_KOPF, SPALTE_FORMATION, ZEILE_KOPF))
				.setDataInRange(daten).setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD)
						.setCellBackColor(TrainingFormat.KOPF_FARBE).setAllThinBorder());
	}

	/**
	 * Bedingte Formate und Zellschutz wie in der Meldeliste: doppelte Namen rot, alle Spalten editierbar. Muss nach
	 * jedem {@code clearRange} neu gesetzt werden, das die harten Attribute samt bedingter Formate löscht.
	 */
	static void formatiereSpalten(ISheet sheet) throws GenerateException {
		TrainingFormat.markiereDoppelteNamen(sheet, spalte(SPALTE_NAME));
		TrainingFormat.editierbar(sheet, spalte(SPALTE_NAME));
		for (int spalte : new int[] { SPALTE_MANNSCHAFT, SPALTE_ANWESEND, SPALTE_FORMATION }) {
			TrainingFormat.editierbarOhneFehlerregel(sheet, spalte(spalte));
		}
	}

	/**
	 * Auswahllisten für Mannschaft (Namen aus dem Blatt „Mannschaften“) und Anwesend („x“). Andere Werte lehnt Calc
	 * ab, leer bleibt erlaubt.
	 */
	static void setzeAuswahllisten(ISheet sheet) throws GenerateException {
		DatengueltigkeitHelper.setzeListeAusBereich(sheet, spalte(SPALTE_MANNSCHAFT),
				TrainingMannschaftenBlatt.namensBereichAlsFormel(), MANNSCHAFT_MELDUNGEN);
		DatengueltigkeitHelper.setzeTextListe(sheet, spalte(SPALTE_ANWESEND), List.of(ANWESEND_MARKE),
				ANWESEND_MELDUNGEN);
	}

	/** Ersetzt alle Datenzeilen, färbt sie abwechselnd und setzt Auswahllisten und Formate neu. */
	static void schreibeDaten(ISheet sheet, List<TrainingStammspieler> stammspieler) throws GenerateException {
		// clearRange löscht mit den harten Attributen auch Gültigkeitsprüfungen und bedingte Formate
		RangeHelper.from(sheet, datenBereich(MAX_DATENZEILEN)).clearRange();
		setzeAuswahllisten(sheet);
		formatiereSpalten(sheet);
		if (stammspieler.isEmpty()) {
			return;
		}
		RangeData daten = new RangeData();
		for (TrainingStammspieler spieler : stammspieler) {
			RowData zeile = daten.addNewRow();
			zeile.newString(spieler.mannschaft());
			zeile.newString(spieler.name());
			zeile.newString(spieler.anwesend() ? ANWESEND_MARKE : "");
			zeile.newString(spieler.formation());
		}
		RangePosition bereich = datenBereich(stammspieler.size());
		RangeHelper.from(sheet, bereich).setDataInRange(daten)
				.setRangeProperties(RangeProperties.from().setAllThinBorder());
		SheetHelper.faerbeZeilenAbwechselnd(sheet, bereich, TrainingFormat.ZEBRA_GERADE, TrainingFormat.ZEBRA_UNGERADE);
	}

	private static RangePosition spalte(int spalte) {
		return RangePosition.from(spalte, ERSTE_DATENZEILE, spalte, ERSTE_DATENZEILE + MAX_DATENZEILEN - 1);
	}

	private static RangePosition datenBereich(int anzahlZeilen) {
		return RangePosition.from(SPALTE_MANNSCHAFT, ERSTE_DATENZEILE, SPALTE_FORMATION,
				ERSTE_DATENZEILE + anzahlZeilen - 1);
	}

	private static String text(RowData zeile, int spalte) {
		if (spalte >= zeile.size()) {
			return "";
		}
		CellData zelle = zeile.get(spalte);
		String wert = zelle.getStringVal();
		return wert == null ? "" : wert.strip();
	}
}
