/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training.konfiguration;

import java.util.ArrayList;
import java.util.List;

import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;

/**
 * Properties des Trainings. Die Schlüssel der Auslosung entsprechen denen der Supermêlée-Spielrunde; die Bahnspalte
 * ist anders als dort standardmäßig durchnummeriert.
 */
public class TrainingPropertiesSpalte extends BasePropertiesSpalte implements ITrainingPropertiesSpalte {

	public static final List<ConfigProperty<?>> KONFIG_PROPERTIES = new ArrayList<>();

	static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE = "Spielrunde Hintergrund Gerade";
	static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE = "Spielrunde Hintergrund Ungerade";
	static final String KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER = "Spielrunde Header";
	static final String KONFIG_PROP_SPIELRUNDE_SPIELBAHN = "Spielrunde Spielbahn";
	static final String KONFIG_PROP_ANZAHL_SPIELE = "Training Anzahl Spiele";
	static final int DEFAULT_ANZAHL_SPIELE = 2;

	private static final String KONFIG_PROP_KOPF_ZEILE_LINKS = "Kopfzeile Links";
	private static final String KONFIG_PROP_KOPF_ZEILE_MITTE = "Kopfzeile Mitte";
	private static final String KONFIG_PROP_KOPF_ZEILE_RECHTS = "Kopfzeile Rechts";

	static {
		ADDBasePropOhneTurnierListen(KONFIG_PROPERTIES);

		AuswahlConfigProperty anzahlSpiele = (AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_ANZAHL_SPIELE)
				.setDefaultVal(String.valueOf(DEFAULT_ANZAHL_SPIELE)).setDescription("config.desc.training.anzahl.spiele")
				.setShortDescription("config.label.training.anzahl.spiele");
		anzahlSpiele.addAuswahl("1", I18n.get("config.auswahl.training.ein.spiel"));
		anzahlSpiele.addAuswahl("2", I18n.get("config.auswahl.training.zwei.spiele"));
		anzahlSpiele.addAuswahl("3", I18n.get("config.auswahl.training.drei.spiele"));
		KONFIG_PROPERTIES.add(anzahlSpiele);

		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_LINKS)
				.setDescription("config.desc.header.links"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_MITTE)
				.setDescription("config.desc.header.mitte"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_KOPF_ZEILE_RECHTS)
				.setDescription("config.desc.header.rechts"));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE)
				.setDefaultVal(DEFAULT_GERADE_BACK_COLOR).setDescription("config.desc.spielrunde.gerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE)
				.setDefaultVal(DEFAULT_UNGERADE_BACK_COLOR).setDescription("config.desc.spielrunde.ungerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER)
				.setDefaultVal(DEFAULT_HEADER_BACK_COLOR).setDescription("config.desc.spielrunde.header"));

		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_SPIELRUNDE_SPIELBAHN)
				.setDefaultVal(SpielrundeSpielbahn.N.name()).setDescription("config.desc.spielbahn")
				.setShortDescription("config.label.spielbahn"))
				.addAuswahl(SpielrundeSpielbahn.X.name(), I18n.get("config.auswahl.spielbahn.x"))
				.addAuswahl(SpielrundeSpielbahn.L.name(), I18n.get("config.auswahl.spielbahn.l"))
				.addAuswahl(SpielrundeSpielbahn.N.name(), I18n.get("config.auswahl.spielbahn.n"))
				.addAuswahl(SpielrundeSpielbahn.R.name(), I18n.get("config.auswahl.spielbahn.r"))
				.inDialog(Dialoggruppe.BAHNEN));
		addBahnVorratProps(KONFIG_PROPERTIES);
		addAnwurfAuslosenProp(KONFIG_PROPERTIES);
	}

	public TrainingPropertiesSpalte(ISheet sheet) {
		super(sheet);
	}

	@Override
	protected List<ConfigProperty<?>> getKonfigProperties() {
		return KONFIG_PROPERTIES;
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_GERADE);
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeUnGerade() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_UNGERADE);
	}

	@Override
	public Integer getSpielRundeHeaderFarbe() {
		return readCellBackColorProperty(KONFIG_PROP_SPIELRUNDE_COLOR_BACK_HEADER);
	}

	@Override
	public SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle() {
		return new SpielrundeHintergrundFarbeGeradeStyle(getSpielRundeHintergrundFarbeGerade());
	}

	@Override
	public SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle() {
		return new SpielrundeHintergrundFarbeUnGeradeStyle(getSpielRundeHintergrundFarbeUnGerade());
	}

	@Override
	public SpielrundeSpielbahn getSpielrundeSpielbahn() {
		return readEnumProperty(KONFIG_PROP_SPIELRUNDE_SPIELBAHN, SpielrundeSpielbahn.class, SpielrundeSpielbahn.N);
	}

	@Override
	public int getAnzahlSpiele() {
		String wert = readStringProperty(KONFIG_PROP_ANZAHL_SPIELE);
		try {
			return Math.clamp(Integer.parseInt(wert.strip()), 1, TrainingsAuslosung.MAX_SPIELE);
		} catch (NumberFormatException e) {
			return DEFAULT_ANZAHL_SPIELE;
		}
	}

	public void setAnzahlSpiele(int anzahl) {
		setStringProperty(KONFIG_PROP_ANZAHL_SPIELE, String.valueOf(anzahl));
	}

	@Override
	public String getKopfZeileLinks() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_LINKS);
	}

	@Override
	public String getKopfZeileMitte() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_MITTE);
	}

	@Override
	public String getKopfZeileRechts() {
		return readStringProperty(KONFIG_PROP_KOPF_ZEILE_RECHTS);
	}
}
