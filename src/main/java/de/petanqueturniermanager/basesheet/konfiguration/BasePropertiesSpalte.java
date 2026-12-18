/*
 * Erstellung 10.11.2019 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.konfiguration;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.List;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.table.TableBorder2;

import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.StringTools;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.algorithmen.common.BahnSperrliste;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;
import de.petanqueturniermanager.konfigdialog.HeaderFooterConfigProperty;
import de.petanqueturniermanager.konfigdialog.SpielrundeFooterConfigProperty;
import de.petanqueturniermanager.konfigdialog.SheetAuswahlConfigProperty;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.ErgebnisFreigabe;
import de.petanqueturniermanager.spielerdb.MeinVereinVorgaben;

/**
 * @author Michael Massee
 *
 */
public abstract class BasePropertiesSpalte implements IPropertiesSpalte {

	public static final int PROP_CELL_MARGIN = 150;
	public static final int HEADER_HEIGHT = 800;
	public static final TableBorder2 HEADER_BORDER = BorderFactory.from().allThin().boldLn().forBottom().toBorder();
	public static final String HEADER_BACK_COLOR = "#dedbd3";
	public static final Integer DEFAULT_GERADE_BACK_COLOR = Integer.valueOf("e1e9f7", 16);
	public static final Integer DEFAULT_UNGERADE_BACK_COLOR = Integer.valueOf("c0d6f7", 16);
	public static final Integer DEFAULT_HEADER_BACK_COLOR = Integer.valueOf("e6ebf4", 16);

	public static final String KONFIG_PROP_NAME_TURNIERSYSTEM = "Turniersystem";
	public static final String KONFIG_PROP_ERSTELLT_MIT_VERSION = "Erstellt mit Version";
	public static final String KONFIG_PROP_NAME_TURNIER_MODUS = "TurnierModus";

	public static final String KONFIG_PROP_MELDELISTE_COLOR_BACK_GERADE = "Meldeliste Hintergrund Gerade";
	public static final String KONFIG_PROP_MELDELISTE_COLOR_BACK_UNGERADE = "Meldeliste Hintergrund Ungerade";
	public static final String KONFIG_PROP_MELDELISTE_COLOR_BACK_HEADER = "Meldeliste Header";

	public static final String KONFIG_PROP_RANGLISTE_COLOR_BACK_GERADE = "Rangliste Hintergrund Gerade";
	public static final String KONFIG_PROP_RANGLISTE_COLOR_BACK_UNGERADE = "Rangliste Hintergrund Ungerade";
	public static final String KONFIG_PROP_RANGLISTE_COLOR_BACK_HEADER = "Rangliste Header";

	public static final String KONFIG_PROP_FUSSZEILE_LINKS = "Fußzeile links";
	public static final String KONFIG_PROP_FUSSZEILE_MITTE = "Fußzeile mitte";

	public static final String KONFIG_PROP_SPIELRUNDE_FOOTER = "Spielrunde Footer";

	public static final String KONFIG_PROP_TURNIERLOGO_URL = "Turnierlogo Url";
	public static final String KONFIG_PROP_EDITIERBARE_FELDER_HERVORHEBEN = EditierbaresZelleFormatHelper.PROPERTY_KEY;

	public static final String KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE = "Teilnehmerliste Anzahl je Spalte";
	private static final int DEFAULT_ANZ_TEILNEHMER_IN_SPALTE = 40;

	public static final String KONFIG_PROP_CHECKIN_LISTE_SORT_MODUS = "Checkin-Liste Sortierung";

	public static final String KONFIG_PROP_TEILNEHMER_LISTE_SORT_MODUS = "Teilnehmerliste Sortierung";

	public static final String KONFIG_PROP_MELDELISTE_SORT_MODUS = "Meldeliste Sortierung";

	public static final String KONFIG_PROP_MELEE_ANMELDUNG = "Melee Anmeldung";
	public static final String KONFIG_PROP_MELEE_ANMELDUNG_MODUS = "Melee Anmeldung Modus";

	// PTM-Online
	/**
	 * Älterer Schalter, ersetzt durch {@link #KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE} (E-52). Nur noch gelesen, um
	 * bestehende Dokumente zu übernehmen ({@link ErgebnisFreigabe#migriereAltenSchalter}).
	 */
	public static final String KONFIG_PROP_PTMONLINE_ERGEBNISSE_PRUEFEN = "PTM-Online Ergebnismeldungen durch Turnierleitung prüfen";
	/** Wann ein von Spielern gemeldetes Ergebnis gilt ({@link ErgebnisFreigabe}, E-52). */
	public static final String KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE = "PTM-Online Gemeldete Ergebnisse gelten";
	public static final String KONFIG_PROP_PTMONLINE_LIVE_ANSICHT = "PTM-Online Live-Ansicht";
	public static final String KONFIG_PROP_PTMONLINE_ERGEBNISMELDUNG = "PTM-Online Ergebnismeldung durch Spieler";
	/** Info-Blatt „PTMOnline Sync“ anzeigen (Default {@code false}); rein informativ, für den Betrieb nicht nötig. */
	public static final String KONFIG_PROP_PTMONLINE_SYNC_BLATT = "PTM-Online Sync-Blatt anzeigen";
	/**
	 * Merker (in keinem Dialog): Die PTM-Online-Schalter wurden beim ersten Verbinden schon abgefragt. Gilt für das
	 * ganze Dokument, auch für weitere Supermêlée-Spieltage.
	 */
	public static final String KONFIG_PROP_PTMONLINE_ERSTEINSTELLUNGEN_ABGEFRAGT = "PTM-Online Ersteinstellungen abgefragt";

