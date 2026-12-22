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
import com.sun.star.beans.XPropertySet;
import com.sun.star.beans.XPropertyContainer;
import com.sun.star.container.XIndexAccess;
import com.sun.star.document.XDocumentPropertiesSupplier;
import com.sun.star.frame.XStorable;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.ValidationType;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.CellContentType;
import com.sun.star.table.XCell;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * „Spielführer-Dateien einlesen“ im echten Calc: mehrere Dateien auf einmal, Erkennung der Mannschaft ohne Property
 * (z.&nbsp;B. nach Speichern als XLSX), übersprungene Dateien mit Grund und unveränderter Bestand.
 */
public class TrainingSpielfuehrerDateienEinlesenUITest extends BaseCalcUITest {

	private static final String MANNSCHAFT_1 = "1. Mannschaft";
	private static final String MANNSCHAFT_2 = "2. Mannschaft";
	private static final List<String> VEREINSMANNSCHAFTEN = List.of(MANNSCHAFT_1, MANNSCHAFT_2);
	private static final String FILTER_XLSX = "Calc MS Excel 2007 XML";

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
	public void zweiDateienAufEinmalOhneHinweise() throws Exception {
		erstelleDateien();
		fuelleAus(datei(MANNSCHAFT_1), new String[][] { { "Eins", "1", "x", "1" }, { "Eins", "2", "x", "1" },
				{ "Eins", "3", "x", "" } });
		fuelleAus(datei(MANNSCHAFT_2), new String[][] { { "Zwei", "1", "", "" }, { "Zwei", "2", "", "" },
				{ "Zwei", "3", "", "" }, { "Zwei", "4", "x", "2" }, { "Zwei", "5", "x", "2" } });

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(datei(MANNSCHAFT_1), datei(MANNSCHAFT_2));

		assertThat(einlesen.hinweise()).isEmpty();
		assertThat(anwesende()).containsExactlyInAnyOrder("Eins 1", "Eins 2", "Eins 3", "Zwei 4", "Zwei 5");
		assertThat(teilnehmer("Eins 1").formation()).isEqualTo("1");
		assertThat(teilnehmer("Zwei 4").formation()).isEqualTo("2");
		assertThat(teilnehmer("Eins 3").formation()).isEmpty();
		assertThat(formationIstZahl(0)).as("Formation aus der Datei als Zahl").isTrue();
		assertThat(Lo.qi(XProtectable.class, teilnehmerBlatt()).isProtected()).as("ohne Turniermodus").isFalse();
	}

	@Test
	public void namenOhneRuecksichtAufGrossKleinschreibung() throws Exception {
		erstelleDateien();
		fuelleAus(datei(MANNSCHAFT_1), new String[][] { { " eins", "1 ", "x", "" } });

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(datei(MANNSCHAFT_1));

		assertThat(einlesen.hinweise()).isEmpty();
		assertThat(anwesende()).containsExactly("Eins 1");
	}

	@Test
	public void alsXlsxGespeichertMannschaftAusDerKopfzelle() throws Exception {
		erstelleDateien();
		Path datei = datei(MANNSCHAFT_2);
		fuelleAus(datei, new String[][] { { "Zwei", "1", "x", "" }, { "Zwei", "2", "x", "" } });
		Path xlsx = ohnePropertyAlsXlsx(datei, "2. MANNSCHAFT");

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(xlsx);

		assertThat(einlesen.hinweise()).isEmpty();
		assertThat(anwesende()).containsExactlyInAnyOrder("Zwei 1", "Zwei 2");
	}

