/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.container.XNameAccess;
import com.sun.star.frame.XStorable;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.ValidationAlertStyle;
import com.sun.star.sheet.ValidationType;
import com.sun.star.sheet.XHeaderFooterContent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.table.CellContentType;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.XCell;
import com.sun.star.table.XCellRange;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.util.CellProtection;
import com.sun.star.util.XMergeable;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.FehlerregelAuswertung;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.toolbar.TurnierModus;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;
import de.petanqueturniermanager.webserver.SheetResolverFactory;
import de.petanqueturniermanager.webserver.TabelleModel;
import de.petanqueturniermanager.webserver.TabellenMapper;
import de.petanqueturniermanager.webserver.ZelleModel;

/**
 * Ablauf des Menüs „Training“ im echten Calc: Trainingstag aus der Spieler-DB vorbereiten (die DB-Abfrage selbst
 * liefert hier der Test), Spielführer-Dateien erstellen, ausgefüllt einlesen, Gäste übernehmen und auslosen.
 */
public class TrainingUITest extends BaseCalcUITest {

	private static final String MANNSCHAFT_1 = "1. Mannschaft";
	private static final String MANNSCHAFT_2 = "2. Mannschaft";
	private static final List<String> VEREINSMANNSCHAFTEN = List.of(MANNSCHAFT_1, MANNSCHAFT_2);
	/** Zeile der ersten Spielerzeile in der Spielführer-Datei (0-basiert). */
	private static final int DATEI_ERSTE_DATENZEILE = 4;
	/** Zeile des Bedienhinweises in der Spielführer-Datei (0-basiert). */
	private static final int DATEI_ZEILE_HINWEIS = 1;
	/** Spalten der Spielführer-Datei: Vorname | Nachname | Anwesend | Formation. */
	private static final int DATEI_SPALTE_ANWESEND = 2;
	private static final int DATEI_SPALTE_FORMATION = 3;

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
	public void vorbereitenBautGeschuetztesTeilnehmerBlattAusDerDb() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = vereinsspieler();
		vorbereiten(zeilen);

