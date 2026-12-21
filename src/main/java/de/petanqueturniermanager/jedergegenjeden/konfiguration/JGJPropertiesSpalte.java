package de.petanqueturniermanager.jedergegenjeden.konfiguration;

import java.util.ArrayList;
import java.util.List;

import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.konfiguration.TeamAnzeigePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;
import de.petanqueturniermanager.ko.konfiguration.KoPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;

/**
 * Erstellung 01.08.2022 / Michael Massee
 */

public class JGJPropertiesSpalte extends TeamAnzeigePropertiesSpalte implements IJGJProperiesSpalte {

	public static final List<ConfigProperty<?>> KONFIG_PROPERTIES = new ArrayList<>();

	public static final String KONFIG_PROP_FREISPIEL_PUNKTE_PLUS  = "Freispiel Punkte +";
	public static final String KONFIG_PROP_FREISPIEL_PUNKTE_MINUS = "Freispiel Punkte -";
	public static final String KONFIG_PROP_GRUPPENGROESSE = "Gruppengroesse";
	public static final String KONFIG_PROP_RUECKRUNDE = "Rueckrunde";
	public static final String KONFIG_PROP_GESAMTRANGLISTE_SORT_MODUS = "Gesamtrangliste Sortierung";

	private static final String KONFIG_PROP_SPIELPLAN_COLOR_BACK_GERADE = "Spielplan Hintergrund Gerade";
	private static final String KONFIG_PROP_SPIELPLAN_COLOR_BACK_UNGERADE = "Spielplan Hintergrund Ungerade";
	private static final String KONFIG_PROP_SPIELPLAN_COLOR_BACK_HEADER = "Spielplan Header";

	private static final String KONFIG_PROP_KOPF_ZEILE_LINKS = "Kopfzeile Links";
	private static final String KONFIG_PROP_KOPF_ZEILE_MITTE = "Kopfzeile Mitte";
	private static final String KONFIG_PROP_KOPF_ZEILE_RECHTS = "Kopfzeile Rechts";

	private static final String KONFIG_PROP_MELDELISTE_FORMATION = "Meldeliste Formation";
	private static final String KONFIG_PROP_MELDELISTE_TEAMNAME = "Meldeliste Teamname";
	private static final String KONFIG_PROP_MELDELISTE_VEREINSNAME = "Meldeliste Vereinsname";
	private static final String KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE = "Spielplan Team Anzeige";


	static {
		ADDBaseProp(KONFIG_PROPERTIES);
		addCheckinSortProp(KONFIG_PROPERTIES);
		addPtmOnlineErgebnisPruefenProp(KONFIG_PROPERTIES);
		addPtmOnlineLiveProps(KONFIG_PROPERTIES, true);
		addPtmOnlineSyncBlattProp(KONFIG_PROPERTIES);
		addTeilnehmerListeSortProp(KONFIG_PROPERTIES);
		addMeleeAnmeldungProp(KONFIG_PROPERTIES);
		addBahnVorratProps(KONFIG_PROPERTIES);
		addAnwurfAuslosenProp(KONFIG_PROPERTIES);
	}

