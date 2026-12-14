/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.poule.konfiguration;

import java.util.ArrayList;
import java.util.List;

import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.konfiguration.TeamAnzeigePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.ko.konfiguration.KoPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;

/**
 * Konfigurationsspalte für das Poule-A/B-Turniersystem.
 * Verwaltet Formation, Teamname- und Vereinsname-Einstellung sowie Grundfarben.
 */
public class PoulePropertiesSpalte extends TeamAnzeigePropertiesSpalte implements IPoulePropertiesSpalte {

    public static final List<ConfigProperty<?>> KONFIG_PROPERTIES = new ArrayList<>();

    private static final String KONFIG_PROP_MELDELISTE_FORMATION   = "Meldeliste Formation";
    private static final String KONFIG_PROP_MELDELISTE_TEAMNAME    = "Meldeliste Teamname";
    private static final String KONFIG_PROP_MELDELISTE_VEREINSNAME = "Meldeliste Vereinsname";
    private static final String KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE = "Spielplan Team Anzeige";

    static {

		ADDUploadProp(KONFIG_PROPERTIES);
		ADDSpielrundenExportProp(KONFIG_PROPERTIES);
		ADDTeilnehmerlisteExportProp(KONFIG_PROPERTIES);
		ADDAbschlussSheetExportProp(KONFIG_PROPERTIES);
        ADDBaseProp(KONFIG_PROPERTIES, false); // Rangliste-Farben noch nicht benötigt
        addCheckinSortProp(KONFIG_PROPERTIES);
        addPtmOnlineErgebnisPruefenProp(KONFIG_PROPERTIES);
        addPtmOnlineLiveProps(KONFIG_PROPERTIES, true);
        addPtmOnlineSyncBlattProp(KONFIG_PROPERTIES);
        addTeilnehmerListeSortProp(KONFIG_PROPERTIES);
        addMeleeAnmeldungProp(KONFIG_PROPERTIES);
        addAnwurfAuslosenProp(KONFIG_PROPERTIES);
    }

    private static final String KONFIG_PROP_KOPF_ZEILE_LINKS      = "Kopfzeile Links";
    private static final String KONFIG_PROP_KOPF_ZEILE_MITTE      = "Kopfzeile Mitte";
    private static final String KONFIG_PROP_KOPF_ZEILE_RECHTS     = "Kopfzeile Rechts";
    private static final String KONFIG_PROP_SPIELPLAN_MIT_BAHN                = "Spielplan Bahnspalte";
    private static final String KONFIG_PROP_TAB_COLOR_POULE_VORRUNDE          = "Tab-Farbe Poule-Vorrunde";
    private static final String KONFIG_PROP_TAB_COLOR_POULE_VORRUNDEN_RANGL   = "Tab-Farbe Poule-Vorrunden-Rangliste";

