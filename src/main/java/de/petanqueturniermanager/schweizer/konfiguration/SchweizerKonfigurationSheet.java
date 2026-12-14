/*
 * Erstellung 12.04.2020 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.konfiguration;

import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.konfiguration.BaseKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.IFormationKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.supermelee.SpielRundeNr;

/**
 * @author Michael Massee
 */
public class SchweizerKonfigurationSheet extends BaseKonfigurationSheet
		implements ISchweizerPropertiesSpalte, IFormationKonfiguration {

	private final SchweizerPropertiesSpalte propertiesSpalte;

	/**
	 * @param workingSpreadsheet
	 */
	public SchweizerKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
		this(workingSpreadsheet, TurnierSystem.SCHWEIZER);
	}

	protected SchweizerKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet, TurnierSystem ts) {
		super(workingSpreadsheet, ts);
		propertiesSpalte = erstellePropertiesSpalte();
	}

	protected SchweizerPropertiesSpalte erstellePropertiesSpalte() {
		return new SchweizerPropertiesSpalte(this);
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return this;
	}

	@Override
	protected void doRun() throws GenerateException {
		// nur Activ setzten
		TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet()).setActiv();
	}

	@Override
	public SchweizerPropertiesSpalte getPropertiesSpalte() {
		return propertiesSpalte;
	}

	@Override
	protected void initPageStylesTurnierSystem() {
		// default page Style
		PageStyleHelper.from(this, PageStyle.PETTURNMNGR).initDefaultFooter().setHeaderLeft(getKopfZeileLinks())
				.setHeaderCenter(getKopfZeileMitte()).setHeaderRight(getKopfZeileRechts()).create();
	}

	@Override
	public String getKopfZeileLinks() {
		return propertiesSpalte.getKopfZeileLinks();
	}

	@Override
	public String getKopfZeileMitte() {
		return propertiesSpalte.getKopfZeileMitte();
	}

	public void setKopfZeileMitte(String text) {
		propertiesSpalte.setKopfZeileMitte(text);
	}

	@Override
	public String getKopfZeileRechts() {
		return propertiesSpalte.getKopfZeileRechts();
	}

	@Override
	public final void setAktiveSpielRunde(SpielRundeNr neueSpielrunde) {
		getPropertiesSpalte().setAktiveSpielRunde(neueSpielrunde);
	}

	@Override
	public final SpielRundeNr getAktiveSpielRunde() {
		return getPropertiesSpalte().getAktiveSpielRunde();
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeGerade() {
		return getPropertiesSpalte().getSpielRundeHintergrundFarbeGerade();
	}

	@Override
	public SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle() {
		return getPropertiesSpalte().getSpielRundeHintergrundFarbeGeradeStyle();
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeUnGerade() {
		return getPropertiesSpalte().getSpielRundeHintergrundFarbeUnGerade();
	}

	@Override
	public SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle() {
		return getPropertiesSpalte().getSpielRundeHintergrundFarbeUnGeradeStyle();
	}

	@Override
	public Integer getSpielRundeHeaderFarbe() {
		return getPropertiesSpalte().getSpielRundeHeaderFarbe();
	}

	@Override
	public SpielrundeSpielbahn getSpielrundeSpielbahn() {
		return propertiesSpalte.getSpielrundeSpielbahn();
	}

	@Override
	public void setSpielrundeSpielbahn(SpielrundeSpielbahn option) {
		propertiesSpalte.setSpielrundeSpielbahn(option);
	}

	@Override
	public Formation getMeldeListeFormation() {
		return propertiesSpalte.getMeldeListeFormation();
	}

	@Override
	public boolean isMeldeListeTeamnameAnzeigen() {
		return propertiesSpalte.isMeldeListeTeamnameAnzeigen();
	}

	@Override
	public boolean isMeldeListeVereinsnameAnzeigen() {
		return propertiesSpalte.isMeldeListeVereinsnameAnzeigen();
	}

	@Override
	public void setMeldeListeFormation(Formation formation) {
		propertiesSpalte.setMeldeListeFormation(formation);
	}

	@Override
	public void setMeldeListeTeamnameAnzeigen(boolean anzeigen) {
		propertiesSpalte.setMeldeListeTeamnameAnzeigen(anzeigen);
	}

	@Override
	public void setMeldeListeVereinsnameAnzeigen(boolean anzeigen) {
		propertiesSpalte.setMeldeListeVereinsnameAnzeigen(anzeigen);
	}

	@Override
	public TeamAnzeige getSpielplanTeamAnzeige() {
		return propertiesSpalte.getSpielplanTeamAnzeige();
	}

	@Override
	public void setSpielplanTeamAnzeige(TeamAnzeige anzeige) {
		propertiesSpalte.setSpielplanTeamAnzeige(anzeige);
	}

	@Override
	public TeamAnzeige getRanglisteTeamAnzeige() {
		return propertiesSpalte.getRanglisteTeamAnzeige();
	}

	@Override
	public void setRanglisteTeamAnzeige(TeamAnzeige anzeige) {
		propertiesSpalte.setRanglisteTeamAnzeige(anzeige);
	}

	@Override
	public SchweizerRankingModus getRankingModus() {
		return propertiesSpalte.getRankingModus();
	}

	@Override
	public void setRankingModus(SchweizerRankingModus modus) {
		propertiesSpalte.setRankingModus(modus);
	}

	@Override
	public SchweizerFreilosBuchholzModus getFreilosBuchholzModus() {
		return propertiesSpalte.getFreilosBuchholzModus();
	}

	@Override
	public void setFreilosBuchholzModus(SchweizerFreilosBuchholzModus modus) {
		propertiesSpalte.setFreilosBuchholzModus(modus);
	}

	@Override
	public boolean isRanglisteFreilosSpalteAnzeigen() {
		return propertiesSpalte.isRanglisteFreilosSpalteAnzeigen();
	}

	@Override
	public void setRanglisteFreilosSpalteAnzeigen(boolean anzeigen) {
		propertiesSpalte.setRanglisteFreilosSpalteAnzeigen(anzeigen);
	}

	@Override
	public Integer getFreispielPunktePlus() {
		return getPropertiesSpalte().getFreispielPunktePlus();
	}

	@Override
	public Integer getFreispielPunkteMinus() {
		return getPropertiesSpalte().getFreispielPunkteMinus();
	}

	@Override
	public boolean isZeitplanAktiv() {
		return propertiesSpalte.isZeitplanAktiv();
	}

	@Override
	public void setZeitplanAktiv(boolean aktiv) {
		propertiesSpalte.setZeitplanAktiv(aktiv);
	}

	/** @return {@code true}, wenn beim Erzeugen einer Spielrunde der Anwurf je Begegnung ausgewürfelt wird */
	public boolean isAnwurfAuslosen() {
		return propertiesSpalte.isAnwurfAuslosen();
	}

	public void setAnwurfAuslosen(boolean auslosen) {
		propertiesSpalte.setAnwurfAuslosen(auslosen);
	}

	@Override
	public int getAnzahlBahnen() {
		return propertiesSpalte.getAnzahlBahnen();
	}

	public void setAnzahlBahnen(int anzahl) {
		propertiesSpalte.setAnzahlBahnen(anzahl);
	}

	@Override
	public String getGesperrteBahnen() {
		return propertiesSpalte.getGesperrteBahnen();
	}

	public void setGesperrteBahnen(String sperrliste) {
		propertiesSpalte.setGesperrteBahnen(sperrliste);
	}

	@Override
	public boolean isDurchgangAufteilungWirksam() {
		return propertiesSpalte.isDurchgangAufteilungWirksam();
	}

	@Override
	public boolean isDurchgangGleichmaessigAufgeteilt() {
		return propertiesSpalte.isDurchgangGleichmaessigAufgeteilt();
	}

	@Override
	public void setDurchgangGleichmaessigAufteilen(boolean gleichmaessig) {
		propertiesSpalte.setDurchgangGleichmaessigAufteilen(gleichmaessig);
	}

	@Override
	public int getZeitplanZeitlimitMinuten() {
		return propertiesSpalte.getZeitplanZeitlimitMinuten();
	}

	@Override
	public void setZeitplanZeitlimitMinuten(int minuten) {
		propertiesSpalte.setZeitplanZeitlimitMinuten(minuten);
	}

	@Override
	public int getZeitplanDurchgangPauseMinuten() {
		return propertiesSpalte.getZeitplanDurchgangPauseMinuten();
	}

	@Override
	public void setZeitplanDurchgangPauseMinuten(int minuten) {
		propertiesSpalte.setZeitplanDurchgangPauseMinuten(minuten);
	}

	@Override
	public int getZeitplanRundenPauseMinuten() {
		return propertiesSpalte.getZeitplanRundenPauseMinuten();
	}

	@Override
	public void setZeitplanRundenPauseMinuten(int minuten) {
		propertiesSpalte.setZeitplanRundenPauseMinuten(minuten);
	}

	@Override
	public String getZeitplanTurnierStartzeit() {
		return propertiesSpalte.getZeitplanTurnierStartzeit();
	}

	@Override
	public void setZeitplanTurnierStartzeit(String hhMm) {
		propertiesSpalte.setZeitplanTurnierStartzeit(hhMm);
	}

}
