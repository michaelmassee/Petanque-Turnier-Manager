/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.commons.lang3.math.NumberUtils;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.pagestyle.PageStyleDef;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.training.konfiguration.TrainingPropertiesSpalte;

/**
 * Lesen und Schreiben des Blatts „Teilnehmer“, aufgebaut wie eine Meldeliste: Kopf in Zeile 1–2, Daten ab Zeile 3;
 * der Titel (Verein, Datum der Vorbereitung) steht in der Kopfzeile der Seitenvorlage. Spalten Mannschaft | Vorname |
 * Nachname | Anwesend | Formation | Spieler-Nr; die Spieler-Nr aus der Spieler-DB ist ausgeblendet. Nur Anwesend und Formation
 * sind editierbar, das Blatt ist ohne Passwort geschützt ({@link TrainingBlattschutz}). Kopf und Zeilenfarben folgen
 * den Meldelisten-Farben der Konfiguration.
 */
final class TrainingTeilnehmerBlatt {

	static final int SPALTE_MANNSCHAFT = 0;
	static final int SPALTE_VORNAME = 1;
	static final int SPALTE_NACHNAME = 2;
	static final int SPALTE_ANWESEND = 3;
	static final int SPALTE_FORMATION = 4;
	static final int SPALTE_SPIELER_NR = 5;
	static final int ERSTE_KOPFZEILE = 0;
	static final int ZWEITE_KOPFZEILE = ERSTE_KOPFZEILE + 1;
	static final int ERSTE_DATENZEILE = ZWEITE_KOPFZEILE + 1;
	/** Seitenvorlage des Blatts; ihre Kopfzeile trägt den Titel des Trainingstags. */
	static final String SEITENVORLAGE = "PTM Training Teilnehmer";
	/** Obergrenze der gelesenen Datenzeilen. */
	static final int MAX_DATENZEILEN = 2000;

	/** Markierung für „anwesend“ beim Zurückschreiben und einziger Wert der Auswahl. */
	static final String ANWESEND_MARKE = "x";

