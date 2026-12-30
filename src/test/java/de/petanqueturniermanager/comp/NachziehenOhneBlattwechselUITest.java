/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.XCell;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.text.XText;
import com.sun.star.util.XMergeable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXCheckinListeSheet;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXTurnierTestDaten;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncListener;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachziehRunner;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncNachzieher;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncSignaturStore;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJCheckinListeSheet;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJTeilnehmerSheet;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJTriplette2Gruppen4TurnierTestDaten;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJTurnierTestDaten;
import de.petanqueturniermanager.kaskade.KaskadeTurnierTestDaten;
import de.petanqueturniermanager.kaskade.meldeliste.KaskadeCheckinListeSheet;
import de.petanqueturniermanager.kaskade.meldeliste.KaskadeTeilnehmerSheet;
import de.petanqueturniermanager.ko.KoTurnierTestDaten;
import de.petanqueturniermanager.ko.meldeliste.KoCheckinListeSheet;
import de.petanqueturniermanager.ko.meldeliste.KoTeilnehmerSheet;
import de.petanqueturniermanager.liga.spielplan.LigaTurnierTestDaten;
import de.petanqueturniermanager.maastrichter.MaastrichterTurnierTestDaten;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterCheckinListeSheet;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterTeilnehmerSheet;
import de.petanqueturniermanager.poule.PouleTurnierTestDaten;
import de.petanqueturniermanager.poule.meldeliste.PouleCheckinListeSheet;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerCheckinListeSheet;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerTeilnehmerSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerTurnierTestDaten;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.supermelee.endrangliste.EndranglisteSheet;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeKonfigurationSheet;
import de.petanqueturniermanager.supermelee.meldeliste.AnmeldungenSheet;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_NeuerSpieltag;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheet_TestDaten;
import de.petanqueturniermanager.triptete.meldeliste.TripTeteCheckinListeSheet;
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
	private static final int ABBILD_SPALTEN = 45;
	private static final int ABBILD_ZEILEN = 60;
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
			new JGJCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_JGJ_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_JGJ_CHECKIN_LISTE),
		JGJ_GRUPPEN(TurnierSystem.JGJ, ws -> new JGJTriplette2Gruppen4TurnierTestDaten(ws).generate(),
				SheetMetadataHelper.SCHLUESSEL_JGJ_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_JGJ_GESAMTRANGLISTE),
		POULE(TurnierSystem.POULE, ws -> {
			new PouleTurnierTestDaten(ws).generate();
			new PouleCheckinListeSheet(ws).generate();
		},
				SheetMetadataHelper.SCHLUESSEL_POULE_VORRUNDEN_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_POULE_CHECKIN_LISTE),
		KO(TurnierSystem.KO, ws -> {
			new KoTurnierTestDaten(ws, 8).generate();
			new KoTeilnehmerSheet(ws).generate();
			new KoCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_KO_CHECKIN_LISTE),
		SCHWEIZER(TurnierSystem.SCHWEIZER, ws -> {
			new SchweizerTurnierTestDaten(ws).generate();
			new SchweizerTeilnehmerSheet(ws).generate();
			new SchweizerCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_CHECKIN_LISTE),
		MAASTRICHTER(TurnierSystem.MAASTRICHTER, ws -> {
			new MaastrichterTurnierTestDaten(ws).generate();
			new MaastrichterTeilnehmerSheet(ws).generate();
			new MaastrichterCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDEN_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_CHECKIN_LISTE),
		FORMULEX(TurnierSystem.FORMULEX, ws -> {
			new FormuleXTurnierTestDaten(ws).generate();
			new FormuleXCheckinListeSheet(ws).generate();
		},
				SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_FORMULEX_CHECKIN_LISTE),
		KASKADE(TurnierSystem.KASKADE, ws -> {
			new KaskadeTurnierTestDaten(ws).generate();
			new KaskadeTeilnehmerSheet(ws).generate();
			new KaskadeCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_KASKADE_GRUPPENRANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_KASKADE_CHECKIN_LISTE),
		TRIPTETE(TurnierSystem.TRIPTETE, ws -> {
			new TripTeteSpielPlanSheetTestDaten(ws).generate();
			new TripTeteTeilnehmerSheet(ws).generate();
			new TripTeteCheckinListeSheet(ws).generate();
		}, SheetMetadataHelper.SCHLUESSEL_TRIPTETE_RANGLISTE, SheetMetadataHelper.SCHLUESSEL_TEILNEHMER,
				SheetMetadataHelper.SCHLUESSEL_TRIPTETE_CHECKIN_LISTE),
		SUPERMELEE(TurnierSystem.SUPERMELEE, ws -> {
			erzeugeSpieltag(ws, 1);
			AnmeldungenSheet anmeldungen = new AnmeldungenSheet(ws);
			anmeldungen.setSpielTag(SpielTagNr.from(1));
			anmeldungen.generate();
		}, "SUPERMELEE_SPIELTAG_1", "SUPERMELEE_TEILNEHMER_1", "SUPERMELEE_ANMELDUNGEN_1"),
		SUPERMELEE_ENDRANGLISTE(TurnierSystem.SUPERMELEE, ws -> {
			erzeugeSpieltag(ws, 1);
			erzeugeSpieltag(ws, 2);
			new EndranglisteSheet(ws).run();
		}, SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_ENDRANGLISTE);

		private final TurnierSystem system;
		private final TurnierErzeuger erzeuger;
		private final List<String> syncSchluessel;

		Turnier(TurnierSystem system, TurnierErzeuger erzeuger, String... syncSchluessel) {
			this.system = system;
			this.erzeuger = erzeuger;
			this.syncSchluessel = List.of(syncSchluessel);
		}

		/** Ob dieser Fall das Blatt des Eintrags prüft (Kennung: fester Schlüssel oder Präfix je Spieltag). */
		boolean prueft(SheetSyncListener eintrag) {
			return system == eintrag.getTurnierSystem()
					&& syncSchluessel.stream().anyMatch(s -> s.startsWith(eintrag.getSchluesselKennung()));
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

		zieheImHintergrundNach();

		assertThat(turnier.syncSchluessel).as("Alle veralteten Blätter sind neu aufgebaut").allSatisfy(
				schluessel -> assertThat(SheetSyncSignaturStore.ladeHash(xDoc, schluessel)).isPresent()
						.get().isNotEqualTo(VERALTETER_HASH));
		assertThat(name(wkingSpreadsheet.getWorkingSpreadsheetView().getActiveSheet()))
				.as("Der Hintergrundlauf wechselt nicht das Blatt").isEqualTo(ANGEZEIGTES_BLATT);
	}

	/**
	 * Eine Spieltagsrangliste entfällt: Die Endrangliste hat dann zu viele Spieltag-Blöcke und wird vollständig neu
	 * aufgebaut. Auch das geschieht im Hintergrund – der Webserver soll den aktuellen Stand zeigen.
	 */
	@Test
	void endranglisteWirdBeiWenigerSpieltagenImHintergrundNeuAufgebaut() throws Exception {
		for (int spieltag = 1; spieltag <= 3; spieltag++) {
			erzeugeSpieltag(wkingSpreadsheet, spieltag);
		}
		EndranglisteSheet endrangliste = new EndranglisteSheet(wkingSpreadsheet);
		endrangliste.run();
		sheetHlp.removeSheet(name(SheetMetadataHelper.findeSheet(xDoc, SheetMetadataHelper.schluesselSpieltagRangliste(3))
				.orElseThrow()));
		sheetHlp.setActiveSheet(sheetHlp.newIfNotExist(ANGEZEIGTES_BLATT, 0));
		assertThat(endrangliste.hatAktuellesSpieltageLayout(endrangliste.getXSpreadSheet())).isFalse();

		zieheImHintergrundNach();

		assertThat(name(wkingSpreadsheet.getWorkingSpreadsheetView().getActiveSheet()))
				.as("Der Hintergrundlauf wechselt nicht das Blatt").isEqualTo(ANGEZEIGTES_BLATT);
		assertThat(endrangliste.hatAktuellesSpieltageLayout(endrangliste.getXSpreadSheet()))
				.as("Endrangliste zeigt den aktuellen Stand").isTrue();
		List<String> imHintergrund = blattAbbild(endrangliste.getXSpreadSheet());
		endrangliste = new EndranglisteSheet(wkingSpreadsheet);
		endrangliste.run();
		assertThat(imHintergrund).as("Geleertes und neu angelegtes Blatt stimmen überein")
				.containsExactlyElementsOf(blattAbbild(endrangliste.getXSpreadSheet()));
	}

	private void zieheImHintergrundNach() throws InterruptedException {
		SheetSyncNachziehRunner lauf = new SheetSyncNachziehRunner(wkingSpreadsheet);
		lauf.eingabeschonend().startSilent();
		lauf.join();
	}

	private static void erzeugeSpieltag(WorkingSpreadsheet ws, int nr) throws GenerateException {
		SpielTagNr spieltagNr = SpielTagNr.from(nr);
		if (nr > 1) {
			MeldeListeSheet_NeuerSpieltag neuerSpieltag = new MeldeListeSheet_NeuerSpieltag(ws);
			neuerSpieltag.setSpielTag(spieltagNr);
			neuerSpieltag.naechsteSpieltag();
		}
		new SuperMeleeKonfigurationSheet(ws).setAktiveSpieltag(spieltagNr);
		SpielrundeSheet_TestDaten spielrunden = new SpielrundeSheet_TestDaten(ws);
		spielrunden.setSpielTag(spieltagNr);
		spielrunden.generate();
	}

	/** Inhalt, Hintergrund und Verbund je Zelle, dazu Größe und Sichtbarkeit je Spalte und Zeile. */
	private static List<String> blattAbbild(XSpreadsheet sheet) throws Exception {
		List<String> abbild = new ArrayList<>();
		for (int zeile = 0; zeile < ABBILD_ZEILEN; zeile++) {
			XPropertySet zeilenProps = Lo.qi(XPropertySet.class,
					Lo.qi(XColumnRowRange.class, sheet).getRows().getByIndex(zeile));
			abbild.add("Zeile %d: %s %s".formatted(zeile, zeilenProps.getPropertyValue("Height"),
					zeilenProps.getPropertyValue("IsVisible")));
		}
		for (int spalte = 0; spalte < ABBILD_SPALTEN; spalte++) {
			XPropertySet spaltenProps = Lo.qi(XPropertySet.class,
					Lo.qi(XColumnRowRange.class, sheet).getColumns().getByIndex(spalte));
			abbild.add("Spalte %d: %s %s".formatted(spalte, spaltenProps.getPropertyValue("Width"),
					spaltenProps.getPropertyValue("IsVisible")));
			for (int zeile = 0; zeile < ABBILD_ZEILEN; zeile++) {
				XCell zelle = sheet.getCellByPosition(spalte, zeile);
				abbild.add("%d/%d: %s %s %s".formatted(spalte, zeile, Lo.qi(XText.class, zelle).getString(),
						Lo.qi(XPropertySet.class, zelle).getPropertyValue("CellBackColor"),
						Lo.qi(XMergeable.class, zelle).getIsMerged()));
			}
		}
		return abbild;
	}

	private static String name(XSpreadsheet sheet) {
		return Lo.qi(XNamed.class, sheet).getName();
	}
}