	@Test
	public void ungueltigeDateienWerdenMitGrundUebersprungenDieGueltigeTrotzdemEingelesen() throws Exception {
		erstelleDateien();
		Path gueltig = datei(MANNSCHAFT_1);
		fuelleAus(gueltig, new String[][] { { "Eins", "1", "x", "" }, { "Eins", "2", "x", "" } });
		Path doppelt = datei(MANNSCHAFT_2);
		fuelleAus(doppelt, new String[][] { { "Zwei", "1", "x", "" }, { "Zwei", "1", "x", "" } });
		Path fremd = ordner.resolve("fremd.xlsx");
		Files.copy(ohnePropertyAlsXlsx(datei(MANNSCHAFT_1), "Fremde Mannschaft"), fremd);
		Path ohneMannschaft = ordner.resolve("ohne.xlsx");
		Files.copy(ohnePropertyAlsXlsx(datei(MANNSCHAFT_1), ""), ohneMannschaft);
		Path kaputt = ordner.resolve("kaputt.ods");
		Files.writeString(kaputt, "keine Tabelle");

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(gueltig, doppelt, fremd, ohneMannschaft, kaputt);

		assertThat(einlesen.hinweise()).containsExactlyInAnyOrder(
				I18n.get("training.einlesen.uebersprungen.doppelt", doppelt.getFileName(), "Zwei 1"),
				I18n.get("training.einlesen.uebersprungen.unbekannt", fremd.getFileName(), "Fremde Mannschaft"),
				I18n.get("training.einlesen.uebersprungen.keine.mannschaft", ohneMannschaft.getFileName()),
				I18n.get("training.einlesen.uebersprungen.fehler", kaputt.getFileName()));
		assertThat(anwesende()).as("nur die gültige Datei").containsExactlyInAnyOrder("Eins 1", "Eins 2");
	}

	@Test
	public void ohneGueltigeDateiBleibtDasBlattUnveraendert() throws Exception {
		erstelleDateien();
		markiereAlleAnwesend();
		Path kaputt = ordner.resolve("kaputt.ods");
		Files.writeString(kaputt, "keine Tabelle");

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(kaputt);

		assertThat(einlesen.hinweise()).hasSize(1);
		assertThat(anwesende()).hasSize(vereinsspieler().size());
	}

	@Test
	public void fehlenderNameBleibtUnveraendertUnbekannterWirdGemeldet() throws Exception {
		erstelleDateien();
		markiereAlleAnwesend();
		fuelleAus(datei(MANNSCHAFT_1), new String[][] { { "Eins", "1", "x", "" }, { "Eins", "2", "", "" },
				{ "Neu", "Ling", "x", "" } }, 6);

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(datei(MANNSCHAFT_1));

		assertThat(einlesen.hinweise()).containsExactly(
				I18n.get("training.einlesen.unbekannte.namen", datei(MANNSCHAFT_1).getFileName(), "Neu Ling"));
		assertThat(anwesende()).as("Eins 2 abgemeldet, die in der Datei fehlenden Eins 3–6 unverändert")
				.containsExactlyInAnyOrder("Eins 1", "Eins 3", "Eins 4", "Eins 5", "Eins 6", "Zwei 1", "Zwei 2",
						"Zwei 3", "Zwei 4", "Zwei 5", "Zwei 6");
	}

