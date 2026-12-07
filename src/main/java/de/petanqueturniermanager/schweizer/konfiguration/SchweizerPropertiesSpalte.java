/*
 * Erstellung 12.04.2020 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.konfiguration;

import java.util.ArrayList;
import java.util.List;

import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.konfiguration.TeamAnzeigePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.StringTools;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;
import de.petanqueturniermanager.supermelee.SpielRundeNr;

/**
 * @author Michael Massee
 *
 */
public class SchweizerPropertiesSpalte extends TeamAnzeigePropertiesSpalte implements ISchweizerPropertiesSpalte {

	public static final List<ConfigProperty<?>> KONFIG_PROPERTIES = new ArrayList<>();

	static {
		ADDBaseProp(KONFIG_PROPERTIES);
		addCheckinSortProp(KONFIG_PROPERTIES);
		addPtmOnlineErgebnisPruefenProp(KONFIG_PROPERTIES);
		addPtmOnlineLiveProps(KONFIG_PROPERTIES, true);
		addPtmOnlineSyncBlattProp(KONFIG_PROPERTIES);
		addTeilnehmerListeSortProp(KONFIG_PROPERTIES);
		addMeleeAnmeldungProp(KONFIG_PROPERTIES);
	}

	public static final String KONFIG_PROP_FREISPIEL_PUNKTE_PLUS  = "Freispiel Punkte +";
	public static final String KONFIG_PROP_FREISPIEL_PUNKTE_MINUS = "Freispiel Punkte -";
	/** Freilos-Punkte fließen in die Rangliste ein, daher auch in deren Sync-Signatur (SignaturQuellen). */
	public static final int DEFAULT_FREISPIEL_PUNKTE_PLUS = 13;
	public static final int DEFAULT_FREISPIEL_PUNKTE_MINUS = 7;

	private static final String KONFIG_PROP_KOPF_ZEILE_LINKS = "Kopfzeile Links";
	private static final String KONFIG_PROP_KOPF_ZEILE_MITTE = "Kopfzeile Mitte";
	private static final String KONFIG_PROP_KOPF_ZEILE_RECHTS = "Kopfzeile Rechts";
	public static final String KONFIG_PROP_NAME_SPIELRUNDE = "Spielrunde";

	private static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE = "Spielrunde Hintergrund Gerade";
	private static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE = "Spielrunde Hintergrund Ungerade";
	private static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER = "Spielrunde Header";
	private static final String KONFIG_PROP_SPIELRUNDE_SPIELBAHN = "Spielrunde Spielbahn";

	private static final String KONFIG_PROP_MELDELISTE_FORMATION = "Meldeliste Formation";
	private static final String KONFIG_PROP_MELDELISTE_TEAMNAME = "Meldeliste Teamname";
	private static final String KONFIG_PROP_MELDELISTE_VEREINSNAME = "Meldeliste Vereinsname";
	private static final String KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE = "Spielplan Team Anzeige";
	private static final String KONFIG_PROP_RANKING_MODUS = "Schweizer Ranking Modus";
	public static final String KONFIG_PROP_FREILOS_BUCHHOLZ = "Schweizer Freilos Buchholz";
	public static final String KONFIG_PROP_RANGLISTE_FREILOS_SPALTE = "Rangliste Freilos Spalte";

