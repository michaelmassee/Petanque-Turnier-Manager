/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Blatt „Mannschaften“: Spalten Nr | Mannschaft, Kopfzeile in Zeile 1, ab Zeile 2 fest „Gast“, danach die
 * Mannschaften. Die Nr-Zelle trägt wie in der Meldeliste {@code PTM.ALG.TNRUUID(nr;"uuid")}; die Regeln des
 * Abgleichs stehen in {@link TrainingMannschaftenPlan}.
 */
final class TrainingMannschaftenBlatt {

	static final int SPALTE_NR = 0;
	static final int SPALTE_NAME = 1;
	static final int ZEILE_KOPF = 0;
	static final int GAST_ZEILE = 1;
	/** Letzte gelesene Datenzeile (0-basiert); entspricht der Grenze der Nr-Spalten in der Meldeliste. */
	static final int LETZTE_DATENZEILE = 999;

	/** Spaltenbreiten in 1/100 mm. */
	private static final int BREITE_NR = 1500;
	private static final int BREITE_NAME = 6000;

	private TrainingMannschaftenBlatt() {
	}

	static Optional<XSpreadsheet> finde(XSpreadsheetDocument dokument) {
		return SheetMetadataHelper.findeSheet(dokument, SheetMetadataHelper.SCHLUESSEL_TRAINING_MANNSCHAFTEN);
	}

	static XSpreadsheet findeOderFehler(XSpreadsheetDocument dokument) throws GenerateException {
		return finde(dokument).orElseThrow(() -> new GenerateException(
				I18n.get("training.fehler.kein.stammspieler", SheetNamen.trainingMannschaften()), true));
	}

	/** Bereich der Mannschaftsnamen in Formel-Notation, Quelle der Auswahlliste im Blatt „Stammspieler“. */
	static String namensBereichAlsFormel() {
		int ersteZeile = GAST_ZEILE + 1;
		int letzteZeile = LETZTE_DATENZEILE + 1;
		return "$'" + SheetNamen.trainingMannschaften().replace("'", "''") + "'.$B$" + ersteZeile + ":$B$"
				+ letzteZeile;
	}

