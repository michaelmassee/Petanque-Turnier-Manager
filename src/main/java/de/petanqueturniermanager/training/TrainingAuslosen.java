/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.algorithmen.common.Anwurf;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungErgebnis;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungException;
import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingRunde;
import de.petanqueturniermanager.algorithmen.training.TrainingSpiel;
import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.BahnBelegung;
import de.petanqueturniermanager.basesheet.spielrunde.SpielpaarungTrennlinie;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Menü „Auslosen“: lost die Anwesenden des Blatts „Teilnehmer“ aus und schreibt das Blatt „Training Auslosung“ im
 * Layout einer Supermêlée-Spielrunde: Bahn | Anwurf | Mannschaft A (3 Spieler) | Mannschaft B (3 Spieler), ohne
 * Ergebnisspalten. Jedes Spiel des Tages (Property „Training Anzahl Spiele“) ist ein eigener Block mit denselben
 * Formationen; ab dem zweiten beginnt jeder Block beim Drucken auf einer neuen Seite. Bahnspalte, Anwurf und Farben
 * kommen aus der Training-Konfiguration. Unter dem letzten Spiel steht die Bilanz der Auslosung. Eine vorhandene Auslosung wird nach Rückfrage überschrieben. Ein anwesender Spieler ohne
 * Spieler-Nr (nicht aus der Spieler-DB) bricht mit Angabe der Zeile ab.
 */
public class TrainingAuslosen extends AbstractTrainingSheetRunner {

	static final int SPALTE_BAHN = 0;
	static final int SPALTE_ANWURF = SPALTE_BAHN + 1;
	static final int ERSTE_SPALTE_A = SPALTE_ANWURF + 1;
	static final int ERSTE_SPALTE_B = ERSTE_SPALTE_A + TrainingFormation.TRIPLETTE;
	static final int LETZTE_SPALTE = ERSTE_SPALTE_B + TrainingFormation.TRIPLETTE - 1;

	static final int ZEILE_TITEL = 0;
	static final int ZEILE_KOPF = ZEILE_TITEL + 1;
	static final int ERSTE_SPIELZEILE = ZEILE_KOPF + 1;

	private static final String TRENNER = " · ";
	/** Leerzeile zwischen zwei Spielen; der nächste Block beginnt auf einer neuen Druckseite. */
	private static final int ABSTAND_ZWISCHEN_SPIELEN = 2;
	private static final String NEUE_SEITE = "IsStartOfNewPage";
	/** Spielerspalten wie in der Supermêlée-Spielrunde, in 1/100 mm. */
	private static final int BREITE_SPIELER = 4000;
	private static final int ZEILEN_HOEHE = 800;
	private static final int SCHRIFT_TITEL = 13;
	private static final int SCHRIFT_SPIELER = 12;

