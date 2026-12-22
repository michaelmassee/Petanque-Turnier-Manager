/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

import org.apache.commons.lang3.math.NumberUtils;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;

import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.pagestyle.PageStyleDef;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.position.Position;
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
 * Nachname | Anwesend | Formation | Wunschgegner | Gegner-Formation | Spieler-Nr; die Spieler-Nr aus der Spieler-DB
 * ist ausgeblendet. Nur Mannschaft (Spieler für den Trainingstag umsetzen), Anwesend, Formation und Wunschgegner sind
 * editierbar; im Turniermodus ist der Rest
 * geschützt ({@link TrainingBlattschutzKonfiguration}). Kopf und Zeilenfarben folgen den Meldelisten-Farben der
 * Konfiguration.
 */
final class TrainingTeilnehmerBlatt {

	static final int SPALTE_MANNSCHAFT = 0;
	static final int SPALTE_VORNAME = 1;
	static final int SPALTE_NACHNAME = 2;
	static final int SPALTE_ANWESEND = 3;
	static final int SPALTE_FORMATION = 4;
	/** Gewünschte Mannschaft („Gast“ für Gäste); gilt für die feste Formation des Spielers. */
	static final int SPALTE_WUNSCHGEGNER = 5;
	/** Gewünschte feste Formation des Wunschgegners, leer für irgendeine. */
	static final int SPALTE_GEGNER_FORMATION = 6;
	static final int SPALTE_SPIELER_NR = 7;
	/** Fehler (rot) oder Information (schwarz) zur Zeile, z.&nbsp;B. zu viele Anwesende in einer Formation (Formel). */
	static final int SPALTE_HINWEIS = 8;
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

