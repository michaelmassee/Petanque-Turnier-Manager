/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXTurnierTestDaten;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachziehRunner;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachzieher;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncSignaturStore;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJTeilnehmerSheet;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJTriplette2Gruppen4TurnierTestDaten;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJTurnierTestDaten;
import de.petanqueturniermanager.kaskade.meldeliste.KaskadeTeilnehmerSheet;
import de.petanqueturniermanager.kaskade.KaskadeTurnierTestDaten;
import de.petanqueturniermanager.ko.KoTurnierTestDaten;
import de.petanqueturniermanager.ko.meldeliste.KoTeilnehmerSheet;
import de.petanqueturniermanager.liga.spielplan.LigaTurnierTestDaten;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterTeilnehmerSheet;
import de.petanqueturniermanager.maastrichter.MaastrichterTurnierTestDaten;
import de.petanqueturniermanager.poule.PouleTurnierTestDaten;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerTeilnehmerSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerTurnierTestDaten;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeKonfigurationSheet;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheet_TestDaten;
import de.petanqueturniermanager.triptete.meldeliste.TripTeteTeilnehmerSheet;
import de.petanqueturniermanager.triptete.spielplan.TripTeteSpielPlanSheetTestDaten;

/**
 * Regression: Bei laufendem Webserver (oder PTM-Online) zieht jede Ergebniseingabe die Ranglisten im Hintergrund
 * nach. Das Fixieren der Kopfzeilen aktivierte dabei die Rangliste, sodass die Turnierleitung nach jeder Eingabe aus
 * dem Spielplan gerissen wurde. Geprüft wird je Turniersystem mit den produktiven {@link SheetSyncKatalog}-Einträgen
 * und dem echten Hintergrundlauf: Das angezeigte Blatt bleibt, alle veralteten Blätter sind neu aufgebaut.
 */
class NachziehenOhneBlattwechselUITest extends BaseCalcUITest {

	private static final String VERALTETER_HASH = "veraltet";
	/** Gehört zu keinem Turniersystem: Jede Blattaktivierung durch den Hintergrundlauf fällt damit auf. */
	private static final String ANGEZEIGTES_BLATT = "Eingabe";

	@FunctionalInterface
	private interface TurnierErzeuger {
		void erzeuge(WorkingSpreadsheet ws) throws GenerateException;
	}

	enum Turnier {
		LIGA(TurnierSystem.LIGA, ws -> new LigaTurnierTestDaten(ws).erzeugeBeispielturnier(),
				SheetMetadataHelper.SCHLUESSEL_LIGA_RANGLISTE),
		JGJ(TurnierSystem.JGJ, ws -> {
			new JGJTurnierTestDaten(ws).generate();
			new JGJTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_JGJ_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		JGJ_GRUPPEN(TurnierSystem.JGJ, ws -> new JGJTriplette2Gruppen4TurnierTestDaten(ws).generate(),
				SheetMetadataHelper.SCHLUESSEL_JGJ_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_JGJ_GESAMTRANGLISTE),
		POULE(TurnierSystem.POULE, ws -> new PouleTurnierTestDaten(ws).generate(),
				SheetMetadataHelper.SCHLUESSEL_POULE_VORRUNDEN_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		KO(TurnierSystem.KO, ws -> {
			new KoTurnierTestDaten(ws, 8).generate();
			new KoTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		SCHWEIZER(TurnierSystem.SCHWEIZER, ws -> {
			new SchweizerTurnierTestDaten(ws).generate();
			new SchweizerTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		MAASTRICHTER(TurnierSystem.MAASTRICHTER, ws -> {
			new MaastrichterTurnierTestDaten(ws).generate();
			new MaastrichterTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDEN_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		FORMULEX(TurnierSystem.FORMULEX, ws -> new FormuleXTurnierTestDaten(ws).generate(),
				SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		KASKADE(TurnierSystem.KASKADE, ws -> {
			new KaskadeTurnierTestDaten(ws).generate();
			new KaskadeTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_KASKADE_GRUPPENRANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		TRIPTETE(TurnierSystem.TRIPTETE, ws -> {
			new TripTeteSpielPlanSheetTestDaten(ws).generate();
			new TripTeteTeilnehmerSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_TRIPTETE_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER),
		SUPERMELEE(TurnierSystem.SUPERMELEE, ws -> {
			new SuperMeleeKonfigurationSheet(ws).setAktiveSpieltag(SpielTagNr.from(1));
			new SpielrundeSheet_TestDaten(ws).generate();
		}, "SUPERMELEE_SPIELTAG_1", "SUPERMELEE_TEILNEHMER_1");

		private final TurnierSystem system;
		private final TurnierErzeuger erzeuger;
		private final List<String> syncSchluessel;

		Turnier(TurnierSystem system, TurnierErzeuger erzeuger, String... syncSchluessel) {
			this.system = system;
			this.erzeuger = erzeuger;
			this.syncSchluessel = List.of(syncSchluessel);
		}
	}

	private XSpreadsheetDocument xDoc;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
		xDoc = wkingSpreadsheet.getWorkingSpreadsheetDocument();
		SheetSyncKatalog.erstelle(wkingSpreadsheet.getxContext())
				.forEach(eintrag -> SheetSyncNachzieher.get().registriere(eintrag.listener()));
	}

	@AfterEach
	public void resetRandom() {
		RandomSource.reset();
	}

	@ParameterizedTest
	@EnumSource(Turnier.class)
	void hintergrundlaufWechseltNichtDasAngezeigteBlatt(Turnier turnier) throws Exception {
		turnier.erzeuger.erzeuge(wkingSpreadsheet);
		// Nicht alle Testdaten setzen das Turniersystem; der Nachzieher wählt die Einträge danach aus.
		docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, turnier.system.getId());
		sheetHlp.setActiveSheet(sheetHlp.newIfNotExist(ANGEZEIGTES_BLATT, 0));
		turnier.syncSchluessel.forEach(schluessel -> SheetSyncSignaturStore.speichereNachRebuild(xDoc, schluessel,
				VERALTETER_HASH, "test"));

		SheetSyncNachziehRunner lauf = new SheetSyncNachziehRunner(wkingSpreadsheet);
		lauf.eingabeschonend().startSilent();
		lauf.join();

		assertThat(turnier.syncSchluessel).as("Alle veralteten Blätter sind neu aufgebaut").allSatisfy(
				schluessel -> assertThat(SheetSyncSignaturStore.ladeHash(xDoc, schluessel)).isPresent()
						.get().isNotEqualTo(VERALTETER_HASH));
		assertThat(name(wkingSpreadsheet.getWorkingSpreadsheetView().getActiveSheet()))
				.as("Der Hintergrundlauf wechselt nicht das Blatt").isEqualTo(ANGEZEIGTES_BLATT);
	}

	private static String name(XSpreadsheet sheet) {
		return Lo.qi(XNamed.class, sheet).getName();
	}
}
