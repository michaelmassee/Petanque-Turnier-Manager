/*
 * Erstellung 10.11.2019 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.TreeMap;
import java.util.SortedMap;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.ConditionOperator;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.addins.GlobalImpl;
import de.petanqueturniermanager.exception.DoppelteStartnummerException;
import de.petanqueturniermanager.exception.DoppelterNameException;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SortHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.model.IMeldungen;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;

/**
 * @author Michael Massee
 *
 */
public class MeldeListeHelper<MLD_LIST_TYPE, MLDTYPE> implements MeldeListeKonstanten {

	/** Gültige Werte einer Spieltag-Spalte: gespielt bzw. ausgesetzt (leer = nicht dabei). */
	private static final List<Integer> GUELTIGE_SPIELTAG_WERTE = List.of(SpielrundeGespielt.JA.getId(),
			SpielrundeGespielt.AUSGESETZT.getId());
	/** Meldelistenzeile für PTM.ALG.TEAMANZEIGE: Index 0 = Teamnummer, Index 1 = Teamname bzw. Spieler 1. */
	private static final String MELDELISTE_ZEILE_AB_SPALTE_A = "$A$1:$Z$999";
	/** Wie {@link #MELDELISTE_ZEILE_AB_SPALTE_A}, um die Teamname-Spalte verschoben (Index 1 = Spieler 1). */
	private static final String MELDELISTE_ZEILE_AB_SPALTE_B = "$B$1:$Z$999";

	private final IMeldeliste<MLD_LIST_TYPE, MLDTYPE> meldeListe;
	private final String metadatenSchluessel;

	public MeldeListeHelper(IMeldeliste<MLD_LIST_TYPE, MLDTYPE> newMeldeListe, String metadatenSchluessel) {
		meldeListe = checkNotNull(newMeldeListe);
		checkArgument(StringUtils.isNotBlank(metadatenSchluessel));
		this.metadatenSchluessel = metadatenSchluessel;
	}

	public void insertFormulaFuerDoppelteSpielerNrGeradeUngradeFarbe(int letzteDatenZeile, ISheet sheet,
			MeldungenHintergrundFarbeGeradeStyle meldungenHintergrundFarbeGeradeStyle,
			MeldungenHintergrundFarbeUnGeradeStyle meldungenHintergrundFarbeUnGeradeStyle) throws GenerateException {

		RangePosition nrSetPosRange = RangePosition.from(SPIELER_NR_SPALTE, ERSTE_DATEN_ZEILE, SPIELER_NR_SPALTE,
				letzteDatenZeile);
		String conditionfindDoppeltNr = "COUNTIF(" + Position.from(SPIELER_NR_SPALTE, 0).getSpalteAddressWith$() + ";"
				+ ConditionalFormatHelper.FORMULA_CURRENT_CELL + ")>1";
		ConditionalFormatHelper.from(sheet, nrSetPosRange).clear()
				.formulaIsText().styleIsFehler().applyAndDoReset()
				.formula1(conditionfindDoppeltNr).operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset()
				// nr muss >0 und <999 sein
				.formula1("0").formula2("" + MeldungenSpalte.MAX_ANZ_MELDUNGEN)
				.operator(ConditionOperator.NOT_BETWEEN).styleIsFehler().applyAndDoReset();
		SheetHelper.faerbeZeilenAbwechselnd(sheet, nrSetPosRange,
				meldungenHintergrundFarbeGeradeStyle.getFarbe(),
				meldungenHintergrundFarbeUnGeradeStyle.getFarbe());

	}

	public void insertFormulaFuerDoppelteNamenGeradeUngradeFarbe(int erstNameSpalte, int letzteNamespalte,
			int letzteDatenZeile, ISheet sheet,
			MeldungenHintergrundFarbeGeradeStyle meldungenHintergrundFarbeGeradeStyle,
			MeldungenHintergrundFarbeUnGeradeStyle meldungenHintergrundFarbeUnGeradeStyle) throws GenerateException {
		// -----------------------------------------------
		// Spieler Namen prüfen auf doppelte namen
		// -----------------------------------------------
		RangePosition nameSetPosRange = RangePosition.from(erstNameSpalte, ERSTE_DATEN_ZEILE, letzteNamespalte,
				letzteDatenZeile);
		String conditionfindDoppeltNamen;
		if (erstNameSpalte == letzteNamespalte) {
			conditionfindDoppeltNamen = "COUNTIF(" + Position.from(erstNameSpalte, 0).getSpalteAddressWith$() + ";"
					+ ConditionalFormatHelper.FORMULA_CURRENT_CELL + ")>1";
		} else {
			// Mehrere Namens-Spalten (z.B. Vorname+Nachname): Kombination per COUNTIFS prüfen.
			// Suchbereich absolut ($B$3:$B$1000), Suchkriterium mit relativer Zeile ($B3), damit es pro Zeile
			// mitläuft.
			final int ankerZeile = ERSTE_DATEN_ZEILE + 1; // 1-basiert für Zell-Adresse
			final int endZeile = MeldungenSpalte.MAX_ANZ_MELDUNGEN + 1;
			StringBuilder sb = new StringBuilder("COUNTIFS(");
			for (int sp = erstNameSpalte; sp <= letzteNamespalte; sp++) {
				if (sp > erstNameSpalte) {
					sb.append(';');
				}
				// Nur der Spaltenbuchstabe – getSpalteAddressWith$() liefert die ganze Spalte ("$B:$B"), mit
				// angehängter Zeile entstand "$B:$B3:$B:$B1000" (Err:525, die Regel griff nie).
				String spalteAbs = "$" + Position.from(sp, 0).getSpalteString();
				sb.append(spalteAbs).append('$').append(ankerZeile).append(":").append(spalteAbs).append('$')
						.append(endZeile).append(';').append(spalteAbs).append(ankerZeile);
			}
			sb.append(")>1");
			conditionfindDoppeltNamen = sb.toString();
		}
		ConditionalFormatHelper.from(sheet, nameSetPosRange).clear()
				.formula1(conditionfindDoppeltNamen).operator(ConditionOperator.FORMULA).styleIsFehler()
				.applyAndDoReset();
		SheetHelper.faerbeZeilenAbwechselnd(sheet, nameSetPosRange,
				meldungenHintergrundFarbeGeradeStyle.getFarbe(),
				meldungenHintergrundFarbeUnGeradeStyle.getFarbe());
		// -----------------------------------------------
	}