	static final DatengueltigkeitHelper.Meldungen MANNSCHAFT_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.mannschaft.eingabe.titel", "training.gueltigkeit.mannschaft.eingabe",
			"training.gueltigkeit.mannschaft.fehler.titel", "training.gueltigkeit.mannschaft.fehler",
			"training.spalte.mannschaft");

	static final DatengueltigkeitHelper.Meldungen FORMATION_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.formation.eingabe.titel", "training.gueltigkeit.formation.eingabe",
			"training.gueltigkeit.formation.fehler.titel", "training.gueltigkeit.formation.fehler",
			"training.spalte.formation");

	static final DatengueltigkeitHelper.Meldungen WUNSCHGEGNER_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.wunschgegner.eingabe.titel", "training.gueltigkeit.wunschgegner.eingabe",
			"training.gueltigkeit.mannschaft.fehler.titel", "training.gueltigkeit.mannschaft.fehler",
			"training.spalte.wunschgegner");

	static final DatengueltigkeitHelper.Meldungen GEGNER_FORMATION_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.gegner.formation.eingabe.titel", "training.gueltigkeit.gegner.formation.eingabe",
			"training.gueltigkeit.formation.fehler.titel", "training.gueltigkeit.formation.fehler",
			"training.spalte.gegner.formation");

	/** Spaltenbreiten in 1/100 mm. */
	static final int BREITE_MANNSCHAFT = 4500;
	/** Wie die Namensspalten der Meldeliste. */
	private static final int BREITE_NAME = 4000;
	private static final int BREITE_KURZ = 2800;
	static final int BREITE_GEGNER_FORMATION = 3600;
	private static final int BREITE_HINWEIS = 9000;
	/** Höchstens so viele Anwesende dürfen dieselbe Formation einer Mannschaft haben (Triplette). */
	static final int MAX_SPIELER_JE_FORMATION = TrainingFormation.TRIPLETTE;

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
					text(zeile, SPALTE_FORMATION), new TrainingWunschEintrag(text(zeile, SPALTE_WUNSCHGEGNER),
							text(zeile, SPALTE_GEGNER_FORMATION)), spielerNr(zeile));
			if (!teilnehmer.name().isEmpty()) {
				zeilen.add(teilnehmer);
			}
		}
		return zeilen;
	}

	/** Spaltenkopf und Seitenvorlage eines neuen Trainingstags; der Titel steht in der Kopfzeile der Seitenvorlage. */
	static void schreibeKopf(ISheet sheet, String titel) throws GenerateException {
		schreibeSpaltenkopf(sheet);
		PageStyleHelper.from(sheet, new PageStyleDef(SEITENVORLAGE)).initDefaultFooter().setHeaderCenter(titel)
				.setKopfzeilenLogo(TrainingLogo.vonMeinVerein()).aufSeitenbreiteVerkleinern()
				.create().applytoSheet(sheet.getXSpreadSheet());
	}

	/**
	 * Kopf wie in der Meldeliste (je Spalte über die Zeilen 1–2 verbunden) und Spaltenbreiten; die Spieler-Nr-Spalte
	 * wird ausgeblendet. Die Spalte „Hinweis“ hat keinen Kopf.
	 */
	static void schreibeSpaltenkopf(ISheet sheet) throws GenerateException {
		SheetHelper helper = sheet.getSheetHelper();
		XSpreadsheet blatt = sheet.getXSpreadSheet();
		RowData kopf = new RowData();
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		kopf.newString(I18n.get("column.header.vorname"));
		kopf.newString(I18n.get("column.header.nachname"));
		kopf.newString(I18n.get("training.spalte.anwesend"));
		kopf.newString(I18n.get("training.spalte.formation"));
		kopf.newString(I18n.get("training.spalte.wunschgegner"));
		kopf.newString(I18n.get("training.spalte.gegner.formation"));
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
		helper.setColumnWidth(blatt, SPALTE_MANNSCHAFT, BREITE_MANNSCHAFT);
		helper.setColumnWidth(blatt, SPALTE_VORNAME, BREITE_NAME);
		helper.setColumnWidth(blatt, SPALTE_NACHNAME, BREITE_NAME);
		helper.setColumnWidth(blatt, SPALTE_ANWESEND, BREITE_KURZ);
		helper.setColumnWidth(blatt, SPALTE_FORMATION, BREITE_KURZ);
		helper.setColumnWidth(blatt, SPALTE_WUNSCHGEGNER, BREITE_MANNSCHAFT);
		helper.setColumnWidth(blatt, SPALTE_GEGNER_FORMATION, BREITE_GEGNER_FORMATION);
		helper.setColumnVisible(blatt, SPALTE_WUNSCHGEGNER, true);
		helper.setColumnVisible(blatt, SPALTE_GEGNER_FORMATION, true);
		helper.setColumnWidth(blatt, SPALTE_HINWEIS, BREITE_HINWEIS);
		helper.setColumnVisible(blatt, SPALTE_SPIELER_NR, false);
	}

	/**
	 * Ersetzt alle Datenzeilen, geordnet nach Mannschaft ({@link TrainingMannschaften#sortiere}), färbt sie abwechselnd
	 * und setzt Auswahllisten, Zellschutz und Formate neu. Doppelte
	 * Namen (z.&nbsp;B. zwei Gäste gleichen Namens aus verschiedenen Vereinen) und Formationen mit mehr als
	 * {@value #MAX_SPIELER_JE_FORMATION} Anwesenden und ungültige Wunschgegner werden rot markiert; die Spalte „Hinweis“ nennt den Grund – ohne
	 * Rahmen und Zeilenfarbe.
	 */
	static void schreibeDaten(ISheet sheet, List<TrainingTeilnehmerZeile> unsortiert, List<String> vereinsmannschaften)
			throws GenerateException {
		// clearRange löscht mit den harten Attributen auch Gültigkeitsprüfungen und bedingte Formate
		RangeHelper.from(sheet, zeilenBereich(MAX_DATENZEILEN)).clearRange();
		if (unsortiert.isEmpty()) {
			return;
		}
		List<TrainingTeilnehmerZeile> zeilen = TrainingMannschaften.sortiere(unsortiert, vereinsmannschaften);
		formatiereSpalten(sheet, zeilen, TrainingMannschaften.auswahl(vereinsmannschaften, zeilen));
		RangeData daten = new RangeData();
		for (TrainingTeilnehmerZeile teilnehmer : zeilen) {
			RowData zeile = daten.addNewRow();
			zeile.newString(teilnehmer.mannschaft());
			zeile.newString(teilnehmer.vorname());
			zeile.newString(teilnehmer.nachname());
			zeile.newString(teilnehmer.anwesend() ? ANWESEND_MARKE : "");
			schreibeFormation(zeile, teilnehmer.formation());
			zeile.newString(teilnehmer.wunsch().mannschaft());
			schreibeFormation(zeile, teilnehmer.wunsch().formation());
			if (teilnehmer.hatSpielerNr()) {
				zeile.newInt(teilnehmer.spielerNr());
			} else {
				zeile.newEmpty();
			}
		}
		RangeHelper.from(sheet, datenBereich(zeilen.size())).setDataInRange(daten);
		int letzteZeile = ERSTE_DATENZEILE + zeilen.size() - 1;
		sheet.getSheetHelper().setFormulaInCell(StringCellValue
				.from(sheet.getXSpreadSheet(), Position.from(SPALTE_HINWEIS, ERSTE_DATENZEILE),
						hinweisFormel(letzteZeile))
				.setFillAutoDown(letzteZeile));
		// Die Spalte „Hinweis“ bleibt ohne Rahmen und Zebra: nur Text auf weißem Hintergrund, Fehler per Regel rot
		RangePosition bereich = datenBereich(zeilen.size());
		RangeHelper.from(sheet, bereich).setRangeProperties(RangeProperties.from().setAllThinBorder());
		TrainingPropertiesSpalte konfiguration = new TrainingPropertiesSpalte(sheet);
		SheetHelper.faerbeZeilenAbwechselnd(sheet, bereich, konfiguration.getMeldeListeHintergrundFarbeGerade(),
				konfiguration.getMeldeListeHintergrundFarbeUnGerade());
	}

	private static void schreibeFormation(RowData zeile, String formation) {
		OptionalInt nummer = formationAlsZahl(formation);
		if (nummer.isPresent()) {
			zeile.newInt(nummer.getAsInt());
		} else {
			zeile.newString(formation);
		}
	}

	/**
	 * Auswahl der Spalten „Formation“ und „Gegner-Formation“: eine Formation hat mindestens 2 Spieler. Weil Spieler umgesetzt werden können,
	 * kann jede Mannschaft bis zu {@code teilnehmer / 2} Nummern brauchen, mindestens aber eine.
	 */
	static List<Integer> formationsNummern(int teilnehmer) {
		return IntStream.rangeClosed(1, Math.max(1, teilnehmer / 2)).boxed().toList();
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

	/**
	 * Bedingung (Calc-Formel, relativ zur ersten Datenzeile): Die Zeile ist anwesend, hat eine Formation, und in ihrer
	 * Mannschaft haben mehr als {@value #MAX_SPIELER_JE_FORMATION} Anwesende dieselbe Formation. Wie die Auslosung
	 * ohne Groß-/Kleinschreibung; alle Gäste zählen als eine Mannschaft.
	 *
	 * @param letzteDatenZeile 0-basierte letzte Datenzeile
	 */
	static String formationZuGrossBedingung(int letzteDatenZeile) {
		return "AND(" + zelle(SPALTE_ANWESEND) + "<>\"\";" + zelle(SPALTE_FORMATION) + "<>\"\";"
				+ anzahlGleicheFormation(letzteDatenZeile) + ">" + MAX_SPIELER_JE_FORMATION + ")";
	}

	/** Formel der Spalte „Hinweis“: zu große Formation, sonst der Hinweis aus {@link TrainingHinweise}, sonst leer. */
	static String hinweisFormel(int letzteDatenZeile) {
		String platzhalterNr = "\u0001";
		String platzhalterAnzahl = "\u0002";
		String text = I18n.get("training.hinweis.formation.zu.gross", platzhalterNr, platzhalterAnzahl,
				MAX_SPIELER_JE_FORMATION).replace("\"", "\"\"");
		String formelText = "\"" + text.replace(platzhalterNr, "\"&" + zelle(SPALTE_FORMATION) + "&\"")
				.replace(platzhalterAnzahl, "\"&" + anzahlGleicheFormation(letzteDatenZeile) + "&\"") + "\"";
		return "IF(" + formationZuGrossBedingung(letzteDatenZeile) + ";" + formelText + ";"
				+ TrainingHinweisFormel.formelText(letzteDatenZeile) + ")";
	}

	private static String anzahlGleicheFormation(int letzteDatenZeile) {
		return "COUNTIFS(" + spaltenBereich(SPALTE_MANNSCHAFT, letzteDatenZeile) + ";" + zelle(SPALTE_MANNSCHAFT) + ";"
				+ spaltenBereich(SPALTE_FORMATION, letzteDatenZeile) + ";" + zelle(SPALTE_FORMATION) + ";"
				+ spaltenBereich(SPALTE_ANWESEND, letzteDatenZeile) + ";\"<>\")";
	}

	/** Spalte absolut, Zeile relativ zur ersten Datenzeile, z.&nbsp;B. {@code $E3}. */
	static String zelle(int spalte) {
		return "$" + Position.from(spalte, 0).getSpalteString() + (ERSTE_DATENZEILE + 1);
	}

	/** Absoluter Bereich der Datenzeilen einer Spalte, z.&nbsp;B. {@code $E$3:$E$15}. */
	static String spaltenBereich(int spalte, int letzteDatenZeile) {
		String buchstabe = "$" + Position.from(spalte, 0).getSpalteString();
		return buchstabe + "$" + (ERSTE_DATENZEILE + 1) + ":" + buchstabe + "$" + (letzteDatenZeile + 1);
	}

	/** 1-basierte Zeile der {@code index}-ten Datenzeile, für Meldungen. */
	static int zeileFuerMeldung(int index) {
		return ERSTE_DATENZEILE + index + 1;
	}

	/**
	 * Vor- und Nachname, Spieler-Nr und Hinweis gesperrt (Rotmarkierung doppelter Namen wie in der Meldeliste),
	 * Mannschaft und Wunschgegner als Auswahl der Mannschaften, Anwesend als Auswahl „x“, Formation und
	 * Gegner-Formation als Auswahl der Nummern editierbar, Anwesend und die Nummern zentriert; eine Formation mit zu
	 * vielen Anwesenden, ein ungültiger Wunschgegner und ein Spieler ohne Spieler-Nr werden rot, ebenso die Schrift ihres
	 * Hinweises – nur in den belegten Zeilen, darunter bleibt das Blatt leer und
	 * gesperrt. Muss nach jedem {@code clearRange} neu gesetzt werden.
	 */
	private static void formatiereSpalten(ISheet sheet, List<TrainingTeilnehmerZeile> zeilen,
			List<String> mannschaftsAuswahl) throws GenerateException {
		int anzahlZeilen = zeilen.size();
		int letzteZeile = ERSTE_DATENZEILE + anzahlZeilen - 1;
		TrainingFormat.markiereFehlerhafteNamen(sheet, SPALTE_VORNAME, SPALTE_NACHNAME, ERSTE_DATENZEILE,
				letzteZeile, TrainingHinweisFormel.bedingung(TrainingHinweis.Art.FEHLER_SPIELER, letzteZeile));
		for (int gesperrt : new int[] { SPALTE_VORNAME, SPALTE_NACHNAME, SPALTE_SPIELER_NR }) {
			TrainingFormat.gesperrt(sheet, spalte(gesperrt, anzahlZeilen));
		}
		TrainingFormat.editierbarOhneFehlerregel(sheet, spalte(SPALTE_MANNSCHAFT, anzahlZeilen));
		DatengueltigkeitHelper.setzeTextListe(sheet, spalte(SPALTE_MANNSCHAFT, anzahlZeilen), mannschaftsAuswahl,
				MANNSCHAFT_MELDUNGEN);
		TrainingFormat.editierbarOhneFehlerregel(sheet, spalte(SPALTE_ANWESEND, anzahlZeilen));
		TrainingFormat.editierbarMitFehlerregel(sheet, spalte(SPALTE_FORMATION, anzahlZeilen),
				formationZuGrossBedingung(ERSTE_DATENZEILE + anzahlZeilen - 1));
		TrainingFormat.editierbarMitFehlerregel(sheet, RangePosition.from(SPALTE_WUNSCHGEGNER, ERSTE_DATENZEILE,
				SPALTE_GEGNER_FORMATION, ERSTE_DATENZEILE + anzahlZeilen - 1),
				TrainingHinweisFormel.bedingung(TrainingHinweis.Art.FEHLER_WUNSCH, letzteZeile));
		DatengueltigkeitHelper.setzeTextListe(sheet, spalte(SPALTE_WUNSCHGEGNER, anzahlZeilen), mannschaftsAuswahl,
				WUNSCHGEGNER_MELDUNGEN);
		DatengueltigkeitHelper.setzeZahlenListe(sheet, spalte(SPALTE_GEGNER_FORMATION, anzahlZeilen),
				formationsNummern(anzahlZeilen), GEGNER_FORMATION_MELDUNGEN);
		TrainingFormat.gesperrt(sheet, spalte(SPALTE_HINWEIS, anzahlZeilen));
		TrainingFormat.roteSchriftWenn(sheet, spalte(SPALTE_HINWEIS, anzahlZeilen), "OR("
				+ formationZuGrossBedingung(letzteZeile) + ";" + TrainingHinweisFormel.fehlerBedingung(letzteZeile) + ")");
		DatengueltigkeitHelper.setzeTextListe(sheet, spalte(SPALTE_ANWESEND, anzahlZeilen), List.of(ANWESEND_MARKE),
				ANWESEND_MELDUNGEN);
		DatengueltigkeitHelper.setzeZahlenListe(sheet, spalte(SPALTE_FORMATION, anzahlZeilen),
				formationsNummern(anzahlZeilen), FORMATION_MELDUNGEN);
		RangeHelper.from(sheet, RangePosition.from(SPALTE_ANWESEND, ERSTE_DATENZEILE, SPALTE_FORMATION,
				ERSTE_DATENZEILE + anzahlZeilen - 1)).setRangeProperties(RangeProperties.from().centerHoriJustify());
		RangeHelper.from(sheet, spalte(SPALTE_GEGNER_FORMATION, anzahlZeilen))
				.setRangeProperties(RangeProperties.from().centerHoriJustify());
	}

	private static RangePosition spalte(int spalte, int anzahlZeilen) {
		return RangePosition.from(spalte, ERSTE_DATENZEILE, spalte, ERSTE_DATENZEILE + anzahlZeilen - 1);
	}

	/** Datenzeilen einschließlich der Spalte „Hinweis“. */
	private static RangePosition zeilenBereich(int anzahlZeilen) {
		return RangePosition.from(SPALTE_MANNSCHAFT, ERSTE_DATENZEILE, SPALTE_HINWEIS,
				ERSTE_DATENZEILE + anzahlZeilen - 1);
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