	// Export
	/** Anwurf je Teambegegnung beim Erzeugen einer Spielrunde auswürfeln (Default {@code false}). */
	public static final String KONFIG_PROP_ANWURF_AUSLOSEN = "Anwurf auslosen";

	public static final String KONFIG_PROP_MELDELISTE_EXPORTIEREN = "Meldeliste exportieren";
	public static final String KONFIG_PROP_SPIELRUNDEN_EXPORTIEREN = "Spielrunden exportieren";
	public static final String KONFIG_PROP_TEILNEHMERLISTE_EXPORTIEREN = "Teilnehmerliste exportieren";
	public static final String KONFIG_PROP_ABSCHLUSS_SHEET_EXPORTIEREN = "Abschluss-Sheet exportieren";
	public static final String KONFIG_PROP_ABSCHLUSS_SHEET_NAME = "Abschluss-Sheet Name";

	// Tab-Farben (Document Properties Schlüssel)
	public static final String KONFIG_PROP_TAB_COLOR_MELDELISTE      = "Tab-Farbe Meldeliste";
	public static final String KONFIG_PROP_TAB_COLOR_TEILNEHMER      = "Tab-Farbe Teilnehmer";
	public static final String KONFIG_PROP_TAB_COLOR_SPIELRUNDE      = "Tab-Farbe Spielrunde";
	public static final String KONFIG_PROP_TAB_COLOR_RANGLISTE       = "Tab-Farbe Rangliste";
	public static final String KONFIG_PROP_TAB_COLOR_DIREKTVERGLEICH = "Tab-Farbe Direktvergleich";

	// Strong-Ref: BasePropertiesSpalte ist ein operationaler Helper, der nicht über die ISheet-Lebensdauer hinaus existiert.
	protected final ISheet iSheet;
	private final DocumentPropertiesHelper docPropHelper;

