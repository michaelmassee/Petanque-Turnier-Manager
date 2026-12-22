/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.document.XDocumentPropertiesSupplier;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSheetCondition;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;

/**
 * „Spielführer-Dateien erstellen“ im echten Calc: eine Datei je Mannschaft mit ihren Spielern, keine für Gäste,
 * Auswahl der Formation passend zur Mannschaftsgröße, sichere Dateinamen und die Rückfrage vor dem Überschreiben.
 */
public class TrainingSpielfuehrerDateienErstellenUITest extends BaseCalcUITest {

	private static final String GROSSE_MANNSCHAFT = "1. Mannschaft";
	/** Enthält Zeichen, die in Dateinamen nicht erlaubt sind. */
	private static final String KLEINE_MANNSCHAFT = "Damen 1/2: Mix?";
	private static final String UEBERSCHRIEBEN_MARKE = "alte Datei";
	private static final List<String> VEREINSMANNSCHAFTEN = List.of(GROSSE_MANNSCHAFT, KLEINE_MANNSCHAFT);

	private Path ordner;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		try {
			ordner = Files.createTempDirectory("ptm-training-erstellen");
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@AfterEach
	public void aufraeumen() throws Exception {
		try (Stream<Path> dateien = Files.list(ordner)) {
			for (Path datei : dateien.toList()) {
				Files.deleteIfExists(datei);
			}
		}
		Files.deleteIfExists(ordner);
	}

	@Test
	public void eineDateiJeMannschaftMitIhrenSpielernKeineFuerGaeste() throws Exception {
		vorbereiten(teilnehmerMitGast());

		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> true).doRun();

		try (Stream<Path> dateien = Files.list(ordner)) {
			assertThat(dateien.map(d -> d.getFileName().toString()).toList()).containsExactlyInAnyOrder(
					TrainingSpielfuehrerDatei.dateiname(GROSSE_MANNSCHAFT),
					TrainingSpielfuehrerDatei.dateiname(KLEINE_MANNSCHAFT));
		}
		TrainingSpielfuehrerDatei.Inhalt gross = lese(GROSSE_MANNSCHAFT);
		assertThat(gross.mannschaft()).isEqualTo(GROSSE_MANNSCHAFT);
		assertThat(gross.zeilen()).extracting(TrainingDateiZeile::name).containsExactly("Anna Arm", "Bert Bach",
				"Carl Cord", "Dora Dach", "Emil Eck", "Fritz Fuchs");
		assertThat(gross.zeilen()).allSatisfy(zeile -> {
			assertThat(zeile.anwesend()).as("Anwesend leer").isFalse();
			assertThat(zeile.formation()).as("Formation leer").isEmpty();
			assertThat(zeile.wunsch()).as("Wunschgegner leer").contains(TrainingWunschEintrag.LEER);
		});
		assertThat(lese(KLEINE_MANNSCHAFT).zeilen()).extracting(TrainingDateiZeile::name)
				.containsExactly("Gabi Gans", "Hans Hut");
	}

	@Test
	public void mannschaftStehtAlsPropertyUndInDerKopfzelle() throws Exception {
		vorbereiten(teilnehmerMitGast());

		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> true).doRun();

