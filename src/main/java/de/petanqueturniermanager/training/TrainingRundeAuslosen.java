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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.algorithmen.common.Anwurf;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungErgebnis;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungException;
import de.petanqueturniermanager.algorithmen.training.TrainingBahnVergabe;
import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingRunde;
import de.petanqueturniermanager.algorithmen.training.TrainingSpiel;
import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.algorithmen.training.TrainingVerlauf;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;
import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.BahnBelegung;
import de.petanqueturniermanager.basesheet.spielrunde.SpielpaarungTrennlinie;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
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
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Lost eine Runde des Trainingstags aus und schreibt sie auf ein eigenes Blatt „Training n. Runde“ im Layout einer
 * Supermêlée-Spielrunde: Bahn | Anwurf | Mannschaft A (3 Spieler) | Mannschaft B (3 Spieler), ohne Ergebnisspalten,
 * darunter die Bilanz der Runde. Rechts daneben stehen ausgeblendet die Spieler-Nr je Spielerzelle und die in dieser
 * Runde erfüllten Wunschgegner; daraus liest die nächste Runde den Verlauf ({@link TrainingRunden}). Das Blatt ist nicht zum Bearbeiten gedacht: Korrigiert wird
 * im Blatt „Teilnehmer“, danach wird die Runde neu ausgelost.
 * <p>
 * {@link Modus#NAECHSTE_RUNDE} legt die Runde nach der letzten an, {@link Modus#LETZTE_RUNDE_NEU} lost die letzte
 * Runde nach Rückfrage neu aus (ohne vorhandene Runde wie die nächste). Ein anwesender Spieler ohne Spieler-Nr (nicht
 * aus der Spieler-DB) bricht mit Angabe der Zeile ab.
 */
public class TrainingRundeAuslosen extends AbstractTrainingSheetRunner {

	/** Welche Runde ausgelost wird. */
	public enum Modus {
		NAECHSTE_RUNDE, LETZTE_RUNDE_NEU
	}

	static final int SPALTE_BAHN = 0;
	static final int SPALTE_ANWURF = SPALTE_BAHN + 1;
	static final int ERSTE_SPALTE_A = SPALTE_ANWURF + 1;
	static final int ERSTE_SPALTE_B = ERSTE_SPALTE_A + TrainingFormation.TRIPLETTE;
	static final int LETZTE_SPALTE = ERSTE_SPALTE_B + TrainingFormation.TRIPLETTE - 1;
	/** Ausgeblendete Spieler-Nr: drei Spalten Mannschaft A, drei Spalten Mannschaft B. */
	static final int ERSTE_SPALTE_NR = LETZTE_SPALTE + 1;
	static final int LETZTE_SPALTE_NR = ERSTE_SPALTE_NR + 2 * TrainingFormation.TRIPLETTE - 1;
	/** Ausgeblendet: Schlüssel des Wunschgegners, den Mannschaft A bzw. B in diesem Spiel bekommen hat. */
	static final int SPALTE_WUNSCH_A = LETZTE_SPALTE_NR + 1;
	static final int SPALTE_WUNSCH_B = SPALTE_WUNSCH_A + 1;

	static final int ZEILE_TITEL = 0;
	static final int ZEILE_KOPF = ZEILE_TITEL + 1;
	static final int ERSTE_SPIELZEILE = ZEILE_KOPF + 1;

	private static final String TRENNER = " · ";
	/** Spielerspalten wie in der Supermêlée-Spielrunde, in 1/100 mm. */
	private static final int BREITE_SPIELER = 4000;
	private static final int ZEILEN_HOEHE = 800;
	private static final int SCHRIFT_TITEL = 13;
	private static final int SCHRIFT_SPIELER = 12;

	private final Modus modus;
	/** Die Runde dieses Laufs; 0, solange sie nicht feststeht. Geschrieben im SheetRunner-Thread. */
	private volatile int rundeNr;

	public TrainingRundeAuslosen(WorkingSpreadsheet workingSpreadsheet, Modus modus) {
		super(workingSpreadsheet, "TrainingRundeAuslosen");
		this.modus = modus;
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return TrainingRunden.finde(dokument(), rundeNr).orElse(null);
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument());
		pruefeHerkunftAusDb(teilnehmer);
		pruefeSpielerNurEinmal(teilnehmer);
		List<TrainingTeilnehmer> anwesende = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::alsTeilnehmer).toList();
		int letzteRunde = TrainingRunden.letzteRundeNr(dokument());
		rundeNr = modus == Modus.LETZTE_RUNDE_NEU && letzteRunde > 0 ? letzteRunde : letzteRunde + 1;
		TrainingWuensche wuensche = TrainingWuensche.aus(teilnehmer);
		TrainingAuslosungErgebnis ergebnis = auslosen(rundeNr, anwesende, wuensche.gueltige(),
				TrainingRunden.leseVerlauf(dokument(), rundeNr));
		TrainingKonfigurationSheet konfiguration = getKonfigurationSheet();
		Map<String, SortedSet<Integer>> lieblingsbahnen = mitLieblingsbahnen(konfiguration.getSpielrundeSpielbahn())
				? TrainingLieblingsbahnen.ausDb(getWorkingSpreadsheet())
				: Map.of();

		String blattName = SheetNamen.trainingRunde(rundeNr);
		processBoxinfo("processbox.erstelle.sheet", blattName);
		NewSheet blatt = NewSheet.from(this, blattName, TrainingRunden.schluessel(rundeNr))
				.pos((short) (DefaultSheetPos.TRAINING_ERSTE_RUNDE + rundeNr - 1))
				.tabColor(konfiguration.getSpielrundeTabFarbe()).hideGrid().setActiv().create();
		if (!blatt.isDidCreate()) {
			return;
		}
		String datum = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
		int letzteZeile = schreibeRunde(konfiguration, ergebnis,
				I18n.get("training.auslosung.titel", datum, rundeNr), lieblingsbahnen);
		setzeSpaltenbreitenUndVerlaufAusblenden();
		dritteSpalteOhneTripletteAusblenden(ergebnis.runde().spiele());
		druckbereichDefinieren(schreibeBilanz(List.of(bilanz(ergebnis),
				wunschBilanz(ergebnis, wuensche.nichtBeruecksichtigt(teilnehmer))), letzteZeile));
		TrainingTeilnehmerBlatt.schreibeErfuellteWuensche(blatt(teilnehmerBlatt()), teilnehmer);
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

	/** Die Spieler-Nr identifiziert einen Spieler über die Runden; doppelt anwesend würde er zweimal eingeteilt. */
	private static void pruefeSpielerNurEinmal(List<TrainingTeilnehmerZeile> teilnehmer) throws GenerateException {
		for (List<Integer> zeilen : TrainingHinweise.zeilenJeSpielerNr(teilnehmer).values()) {
			if (zeilen.size() > 1) {
				throw new GenerateException(I18n.get("training.fehler.spieler.mehrfach",
						teilnehmer.get(zeilen.get(0)).name(), SheetNamen.trainingTeilnehmer(),
						TrainingHinweise.zeilenFuerMeldung(zeilen)), true);
			}
		}
	}

	private static TrainingAuslosungErgebnis auslosen(int rundeNr, List<TrainingTeilnehmer> anwesende,
			List<TrainingWunsch> wuensche, TrainingVerlauf verlauf) throws GenerateException {
		try {
			return new TrainingsAuslosung().auslosen(rundeNr, anwesende, wuensche, verlauf);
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

	/**
	 * Titel, Kopf Mannschaft A/B und je Begegnung eine Zeile.
	 *
	 * @return letzte Spielzeile
	 */
	private int schreibeRunde(TrainingKonfigurationSheet konfiguration, TrainingAuslosungErgebnis ergebnis,
			String titel, Map<String, SortedSet<Integer>> lieblingsbahnen) throws GenerateException {
		TrainingRunde runde = ergebnis.runde();
		List<TrainingSpiel> spiele = runde.spiele();
		int letzteZeile = ERSTE_SPIELZEILE + spiele.size() - 1;
		schreibeKopf(konfiguration, titel);
		schreibeSpiele(ergebnis, konfiguration.isAnwurfAuslosen());
		schreibeBahnen(konfiguration, spiele, letzteZeile);
		if (!lieblingsbahnen.isEmpty()) {
			schreibeLieblingsbahnen(konfiguration, runde, lieblingsbahnen);
		}
		formatiereSpiele(konfiguration, letzteZeile);
		return letzteZeile;
	}

	// ── Kopf ────────────────────────────────────────────────────────────────────────────────

	/** Titel über den Spielerspalten, darunter Mannschaft A und B; Anwurf-Kopf wie in der Spielrunde. */
	private void schreibeKopf(TrainingKonfigurationSheet konfiguration, String titel) throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		Integer kopfFarbe = konfiguration.getSpielRundeHeaderFarbe();

		StringCellValue kopf = StringCellValue.from(sheet, Position.from(ERSTE_SPALTE_A, ZEILE_TITEL), titel)
				.setEndPosMergeSpalte(LETZTE_SPALTE).setCharWeight(FontWeight.BOLD)
				.setHoriJustify(CellHoriJustify.CENTER).setVertJustify(CellVertJustify2.CENTER)
				.setBorder(BorderFactory.from().allThin().toBorder()).setCharHeight(SCHRIFT_TITEL)
				.setCellBackColor(kopfFarbe).setShrinkToFit(true);
		getSheetHelper().setStringValueInCell(kopf);

		kopf.setValue(I18n.get("column.header.mannschaft.a")).setPos(Position.from(ERSTE_SPALTE_A, ZEILE_KOPF))
				.setEndPosMergeSpalte(ERSTE_SPALTE_B - 1)
				.setBorder(BorderFactory.from().allThin().doubleLn().forRight().toBorder());
		getSheetHelper().setStringValueInCell(kopf);
		kopf.setValue(I18n.get("column.header.mannschaft.b")).setPos(Position.from(ERSTE_SPALTE_B, ZEILE_KOPF))
				.setEndPosMergeSpalte(LETZTE_SPALTE).setBorder(BorderFactory.from().allThin().toBorder());
		getSheetHelper().setStringValueInCell(kopf);
		AnwurfSpalte.kopfUndBreite(getSheetHelper(), sheet, SPALTE_ANWURF, ZEILE_TITEL, kopfFarbe,
				konfiguration.isAnwurfAuslosen());
	}

	/** Spielerspalten wie in der Supermêlée-Spielrunde; Spieler-Nr und erfüllte Wünsche sieht der Anwender nicht. */
	private void setzeSpaltenbreitenUndVerlaufAusblenden() throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		for (int spalte = ERSTE_SPALTE_A; spalte <= LETZTE_SPALTE; spalte++) {
			getSheetHelper().setColumnWidth(sheet, spalte, BREITE_SPIELER);
		}
		for (int spalte = ERSTE_SPALTE_NR; spalte <= SPALTE_WUNSCH_B; spalte++) {
			getSheetHelper().setColumnVisible(sheet, spalte, false);
		}
	}

	/**
	 * Wie in der Supermêlée-Spielrunde: Je Mannschaftsseite wird die Spalte des dritten Spielers ausgeblendet, wenn auf
	 * dieser Seite keine Triplette steht. Beide Seiten getrennt, denn eine einzelne Triplette steht nur auf einer.
	 */
	private void dritteSpalteOhneTripletteAusblenden(List<TrainingSpiel> spiele) throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		if (!hatTripletteInMannschaftA(spiele)) {
			getSheetHelper().setColumnVisible(sheet, ERSTE_SPALTE_B - 1, false);
		}
		if (!hatTripletteInMannschaftB(spiele)) {
			getSheetHelper().setColumnVisible(sheet, LETZTE_SPALTE, false);
		}
	}

	static boolean hatTripletteInMannschaftA(List<TrainingSpiel> spiele) {
		return spiele.stream().anyMatch(spiel -> spiel.a().istTriplette());
	}

	static boolean hatTripletteInMannschaftB(List<TrainingSpiel> spiele) {
		return spiele.stream().anyMatch(spiel -> spiel.b().filter(TrainingFormation::istTriplette).isPresent());
	}

	// ── Spiele ──────────────────────────────────────────────────────────────────────────────

	/**
	 * Anwurf, Spieler beider Seiten und ausgeblendet ihre Spieler-Nr und erfüllten Wunschgegner als ein Block; spielfrei
	 * steht bei Mannschaft B und hat keinen Anwurf.
	 */
	private void schreibeSpiele(TrainingAuslosungErgebnis ergebnis, boolean anwurfAuslosen)
			throws GenerateException {
		RangeData daten = new RangeData();
		for (TrainingSpiel spiel : ergebnis.runde().spiele()) {
			RowData zeile = daten.addNewRow();
			zeile.newString(anwurfAuslosen && !spiel.istSpielfrei() ? Anwurf.wuerfle().name() : "");
			schreibeNamen(zeile, spiel.a());
			if (spiel.istSpielfrei()) {
				zeile.newString(I18n.get("training.auslosung.spielfrei"));
				zeile.newEmpty();
				zeile.newEmpty();
			} else {
				schreibeNamen(zeile, spiel.b().orElseThrow());
			}
			schreibeNummern(zeile, spiel.a());
			if (spiel.istSpielfrei()) {
				IntStream.range(0, TrainingFormation.TRIPLETTE).forEach(i -> zeile.newEmpty());
			} else {
				schreibeNummern(zeile, spiel.b().orElseThrow());
			}
			zeile.newString(spiel.istSpielfrei() ? "" : erfuellterWunsch(ergebnis, spiel.a()));
			zeile.newString(spiel.b().map(b -> erfuellterWunsch(ergebnis, b)).orElse(""));
		}
		RangeHelper.from(this, daten.getRangePosition(Position.from(SPALTE_ANWURF, ERSTE_SPIELZEILE)))
				.setDataInRange(daten);
	}

	private static String erfuellterWunsch(TrainingAuslosungErgebnis ergebnis, TrainingFormation formation) {
		return ergebnis.erfuellterWunschVon(formation).map(wunsch -> wunsch.ziel().schluessel()).orElse("");
	}

	private static void schreibeNamen(RowData zeile, TrainingFormation formation) {
		List<String> namen = formation.spieler();
		for (int i = 0; i < TrainingFormation.TRIPLETTE; i++) {
			if (i < namen.size()) {
				zeile.newString(namen.get(i));
			} else {
				zeile.newEmpty();
			}
		}
	}

	private static void schreibeNummern(RowData zeile, TrainingFormation formation) {
		List<Integer> nummern = formation.spielerNr();
		for (int i = 0; i < TrainingFormation.TRIPLETTE; i++) {
			if (i < nummern.size()) {
				zeile.newInt(nummern.get(i));
			} else {
				zeile.newEmpty();
			}
		}
	}

	/** Bahnspalte wie in der Spielrunde; ein spielfreies Spiel belegt keine Bahn. */
	private void schreibeBahnen(TrainingKonfigurationSheet konfiguration, List<TrainingSpiel> spiele,
			int letzteZeile) throws GenerateException {
		Set<Integer> spielfrei = IntStream.range(0, spiele.size()).filter(i -> spiele.get(i).istSpielfrei()).boxed()
				.collect(Collectors.toUnmodifiableSet());
		spielrundeHelper(konfiguration).datenErsteSpalte(konfiguration.getSpielrundeSpielbahn(), ERSTE_SPIELZEILE,
				letzteZeile, SPALTE_BAHN, ZEILE_TITEL, konfiguration.getSpielRundeHeaderFarbe(),
				BahnBelegung.ganzeRunde(konfiguration.getBahnVorrat(), spielfrei));
	}

	/** Lieblingsbahnen gelten nur, wenn der PTM die Bahnen vergibt (durchnummerieren oder zufällig). */
	private static boolean mitLieblingsbahnen(SpielrundeSpielbahn modus) {
		return modus == SpielrundeSpielbahn.N || modus == SpielrundeSpielbahn.R;
	}

	/** Ersetzt die Bahnen durch die Vergabe nach Lieblingsbahnen ({@link TrainingBahnVergabe}). */
	private void schreibeLieblingsbahnen(TrainingKonfigurationSheet konfiguration, TrainingRunde runde,
			Map<String, SortedSet<Integer>> lieblingsbahnen) throws GenerateException {
		RangeData daten = new RangeData();
		for (Optional<Integer> bahn : TrainingBahnVergabe.vergib(runde.spiele(), runde.nr(),
				konfiguration.getBahnVorrat(), lieblingsbahnen,
				konfiguration.getSpielrundeSpielbahn() == SpielrundeSpielbahn.R)) {
			RowData zeile = daten.addNewRow();
			bahn.ifPresentOrElse(zeile::newInt, zeile::newEmpty);
		}
		RangeHelper.from(this, daten.getRangePosition(Position.from(SPALTE_BAHN, ERSTE_SPIELZEILE)))
				.setDataInRange(daten);
	}

	/** Rahmen, Zeilenhöhe, Zebra-Farben und Anwurf-Format wie in der Supermêlée-Spielrunde. */
	private void formatiereSpiele(TrainingKonfigurationSheet konfiguration, int letzteZeile)
			throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		SheetHelper helper = getSheetHelper();
		helper.setPropertyInRange(sheet,
				RangePosition.from(SPALTE_ANWURF, ERSTE_SPIELZEILE, ERSTE_SPALTE_B - 1, letzteZeile), TABLE_BORDER2,
				BorderFactory.from().allThin().boldLn().forTop().toBorder());
		helper.setPropertyInRange(sheet,
				RangePosition.from(ERSTE_SPALTE_B, ERSTE_SPIELZEILE, LETZTE_SPALTE, letzteZeile), TABLE_BORDER2,
				BorderFactory.from().allThin().boldLn().forTop().doubleLn().forLeft().toBorder());
		SpielpaarungTrennlinie.setzen(helper, sheet, SPALTE_BAHN, ERSTE_SPALTE_A, ZEILE_TITEL, letzteZeile);

		for (int zeile = ZEILE_TITEL; zeile <= letzteZeile; zeile++) {
			helper.setRowProperty(sheet, zeile, HEIGHT, ZEILEN_HOEHE);
		}

		RangePosition spieler = RangePosition.from(ERSTE_SPALTE_A, ERSTE_SPIELZEILE, LETZTE_SPALTE, letzteZeile);
		RangeHelper.from(this, spieler).setRangeProperties(RangeProperties.from().centerJustify()
				.setCharHeight(SCHRIFT_SPIELER).setShrinkToFit(true));

		spielrundeHelper(konfiguration).formatiereGeradeUngradeSpielpaarungen(this,
				RangePosition.from(SPALTE_ANWURF, ERSTE_SPIELZEILE, LETZTE_SPALTE, letzteZeile),
				konfiguration.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfiguration.getSpielRundeHintergrundFarbeUnGeradeStyle());

		RangePosition anwurf = RangePosition.from(SPALTE_ANWURF, ERSTE_SPIELZEILE, SPALTE_ANWURF, letzteZeile);
		RangeHelper.from(this, anwurf).setRangeProperties(RangeProperties.from().centerJustify());
		AnwurfSpalte.datenFormatieren(helper, sheet, anwurf);
	}

	private SpielrundeHelper spielrundeHelper(TrainingKonfigurationSheet konfiguration) {
		return new SpielrundeHelper(this, konfiguration.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfiguration.getSpielRundeHintergrundFarbeUnGeradeStyle());
	}

	// ── Bilanz und Druck ────────────────────────────────────────────────────────────────────

	/**
	 * Schreibt die nicht leeren Texte untereinander, eine Leerzeile unter der letzten Spielzeile.
	 *
	 * @return letzte Zeile der Bilanz
	 */
	private int schreibeBilanz(List<String> texte, int letzteZeile) throws GenerateException {
		int zeile = letzteZeile + 1;
		for (String text : texte.stream().filter(text -> !text.isEmpty()).toList()) {
			zeile++;
			getSheetHelper().setStringValueInCell(StringCellValue
					.from(getXSpreadSheet(), Position.from(SPALTE_BAHN, zeile), text)
					.setEndPosMergeSpalte(LETZTE_SPALTE).setShrinkToFit(true));
		}
		return zeile;
	}

	/** Kennzahlen und Auffälligkeiten der Runde in einer Zeile. */
	static String bilanz(TrainingAuslosungErgebnis ergebnis) {
		TrainingRunde runde = ergebnis.runde();
		List<String> teile = new ArrayList<>();
		teile.add(I18n.get("training.bilanz.basis", ergebnis.anzahlSpieler(), ergebnis.anzahlDoubletten(),
				ergebnis.anzahlTripletten()));
		if (runde.mitspielerWiederholungen() > 0) {
			teile.add(I18n.get("training.bilanz.mitspieler", runde.mitspielerWiederholungen()));
		}
		if (runde.gegnerWiederholungen() > 0) {
			teile.add(I18n.get("training.bilanz.gegner", runde.gegnerWiederholungen()));
		}
		if (runde.anzahlDoubletteGegenTriplette() > 0) {
			teile.add(I18n.get("training.bilanz.dgegent", runde.anzahlDoubletteGegenTriplette()));
		}
		if (runde.anzahlInnerhalbEinerMannschaft() > 0) {
			teile.add(I18n.get("training.bilanz.innerhalb", runde.anzahlInnerhalbEinerMannschaft()));
		}
		if (runde.hatSpielfrei()) {
			teile.add(I18n.get("training.bilanz.spielfrei"));
		}
		if (!ergebnis.zuFesterFormation().isEmpty()) {
			teile.add(I18n.get("training.bilanz.zu.fester.formation", String.join(", ", ergebnis.zuFesterFormation())));
		}
		if (!ergebnis.ohneVollstaendigeFormation().isEmpty()) {
			teile.add(I18n.get("training.bilanz.unvollstaendig",
					String.join(", ", ergebnis.ohneVollstaendigeFormation())));
		}
		return String.join(TRENNER, teile);
	}

	/**
	 * Erfüllte, offene und nicht berücksichtigte Wunschgegner in einer Zeile; leer, wenn niemand einen eingetragen hat.
	 *
	 * @param ungueltige Spieler, deren Wunschgegner nicht berücksichtigt wird
	 */
	static String wunschBilanz(TrainingAuslosungErgebnis ergebnis, List<String> ungueltige) {
		List<String> teile = new ArrayList<>();
		if (!ergebnis.erfuellteWuensche().isEmpty()) {
			teile.add(I18n.get("training.bilanz.wunsch.erfuellt", formationen(ergebnis.erfuellteWuensche())));
		}
		if (!ergebnis.offeneWuensche().isEmpty()) {
			teile.add(I18n.get("training.bilanz.wunsch.offen", formationen(ergebnis.offeneWuensche())));
		}
		if (!ungueltige.isEmpty()) {
			teile.add(I18n.get("training.bilanz.wunsch.ungueltig", String.join(", ", ungueltige)));
		}
		return String.join(TRENNER, teile);
	}

	/** Die wünschenden Formationen, z.&nbsp;B. „1. Mannschaft/2, 2. Mannschaft/1“. */
	private static String formationen(List<TrainingWunsch> wuensche) {
		return wuensche.stream().map(wunsch -> TrainingWuensche.anzeige(wunsch.von()))
				.collect(Collectors.joining(", "));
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