	static {

		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_LINKS)
				.setDescription("config.desc.header.links"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_MITTE)
				.setDescription("config.desc.header.mitte"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_RECHTS)
				.setDescription("config.desc.header.rechts"));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_NAME_SPIELRUNDE)
				.setDefaultVal(1).setDescription("config.desc.aktuelle.spielrunde")
				.setShortDescription("config.label.aktuelle.spielrunde"));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE)
				.setDefaultVal(DEFAULT_GERADE_BACK_COLOR)
				.setDescription("config.desc.spielrunde.gerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE)
				.setDefaultVal(DEFAULT_UNGERADE_BACK_COLOR)
				.setDescription("config.desc.spielrunde.ungerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER)
				.setDefaultVal(DEFAULT_HEADER_BACK_COLOR).setDescription("config.desc.spielrunde.header"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_SPIELRUNDE_SPIELBAHN)
				.setDefaultVal(SpielrundeSpielbahn.X.name()).setDescription("config.desc.spielbahn")
				.setShortDescription("config.label.spielbahn"))
				.addAuswahl(SpielrundeSpielbahn.X.name(), "Keine Spalte")
				.addAuswahl(SpielrundeSpielbahn.L.name(), "Leere Spalte")
				.addAuswahl(SpielrundeSpielbahn.N.name(), "Durchnummerieren (1-n)")
				.addAuswahl(SpielrundeSpielbahn.R.name(), "Zufällig vergeben"));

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
				.setDefaultVal(TeamAnzeige.NR.name())
				.setDescription("config.desc.schweizer.spielplan.team.anzeige")
				.setShortDescription("config.label.spielplan.team.anzeige"))
				.addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
				.addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
				.addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_RANGLISTE_TEAM_ANZEIGE)
				.setDefaultVal(TeamAnzeige.NAME.name())
				.setDescription("config.desc.schweizer.rangliste.team.anzeige")
				.setShortDescription("config.label.rangliste.team.anzeige"))
				.addAuswahl(TeamAnzeige.NR.name(), "Teamnummer")
				.addAuswahl(TeamAnzeige.SPIELERNAMEN.name(), "Spielernamen")
				.addAuswahl(TeamAnzeige.NAME.name(), "Teamname"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_RANKING_MODUS)
				.setDefaultVal(SchweizerRankingModus.MIT_BUCHHOLZ.name())
				.setDescription("config.desc.schweizer.ranking.modus")
				.setShortDescription("config.label.ranking.modus"))
				.addAuswahl(SchweizerRankingModus.MIT_BUCHHOLZ.name(), I18n.get("dialog.schweizer.ranking.mit.buchholz"))
				.addAuswahl(SchweizerRankingModus.OHNE_BUCHHOLZ.name(),
						I18n.get("dialog.schweizer.ranking.ohne.buchholz")));

		// Default NULL (BPV-Regel), auch für neue Turniere: NULL gleicht den geschenkten Sieg des Freiloses am besten
		// aus, NEUTRAL bevorzugt Freilos-Teams (Simulation, 03_Schweizer.md 5.1).
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_FREILOS_BUCHHOLZ)
				.setDefaultVal(SchweizerFreilosBuchholzModus.NULL.name())
				.setDescription("config.desc.schweizer.freilos.buchholz")
				.setShortDescription("config.label.schweizer.freilos.buchholz"))
				.addAuswahl(SchweizerFreilosBuchholzModus.NULL.name(),
						I18n.get("config.schweizer.freilos.buchholz.null"))
				.addAuswahl(SchweizerFreilosBuchholzModus.NEUTRAL.name(),
						I18n.get("config.schweizer.freilos.buchholz.neutral")));

		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_RANGLISTE_FREILOS_SPALTE)
				.setDefaultVal(false)
				.setDescription("config.desc.schweizer.rangliste.freilos.spalte"));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_FREISPIEL_PUNKTE_PLUS)
				.setDefaultVal(DEFAULT_FREISPIEL_PUNKTE_PLUS).setDescription("config.desc.freispiel.punkte.plus")
				.setShortDescription("config.label.freispiel.punkte.plus"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_FREISPIEL_PUNKTE_MINUS)
				.setDefaultVal(DEFAULT_FREISPIEL_PUNKTE_MINUS).setDescription("config.desc.freispiel.punkte.minus")
				.setShortDescription("config.label.freispiel.punkte.minus"));

		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_ZEITPLAN_AKTIV).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(false).setDescription("config.desc.zeitplan.aktiv"));
		KONFIG_PROPERTIES.add(ConfigProperty.<Integer>from(ConfigPropertyType.INTEGER, KONFIG_PROP_ZEITPLAN_ANZAHL_BAHNEN).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(0).setDescription("config.desc.zeitplan.anzahl.bahnen"));
		KONFIG_PROPERTIES.add(ConfigProperty.<Integer>from(ConfigPropertyType.INTEGER, KONFIG_PROP_ZEITPLAN_ZEITLIMIT_MINUTEN).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(15).setDescription("config.desc.zeitplan.zeitlimit"));
		KONFIG_PROPERTIES.add(ConfigProperty.<Integer>from(ConfigPropertyType.INTEGER, KONFIG_PROP_ZEITPLAN_DURCHGANG_PAUSE_MINUTEN).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(5).setDescription("config.desc.zeitplan.durchgang.pause"));
		KONFIG_PROPERTIES.add(ConfigProperty.<Integer>from(ConfigPropertyType.INTEGER, KONFIG_PROP_ZEITPLAN_RUNDEN_PAUSE_MINUTEN).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(10).setDescription("config.desc.zeitplan.runden.pause"));
		KONFIG_PROPERTIES.add(ConfigProperty.<String>from(ConfigPropertyType.STRING, KONFIG_PROP_ZEITPLAN_TURNIER_STARTZEIT).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal("09:00").setDescription("config.desc.zeitplan.turnier.startzeit").kompaktesTextfeld()
				.validierung(StringTools::isValidUhrzeitHhMm));
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_ZEITPLAN_DURCHGAENGE_GLEICHMAESSIG).inDialog(Dialoggruppe.ZEITPLAN)
				.setDefaultVal(true).setDescription("config.desc.zeitplan.durchgaenge.gleichmaessig"));

		ADDUploadProp(KONFIG_PROPERTIES);
		ADDSpielrundenExportProp(KONFIG_PROPERTIES);
		ADDTeilnehmerlisteExportProp(KONFIG_PROPERTIES);
		ADDAbschlussSheetExportProp(KONFIG_PROPERTIES);

	}

	/**
	 * @param propertiesSpalte
	 * @param erstePropertiesZeile
	 * @param sheet
	 */
	protected SchweizerPropertiesSpalte(ISheet sheet) {
		super(sheet);
	}

	@Override
	protected List<ConfigProperty<?>> getKonfigProperties() {
		return KONFIG_PROPERTIES;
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
	public final void setAktiveSpielRunde(SpielRundeNr spielrunde) {
		writeIntProperty(KONFIG_PROP_NAME_SPIELRUNDE, spielrunde.getNr());
	}

	@Override
	public SpielRundeNr getAktiveSpielRunde() {
		return SpielRundeNr.from(readIntProperty(KONFIG_PROP_NAME_SPIELRUNDE));
	}

	@Override
	public SpielrundeSpielbahn getSpielrundeSpielbahn() {
		return SpielrundeSpielbahn.valueOf(readStringProperty(KONFIG_PROP_SPIELRUNDE_SPIELBAHN));
	}

	@Override
	public void setSpielrundeSpielbahn(SpielrundeSpielbahn option) {
		setStringProperty(KONFIG_PROP_SPIELRUNDE_SPIELBAHN, option.name());
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE);
	}

	@Override
	public SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle() {
		return new SpielrundeHintergrundFarbeGeradeStyle(getSpielRundeHintergrundFarbeGerade());
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeUnGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE);
	}

	@Override
	public SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle() {
		return new SpielrundeHintergrundFarbeUnGeradeStyle(getSpielRundeHintergrundFarbeUnGerade());
	}

	@Override
	public Integer getSpielRundeHeaderFarbe() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER);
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
		// Rohen Property-Wert prüfen (nicht getSpielplanTeamAnzeige(): dessen defensiver Fallback
		// würde nach dem Deaktivieren immer NR liefern und den Reset in Zeile unten verhindern —
		// der gespeicherte Wert bliebe fälschlich auf NAME stehen).
		if (!anzeigen && readRawSpielplanTeamAnzeige() == TeamAnzeige.NAME) {
			setStringProperty(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, TeamAnzeige.NR.name());
		}
		if (!anzeigen && getRanglisteTeamAnzeige() == TeamAnzeige.NAME) {
			setStringProperty(KONFIG_PROP_RANGLISTE_TEAM_ANZEIGE, TeamAnzeige.SPIELERNAMEN.name());
		}
		setStringProperty(KONFIG_PROP_MELDELISTE_TEAMNAME, anzeigen ? "J" : "N");
	}

	@Override
	public void setMeldeListeVereinsnameAnzeigen(boolean anzeigen) {
		setStringProperty(KONFIG_PROP_MELDELISTE_VEREINSNAME, anzeigen ? "J" : "N");
	}

	@Override
	public TeamAnzeige getSpielplanTeamAnzeige() {
		TeamAnzeige anzeige = readRawSpielplanTeamAnzeige();
		// Defensive Absicherung (z.B. bei älteren Dateien mit inkonsistent gesetzten Properties):
		// ohne Meldeliste-Teamname gibt es keine Team-Namen zum Auflösen, siehe setMeldeListeTeamnameAnzeigen.
		if (anzeige == TeamAnzeige.NAME && !isMeldeListeTeamnameAnzeigen()) {
			return TeamAnzeige.NR;
		}
		return anzeige;
	}

	private TeamAnzeige readRawSpielplanTeamAnzeige() {
		return readEnumProperty(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, TeamAnzeige.class, TeamAnzeige.NR);
	}

	@Override
	public void setSpielplanTeamAnzeige(TeamAnzeige anzeige) {
		schreibeTeamAnzeige(KONFIG_PROP_SPIELPLAN_TEAM_ANZEIGE, anzeige);
		// Bisheriges Schweizer-Verhalten: der Spielplan-Getter fällt ohne Teamname-Spalte auf NR
		// zurück, deshalb aktiviert die Wahl von NAME die Spalte.
		if (anzeige == TeamAnzeige.NAME && !isMeldeListeTeamnameAnzeigen()) {
			setMeldeListeTeamnameAnzeigen(true);
		}
	}

	@Override
	public SchweizerRankingModus getRankingModus() {
		return readEnumProperty(KONFIG_PROP_RANKING_MODUS, SchweizerRankingModus.class,
				SchweizerRankingModus.MIT_BUCHHOLZ);
	}

	@Override
	public void setRankingModus(SchweizerRankingModus modus) {
		setStringProperty(KONFIG_PROP_RANKING_MODUS, modus.name());
	}

	@Override
	public SchweizerFreilosBuchholzModus getFreilosBuchholzModus() {
		return readEnumProperty(KONFIG_PROP_FREILOS_BUCHHOLZ, SchweizerFreilosBuchholzModus.class,
				SchweizerFreilosBuchholzModus.NULL);
	}

	@Override
	public void setFreilosBuchholzModus(SchweizerFreilosBuchholzModus modus) {
		setStringProperty(KONFIG_PROP_FREILOS_BUCHHOLZ, modus.name());
	}

	@Override
	public boolean isRanglisteFreilosSpalteAnzeigen() {
		return readBooleanProperty(KONFIG_PROP_RANGLISTE_FREILOS_SPALTE);
	}

	@Override
	public void setRanglisteFreilosSpalteAnzeigen(boolean anzeigen) {
		setStringProperty(KONFIG_PROP_RANGLISTE_FREILOS_SPALTE, StringTools.booleanToString(anzeigen));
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
	public boolean isZeitplanAktiv() {
		return Boolean.TRUE.equals(readBooleanProperty(KONFIG_PROP_ZEITPLAN_AKTIV));
	}

	@Override
	public void setZeitplanAktiv(boolean aktiv) {
		setStringProperty(KONFIG_PROP_ZEITPLAN_AKTIV, StringTools.booleanToString(aktiv));
	}

	@Override
	public int getZeitplanAnzahlBahnen() {
		return readIntProperty(KONFIG_PROP_ZEITPLAN_ANZAHL_BAHNEN);
	}

	@Override
	public void setZeitplanAnzahlBahnen(int bahnen) {
		writeIntProperty(KONFIG_PROP_ZEITPLAN_ANZAHL_BAHNEN, bahnen);
	}

	@Override
	public boolean isDurchgangAufteilungWirksam() {
		return isZeitplanAktiv() && getZeitplanAnzahlBahnen() > 0;
	}

	@Override
	public boolean isDurchgangGleichmaessigAufgeteilt() {
		return Boolean.TRUE.equals(readBooleanProperty(KONFIG_PROP_ZEITPLAN_DURCHGAENGE_GLEICHMAESSIG));
	}

	@Override
	public void setDurchgangGleichmaessigAufteilen(boolean gleichmaessig) {
		setStringProperty(KONFIG_PROP_ZEITPLAN_DURCHGAENGE_GLEICHMAESSIG, StringTools.booleanToString(gleichmaessig));
	}

	@Override
	public int getZeitplanZeitlimitMinuten() {
		return readIntProperty(KONFIG_PROP_ZEITPLAN_ZEITLIMIT_MINUTEN);
	}

	@Override
	public void setZeitplanZeitlimitMinuten(int minuten) {
		writeIntProperty(KONFIG_PROP_ZEITPLAN_ZEITLIMIT_MINUTEN, minuten);
	}

	@Override
	public int getZeitplanDurchgangPauseMinuten() {
		return readIntProperty(KONFIG_PROP_ZEITPLAN_DURCHGANG_PAUSE_MINUTEN);
	}

	@Override
	public void setZeitplanDurchgangPauseMinuten(int minuten) {
		writeIntProperty(KONFIG_PROP_ZEITPLAN_DURCHGANG_PAUSE_MINUTEN, minuten);
	}

	@Override
	public int getZeitplanRundenPauseMinuten() {
		return readIntProperty(KONFIG_PROP_ZEITPLAN_RUNDEN_PAUSE_MINUTEN);
	}

	@Override
	public void setZeitplanRundenPauseMinuten(int minuten) {
		writeIntProperty(KONFIG_PROP_ZEITPLAN_RUNDEN_PAUSE_MINUTEN, minuten);
	}

	@Override
	public String getZeitplanTurnierStartzeit() {
		return readStringProperty(KONFIG_PROP_ZEITPLAN_TURNIER_STARTZEIT);
	}

	@Override
	public void setZeitplanTurnierStartzeit(String hhMm) {
		setStringProperty(KONFIG_PROP_ZEITPLAN_TURNIER_STARTZEIT, hhMm);
	}

}
