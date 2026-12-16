/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.container.XIndexAccess;
import com.sun.star.frame.XStorable;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Ablauf des Menüs „PTM-Training“ im echten Calc: Stammspieler anlegen, Spielführer-Dateien
 * erstellen, eine ausgefüllte Datei einlesen und auslosen.
 */
public class TrainingUITest extends BaseCalcUITest {

	private static final String MANNSCHAFT_1 = "1. Mannschaft";
	private static final String MANNSCHAFT_2 = "2. Mannschaft";
	/** Zeile der ersten Spielerzeile in der Spielführer-Datei (0-basiert). */
	private static final int DATEI_ERSTE_DATENZEILE = 4;

	private Path ordner;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
	}

	@AfterEach
	public void aufraeumen() throws Exception {
		RandomSource.reset();
		if (ordner != null) {
			try (Stream<Path> dateien = Files.list(ordner)) {
				for (Path datei : dateien.toList()) {
					Files.deleteIfExists(datei);
				}
			}
			Files.deleteIfExists(ordner);
		}
	}

	@Test
	public void stammspielerAnlegenMarkiertDokumentUndLegtKopfAn() throws Exception {
		new TrainingStammspielerAnlegen(wkingSpreadsheet).doRun();

		assertThat(docPropHelper.getTurnierSystemAusDocument()).isEqualTo(TurnierSystem.TRAINING);
		XSpreadsheet blatt = stammspielerBlatt();
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(0, 0)))
				.isEqualTo("Mannschaft");
		assertThat(TrainingStammspielerBlatt.lese(blatt, doc)).isEmpty();
	}

	@Test
	public void spielfuehrerDateiAusfuellenEinlesenUndAuslosen() throws Exception {
		new TrainingStammspielerAnlegen(wkingSpreadsheet).doRun();
		List<TrainingStammspieler> stammspieler = new ArrayList<>();
		for (int i = 1; i <= 6; i++) {
			stammspieler.add(new TrainingStammspieler(MANNSCHAFT_1, "Eins " + i, false, ""));
			stammspieler.add(new TrainingStammspieler(MANNSCHAFT_2, "Zwei " + i, true, ""));
		}
		stammspieler.add(new TrainingStammspieler("Gast", "Gast A", true, ""));
		TrainingStammspielerBlatt.schreibeDaten(new TrainingStammspielerAnlegen(wkingSpreadsheet), stammspieler);

		ordner = Files.createTempDirectory("ptm-training");
		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner).doRun();
		Path datei1 = ordner.resolve(TrainingSpielfuehrerDatei.dateiname(MANNSCHAFT_1));
		assertThat(datei1).exists();
		assertThat(ordner.resolve(TrainingSpielfuehrerDatei.dateiname(MANNSCHAFT_2))).exists();
		try (Stream<Path> dateien = Files.list(ordner)) {
			assertThat(dateien.count()).as("keine Datei für Gäste").isEqualTo(2);
		}

		// Spielführer der 1. Mannschaft: 4 anwesend, Eins 1 + Eins 2 fest zusammen, ein neuer Spieler
		fuelleDateiAus(datei1, new String[][] { { "Eins 1", "x", "1" }, { "Eins 2", "x", "1" },
				{ "Eins 3", "x", "" }, { "Eins 4", "", "" }, { "Eins 5", "", "" }, { "Eins 6", "x", "" },
				{ "Neu Ling", "x", "" } });
		new TrainingSpielfuehrerDateienEinlesen(wkingSpreadsheet, List.of(datei1)).doRun();

		List<TrainingStammspieler> nachEinlesen = TrainingStammspielerBlatt.lese(stammspielerBlatt(), doc);
		assertThat(nachEinlesen).hasSize(14);
		assertThat(nachEinlesen).filteredOn(s -> s.gehoertZu(MANNSCHAFT_1) && s.anwesend())
				.extracting(TrainingStammspieler::name)
				.containsExactlyInAnyOrder("Eins 1", "Eins 2", "Eins 3", "Eins 6", "Neu Ling");
		assertThat(nachEinlesen).filteredOn(s -> s.gehoertZu(MANNSCHAFT_2) && s.anwesend()).hasSize(6);

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet auslosung = SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG)
				.orElseThrow();
		RangeData spiele = RangeHelper.from(auslosung, doc, RangePosition.from(0, TrainingAuslosen.ERSTE_SPIELZEILE,
				TrainingAuslosen.LETZTE_SPALTE, TrainingAuslosen.ERSTE_SPIELZEILE + 20)).getDataFromRange();
		List<String> eingeteilt = new ArrayList<>();
		List<String> mannschaftsZellen = new ArrayList<>();
		for (RowData zeile : spiele) {
			mannschaftsZellen.add(zeile.get(1).getStringVal());
			mannschaftsZellen.add(zeile.get(6).getStringVal());
			for (int spalte : new int[] { 2, 3, 4, 7, 8, 9 }) {
				String name = zeile.get(spalte).getStringVal();
				if (name != null && !name.isEmpty()) {
					eingeteilt.add(name);
				}
			}
		}
		assertThat(eingeteilt).containsExactlyInAnyOrder("Eins 1", "Eins 2", "Eins 3", "Eins 6", "Neu Ling",
				"Zwei 1", "Zwei 2", "Zwei 3", "Zwei 4", "Zwei 5", "Zwei 6", "Gast A");
		assertThat(mannschaftsZellen).contains(TrainingAuslosen.FEST_SYMBOL + " " + MANNSCHAFT_1);
	}

	private XSpreadsheet stammspielerBlatt() {
		return TrainingStammspielerBlatt.finde(doc).orElseThrow();
	}

	/** Simuliert den Spielführer: Datei öffnen, Spalten Name | Anwesend | Formation füllen, speichern. */
	private void fuelleDateiAus(Path datei, String[][] zeilen) throws Exception {
		PropertyValue versteckt = new PropertyValue();
		versteckt.Name = "Hidden";
		versteckt.Value = Boolean.TRUE;
		XComponent komponente = loader.loadComponentFromURL(datei.toUri().toURL().toExternalForm(), "_blank", 0,
				new PropertyValue[] { versteckt });
		XSpreadsheetDocument dateiDok = Lo.qi(XSpreadsheetDocument.class, komponente);
		try {
			XSpreadsheet blatt = Lo.qi(XSpreadsheet.class,
					Lo.qi(XIndexAccess.class, dateiDok.getSheets()).getByIndex(0));
			RangeData daten = new RangeData();
			for (String[] zeile : zeilen) {
				RowData row = daten.addNewRow();
				for (String wert : zeile) {
					row.newString(wert);
				}
			}
			RangeHelper.from(blatt, dateiDok, RangePosition.from(0, DATEI_ERSTE_DATENZEILE, 2,
					DATEI_ERSTE_DATENZEILE + zeilen.length - 1)).setDataInRange(daten);
			Lo.qi(XStorable.class, dateiDok).store();
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
	}
}