	static final DatengueltigkeitHelper.Meldungen ANWESEND_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.anwesend.eingabe.titel", "training.gueltigkeit.anwesend.eingabe",
			"training.gueltigkeit.anwesend.fehler.titel", "training.gueltigkeit.anwesend.fehler",
			"training.spalte.anwesend");

	static final DatengueltigkeitHelper.Meldungen FORMATION_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.formation.eingabe.titel", "training.gueltigkeit.formation.eingabe",
			"training.gueltigkeit.formation.fehler.titel", "training.gueltigkeit.formation.fehler",
			"training.spalte.formation");

	/** Spaltenbreiten in 1/100 mm. */
	private static final int BREITE_MANNSCHAFT = 4500;
	/** Wie die Namensspalten der Meldeliste. */
	private static final int BREITE_NAME = 4000;
	private static final int BREITE_KURZ = 2800;

	private TrainingTeilnehmerBlatt() {
	}

	static Optional<XSpreadsheet> finde(XSpreadsheetDocument dokument) {
		return SheetMetadataHelper.findeSheet(dokument, SheetMetadataHelper.SCHLUESSEL_TRAINING_TEILNEHMER);
	}

	static XSpreadsheet findeOderFehler(XSpreadsheetDocument dokument) throws GenerateException {
		return finde(dokument).orElseThrow(() -> new GenerateException(
				I18n.get("training.fehler.kein.teilnehmer", SheetNamen.trainingTeilnehmer()), true));
	}

	static List<TrainingTeilnehmerZeile> lese(XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		RangeData daten = RangeHelper.from(blatt, dokument, datenBereich(MAX_DATENZEILEN)).getDataFromRange();
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		for (RowData zeile : daten) {
			TrainingTeilnehmerZeile teilnehmer = new TrainingTeilnehmerZeile(text(zeile, SPALTE_MANNSCHAFT),
					text(zeile, SPALTE_VORNAME), text(zeile, SPALTE_NACHNAME), !text(zeile, SPALTE_ANWESEND).isEmpty(),
					text(zeile, SPALTE_FORMATION), spielerNr(zeile));
			if (!teilnehmer.name().isEmpty()) {
				zeilen.add(teilnehmer);
			}
		}
		return zeilen;
	}

	/**
	 * Kopf wie in der Meldeliste (je Spalte über die Zeilen 1–2 verbunden), Spaltenbreiten und Seitenvorlage eines
	 * neuen Trainingstags. Der Titel steht in der Kopfzeile der Seitenvorlage; die Spieler-Nr-Spalte wird ausgeblendet.
	 */
	static void schreibeKopf(ISheet sheet, String titel) throws GenerateException {
		SheetHelper helper = sheet.getSheetHelper();
		XSpreadsheet blatt = sheet.getXSpreadSheet();
		RowData kopf = new RowData();
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		kopf.newString(I18n.get("column.header.vorname"));
		kopf.newString(I18n.get("column.header.nachname"));
		kopf.newString(I18n.get("training.spalte.anwesend"));
		kopf.newString(I18n.get("training.spalte.formation"));
		kopf.newString(I18n.get("training.spalte.spieler.nr"));
		RangeData daten = new RangeData();
		daten.add(kopf);
		RangeHelper.from(sheet, RangePosition.from(SPALTE_MANNSCHAFT, ERSTE_KOPFZEILE, SPALTE_SPIELER_NR, ERSTE_KOPFZEILE))
				.setDataInRange(daten);
		RangeHelper.from(sheet, RangePosition.from(SPALTE_MANNSCHAFT, ERSTE_KOPFZEILE, SPALTE_SPIELER_NR, ZWEITE_KOPFZEILE))
				.setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD)
						.setCellBackColor(new TrainingPropertiesSpalte(sheet).getMeldeListeHeaderFarbe())
						.setBorder(BasePropertiesSpalte.HEADER_BORDER).centerJustify());
		for (int spalte = SPALTE_MANNSCHAFT; spalte <= SPALTE_SPIELER_NR; spalte++) {
			helper.mergeRange(blatt, RangePosition.from(spalte, ERSTE_KOPFZEILE, spalte, ZWEITE_KOPFZEILE));
		}
		PageStyleHelper.from(sheet, new PageStyleDef(SEITENVORLAGE)).initDefaultFooter().setHeaderCenter(titel)
				.create().applytoSheet(blatt);

		helper.setColumnWidth(blatt, SPALTE_MANNSCHAFT, BREITE_MANNSCHAFT);
		helper.setColumnWidth(blatt, SPALTE_VORNAME, BREITE_NAME);
		helper.setColumnWidth(blatt, SPALTE_NACHNAME, BREITE_NAME);
		helper.setColumnWidth(blatt, SPALTE_ANWESEND, BREITE_KURZ);
		helper.setColumnWidth(blatt, SPALTE_FORMATION, BREITE_KURZ);
		helper.setColumnVisible(blatt, SPALTE_SPIELER_NR, false);
	}

	/**
	 * Ersetzt alle Datenzeilen, färbt sie abwechselnd und setzt Auswahlliste, Zellschutz und Formate neu. Doppelte
	 * Namen (z.&nbsp;B. zwei Gäste gleichen Namens aus verschiedenen Vereinen) werden rot markiert.
	 */
	static void schreibeDaten(ISheet sheet, List<TrainingTeilnehmerZeile> zeilen) throws GenerateException {
		// clearRange löscht mit den harten Attributen auch Gültigkeitsprüfungen und bedingte Formate
		RangeHelper.from(sheet, datenBereich(MAX_DATENZEILEN)).clearRange();
		if (zeilen.isEmpty()) {
			return;
		}
		formatiereSpalten(sheet, zeilen);
		RangeData daten = new RangeData();
		for (TrainingTeilnehmerZeile teilnehmer : zeilen) {
			RowData zeile = daten.addNewRow();
			zeile.newString(teilnehmer.mannschaft());
			zeile.newString(teilnehmer.vorname());
			zeile.newString(teilnehmer.nachname());
			zeile.newString(teilnehmer.anwesend() ? ANWESEND_MARKE : "");
			OptionalInt formationsNr = formationAlsZahl(teilnehmer.formation());
			if (formationsNr.isPresent()) {
				zeile.newInt(formationsNr.getAsInt());
			} else {
				zeile.newString(teilnehmer.formation());
			}
			if (teilnehmer.hatSpielerNr()) {
				zeile.newInt(teilnehmer.spielerNr());
			} else {
				zeile.newEmpty();
			}
		}
		RangePosition bereich = datenBereich(zeilen.size());
		RangeHelper.from(sheet, bereich).setDataInRange(daten)
				.setRangeProperties(RangeProperties.from().setAllThinBorder());
		TrainingPropertiesSpalte konfiguration = new TrainingPropertiesSpalte(sheet);
		SheetHelper.faerbeZeilenAbwechselnd(sheet, bereich, konfiguration.getMeldeListeHintergrundFarbeGerade(),
				konfiguration.getMeldeListeHintergrundFarbeUnGerade());
	}

	/**
	 * Auswahl der Spalte „Formation“: eine Formation hat mindestens 2 Spieler, eine Mannschaft mit {@code n} Spielern
	 * braucht also höchstens {@code n / 2} Nummern, mindestens aber eine.
	 */
	static List<Integer> formationsNummern(int spielerDerGroesstenMannschaft) {
		return IntStream.rangeClosed(1, Math.max(1, spielerDerGroesstenMannschaft / 2)).boxed().toList();
	}

	/**
	 * Eine Formation aus der Auswahlliste ist eine Zahl und wird als Zahl zurückgeschrieben, damit von Hand gewählte
	 * und von PTM zurückgeschriebene Werte gleich sind (Sortieren, Filtern, ZÄHLENWENN). Anderes bleibt Text.
	 *
	 * @return die Nummer, wenn {@code formation} nur aus Ziffern besteht und in einen {@code int} passt
	 */
	static OptionalInt formationAlsZahl(String formation) {
		if (!NumberUtils.isDigits(formation)) {
			return OptionalInt.empty();
		}
		int nummer = NumberUtils.toInt(formation, -1);
		return nummer < 0 ? OptionalInt.empty() : OptionalInt.of(nummer);
	}

	/** 1-basierte Zeile der {@code index}-ten Datenzeile, für Meldungen. */
	static int zeileFuerMeldung(int index) {
		return ERSTE_DATENZEILE + index + 1;
	}

	/**
	 * Mannschaft, Vor- und Nachname und Spieler-Nr gesperrt (Rotmarkierung doppelter Namen wie in der Meldeliste), Anwesend als Auswahl „x“ und
	 * Formation als Auswahl der Nummern editierbar – nur in den belegten Zeilen, darunter bleibt das Blatt leer und
	 * gesperrt. Muss nach jedem {@code clearRange} neu gesetzt werden.
	 */
	private static void formatiereSpalten(ISheet sheet, List<TrainingTeilnehmerZeile> zeilen)
			throws GenerateException {
		int anzahlZeilen = zeilen.size();
		TrainingFormat.markiereDoppelteNamen(sheet, SPALTE_VORNAME, SPALTE_NACHNAME, ERSTE_DATENZEILE,
				ERSTE_DATENZEILE + anzahlZeilen - 1);
		for (int gesperrt : new int[] { SPALTE_MANNSCHAFT, SPALTE_VORNAME, SPALTE_NACHNAME, SPALTE_SPIELER_NR }) {
			TrainingFormat.gesperrt(sheet, spalte(gesperrt, anzahlZeilen));
		}
		TrainingFormat.editierbarOhneFehlerregel(sheet, spalte(SPALTE_ANWESEND, anzahlZeilen));
		TrainingFormat.editierbarOhneFehlerregel(sheet, spalte(SPALTE_FORMATION, anzahlZeilen));
		DatengueltigkeitHelper.setzeTextListe(sheet, spalte(SPALTE_ANWESEND, anzahlZeilen), List.of(ANWESEND_MARKE),
				ANWESEND_MELDUNGEN);
		DatengueltigkeitHelper.setzeZahlenListe(sheet, spalte(SPALTE_FORMATION, anzahlZeilen),
				formationsNummern(spielerDerGroesstenMannschaft(zeilen)), FORMATION_MELDUNGEN);
		RangeHelper.from(sheet, RangePosition.from(SPALTE_ANWESEND, ERSTE_DATENZEILE, SPALTE_FORMATION,
				ERSTE_DATENZEILE + anzahlZeilen - 1)).setRangeProperties(RangeProperties.from().centerHoriJustify());
	}

	/** Formationen werden je Mannschaft nummeriert, Gäste zählen als eine Gruppe. */
	private static int spielerDerGroesstenMannschaft(List<TrainingTeilnehmerZeile> zeilen) {
		return zeilen.stream()
				.collect(Collectors.groupingBy(zeile -> zeile.mannschaft().toLowerCase(Locale.ROOT),
						Collectors.counting()))
				.values().stream().mapToInt(Long::intValue).max().orElse(0);
	}

	private static RangePosition spalte(int spalte, int anzahlZeilen) {
		return RangePosition.from(spalte, ERSTE_DATENZEILE, spalte, ERSTE_DATENZEILE + anzahlZeilen - 1);
	}

	private static RangePosition datenBereich(int anzahlZeilen) {
		return RangePosition.from(SPALTE_MANNSCHAFT, ERSTE_DATENZEILE, SPALTE_SPIELER_NR,
				ERSTE_DATENZEILE + anzahlZeilen - 1);
	}

	private static int spielerNr(RowData zeile) {
		if (SPALTE_SPIELER_NR >= zeile.size()) {
			return TrainingTeilnehmerZeile.OHNE_SPIELER_NR;
		}
		return Math.max(TrainingTeilnehmerZeile.OHNE_SPIELER_NR,
				zeile.get(SPALTE_SPIELER_NR).getIntVal(TrainingTeilnehmerZeile.OHNE_SPIELER_NR));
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