		XSpreadsheetDocument datei = oeffneVersteckt(datei(KLEINE_MANNSCHAFT));
		try {
			XPropertySet eigene = Lo.qi(XPropertySet.class, Lo.qi(XDocumentPropertiesSupplier.class, datei)
					.getDocumentProperties().getUserDefinedProperties());
			assertThat(eigene.getPropertyValue(TrainingSpielfuehrerDatei.PROPERTY_MANNSCHAFT))
					.isEqualTo(KLEINE_MANNSCHAFT);
			assertThat(sheetHlp.getTextFromCell(erstesBlatt(datei), Position.from(
					TrainingSpielfuehrerDatei.SPALTE_MANNSCHAFT_WERT, TrainingSpielfuehrerDatei.ZEILE_MANNSCHAFT)))
					.isEqualTo(KLEINE_MANNSCHAFT);
			assertThat(sheetHlp.getTextFromCell(erstesBlatt(datei), Position.from(
					TrainingSpielfuehrerDatei.SPALTE_NACHNAME, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE - 1)))
					.isEqualTo(I18n.get("column.header.nachname"));
		} finally {
			OfficeDocumentHelper.closeDoc(datei);
		}
	}

	@Test
	public void dateinameOhneUnerlaubteZeichen() {
		assertThat(TrainingSpielfuehrerDatei.dateiname(KLEINE_MANNSCHAFT)).doesNotContain("/", ":", "?")
				.endsWith(TrainingSpielfuehrerDatei.ENDUNG);
	}

	@Test
	public void auswahllistenPassenZurMannschaftsgroesseUndZuDenGegnern() throws Exception {
		vorbereiten(teilnehmerMitGast());

		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> true).doRun();

		assertThat(formationsAuswahl(GROSSE_MANNSCHAFT)).as("6 Spieler").containsExactly("1", "2", "3");
		assertThat(formationsAuswahl(KLEINE_MANNSCHAFT)).as("2 Spieler").containsExactly("1");
		assertThat(auswahl(KLEINE_MANNSCHAFT, TrainingSpielfuehrerDatei.SPALTE_WUNSCHGEGNER)).containsExactly(
				"\"" + GROSSE_MANNSCHAFT + "\"", "\"" + KLEINE_MANNSCHAFT + "\"",
				"\"" + TrainingTeilnehmerZeile.gastBezeichnung() + "\"");
		assertThat(auswahl(KLEINE_MANNSCHAFT, TrainingSpielfuehrerDatei.SPALTE_GEGNER_FORMATION)).as("9 Teilnehmer")
				.containsExactly("1", "2", "3", "4");
	}

	@Test
	public void vorhandeneDateienNurNachJa() throws Exception {
		vorbereiten(teilnehmerMitGast());
		Path vorhanden = datei(GROSSE_MANNSCHAFT);
		Files.writeString(vorhanden, UEBERSCHRIEBEN_MARKE);
		AtomicLong gefragt = new AtomicLong();

		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> {
			gefragt.set(vorhandene);
			return false;
		}).doRun();

		assertThat(gefragt).as("eine gemeinsame Rückfrage für die vorhandene Datei").hasValue(1);
		assertThat(Files.readString(vorhanden)).as("Nein: nichts überschrieben").isEqualTo(UEBERSCHRIEBEN_MARKE);
		assertThat(datei(KLEINE_MANNSCHAFT)).as("Nein: auch die neue Datei nicht geschrieben").doesNotExist();

		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> true).doRun();

		assertThat(lese(GROSSE_MANNSCHAFT).zeilen()).as("Ja: überschrieben").hasSize(6);
		assertThat(datei(KLEINE_MANNSCHAFT)).exists();
	}

	@Test
	public void ohneMannschaftBrichtMitMeldungAb() throws Exception {
		vorbereiten(List.of(gast("Gerd", "Gast"), gast("Gina", "Gast")));

		assertThatThrownBy(
				() -> new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner, vorhandene -> true).doRun())
				.isInstanceOf(GenerateException.class)
				.hasMessage(I18n.get("training.fehler.keine.mannschaften", SheetNamen.trainingTeilnehmer()));
		try (Stream<Path> dateien = Files.list(ordner)) {
			assertThat(dateien).isEmpty();
		}
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	private static List<TrainingTeilnehmerZeile> teilnehmerMitGast() {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		int nr = 1;
		for (String[] name : new String[][] { { "Anna", "Arm" }, { "Bert", "Bach" }, { "Carl", "Cord" },
				{ "Dora", "Dach" }, { "Emil", "Eck" }, { "Fritz", "Fuchs" } }) {
			zeilen.add(new TrainingTeilnehmerZeile(GROSSE_MANNSCHAFT, name[0], name[1], false, "", nr++));
		}
		zeilen.add(new TrainingTeilnehmerZeile(KLEINE_MANNSCHAFT, "Gabi", "Gans", false, "", nr++));
		zeilen.add(new TrainingTeilnehmerZeile(KLEINE_MANNSCHAFT, "Hans", "Hut", false, "", nr++));
		zeilen.add(gast("Gerd", "Gast"));
		return zeilen;
	}

	private static TrainingTeilnehmerZeile gast(String vorname, String nachname) {
		return new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), vorname, nachname, true, "",
				90 + vorname.length());
	}

	private void vorbereiten(List<TrainingTeilnehmerZeile> zeilen) throws GenerateException {
		new TrainingTagVorbereiten(wkingSpreadsheet,
				new TrainingVorbereitung(5, "Boulefreunde Überherrn", List.of(11, 12), VEREINSMANNSCHAFTEN, zeilen)).doRun();
	}

	private Path datei(String mannschaft) {
		return ordner.resolve(TrainingSpielfuehrerDatei.dateiname(mannschaft));
	}

	private TrainingSpielfuehrerDatei.Inhalt lese(String mannschaft) {
		return TrainingSpielfuehrerDatei.lese(wkingSpreadsheet.getxContext(), datei(mannschaft)).orElseThrow();
	}

	/** Werte der Auswahlliste in der ersten Formationszelle, z.&nbsp;B. aus {@code {1;2;3}}. */
	private List<String> formationsAuswahl(String mannschaft) throws Exception {
		return auswahl(mannschaft, TrainingSpielfuehrerDatei.SPALTE_FORMATION);
	}

	private List<String> auswahl(String mannschaft, int spalte) throws Exception {
		XSpreadsheetDocument datei = oeffneVersteckt(datei(mannschaft));
		try {
			XPropertySet zelle = Lo.qi(XPropertySet.class, erstesBlatt(datei).getCellByPosition(
					spalte, TrainingSpielfuehrerDatei.ERSTE_DATENZEILE));
			String liste = Lo.qi(XSheetCondition.class, zelle.getPropertyValue("Validation")).getFormula1();
			return Arrays.stream(liste.replaceAll("[{}]", "").split("[;,|]")).map(String::strip).toList();
		} finally {
			OfficeDocumentHelper.closeDoc(datei);
		}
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