	static void schreibeKopf(ISheet blatt) throws GenerateException {
		RowData kopf = new RowData();
		kopf.newString(I18n.get("training.spalte.nr"));
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		RangeData daten = new RangeData();
		daten.add(kopf);
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NR, ZEILE_KOPF, SPALTE_NAME, ZEILE_KOPF))
				.setDataInRange(daten).setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD)
						.setCellBackColor(TrainingFormat.KOPF_FARBE).setAllThinBorder());
		SheetHelper helper = blatt.getSheetHelper();
		helper.setColumnWidth(blatt.getXSpreadSheet(), SPALTE_NR, BREITE_NR);
		helper.setColumnWidth(blatt.getXSpreadSheet(), SPALTE_NAME, BREITE_NAME);
	}

	/**
	 * Bedingte Formate und Zellschutz der Daten wie in der Meldeliste: doppelte Namen rot, Namen editierbar, Nr und
	 * Gast-Zeile gesperrt. Gilt für alle Datenzeilen, unabhängig davon, wie viele belegt sind.
	 */
	static void formatiereSpalten(ISheet blatt) throws GenerateException {
		RangePosition namen = RangePosition.from(SPALTE_NAME, GAST_ZEILE, SPALTE_NAME, LETZTE_DATENZEILE);
		TrainingFormat.markiereDoppelteNamen(blatt, namen);
		TrainingFormat.editierbar(blatt,
				RangePosition.from(SPALTE_NAME, GAST_ZEILE + 1, SPALTE_NAME, LETZTE_DATENZEILE));
		TrainingFormat.gesperrt(blatt, RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NR, LETZTE_DATENZEILE));
		TrainingFormat.gesperrt(blatt, RangePosition.from(SPALTE_NAME, GAST_ZEILE, SPALTE_NAME, GAST_ZEILE));
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NR, LETZTE_DATENZEILE))
				.setRangeProperties(RangeProperties.from().centerHoriJustify());
	}

	/**
	 * Für Training-Befehle: vergibt fehlende Nummern und UUIDs, stellt die Gast-Zeile sicher und schreibt nur bei
	 * Änderungen.
	 *
	 * @return die Mannschaften ohne Gast
	 * @throws GenerateException bei einem doppelten Mannschaftsnamen, mit Zeilenangabe
	 */
	static List<TrainingMannschaft> abgleichen(ISheet blatt) throws GenerateException {
		TrainingMannschaftenPlan.Ergebnis plan = abgleichenSoweitMoeglich(blatt);
		if (plan.dublette().isPresent()) {
			TrainingNamenspruefung.Dublette dublette = plan.dublette().get();
			throw new GenerateException(I18n.get("training.fehler.doppelte.mannschaft", dublette.name(),
					SheetNamen.trainingMannschaften(), GAST_ZEILE + dublette.index() + 1), true);
		}
		return plan.mannschaften();
	}

	/**
	 * Wie {@link #abgleichen}, ohne Meldung: Bei einem doppelten Namen bleibt das Blatt unverändert, die rote
	 * Markierung zeigt den Fehler. Für den automatischen Abgleich beim Blattwechsel.
	 */
	static TrainingMannschaftenPlan.Ergebnis abgleichenSoweitMoeglich(ISheet blatt) throws GenerateException {
		List<TrainingMannschaftenPlan.Zeile> gelesen = lese(blatt);
		TrainingMannschaftenPlan.Ergebnis plan = TrainingMannschaftenPlan.berechne(gelesen,
				TrainingStammspieler.gastBezeichnung(), () -> UUID.randomUUID().toString());
		if (plan.geaendert()) {
			schreibe(blatt, plan.zeilen(), Math.max(gelesen.size(), plan.zeilen().size()));
		}
		return plan;
	}

	/**
	 * Hängt Mannschaften hinter die letzte belegte Zeile an und gleicht danach ab (Nummern, UUIDs).
	 *
	 * @return alle Mannschaften ohne Gast
	 */
	static List<TrainingMannschaft> haengeAn(ISheet blatt, List<String> namen) throws GenerateException {
		int ersteFreie = GAST_ZEILE + lese(blatt).size();
		RangeData daten = new RangeData();
		namen.forEach(name -> daten.addNewRow().newString(name));
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NAME, ersteFreie, SPALTE_NAME, ersteFreie + namen.size() - 1))
				.setDataInRange(daten);
		return abgleichen(blatt);
	}

	private static List<TrainingMannschaftenPlan.Zeile> lese(ISheet blatt) throws GenerateException {
		RangePosition bereich = RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NAME, LETZTE_DATENZEILE);
		String[][] formeln = blatt.getSheetHelper().getFormulaArrayFromRange(blatt.getXSpreadSheet(), bereich);
		RangeData werte = RangeHelper.from(blatt, bereich).getDataFromRange();
		List<TrainingMannschaftenPlan.Zeile> zeilen = new ArrayList<>();
		int letzteBelegte = 0;
		for (int index = 0; index < werte.size(); index++) {
			RowData zeile = werte.get(index);
			String formel = index < formeln.length && formeln[index].length > 0 && formeln[index][0] != null
					? formeln[index][0] : "";
			String name = zeile.size() > SPALTE_NAME ? text(zeile.get(SPALTE_NAME).getStringVal()) : "";
			int nr = zeile.isEmpty() ? 0 : zeile.get(SPALTE_NR).getIntVal(0);
			TrainingMannschaftenPlan.Zeile gelesen = new TrainingMannschaftenPlan.Zeile(formel, nr, name);
			zeilen.add(gelesen);
			if (!gelesen.istLeer()) {
				letzteBelegte = index;
			}
		}
		return new ArrayList<>(zeilen.subList(0, Math.min(zeilen.size(), letzteBelegte + 1)));
	}

	/**
	 * Nr-Spalte als Formeln, Namen als Text: {@code setFormulaArrayInRange} machte aus jedem Namen eine Formel.
	 */
	private static void schreibe(ISheet blatt, List<TrainingMannschaftenPlan.Zeile> zeilen, int anzahlZeilen)
			throws GenerateException {
		String[][] formeln = new String[anzahlZeilen][1];
		RangeData namen = new RangeData();
		for (int index = 0; index < anzahlZeilen; index++) {
			TrainingMannschaftenPlan.Zeile zeile = index < zeilen.size() ? zeilen.get(index)
					: new TrainingMannschaftenPlan.Zeile("", 0, "");
			formeln[index][0] = zeile.formel();
			namen.addNewRow().newString(zeile.name());
		}
		int letzteZeile = GAST_ZEILE + anzahlZeilen - 1;
		blatt.getSheetHelper().setFormulaArrayInRange(blatt.getXSpreadSheet(),
				RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NR, letzteZeile), formeln);
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NAME, GAST_ZEILE, SPALTE_NAME, letzteZeile))
				.setDataInRange(namen);
		formatiere(blatt, zeilen.size());
	}

	private static void formatiere(ISheet blatt, int anzahlZeilen) throws GenerateException {
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NAME, GAST_ZEILE + anzahlZeilen - 1))
				.setRangeProperties(RangeProperties.from().setAllThinBorder());
		RangeHelper.from(blatt, RangePosition.from(SPALTE_NR, GAST_ZEILE, SPALTE_NAME, GAST_ZEILE))
				.setRangeProperties(RangeProperties.from().setCellBackColor(TrainingFormat.GAST_FARBE));
		if (anzahlZeilen > 1) {
			SheetHelper.faerbeZeilenAbwechselnd(blatt, RangePosition.from(SPALTE_NR, GAST_ZEILE + 1, SPALTE_NAME,
					GAST_ZEILE + anzahlZeilen - 1), TrainingFormat.ZEBRA_GERADE, TrainingFormat.ZEBRA_UNGERADE);
		}
	}

	private static String text(String wert) {
		return wert == null ? "" : wert.strip();
	}
}
