/*
 * Erstellung 09.12.2019 / Michael Massee
 */
package de.petanqueturniermanager.jedergegenjeden.rangliste;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.addins.GlobalImpl;
import de.petanqueturniermanager.algorithmen.liga.DirektvergleichResult;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeldungenSpalte;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RanglisteGeradeUngeradeFormatHelper;
import de.petanqueturniermanager.helper.sheet.SheetFreeze;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.jedergegenjeden.konfiguration.JGJKonfigurationSheet;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJMeldeListeSheet_Update;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJSpielPlanSheet;
import de.petanqueturniermanager.model.IMeldung;
import de.petanqueturniermanager.model.LigaSpielPlan;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;

/**
 * @author Michael Massee
 */
public class JGJRanglisteDirektvergleichSheet extends SheetRunner implements ISheet {

	private static final int MARGIN = 120;
	private static final String METADATA_SCHLUESSEL = SheetMetadataHelper.SCHLUESSEL_JGJ_DIREKTVERGLEICH;

	private final JGJKonfigurationSheet konfigurationSheet;
	private final JGJMeldeListeSheet_Update meldeListe;
	private final MeldungenSpalte<TeamMeldungen, Team> meldungenSpalte;
	private LigaSpielPlan spielPlan;

	public static final int ERSTE_DATEN_ZEILE = 1; // Zeile 2
	public static final int TEAM_NR_SPALTE = 0; // Spalte A=0
	public static final int TEAM_NR_HEADER_ZEILE = 0; // zeile 1
	public static final int ERSTE_SPALTE_DIREKTVERGLEICH = 2;