	/**
	 * Markiert einen Spieler rot, wenn seine Vor-/Nachname-Kombination in einer
	 * beliebigen Spielerposition der Meldeliste nochmals vorkommt. Bei Teamlisten
	 * sind die Namenspaare nicht zusammenhängend (z.B. Vorname 1, Nachname 1,
	 * Vorname 2, Nachname 2); eine einzelne COUNTIFS-Formel über den gesamten
	 * Bereich würde diese Spalten fälschlich als einen Namen behandeln.
	 */
	public static void insertFormulaFuerDoppelteSpielerNamen(int[] vornameSpalten, int[] nachnameSpalten,
			int ersteDatenZeile, int letzteDatenZeile, ISheet sheet) throws GenerateException {
		checkArgument(vornameSpalten.length > 0 && vornameSpalten.length == nachnameSpalten.length,
				"Vor- und Nachnamensspalten müssen paarweise angegeben werden");
		for (int spieler = 0; spieler < vornameSpalten.length; spieler++) {
			int vornameSpalte = vornameSpalten[spieler];
			int nachnameSpalte = nachnameSpalten[spieler];
			RangePosition nameRange = RangePosition.from(vornameSpalte, ersteDatenZeile, nachnameSpalte,
					letzteDatenZeile);
			String formel = doppelteSpielerNamenFormel(vornameSpalten, nachnameSpalten, vornameSpalte, nachnameSpalte,
					ersteDatenZeile);
			ConditionalFormatHelper.from(sheet, nameRange).clear()
					.formula1(formel).operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset();
			// Die Duplikat-Prüfung ersetzt ihre bedingten Formate vollständig. Die
			// Editierfarbe muss deshalb erst danach angehängt werden: Fehler bleibt
			// vorrangig, leere bzw. gültige Namenszellen bleiben klar als Eingabefeld
			// erkennbar (statt wieder die blaue Standard-Zeilenfarbe zu erhalten).
			EditierbaresZelleFormatHelper.anwenden(sheet, nameRange);
		}
	}

	/**
	 * Bedingung der Duplikat-Fehlerregel für ein einzelnes Vor-/Nachnamen-Spaltenpaar: wahr, wenn die Kombination
	 * der Zeile im Bereich ab {@code ersteDatenZeile} mehrfach vorkommt. Für Blätter, deren Namensspalten nicht
	 * editierbar sind und deshalb ohne Editierfarbe auskommen (Training).
	 */
	public static String doppelteSpielerNamenFormel(int vornameSpalte, int nachnameSpalte, int ersteDatenZeile) {
		return doppelteSpielerNamenFormel(new int[] { vornameSpalte }, new int[] { nachnameSpalte }, vornameSpalte,
				nachnameSpalte, ersteDatenZeile);
	}

	private static String doppelteSpielerNamenFormel(int[] vornameSpalten, int[] nachnameSpalten, int vornameSpalte,
			int nachnameSpalte, int ersteDatenZeile) {
		String vornameAktuell = absoluteSpalteRelativeZeile(vornameSpalte, ersteDatenZeile);
		String nachnameAktuell = absoluteSpalteRelativeZeile(nachnameSpalte, ersteDatenZeile);
		// COUNTIFS direkt auf den Zellbereichen: ignoriert Groß-/Kleinschreibung und ist schnell (LO puffert
		// die Bereiche). Bereinigte Arrays (TRIM/CLEAN über den Bereich) gehen nicht – COUNTIFS liefert dafür
		// Err:504 –, und SUMPRODUCT darüber macht jede Eingabe spürbar langsam.
		StringBuilder treffer = new StringBuilder();
		for (int spieler = 0; spieler < vornameSpalten.length; spieler++) {
			if (spieler > 0) {
				treffer.append('+');
			}
			treffer.append("COUNTIFS(")
					.append(absoluteBereich(vornameSpalten[spieler], ersteDatenZeile)).append(';').append(vornameAktuell)
					.append(';').append(absoluteBereich(nachnameSpalten[spieler], ersteDatenZeile)).append(';')
					.append(nachnameAktuell).append(')');
		}
		return "AND(" + vornameAktuell + "<>\"\";" + nachnameAktuell + "<>\"\";(" + treffer + ")>1)";
	}

	private static String absoluteBereich(int spalte, int ersteDatenZeile) {
		return "$" + Position.from(spalte, ersteDatenZeile).getSpalteString() + "$" + (ersteDatenZeile + 1)
				+ ":$" + Position.from(spalte, letzteMeldungZeile()).getSpalteString() + "$" + (letzteMeldungZeile() + 1);
	}

	private static String absoluteSpalteRelativeZeile(int spalte, int ersteDatenZeile) {
		return "$" + Position.from(spalte, ersteDatenZeile).getSpalteString() + (ersteDatenZeile + 1);
	}

	private static int letzteMeldungZeile() {
		return MeldungenSpalte.MAX_ANZ_MELDUNGEN;
	}

	public void insertFormulaSetzpositionGeradeUngradeFarbe(int letzteDatenZeile, ISheet sheet,
			MeldungenHintergrundFarbeGeradeStyle geradeStyle,
			MeldungenHintergrundFarbeUnGeradeStyle ungeradeStyle) throws GenerateException {
		int setzposSpalte = setzPositionSpalte();
		var setzposRangePos = RangePosition.from(setzposSpalte, ERSTE_DATEN_ZEILE, setzposSpalte, letzteDatenZeile);
		ConditionalFormatHelper.from(sheet, setzposRangePos).clear()
				.formula1(setzpositionUngueltigFormel()).operator(ConditionOperator.FORMULA)
				.styleIsFehler().applyAndDoReset();
		SheetHelper.faerbeZeilenAbwechselnd(sheet, setzposRangePos,
				geradeStyle.getFarbe(), ungeradeStyle.getFarbe());
	}

	public void insertFormulaSpieltageSpaltenGeradeUngradeFarbe(int letzteDatenZeile, int letzteSpieltagSpalte,
			ISheet sheet, MeldungenHintergrundFarbeGeradeStyle geradeStyle,
			MeldungenHintergrundFarbeUnGeradeStyle ungeradeStyle) throws GenerateException {
		var spieltageRangePos = RangePosition.from(ersteSpieltagSpalte(), ERSTE_DATEN_ZEILE,
				letzteSpieltagSpalte, letzteDatenZeile);
		setzeAktivDatengueltigkeit(sheet, spieltageRangePos, GUELTIGE_SPIELTAG_WERTE);
		// Fehlerfarbe nach derselben Regel wie die Datengültigkeit, damit z.B. eine 0 aus älteren
		// Dateien markiert wird statt still als gültig durchzugehen.
		ConditionalFormatHelper.from(sheet, spieltageRangePos).clear()
				.formula1(aktivUngueltigFormel(GUELTIGE_SPIELTAG_WERTE)).operator(ConditionOperator.FORMULA)
				.styleIsFehler().applyAndDoReset();
		SheetHelper.faerbeZeilenAbwechselnd(sheet, spieltageRangePos,
				geradeStyle.getFarbe(), ungeradeStyle.getFarbe());
	}