	protected static void ADDBaseProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		ADDBaseProp(KONFIG_PROPERTIES, true);
	}

	protected static void ADDBaseProp(List<ConfigProperty<?>> KONFIG_PROPERTIES, boolean mitRangliste) {
		addBaseProps(KONFIG_PROPERTIES, mitRangliste, true);
	}

	/**
	 * Grund-Einstellungen für das Training: ohne Ranglisten-Farben und ohne „Teilnehmer je Spalte“ und
	 * „Meldeliste sortieren“ – das Training hat weder Meldeliste noch die mehrspaltige Teilnehmerliste der Turniere.
	 */
	protected static void ADDBasePropOhneTurnierListen(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		addBaseProps(KONFIG_PROPERTIES, false, false);
	}

	private static void addBaseProps(List<ConfigProperty<?>> KONFIG_PROPERTIES, boolean mitRangliste,
			boolean mitTurnierListen) {

		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_FUSSZEILE_LINKS)
				.setDescription("config.desc.footer.links"));
		KONFIG_PROPERTIES.add(HeaderFooterConfigProperty.from(KONFIG_PROP_FUSSZEILE_MITTE)
				.setDescription("config.desc.footer.mitte"));

		KONFIG_PROPERTIES.add(SpielrundeFooterConfigProperty.from(KONFIG_PROP_SPIELRUNDE_FOOTER)
				.setDescription("config.desc.spielrunde.footer"));

		// Hinweis: KONFIG_PROP_TURNIERLOGO_URL wird nicht mehr als Sidebar/Konfig-Sheet-Property
		// gepflegt. Der Wert wird nun direkt im Dialog „Turnier Startseite" als
		// Document-Custom-Property gesetzt und bei Bedarf über getTurnierlogoUrl() gelesen.

		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_EDITIERBARE_FELDER_HERVORHEBEN)
				.setDefaultVal(true)
				.setDescription("config.desc.editierbare.felder.hervorheben")
				.mitNachSpeichernAktion(ws -> {
					var calc = Lo.qi(com.sun.star.sheet.XCalculatable.class, ws.getWorkingSpreadsheetDocument());
					if (calc != null) {
						calc.calculateAll();
					}
				}));

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_MELDELISTE_COLOR_BACK_GERADE)
				.setDefaultVal(DEFAULT_GERADE_BACK_COLOR)
				.setDescription("config.desc.meldeliste.gerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_MELDELISTE_COLOR_BACK_UNGERADE)
				.setDefaultVal(DEFAULT_UNGERADE_BACK_COLOR)
				.setDescription("config.desc.meldeliste.ungerade"));
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_MELDELISTE_COLOR_BACK_HEADER)
				.setDefaultVal(DEFAULT_HEADER_BACK_COLOR)
				.setDescription("config.desc.meldeliste.header"));

		if (mitRangliste) {
			KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_RANGLISTE_COLOR_BACK_GERADE)
					.setDefaultVal(DEFAULT_GERADE_BACK_COLOR).setDescription("config.desc.rangliste.gerade"));
			KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_RANGLISTE_COLOR_BACK_UNGERADE)
					.setDefaultVal(DEFAULT_UNGERADE_BACK_COLOR)
					.setDescription("config.desc.rangliste.ungerade"));
			KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_RANGLISTE_COLOR_BACK_HEADER)
					.setDefaultVal(DEFAULT_HEADER_BACK_COLOR)
					.setDescription("config.desc.rangliste.header"));
		}

		if (mitTurnierListen) {
			addTurnierListenProps(KONFIG_PROPERTIES);
		}

		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_MELDELISTE)
				.setDefaultVal(SheetTabFarben.MELDELISTE)
				.setDescription("config.desc.tab.farbe.meldeliste").tabFarbe());
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_TEILNEHMER)
				.setDefaultVal(SheetTabFarben.TEILNEHMER)
				.setDescription("config.desc.tab.farbe.teilnehmer").tabFarbe());
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_SPIELRUNDE)
				.setDefaultVal(SheetTabFarben.SPIELRUNDE)
				.setDescription("config.desc.tab.farbe.spielrunde").tabFarbe());
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_RANGLISTE)
				.setDefaultVal(SheetTabFarben.RANGLISTE)
				.setDescription("config.desc.tab.farbe.rangliste").tabFarbe());
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.COLOR, KONFIG_PROP_TAB_COLOR_DIREKTVERGLEICH)
				.setDefaultVal(SheetTabFarben.DIREKTVERGLEICH)
				.setDescription("config.desc.tab.farbe.direktvergleich").tabFarbe());
	}

	private static void addTurnierListenProps(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.from(ConfigPropertyType.INTEGER, KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE)
				.setDefaultVal(DEFAULT_ANZ_TEILNEHMER_IN_SPALTE)
				.setDescription("config.desc.teilnehmer.anzahl.spalte")
				.setShortDescription("config.label.teilnehmer.anzahl.spalte"));

		// Jedes Turniersystem hat eine Meldeliste (anders als Checkin-/Teilnehmerliste), daher Teil von
		// ADDBaseProp; nur das Training lässt sie weg. Default NUMMER. Achtung: vor
		// Einführung dieser Option endete updateMeldungenNr() für alle Systeme außer Liga
		// unbedingt mit einer Sortierung nach Name – der Default NUMMER ist somit eine bewusste
		// Verhaltensänderung, kein unverändertes Altverhalten.
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty
				.from(KONFIG_PROP_MELDELISTE_SORT_MODUS)
				.setDefaultVal(TeilnehmerListeSortModus.NUMMER.getKey())
				.setDescription("config.desc.meldeliste.sort.modus")
				.setShortDescription("config.label.meldeliste.sort.modus"))
				.addAuswahl(TeilnehmerListeSortModus.NUMMER.getKey(), I18n.get("config.teilnehmer.sort.nummer"))
				.addAuswahl(TeilnehmerListeSortModus.NAME.getKey(), I18n.get("config.teilnehmer.sort.name"))
				.addAuswahl(TeilnehmerListeSortModus.TEAMNAME.getKey(), I18n.get("config.teilnehmer.sort.teamname")));
	}

	/**
	 * Fügt die Auswahl-Property für die Checkin-Listen-Sortierung hinzu
	 * (Default {@link TeilnehmerListeSortModus#NAME}).
	 * <p>
	 * Bewusst NICHT Teil von {@link #ADDBaseProp(List)}, da das Liga-System keine Checkin-Liste besitzt.
	 * Jedes Nicht-Liga-System ruft diese Methode in seinem statischen Initialisierer auf.
	 * <p>
	 * Verwendet dieselbe Modi-Enum und dieselben Option-Labels wie die Teilnehmerliste
	 * ({@link TeilnehmerListeSortModus}), bleibt aber eine eigenständige Property.
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addCheckinSortProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty.from(KONFIG_PROP_CHECKIN_LISTE_SORT_MODUS)
				.setDefaultVal(TeilnehmerListeSortModus.NAME.getKey())
				.setDescription("config.desc.checkin.sort.modus")
				.setShortDescription("config.label.checkin.sort.modus"))
				.addAuswahl(TeilnehmerListeSortModus.NUMMER.getKey(), I18n.get("config.teilnehmer.sort.nummer"))
				.addAuswahl(TeilnehmerListeSortModus.NAME.getKey(), I18n.get("config.teilnehmer.sort.name"))
				.addAuswahl(TeilnehmerListeSortModus.TEAMNAME.getKey(), I18n.get("config.teilnehmer.sort.teamname")));
	}

	/**
	 * Fügt den Ein/Aus-Schalter der Mêlée-Anmeldung ({@link #KONFIG_PROP_MELEE_ANMELDUNG}) und die
	 * Art der Team-Bildung ({@link #KONFIG_PROP_MELEE_ANMELDUNG_MODUS}, Default
	 * {@link MeleeAnmeldungModus#EINFACH}) hinzu. Bei {@link MeleeAnmeldungModus#EINFACH} ergibt sich
	 * die Team-Größe aus der Meldeliste-Formation, die „ohne Freilos"-Modi bilden gemischte
	 * Doubletten und Triplettes und setzen eine Triplette-Meldeliste voraus.
	 * <p>
	 * Beide Properties sind im Options-Dialog immer <b>sichtbar</b>, werden aber <b>ausgegraut</b>
	 * dargestellt, wenn die im Turnier eingestellte Formation keine Mêlée-Anmeldung zulässt (siehe
	 * {@link MeleeAnmeldungKonfiguration#istMoeglich(de.petanqueturniermanager.comp.WorkingSpreadsheet)}).
	 * <p>
	 * Aufzurufen von jedem Turniersystem mit konfigurierbarer Meldeliste-Formation
	 * (Schweizer, JGJ, KO, Kaskade, Poule, Formule&nbsp;X).
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addMeleeAnmeldungProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_MELEE_ANMELDUNG)
				.setDefaultVal(false)
				.setDescription("config.desc.melee.anmeldung")
				.setShortDescription("config.label.melee.anmeldung")
				.aktivWenn(MeleeAnmeldungKonfiguration::istMoeglich));
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty
				.from(KONFIG_PROP_MELEE_ANMELDUNG_MODUS)
				.setDefaultVal(MeleeAnmeldungModus.EINFACH.getKey())
				.setDescription("config.desc.melee.anmeldung.modus")
				.setShortDescription("config.label.melee.anmeldung.modus")
				.aktivWenn(MeleeAnmeldungKonfiguration::istMoeglich)
				.mitNachSpeichernAktion(MeleeAnmeldungKonfiguration::statusZeilenAktualisieren))
				.addAuswahl(MeleeAnmeldungModus.EINFACH.getKey(), MeleeAnmeldungModus.EINFACH.getBezeichnung())
				.addAuswahl(MeleeAnmeldungModus.DOUBLETTE_OHNE_FREILOS.getKey(),
						MeleeAnmeldungModus.DOUBLETTE_OHNE_FREILOS.getBezeichnung())
				.addAuswahl(MeleeAnmeldungModus.TRIPLETTE_OHNE_FREILOS.getKey(),
						MeleeAnmeldungModus.TRIPLETTE_OHNE_FREILOS.getBezeichnung()));
	}

	/**
	 * Fügt die Auswahl {@link #KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE} hinzu (Default {@link ErgebnisFreigabe#SOFORT}):
	 * „sofort“ und „nach Freigabe durch den Gegner“ trägt PTM die Meldung direkt in die Spielrunde ein, sofern die Partie
	 * dort noch kein Ergebnis hat (steht dort schon ein anderes, kommt sie in die Konfliktliste); „nach Prüfung durch die
	 * Turnierleitung“ landet jede Meldung in der Konfliktliste. Aktiv nur mit Live-Ansicht und Ergebnismeldung.
	 * <p>
	 * Aufzurufen von jedem System, in dessen Spielrunden PTM-Online-Meldungen eingetragen werden können (nicht Liga,
	 * nicht Trip-Tête).
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addPtmOnlineErgebnisPruefenProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		AuswahlConfigProperty freigabe = (AuswahlConfigProperty) AuswahlConfigProperty
				.from(KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE).setDefaultVal(ErgebnisFreigabe.STANDARD.getKey())
				.setDescription("config.desc.ptmonline.ergebnis.freigabe")
				.setShortDescription("config.label.ptmonline.ergebnis.freigabe")
				.aktivWenn(BasePropertiesSpalte::ergebnismeldungAktiv)
				.inDialog(Dialoggruppe.PTM_ONLINE);
		for (ErgebnisFreigabe modus : ErgebnisFreigabe.values()) {
			freigabe.addAuswahl(modus.getKey(), modus.getBezeichnung());
		}
		KONFIG_PROPERTIES.add(freigabe);
	}

	/** Die Freigabe ist nur mit Live-Ansicht und Ergebnismeldung durch Spieler wählbar (wie online, E-27). */
	private static boolean ergebnismeldungAktiv(WorkingSpreadsheet ws) {
		return DocumentPropertiesHelper.nurLesend(() -> {
			DocumentPropertiesHelper properties = new DocumentPropertiesHelper(ws);
			return properties.getBooleanProperty(KONFIG_PROP_PTMONLINE_LIVE_ANSICHT, true)
					&& properties.getBooleanProperty(KONFIG_PROP_PTMONLINE_ERGEBNISMELDUNG, true);
		});
	}

	/**
	 * Fügt die Schalter für Live-Ansicht und Ergebnismeldung durch Spieler in PTM-Online hinzu (Default jeweils
	 * {@code true}). Ein Turnier wird entweder in PTM-Online oder im Dokument geführt: Das verbundene Dokument ist Master
	 * und überträgt beide mit den Spieleinstellungen.
	 *
	 * @param KONFIG_PROPERTIES  Property-Liste des jeweiligen Systems
	 * @param mitErgebnismeldung {@code false} bei Systemen ohne Spielermeldung (Trip-Tête)
	 */
	protected static void addPtmOnlineLiveProps(List<ConfigProperty<?>> KONFIG_PROPERTIES, boolean mitErgebnismeldung) {
		KONFIG_PROPERTIES.add(ptmOnlineSchalter(KONFIG_PROP_PTMONLINE_LIVE_ANSICHT,
				"config.desc.ptmonline.live.ansicht", "config.label.ptmonline.live.ansicht"));
		if (mitErgebnismeldung) {
			KONFIG_PROPERTIES.add(ptmOnlineSchalter(KONFIG_PROP_PTMONLINE_ERGEBNISMELDUNG,
					"config.desc.ptmonline.ergebnismeldung", "config.label.ptmonline.ergebnismeldung"));
		}
	}

	/**
	 * Fügt den Schalter {@link #KONFIG_PROP_PTMONLINE_SYNC_BLATT} hinzu (Default {@code false}). Das Info-Blatt
	 * „PTMOnline Sync“ zeigt nur die Verbindungsdaten an; der Zustand steht in den Dokument-Properties.
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addPtmOnlineSyncBlattProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_PTMONLINE_SYNC_BLATT)
				.setDefaultVal(false)
				.setDescription("config.desc.ptmonline.sync.blatt")
				.setShortDescription("config.label.ptmonline.sync.blatt")
				.inDialog(Dialoggruppe.PTM_ONLINE));
	}

	/**
	 * Fügt den Schalter {@link #KONFIG_PROP_ANWURF_AUSLOSEN} hinzu (Default {@code false}). Aufzurufen von jedem
	 * System, dessen Spielrunden eine Anwurf-Spalte haben.
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addAnwurfAuslosenProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_ANWURF_AUSLOSEN)
				.setDefaultVal(false)
				.setDescription("config.desc.anwurf.auslosen")
				.setShortDescription("config.label.anwurf.auslosen"));
	}

	@Override
	public boolean isAnwurfAuslosen() {
		return Boolean.TRUE.equals(readBooleanProperty(KONFIG_PROP_ANWURF_AUSLOSEN));
	}

	@Override
	public void setAnwurfAuslosen(boolean auslosen) {
		setStringProperty(KONFIG_PROP_ANWURF_AUSLOSEN, StringTools.booleanToString(auslosen));
	}

	/** Feldbreite in Pixel für die Sperrliste, Platz für z.&nbsp;B. „4, 11, 20-22, 30-35“. */
	private static final int BREITE_FELD_GESPERRTE_BAHNEN = 180;

	/**
	 * Fügt den Bahnvorrat hinzu: {@link IBahnVorratKonfiguration#KONFIG_PROP_ANZAHL_BAHNEN} (Default 0 = kein Vorrat)
	 * und {@link IBahnVorratKonfiguration#KONFIG_PROP_GESPERRTE_BAHNEN}. Beide erscheinen im Bahnen-Dialog. Aufzurufen
	 * von jedem System, dessen Bahnvergabe den Vorrat nutzt; die Klasse implementiert dann
	 * {@link IBahnVorratKonfiguration}.
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addBahnVorratProps(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Integer>from(ConfigPropertyType.INTEGER,
				IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN)
				.setDefaultVal(0)
				.setDescription("config.desc.bahnen.anzahl")
				.setShortDescription("config.label.bahnen.anzahl")
				.inDialog(Dialoggruppe.BAHNEN));
		KONFIG_PROPERTIES.add(ConfigProperty.<String>from(ConfigPropertyType.STRING,
				IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN)
				.setDefaultVal("")
				.setDescription("config.desc.bahnen.gesperrt")
				.setShortDescription("config.label.bahnen.gesperrt")
				.kompaktesTextfeld(BREITE_FELD_GESPERRTE_BAHNEN)
				.validierung(BahnSperrliste::istGueltig)
				.inDialog(Dialoggruppe.BAHNEN));
	}

	/** @return Anzahl vorhandener Bahnen, 0 = kein Bahnvorrat; negative Werte zählen als 0 */
	public int getAnzahlBahnen() {
		uebernehmeBahnenVonMeinVereinFallsNeu();
		return Math.max(0, readIntProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN));
	}

	public void setAnzahlBahnen(int anzahl) {
		writeIntProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN, anzahl);
	}

	/** @return gesperrte Bahnen in Bereichssyntax */
	public String getGesperrteBahnen() {
		uebernehmeBahnenVonMeinVereinFallsNeu();
		return readStringProperty(IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN);
	}

	public void setGesperrteBahnen(String sperrliste) {
		setStringProperty(IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN, sperrliste);
	}

	/**
	 * Hat das Dokument noch keinen Bahnvorrat, übernimmt es die Bahnen des Platzes von „Mein Verein“ als
	 * Vorbelegung. Ein vorhandener Bahnvorrat wird nie überschrieben; ohne Vorgabe gilt der Konfig-Default.
	 */
	private void uebernehmeBahnenVonMeinVereinFallsNeu() {
		if (docPropHelper.hatProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN)) {
			return;
		}
		MeinVereinVorgaben.bahnen(GlobalProperties.get().getMeinVerein()).ifPresent(bahnen -> {
			docPropHelper.initStringPropertyIfAbsent(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN,
					String.valueOf(bahnen.anzahl()));
			docPropHelper.initStringPropertyIfAbsent(IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN,
					bahnen.gesperrte());
		});
	}

	private static ConfigProperty<Boolean> ptmOnlineSchalter(String name, String descKey, String labelKey) {
		return ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, name)
				.setDefaultVal(true)
				.setDescription(descKey)
				.setShortDescription(labelKey)
				.inDialog(Dialoggruppe.PTM_ONLINE);
	}

	/**
	 * Fügt die Auswahl-Property für die Teilnehmerlisten-Sortierung hinzu
	 * (Default {@link TeilnehmerListeSortModus#NAME}).
	 * <p>
	 * Bewusst NICHT Teil von {@link #ADDBaseProp(List)}, da das Liga-System keine Teilnehmerliste besitzt.
	 * Jedes System mit Teilnehmerliste ruft diese Methode in seinem statischen Initialisierer auf.
	 *
	 * @param KONFIG_PROPERTIES Property-Liste des jeweiligen Systems
	 */
	protected static void addTeilnehmerListeSortProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(((AuswahlConfigProperty) AuswahlConfigProperty
				.from(KONFIG_PROP_TEILNEHMER_LISTE_SORT_MODUS)
				.setDefaultVal(TeilnehmerListeSortModus.NAME.getKey())
				.setDescription("config.desc.teilnehmer.sort.modus")
				.setShortDescription("config.label.teilnehmer.sort.modus"))
				.addAuswahl(TeilnehmerListeSortModus.NUMMER.getKey(), I18n.get("config.teilnehmer.sort.nummer"))
				.addAuswahl(TeilnehmerListeSortModus.NAME.getKey(), I18n.get("config.teilnehmer.sort.name"))
				.addAuswahl(TeilnehmerListeSortModus.TEAMNAME.getKey(), I18n.get("config.teilnehmer.sort.teamname")));
	}

	/**
	 * Fügt die Export-Property „Meldeliste exportieren" hinzu, markiert mit
	 * {@link Dialoggruppe#EXPORT_UPLOAD}.
	 * Aufzurufen von jedem System mit FTP/SFTP-Export (Server-Auswahl selbst erfolgt zentral
	 * über {@link de.petanqueturniermanager.comp.GlobalProperties#getFtpServerEintraege()}).
	 */
	protected static void ADDUploadProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_MELDELISTE_EXPORTIEREN)
				.setDefaultVal(false).setDescription("config.desc.meldeliste.exportieren").inDialog(Dialoggruppe.EXPORT_UPLOAD));
	}

	/**
	 * Fügt die Export-Property „Spielrunden exportieren" hinzu, markiert mit
	 * {@link Dialoggruppe#EXPORT_UPLOAD}.
	 * Aufzurufen von jedem System, dessen Export standardmäßig keine Spielrunden-/Paarungs-Sheets
	 * enthält (Schweizer, FormuleX, Poule, Supermelee).
	 */
	protected static void ADDSpielrundenExportProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_SPIELRUNDEN_EXPORTIEREN)
				.setDefaultVal(false).setDescription("config.desc.spielrunden.exportieren").inDialog(Dialoggruppe.EXPORT_UPLOAD));
	}

	/**
	 * Fügt die Export-Property „Teilnehmerliste exportieren" hinzu, markiert mit
	 * {@link Dialoggruppe#EXPORT_UPLOAD}.
	 * Aufzurufen von jedem System mit eigenständigem Teilnehmerliste-Sheet
	 * (Schweizer/Maastrichter, FormuleX, JGJ, Kaskade, Ko, Poule, Trip-Tête).
	 */
	protected static void ADDTeilnehmerlisteExportProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_TEILNEHMERLISTE_EXPORTIEREN)
				.setDefaultVal(false).setDescription("config.desc.teilnehmerliste.exportieren").inDialog(Dialoggruppe.EXPORT_UPLOAD));
	}

	/**
	 * Fügt die Export-Properties „Abschluss-Sheet exportieren" (Boolean) und
	 * „Abschluss-Sheet Name" (Freitext) hinzu, beide markiert mit
	 * {@link Dialoggruppe#EXPORT_UPLOAD}. Damit kann ein
	 * beliebiges, vom Nutzer frei gestaltetes Tabellenblatt (inkl. eingebetteter Bilder/Shapes) als
	 * letzter Abschnitt in den Export übernommen werden. Aufzurufen von jedem System mit Export.
	 */
	protected static void ADDAbschlussSheetExportProp(List<ConfigProperty<?>> KONFIG_PROPERTIES) {
		KONFIG_PROPERTIES.add(ConfigProperty.<Boolean>from(ConfigPropertyType.BOOLEAN, KONFIG_PROP_ABSCHLUSS_SHEET_EXPORTIEREN)
				.setDefaultVal(false).setDescription("config.desc.abschluss.sheet.exportieren").inDialog(Dialoggruppe.EXPORT_UPLOAD));
		KONFIG_PROPERTIES.add(SheetAuswahlConfigProperty.from(KONFIG_PROP_ABSCHLUSS_SHEET_NAME)
				.setDefaultVal("").setDescription("config.desc.abschluss.sheet.name").inDialog(Dialoggruppe.EXPORT_UPLOAD));
	}

	protected BasePropertiesSpalte(ISheet sheet) {
		this.iSheet = checkNotNull(sheet);
		docPropHelper = newDocumentPropertiesHelper(sheet.getWorkingSpreadsheet());
	}

	@VisibleForTesting
	DocumentPropertiesHelper newDocumentPropertiesHelper(WorkingSpreadsheet wkspreadSheet) {
		return new DocumentPropertiesHelper(wkspreadSheet);
	}

	protected abstract List<ConfigProperty<?>> getKonfigProperties();

	protected WorkingSpreadsheet getWorkingSpreadsheet() {
		return iSheet.getWorkingSpreadsheet();
	}

	/**
	 * Liest einen Integer-Property-Wert. Für Tab-Farb-Properties gilt die Fallback-Kette:
	 * Document Properties → PetanqueTurnierManager.properties → SheetTabFarben-Konstante.
	 *
	 * @param key Property-Schlüssel
	 * @return gespeicherter Wert oder Fallback-Default
	 */
	public int readIntProperty(String key) {
		int hardcodedDefault = getHardcodedDefault(key);
		int effectiveDefault = istTabFarbProp(key)
				? GlobalProperties.get().getTabFarbe(key, hardcodedDefault)
				: hardcodedDefault;
		// Fehlende Property einmalig mit dem Konfig-Default in die UserDefinedProperties
		// schreiben — sonst bleibt der Default nur Code-seitig sichtbar, und externe Leser
		// (z.B. PTM.ALG.INTPROPERTY in Calc-Formeln) bekaemen weiter 0 statt des echten
		// Defaults. Analog zu readStringProperty/initStringPropertyIfAbsent.
		docPropHelper.initStringPropertyIfAbsent(key, "" + effectiveDefault);
		return docPropHelper.getIntProperty(key, effectiveDefault);
	}

	private int getHardcodedDefault(String key) {
		Object defaultVal = getDefaultProp(key);
		return defaultVal == null ? 0 : (Integer) defaultVal;
	}

	private boolean istTabFarbProp(String key) {
		return getKonfigProperties().stream()
				.anyMatch(p -> p.getKey().equals(key) && p.isTabFarbe());
	}

	/**
	 *
	 * @param name @
	 */
	public void writeIntProperty(String key, Integer val) {
		docPropHelper.setIntProperty(key, val);
	}

	/**
	 * lese von der Zelle im Sheet zu diesen Property, das Property "CellBackColor"
	 *
	 * @param key = property
	 * @return Integer, -1 wenn keine Farbe, null when not found
	 */
	public Integer readCellBackColorProperty(String key) {
		return readIntProperty(key);
	}

	/**
	 * @param name
	 * @return defaultVal aus ConfigProperty, -1 wenn fehler
	 */
	public String readStringProperty(String key) {
		// value aus Document properties lesen
		Object defaultVal = getDefaultProp(key);
		String defaultStr = (defaultVal == null) ? "" : defaultVal.toString();
		// Fehlende Property einmalig mit dem Konfig-Default in die UserDefinedProperties
		// schreiben — sonst bleibt der Default nur Code-seitig sichtbar, und externe
		// Leser (z.B. MeldelisteZielFactory) bekämen weiter leeres Ergebnis.
		// initStringPropertyIfAbsent ist no-op, sobald die Property gesetzt wurde,
		// es entstehen also keine wiederholten Doc-Mutationen.
		if (defaultVal != null) {
			docPropHelper.initStringPropertyIfAbsent(key, defaultStr);
		}
		return docPropHelper.getStringProperty(key, defaultStr);
	}

	public Boolean readBooleanProperty(String key) {
		return StringTools.stringToBoolean(readStringProperty(key));
	}

	@Override
	public boolean isMeldelisteExportieren() {
		return readBooleanProperty(KONFIG_PROP_MELDELISTE_EXPORTIEREN);
	}

	@Override
	public boolean isSpielrundenExportieren() {
		return readBooleanProperty(KONFIG_PROP_SPIELRUNDEN_EXPORTIEREN);
	}

	@Override
	public boolean isTeilnehmerlisteExportieren() {
		return readBooleanProperty(KONFIG_PROP_TEILNEHMERLISTE_EXPORTIEREN);
	}

	@Override
	public boolean isAbschlussSheetExportieren() {
		return readBooleanProperty(KONFIG_PROP_ABSCHLUSS_SHEET_EXPORTIEREN);
	}

	@Override
	public String getAbschlussSheetName() {
		return readStringProperty(KONFIG_PROP_ABSCHLUSS_SHEET_NAME);
	}

	/**
	 * Liest eine Enum-Property robust: leerer/unbekannter Wert → defaultValue.
	 */
	protected <E extends Enum<E>> E readEnumProperty(String key, Class<E> enumClass, E defaultValue) {
		String val = readStringProperty(key);
		if (val == null || val.isEmpty()) {
			return defaultValue;
		}
		try {
			return Enum.valueOf(enumClass, val);
		} catch (IllegalArgumentException e) {
			return defaultValue;
		}
	}

	public void setStringProperty(String key, String val) {
		docPropHelper.setStringProperty(key, val);
	}

	private Object getDefaultProp(String key) {
		for (ConfigProperty<?> konfigProp : getKonfigProperties()) {
			if (konfigProp.getKey().equals(key)) {
				return konfigProp.getDefaultVal();
			}
		}
		return null;
	}

	@Override
	public final Integer getMeldeListeHintergrundFarbeGerade() {
		return readCellBackColorProperty(KONFIG_PROP_MELDELISTE_COLOR_BACK_GERADE);
	}

	@Override
	public final Integer getMeldeListeHintergrundFarbeUnGerade() {
		return readCellBackColorProperty(KONFIG_PROP_MELDELISTE_COLOR_BACK_UNGERADE);
	}

	@Override
	public final MeldungenHintergrundFarbeGeradeStyle getMeldeListeHintergrundFarbeGeradeStyle() {
		return new MeldungenHintergrundFarbeGeradeStyle(getMeldeListeHintergrundFarbeGerade());
	}

	@Override
	public final MeldungenHintergrundFarbeUnGeradeStyle getMeldeListeHintergrundFarbeUnGeradeStyle() {
		return new MeldungenHintergrundFarbeUnGeradeStyle(getMeldeListeHintergrundFarbeUnGerade());
	}

	@Override
	public Integer getMeldeListeHeaderFarbe() {
		return readCellBackColorProperty(KONFIG_PROP_MELDELISTE_COLOR_BACK_HEADER);
	}

	@Override
	public final String getFusszeileLinks() {
		return readStringProperty(KONFIG_PROP_FUSSZEILE_LINKS);
	}

	@Override
	public final String getFusszeileMitte() {
		return readStringProperty(KONFIG_PROP_FUSSZEILE_MITTE);
	}

	@Override
	public Integer getRanglisteHeaderFarbe() {
		return readCellBackColorProperty(KONFIG_PROP_RANGLISTE_COLOR_BACK_HEADER);
	}

	@Override
	public Integer getRanglisteHintergrundFarbeGerade() {
		return readCellBackColorProperty(KONFIG_PROP_RANGLISTE_COLOR_BACK_GERADE);
	}

	@Override
	public Integer getRanglisteHintergrundFarbeUnGerade() {
		return readCellBackColorProperty(KONFIG_PROP_RANGLISTE_COLOR_BACK_UNGERADE);
	}

	@Override
	public Integer getMaxAnzTeilnehmerInSpalte() {
		return readIntProperty(KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE);
	}

	@Override
	public String getTurnierlogoUrl() {
		var val = readStringProperty(KONFIG_PROP_TURNIERLOGO_URL);
		if (val.isEmpty()) {
			// Migration: alten Liga-spezifischen Schlüssel einmalig in neuen Schlüssel übertragen
			val = readStringProperty("Liga-Logo Url");
			if (!val.isEmpty()) {
				setStringProperty(KONFIG_PROP_TURNIERLOGO_URL, val);
			}
		}
		return val;
	}

	@Override
	public int getMeldelisteTabFarbe() {
		return readIntProperty(KONFIG_PROP_TAB_COLOR_MELDELISTE);
	}

	@Override
	public int getTeilnehmerTabFarbe() {
		return readIntProperty(KONFIG_PROP_TAB_COLOR_TEILNEHMER);
	}

	@Override
	public int getSpielrundeTabFarbe() {
		return readIntProperty(KONFIG_PROP_TAB_COLOR_SPIELRUNDE);
	}

	@Override
	public int getRanglisteTabFarbe() {
		return readIntProperty(KONFIG_PROP_TAB_COLOR_RANGLISTE);
	}

	@Override
	public int getDirektvergleichTabFarbe() {
		return readIntProperty(KONFIG_PROP_TAB_COLOR_DIREKTVERGLEICH);
	}

	@Override
	public TeilnehmerListeSortModus getCheckinListeSortModus() {
		return readEnumProperty(KONFIG_PROP_CHECKIN_LISTE_SORT_MODUS, TeilnehmerListeSortModus.class,
				TeilnehmerListeSortModus.NAME);
	}

	@Override
	public TeilnehmerListeSortModus getTeilnehmerListeSortModus() {
		return readEnumProperty(KONFIG_PROP_TEILNEHMER_LISTE_SORT_MODUS, TeilnehmerListeSortModus.class,
				TeilnehmerListeSortModus.NAME);
	}

	public TeilnehmerListeSortModus getMeldelisteSortModus() {
		return readEnumProperty(KONFIG_PROP_MELDELISTE_SORT_MODUS, TeilnehmerListeSortModus.class,
				TeilnehmerListeSortModus.NUMMER);
	}

	@Override
	public boolean isMeleeAnmeldungAktiv() {
		return Boolean.TRUE.equals(readBooleanProperty(KONFIG_PROP_MELEE_ANMELDUNG));
	}

	@Override
	public MeleeAnmeldungModus getMeleeAnmeldungModus() {
		return readEnumProperty(KONFIG_PROP_MELEE_ANMELDUNG_MODUS, MeleeAnmeldungModus.class,
				MeleeAnmeldungModus.EINFACH);
	}

	@Override
	public boolean isEditierbareFelder() {
		var val = readBooleanProperty(KONFIG_PROP_EDITIERBARE_FELDER_HERVORHEBEN);
		return val != null ? val : true;
	}

}