	static {
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELPLAN_COLOR_BACK_GERADE)
				.setDefaultVal(DEFAULT_GERADE_BACK_COLOR).setDescription("config.desc.jgj.spielplan.gerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELPLAN_COLOR_BACK_UNGERADE)
				.setDefaultVal(DEFAULT_UNGERADE_BACK_COLOR)
				.setDescription("config.desc.jgj.spielplan.ungerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELPLAN_COLOR_BACK_HEADER)
				.setDefaultVal(DEFAULT_HEADER_BACK_COLOR).setDescription("config.desc.jgj.spielplan.header"));

		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_LINKS)
				.setDescription("config.desc.header.links"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_MITTE)
				.setDescription("config.desc.header.mitte"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_RECHTS)
				.setDescription("config.desc.header.rechts"));

		// Formation/Teamname/Vereinsname sind nach Meldeliste-Erstellung nicht mehr änderbar
		// (nur noch über den Turnier-Parameter-Dialog beim Anlegen) - daher intern(), nicht im Options-Dialog.
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_MELDELISTE_FORMATION)
				.setDefaultVal(Formation.TETE.name())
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
				.setDefaultVal("N").setDescription("config.desc.jgj.vereinsname"))
				.addAuswahl("J", "Ja").addAuswahl("N", "Nein")
				.intern());

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE)
				.setDefaultVal(TeamAnzeige.NR.name())
				.setDescription("config.desc.jgj.spielplan.team.anzeige"))
				.addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
				.addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
				.addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_RANGLISTE_TEAM_ANZEIGE)
				.setDefaultVal(TeamAnzeige.NAME.name())
				.setDescription("config.desc.jgj.rangliste.team.anzeige"))
				.addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
				.addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
				.addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_FREISPIEL_PUNKTE_PLUS)
				.setDefaultVal(13).setDescription("config.desc.freispiel.punkte.plus"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_FREISPIEL_PUNKTE_MINUS)
				.setDefaultVal(7).setDescription("config.desc.freispiel.punkte.minus"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_GRUPPENGROESSE)
				.setDefaultVal(0).setDescription("config.desc.jgj.gruppengroesse"));
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_RUECKRUNDE)
				.setDefaultVal(Boolean.FALSE).setDescription("config.desc.jgj.rueckrunde"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_GESAMTRANGLISTE_SORT_MODUS)
				.setDefaultVal(JGJGesamtranglisteSortModus.GRUPPENPLATZ.name())
				.setDescription("config.desc.jgj.gesamtrangliste.sort.modus"))
				.addAuswahl(JGJGesamtranglisteSortModus.GRUPPENPLATZ.name(), "Nach Gruppenplatz (Snake)")
				.addAuswahl(JGJGesamtranglisteSortModus.ABSOLUT.name(), "Absolute Werte"));

		KoPropertiesSpalte.addKoBracketProperties(KONFIG_PROPERTIES);
		KoPropertiesSpalte.addKoBracketColorProperties(KONFIG_PROPERTIES);

		ADDUploadProp(KONFIG_PROPERTIES);
		ADDTeilnehmerlisteExportProp(KONFIG_PROPERTIES);
		ADDAbschlussSheetExportProp(KONFIG_PROPERTIES);
	}

	/**
	 * @param propertiesSpalte
	 * @param erstePropertiesZeile
	 * @param sheet
	 */
	JGJPropertiesSpalte(ISheet sheet) {
		super(sheet);
	}

	@Override
	protected List<ConfigProperty<?>> getKonfigProperties() {
		return KONFIG_PROPERTIES;
	}

	@Override
	public Integer getSpielPlanHintergrundFarbeGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELPLAN_COLOR_BACK_GERADE);
	}

	@Override
	public Integer getSpielPlanHintergrundFarbeUnGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELPLAN_COLOR_BACK_UNGERADE);
	}

	@Override
	public Integer getSpielPlanHeaderFarbe() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELPLAN_COLOR_BACK_HEADER);
	}

	@Override
	public String getKopfZeileLinks() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_LINKS);
	}

	@Override
	public String getKopfZeileMitte() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_MITTE);
	}

	public void setKopfZeileMitte(String text) {
		setStringProperty(KONFIG_PROP_KOPF_ZEILE_MITTE, text);
	}

	@Override
	public String getKopfZeileRechts() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_RECHTS);
	}

	@Override
	public Integer getFreispielPunktePlus() {
		return readIntProperty(KONFIG_PROP_FREISPIEL_PUNKTE_PLUS);
	}

	@Override
	public Integer getFreispielPunkteMinus() {
		return readIntProperty(KONFIG_PROP_FREISPIEL_PUNKTE_MINUS);
	}

	@Override
	public Formation getMeldeListeFormation() {
		return readEnumProperty(KONFIG_PROP_MELDELISTE_FORMATION, Formation.class, Formation.TETE);
	}

	@Override
	public void setMeldeListeFormation(Formation formation) {
		setStringProperty(KONFIG_PROP_MELDELISTE_FORMATION, formation.name());
		if (formation == Formation.NUR_TEAMNAME) {
			setMeldeListeTeamnameAnzeigen(true); // persistiert den erzwungenen Zustand
		}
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
	public void setMeldeListeTeamnameAnzeigen(boolean anzeigen) {
		setStringProperty(KONFIG_PROP_MELDELISTE_TEAMNAME, anzeigen ? "J" : "N");
	}

	@Override
	public boolean isMeldeListeVereinsnameAnzeigen() {
		return "J".equalsIgnoreCase(readStringProperty(KONFIG_PROP_MELDELISTE_VEREINSNAME));
	}

	@Override
	public void setMeldeListeVereinsnameAnzeigen(boolean anzeigen) {
		setStringProperty(KONFIG_PROP_MELDELISTE_VEREINSNAME, anzeigen ? "J" : "N");
	}

	@Override
	public TeamAnzeige getSpielplanTeamAnzeige() {
		return leseTeamAnzeige(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, TeamAnzeige.NR);
	}

	@Override
	public void setSpielplanTeamAnzeige(TeamAnzeige anzeige) {
		schreibeTeamAnzeige(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, anzeige);
	}

	@Override
	public int getGruppengroesse() {
		return Math.max(0, readIntProperty(KONFIG_PROP_GRUPPENGROESSE));
	}

	@Override
	public void setGruppengroesse(int groesse) {
		writeIntProperty(KONFIG_PROP_GRUPPENGROESSE, Math.max(0, groesse));
	}

	@Override
	public boolean isRueckrunde() {
		Boolean val = readBooleanProperty(KONFIG_PROP_RUECKRUNDE);
		return val != null && val;
	}

	@Override
	public JGJGesamtranglisteSortModus getGesamtranglisteSortModus() {
		return readEnumProperty(KONFIG_PROP_GESAMTRANGLISTE_SORT_MODUS,
				JGJGesamtranglisteSortModus.class, JGJGesamtranglisteSortModus.GRUPPENPLATZ);
	}

	public TeamAnzeige getSpielbaumTeamAnzeige() {
		return leseTeamAnzeige(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_TEAM_ANZEIGE, TeamAnzeige.NR);
	}

	public void setSpielbaumTeamAnzeige(TeamAnzeige anzeige) {
		schreibeTeamAnzeige(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_TEAM_ANZEIGE, anzeige);
	}

	public SpielrundeSpielbahn getSpielbaumSpielbahn() {
		return readEnumProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_SPIELBAHN,
				SpielrundeSpielbahn.class, SpielrundeSpielbahn.X);
	}

	public void setSpielbaumSpielbahn(SpielrundeSpielbahn spielbahn) {
		setStringProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_SPIELBAHN, spielbahn.name());
	}

	public boolean isSpielbaumSpielUmPlatz3() {
		return "J".equalsIgnoreCase(readStringProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_PLATZ3));
	}

	public void setSpielbaumSpielUmPlatz3(boolean anzeigen) {
		setStringProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_PLATZ3, anzeigen ? "J" : "N");
	}

	public boolean isSpielbaumBahnNurRunde1() {
		return Boolean.TRUE.equals(readBooleanProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_BAHN_NUR_RUNDE_1));
	}

	public void setSpielbaumBahnNurRunde1(boolean nurRunde1) {
		setStringProperty(KoPropertiesSpalte.KONFIG_PROP_SPIELBAUM_BAHN_NUR_RUNDE_1,
				Boolean.toString(nurRunde1));
	}

	public int getGruppenGroesse() {
		return KoPropertiesSpalte.normalisiereGruppenGroesse(
				readStringProperty(KoPropertiesSpalte.KONFIG_PROP_GRUPPEN_GROESSE));
	}

	public void setGruppenGroesse(int gruppenGroesse) {
		setStringProperty(KoPropertiesSpalte.KONFIG_PROP_GRUPPEN_GROESSE,
				Integer.toString(KoPropertiesSpalte.normalisiereGruppenGroesse(gruppenGroesse)));
	}

	public int getMinLetzteGruppeGroesse() {
		return KoPropertiesSpalte.normalisiereMinLetzteGruppeGroesse(
				readStringProperty(KoPropertiesSpalte.KONFIG_PROP_MIN_LETZTE_GRUPPE_GROESSE));
	}

	public void setMinLetzteGruppeGroesse(int wert) {
		setStringProperty(KoPropertiesSpalte.KONFIG_PROP_MIN_LETZTE_GRUPPE_GROESSE,
				Integer.toString(KoPropertiesSpalte.normalisiereMinLetzteGruppeGroesse(wert)));
	}

	public int getKoTurnierbaumTabFarbe()       { return globaleTabFarbe(KoPropertiesSpalte.KONFIG_PROP_TAB_COLOR_KO_TURNIERBAUM, SheetTabFarben.KO_TURNIERBAUM); }
	public int getTurnierbaumHeaderFarbe()      { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_HEADER); }
	public int getTurnierbaumTeamAFarbe()       { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_TEAM_A); }
	public int getTurnierbaumTeamBFarbe()       { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_TEAM_B); }
	public int getTurnierbaumSiegerFarbe()      { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_SIEGER); }
	public int getTurnierbaumBahnFarbe()        { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_BAHN); }
	public int getTurnierbaumDrittePlatzFarbe() { return readIntProperty(KoPropertiesSpalte.KONFIG_PROP_TURNIERBAUM_COLOR_DRITTE_PLATZ); }

	@Override
	public void setRueckrunde(boolean mitRueckrunde) {
		setStringProperty(KONFIG_PROP_RUECKRUNDE, de.petanqueturniermanager.helper.StringTools.booleanToString(mitRueckrunde));
	}

}