	/**
	 * @param workingSpreadsheet
	 */
	public JGJRanglisteDirektvergleichSheet(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, TurnierSystem.JGJ, "JGJ-RanglisteSheet");
		konfigurationSheet = new JGJKonfigurationSheet(workingSpreadsheet);
		Formation formation = konfigurationSheet.getMeldeListeFormation();
		int offset = konfigurationSheet.isMeldeListeTeamnameAnzeigen() ? 2 : 1;
		meldungenSpalte = MeldungenSpalte.builder().spalteMeldungNameWidth(JGJKonfigurationSheet.MELDUNG_NAME_WIDTH)
				.ersteDatenZiele(ERSTE_DATEN_ZEILE).spielerNrSpalte(TEAM_NR_SPALTE)
				.ersteMeldungNameSpalteOffset(offset)
				.sheet(this)
				.formation(formation).anzZeilenInHeader(1).build();
		meldeListe = initMeldeListeSheet(workingSpreadsheet);

	}

	@Override
	protected JGJKonfigurationSheet getKonfigurationSheet() {
		return konfigurationSheet;
	}

	@VisibleForTesting
	JGJMeldeListeSheet_Update initMeldeListeSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new JGJMeldeListeSheet_Update(workingSpreadsheet);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return SheetMetadataHelper.findeSheetUndHeile(
				getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), METADATA_SCHLUESSEL, SheetNamen.LEGACY_DIREKTVERGLEICH);
	}

	@Override
	protected void doRun() throws GenerateException {
		upDateSheet();
	}

	public void aktualisieren() throws GenerateException {
		upDateSheet();
	}

	/**
	 * @throws GenerateException
	 */
	private void upDateSheet() throws GenerateException {
		meldeListe.upDateSheet();
		TeamMeldungen alleMeldungen = meldeListe.getAlleMeldungen();
		this.spielPlan = new LigaSpielPlan(alleMeldungen);

		getxCalculatable().enableAutomaticCalculation(false); // speed up
		if (!alleMeldungen.isValid()) {
			processBoxinfo("processbox.abbruch");
			MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK).caption(I18n.get("msg.caption.jgj.spielplan"))
					.message(I18n.get("msg.text.ungueltige.anzahl.meldungen")).show();
			return;
		}

		if (!NewSheet.from(this, SheetNamen.direktvergleich(), METADATA_SCHLUESSEL)
				.pos(DefaultSheetPos.JGJ_DIREKTEVERGLEICH).setForceCreate(true).setActiv()
				.hideGrid().tabColor(konfigurationSheet.getDirektvergleichTabFarbe()).create().isDidCreate()) {
			ProcessBox.from().info("Abbruch vom Benutzer, JGJ Direktvergleich wurde nicht erstellt");
			return;
		}
		meldungenSpalte.alleAktiveUndAusgesetzteMeldungenAusmeldelisteEinfuegen(meldeListe);
		int headerBackColor = getKonfigurationSheet().getRanglisteHeaderFarbe();
		meldungenSpalte.insertHeaderInSheet(headerBackColor);

		dateneinfuegen(alleMeldungen);
		formatData();
		addConditionalFormuleForDirektVergleichReturnCode();
		StringCellValue lastPos = addFooter();
		printBereichDefinieren(lastPos.getPos());
		SheetFreeze.from(getTurnierSheet()).anzZeilen(ERSTE_DATEN_ZEILE).anzSpalten(ERSTE_SPALTE_DIREKTVERGLEICH).doFreeze();
	}

	public int anzTeams() throws GenerateException {
		TeamMeldungen alleMeldungen = meldeListe.getAlleMeldungen();
		return alleMeldungen.getMeldungen().size();
	}

	private void formatData() throws GenerateException {
		processBoxinfo("processbox.direktvergleich.formatieren");

		RangeProperties rangeProp = RangeProperties.from()
				.setBorder(BorderFactory.from().allThin().boldLn().forTop().toBorder()).centerJustify().margin(MARGIN);
		RangeHelper.from(this, allDatenRange()).setRangeProperties(rangeProp);

		RangePosition meldeListeRange = RangePosition.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE, TEAM_NR_SPALTE + 1, // plus anz spalten Tmnr + Namen, minus 1
				ERSTE_DATEN_ZEILE + anzTeams() - 1);

		RanglisteGeradeUngeradeFormatHelper.from(this, meldeListeRange)
				.geradeFarbe(getKonfigurationSheet().getRanglisteHintergrundFarbeGerade())
				.ungeradeFarbe(getKonfigurationSheet().getRanglisteHintergrundFarbeUnGerade()).apply();

		// teamnamen und data trennen mit bold
		RangeHelper.from(this, TEAM_NR_SPALTE + 1, TEAM_NR_HEADER_ZEILE, TEAM_NR_SPALTE + 1,
				TEAM_NR_HEADER_ZEILE + anzTeams()).setRangeProperties(
						RangeProperties.from().setBorder(BorderFactory.from().boldLn().forRight().toBorder()));
	}

	private RangePosition allDatenRange() throws GenerateException {
		int anzTeams = anzTeams();
		return RangePosition.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE, TEAM_NR_SPALTE + anzTeams + 1, // plus anz spalten Tmnr + Namen, minus 1
				ERSTE_DATEN_ZEILE + anzTeams - 1);
	}

	private void dateneinfuegen(TeamMeldungen alleMeldungen) throws GenerateException {
		processBoxinfo("processbox.direktvergleich.einfuegen");

		Position startTeamNrPos = Position.from(ERSTE_SPALTE_DIREKTVERGLEICH, TEAM_NR_HEADER_ZEILE);
		int headerBackColor = getKonfigurationSheet().getRanglisteHeaderFarbe();
		StringCellValue htmNr = StringCellValue.from(getXSpreadSheet()).setPos(startTeamNrPos)
				.setCellBackColor(headerBackColor).centerJustify().setAllThinBorder();

		for (IMeldung<Team> mld : alleMeldungen.getMeldungenSortedByNr()) {
			htmNr.setValue(mld.getNr());
			getSheetHelper().setStringValueInCell(htmNr);
			htmNr.spaltePlusEins();
		}

		// formula einfuegen
		StringCellValue formula = StringCellValue.from(getXSpreadSheet())
				.setCharWeight(com.sun.star.awt.FontWeight.BOLD);
		StringCellValue xStr = StringCellValue.from(getXSpreadSheet()).setValue("x");
		String spielplanBegegnungenVerweis = ligaSpielPlanVerweis(JGJSpielPlanSheet.TEAM_A_NR_SPALTE);
		String spielplanSpieleVerweis = ligaSpielPlanVerweis(JGJSpielPlanSheet.SPIELE_A_SPALTE);
		String spielplanSpielPunkteVerweis = ligaSpielPlanVerweis(JGJSpielPlanSheet.SPIELPNKT_A_SPALTE);
		// Zeile/Spalte = Position in der nach Nr sortierten Liste (wie die Teamspalte links), nicht die Nr selbst:
		// Teamnummern dürfen Lücken haben („Teamnummer ändern“).
		List<IMeldung<Team>> sortiert = alleMeldungen.getMeldungenSortedByNr();
		for (int a = 0; a < sortiert.size(); a++) {
			IMeldung<Team> mldA = sortiert.get(a);
			for (int b = 0; b < sortiert.size(); b++) {
				IMeldung<Team> mldB = sortiert.get(b);
				if (a != b) {
					String formuleStr = direktVergleichFormula(mldA.getNr(), mldB.getNr(), spielplanBegegnungenVerweis,
							spielplanSpieleVerweis, spielplanSpielPunkteVerweis);
					formula.setPos(startTeamNrPos).zeilePlus(a + 1).spaltePlus(b)
							.setComment(mldA.getNr() + ":" + mldB.getNr()).setValue(formuleStr);
					getSheetHelper().setFormulaInCell(formula);
				} else {
					xStr.setPos(startTeamNrPos).zeilePlus(a + 1).spaltePlus(b);
					getSheetHelper().setStringValueInCell(xStr);
				}
			}
		}
	}

	private String ligaSpielPlanVerweis(int startSpalte) throws GenerateException {
		int anzZeilen = (spielPlan.anzRunden() * 2) * spielPlan.anzBegnungenProRunde();
		Position startBegegnungenPos = Position.from(startSpalte, JGJSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE);
		return "$'" + JGJSpielPlanSheet.sheetName() + "'." + startBegegnungenPos.getAddressWith$() + ":"
				+ startBegegnungenPos.spaltePlusEins().zeilePlus(anzZeilen - 1).getAddressWith$();
	}

	private String direktVergleichFormula(int tmA, int tmB, String spielplanBegegnungenVerweis,
			String spielplanSpieleVerweis, String spielplanSpielPunkteVerweis) {
		// =PTM.ALG.DIRECTCOMPARISON(1;2;$'Liga Spielplan'.O3:P32;$'Liga Spielplan'.I3:J32;$'Liga Spielplan'.K3:L32;13)
		return GlobalImpl.PTM_DIREKTVERGLEICH + "(" + tmA + ";" + tmB + ";" + spielplanBegegnungenVerweis + ";"
				+ spielplanSpieleVerweis + ";" + spielplanSpielPunkteVerweis + ";" + DatengueltigkeitHelper.MAX_SPIELPUNKTE
				+ ")";
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	private void addConditionalFormuleForDirektVergleichReturnCode() throws GenerateException {
		processBoxinfo("processbox.direktvergleich.validieren");

		RangePosition rangePosDirektCode = RangePosition.from(ERSTE_SPALTE_DIREKTVERGLEICH, ERSTE_DATEN_ZEILE,
				ERSTE_SPALTE_DIREKTVERGLEICH + anzTeams() - 1, ERSTE_DATEN_ZEILE + anzTeams() - 1);

		RanglisteGeradeUngeradeFormatHelper.from(this, rangePosDirektCode)
				.redCharEqualToValue(DirektvergleichResult.VERLOREN.getCode())
				.greenCharEqualToValue(DirektvergleichResult.GEWONNEN.getCode())
				.geradeFarbe(getKonfigurationSheet().getRanglisteHintergrundFarbeGerade())
				.ungeradeFarbe(getKonfigurationSheet().getRanglisteHintergrundFarbeUnGerade()).apply();

	}

	private int footerStartLinePos() throws GenerateException {
		return ERSTE_DATEN_ZEILE + anzTeams();
	}

	/**
	 * 
	 * @return last pos
	 * @throws GenerateException
	 */
	private StringCellValue addFooter() throws GenerateException {
		processBoxinfo("processbox.fusszeile.einfuegen");
		Position startPos = Position.from(TEAM_NR_SPALTE, footerStartLinePos() + 1);
		StringCellValue direktvergleichResultCode = StringCellValue.from(getXSpreadSheet()).setPos(startPos)
				.setCharHeight(8);
		StringCellValue direktvergleichResultVal = StringCellValue.from(direktvergleichResultCode).spaltePlusEins()
				.setHoriJustify(com.sun.star.table.CellHoriJustify.LEFT);

		List<DirektvergleichResult> sortedList = DirektvergleichResult.stream()
				.sorted(Comparator.comparingInt(DirektvergleichResult::getCode)).collect(Collectors.toList());

		for (DirektvergleichResult drslt : sortedList) {
			direktvergleichResultCode.setValue(drslt.getCode());
			direktvergleichResultVal.setValue(drslt.getAnzeigeText());
			getSheetHelper().setStringValueInCell(direktvergleichResultCode);
			getSheetHelper().setStringValueInCell(direktvergleichResultVal);
			direktvergleichResultCode.zeilePlusEins();
			direktvergleichResultVal.zeilePlusEins();
		}
		return direktvergleichResultCode.zeilePlus(-1); // letzte zeile
	}

	private void printBereichDefinieren(Position footerPos) throws GenerateException {
		processBoxinfo("processbox.print.bereich");
		RangePosition allDatenRange = allDatenRange();
		Position rechtsUnten = Position.from(allDatenRange.getEnde().getSpalte(), footerPos.getZeile());
		Position linksOben = Position.from(0, 0);
		PrintArea.from(getXSpreadSheet(), getWorkingSpreadsheet())
				.setPrintArea(RangePosition.from(linksOben, rechtsUnten));
	}

}