	/**
	 * Löscht Werte in der Aktiv-Spalte, die weder leer noch in {@code gueltigeWerte} enthalten sind –
	 * Gegenstück zur Fehlerfarben-Markierung in {@link #formatiereAktivSpalteFehlerfarbe}, damit ein
	 * Refresh/Vollaufbau ungültige Werte nicht dauerhaft stehen lässt. Zusätzlich wird ein
	 * Aktiv-Wert ohne zugehörige Meldung (Namens-/Teamname-Spalte {@code zeilenKennungSpalte} leer)
	 * gelöscht, sonst bleibt ein "verwaister" Aktiv-Wert stehen, wenn eine Meldung entfernt wird,
	 * ohne die Aktiv-Zelle selbst zu leeren.
	 */
	public void bereinigeUngueltigeAktivWerte(int aktivSpalte, int zeilenKennungSpalte, int ersteDatenZeile,
			int letzteDatenZeile, List<Integer> gueltigeWerte) throws GenerateException {
		XSpreadsheet xSheet = getXSpreadSheet();
		for (int zeile = ersteDatenZeile; zeile <= letzteDatenZeile; zeile++) {
			Position pos = Position.from(aktivSpalte, zeile);
			if (istZelleWirklichLeer(xSheet, pos)) {
				continue;
			}
			String name = meldeListe.getSheetHelper().getTextFromCell(xSheet, Position.from(zeilenKennungSpalte, zeile));
			int wert = meldeListe.getSheetHelper().getIntFromCell(xSheet, pos);
			if (StringUtils.isBlank(name) || !gueltigeWerte.contains(wert)) {
				meldeListe.getSheetHelper().clearValInCell(xSheet, pos);
			}
		}
	}

	/**
	 * Prüft, ob eine Zelle wirklich leer ist (kein Inhalt, auch kein reines Leerzeichen) – im
	 * Unterschied zu {@link de.petanqueturniermanager.helper.sheet.SheetHelper#getTextFromCell}, das
	 * den Inhalt trimmt und eine Zelle mit nur Leerzeichen fälschlich wie eine leere Zelle aussehen
	 * lässt. Ein Leerzeichen ist selbst kein gültiger Aktiv-/SP-Wert und muss beim Refresh bereinigt
	 * statt übersprungen werden.
	 */
	private boolean istZelleWirklichLeer(XSpreadsheet xSheet, Position pos) throws GenerateException {
		var xText = meldeListe.getSheetHelper().getXTextFromCell(xSheet, pos);
		return xText == null || xText.getString() == null || xText.getString().isEmpty();
	}

	/**
	 * Bedingte Formatierung der Aktiv-Spalte: Fehlerfarbe wenn die Zelle weder leer noch in
	 * {@code gueltigeWerte} enthalten ist. Die Zeilenfarbe wird nie als bedingte Formatierung,
	 * sondern direkt per {@link SheetHelper#faerbeZeilenAbwechselnd} gesetzt.
	 */
	public void formatiereAktivSpalteFehlerfarbe(ISheet sheet, RangePosition aktivRange, List<Integer> gueltigeWerte)
			throws GenerateException {
		setzeAktivDatengueltigkeit(sheet, aktivRange, gueltigeWerte);
		ConditionalFormatHelper.from(sheet, aktivRange).clear()
				.formula1(aktivUngueltigFormel(gueltigeWerte)).operator(ConditionOperator.FORMULA)
				.styleIsFehler().applyAndDoReset();
	}

	private static String aktivUngueltigFormel(List<Integer> gueltigeWerte) {
		StringBuilder kondAktivUngueltig = new StringBuilder("AND(NOT(ISBLANK(")
				.append(ConditionalFormatHelper.FORMULA_CURRENT_CELL).append("))");
		for (Integer wert : gueltigeWerte) {
			kondAktivUngueltig.append(';').append(ConditionalFormatHelper.FORMULA_CURRENT_CELL).append("<>").append(wert);
		}
		return kondAktivUngueltig.append(')').toString();
	}

	/**
	 * Richtet eine native Calc-Auswahlliste für die Aktiv-Spalte ein. Leer bleibt bewusst erlaubt:
	 * eine leere Zelle bedeutet, dass die Meldung nicht teilnimmt. Die Werte werden weiterhin als
	 * Zahlen gespeichert, damit bestehende Turnierdateien und die Ausloselogik kompatibel bleiben.
	 */
	public static void setzeAktivDatengueltigkeit(ISheet sheet, RangePosition aktivRange,
			List<Integer> gueltigeWerte) throws GenerateException {
		boolean nurAktiv = gueltigeWerte.size() == 1;
		DatengueltigkeitHelper.setzeZahlenListe(sheet, aktivRange, gueltigeWerte,
				new DatengueltigkeitHelper.Meldungen("meldeliste.aktiv.eingabehilfe.titel",
						nurAktiv ? "meldeliste.aktiv.eingabehilfe.jgj" : "meldeliste.aktiv.eingabehilfe.standard",
						"meldeliste.aktiv.fehler.titel",
						nurAktiv ? "meldeliste.aktiv.fehler.jgj" : "meldeliste.aktiv.fehler.standard",
						"datengueltigkeit.spalte.aktiv"));
	}

	/**
	 * Richtet für die Mêlée-Anmeldung eine native Calc-Auswahlliste für Check-ins ein. Eine leere
	 * Zelle bedeutet nicht eingecheckt; {@value MeleeAnmeldungKonstanten#MARKIERUNG} markiert die
	 * Teilnahme an der späteren Team-Auslosung.
	 */
	public static void setzeMeleeEingechecktDatengueltigkeit(ISheet sheet, RangePosition eingechecktRange)
			throws GenerateException {
		DatengueltigkeitHelper.setzeTextListe(sheet, eingechecktRange, List.of(MeleeAnmeldungKonstanten.MARKIERUNG),
				new DatengueltigkeitHelper.Meldungen("melee.anmeldung.eingecheckt.eingabehilfe.titel",
						"melee.anmeldung.eingecheckt.eingabehilfe", "melee.anmeldung.eingecheckt.fehler.titel",
						"melee.anmeldung.eingecheckt.fehler", "datengueltigkeit.spalte.checkin"));
	}

