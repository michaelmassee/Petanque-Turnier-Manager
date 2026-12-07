/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko.konfiguration;

import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.konfiguration.BaseKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.IFormationKonfiguration;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.pagestyle.PageStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Konfigurationssheet für das K.-O.-Turniersystem.
 */
public class KoKonfigurationSheet extends BaseKonfigurationSheet
		implements IKoBracketKonfiguration, IFormationKonfiguration {

	private final KoPropertiesSpalte propertiesSpalte;

	public KoKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, TurnierSystem.KO);
		propertiesSpalte = new KoPropertiesSpalte(this);
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return this;
	}

	@Override
	protected void doRun() throws GenerateException {
		TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet()).setActiv();
	}

	@Override
	public IPropertiesSpalte getPropertiesSpalte() {
		return propertiesSpalte;
	}

	public KoPropertiesSpalte getKoPropertiesSpalte() {
		return propertiesSpalte;
	}

	@Override
	protected void initPageStylesTurnierSystem() {
		PageStyleHelper.from(this, PageStyle.PETTURNMNGR).initDefaultFooter()
				.setHeaderLeft(getKopfZeileLinks())
				.setHeaderCenter(getKopfZeileMitte())
				.setHeaderRight(getKopfZeileRechts())
				.create();
	}

	public String getKopfZeileLinks() {
		return propertiesSpalte.getKopfZeileLinks();
	}

	public String getKopfZeileMitte() {
		return propertiesSpalte.getKopfZeileMitte();
	}

	public void setKopfZeileMitte(String text) {
		propertiesSpalte.setKopfZeileMitte(text);
	}

	public String getKopfZeileRechts() {
		return propertiesSpalte.getKopfZeileRechts();
	}

	public Formation getMeldeListeFormation() {
		return propertiesSpalte.getMeldeListeFormation();
	}

	public void setMeldeListeFormation(Formation formation) {
		propertiesSpalte.setMeldeListeFormation(formation);
	}

	public boolean isMeldeListeTeamnameAnzeigen() {
		return propertiesSpalte.isMeldeListeTeamnameAnzeigen();
	}

	public void setMeldeListeTeamnameAnzeigen(boolean anzeigen) {
		propertiesSpalte.setMeldeListeTeamnameAnzeigen(anzeigen);
	}

	public boolean isMeldeListeVereinsnameAnzeigen() {
		return propertiesSpalte.isMeldeListeVereinsnameAnzeigen();
	}

	public void setMeldeListeVereinsnameAnzeigen(boolean anzeigen) {
		propertiesSpalte.setMeldeListeVereinsnameAnzeigen(anzeigen);
	}

	public TeamAnzeige getSpielbaumTeamAnzeige() {
		return propertiesSpalte.getSpielbaumTeamAnzeige();
	}

	public void setSpielbaumTeamAnzeige(TeamAnzeige anzeige) {
		propertiesSpalte.setSpielbaumTeamAnzeige(anzeige);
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

	public SpielrundeSpielbahn getSpielbaumSpielbahn() {
		return propertiesSpalte.getSpielbaumSpielbahn();
	}

	public void setSpielbaumSpielbahn(SpielrundeSpielbahn spielbahn) {
		propertiesSpalte.setSpielbaumSpielbahn(spielbahn);
	}

	public boolean isSpielbaumSpielUmPlatz3() {
		return propertiesSpalte.isSpielbaumSpielUmPlatz3();
	}

	public void setSpielbaumSpielUmPlatz3(boolean anzeigen) {
		propertiesSpalte.setSpielbaumSpielUmPlatz3(anzeigen);
	}

	@Override
	public boolean isSpielbaumBahnNurRunde1() {
		return propertiesSpalte.isSpielbaumBahnNurRunde1();
	}

	public void setSpielbaumBahnNurRunde1(boolean nurRunde1) {
		propertiesSpalte.setSpielbaumBahnNurRunde1(nurRunde1);
	}

	public int getGruppenGroesse() {
		return propertiesSpalte.getGruppenGroesse();
	}

	public void setGruppenGroesse(int gruppenGroesse) {
		propertiesSpalte.setGruppenGroesse(gruppenGroesse);
	}

	@Override
	public int getMinLetzteGruppeGroesse() {
		return propertiesSpalte.getMinLetzteGruppeGroesse();
	}

	public void setMinLetzteGruppeGroesse(int wert) {
		propertiesSpalte.setMinLetzteGruppeGroesse(wert);
	}

	@Override public int getKoTurnierbaumTabFarbe()       { return propertiesSpalte.getKoTurnierbaumTabFarbe(); }
	@Override public int getTurnierbaumHeaderFarbe()      { return propertiesSpalte.getTurnierbaumHeaderFarbe(); }
	@Override public int getTurnierbaumTeamAFarbe()       { return propertiesSpalte.getTurnierbaumTeamAFarbe(); }
	@Override public int getTurnierbaumTeamBFarbe()       { return propertiesSpalte.getTurnierbaumTeamBFarbe(); }
	@Override public int getTurnierbaumSiegerFarbe()      { return propertiesSpalte.getTurnierbaumSiegerFarbe(); }
	@Override public int getTurnierbaumBahnFarbe()        { return propertiesSpalte.getTurnierbaumBahnFarbe(); }
	@Override public int getTurnierbaumDrittePlatzFarbe() { return propertiesSpalte.getTurnierbaumDrittePlatzFarbe(); }
}