		assertThat(docPropHelper.getTurnierSystemAusDocument()).isEqualTo(TurnierSystem.TRAINING);
		assertThat(docPropHelper.getIntProperty(TrainingTagVorbereiten.PROPERTY_VEREIN, 0)).isEqualTo(5);
		assertThat(docPropHelper.getStringProperty(TrainingTagVorbereiten.PROPERTY_MANNSCHAFTEN, ""))
				.isEqualTo("11,12");
		XSpreadsheet blatt = teilnehmerBlatt();
		assertThat(TrainingTeilnehmerBlatt.lese(blatt, doc)).isEqualTo(zeilen);
		assertThat(sheetHlp.getTextFromCell(blatt,
				Position.from(TrainingTeilnehmerBlatt.SPALTE_VORNAME, TrainingTeilnehmerBlatt.ERSTE_KOPFZEILE)))
				.isEqualTo(I18n.get("column.header.vorname"));
		assertThat(sheetHlp.getTextFromCell(blatt,
				Position.from(TrainingTeilnehmerBlatt.SPALTE_NACHNAME, TrainingTeilnehmerBlatt.ERSTE_KOPFZEILE)))
				.isEqualTo(I18n.get("column.header.nachname"));
		assertThat(Lo.qi(XMergeable.class, blatt.getCellRangeByPosition(TrainingTeilnehmerBlatt.SPALTE_VORNAME,
				TrainingTeilnehmerBlatt.ERSTE_KOPFZEILE, TrainingTeilnehmerBlatt.SPALTE_VORNAME,
				TrainingTeilnehmerBlatt.ZWEITE_KOPFZEILE)).getIsMerged()).as("Kopf über zwei Zeilen").isTrue();
		assertThat(kopfzeileMitte(blatt)).as("Titel in der Kopfzeile der Seitenvorlage")
				.contains("Boulefreunde Überherrn");
		assertThat(Lo.qi(XProtectable.class, blatt).isProtected()).as("ohne Turniermodus").isFalse();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_VORNAME)).isTrue();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_NACHNAME)).isTrue();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_ANWESEND)).isFalse();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION)).isFalse();
		assertThat(gueltigkeitsTyp(blatt, TrainingTeilnehmerBlatt.SPALTE_ANWESEND)).isEqualTo(ValidationType.LIST);
		assertThat(gueltigkeitsTyp(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION)).isEqualTo(ValidationType.LIST);
		assertThat(spalteSichtbar(blatt, TrainingTeilnehmerBlatt.SPALTE_SPIELER_NR)).isFalse();
		for (int spalte : new int[] { TrainingTeilnehmerBlatt.SPALTE_ANWESEND,
				TrainingTeilnehmerBlatt.SPALTE_FORMATION }) {
			assertThat(zelle(blatt, spalte, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE).getPropertyValue("HoriJustify"))
					.as("zentriert").isEqualTo(CellHoriJustify.CENTER);
		}
	}

	@Test
	public void doppelteVorUndNachnamenWieInDerMeldelisteRot() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>(vereinsspieler());
		zeilen.add(new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), "Eins", "1", true, "", 99));
		vorbereiten(zeilen);

		XSpreadsheet blatt = teilnehmerBlatt();
		int erste = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		int doppelt = erste + zeilen.size() - 1;
		for (int spalte : new int[] { TrainingTeilnehmerBlatt.SPALTE_VORNAME, TrainingTeilnehmerBlatt.SPALTE_NACHNAME }) {
			assertThat(FehlerregelAuswertung.greift(blatt, spalte, erste)).as("„Eins 1“ doppelt").isTrue();
			assertThat(FehlerregelAuswertung.greift(blatt, spalte, doppelt)).as("Gast „Eins 1“ doppelt").isTrue();
			assertThat(FehlerregelAuswertung.greift(blatt, spalte, erste + 1)).as("„Eins 2“ eindeutig").isFalse();
		}
	}

	@Test
	public void formationMitMehrAlsDreiAnwesendenRotMitHinweis() throws Exception {
		// Mannschaft 1: alle 6 anwesend in Formation 1 → zu groß; Mannschaft 2: 3 anwesend in Formation 1 → gültig
		List<TrainingTeilnehmerZeile> spieler = vereinsspieler();
		List<TrainingTeilnehmerZeile> gemischt = new ArrayList<>();
		for (int index = 0; index < spieler.size(); index++) {
			boolean inFormation = spieler.get(index).gehoertZu(MANNSCHAFT_1) || index < 9;
			gemischt.add(spieler.get(index).mitAnwesenheit(inFormation, inFormation ? "1" : ""));
		}
		vorbereiten(gemischt);

		XSpreadsheet blatt = teilnehmerBlatt();
		int ersteZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		int zweiteMannschaft = ersteZeile + 6;
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION, ersteZeile))
				.as("6 Anwesende in Formation 1").isTrue();
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION, zweiteMannschaft))
				.as("3 Anwesende in Formation 1").isFalse();
		recalcAll();
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingTeilnehmerBlatt.SPALTE_HINWEIS, ersteZeile)))
				.isEqualTo(I18n.get("training.hinweis.formation.zu.gross", "1", 6,
						TrainingTeilnehmerBlatt.MAX_SPIELER_JE_FORMATION));
		assertThat(sheetHlp.getTextFromCell(blatt,
				Position.from(TrainingTeilnehmerBlatt.SPALTE_HINWEIS, zweiteMannschaft))).isEmpty();
		assertThatThrownBy(() -> new TrainingAuslosen(wkingSpreadsheet).doRun())
				.isInstanceOf(GenerateException.class).hasMessageContaining(MANNSCHAFT_1)
				.hasMessageContaining(SheetNamen.trainingTeilnehmer());
	}

	@Test
	public void editierfarbeUndAuswahlNurInDenBelegtenZeilen() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = vereinsspieler();
		vorbereiten(zeilen);

		XSpreadsheet blatt = teilnehmerBlatt();
		int letzteZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + zeilen.size() - 1;
		int darunter = letzteZeile + 1;
		for (int spalte : new int[] { TrainingTeilnehmerBlatt.SPALTE_ANWESEND,
				TrainingTeilnehmerBlatt.SPALTE_FORMATION }) {
			assertThat(anzahlBedingteFormate(blatt, spalte, letzteZeile)).as("Editierfarbe in der letzten Zeile")
					.isPositive();
			assertThat(anzahlBedingteFormate(blatt, spalte, darunter)).as("keine Editierfarbe unter den Daten")
					.isZero();
			assertThat(gesperrt(blatt, spalte, darunter)).as("unter den Daten gesperrt").isTrue();
		}
		assertThat(gueltigkeitsTyp(blatt, TrainingTeilnehmerBlatt.SPALTE_ANWESEND, darunter))
				.as("keine Auswahlliste unter den Daten").isEqualTo(ValidationType.ANY);
		assertThat(gueltigkeitsTyp(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION, darunter))
				.as("keine Formation-Auswahl unter den Daten").isEqualTo(ValidationType.ANY);
	}

	@Test
	public void neuerTrainingstagLoeschtAnwesenheitGaesteUndAuslosung() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		new TrainingGaesteUebernehmen(wkingSpreadsheet).uebernehme(List.of(new TrainingDbEintrag(99, "Gerd", "Gast", "")));
		new TrainingAuslosen(wkingSpreadsheet).doRun();
		assertThat(auslosungsBlattVorhanden()).isTrue();

		vorbereiten(vereinsspieler());

		assertThat(TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc)).isEqualTo(vereinsspieler());
		assertThat(auslosungsBlattVorhanden()).isFalse();
	}

	@Test
	public void fremdesBlattTeilnehmerWirdNurNachRueckfrageErsetztNichtWeiterverwendet() throws Exception {
		XSpreadsheet fremd = sheetHlp.newIfNotExist(SheetNamen.trainingTeilnehmer(), (short) 0);
		setzeText(fremd, 20, 40, "eigene Notiz");

		// Im Test beantwortet die MessageBox die Überschreib-Rückfrage mit Ja.
		vorbereiten(vereinsspieler());

		XSpreadsheet blatt = teilnehmerBlatt();
		assertThat(TrainingTeilnehmerBlatt.lese(blatt, doc)).isEqualTo(vereinsspieler());
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(20, 40)))
				.as("fremdes Blatt ersetzt, nicht weiterverwendet").isEmpty();
	}

	@Test
	public void spielfuehrerDateiAusfuellenEinlesenGaesteUndAuslosen() throws Exception {
		vorbereiten(vereinsspieler());

		ordner = Files.createTempDirectory("ptm-training");
		new TrainingSpielfuehrerDateienErstellen(wkingSpreadsheet, ordner).doRun();
		Path datei1 = ordner.resolve(TrainingSpielfuehrerDatei.dateiname(MANNSCHAFT_1));
		assertThat(ordner.resolve(TrainingSpielfuehrerDatei.dateiname(MANNSCHAFT_2))).exists();
		try (Stream<Path> dateien = Files.list(ordner)) {
			assertThat(dateien.count()).as("eine Datei je Mannschaft").isEqualTo(2);
		}
		assertThat(dateiGeschuetzt(datei1)).as("Spielführer-Datei ohne Blattschutz").isFalse();
		pruefeDateiFormat(datei1, 6);

		// Spielführer der 1. Mannschaft: 4 anwesend, Eins 1 + Eins 2 fest zusammen, ein Name ohne DB-Eintrag
		fuelleDateiAus(datei1, new String[][] { { "Eins", "1", "x", "1" }, { "Eins", "2", "x", "1" },
				{ "Eins", "3", "x", "" }, { "Eins", "4", "", "" }, { "Eins", "5", "", "" }, { "Eins", "6", "x", "" },
				{ "Neu", "Ling", "x", "" } });
		new TrainingSpielfuehrerDateienEinlesen(wkingSpreadsheet, List.of(datei1)).doRun();

		List<TrainingTeilnehmerZeile> nachEinlesen = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc);
		int zeileEins1 = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		assertThat(Lo.qi(XCell.class, teilnehmerBlatt().getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_FORMATION,
				zeileEins1)).getType()).as("Formation als Zahl zurückgeschrieben").isEqualTo(CellContentType.VALUE);
		assertThat(nachEinlesen).as("unbekannter Name wird nicht übernommen").hasSize(12);
		assertThat(nachEinlesen).filteredOn(t -> t.gehoertZu(MANNSCHAFT_1) && t.anwesend())
				.extracting(TrainingTeilnehmerZeile::name)
				.containsExactlyInAnyOrder("Eins 1", "Eins 2", "Eins 3", "Eins 6");

		markiereMannschaftAnwesend(MANNSCHAFT_2);
		new TrainingGaesteUebernehmen(wkingSpreadsheet).uebernehme(List.of(new TrainingDbEintrag(99, "Gast", "A", "")));
		assertThat(TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc)).last()
				.isEqualTo(new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), "Gast", "A", true, "",
						99));

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		assertThat(ausgeloste()).containsExactlyInAnyOrder("Eins 1", "Eins 2", "Eins 3", "Eins 6",
				"Zwei 1", "Zwei 2", "Zwei 3", "Zwei 4", "Zwei 5", "Zwei 6", "Gast A");
		assertThat(Lo.qi(XProtectable.class, teilnehmerBlatt()).isProtected()).as("ohne Turniermodus").isFalse();
	}

	@Test
	public void auslosungImLayoutDerSpielrundeMitBahnUndAnwurf() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);
		new TrainingKonfigurationSheet(wkingSpreadsheet).setAnwurfAuslosen(true);

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet blatt = auslosungsBlatt();
		List<RowData> spiele = spielzeilen();
		assertThat(spiele).as("12 Spieler ergeben 3 Spiele").hasSize(3);
		for (int index = 0; index < spiele.size(); index++) {
			RowData zeile = spiele.get(index);
			assertThat(zeile.get(TrainingAuslosen.SPALTE_BAHN).getIntVal(0)).as("Bahn durchnummeriert")
					.isEqualTo(index + 1);
			assertThat(text(zeile, TrainingAuslosen.SPALTE_ANWURF)).as("Anwurf").isIn("A", "B");
		}
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.SPALTE_ANWURF,
				TrainingAuslosen.ZEILE_TITEL))).isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.SPALTE_ANWURF)).as("Anwurf-Spalte sichtbar").isTrue();
		for (int spalte = TrainingAuslosen.SPALTE_BAHN; spalte <= TrainingAuslosen.LETZTE_SPALTE; spalte++) {
			assertThat(zelle(blatt, spalte, TrainingAuslosen.ERSTE_SPIELZEILE).getPropertyValue("HoriJustify"))
					.as("Spalte %d zentriert", spalte).isEqualTo(CellHoriJustify.CENTER);
		}
	}

	@Test
	public void zweiSpieleUntereinanderMitDenselbenFormationenUndSeitenumbruch() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet blatt = auslosungsBlatt();
		int spieleJeBlock = spielzeilen().size();
		assertThat(spieleJeBlock).as("12 Spieler ergeben 3 Spiele").isEqualTo(3);
		int titelSpiel2 = TrainingAuslosen.ERSTE_SPIELZEILE + spieleJeBlock + 1;
		int ersteZeileSpiel2 = titelSpiel2 + (TrainingAuslosen.ERSTE_SPIELZEILE - TrainingAuslosen.ZEILE_TITEL);
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_A,
				TrainingAuslosen.ZEILE_TITEL))).endsWith("1");
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_A, titelSpiel2)))
				.endsWith("2");
		assertThat(sheetHlp.getRowPropertySet(blatt, titelSpiel2).getPropertyValue("IsStartOfNewPage"))
				.as("Spiel 2 beginnt auf einer neuen Seite").isEqualTo(true);

		List<RowData> spiel2 = spielzeilen(ersteZeileSpiel2);
		assertThat(spiel2).hasSize(spieleJeBlock);
		assertThat(formationenAus(spiel2)).as("dieselben Formationen")
				.containsExactlyInAnyOrderElementsOf(formationenAus(spielzeilen()));
		assertThat(spiel2).extracting(zeile -> zeile.get(TrainingAuslosen.SPALTE_BAHN).getIntVal(0))
				.as("Bahnen je Spiel neu").containsExactly(1, 2, 3);
		for (int zeile : new int[] { TrainingAuslosen.ERSTE_SPIELZEILE, ersteZeileSpiel2 }) {
			assertThat(FehlerregelAuswertung.greift(blatt, TrainingAuslosen.SPALTE_BAHN, zeile))
					.as("dieselbe Bahn in einem anderen Spiel ist nicht doppelt").isFalse();
		}
	}

	@Test
	public void nurDoublettenBlendetDieSpalteDesDrittenSpielersAus() throws Exception {
		vorbereiten(ersteAnwesend(8));

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		assertThat(formationenAus(spielzeilen())).as("8 Spieler ergeben nur Doubletten").hasSize(4)
				.allSatisfy(formation -> assertThat(formation).hasSize(TrainingFormation.DOUBLETTE));
		XSpreadsheet blatt = auslosungsBlatt();
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.ERSTE_SPALTE_B - 1)).as("dritter Spieler A").isFalse();
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.LETZTE_SPALTE)).as("dritter Spieler B").isFalse();
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.ERSTE_SPALTE_B)).as("erster Spieler B").isTrue();
	}

	@Test
	public void mitTriplettenBleibtDieSpalteDesDrittenSpielersSichtbar() throws Exception {
		vorbereiten(ersteAnwesend(10));

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		assertThat(formationenAus(spielzeilen())).as("10 Spieler ergeben Tripletten")
				.anySatisfy(formation -> assertThat(formation).hasSize(TrainingFormation.TRIPLETTE));
		XSpreadsheet blatt = auslosungsBlatt();
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.ERSTE_SPALTE_B - 1)).as("dritter Spieler A").isTrue();
		assertThat(spalteSichtbar(blatt, TrainingAuslosen.LETZTE_SPALTE)).as("dritter Spieler B").isTrue();
	}

	/** Vereinsspieler, die ersten {@code anzahl} davon anwesend. */
	private static List<TrainingTeilnehmerZeile> ersteAnwesend(int anzahl) {
		List<TrainingTeilnehmerZeile> zeilen = vereinsspieler();
		return IntStream.range(0, zeilen.size())
				.mapToObj(index -> index < anzahl ? zeilen.get(index).mitAnwesenheit(true, "") : zeilen.get(index))
				.toList();
	}

	@Test
	public void webserverZeigtDieGanzeAuslosungMitAllenSpielen() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);
		new TrainingAuslosen(wkingSpreadsheet).doRun();

		for (String rolle : List.of("TRAINING_AUSLOSUNG", "AKTUELLE_SPIELRUNDE")) {
			XSpreadsheet blatt = SheetResolverFactory.erstellen(rolle).resolve(wkingSpreadsheet).orElseThrow();
			assertThat(SheetHelper.istGleichesBlatt(blatt, auslosungsBlatt())).as(rolle).isTrue();

			TabelleModel tabelle = new TabellenMapper().map(blatt, doc);
			List<String> werte = tabelle.getZellen().values().stream().map(ZelleModel::wert).filter(Objects::nonNull)
					.toList();
			assertThat(werte).as(rolle).anyMatch(w -> w.endsWith(" 1")).anyMatch(w -> w.endsWith(" 2"));
			List<String> namen = werte.stream().filter(w -> w.startsWith("Eins ") || w.startsWith("Zwei ")).toList();
			assertThat(namen).as("%s: jeder Spieler in beiden Spielen", rolle).hasSize(24);
		}
	}

	@Test
	public void spielerInSpiel1TauschenGiltInAllenSpielen() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);
		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet blatt = auslosungsBlatt();
		assertThat(Lo.qi(XProtectable.class, blatt).isProtected()).as("ohne Turniermodus").isFalse();
		int erste = TrainingAuslosen.ERSTE_SPIELZEILE;
		int spieleJeBlock = spielzeilen().size();
		int ersteZeileSpiel2 = erste + spieleJeBlock + 1 + (erste - TrainingAuslosen.ZEILE_TITEL);
		assertThat(gesperrt(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste)).as("Spiel 1 editierbar").isFalse();
		assertThat(gesperrt(blatt, TrainingAuslosen.LETZTE_SPALTE, erste)).as("dritte Zelle frei für Zuspätkommer")
				.isFalse();
		assertThat(gesperrt(blatt, TrainingAuslosen.ERSTE_SPALTE_A, ersteZeileSpiel2)).as("Spiel 2 gesperrt").isTrue();
		assertThat(Lo.qi(XCell.class, blatt.getCellByPosition(TrainingAuslosen.ERSTE_SPALTE_A, ersteZeileSpiel2))
				.getFormula()).as("Spiel 2 verweist auf Spiel 1").startsWith("=");
		XPropertySet gueltigkeit = Lo.qi(XPropertySet.class,
				zelle(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste).getPropertyValue("Validation"));
		assertThat(gueltigkeit.getPropertyValue("Type")).isEqualTo(ValidationType.LIST);
		assertThat(gueltigkeit.getPropertyValue("ErrorAlertStyle")).as("fremde Namen nur mit Warnung")
				.isEqualTo(ValidationAlertStyle.WARNING);

		// erster Spieler von A mit erstem Spieler von B tauschen
		String spielerA = sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_A, erste));
		String spielerB = sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_B, erste));
		setzeText(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste, spielerB);
		setzeText(blatt, TrainingAuslosen.ERSTE_SPALTE_B, erste, spielerA);
		recalcAll();

		List<List<String>> spiel1 = formationenAus(spielzeilen());
		assertThat(formationenAus(spielzeilen(ersteZeileSpiel2))).containsExactlyInAnyOrderElementsOf(spiel1);
		assertThat(spiel1).anyMatch(f -> f.contains(spielerB) && !f.contains(spielerA));
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste)).isFalse();
		assertThat(nichtEingeteilt(blatt, ersteZeileSpiel2 + spieleJeBlock + 1)).isEmpty();
	}

	@Test
	public void doppeltEingetragenWirdRotUndDerFehlendeStehtUnterDerBilanz() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);
		new TrainingKonfigurationSheet(wkingSpreadsheet).setAnzahlSpiele(1);
		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet blatt = auslosungsBlatt();
		int erste = TrainingAuslosen.ERSTE_SPIELZEILE;
		String verdraengt = sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_B, erste));
		String doppelt = sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.ERSTE_SPALTE_A, erste));
		setzeText(blatt, TrainingAuslosen.ERSTE_SPALTE_B, erste, doppelt);
		recalcAll();

		assertThat(FehlerregelAuswertung.greift(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste)).isTrue();
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingAuslosen.ERSTE_SPALTE_B, erste)).isTrue();
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingAuslosen.ERSTE_SPALTE_A, erste + 1)).isFalse();
		assertThat(nichtEingeteilt(blatt, erste + spielzeilen().size() + 1)).endsWith(verdraengt);
	}

	@Test
	public void turniermodusSchuetztTeilnehmerUndAuslosungBisAufDieEingabezellen() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);
		markiereMannschaftAnwesend(MANNSCHAFT_2);
		TurnierModus.get().setAktivForTest(true);
		try {
			try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.TRAINING, wkingSpreadsheet)) {
				new TrainingAuslosen(wkingSpreadsheet).doRun();
			}
			XSpreadsheet teilnehmer = teilnehmerBlatt();
			XSpreadsheet auslosung = auslosungsBlatt();
			assertThat(Lo.qi(XProtectable.class, teilnehmer).isProtected()).as("Teilnehmer").isTrue();
			assertThat(Lo.qi(XProtectable.class, auslosung).isProtected()).as("Auslosung").isTrue();
			assertThat(gesperrt(teilnehmer, TrainingTeilnehmerBlatt.SPALTE_NACHNAME)).isTrue();
			assertThat(gesperrt(teilnehmer, TrainingTeilnehmerBlatt.SPALTE_ANWESEND)).isFalse();
			int erste = TrainingAuslosen.ERSTE_SPIELZEILE;
			int ersteZeileSpiel2 = erste + spielzeilen().size() + 1 + (erste - TrainingAuslosen.ZEILE_TITEL);
			assertThat(gesperrt(auslosung, TrainingAuslosen.ERSTE_SPALTE_A, erste)).as("Spiel 1").isFalse();
			assertThat(gesperrt(auslosung, TrainingAuslosen.ERSTE_SPALTE_A, ersteZeileSpiel2)).as("Spiel 2").isTrue();

			// Checkin und Gäste schreiben im Turniermodus, danach ist wieder alles geschützt
			try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.TRAINING, wkingSpreadsheet)) {
				new TrainingTeilnehmerAktualisieren(wkingSpreadsheet).doRun();
			}
			new TrainingGaesteUebernehmen(wkingSpreadsheet).uebernehme(List.of(new TrainingDbEintrag(99, "Gast", "A", "")));
			assertThat(TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc)).extracting(TrainingTeilnehmerZeile::name)
					.contains("Gast A");
			assertThat(Lo.qi(XProtectable.class, teilnehmerBlatt()).isProtected()).as("nach Gast").isTrue();
		} finally {
			BlattschutzManager.get().entsperren(TrainingBlattschutzKonfiguration.get(), wkingSpreadsheet);
			TurnierModus.get().setAktivForTest(false);
		}
	}

	@Test
	public void ohneAnwurfBleibtDieSpalteLeerUndAusgeblendet() throws Exception {
		vorbereiten(vereinsspieler());
		markiereMannschaftAnwesend(MANNSCHAFT_1);

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		assertThat(spielzeilen()).extracting(zeile -> text(zeile, TrainingAuslosen.SPALTE_ANWURF)).containsOnly("");
		assertThat(spalteSichtbar(auslosungsBlatt(), TrainingAuslosen.SPALTE_ANWURF)).isFalse();
	}

	@Test
	public void auslosenBrichtAbBeiAnwesendemSpielerOhneDbNr() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>(vereinsspieler().stream()
				.map(t -> t.mitAnwesenheit(true, "")).toList());
		zeilen.add(new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), "Von", "Hand", true, "",
				TrainingTeilnehmerZeile.OHNE_SPIELER_NR));
		vorbereiten(zeilen);

		assertThatThrownBy(() -> new TrainingAuslosen(wkingSpreadsheet).doRun())
				.isInstanceOf(GenerateException.class)
				.hasMessageContaining("Von Hand")
				.hasMessageContaining(" " + TrainingTeilnehmerBlatt.zeileFuerMeldung(zeilen.size() - 1));
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	/** Je 6 Spieler der beiden Mannschaften, wie sie „Vorbereiten“ aus der Spieler-DB liest. */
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

	private void vorbereiten(List<TrainingTeilnehmerZeile> zeilen) throws GenerateException {
		new TrainingTagVorbereiten(wkingSpreadsheet,
				new TrainingVorbereitung(5, "Boulefreunde Überherrn", List.of(11, 12), VEREINSMANNSCHAFTEN, zeilen)).doRun();
	}

	private void markiereMannschaftAnwesend(String mannschaft) throws GenerateException {
		List<TrainingTeilnehmerZeile> zeilen = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc).stream()
				.map(t -> t.gehoertZu(mannschaft) ? t.mitAnwesenheit(true, "") : t).toList();
		XSpreadsheet blatt = teilnehmerBlatt();
		TrainingTeilnehmerBlatt.schreibeDaten(new TrainingAuslosen(wkingSpreadsheet).blatt(blatt), zeilen, VEREINSMANNSCHAFTEN);
	}

	private XSpreadsheet teilnehmerBlatt() {
		return TrainingTeilnehmerBlatt.finde(doc).orElseThrow();
	}

	private boolean auslosungsBlattVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG).isPresent();
	}

	private XSpreadsheet auslosungsBlatt() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG).orElseThrow();
	}

	/** Spielzeilen von Spiel 1 bis zur ersten leeren Zeile, Spalten Bahn bis letzter Spieler B. */
	private List<RowData> spielzeilen() {
		return spielzeilen(TrainingAuslosen.ERSTE_SPIELZEILE);
	}

	private List<RowData> spielzeilen(int ersteZeile) {
		RangeData daten = RangeHelper.from(auslosungsBlatt(), doc, RangePosition.from(TrainingAuslosen.SPALTE_BAHN,
				ersteZeile, TrainingAuslosen.LETZTE_SPALTE, ersteZeile + 20)).getDataFromRange();
		return daten.stream().takeWhile(zeile -> !text(zeile, TrainingAuslosen.ERSTE_SPALTE_A).isEmpty()).toList();
	}

	/** Formationen eines Spiels als sortierte Namenslisten, unabhängig von Seite und Reihenfolge. */
	private static List<List<String>> formationenAus(List<RowData> zeilen) {
		String spielfrei = I18n.get("training.auslosung.spielfrei");
		List<List<String>> formationen = new ArrayList<>();
		for (RowData zeile : zeilen) {
			for (int erste : new int[] { TrainingAuslosen.ERSTE_SPALTE_A, TrainingAuslosen.ERSTE_SPALTE_B }) {
				List<String> namen = IntStream.range(erste, erste + TrainingFormation.TRIPLETTE)
						.mapToObj(spalte -> text(zeile, spalte)).filter(n -> !n.isEmpty() && !n.equals(spielfrei))
						.sorted().toList();
				if (!namen.isEmpty()) {
					formationen.add(namen);
				}
			}
		}
		return formationen;
	}

	private List<String> ausgeloste() {
		String spielfrei = I18n.get("training.auslosung.spielfrei");
		List<String> eingeteilt = new ArrayList<>();
		for (RowData zeile : spielzeilen()) {
			for (int spalte = TrainingAuslosen.ERSTE_SPALTE_A; spalte <= TrainingAuslosen.LETZTE_SPALTE; spalte++) {
				String name = text(zeile, spalte);
				if (!name.isEmpty() && !name.equals(spielfrei)) {
					eingeteilt.add(name);
				}
			}
		}
		return eingeteilt;
	}

	private static String text(RowData zeile, int spalte) {
		String wert = zeile.get(spalte).getStringVal();
		return wert == null ? "" : wert;
	}

	private static void setzeText(XSpreadsheet blatt, int spalte, int zeile, String text) throws Exception {
		Lo.qi(XCell.class, blatt.getCellByPosition(spalte, zeile)).setFormula(text);
	}

	/** Text des Hinweises „Nicht eingeteilt“, eine Zeile unter der Bilanz. */
	private String nichtEingeteilt(XSpreadsheet blatt, int bilanzZeile) {
		return sheetHlp.getTextFromCell(blatt, Position.from(TrainingAuslosen.SPALTE_BAHN, bilanzZeile + 1));
	}

	private static boolean gesperrt(XSpreadsheet blatt, int spalte) throws Exception {
		return gesperrt(blatt, spalte, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE);
	}

	private static boolean gesperrt(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return ((CellProtection) zelle(blatt, spalte, zeile).getPropertyValue("CellProtection")).IsLocked;
	}

	private static ValidationType gueltigkeitsTyp(XSpreadsheet blatt, int spalte) throws Exception {
		return gueltigkeitsTyp(blatt, spalte, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE);
	}

	private static ValidationType gueltigkeitsTyp(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return (ValidationType) Lo.qi(XPropertySet.class, zelle(blatt, spalte, zeile).getPropertyValue("Validation"))
				.getPropertyValue("Type");
	}

	private static int anzahlBedingteFormate(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return Lo.qi(XIndexAccess.class, zelle(blatt, spalte, zeile).getPropertyValue("ConditionalFormat"))
				.getCount();
	}

	private static XPropertySet zelle(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return Lo.qi(XPropertySet.class, blatt.getCellByPosition(spalte, zeile));
	}

	/** Mittlerer Text der Kopfzeile in der Seitenvorlage des Blatts. */
	private String kopfzeileMitte(XSpreadsheet blatt) throws Exception {
		String vorlage = (String) Lo.qi(XPropertySet.class, blatt).getPropertyValue("PageStyle");
		XNameAccess seitenvorlagen = Lo.qi(XNameAccess.class,
				Lo.qi(XStyleFamiliesSupplier.class, doc).getStyleFamilies().getByName("PageStyles"));
		XPropertySet vorlageProps = Lo.qi(XPropertySet.class, seitenvorlagen.getByName(vorlage));
		XHeaderFooterContent kopf = Lo.qi(XHeaderFooterContent.class,
				vorlageProps.getPropertyValue("RightPageHeaderContent"));
		return kopf.getCenterText().getString();
	}

	private static boolean spalteSichtbar(XSpreadsheet blatt, int spalte) throws Exception {
		XIndexAccess spalten = Lo.qi(XIndexAccess.class,
				Lo.qi(XColumnRowRange.class, blatt).getColumns());
		return (Boolean) Lo.qi(XPropertySet.class, spalten.getByIndex(spalte)).getPropertyValue("IsVisible");
	}

	private boolean dateiGeschuetzt(Path datei) throws Exception {
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			return Lo.qi(XProtectable.class, erstesBlatt(dateiDok)).isProtected();
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
	}

	/**
	 * Bedienhinweis über die ganze Breite verbunden und umgebrochen, Auswahllisten nur in den Spielerzeilen.
	 */
	private void pruefeDateiFormat(Path datei, int anzahlSpieler) throws Exception {
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			XSpreadsheet blatt = erstesBlatt(dateiDok);
			XCellRange hinweis = blatt.getCellRangeByPosition(0, DATEI_ZEILE_HINWEIS, DATEI_SPALTE_FORMATION,
					DATEI_ZEILE_HINWEIS);
			assertThat(Lo.qi(XMergeable.class, hinweis).getIsMerged()).as("Hinweis verbunden").isTrue();
			assertThat(zelle(blatt, 0, DATEI_ZEILE_HINWEIS).getPropertyValue("IsTextWrapped"))
					.as("Hinweis umgebrochen").isEqualTo(Boolean.TRUE);
			int letzteZeile = DATEI_ERSTE_DATENZEILE + anzahlSpieler - 1;
			assertThat(gueltigkeitsTyp(blatt, DATEI_SPALTE_ANWESEND, letzteZeile)).isEqualTo(ValidationType.LIST);
			assertThat(gueltigkeitsTyp(blatt, DATEI_SPALTE_FORMATION, letzteZeile)).as("Formation als Auswahl")
					.isEqualTo(ValidationType.LIST);
			assertThat(sheetHlp.getTextFromCell(blatt, Position.from(1, DATEI_ERSTE_DATENZEILE - 1)))
					.isEqualTo(I18n.get("column.header.nachname"));
			assertThat(gueltigkeitsTyp(blatt, DATEI_SPALTE_ANWESEND, letzteZeile + 1))
					.as("keine Auswahlliste unter den Spielern")
					.isEqualTo(ValidationType.ANY);
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
		}
	}

	/**
	 * Simuliert den Spielführer: Datei öffnen, Spalten Vorname | Nachname | Anwesend | Formation füllen, speichern.
	 * Um einen Namen ohne DB-Eintrag einzutragen, hebt der Test den Blattschutz auf – wie es ein Anwender von Hand
	 * könnte.
	 */
	private void fuelleDateiAus(Path datei, String[][] zeilen) throws Exception {
		XSpreadsheetDocument dateiDok = oeffneVersteckt(datei);
		try {
			XSpreadsheet blatt = erstesBlatt(dateiDok);
			Lo.qi(XProtectable.class, blatt).unprotect("");
			RangeData daten = new RangeData();
			for (String[] zeile : zeilen) {
				RowData row = daten.addNewRow();
				for (String wert : zeile) {
					row.newString(wert);
				}
			}
			RangeHelper.from(blatt, dateiDok, RangePosition.from(0, DATEI_ERSTE_DATENZEILE, DATEI_SPALTE_FORMATION,
					DATEI_ERSTE_DATENZEILE + zeilen.length - 1)).setDataInRange(daten);
			Lo.qi(XStorable.class, dateiDok).store();
		} finally {
			OfficeDocumentHelper.closeDoc(dateiDok);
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