	/**
	 * Löscht Werte in der Setzpositions-Spalte, die weder leer noch eine gültige nicht-negative
	 * Ganzzahl sind – Gegenstück zur Fehlerfarben-Markierung in
	 * {@link #formatiereSetzpositionSpalteFehlerfarbe}, damit ein Refresh/Vollaufbau ungültige Werte
	 * (Text, Dezimalzahlen, negative Zahlen) nicht dauerhaft stehen lässt. 0 bleibt gültig (= "kein
	 * Setzstatus"). Zusätzlich wird eine SP ohne zugehörige Meldung (Namens-/Teamname-Spalte
	 * {@code zeilenKennungSpalte} leer) gelöscht, sonst bleibt ein "verwaister" SP-Wert stehen,
	 * wenn eine Meldung entfernt wird, ohne die SP-Zelle selbst zu leeren.
	 */
	public void bereinigeUngueltigeSetzpositionWerte(int setzposSpalte, int zeilenKennungSpalte, int ersteDatenZeile,
			int letzteDatenZeile) throws GenerateException {
		XSpreadsheet xSheet = getXSpreadSheet();
		for (int zeile = ersteDatenZeile; zeile <= letzteDatenZeile; zeile++) {
			Position pos = Position.from(setzposSpalte, zeile);
			if (istZelleWirklichLeer(xSheet, pos)) {
				continue;
			}
			String name = meldeListe.getSheetHelper().getTextFromCell(xSheet, Position.from(zeilenKennungSpalte, zeile));
			if (StringUtils.isBlank(name) || meldeListe.getSheetHelper().getIntFromCell(xSheet, pos) < 0) {
				meldeListe.getSheetHelper().clearValInCell(xSheet, pos);
			}
		}
	}

	/**
	 * Bedingte Formatierung der Setzpositions-Spalte: Fehlerfarbe wenn die Zelle weder leer noch eine
	 * gültige nicht-negative Ganzzahl ist (0 = "kein Setzstatus", erlaubt und beabsichtigt). Die
	 * Zeilenfarbe wird nie als bedingte Formatierung, sondern direkt per
	 * {@link SheetHelper#faerbeZeilenAbwechselnd} gesetzt.
	 */
	public static void formatiereSetzpositionSpalteFehlerfarbe(ISheet sheet, RangePosition spRange)
			throws GenerateException {
		DatengueltigkeitHelper.setzeNichtNegativeGanzzahl(sheet, spRange);
		ConditionalFormatHelper.from(sheet, spRange).clear()
				.formula1(setzpositionUngueltigFormel()).operator(ConditionOperator.FORMULA)
				.styleIsFehler().applyAndDoReset();
	}

	private static String setzpositionUngueltigFormel() {
		String zelle = ConditionalFormatHelper.FORMULA_CURRENT_CELL;
		// IF-Guard statt OR(NOT(ISNUMBER(..));..): OR() propagiert Fehler aus INT()/<>-Vergleich
		// bei Textwerten (kein Short-Circuit in Calc), wodurch die Formel #VALUE! statt TRUE
		// liefert und die Fehlerfarbe für Text ausbleibt.
		return "AND(NOT(ISBLANK(" + zelle + "));IF(ISNUMBER(" + zelle + ");OR(" + zelle + "<0;" + zelle + "<>INT("
				+ zelle + "));TRUE))";
	}

	/**
	 *
	 * @param spalteNr 0 = erste spalte
	 * @param isAscending
	 * @throws GenerateException
	 */

	public void doSort(int spalteNr, boolean isAscending) throws GenerateException {
		int letzteSpielZeile = meldeListe.getMeldungenSpalte().letzteZeileMitSpielerName();
		if (letzteSpielZeile > meldeListe.getErsteDatenZiele()) { // daten vorhanden
			RangePosition rangeToSort = datenBereich(meldeListe.getErsteDatenZiele(), letzteSpielZeile);
			SortHelper.from(meldeListe, rangeToSort).spalteToSort(spalteNr).aufSteigendSortieren(isAscending).doSort();
		}
	}

	/** Datenzeilen von der Nr-Spalte bis einschließlich der letzten Spieltag-Spalte; die UUID steckt in der Nr-Zelle. */
	private RangePosition datenBereich(int ersteZeile, int letzteZeile) throws GenerateException {
		return RangePosition.from(SPIELER_NR_SPALTE, ersteZeile, meldeListe.letzteSpielTagSpalte(), letzteZeile);
	}

