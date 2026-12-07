/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.konfiguration;

import de.petanqueturniermanager.algorithmen.formulex.FreilosPunkte;
import de.petanqueturniermanager.basesheet.konfiguration.BaseKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IFreispielPropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IZeitplanPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.IFormationKonfiguration;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.supermelee.SpielRundeNr;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;

/**
 * Konfigurationssheet für das Formule X Turniersystem.
 */
public class FormuleXKonfigurationSheet extends BaseKonfigurationSheet
        implements IFreispielPropertiesSpalte, IZeitplanPropertiesSpalte, IFormationKonfiguration {

    private final FormuleXPropertiesSpalte propertiesSpalte;

    public FormuleXKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
        super(workingSpreadsheet, TurnierSystem.FORMULEX);
        propertiesSpalte = new FormuleXPropertiesSpalte(this);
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
    public FormuleXPropertiesSpalte getPropertiesSpalte() {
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

    public void setAktiveSpielRunde(SpielRundeNr spielrunde) {
        propertiesSpalte.setAktiveSpielRunde(spielrunde);
    }

    public SpielRundeNr getAktiveSpielRunde() {
        return propertiesSpalte.getAktiveSpielRunde();
    }

    @Override
    public SpielrundeSpielbahn getSpielrundeSpielbahn() {
        return propertiesSpalte.getSpielrundeSpielbahn();
    }

    public void setSpielrundeSpielbahn(SpielrundeSpielbahn option) {
        propertiesSpalte.setSpielrundeSpielbahn(option);
    }

    public Integer getSpielRundeHintergrundFarbeGerade() {
        return propertiesSpalte.getSpielRundeHintergrundFarbeGerade();
    }

    public SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle() {
        return propertiesSpalte.getSpielRundeHintergrundFarbeGeradeStyle();
    }

    public Integer getSpielRundeHintergrundFarbeUnGerade() {
        return propertiesSpalte.getSpielRundeHintergrundFarbeUnGerade();
    }

    public SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle() {
        return propertiesSpalte.getSpielRundeHintergrundFarbeUnGeradeStyle();
    }

    public Integer getSpielRundeHeaderFarbe() {
        return propertiesSpalte.getSpielRundeHeaderFarbe();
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

    public TeamAnzeige getRanglisteTeamAnzeige() {
        return propertiesSpalte.getRanglisteTeamAnzeige();
    }

    public void setRanglisteTeamAnzeige(TeamAnzeige anzeige) {
        propertiesSpalte.setRanglisteTeamAnzeige(anzeige);
    }

    @Override
    public Integer getFreispielPunktePlus() {
        return propertiesSpalte.getFreispielPunktePlus();
    }

    @Override
    public Integer getFreispielPunkteMinus() {
        return propertiesSpalte.getFreispielPunkteMinus();
    }

    /**
     * @return die konfigurierten Freilos-Punkte für die Formule-X-Wertung
     */
    public FreilosPunkte getFreilosPunkte() {
        return new FreilosPunkte(getFreispielPunktePlus(), getFreispielPunkteMinus());
    }

    @Override
    public boolean isZeitplanAktiv() {
        return propertiesSpalte.isZeitplanAktiv();
    }

    @Override
    public void setZeitplanAktiv(boolean aktiv) {
        propertiesSpalte.setZeitplanAktiv(aktiv);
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
