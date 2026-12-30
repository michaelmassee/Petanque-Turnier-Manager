/*
 * Erstellung 29.11.2019 / Michael Massee
 */
package de.petanqueturniermanager.liga.spielplan;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.math.DoubleMath;
import com.sun.star.sheet.ConditionOperator;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.addins.GlobalImpl;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.TeamSchluessel;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeldungenSpalte;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.ColumnProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RanglisteGeradeUngeradeFormatHelper;
import de.petanqueturniermanager.helper.sheet.SheetFreeze;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.helper.sheet.numberformat.UserNumberFormat;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.helper.sheet.search.RangeSearchHelper;
import de.petanqueturniermanager.liga.konfiguration.LigaKonfigurationSheet;
import de.petanqueturniermanager.liga.konfiguration.LigaPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.liga.meldeliste.LigaMeldeListeSheetUpdate;
import de.petanqueturniermanager.liga.rangliste.LigaRanglisteSheet;
import de.petanqueturniermanager.model.LigaSpielPlan;
import de.petanqueturniermanager.model.SpielErgebnis;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.model.TeamPaarung;
import de.petanqueturniermanager.supermelee.AbstractSuperMeleeRanglisteFormatter;

/**
 * @author Michael Massee
 *
 */
public class LigaSpielPlanSheet extends SheetRunner implements ISheet {

	public static final String LEGACY_SHEET_NAMEN = SheetNamen.LEGACY_SPIELPLAN;

	public static String sheetName() {
		return SheetNamen.spielplan();
	}
	private static final String METADATA_SCHLUESSEL = SheetMetadataHelper.SCHLUESSEL_LIGA_SPIELPLAN;

	private static final int ERSTE_SPIELTAG_HEADER_ZEILE = 0; // Zeile 0
	public static final int ERSTE_SPIELTAG_DATEN_ZEILE = ERSTE_SPIELTAG_HEADER_ZEILE + 2; // Zeile 2
	public static final int SPIEL_NR_SPALTE = 0; // Spalte A
	public static final int KW_SPALTE = SPIEL_NR_SPALTE + 1;
	private static final int WOCHENTAG_SPALTE = KW_SPALTE + 1;
	public static final int DATUM_SPALTE = WOCHENTAG_SPALTE + 1;
	public static final int UHRZEIT_SPALTE = DATUM_SPALTE + 1;
	public static final int ORT_SPALTE = UHRZEIT_SPALTE + 1;
	public static final int NAME_A_SPALTE = ORT_SPALTE + 1;
	public static final int NAME_B_SPALTE = NAME_A_SPALTE + 1;
	public static final int PUNKTE_A_SPALTE = NAME_B_SPALTE + 1;
	public static final int PUNKTE_B_SPALTE = PUNKTE_A_SPALTE + 1;
	public static final int SPIELE_A_SPALTE = PUNKTE_B_SPALTE + 1;
	public static final int SPIELE_B_SPALTE = SPIELE_A_SPALTE + 1;
	public static final int SPIELPNKT_A_SPALTE = SPIELE_B_SPALTE + 1;
	public static final int SPIELPNKT_B_SPALTE = SPIELPNKT_A_SPALTE + 1;

	private static final int PUNKTE_NR_WIDTH = AbstractSuperMeleeRanglisteFormatter.ENDSUMME_NUMBER_WIDTH;

	static final String NR_HINRUNDE_PREFIX = "HR-";
	static final String NR_RUECKRUNDE_PREFIX = "RR-";

	// Arbeitsspalten
	public static final int TEAM_A_NR_SPALTE = 14; // Zeile 0
	public static final int TEAM_B_NR_SPALTE = TEAM_A_NR_SPALTE + 1; // Zeile 0

	private final LigaKonfigurationSheet konfigurationSheet;
	private final LigaMeldeListeSheetUpdate meldeListe;