	/**
	 * prüft auf doppelte spieler nr oder namen
	 *
	 * @return
	 * @throws GenerateException wenn doppelt daten
	 */
	public void testDoppelteMeldungen() throws GenerateException {
		meldeListe.processBoxinfo("processbox.meldeliste.pruefe.doppelte");
		XSpreadsheet xSheet = getXSpreadSheet();

		int letzteSpielZeile = meldeListe.getMeldungenSpalte().letzteZeileMitSpielerName();
		if (letzteSpielZeile < meldeListe.getErsteDatenZiele()) { // daten vorhanden ?
			MeldelisteBlockade.aufgehoben(meldeListe.getWorkingSpreadsheet());
			return; // keine Daten
		}

		doSort(SPIELER_NR_SPALTE, false); // hoechste nummer oben, ohne nummer nach unten

		// Fehler-Markierung eines vorherigen Laufs zurücksetzen: die Prüfung bricht beim ersten
		// gefundenen Duplikat ab (throw) und markiert daher immer nur die eine Fundstelle. Ohne
		// Reset bliebe eine bereits korrigierte Zeile aus einem früheren Lauf dauerhaft farbig,
		// weil kein Code-Pfad eine nicht mehr doppelte Zeile aktiv zurück auf Schwarz setzt.
		zuruecksetzenFehlerFarbe(letzteSpielZeile);

		// doppelte spieler Nummer entfernen !?!?!
		HashSet<Integer> spielrNrInSheet = new HashSet<>();
		HashSet<String> spielrNamenInSheet = new HashSet<>();

		int spielrNr;
		String spielerName;
		String[][] nrFormeln = leseNrFormeln(letzteSpielZeile);

		StringCellValue errStrCelVal = StringCellValue
				.from(xSheet, Position.from(meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte(),
						meldeListe.getErsteDatenZiele()))
				.setCharColor(ColorHelper.CHAR_COLOR_ORANGE);

		int letzteNamensSpalte = meldeListe.getMeldungenSpalte().getLetzteMeldungNameSpalte();

		for (int spielerZeilecntr = meldeListe.getErsteDatenZiele(); spielerZeilecntr <= letzteSpielZeile; spielerZeilecntr++) {
			// -------------------
			// Spieler nr testen
			// -------------------
			spielrNr = meldeListe.getSheetHelper().getIntFromCell(xSheet,
					Position.from(SPIELER_NR_SPALTE, spielerZeilecntr));
			if (spielrNr > 0) {
				if (spielrNrInSheet.contains(spielrNr)) {
					// Nur einfärben – die Nr-Zelle trägt die UUID, ihr Inhalt bleibt unangetastet.
					meldeListe.getSheetHelper().setPropertiesInRange(xSheet,
							RangePosition.from(SPIELER_NR_SPALTE, spielerZeilecntr, SPIELER_NR_SPALTE, spielerZeilecntr),
							CellProperties.from().setCharColor(ColorHelper.CHAR_COLOR_ORANGE));
					throw new DoppelteStartnummerException(spielrNr, I18n.get("error.meldeliste.spieler.nr", spielrNr));
				}
				spielrNrInSheet.add(spielrNr);
			} else if (nrZelle(nrFormeln, spielerZeilecntr).isEmpty()) {
				// ungültige Nr ohne UUID einfach löschen; Nr 0 mit UUID (frisch importiert) bekommt ihre Nr gleich
				meldeListe.getSheetHelper().clearValInCell(xSheet, Position.from(SPIELER_NR_SPALTE, spielerZeilecntr));
			}

			// -------------------
			// spieler namen testen
			// -------------------
			// Bei 2 Namens-Spalten (Supermelee Vorname+Nachname) Kombination als Dup-Schlüssel.
			spielerName = meldeListe.getMeldungenSpalte().leseSpielerNameZeile(xSheet, spielerZeilecntr);

			if (StringUtils.isNotEmpty(spielerName)) {
				if (spielrNamenInSheet.contains(cleanUpSpielerName(spielerName))) {
					// Error color in alle Namens-Spalten
					for (int sp = meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte();
							sp <= letzteNamensSpalte; sp++) {
						String zellValue = meldeListe.getSheetHelper().getTextFromCell(xSheet,
								Position.from(sp, spielerZeilecntr));
						meldeListe.getSheetHelper().setStringValueInCell(
								errStrCelVal.spalte(sp).setValue(zellValue).zeile(spielerZeilecntr));
					}
					// Erwartbare Eingabe-Validierung (Anwender muss den Namen selbst bereinigen),
					// kein Plugin-Fehler – daher nur als Warnung protokollieren (GenerateException(msg, true)).
					int calcZeile = spielerZeilecntr + 1;
					throw new DoppelterNameException(spielerName, calcZeile,
							I18n.get("error.meldeliste.spieler.name", spielerName, calcZeile));
				}
				spielrNamenInSheet.add(cleanUpSpielerName(spielerName));
			}
		}
		MeldelisteBlockade.aufgehoben(meldeListe.getWorkingSpreadsheet());
	}

	/**
	 * Setzt die Schriftfarbe der Nr- und Namens-/Teamname-Spalte im Datenbereich blockweise auf
	 * Schwarz zurück - Gegenstück zur Fehler-Markierung in {@link #testDoppelteMeldungen()}, die nur
	 * beim jeweils ersten gefundenen Duplikat greift und daher nie von sich aus wieder zurückgesetzt
	 * wird.
	 */
	private void zuruecksetzenFehlerFarbe(int letzteZeile) throws GenerateException {
		XSpreadsheet xSheet = getXSpreadSheet();
		int ersteZeile = meldeListe.getErsteDatenZiele();
		CellProperties schwarz = CellProperties.from().setCharColor(ColorHelper.CHAR_COLOR_BLACK);

		RangePosition nrRange = RangePosition.from(SPIELER_NR_SPALTE, ersteZeile, SPIELER_NR_SPALTE, letzteZeile);
		meldeListe.getSheetHelper().setPropertiesInRange(xSheet, nrRange, schwarz);

		int ersteNamenSpalte = meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte();
		int letzteNamenSpalte = meldeListe.getMeldungenSpalte().getLetzteMeldungNameSpalte();
		if (letzteNamenSpalte >= ersteNamenSpalte) {
			RangePosition namenRange = RangePosition.from(ersteNamenSpalte, ersteZeile, letzteNamenSpalte, letzteZeile);
			meldeListe.getSheetHelper().setPropertiesInRange(xSheet, namenRange, schwarz);
		}
	}

	/**
	 * wie {@link #testDoppelteMeldungen()}, fragt aber bei doppelter Startnummer den
	 * Anwender, ob nur die betroffenen Meldungen automatisch neu nummeriert werden sollen.
	 * Doppelte Spieler-Namen werden weiterhin sofort als Fehler gemeldet.
	 *
	 * @throws GenerateException wenn doppelte Namen gefunden wurden, oder der Anwender die
	 *                           automatische Neu-Nummerierung ablehnt
	 */
	public void pruefeUndKorrigiereDoppelteStartnummern() throws GenerateException {
		while (true) {
			try {
				testDoppelteMeldungen();
				return;
			} catch (DoppelteStartnummerException doppelteStartnummerExc) {
				if (!sollAutomatischNeuNummeriertWerden(doppelteStartnummerExc.getStartnummer())) {
					throw doppelteStartnummerExc;
				}
				korrigiereDoppelteStartnummer(doppelteStartnummerExc.getStartnummer());
			}
		}
	}