    static {
        KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_LINKS)
                .setDescription("config.desc.header.links"));
        KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_MITTE)
                .setDescription("config.desc.header.mitte"));
        KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_RECHTS)
                .setDescription("config.desc.header.rechts"));

        // Formation/Teamname/Vereinsname sind nach Meldeliste-Erstellung nicht mehr änderbar
        // (nur noch über den Turnier-Parameter-Dialog beim Anlegen) - daher intern(), nicht im Options-Dialog.
        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_MELDELISTE_FORMATION)
                .setDefaultVal(Formation.TRIPLETTE.name())
                .setDescription("config.desc.meldeliste.formation"))
                .addAuswahl(Formation.TETE.name(), Formation.TETE.getBezeichnung())
                .addAuswahl(Formation.DOUBLETTE.name(), Formation.DOUBLETTE.getBezeichnung())
                .addAuswahl(Formation.TRIPLETTE.name(), Formation.TRIPLETTE.getBezeichnung())
                .addAuswahl(Formation.NUR_TEAMNAME.name(), Formation.NUR_TEAMNAME.getBezeichnung())
                .intern());

        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_MELDELISTE_TEAMNAME)
                .setDefaultVal("N").setDescription("config.desc.meldeliste.teamname"))
                .addAuswahl("J", "Ja").addAuswahl("N", "Nein")
                .intern());

        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_MELDELISTE_VEREINSNAME)
                .setDefaultVal("N").setDescription("config.desc.schweizer.vereinsname"))
                .addAuswahl("J", "Ja").addAuswahl("N", "Nein")
                .intern());

        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE)
                // Standard NAME: Poule-Spielpläne zeigten schon immer Team- bzw. Spielernamen.
                .setDefaultVal(TeamAnzeige.NAME.name())
                .setDescription("config.desc.poule.spielplan.team.anzeige"))
                .addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
                .addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
                .addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_RANGLISTE_TEAM_ANZEIGE)
                .setDefaultVal(TeamAnzeige.NAME.name())
                .setDescription("config.desc.poule.rangliste.team.anzeige"))
                .addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
                .addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
                .addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

        KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_SPIELPLAN_MIT_BAHN)
                .setDefaultVal("N").setDescription("config.desc.poule.spielplan.mit.bahnspalte"))
                .addAuswahl("J", "Ja").addAuswahl("N", "Nein")
                .inDialog(Dialoggruppe.BAHNEN));

        KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_POULE_VORRUNDE)
                .setDefaultVal(SheetTabFarben.POULE_VORRUNDE)
                .setDescription("config.desc.tab.farbe.poule.vorrunde").tabFarbe());
        KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_POULE_VORRUNDEN_RANGL)
                .setDefaultVal(SheetTabFarben.POULE_VORRUNDEN_RANGLISTE)
                .setDescription("config.desc.tab.farbe.poule.vorrunden.rangliste").tabFarbe());
        KoPropertiesSpalte.addKoBracketTeamAnzeigeProperty(KONFIG_PROPERTIES);
        KoPropertiesSpalte.addKoBracketColorProperties(KONFIG_PROPERTIES);
    }

    protected PoulePropertiesSpalte(ISheet sheet) {
        super(sheet);
    }

    @Override
    protected List<ConfigProperty<?>> getKonfigProperties() {
        return KONFIG_PROPERTIES;
    }

    public String getKopfZeileLinks() {
        return readStringProperty(KONFIG_PROP_KOPF_ZEILE_LINKS);
    }

    public String getKopfZeileMitte() {
        return readStringProperty(KONFIG_PROP_KOPF_ZEILE_MITTE);
    }

    public void setKopfZeileMitte(String text) {
        setStringProperty(KONFIG_PROP_KOPF_ZEILE_MITTE, text);
    }

    public String getKopfZeileRechts() {
        return readStringProperty(KONFIG_PROP_KOPF_ZEILE_RECHTS);
    }

    @Override
    public Formation getMeldeListeFormation() {
        return readEnumProperty(KONFIG_PROP_MELDELISTE_FORMATION, Formation.class, Formation.TRIPLETTE);
    }

    @Override
    public boolean isMeldeListeTeamnameAnzeigen() {
        // Nur Teamname: Teamname-Anzeige ist die einzige Team-Identität und daher zwingend aktiv,
        // unabhängig vom gespeicherten Rohwert (z.B. bei älteren Dateien).
        if (getMeldeListeFormation() == Formation.NUR_TEAMNAME) {
            return true;
        }
        return "J".equalsIgnoreCase(readStringProperty(KONFIG_PROP_MELDELISTE_TEAMNAME));
    }

    @Override
    public boolean isMeldeListeVereinsnameAnzeigen() {
        return "J".equalsIgnoreCase(readStringProperty(KONFIG_PROP_MELDELISTE_VEREINSNAME));
    }

    @Override
    public void setMeldeListeFormation(Formation formation) {
        setStringProperty(KONFIG_PROP_MELDELISTE_FORMATION, formation.name());
        if (formation == Formation.NUR_TEAMNAME) {
            setMeldeListeTeamnameAnzeigen(true); // persistiert den erzwungenen Zustand
        }
    }

    @Override
    public void setMeldeListeTeamnameAnzeigen(boolean anzeigen) {
        setStringProperty(KONFIG_PROP_MELDELISTE_TEAMNAME, anzeigen ? "J" : "N");
    }

    @Override
    public void setMeldeListeVereinsnameAnzeigen(boolean anzeigen) {
        setStringProperty(KONFIG_PROP_MELDELISTE_VEREINSNAME, anzeigen ? "J" : "N");
    }

    @Override
    public TeamAnzeige getSpielplanTeamAnzeige() {
        return leseTeamAnzeige(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, TeamAnzeige.NAME);
    }

    @Override
    public void setSpielplanTeamAnzeige(TeamAnzeige anzeige) {
        schreibeTeamAnzeige(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, anzeige);
    }

    public TeamAnzeige getSpielbaumTeamAnzeige() {
        return leseTeamAnzeige(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_TEAM_ANZEIGE, TeamAnzeige.NR);
    }

    public void setSpielbaumTeamAnzeige(TeamAnzeige anzeige) {
        schreibeTeamAnzeige(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_TEAM_ANZEIGE, anzeige);
    }

    @Override
    public boolean isSpielplanMitBahnspalte() {
        return "J".equalsIgnoreCase(readStringProperty(KONFIG_PROP_SPIELPLAN_MIT_BAHN));
    }

    @Override
    public void setSpielplanMitBahnspalte(boolean mitBahnspalte) {
        setStringProperty(KONFIG_PROP_SPIELPLAN_MIT_BAHN, mitBahnspalte ? "J" : "N");
    }

    @Override
    public int getPouleVorrundeTabFarbe() {
        return readIntProperty(KONFIG_PROP_TAB_COLOR_POULE_VORRUNDE);
    }

    @Override
    public int getPouleVorrundenRanglisteTabFarbe() {
        return readIntProperty(KONFIG_PROP_TAB_COLOR_POULE_VORRUNDEN_RANGL);
    }

    public int getKoTurnierbaumTabFarbe()       { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TAB_COLOR_KO_TURNIERBAUM); }
    public int getTurnierbaumHeaderFarbe()      { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_HEADER); }
    public int getTurnierbaumTeamAFarbe()       { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_TEAM_A); }
    public int getTurnierbaumTeamBFarbe()       { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_TEAM_B); }
    public int getTurnierbaumSiegerFarbe()      { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_SIEGER); }
    public int getTurnierbaumBahnFarbe()        { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_BAHN); }
    public int getTurnierbaumDrittePlatzFarbe() { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_DRITTE_PLATZ); }
}