	public TrainingAuslosen(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, "TrainingAuslosen");
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return SheetMetadataHelper.findeSheet(dokument(), SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG)
				.orElse(null);
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument());
		pruefeHerkunftAusDb(teilnehmer);
		List<TrainingTeilnehmer> anwesende = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::alsTeilnehmer).toList();
		TrainingKonfigurationSheet konfiguration = getKonfigurationSheet();
		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende, konfiguration.getAnzahlSpiele());

		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingAuslosung());
		NewSheet blatt = NewSheet.from(this, SheetNamen.trainingAuslosung(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG).pos(DefaultSheetPos.TRAINING_AUSLOSUNG)
				.tabColor(konfiguration.getSpielrundeTabFarbe()).hideGrid().setActiv().create();
		if (!blatt.isDidCreate()) {
			return;
		}
		String datum = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
		boolean mehrereSpiele = ergebnis.runden().size() > 1;
		int titelZeile = ZEILE_TITEL;
		int letzteZeile = titelZeile;
		for (TrainingRunde runde : ergebnis.runden()) {
			String titel = mehrereSpiele ? I18n.get("training.auslosung.titel.spiel", datum, runde.nr())
					: I18n.get("training.auslosung.titel", datum);
			letzteZeile = schreibeBlock(konfiguration, runde.spiele(), titelZeile, titel);
			titelZeile = letzteZeile + ABSTAND_ZWISCHEN_SPIELEN;
		}
		setzeSpielerSpaltenbreiten();
		wennNurDoublettenDritteSpielerAusblenden(ergebnis);
		int bilanzZeile = schreibeBilanz(ergebnis, letzteZeile);
		druckbereichDefinieren(bilanzZeile);
	}

	/**
	 * Ein Spiel des Tages als Block: Titel, Kopf Mannschaft A/B, je Begegnung eine Zeile. Ab dem zweiten Spiel beginnt
	 * der Block beim Drucken auf einer neuen Seite.
	 *
	 * @return letzte Spielzeile des Blocks
	 */
	private int schreibeBlock(TrainingKonfigurationSheet konfiguration, List<TrainingSpiel> spiele, int titelZeile,
			String titel) throws GenerateException {
		int ersteSpielzeile = titelZeile + (ERSTE_SPIELZEILE - ZEILE_TITEL);
		int letzteZeile = ersteSpielzeile + spiele.size() - 1;
		schreibeKopf(konfiguration, titelZeile, titel);
		schreibeSpiele(spiele, ersteSpielzeile, konfiguration.isAnwurfAuslosen());
		schreibeBahnen(konfiguration, spiele, titelZeile, ersteSpielzeile, letzteZeile);
		formatiereSpiele(konfiguration, titelZeile, ersteSpielzeile, letzteZeile);
		if (titelZeile > ZEILE_TITEL) {
			getSheetHelper().setRowProperty(getXSpreadSheet(), titelZeile, NEUE_SEITE, true);
		}
		return letzteZeile;
	}

	/**
	 * Spieler kommen nur aus der Spieler-DB. Die Zeilen werden lückenlos gelesen, der Index entspricht also der
	 * Datenzeile.
	 */
	private static void pruefeHerkunftAusDb(List<TrainingTeilnehmerZeile> teilnehmer) throws GenerateException {
		for (int index = 0; index < teilnehmer.size(); index++) {
			TrainingTeilnehmerZeile zeile = teilnehmer.get(index);
			if (zeile.anwesend() && !zeile.hatSpielerNr()) {
				throw new GenerateException(I18n.get("training.fehler.nicht.aus.db", zeile.name(),
						SheetNamen.trainingTeilnehmer(), TrainingTeilnehmerBlatt.zeileFuerMeldung(index)), true);
			}
		}
	}

	private static TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende, int anzahlSpiele)
			throws GenerateException {
		try {
			return new TrainingsAuslosung().auslosen(anwesende, anzahlSpiele);
		} catch (TrainingAuslosungException e) {
			String meldung = switch (e.grund()) {
				case ZU_WENIGE_ANWESENDE -> I18n.get("training.fehler.zu.wenige", anwesende.size(),
						TrainingsAuslosung.MINDEST_ANWESENDE);
				case FORMATION_ZU_GROSS -> I18n.get("training.fehler.formation.zu.gross", e.mannschaft(),
						e.formation(), SheetNamen.trainingTeilnehmer());
			};
			throw new GenerateException(meldung, true);
		}
	}

	// ── Kopf ────────────────────────────────────────────────────────────────────────────────

	/** Titel über den Spielerspalten, darunter Mannschaft A und B; Anwurf-Kopf wie in der Spielrunde. */
	private void schreibeKopf(TrainingKonfigurationSheet konfiguration, int titelZeile, String titel)
			throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		Integer kopfFarbe = konfiguration.getSpielRundeHeaderFarbe();
		int kopfZeile = titelZeile + 1;

		StringCellValue kopf = StringCellValue.from(sheet, Position.from(ERSTE_SPALTE_A, titelZeile), titel)
				.setEndPosMergeSpalte(LETZTE_SPALTE).setCharWeight(FontWeight.BOLD)
				.setHoriJustify(CellHoriJustify.CENTER).setVertJustify(CellVertJustify2.CENTER)
				.setBorder(BorderFactory.from().allThin().toBorder()).setCharHeight(SCHRIFT_TITEL)
				.setCellBackColor(kopfFarbe).setShrinkToFit(true);
		getSheetHelper().setStringValueInCell(kopf);

		kopf.setValue(I18n.get("column.header.mannschaft.a")).setPos(Position.from(ERSTE_SPALTE_A, kopfZeile))
				.setEndPosMergeSpalte(ERSTE_SPALTE_B - 1)
				.setBorder(BorderFactory.from().allThin().doubleLn().forRight().toBorder());
		getSheetHelper().setStringValueInCell(kopf);
		kopf.setValue(I18n.get("column.header.mannschaft.b")).setPos(Position.from(ERSTE_SPALTE_B, kopfZeile))
				.setEndPosMergeSpalte(LETZTE_SPALTE).setBorder(BorderFactory.from().allThin().toBorder());
		getSheetHelper().setStringValueInCell(kopf);
		AnwurfSpalte.kopfUndBreite(getSheetHelper(), sheet, SPALTE_ANWURF, titelZeile, kopfFarbe,
				konfiguration.isAnwurfAuslosen());
	}

	private void setzeSpielerSpaltenbreiten() throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		for (int spalte = ERSTE_SPALTE_A; spalte <= LETZTE_SPALTE; spalte++) {
			getSheetHelper().setColumnWidth(sheet, spalte, BREITE_SPIELER);
		}
	}

	// ── Spiele ──────────────────────────────────────────────────────────────────────────────

	/** Anwurf und Spieler beider Seiten als ein Block; spielfrei steht bei Mannschaft B und hat keinen Anwurf. */
	private void schreibeSpiele(List<TrainingSpiel> spiele, int ersteSpielzeile, boolean anwurfAuslosen)
			throws GenerateException {
		RangeData daten = new RangeData();
		for (TrainingSpiel spiel : spiele) {
			RowData zeile = daten.addNewRow();
			zeile.newString(anwurfAuslosen && !spiel.istSpielfrei() ? Anwurf.wuerfle().name() : "");
			schreibeFormation(zeile, spiel.a());
			if (spiel.istSpielfrei()) {
				zeile.newString(I18n.get("training.auslosung.spielfrei"));
				zeile.newEmpty();
				zeile.newEmpty();
			} else {
				schreibeFormation(zeile, spiel.b().orElseThrow());
			}
		}
		RangeHelper.from(this, daten.getRangePosition(Position.from(SPALTE_ANWURF, ersteSpielzeile)))
				.setDataInRange(daten);
	}

	private static void schreibeFormation(RowData zeile, TrainingFormation formation) {
		for (int i = 0; i < TrainingFormation.TRIPLETTE; i++) {
			if (i < formation.spieler().size()) {
				zeile.newString(formation.spieler().get(i));
			} else {
				zeile.newEmpty();
			}
		}
	}

	/** Bahnspalte wie in der Spielrunde; ein spielfreies Spiel belegt keine Bahn. */
	private void schreibeBahnen(TrainingKonfigurationSheet konfiguration, List<TrainingSpiel> spiele, int titelZeile,
			int ersteSpielzeile, int letzteZeile) throws GenerateException {
		Set<Integer> spielfrei = IntStream.range(0, spiele.size()).filter(i -> spiele.get(i).istSpielfrei()).boxed()
				.collect(Collectors.toUnmodifiableSet());
		spielrundeHelper(konfiguration).datenErsteSpalte(konfiguration.getSpielrundeSpielbahn(), ersteSpielzeile,
				letzteZeile, SPALTE_BAHN, titelZeile, konfiguration.getSpielRundeHeaderFarbe(),
				BahnBelegung.ganzeRunde(konfiguration.getBahnVorrat(), spielfrei));
	}

	/** Rahmen, Zeilenhöhe, Zebra-Farben und Anwurf-Format wie in der Supermêlée-Spielrunde. */
	private void formatiereSpiele(TrainingKonfigurationSheet konfiguration, int titelZeile, int ersteSpielzeile,
			int letzteZeile) throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		SheetHelper helper = getSheetHelper();
		helper.setPropertyInRange(sheet,
				RangePosition.from(SPALTE_ANWURF, ersteSpielzeile, ERSTE_SPALTE_B - 1, letzteZeile), TABLE_BORDER2,
				BorderFactory.from().allThin().boldLn().forTop().toBorder());
		helper.setPropertyInRange(sheet,
				RangePosition.from(ERSTE_SPALTE_B, ersteSpielzeile, LETZTE_SPALTE, letzteZeile), TABLE_BORDER2,
				BorderFactory.from().allThin().boldLn().forTop().doubleLn().forLeft().toBorder());
		SpielpaarungTrennlinie.setzen(helper, sheet, SPALTE_BAHN, ERSTE_SPALTE_A, titelZeile, letzteZeile);

		for (int zeile = titelZeile; zeile <= letzteZeile; zeile++) {
			helper.setRowProperty(sheet, zeile, HEIGHT, ZEILEN_HOEHE);
		}

		RangePosition spieler = RangePosition.from(ERSTE_SPALTE_A, ersteSpielzeile, LETZTE_SPALTE, letzteZeile);
		RangeHelper.from(this, spieler).setRangeProperties(RangeProperties.from().centerJustify()
				.setCharHeight(SCHRIFT_SPIELER).setShrinkToFit(true));

		spielrundeHelper(konfiguration).formatiereGeradeUngradeSpielpaarungen(this,
				RangePosition.from(SPALTE_ANWURF, ersteSpielzeile, LETZTE_SPALTE, letzteZeile),
				konfiguration.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfiguration.getSpielRundeHintergrundFarbeUnGeradeStyle());

		RangePosition anwurf = RangePosition.from(SPALTE_ANWURF, ersteSpielzeile, SPALTE_ANWURF, letzteZeile);
		RangeHelper.from(this, anwurf).setRangeProperties(RangeProperties.from().centerJustify());
		AnwurfSpalte.datenFormatieren(helper, sheet, anwurf);
	}

	/** Wie in der Spielrunde: ohne Triplette werden die Spalten des dritten Spielers ausgeblendet. */
	private void wennNurDoublettenDritteSpielerAusblenden(TrainingAuslosungErgebnis ergebnis)
			throws GenerateException {
		boolean ohneTriplette = ergebnis.anzahlTripletten() == 0;
		if (ohneTriplette) {
			XSpreadsheet sheet = getXSpreadSheet();
			getSheetHelper().setColumnVisible(sheet, ERSTE_SPALTE_B - 1, false);
			getSheetHelper().setColumnVisible(sheet, LETZTE_SPALTE, false);
		}
	}

	private SpielrundeHelper spielrundeHelper(TrainingKonfigurationSheet konfiguration) {
		return new SpielrundeHelper(this, konfiguration.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfiguration.getSpielRundeHintergrundFarbeUnGeradeStyle());
	}

	// ── Bilanz und Druck ────────────────────────────────────────────────────────────────────

	/** @return Zeile der Bilanz, eine Leerzeile unter der letzten Spielzeile */
	private int schreibeBilanz(TrainingAuslosungErgebnis ergebnis, int letzteZeile) throws GenerateException {
		int bilanzZeile = letzteZeile + 2;
		getSheetHelper().setStringValueInCell(StringCellValue
				.from(getXSpreadSheet(), Position.from(SPALTE_BAHN, bilanzZeile), bilanz(ergebnis))
				.setEndPosMergeSpalte(LETZTE_SPALTE).setShrinkToFit(true));
		return bilanzZeile;
	}

	static String bilanz(TrainingAuslosungErgebnis ergebnis) {
		List<String> teile = new ArrayList<>();
		teile.add(I18n.get("training.bilanz.basis", ergebnis.anzahlSpieler(), ergebnis.anzahlDoubletten(),
				ergebnis.anzahlTripletten()));
		boolean mehrereSpiele = ergebnis.runden().size() > 1;
		for (TrainingRunde runde : ergebnis.runden()) {
			List<String> hinweise = hinweise(runde);
			if (!hinweise.isEmpty()) {
				String text = String.join(TRENNER, hinweise);
				teile.add(mehrereSpiele ? I18n.get("training.bilanz.spiel", runde.nr(), text) : text);
			}
		}
		if (!ergebnis.zuFesterFormation().isEmpty()) {
			teile.add(I18n.get("training.bilanz.zu.fester.formation", String.join(", ", ergebnis.zuFesterFormation())));
		}
		if (!ergebnis.ohneVollstaendigeFormation().isEmpty()) {
			teile.add(I18n.get("training.bilanz.unvollstaendig", String.join(", ", ergebnis.ohneVollstaendigeFormation())));
		}
		return String.join(TRENNER, teile);
	}

	/** Auffälligkeiten eines Spiels; leer, wenn alles nach den Regeln aufging. */
	private static List<String> hinweise(TrainingRunde runde) {
		List<String> hinweise = new ArrayList<>();
		if (runde.wiederholungen() > 0) {
			hinweise.add(I18n.get("training.bilanz.wiederholungen", runde.wiederholungen()));
		}
		if (runde.anzahlDoubletteGegenTriplette() > 0) {
			hinweise.add(I18n.get("training.bilanz.dgegent", runde.anzahlDoubletteGegenTriplette()));
		}
		if (runde.anzahlInnerhalbEinerMannschaft() > 0) {
			hinweise.add(I18n.get("training.bilanz.innerhalb", runde.anzahlInnerhalbEinerMannschaft()));
		}
		if (runde.hatSpielfrei()) {
			hinweise.add(I18n.get("training.bilanz.spielfrei"));
		}
		return hinweise;
	}

	/** Druckbereich vom Kopf bis zur Bilanz, darunter der Spielrunden-Footer der Konfiguration. */
	private void druckbereichDefinieren(int bilanzZeile) throws GenerateException {
		processBoxinfo("processbox.print.bereich");
		XSpreadsheet sheet = getXSpreadSheet();
		PrintArea.from(sheet, getWorkingSpreadsheet())
				.setPrintArea(RangePosition.from(SPALTE_BAHN, ZEILE_TITEL, LETZTE_SPALTE, bilanzZeile));
		SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(this, sheet, getWorkingSpreadsheet());
	}
}