	@Test
	public void umgesetzterSpielerSpieltInSeinerNeuenMannschaft() throws Exception {
		erstelleDateien();
		XCell mannschaftZelle = zelle("Eins 1", TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT);
		XPropertySet gueltigkeit = Lo.qi(XPropertySet.class,
				Lo.qi(XPropertySet.class, mannschaftZelle).getPropertyValue("Validation"));
		assertThat(gueltigkeit.getPropertyValue("Type")).as("Auswahlliste").isEqualTo(ValidationType.LIST);

		// wie der Anwender im geschützten Blatt: umsetzen, anwesend, feste Formation mit Zwei 1
		mannschaftZelle.setFormula(MANNSCHAFT_2);
		zelle("Eins 1", TrainingTeilnehmerBlatt.SPALTE_ANWESEND).setFormula(TrainingTeilnehmerBlatt.ANWESEND_MARKE);
		zelle("Eins 1", TrainingTeilnehmerBlatt.SPALTE_FORMATION).setValue(1);
		fuelleAus(datei(MANNSCHAFT_1), new String[][] { { "Eins", "1", "", "" }, { "Eins", "2", "x", "" },
				{ "Eins", "3", "x", "" }, { "Eins", "4", "", "" }, { "Eins", "5", "", "" }, { "Eins", "6", "", "" } });
		fuelleAus(datei(MANNSCHAFT_2), new String[][] { { "Zwei", "1", "x", "1" }, { "Zwei", "2", "x", "" },
				{ "Zwei", "3", "x", "" }, { "Zwei", "4", "", "" }, { "Zwei", "5", "", "" }, { "Zwei", "6", "", "" } });

		TrainingSpielfuehrerDateienEinlesen einlesen = einlesen(datei(MANNSCHAFT_1), datei(MANNSCHAFT_2));

		assertThat(einlesen.hinweise()).containsExactly(I18n.get("training.einlesen.umgesetzte.namen",
				datei(MANNSCHAFT_1).getFileName(), "Eins 1 (" + MANNSCHAFT_2 + ")"));
		assertThat(teilnehmer("Eins 1")).as("weder alte noch neue Datei ändern ihn")
				.isEqualTo(new TrainingTeilnehmerZeile(MANNSCHAFT_2, "Eins", "1", true, "1", 1));
		List<TrainingTeilnehmerZeile> blatt = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc);
		assertThat(blatt).extracting(TrainingTeilnehmerZeile::mannschaft).as("nach Mannschaft geordnet")
				.containsExactly(MANNSCHAFT_1, MANNSCHAFT_1, MANNSCHAFT_1, MANNSCHAFT_1, MANNSCHAFT_1, MANNSCHAFT_2,
						MANNSCHAFT_2, MANNSCHAFT_2, MANNSCHAFT_2, MANNSCHAFT_2, MANNSCHAFT_2, MANNSCHAFT_2);
		assertThat(blatt.get(5).name()).as("am Anfang seiner neuen Mannschaft").isEqualTo("Eins 1");

		new TrainingRundeAuslosen(wkingSpreadsheet, TrainingRundeAuslosen.Modus.NAECHSTE_RUNDE).doRun();