	/**
	 * fragt den Anwender, ob die Meldungen mit der übergebenen doppelten Startnummer
	 * automatisch neu nummeriert werden sollen.
	 *
	 * @param doppelteNr die doppelt vergebene Startnummer
	 * @return {@code true} wenn der Anwender die automatische Neu-Nummerierung bestätigt hat
	 */
	@VisibleForTesting
	boolean sollAutomatischNeuNummeriertWerden(int doppelteNr) {
		MessageBoxResult antwort = MessageBox.from(meldeListe.getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
				.caption(I18n.get("msg.caption.doppelte.startnummer"))
				.message(I18n.get("msg.text.doppelte.startnummer.neu.nummerieren", doppelteNr))
				.show();
		return antwort == MessageBoxResult.YES;
	}

	/**
	 * nummeriert nur die Meldungen mit der übergebenen (doppelten) Startnummer neu. Die
	 * erste gefundene Meldung behält ihre Nummer, alle weiteren erhalten neue, bisher
	 * unbenutzte Startnummern.
	 *
	 * @param doppelteNr die doppelt vergebene Startnummer
	 * @throws GenerateException
	 */
	@VisibleForTesting
	void korrigiereDoppelteStartnummer(int doppelteNr) throws GenerateException {
		int letzteSpielZeile = meldeListe.getMeldungenSpalte().letzteZeileMitSpielerName();
		if (letzteSpielZeile < meldeListe.getErsteDatenZiele()) { // daten vorhanden ?
			return; // keine Daten
		}
		XSpreadsheet xSheet = getXSpreadSheet();

		// Alle bereits vergebenen Nummern sammeln, damit die Neuvergabe zuerst freie Lücken
		// nutzt (z.B. durch gelöschte Meldungen entstanden), statt immer nur hochzuzählen.
		HashSet<Integer> belegteNummern = new HashSet<>();
		for (int zeile = meldeListe.getErsteDatenZiele(); zeile <= letzteSpielZeile; zeile++) {
			int spielrNr = meldeListe.getSheetHelper().getIntFromCell(xSheet, Position.from(SPIELER_NR_SPALTE, zeile));
			if (spielrNr > 0) {
				belegteNummern.add(spielrNr);
			}
		}

		String[][] nrFormeln = leseNrFormeln(letzteSpielZeile);
		SortedMap<Integer, String> neueFormeln = new TreeMap<>();
		int naechsteFreieNr = 1;
		boolean ersteFundstelleBehalten = true;
		for (int zeile = meldeListe.getErsteDatenZiele(); zeile <= letzteSpielZeile; zeile++) {
			int spielrNr = meldeListe.getSheetHelper().getIntFromCell(xSheet, Position.from(SPIELER_NR_SPALTE, zeile));
			if (spielrNr != doppelteNr) {
				continue;
			}
			if (ersteFundstelleBehalten) {
				ersteFundstelleBehalten = false;
				continue; // erste Fundstelle behält ihre Nummer
			}
			while (belegteNummern.contains(naechsteFreieNr)) {
				naechsteFreieNr++;
			}
			belegteNummern.add(naechsteFreieNr);
			// Die Meldung behält UUID und Online-ID; nur die angezeigte Nr ändert sich.
			NrZellFormel zelle = nrZelle(nrFormeln, zeile)
					.orElseGet(() -> NrZellFormel.team(UUID.randomUUID().toString()));
			neueFormeln.put(zeile, zelle.formel(naechsteFreieNr));
			meldeListe.getSheetHelper().setPropertiesInRange(xSheet,
					RangePosition.from(SPIELER_NR_SPALTE, zeile, SPIELER_NR_SPALTE, zeile),
					CellProperties.from().setCharColor(ColorHelper.CHAR_COLOR_BLACK));
		}
		TeamNummernVergabe.schreibeNrFormeln(meldeListe.getSheetHelper(), xSheet, SPIELER_NR_SPALTE, neueFormeln);
	}

	/** Formeln der Nr-Spalte von der ersten Datenzeile bis {@code letzteZeile}, in einem Lesezugriff. */
	private String[][] leseNrFormeln(int letzteZeile) throws GenerateException {
		return meldeListe.getSheetHelper().getFormulaArrayFromRange(getXSpreadSheet(),
				RangePosition.from(SPIELER_NR_SPALTE, meldeListe.getErsteDatenZiele(), SPIELER_NR_SPALTE, letzteZeile));
	}

	/** Inhalt der Nr-Zelle der Zeile (0-basiert), falls sie eine UUID trägt. */
	private Optional<NrZellFormel> nrZelle(String[][] nrFormeln, int zeile) {
		int index = zeile - meldeListe.getErsteDatenZiele();
		if (index < 0 || index >= nrFormeln.length || nrFormeln[index].length == 0) {
			return Optional.empty();
		}
		return NrZellFormel.lese(nrFormeln[index][0], NrZellFormel.Art.TEAM);
	}

	/**
	 * für ein vergleich ,.: und leerzeichen entfernen
	 *
	 * @param name
	 * @return
	 */
	@VisibleForTesting
	String cleanUpSpielerName(String name) {
		return name.replaceAll("[^a-zA-Z0-9öäüÄÖÜß]+", "").toLowerCase(Locale.ROOT);
	}

	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return NewSheet.from(meldeListe, SheetNamen.meldeliste(), metadatenSchluessel).setDocVersionWhenNew().useIfExist().hideGrid()
				.pos(DefaultSheetPos.MELDELISTE).tabColor(SHEET_COLOR).create().getSheet();
	}

	public int getSpielerNameSpalte() {
		return meldeListe.getSpielerNameErsteSpalte();
	}

	/**
	 * alle zeilen mit nummer ohne namen entfernen
	 *
	 * @throws GenerateException
	 */

	public void zeileOhneSpielerNamenEntfernen() throws GenerateException {
		meldeListe.processBoxinfo("processbox.meldeliste.zeilen.ohne.namen.entfernen");

		doSort(meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte(), true); // alle zeilen ohne namen nach unten sortieren, egal ob daten oder nicht
		int letzteNrZeile = meldeListe.naechsteFreieDatenZeileInSpielerNrSpalte();
		if (letzteNrZeile < meldeListe.getErsteDatenZiele()) { // daten vorhanden ?
			return; // keine Daten
		}
		XSpreadsheet xSheet = getXSpreadSheet();

		// Vorname/Nachname/Teamname trimmen, bevor auf leere Zeilen geprüft wird – sonst
		// zählen Zellen mit nur Leerzeichen fälschlich als "hat einen Namen".
		meldeListe.getMeldungenSpalte().trimNamenUndTeamnameSpalten(letzteNrZeile - 1);
		// erneut sortieren: eine Zeile mit nur Leerzeichen war beim ersten Sortieren (vor dem
		// Trimmen) noch "nicht leer" und kann daher oberhalb einer echten Meldung gelandet sein
		doSort(meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte(), true);

		for (int zeile = ersteZeileFuerLeerzeilenPruefung(); zeile < letzteNrZeile; zeile++) {
			// alle Namens-Spalten kombiniert prüfen (z.B. Supermelee Vorname+Nachname),
			// sonst wird eine Zeile mit leerem Vorname aber gefülltem Nachname fälschlich entfernt
			String spielerNamen = meldeListe.getMeldungenSpalte().leseSpielerNameZeile(xSheet, zeile);
			if (StringUtils.isBlank(spielerNamen)) {
				// Ganze Zeile leeren (Nr, Setzposition, Aktiv, Spieltag-Status), nicht nur die
				// Nr-Zelle – sonst bleiben verwaiste Werte (z.B. Aktiv-Flag) in der Leerzeile stehen.
				RangeHelper.from(meldeListe, datenBereich(zeile, zeile)).clearRange();
			}
		}
	}