	/**
	 * @param workingSpreadsheet
	 */
	public LigaSpielPlanSheet(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, TurnierSystem.LIGA);
		konfigurationSheet = new LigaKonfigurationSheet(workingSpreadsheet);
		meldeListe = initMeldeListeSheet(workingSpreadsheet);
	}

	@Override
	protected LigaKonfigurationSheet getKonfigurationSheet() {
		return konfigurationSheet;
	}

	@VisibleForTesting
	LigaMeldeListeSheetUpdate initMeldeListeSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new LigaMeldeListeSheetUpdate(workingSpreadsheet);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return SheetMetadataHelper.findeSheetUndHeile(
				getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), METADATA_SCHLUESSEL, LEGACY_SHEET_NAMEN);
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	@Override
	protected void doRun() throws GenerateException {
		meldeListe.upDateSheet();
		generate(meldeListe.getAlleMeldungen());
		ranglisteAnlegenFallsFehlt();
	}

	/**
	 * Legt die Rangliste an, falls sie noch fehlt. Eine vorhandene Rangliste bleibt unverändert, sie wird über
	 * den Tab-Wechsel aktualisiert. Der Spielplan bleibt das aktive Blatt.
	 */
	private void ranglisteAnlegenFallsFehlt() throws GenerateException {
		XSpreadsheet spielplan = getXSpreadSheet();
		if (spielplan == null) {
			return;
		}
		LigaRanglisteSheet rangliste = new LigaRanglisteSheet(getWorkingSpreadsheet());
		if (rangliste.getXSpreadSheet() == null) {
			rangliste.upDateSheet();
			getSheetHelper().setActiveSheet(spielplan);
		}
	}

	public void generate(TeamMeldungen meldungen) throws GenerateException {
		if (!meldungen.isValid()) {
			processBoxinfo("processbox.abbruch");
			MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.liga.spielplan"))
					.message(I18n.get("msg.text.ungueltige.anzahl.meldungen")).show();
			return;
		}

		if (!NewSheet.from(this, sheetName(), METADATA_SCHLUESSEL)
				.pos(DefaultSheetPos.LIGA_WORK).setActiv().hideGrid()
				.tabColor(konfigurationSheet.getSpielrundeTabFarbe()).create().isDidCreate()) {
			ProcessBox.from().info("Abbruch vom Benutzer, Liga SpielPlan wurde nicht erstellt");
			return;
		}

		LigaSpielPlan ligaSpielPlan = new LigaSpielPlan(meldungen);
		// nur einmal schufflePlan ! damit beim wechsel von hr nach rr keine 2 x hintereinander
		List<List<TeamPaarung>> spielPlanHRunde = ligaSpielPlan.schufflePlan().getSpielPlanClone();
		List<List<TeamPaarung>> spielPlanRRunde = ligaSpielPlan.flipTeams().getSpielPlanClone();

		getxCalculatable().enableAutomaticCalculation(false);
		try {
			insertDatenHeaderUndSpalteBreite();
			insertArbeitsspalten(spielPlanHRunde, spielPlanRRunde);
			insertSpieltageDaten(spielPlanHRunde);
			insertFormulaTeamNamen();
			insertFormulaPunkte();
			insertDatumFormulaUndFormatierungen();
			formatieren(spielPlanHRunde, spielPlanRRunde);
			printBereichDefinieren();
			SheetFreeze.from(getTurnierSheet()).anzZeilen(2).doFreeze();
		} finally {
			getxCalculatable().enableAutomaticCalculation(true);
		}

		new LigaTermineProTeilnehmerSheet(getWorkingSpreadsheet()).generate(meldungen);
	}

	private void printBereichDefinieren() throws GenerateException {
		processBoxinfo("processbox.print.bereich");
		PrintArea.from(getXSpreadSheet(), getWorkingSpreadsheet()).setPrintArea(printBereichRangePosition());
		SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(this, getXSpreadSheet(), getWorkingSpreadsheet());
	}

	public RangePosition printBereichRangePosition() throws GenerateException {
		LigaSpielPlan ligaSpielPlan = new LigaSpielPlan(meldeListe.getAlleMeldungen());
		int anzZeilen = (ligaSpielPlan.anzBegnungenProRunde() * ligaSpielPlan.anzRunden() * 2) - 1;

		Position rechtsUnten = Position.from(SPIELPNKT_B_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE + anzZeilen);
		Position linksOben = Position.from(0, 0);
		return RangePosition.from(linksOben, rechtsUnten);
	}

	//	private void inspect() throws GenerateException {
	////	 test code
	//		Position testPos = Position.from(1, 2);
	//		getSheetHelper().setStringValueInCell(StringCellValue.from(getXSpreadSheet(), testPos).setValue("22.10.2020"));
	//		XCell cell = getSheetHelper().getCell(getXSpreadSheet(), testPos);
	//		XPropertyHelper testCellProp = XPropertyHelper.from(cell);
	//
	//		testCellProp.inpectPropertySet();
	//		NumberFormatHelper.from(this, testCellProp).setformat();
	//		testCellProp.inpectPropertySet();
	//	}

	private void insertDatumFormulaUndFormatierungen() throws GenerateException {
		int letzteSpielZeile = letzteSpielZeile();
		Position posDatum = Position.from(DATUM_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);

		{
			Position posKw = Position.from(KW_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
			StringCellValue formulaKw = StringCellValue.from(getXSpreadSheet(), posKw)
					.setFillAutoDown(letzteSpielZeile);
			formulaKw.setValue("IF(ISBLANK(" + posDatum.getAddress() + ");\"\";ISOWEEKNUM("
					+ posDatum.getAddress() + "))");
			getSheetHelper().setFormulaInCell(formulaKw);
		}

		{
			Position posWochenTag = Position.from(WOCHENTAG_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
			StringCellValue formulaWochenTag = StringCellValue.from(getXSpreadSheet(), posWochenTag)
					.setFillAutoDown(letzteSpielZeile);
			formulaWochenTag.setValue("IF(ISBLANK(" + posDatum.getAddress() + ");\"\";"
					+ posDatum.getAddress() + ")"); // nur ein Kopie
			getSheetHelper().setFormulaInCell(formulaWochenTag);
			// Range numberformat formatieren
			RangePosition wochenTagRange = RangePosition.from(posWochenTag, posWochenTag.getSpalte(), letzteSpielZeile);
			RangeHelper.from(this, wochenTagRange)
					.setRangeProperties(RangeProperties.from().numberFormat(UserNumberFormat.WOCHEN_TAG));
		}

		{
			Position posDatumDaten = Position.from(DATUM_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
			RangePosition datumRange = RangePosition.from(posDatumDaten, DATUM_SPALTE, letzteSpielZeile);
			RangeHelper.from(this, datumRange)
					.setRangeProperties(RangeProperties.from().numberFormat(UserNumberFormat.DATE_SHORT));
		}

		{
			Position posUhrzeit = Position.from(UHRZEIT_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
			RangePosition uhrzeitRange = RangePosition.from(posUhrzeit, UHRZEIT_SPALTE, letzteSpielZeile);
			RangeHelper.from(this, uhrzeitRange)
					.setRangeProperties(RangeProperties.from().numberFormat(UserNumberFormat.TIME));
		}
	}

	private void formatieren(List<List<TeamPaarung>> spielPlanHRunde, List<List<TeamPaarung>> spielPlanRRunde)
			throws GenerateException {
		// erstmal ein Grid
		int letzteSpielZeile = letzteSpielZeile();
		RangePosition allDataMitHeader = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE,
				SPIELPNKT_B_SPALTE, letzteSpielZeile);
		RangeProperties rangeProp = RangeProperties.from().setBorder(BorderFactory.from().allThin().toBorder())
				.centerJustify().setShrinkToFit(true).topMargin(110).bottomMargin(110).setCharHeight(10);
		RangeHelper.from(this, allDataMitHeader).setRangeProperties(rangeProp);

		// gerade ungerade
		RangePosition runden = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE, SPIELPNKT_B_SPALTE,
				letzteSpielZeile);
		Integer spielPlanHintergrundFarbeGerade = getKonfigurationSheet().getSpielPlanHintergrundFarbeGerade();
		Integer spielPlanHintergrundFarbeUnGerade = getKonfigurationSheet().getSpielPlanHintergrundFarbeUnGerade();
		RanglisteGeradeUngeradeFormatHelper.from(this, runden).geradeFarbe(spielPlanHintergrundFarbeGerade)
				.ungeradeFarbe(spielPlanHintergrundFarbeUnGerade).apply();

		List<List<TeamPaarung>> alleSpieltage = new ArrayList<>();
		alleSpieltage.addAll(spielPlanHRunde);
		alleSpieltage.addAll(spielPlanRRunde);
		formatiereEchteBegegnungen(alleSpieltage);

		RangeProperties horTrennerDouble = RangeProperties.from()
				.setBorder(BorderFactory.from().doubleLn().forBottom().toBorder());
		RangeProperties horTrennerBoldBottom = RangeProperties.from()
				.setBorder(BorderFactory.from().boldLn().forBottom().toBorder());
		RangeProperties horTrennerBoldTop = RangeProperties.from()
				.setBorder(BorderFactory.from().boldLn().forTop().toBorder());

		// Header
		RangePosition headerHorTrenner = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE + 2,
				SPIELPNKT_B_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE + 2);
		RangeHelper.from(this, headerHorTrenner).setRangeProperties(horTrennerBoldTop);

		// Spieltag/Runde Trenner
		RangePosition trennerPos = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE, SPIELPNKT_B_SPALTE,
				ERSTE_SPIELTAG_DATEN_ZEILE);
		int anzRunden = spielPlanHRunde.size();
		int anzPaarungen = spielPlanHRunde.get(0).size();

		// Hinrunde
		for (int i = 1; i < anzRunden; i++) {
			trennerPos.zeilePlus(anzPaarungen - 1);
			RangeHelper.from(this, trennerPos).setRangeProperties(horTrennerDouble);
			trennerPos.zeilePlusEins();
		}
		trennerPos.zeilePlus(anzPaarungen - 1);
		RangeHelper.from(this, trennerPos).setRangeProperties(horTrennerBoldBottom);
		trennerPos.zeilePlusEins();
		// Rueckrunde
		for (int i = 1; i < anzRunden; i++) {
			trennerPos.zeilePlus(anzPaarungen - 1);
			RangeHelper.from(this, trennerPos).setRangeProperties(horTrennerDouble);
			trennerPos.zeilePlusEins();
		}

		// Vertikal
		RangeProperties vertTrennerBoldRight = RangeProperties.from()
				.setBorder(BorderFactory.from().boldLn().forRight().toBorder());
		RangeProperties vertTrennerBoldLeft = RangeProperties.from()
				.setBorder(BorderFactory.from().boldLn().forLeft().toBorder());
		RangeProperties vertTrennerDoubleLeft = RangeProperties.from()
				.setBorder(BorderFactory.from().doubleLn().forLeft().toBorder());

		RangePosition vertikal = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE, SPIEL_NR_SPALTE,
				letzteSpielZeile);
		RangeHelper.from(this, vertikal.spalte(SPIEL_NR_SPALTE)).setRangeProperties(vertTrennerBoldLeft);
		RangeHelper.from(this, vertikal.spalte(ORT_SPALTE)).setRangeProperties(vertTrennerBoldRight);
		RangeHelper.from(this, vertikal.spalte(NAME_B_SPALTE)).setRangeProperties(vertTrennerDoubleLeft);
		RangeHelper.from(this, vertikal.spalte(PUNKTE_A_SPALTE)).setRangeProperties(vertTrennerBoldLeft);
		RangeHelper.from(this, vertikal.spalte(SPIELPNKT_B_SPALTE + 1)).setRangeProperties(vertTrennerBoldLeft);

		// header Farbe
		RangePosition headerRange = RangePosition.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE, SPIELPNKT_B_SPALTE,
				ERSTE_SPIELTAG_HEADER_ZEILE + 1);
		RangeHelper.from(this, headerRange).setRangeProperties(
				RangeProperties.from().setCellBackColor(getKonfigurationSheet().getSpielPlanHeaderFarbe()));

	}

	/**
	 * Formatiert die Eingabefelder echter Begegnungen (Freispiel-Zeilen ausgenommen): Termin (Datum..Ort),
	 * Siege und Spielpunkte erhalten die Editierfarbe, vorrangig aber die Fehlerfarbe bei ungültiger Eingabe
	 * (Siege auch bei Gleichstand). Punkte H/G sind Formelspalten und bleiben ohne Editierfarbe.
	 */
	private void formatiereEchteBegegnungen(List<List<TeamPaarung>> alleSpieltage) throws GenerateException {
		for (ZeilenBlock block : zeilenBloeckeEchterBegegnungen(alleSpieltage)) {
			EditierbaresZelleFormatHelper.anwenden(this, block.bereich(DATUM_SPALTE, ORT_SPALTE));
			formatiereErgebnisFehler(block);
			EditierbaresZelleFormatHelper.anwenden(this, block.bereich(SPIELE_A_SPALTE, SPIELPNKT_B_SPALTE));
		}
	}

	/** Fehlerregel spaltenweise und vor der Editierfarbe, damit sie Vorrang hat. */
	private void formatiereErgebnisFehler(ZeilenBlock block) throws GenerateException {
		String gleichstand = formelSiegeGleichstand(block.startZeile());
		for (int spalte = SPIELE_A_SPALTE; spalte <= SPIELPNKT_B_SPALTE; spalte++) {
			String ungueltig = formelUngueltigeZahl("$" + Position.from(spalte, block.startZeile()).getAddress());
			String fehler = spalte <= SPIELE_B_SPALTE ? "OR(" + ungueltig + ";" + gleichstand + ")" : ungueltig;
			ConditionalFormatHelper.from(this, block.bereich(spalte, spalte)).clear().formula1(fehler)
					.operator(ConditionOperator.FORMULA).styleIsFehler().applyAndDoReset();
		}
	}

	private static List<ZeilenBlock> zeilenBloeckeEchterBegegnungen(List<List<TeamPaarung>> alleSpieltage) {
		List<ZeilenBlock> bloecke = new ArrayList<>();
		int zeile = ERSTE_SPIELTAG_DATEN_ZEILE;
		Integer startZeile = null;
		for (List<TeamPaarung> spielTag : alleSpieltage) {
			for (TeamPaarung teamPaarung : spielTag) {
				if (teamPaarung.getOptionalB().isPresent()) {
					if (startZeile == null) {
						startZeile = zeile;
					}
				} else if (startZeile != null) {
					bloecke.add(new ZeilenBlock(startZeile, zeile - 1));
					startZeile = null;
				}
				zeile++;
			}
		}
		if (startZeile != null) {
			bloecke.add(new ZeilenBlock(startZeile, zeile - 1));
		}
		return bloecke;
	}

	/** Zusammenhängende Zeilen echter Begegnungen (ohne Freispiel). */
	private record ZeilenBlock(int startZeile, int endeZeile) {
		RangePosition bereich(int startSpalte, int endeSpalte) {
			return RangePosition.from(startSpalte, startZeile, endeSpalte, endeZeile);
		}
	}

	private void insertDatenHeaderUndSpalteBreite() throws GenerateException {

		// Header zusammen bauen
		// -----------------------------------------------------------------

		Position headerPos = Position.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_HEADER_ZEILE);
		ColumnProperties colPropErsteSpalten = ColumnProperties.from().setWidth(1500).centerJustify()
				.setShrinkToFit(true);
		StringCellValue stValHeader = StringCellValue.from(getXSpreadSheet(), headerPos)
				.setColumnProperties(colPropErsteSpalten);
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.nr")).setEndPosMergeZeilePlus(1));
		colPropErsteSpalten.setWidth(800);
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.kalenderwoche")).spalte(KW_SPALTE).setEndPosMergeZeilePlus(1));
		getSheetHelper()
				.setStringValueInCell(stValHeader.setValue(I18n.get("column.header.wochentag")).spalte(WOCHENTAG_SPALTE).setEndPosMergeZeilePlus(1));
		colPropErsteSpalten.setWidth(2000);
		getSheetHelper()
				.setStringValueInCell(stValHeader.setValue(I18n.get("column.header.datum")).spalte(DATUM_SPALTE).setEndPosMergeZeilePlus(1));

		getSheetHelper().setStringValueInCell(
				stValHeader.setValue(I18n.get("column.header.uhrzeit")).spalte(UHRZEIT_SPALTE).setEndPosMergeZeilePlus(1));

		getSheetHelper()
				.setStringValueInCell(stValHeader.setValue(I18n.get("column.header.ort")).spalte(ORT_SPALTE).setEndPosMergeZeilePlus(1));

		// header erste Zeile
		getSheetHelper().setFormulaInCell(stValHeader
				.setValue(GlobalImpl.FORMAT_PTM_STRING_PROPERTY(LigaPropertiesSpalte.KONFIG_PROP_NAME_GRUPPE))
				.spalte(NAME_A_SPALTE).setEndPosMergeSpaltePlus(1));

		getSheetHelper().setStringValueInCell(
				stValHeader.setValue(I18n.get("column.header.punkte")).spalte(PUNKTE_A_SPALTE).setEndPosMergeSpaltePlus(1));
		getSheetHelper().setStringValueInCell(
				stValHeader.setValue(I18n.get("column.header.siege")).spalte(SPIELE_A_SPALTE).setEndPosMergeSpaltePlus(1));
		getSheetHelper().setStringValueInCell(
				stValHeader.setValue(I18n.get("liga.termine.header.sp.punkte")).spalte(SPIELPNKT_A_SPALTE).setEndPosMergeSpaltePlus(1));

		// header zweite Zeile
		ColumnProperties colProp = ColumnProperties.from().setWidth(LigaKonfigurationSheet.LIGA_MELDUNG_NAME_WIDTH);
		stValHeader.setEndPosMerge(null).zeilePlusEins().setColumnProperties(colProp);
		// name
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.heim")).spalte(NAME_A_SPALTE));
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.gast")).spalte(NAME_B_SPALTE));

		// Punkte
		stValHeader.getColumnProperties().setWidth(PUNKTE_NR_WIDTH);

		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.heim.kurz")).spalte(PUNKTE_A_SPALTE));
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.gast.kurz")).spalte(PUNKTE_B_SPALTE));

		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.heim.kurz")).spalte(SPIELE_A_SPALTE));
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.gast.kurz")).spalte(SPIELE_B_SPALTE));

		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.heim.kurz")).spalte(SPIELPNKT_A_SPALTE));
		getSheetHelper().setStringValueInCell(stValHeader.setValue(I18n.get("column.header.gast.kurz")).spalte(SPIELPNKT_B_SPALTE));
	}

	private void insertArbeitsspalten(List<List<TeamPaarung>> spielPlanHRunde, List<List<TeamPaarung>> spielPlanRRunde)
			throws GenerateException {
		List<List<TeamPaarung>> alleSpieltage = new ArrayList<>();
		alleSpieltage.addAll(spielPlanHRunde);
		alleSpieltage.addAll(spielPlanRRunde);

		// Nr-Arbeitsspalten (Hin- und Rückrunde) als Formeln mit der UUID des Teams, die die aktuelle Teamnummer
		// zeigen (Freispiel: 0). Namensformeln übernehmen die UUID; Rangliste, Termine und Direktvergleich
		// lesen die aktuelle Nummer.
		MeldelisteUuidIndex uuidIndex = MeldelisteUuidIndex.lese(getWorkingSpreadsheet());
		String nrBereich = MeldeListeHelper.nrBereichMeldeliste();
		List<String[]> nrFormeln = new ArrayList<>();
		for (List<TeamPaarung> spielTag : alleSpieltage) {
			for (TeamPaarung teamPaarung : spielTag) {
				SheetRunner.testDoCancelTask();
				nrFormeln.add(new String[] { uuidIndex.uuidSchluessel(teamPaarung.getA().getNr()).nrAnzeige(nrBereich),
						teamPaarung.getOptionalB().isPresent()
								? uuidIndex.uuidSchluessel(teamPaarung.getB().getNr()).nrAnzeige(nrBereich)
								: "0" });
			}
		}
		if (!nrFormeln.isEmpty()) {
			RangePosition nrBereichSpielplan = RangePosition.from(TEAM_A_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE,
					TEAM_B_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE + nrFormeln.size() - 1);
			getSheetHelper().setFormulaArrayInRange(getXSpreadSheet(), nrBereichSpielplan,
					nrFormeln.toArray(String[][]::new));
			RangeHelper.from(this, nrBereichSpielplan).setRangeProperties(
					RangeProperties.from().centerJustify().setBorder(BorderFactory.from().allThin().toBorder()));
		}

		ColumnProperties spalteBreite = ColumnProperties.from().setWidth(MeldungenSpalte.DEFAULT_SPALTE_NUMBER_WIDTH)
				.isVisible(false);
		XSpreadsheet sheet = getXSpreadSheet();
		getSheetHelper().setColumnProperties(sheet, TEAM_A_NR_SPALTE, spalteBreite);
		getSheetHelper().setColumnProperties(sheet, TEAM_B_NR_SPALTE, spalteBreite);

	}

	private void insertSpieltageDaten(List<List<TeamPaarung>> spielPlanHRunde) throws GenerateException {
		// -----------------------------------------------------------------
		RangeData rangeData = new RangeData();

		int anzSpieltage = spielPlanHRunde.size();
		int anzTeamPaarungen = spielPlanHRunde.get(0).size();

		// hinrunde
		for (int i = 1; i <= anzSpieltage * anzTeamPaarungen; i++) {
			RowData teamPaarungData = rangeData.addNewRow();
			teamPaarungData.newString(NR_HINRUNDE_PREFIX + i);
		}

		// rückrunde
		for (int i = 1; i <= anzSpieltage * anzTeamPaarungen; i++) {
			RowData teamPaarungData = rangeData.addNewRow();
			teamPaarungData.newString(NR_RUECKRUNDE_PREFIX + i);
		}

		Position startPos = Position.from(SPIEL_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
		RangeHelper.from(this, rangeData.getRangePosition(startPos)).setDataInRange(rangeData);
	}

	private void insertFormulaPunkte() throws GenerateException {
		int letzteSpielZeile = letzteSpielZeile();

		// erste Zeile reicht, beim Fill-Down zählt die Zeilennummer automatisch hoch
		String siegeHeim = Position.from(SPIELE_A_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE).getAddress();
		String siegeGast = Position.from(SPIELE_B_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE).getAddress();
		String spielpunkteHeim = Position.from(SPIELPNKT_A_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE).getAddress();
		String spielpunkteGast = Position.from(SPIELPNKT_B_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE).getAddress();
		schreibePunkteFormel(PUNKTE_A_SPALTE, formelPunkte(siegeHeim, siegeGast, spielpunkteHeim, spielpunkteGast),
				letzteSpielZeile);
		schreibePunkteFormel(PUNKTE_B_SPALTE, formelPunkte(siegeGast, siegeHeim, spielpunkteGast, spielpunkteHeim),
				letzteSpielZeile);
	}

	private void schreibePunkteFormel(int spalte, String formel, int letzteSpielZeile) throws GenerateException {
		getSheetHelper().setFormulaInCell(StringCellValue.from(getXSpreadSheet()).setValue(formel)
				.setPos(Position.from(spalte, ERSTE_SPIELTAG_DATEN_ZEILE)).setFillAutoDown(letzteSpielZeile));
	}

	/**
	 * Punkte einer Mannschaft: 1 bei mehr Siegen als der Gegner, sonst 0. Ohne eindeutigen Sieger (noch kein
	 * Ergebnis oder gleich viele Siege) bleibt die Zelle leer – in der Liga gibt es kein Unentschieden, ein
	 * Gleichstand ist ein Eingabefehler und darf nicht als 0 : 0 gewertet werden. Ebenso leer bei einer ungültigen
	 * Eingabe in Siegen oder Spielpunkten, siehe {@link #formelUngueltigeZahl(String)}.
	 */
	@VisibleForTesting
	static String formelPunkte(String eigeneSiege, String gegnerSiege, String eigeneSpielpunkte,
			String gegnerSpielpunkte) {
		String ungueltig = Stream.of(eigeneSiege, gegnerSiege, eigeneSpielpunkte, gegnerSpielpunkte)
				.map(LigaSpielPlanSheet::formelUngueltigeZahl).collect(Collectors.joining(";"));
		return "IF(OR(AND(ISBLANK(" + eigeneSiege + ");ISBLANK(" + gegnerSiege + "));" + eigeneSiege + "="
				+ gegnerSiege + ";" + ungueltig + ");\"\";IF(" + eigeneSiege + ">" + gegnerSiege + ";1;0))";
	}

	/**
	 * Bedingung für eine ungültige Ergebniszahl: Text, negativ oder keine ganze Zahl. Eine leere Zelle ist gültig
	 * (noch kein Ergebnis). Gegenstück zu {@link #istGueltigesErgebnis}.
	 */
	@VisibleForTesting
	static String formelUngueltigeZahl(String zelle) {
		// N() macht aus Text 0, sonst ergäbe der Vergleich einen Formelfehler
		return "OR(ISTEXT(" + zelle + ");N(" + zelle + ")<0;N(" + zelle + ")<>INT(N(" + zelle + ")))";
	}

	/** Ob alle Werte leer oder ganze Zahlen ab 0 sind; sonst zählt die Begegnung nicht. */
	public static boolean istGueltigesErgebnis(List<CellData> siegeUndSpielpunkte) {
		return siegeUndSpielpunkte.stream().map(CellData::getData).allMatch(LigaSpielPlanSheet::istLeerOderGanzzahlAbNull);
	}

	private static boolean istLeerOderGanzzahlAbNull(Object wert) {
		if (wert instanceof Number zahl) {
			return zahl.doubleValue() >= 0 && DoubleMath.isMathematicalInteger(zahl.doubleValue());
		}
		return wert == null || "".equals(wert);
	}

	/**
	 * Bedingung für die Fehlerfarbe der Siege-Zellen: beide Seiten eingetragen und gleich viele Siege.
	 * Spalten absolut, Zeile relativ zur ersten Zeile des formatierten Bereichs.
	 */
	@VisibleForTesting
	static String formelSiegeGleichstand(int ersteZeile) {
		String siegeHeim = "$" + Position.from(SPIELE_A_SPALTE, ersteZeile).getAddress();
		String siegeGast = "$" + Position.from(SPIELE_B_SPALTE, ersteZeile).getAddress();
		return "AND(ISNUMBER(" + siegeHeim + ");ISNUMBER(" + siegeGast + ");" + siegeHeim + "=" + siegeGast + ")";
	}

	private void insertFormulaTeamNamen() throws GenerateException {
		int letzteSpielZeile = letzteSpielZeile();
		String[][] nrFormeln = getSheetHelper().getFormulaArrayFromRange(getXSpreadSheet(), RangePosition.from(
				TEAM_A_NR_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE, TEAM_B_NR_SPALTE, letzteSpielZeile));
		String[][] namen = new String[nrFormeln.length][2];
		for (int zeile = ERSTE_SPIELTAG_DATEN_ZEILE; zeile <= letzteSpielZeile; zeile++) {
			String nrA = Position.from(TEAM_A_NR_SPALTE, zeile).getAddress();
			String nrB = Position.from(TEAM_B_NR_SPALTE, zeile).getAddress();
			String[] formeln = nrFormeln[zeile - ERSTE_SPIELTAG_DATEN_ZEILE];
			String nameA = TeamSchluessel.istFreispielNrFormel(formeln[0]) ? "\"\"" : MeldeListeHelper.teamNameFormel(TeamSchluessel.ausNrFormel(formeln[0], nrA),
					true, Formation.NUR_TEAMNAME, false);
			String nameB = TeamSchluessel.istFreispielNrFormel(formeln[1]) ? "\"" + I18n.get("spielplan.freispiel.name") + "\""
					: MeldeListeHelper.teamNameFormel(TeamSchluessel.ausNrFormel(formeln[1], nrB),
					true, Formation.NUR_TEAMNAME, false);
			namen[zeile - ERSTE_SPIELTAG_DATEN_ZEILE][0] = "IF(" + nrA + "<=0;\"\";" + nameA + ")";
			namen[zeile - ERSTE_SPIELTAG_DATEN_ZEILE][1] = "IF(" + nrB + "<=0;\"" + I18n.get("spielplan.freispiel.name") + "\";" + nameB + ")";
		}
		getSheetHelper().setFormulaArrayInRange(getXSpreadSheet(), RangePosition.from(
				NAME_A_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE, NAME_B_SPALTE, letzteSpielZeile), namen);
	}

	public static boolean istFreispiel(int teamA, int teamB) {
		return teamA > 0 && teamB <= 0;
	}

	private int letzteSpielZeile() throws GenerateException {
		return letzteSpielZeile(this);
	}

	/**
	 * Statische Variante: ermittelt die letzte Daten-Zeile des Spielplans anhand der
	 * Spiel-Nr-Spalte. Nutzbar ohne vollständig initialisiertes {@code LigaSpielPlanSheet}
	 * (z.B. im Formatierer-Runner oder in {@link de.petanqueturniermanager.liga.blattschutz.LigaBlattschutzKonfiguration}).
	 */
	public static int letzteSpielZeile(ISheet iSheet) throws GenerateException {
		Position letzte = RangeSearchHelper.from(iSheet, RangePosition.from(SPIEL_NR_SPALTE, 0, SPIEL_NR_SPALTE, 999))
				.searchLastNotEmptyInSpalte();
		// Leere Liga-Spielpläne sind im asynchronen Formatierer zulässig; der Sentinel greift in bestehende <-Guards.
		return letzte != null ? letzte.getZeile() : ERSTE_SPIELTAG_DATEN_ZEILE - 1;
	}

	/**
	 * @return the meldeListe
	 */
	protected final LigaMeldeListeSheetUpdate getMeldeListe() {
		return meldeListe;
	}

	/**
	 * @param list
	 * @throws GenerateException
	 */
	public void spielErgebnisseEinlesen(List<List<List<SpielErgebnis>>> list) throws GenerateException {
		RangeData rangeData = new RangeData();

		for (List<List<SpielErgebnis>> runde : list) {
			for (List<SpielErgebnis> begegnung : runde) {
				SheetRunner.testDoCancelTask();
				RowData ergebnisseRow = rangeData.addNewRow();
				int spieleTeamA = 0;
				int spieleTeamB = 0;
				int spielPunkteA = 0;
				int spielPunkteB = 0;

				for (SpielErgebnis erg : begegnung) {
					spieleTeamA += erg.siegA() ? 1 : 0;
					spieleTeamB += erg.siegB() ? 1 : 0;
					spielPunkteA += erg.getSpielPunkteA();
					spielPunkteB += erg.getSpielPunkteB();
				}
				if (begegnung.isEmpty()) {
					ergebnisseRow.newString("");
					ergebnisseRow.newString("");
					ergebnisseRow.newString("");
					ergebnisseRow.newString("");
				} else {
					ergebnisseRow.newInt(spieleTeamA);
					ergebnisseRow.newInt(spieleTeamB);
					ergebnisseRow.newInt(spielPunkteA);
					ergebnisseRow.newInt(spielPunkteB);
				}
			}
		}
		// --------------------
		Position startPosSpiele = Position.from(SPIELE_A_SPALTE, ERSTE_SPIELTAG_DATEN_ZEILE);
		RangeHelper.from(this, rangeData.getRangePosition(startPosSpiele)).setDataInRange(rangeData);
	}

}