		assertThat(auslosungsZeileMit("Eins 1")).as("feste Formation in der neuen Mannschaft").contains("Zwei 1");
	}

	@Test
	public void wunschgegnerAusDerDatei_alteDateiOhneSpaltenLaesstIhnStehen() throws Exception {
		erstelleDateien();
		Path datei = datei(MANNSCHAFT_1);
		TrainingWunschEintrag wunsch = new TrainingWunschEintrag(MANNSCHAFT_2, "1");
		setzeText(datei, TrainingSpielfuehrerDatei.SPALTE_WUNSCHGEGNER, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE,
				MANNSCHAFT_2);
		setzeText(datei, TrainingSpielfuehrerDatei.SPALTE_GEGNER_FORMATION, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE,
				"1");

		einlesen(datei);

		assertThat(teilnehmer("Eins 1").wunsch()).isEqualTo(wunsch);
		assertThat(teilnehmer("Eins 2").wunsch()).isEqualTo(TrainingWunschEintrag.LEER);

		// Datei einer älteren Plugin-Version: keine Wunschgegner-Spalten
		for (int spalte : new int[] { TrainingSpielfuehrerDatei.SPALTE_WUNSCHGEGNER,
				TrainingSpielfuehrerDatei.SPALTE_GEGNER_FORMATION }) {
			setzeText(datei, spalte, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE - 1, "");
			setzeText(datei, spalte, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE, "");
		}
		einlesen(datei);

		assertThat(teilnehmer("Eins 1").wunsch()).isEqualTo(wunsch);
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	private static List<TrainingTeilnehmerZeile> vereinsspieler() {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		for (int i = 1; i <= 6; i++) {
			zeilen.add(new TrainingTeilnehmerZeile(MANNSCHAFT_1, "Eins", String.valueOf(i), false, "", i));
		}
		for (int i = 1; i <= 6; i++) {
			zeilen.add(new TrainingTeilnehmerZeile(MANNSCHAFT_2, "Zwei", String.valueOf(i), false, "", 10 + i));
		}
		return zeilen;
	}

	/** Trainingstag vorbereiten und je Mannschaft eine Spielführer-Datei in einen frischen Ordner schreiben. */
	private void erstelleDateien() throws Exception {
		new TrainingTagVorbereiten(wkingSpreadsheet,
				new TrainingVorbereitung(5, "Boulefreunde Überherrn", List.of(11, 12), VEREINSMANNSCHAFTEN, vereinsspieler())).doRun();
		ordner = Files.createTempDirectory("ptm-training-einlesen");
		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner).doRun();
	}

	private Path datei(String mannschaft) {
		return ordner.resolve(TrainingSpielfuehrerDatei.dateiname(mannschaft));
	}

	private TrainingSpielfuehrerDateienEinlesen einlesen(Path... dateien) throws Exception {
		TrainingSpielfuehrerDateienEinlesen einlesen = new TrainingSpielfuehrerDateienEinlesen(wkingSpreadsheet,
				List.of(dateien));
		einlesen.doRun();
		return einlesen;
	}

	private void markiereAlleAnwesend() throws Exception {
		XSpreadsheet blatt = teilnehmerBlatt();
		TrainingTeilnehmerBlatt.schreibeDaten(new TrainingRundeAuslosen(wkingSpreadsheet, TrainingRundeAuslosen.Modus.NAECHSTE_RUNDE).blatt(blatt),
				vereinsspieler().stream().map(t -> t.mitAnwesenheit(true, "")).toList(), VEREINSMANNSCHAFTEN);
	}

	private XCell zelle(String name, int spalte) throws Exception {
		List<TrainingTeilnehmerZeile> blatt = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc);
		int index = blatt.indexOf(teilnehmer(name));
		return teilnehmerBlatt().getCellByPosition(spalte, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + index);
	}

	/** Die Texte der Zeile im Blatt der ersten Runde, in der {@code name} steht. */
	private List<String> auslosungsZeileMit(String name) throws Exception {
		XSpreadsheet auslosung = TrainingRunden.finde(doc, 1).orElseThrow();
		RangeData daten = RangeHelper.from(auslosung, doc, RangePosition.from(0, 0, 15, 60)).getDataFromRange();
		for (RowData zeile : daten) {
			List<String> texte = zeile.stream().map(zelle -> zelle.getStringVal() == null ? "" : zelle.getStringVal())
					.toList();
			if (texte.contains(name)) {
				return texte;
			}
		}
		return List.of();
	}

	private void setzeText(Path datei, int spalte, int zeile, String text) throws Exception {
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			erstesBlatt(dateiDok).getCellByPosition(spalte, zeile).setFormula(text);
			Lo.qi(XStorable.class, dateiDok).store();
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
	}

	private XSpreadsheet teilnehmerBlatt() {
		return TrainingTeilnehmerBlatt.finde(doc).orElseThrow();
	}

	private List<String> anwesende() {
		return TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc).stream()
				.filter(TrainingTeilnehmerZeile::anwesend).map(TrainingTeilnehmerZeile::name).toList();
	}

	private TrainingTeilnehmerZeile teilnehmer(String name) {
		return TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc).stream().filter(t -> t.name().equals(name))
				.findFirst().orElseThrow();
	}

	private boolean formationIstZahl(int datenzeile) throws Exception {
		XCell zelle = teilnehmerBlatt().getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_FORMATION,
				TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + datenzeile);
		return zelle.getType() == CellContentType.VALUE;
	}

	private void fuelleAus(Path datei, String[][] zeilen) throws Exception {
		fuelleAus(datei, zeilen, zeilen.length);
	}

	/**
	 * Simuliert den Spielführer: Vorname | Nachname | Anwesend | Formation der ersten Zeilen setzen, übrige
	 * {@code bisZeilen} leeren, speichern. Der Blattschutz wird aufgehoben, damit auch Namen änderbar sind.
	 */
	private void fuelleAus(Path datei, String[][] zeilen, int bisZeilen) throws Exception {
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			XSpreadsheet blatt = erstesBlatt(dateiDok);
			Lo.qi(XProtectable.class, blatt).unprotect("");
			RangeData daten = new RangeData();
			for (int index = 0; index < Math.max(zeilen.length, bisZeilen); index++) {
				RowData row = daten.addNewRow();
				for (int spalte = 0; spalte <= TrainingSpielfuehrerDatei.SPALTE_FORMATION; spalte++) {
					row.newString(index < zeilen.length ? zeilen[index][spalte] : "");
				}
			}
			RangeHelper.from(blatt, dateiDok, daten.getRangePosition(Position.from(TrainingSpielfuehrerDatei.SPALTE_VORNAME, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE)))
					.setDataInRange(daten);
			Lo.qi(XStorable.class, dateiDok).store();
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
	}

	/**
	 * Wie nach dem Bearbeiten in einem anderen Programm: Property entfernt, Kopfzelle „Mannschaft“ auf
	 * {@code kopfzelle} gesetzt, als XLSX gespeichert.
	 */
	private Path ohnePropertyAlsXlsx(Path datei, String kopfzelle) throws Exception {
		Path xlsx = Files.createTempFile(ordner, "spielfuehrer", ".xlsx");
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			XPropertyContainer eigene = Lo.qi(XDocumentPropertiesSupplier.class, dateiDok).getDocumentProperties()
					.getUserDefinedProperties();
			eigene.removeProperty(TrainingSpielfuehrerDatei.PROPERTY_MANNSCHAFT);
			XSpreadsheet blatt = erstesBlatt(dateiDok);
			Lo.qi(XProtectable.class, blatt).unprotect("");
			RangeData kopf = new RangeData();
			kopf.addNewRow().newString(kopfzelle);
			RangeHelper.from(blatt, dateiDok, RangePosition.from(TrainingSpielfuehrerDatei.SPALTE_MANNSCHAFT_WERT,
					TrainingSpielfuehrerDatei.ZEILE_MANNSCHAFT, TrainingSpielfuehrerDatei.SPALTE_MANNSCHAFT_WERT,
					TrainingSpielfuehrerDatei.ZEILE_MANNSCHAFT)).setDataInRange(kopf);
			PropertyValue filter = new PropertyValue();
			filter.Name = "FilterName";
			filter.Value = FILTER_XLSX;
			PropertyValue ueberschreiben = new PropertyValue();
			ueberschreiben.Name = "Overwrite";
			ueberschreiben.Value = Boolean.TRUE;
			Lo.qi(XStorable.class, dateiDok).storeToURL(xlsx.toUri().toURL().toExternalForm(),
					new PropertyValue[] { filter, ueberschreiben });
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
		return xlsx;
	}

	private XSpreadsheetDocument oeffneVersteckt(Path datei) throws Exception {
		PropertyValue versteckt = new PropertyValue();
		versteckt.Name = "Hidden";
		versteckt.Value = Boolean.TRUE;
		XComponent komponente = loader.loadComponentFromURL(datei.toUri().toURL().toExternalForm(), "_blank", 0,
				new PropertyValue[] { versteckt });
		return Lo.qi(XSpreadsheetDocument.class, komponente);
	}

	private static XSpreadsheet erstesBlatt(XSpreadsheetDocument dokument) throws Exception {
		return Lo.qi(XSpreadsheet.class, Lo.qi(XIndexAccess.class, dokument.getSheets()).getByIndex(0));
	}
}