	/**
	 * Erste Zeile, ab der nach dem Sortieren auf Zeilen ohne Namen geprüft wird: die letzte Zeile mit
	 * Namen (Zeilen ohne Namen liegen darunter). Steht in keiner Zeile mehr ein Name, liefert
	 * {@link IMeldeliste#letzteZeileMitSpielerName()} 0 – dann ist jede Datenzeile zu prüfen, sonst
	 * blieben die Nummern aller geleerten Zeilen stehen.
	 */
	private int ersteZeileFuerLeerzeilenPruefung() throws GenerateException {
		return Math.max(meldeListe.letzteZeileMitSpielerName(), meldeListe.getErsteDatenZiele());
	}

	/**
	 * Erzeugt eine Formel, die den Anzeigenamen eines Teams anhand der Teamnummer aus der
	 * Meldeliste liest.<br>
	 * Bei aktivierter Teamname-Spalte wird der Teamname zurückgegeben (Spalte B), andernfalls
	 * die zusammengesetzten Spielernamen (siehe {@link #spielerNamenFormel}).<br>
	 * Der Sheet-Name wird korrekt quotiert, damit lokalisierte Namen mit Leerzeichen funktionieren.
	 *
	 * @param nrAdresse           Zell-Adresse, die die aktuelle Teamnummer anzeigt
	 * @param teamnameSpalteAktiv {@code true} wenn die Meldeliste eine Teamname-Spalte hat
	 * @param formation           Formation der Meldeliste (Anzahl Spieler pro Team)
	 * @param vereinsnameAnzeigen {@code true} wenn die Meldeliste eine Vereinsname-Spalte pro Spieler hat
	 * @return Formel-String (ODF/englisch)
	 */
	public static String teamNameFormel(String nrAdresse, boolean teamnameSpalteAktiv,
			Formation formation, boolean vereinsnameAnzeigen) {
		return teamNameFormel(TeamSchluessel.angezeigteNr(nrAdresse), teamnameSpalteAktiv, formation,
				vereinsnameAnzeigen);
	}

	/** Wie {@link #teamNameFormel(String, boolean, Formation, boolean)}, Team über einen {@link TeamSchluessel}. */
	public static String teamNameFormel(TeamSchluessel team, boolean teamnameSpalteAktiv,
			Formation formation, boolean vereinsnameAnzeigen) {
		if (!teamnameSpalteAktiv) {
			return spielerNamenFormel(team, false, formation, vereinsnameAnzeigen);
		}
		return teamAnzeigeFormel(team, true, MELDELISTE_ZEILE_AB_SPALTE_A, formation, vereinsnameAnzeigen);
	}

	/** Nr-Spalte der Meldeliste in Formel-Notation, Suchbereich für {@link TeamSchluessel}. */
	public static String nrBereichMeldeliste() {
		return "$'" + SheetNamen.meldeliste() + "'.$A$1:$A$999";
	}

	/**
	 * Erzeugt eine Formel, die alle Spielernamen eines Teams ("Vorname Nachname (Verein)")
	 * mit " / " getrennt aus der Meldeliste liest – unabhängig davon, ob ein Teamname existiert.<br>
	 * {@code PTM.ALG.TEAMANZEIGE} erwartet den ersten Spieler an Index 1 der übergebenen Zeile.
	 * Bei aktiver Teamname-Spalte beginnt die Zeile deshalb erst bei Spalte B, damit der
	 * Teamname auf Index 0 fällt und nicht als Vorname gelesen wird.
	 *
	 * @param nrAdresse           Zell-Adresse, die die aktuelle Teamnummer anzeigt
	 * @param teamnameSpalteAktiv {@code true} wenn die Meldeliste eine Teamname-Spalte hat
	 * @param formation           Formation der Meldeliste (Anzahl Spieler pro Team)
	 * @param vereinsnameAnzeigen {@code true} wenn die Meldeliste eine Vereinsname-Spalte pro Spieler hat
	 * @return Formel-String (ODF/englisch)
	 */
	public static String spielerNamenFormel(String nrAdresse, boolean teamnameSpalteAktiv,
			Formation formation, boolean vereinsnameAnzeigen) {
		return spielerNamenFormel(TeamSchluessel.angezeigteNr(nrAdresse), teamnameSpalteAktiv, formation,
				vereinsnameAnzeigen);
	}

	/** Wie {@link #spielerNamenFormel(String, boolean, Formation, boolean)}, Team über einen {@link TeamSchluessel}. */
	public static String spielerNamenFormel(TeamSchluessel team, boolean teamnameSpalteAktiv,
			Formation formation, boolean vereinsnameAnzeigen) {
		String zeilenBereich = teamnameSpalteAktiv ? MELDELISTE_ZEILE_AB_SPALTE_B : MELDELISTE_ZEILE_AB_SPALTE_A;
		return teamAnzeigeFormel(team, false, zeilenBereich, formation, vereinsnameAnzeigen);
	}

	private static String teamAnzeigeFormel(TeamSchluessel team, boolean teamnameAnzeigen, String zeilenBereich,
			Formation formation, boolean vereinsnameAnzeigen) {
		String meldeliste = "$'" + SheetNamen.meldeliste() + "'.";
		if (team instanceof TeamSchluessel.Uuid uuid) {
			return GlobalImpl.FORMAT_PTM_UUID_TEAM_ANZEIGE(teamnameAnzeigen, formation.getAnzSpieler(),
					vereinsnameAnzeigen, uuid.ausdruck(), meldeliste + MELDELISTE_ZEILE_AB_SPALTE_A,
					MELDELISTE_ZEILE_AB_SPALTE_B.equals(zeilenBereich));
		}
		String zeile = "INDEX(" + meldeliste + zeilenBereich + ";" + team.zeileImBereich(nrBereichMeldeliste()) + ";0)";
		return GlobalImpl.FORMAT_PTM_TEAM_ANZEIGE(teamnameAnzeigen, formation.getAnzSpieler(),
				vereinsnameAnzeigen, zeile);
	}

	public String formulaSverweisSpielernamen(String spielrNrAdresse) {
		int ersteName = meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte();
		int letzteName = meldeListe.getMeldungenSpalte().getLetzteMeldungNameSpalte();
		String ersteZelleAddress = Position.from(SPIELER_NR_SPALTE, ERSTE_DATEN_ZEILE).getAddressWith$();
		String letzteZelleAddress = Position.from(letzteName, 999).getAddressWith$();
		String range = "$'" + SheetNamen.meldeliste() + "'." + ersteZelleAddress + ":" + letzteZelleAddress;

		if (ersteName == letzteName) {
			return "VLOOKUP(" + spielrNrAdresse + ";" + range + ";2;0)";
		}
		// 2 Namens-Spalten (Supermelee): "Nachname, Vorname" zusammensetzen.
		int vornameIdx = ersteName - SPIELER_NR_SPALTE + 1;
		int nachnameIdx = letzteName - SPIELER_NR_SPALTE + 1;
		return "VLOOKUP(" + spielrNrAdresse + ";" + range + ";" + nachnameIdx + ";0)"
				+ " & \", \" & "
				+ "VLOOKUP(" + spielrNrAdresse + ";" + range + ";" + vornameIdx + ";0)";
	}

