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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.sun.star.awt.FontWeight;
import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.algorithmen.common.Anwurf;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungErgebnis;
import de.petanqueturniermanager.algorithmen.training.TrainingBahnVergabe;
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
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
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
	static final DatengueltigkeitHelper.Meldungen SPIELER_MELDUNGEN = new DatengueltigkeitHelper.Meldungen(
			"training.gueltigkeit.spieler.eingabe.titel", "training.gueltigkeit.spieler.eingabe",
			"training.gueltigkeit.spieler.fehler.titel", "training.gueltigkeit.spieler.fehler",
			"training.gueltigkeit.spieler.spalte");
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
		XSpreadsheet teilnehmerBlatt = teilnehmerBlatt();
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt, dokument());
		pruefeHerkunftAusDb(teilnehmer);
		List<TrainingTeilnehmer> anwesende = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::alsTeilnehmer).toList();
		TrainingKonfigurationSheet konfiguration = getKonfigurationSheet();
		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende, konfiguration.getAnzahlSpiele());
		Map<String, SortedSet<Integer>> lieblingsbahnen = mitLieblingsbahnen(konfiguration.getSpielrundeSpielbahn())
				? TrainingLieblingsbahnen.ausDb(getWorkingSpreadsheet())
				: Map.of();

		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingAuslosung());
		NewSheet blatt = NewSheet.from(this, SheetNamen.trainingAuslosung(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG).pos(DefaultSheetPos.TRAINING_AUSLOSUNG)
				.tabColor(konfiguration.getSpielrundeTabFarbe()).hideGrid().setActiv().create();
		if (!blatt.isDidCreate()) {
			return;
		}
		String datum = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
		boolean mehrereSpiele = ergebnis.runden().size() > 1;
		List<String> namen = teilnehmer.stream().map(TrainingTeilnehmerZeile::name).toList();
		Map<TrainingFormation, Position> formationenInSpiel1 = new IdentityHashMap<>();
		RangePosition spielerSpiel1 = spielerBereich(ERSTE_SPIELZEILE, ergebnis.ersteRunde().spiele().size());
		int titelZeile = ZEILE_TITEL;
		int letzteZeile = titelZeile;
		for (TrainingRunde runde : ergebnis.runden()) {
			String titel = mehrereSpiele ? I18n.get("training.auslosung.titel.spiel", datum, runde.nr())
					: I18n.get("training.auslosung.titel", datum);
			letzteZeile = schreibeBlock(konfiguration, runde, titelZeile, titel, lieblingsbahnen);
			int ersteSpielzeile = letzteZeile - runde.spiele().size() + 1;
			if (runde.nr() == 1) {
				merkePositionen(runde.spiele(), ersteSpielzeile, formationenInSpiel1);
				formatiereEingabeSpiel1(runde.spiele(), spielerSpiel1, namen);
			} else {
				schreibeVerweiseAufSpiel1(runde.spiele(), ersteSpielzeile, formationenInSpiel1);
			}
			if (konfiguration.getSpielrundeSpielbahn() == SpielrundeSpielbahn.L) {
				TrainingFormat.editierbarOhneFehlerregel(this,
						RangePosition.from(SPALTE_BAHN, ersteSpielzeile, SPALTE_BAHN, letzteZeile));
			}
			titelZeile = letzteZeile + ABSTAND_ZWISCHEN_SPIELEN;
		}
		setzeSpielerSpaltenbreiten();
		wennNurDoublettenDannDritteSpalteAusblenden(ergebnis);
		int bilanzZeile = schreibeBilanz(ergebnis, letzteZeile);
		int nichtEingeteiltZeile = schreibeNichtEingeteilt(bilanzZeile + 1, spielerSpiel1,
				Lo.qi(XNamed.class, teilnehmerBlatt).getName());
		druckbereichDefinieren(nichtEingeteiltZeile);
	}

	/**
	 * Editierbare Bereiche eines geschriebenen Auslosungsblatts für den Blattschutz im Turniermodus: die
	 * Spielerzellen von Spiel 1 ohne die Zellen neben „spielfrei“, auf Wunsch die Bahnspalte aller Spiele. Die Blöcke
	 * werden am Layout erkannt (Titel, Kopf, Spielzeilen, Leerzeile); eine Spielzeile hat mindestens einen Spieler.
	 *
	 * @param daten     Zellen ab {@link #ZEILE_TITEL}, Spalten {@link #SPALTE_BAHN} bis {@link #LETZTE_SPALTE}
	 * @param spielfrei Text bei Spieler B1 einer spielfreien Formation
	 */
	static List<RangePosition> editierbareBereiche(RangeData daten, String spielfrei, boolean bahnEditierbar) {
		List<RangePosition> bereiche = new ArrayList<>();
		int titelZeile = ZEILE_TITEL;
		while (!text(daten, titelZeile, ERSTE_SPALTE_A).isEmpty()) {
			int ersteSpielzeile = titelZeile + (ERSTE_SPIELZEILE - ZEILE_TITEL);
			int letzteZeile = ersteSpielzeile - 1;
			while (istSpielzeile(daten, letzteZeile + 1)) {
				letzteZeile++;
			}
			if (letzteZeile < ersteSpielzeile) {
				break;
			}
			if (titelZeile == ZEILE_TITEL) {
				bereiche.add(RangePosition.from(ERSTE_SPALTE_A, ersteSpielzeile, ERSTE_SPALTE_B - 1, letzteZeile));
				int letzteMitGegner = letzteZeile;
				while (letzteMitGegner >= ersteSpielzeile
						&& spielfrei.equals(text(daten, letzteMitGegner, ERSTE_SPALTE_B))) {
					letzteMitGegner--;
				}
				if (letzteMitGegner >= ersteSpielzeile) {
					bereiche.add(RangePosition.from(ERSTE_SPALTE_B, ersteSpielzeile, LETZTE_SPALTE, letzteMitGegner));
				}
			}
			if (bahnEditierbar) {
				bereiche.add(RangePosition.from(SPALTE_BAHN, ersteSpielzeile, SPALTE_BAHN, letzteZeile));
			}
			titelZeile = letzteZeile + ABSTAND_ZWISCHEN_SPIELEN;
		}
		return bereiche;
	}

	private static boolean istSpielzeile(RangeData daten, int zeile) {
		return IntStream.rangeClosed(ERSTE_SPALTE_A, LETZTE_SPALTE).anyMatch(spalte -> !text(daten, zeile, spalte)
				.isEmpty());
	}

	private static String text(RangeData daten, int zeile, int spalte) {
		int index = zeile - ZEILE_TITEL;
		if (index < 0 || index >= daten.size() || spalte - SPALTE_BAHN >= daten.get(index).size()) {
			return "";
		}
		String wert = daten.get(index).get(spalte - SPALTE_BAHN).getStringVal();
		return wert == null ? "" : wert.strip();
	}

	// ── Spiel 1 als Eingabe, weitere Spiele als Verweis ────────────────────────────────────

	/** Spielerzellen beider Seiten eines Blocks. */
	private static RangePosition spielerBereich(int ersteSpielzeile, int anzahlSpiele) {
		return RangePosition.from(ERSTE_SPALTE_A, ersteSpielzeile, LETZTE_SPALTE, ersteSpielzeile + anzahlSpiele - 1);
	}

	/** Erste Spielerzelle jeder Formation in Spiel 1; spätere Spiele verweisen darauf. */
	private static void merkePositionen(List<TrainingSpiel> spiele, int ersteSpielzeile,
			Map<TrainingFormation, Position> positionen) {
		for (int index = 0; index < spiele.size(); index++) {
			TrainingSpiel spiel = spiele.get(index);
			int zeile = ersteSpielzeile + index;
			positionen.put(spiel.a(), Position.from(ERSTE_SPALTE_A, zeile));
			spiel.b().ifPresent(b -> positionen.put(b, Position.from(ERSTE_SPALTE_B, zeile)));
		}
	}

	/**
	 * In Spiel 1 sind die Spielerzellen editierbar (Spieler tauschen, Zuspätkommer in die freie dritte Zelle), mit
	 * den Namen des Blatts „Teilnehmer“ als Vorschlag. Ein doppelt eingetragener Spieler wird rot. Die Zellen neben
	 * „spielfrei“ bleiben gesperrt.
	 */
	private void formatiereEingabeSpiel1(List<TrainingSpiel> spiele, RangePosition spieler, List<String> namen)
			throws GenerateException {
		int anzahlSpielfrei = (int) spiele.stream().filter(TrainingSpiel::istSpielfrei).count();
		List<RangePosition> eingaben = new ArrayList<>();
		eingaben.add(RangePosition.from(ERSTE_SPALTE_A, spieler.getStartZeile(), ERSTE_SPALTE_B - 1,
				spieler.getEndeZeile()));
		if (anzahlSpielfrei < spiele.size()) {
			eingaben.add(RangePosition.from(ERSTE_SPALTE_B, spieler.getStartZeile(), LETZTE_SPALTE,
					spieler.getEndeZeile() - anzahlSpielfrei));
		}
		for (RangePosition eingabe : eingaben) {
			TrainingFormat.editierbarMitFehlerregel(this, eingabe, doppeltEingeteiltBedingung(spieler));
			DatengueltigkeitHelper.setzeTextVorschlagsliste(this, eingabe, namen, SPIELER_MELDUNGEN);
		}
	}

	/** Bedingung der Fehlerregel: der Name der Zelle steht mehrfach in den Spielerzellen von Spiel 1. */
	static String doppeltEingeteiltBedingung(RangePosition spielerSpiel1) {
		return "AND(" + ConditionalFormatHelper.FORMULA_CURRENT_CELL + "<>\"\";COUNTIF(" + spielerSpiel1.getAddressWith$() + ";" + ConditionalFormatHelper.FORMULA_CURRENT_CELL
				+ ")>1)";
	}

	/**
	 * Spielerzellen von Spiel 2 und 3 als Formel auf dieselbe Formation in Spiel 1: Ein Tausch in Spiel 1 gilt so in
	 * allen Spielen.
	 */
	private void schreibeVerweiseAufSpiel1(List<TrainingSpiel> spiele, int ersteSpielzeile,
			Map<TrainingFormation, Position> formationenInSpiel1) throws GenerateException {
		String spielfrei = "\"" + I18n.get("training.auslosung.spielfrei").replace("\"", "\"\"") + "\"";
		String[][] formeln = new String[spiele.size()][];
		for (int index = 0; index < spiele.size(); index++) {
			TrainingSpiel spiel = spiele.get(index);
			List<String> zeile = new ArrayList<>(verweise(formationenInSpiel1.get(spiel.a())));
			if (spiel.istSpielfrei()) {
				zeile.addAll(List.of(spielfrei, "", ""));
			} else {
				zeile.addAll(verweise(formationenInSpiel1.get(spiel.b().orElseThrow())));
			}
			formeln[index] = zeile.toArray(String[]::new);
		}
		getSheetHelper().setFormulaArrayInRange(getXSpreadSheet(), spielerBereich(ersteSpielzeile, spiele.size()),
				formeln);
	}

	/** Die drei Spielerzellen einer Formation in Spiel 1; {@code &""} zeigt eine leere Zelle leer statt 0. */
	private static List<String> verweise(Position ersteZelle) {
		return IntStream.range(0, TrainingFormation.TRIPLETTE).mapToObj(
				i -> Position.from(ersteZelle.getSpalte() + i, ersteZelle.getZeile()).getAddressWith$() + "&\"\"")
				.toList();
	}

	/**
	 * Anwesende des Blatts „Teilnehmer“, die in Spiel 1 in keiner Formation stehen, als Formel unter der Bilanz; leer,
	 * solange alle eingeteilt sind.
	 *
	 * @param teilnehmerBlattName tatsächlicher Name des Teilnehmer-Blatts; der Anwender darf es umbenennen
	 * @return Zeile des Hinweises
	 */
	private int schreibeNichtEingeteilt(int zeile, RangePosition spielerSpiel1, String teilnehmerBlattName)
			throws GenerateException {
		RangeHelper.from(this, RangePosition.from(SPALTE_BAHN, zeile, SPALTE_BAHN, zeile))
				.setArrayFormula(nichtEingeteiltFormel(spielerSpiel1, teilnehmerBlattName));
		return zeile;
	}

	static String nichtEingeteiltFormel(RangePosition spielerSpiel1, String teilnehmerBlattName) {
		String blatt = "$'" + teilnehmerBlattName.replace("'", "''") + "'.";
		int letzteZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + TrainingTeilnehmerBlatt.MAX_DATENZEILEN - 1;
		String anwesend = blatt + teilnehmerSpalte(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, letzteZeile);
		String name = "TRIM(" + blatt + teilnehmerSpalte(TrainingTeilnehmerBlatt.SPALTE_VORNAME, letzteZeile) + "&\" \"&"
				+ blatt + teilnehmerSpalte(TrainingTeilnehmerBlatt.SPALTE_NACHNAME, letzteZeile) + ")";
		String fehlt = "(" + anwesend + "<>\"\")*(COUNTIF(" + spielerSpiel1.getAddressWith$() + ";" + name + ")=0)";
		String text = I18n.get("training.bilanz.nicht.eingeteilt").replace("\"", "\"\"");
		return "IF(SUM(" + fehlt + ")=0;\"\";\"" + text + " \"&TEXTJOIN(\", \";1;IF(" + fehlt + ";" + name
				+ ";\"\")))";
	}

	private static String teilnehmerSpalte(int spalte, int letzteZeile) {
		return RangePosition.from(spalte, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE, spalte, letzteZeile)
				.getAddressWith$();
	}

	/**
	 * Ein Spiel des Tages als Block: Titel, Kopf Mannschaft A/B, je Begegnung eine Zeile. Ab dem zweiten Spiel beginnt
	 * der Block beim Drucken auf einer neuen Seite.
	 *
	 * @return letzte Spielzeile des Blocks
	 */
	private int schreibeBlock(TrainingKonfigurationSheet konfiguration, TrainingRunde runde, int titelZeile,
			String titel, Map<String, SortedSet<Integer>> lieblingsbahnen) throws GenerateException {
		List<TrainingSpiel> spiele = runde.spiele();
		int ersteSpielzeile = titelZeile + (ERSTE_SPIELZEILE - ZEILE_TITEL);
		int letzteZeile = ersteSpielzeile + spiele.size() - 1;
		schreibeKopf(konfiguration, titelZeile, titel);
		schreibeSpiele(spiele, ersteSpielzeile, konfiguration.isAnwurfAuslosen());
		schreibeBahnen(konfiguration, spiele, titelZeile, ersteSpielzeile, letzteZeile);
		if (!lieblingsbahnen.isEmpty()) {
			schreibeLieblingsbahnen(konfiguration, runde, ersteSpielzeile, lieblingsbahnen);
		}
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

	/**
	 * Wie in der Supermêlée-Spielrunde: Ohne Triplette blendet das Blatt die Spalte des dritten Spielers beider
	 * Mannschaften aus.
	 */
	private void wennNurDoublettenDannDritteSpalteAusblenden(TrainingAuslosungErgebnis ergebnis)
			throws GenerateException {
		if (ergebnis.anzahlTripletten() == 0) {
			XSpreadsheet sheet = getXSpreadSheet();
			getSheetHelper().setColumnVisible(sheet, ERSTE_SPALTE_B - 1, false);
			getSheetHelper().setColumnVisible(sheet, LETZTE_SPALTE, false);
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

	/** Lieblingsbahnen gelten nur, wenn der PTM die Bahnen vergibt (durchnummerieren oder zufällig). */
	private static boolean mitLieblingsbahnen(SpielrundeSpielbahn modus) {
		return modus == SpielrundeSpielbahn.N || modus == SpielrundeSpielbahn.R;
	}

	/** Ersetzt die Bahnen des Blocks durch die Vergabe nach Lieblingsbahnen ({@link TrainingBahnVergabe}). */
	private void schreibeLieblingsbahnen(TrainingKonfigurationSheet konfiguration, TrainingRunde runde,
			int ersteSpielzeile, Map<String, SortedSet<Integer>> lieblingsbahnen) throws GenerateException {
		RangeData daten = new RangeData();
		for (Optional<Integer> bahn : TrainingBahnVergabe.vergib(runde.spiele(), runde.nr(),
				konfiguration.getBahnVorrat(), lieblingsbahnen,
				konfiguration.getSpielrundeSpielbahn() == SpielrundeSpielbahn.R)) {
			RowData zeile = daten.addNewRow();
			bahn.ifPresentOrElse(zeile::newInt, zeile::newEmpty);
		}
		RangeHelper.from(this, daten.getRangePosition(Position.from(SPALTE_BAHN, ersteSpielzeile)))
				.setDataInRange(daten);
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