	/**
	 *
	 * @param spieltag
	 * @param spielrundeGespielt list mit Flags. null für alle
	 * @return
	 * @throws GenerateException
	 */

	public IMeldungen<MLD_LIST_TYPE, MLDTYPE> getMeldungen(final SpielTagNr spieltag,
			final List<SpielrundeGespielt> spielrundeGespielt, IMeldungen<MLD_LIST_TYPE, MLDTYPE> meldungen)
			throws GenerateException {
		checkNotNull(spieltag, "spieltag == null");
		checkNotNull(meldungen, "meldungen == null");

		int letzteZeile = meldeListe.getMeldungenSpalte().getLetzteMitDatenZeileInSpielerNrSpalte();

		if (letzteZeile >= ERSTE_DATEN_ZEILE) {
			// daten vorhanden
			int spieltagSpalte = spieltagSpalte(spieltag);

			// Use getDataArray to get an Array off all Spieler bis SpieltagSpalte
			RangePosition rangebisSpieltagSpalte = RangePosition.from(SPIELER_NR_SPALTE, ERSTE_DATEN_ZEILE,
					spieltagSpalte, letzteZeile);
			RangeData meldungenDaten = RangeHelper.from(meldeListe, rangebisSpieltagSpalte).getDataFromRange();

			// 0 = nr
			// 1-3 = namen je nach Modus, Tete,Doubl,Tripl
			// 4 = setzpos
			// letzte ! spalte = aktuelle Spieltag status
			for (RowData meldungZeile : meldungenDaten) {
				int isAktivStatus = meldungZeile.getLast().getIntVal(-1);
				SpielrundeGespielt status = SpielrundeGespielt.findById(isAktivStatus);
				if (spielrundeGespielt == null || spielrundeGespielt.contains(status)) {
					meldungen.addNewWennNichtVorhanden(meldungZeile);
				}
			}
		}
		return meldungen;
	}

	public int setzPositionSpalte() {
		return meldeListe.getMeldungenSpalte().getLetzteMeldungNameSpalte() + 1;
	}

	public int ersteSpieltagSpalte() {
		if (setzPositionSpalte() > -1) {
			return setzPositionSpalte() + 1;
		}
		return SPIELER_NR_SPALTE + meldeListe.getMeldungenSpalte().getAnzahlSpielerNamenSpalten();
	}

	public int spieltagSpalte(SpielTagNr spieltag) {
		return ersteSpieltagSpalte() + spieltag.getNr() - 1;
	}

	public void updateMeldungenNr(TeilnehmerListeSortModus sortModus) throws GenerateException {

		meldeListe.processBoxinfo("processbox.meldeliste.nummern.aktualisieren");

		int letzteSpielZeile = meldeListe.getMeldungenSpalte().letzteZeileMitSpielerName();
		if (letzteSpielZeile < meldeListe.getErsteDatenZiele()) { // daten vorhanden ?
			return; // keine Daten
		}
		// Fehlende Nummern füllen Lücken gelöschter Meldungen zuerst; jede Meldung trägt ihre UUID in der Nr-Zelle.
		TeamNummernVergabe.from(meldeListe, SPIELER_NR_SPALTE, meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte(),
				meldeListe.getErsteDatenZiele()).vergebe(letzteSpielZeile, TeamNummernPlan.Strategie.LUECKEN_FUELLEN);
		// Meldeliste nach konfiguriertem Modus sortieren; die UUID steckt in der Nr-Zelle und wandert mit.
		doSort(sortSpalteFuer(sortModus), true);
	}

	/**
	 * Liefert die Spalte, nach der die Meldeliste gemäß dem übergebenen Sortier-Modus final
	 * sortiert werden soll.
	 * <p>
	 * {@code NAME} sortiert nach dem Nachnamen von Spieler 1 (wie bei Checkin-/Teilnehmerliste),
	 * nicht nach der ersten Namensspalte (= Vorname). {@code TEAMNAME} fällt auf {@code NAME}
	 * zurück, wenn das System keine Teamname-Spalte führt.
	 */
	private int sortSpalteFuer(TeilnehmerListeSortModus sortModus) {
		return switch (sortModus) {
			case NUMMER -> SPIELER_NR_SPALTE;
			case NAME -> nachnameSpieler1Spalte();
			case TEAMNAME -> {
				int teamnameSpalte = meldeListe.getMeldungenSpalte().getTeamnameSpalte();
				yield teamnameSpalte >= 0 ? teamnameSpalte : nachnameSpieler1Spalte();
			}
		};
	}

	/**
	 * Nachname-Spalte von Spieler 1: die erste Namensspalte ({@link MeldungenSpalte#getErsteMeldungNameSpalte()},
	 * über alle Systeme hinweg immer die Vorname-Spieler-1-Spalte) plus 1 – analog zu
	 * {@code TeilnehmerNamenLeser#leseSortNachname()}. Hat das System nur eine einzige
	 * Namensspalte, wird diese verwendet.
	 */
	private int nachnameSpieler1Spalte() {
		int ersteNamenSpalte = meldeListe.getMeldungenSpalte().getNamenOderTeamnameSpalte();
		int letzteNamenSpalte = meldeListe.getMeldungenSpalte().getLetzteMeldungNameSpalte();
		return ersteNamenSpalte < letzteNamenSpalte ? ersteNamenSpalte + 1 : ersteNamenSpalte;
	}

	/**
	 * @param turnierSystem
	 * @throws GenerateException
	 */
	public void insertTurnierSystemInHeader(TurnierSystem turnierSystem) throws GenerateException {
		// oben links
		meldeListe.getSheetHelper().setStringValueInCell(StringCellValue
				.from(getXSpreadSheet(), Position.from(0, 0), I18n.get("meldeliste.header.turniersystem", turnierSystem.getBezeichnung()))
				.setEndPosMergeSpaltePlus(1).setCharWeight(FontWeight.BOLD).setHoriJustify(CellHoriJustify.LEFT)
				.setVertJustify(CellVertJustify2.TOP).setShrinkToFit(true).setCharColor("00599d"));
	}

}
