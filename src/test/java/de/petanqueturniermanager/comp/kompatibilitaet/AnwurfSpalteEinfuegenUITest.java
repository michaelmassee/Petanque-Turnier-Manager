/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.ConditionOperator;
import com.sun.star.sheet.XSheetCondition;
import com.sun.star.sheet.XSheetConditionalEntries;
import com.sun.star.sheet.XCalculatable;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XCell;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisseEintragen;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetTestDaten;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXAbstractSpielrundeSheet;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXSpielrundeSheetNaechste;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;
import de.petanqueturniermanager.supermelee.meldeliste.TestSuperMeleeMeldeListeErstellen;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheetKonstanten;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheet_Naechste;

/**
 * Spielrunden im Layout vor 5.40.56 (ohne Anwurf-Spalte) bekommen die Spalte eingefügt: Kopf
 * {@link AnwurfSpalte#SYMBOL}, ausgeblendet, Paarungen und Ergebnisse rücken mit, feste Spaltennummern in Regeln und
 * Supermêlée-Formeln werden nachgezogen. Ein zweiter Lauf ändert nichts.
 */
class AnwurfSpalteEinfuegenUITest extends BaseCalcUITest {

	private static final int SCHWEIZER_ERSTE_ZEILE = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
	private static final int SCHWEIZER_ANWURF = SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE;

	private final AnwurfSpalteEinfuegen schritt = new AnwurfSpalteEinfuegen();

	/** Entfernt die Anwurf-Spalte – das Layout vor 5.40.56. */
	private static void anwurfSpalteEntfernen(XSpreadsheet sheet, int anwurfSpalte) {
		Lo.qi(XColumnRowRange.class, sheet).getColumns().removeByIndex(anwurfSpalte, 1);
	}

	private XSpreadsheet alteSchweizerSpielrunde() throws Exception {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		var spielrunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
		spielrunde.doRun();
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();
		anwurfSpalteEntfernen(sheet, SCHWEIZER_ANWURF);
		return sheet;
	}

	private String text(XSpreadsheet sheet, int spalte, int zeile) {
		return sheetHlp.getTextFromCell(sheet, Position.from(spalte, zeile));
	}

	private static boolean spalteSichtbar(XSpreadsheet sheet, int spalte) throws Exception {
		Object eigenschaften = Lo.qi(XColumnRowRange.class, sheet).getColumns().getByIndex(spalte);
		return Boolean.TRUE.equals(Lo.qi(XPropertySet.class, eigenschaften).getPropertyValue("IsVisible"));
	}

	private void pruefeUmgestellt(XSpreadsheet sheet, int anwurfSpalte, int teamASpalte, int ersteZeile,
			String teamAVorher) throws Exception {
		assertThat(text(sheet, teamASpalte, ersteZeile)).isEqualTo(teamAVorher);
		assertThat(text(sheet, anwurfSpalte, ersteZeile)).isBlank();
		assertThat(text(sheet, anwurfSpalte, 0)).isEqualTo(AnwurfSpalte.SYMBOL);
		assertThat(spalteSichtbar(sheet, anwurfSpalte)).isFalse();
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).as("umgestellt").isFalse();
	}

	@Test
	void schweizerSpielrundeBekommtDieAnwurfSpalte() throws Exception {
		XSpreadsheet sheet = alteSchweizerSpielrunde();
		String teamA = text(sheet, SCHWEIZER_ANWURF, SCHWEIZER_ERSTE_ZEILE);
		assertThat(teamA).as("altes Layout: Team A direkt nach der Bahn").isNotBlank();
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isTrue();

		schritt.migriere(wkingSpreadsheet);

		pruefeUmgestellt(sheet, SCHWEIZER_ANWURF, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SCHWEIZER_ERSTE_ZEILE,
				teamA);
	}

	@Test
	void festeSpaltennummerInDerFehlerregelWirdNachgezogen() throws Exception {
		XSpreadsheet sheet = alteSchweizerSpielrunde();
		int ergebnisAAlt = SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE - 1;
		regelMitFesterSpaltennummer(sheet.getCellByPosition(ergebnisAAlt, SCHWEIZER_ERSTE_ZEILE), ergebnisAAlt + 1);

		schritt.migriere(wkingSpreadsheet);

		XCell ergebnisA = sheet.getCellByPosition(SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE,
				SCHWEIZER_ERSTE_ZEILE);
		assertThat(regelFormeln(ergebnisA))
				.contains("ADDRESS(ROW();" + (SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE + 1) + ")");
	}

	/**
	 * Menüpunkt „Update Dokument Plugin-Version“: Er migriert zuerst und hebt erst danach die Version an. Ein direkter
	 * Versionssprung ließe die Anwurf-Migration für immer aus – Paarungen würden dann als Freilose gelesen.
	 */
	@Test
	void versionAktualisierenMigriertZuerst() throws Exception {
		XSpreadsheet sheet = alteSchweizerSpielrunde();
		String teamA = text(sheet, SCHWEIZER_ANWURF, SCHWEIZER_ERSTE_ZEILE);
		DocumentPropertiesHelper eigenschaften = new DocumentPropertiesHelper(wkingSpreadsheet);
		eigenschaften.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, TurnierSystem.SCHWEIZER.getId());
		eigenschaften.setStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION, "5.40.55");

		new PluginVersionAktualisieren(wkingSpreadsheet, TurnierSystem.SCHWEIZER).run();

		pruefeUmgestellt(sheet, SCHWEIZER_ANWURF, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SCHWEIZER_ERSTE_ZEILE,
				teamA);
		assertThat(eigenschaften.getStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION, ""))
				.isEqualTo(ExtensionsHelper.from(wkingSpreadsheet.getxContext()).versionNummerOptional().orElseThrow());
	}

	@Test
	void zweiterLaufAendertNichts() throws Exception {
		XSpreadsheet sheet = alteSchweizerSpielrunde();
		schritt.migriere(wkingSpreadsheet);
		String teamA = text(sheet, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SCHWEIZER_ERSTE_ZEILE);

		schritt.migriere(wkingSpreadsheet);

		assertThat(text(sheet, SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SCHWEIZER_ERSTE_ZEILE)).isEqualTo(teamA);
	}

	@Test
	void aktuelleSpielrundeBrauchtKeineMigration() throws Exception {
		new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet, 8).doRun();
		new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet).doRun();

		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isFalse();
	}

	@Test
	void formuleXSpielrundeBekommtDieAnwurfSpalte() throws Exception {
		new FormuleXMeldeListeSheetTestDaten(wkingSpreadsheet, 8).erstelleMeldelisteWithTestdaten();
		var spielrunde = new FormuleXSpielrundeSheetNaechste(wkingSpreadsheet);
		spielrunde.run();
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();
		int ersteZeile = FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
		anwurfSpalteEntfernen(sheet, FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE);
		String teamA = text(sheet, FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE, ersteZeile);

		schritt.migriere(wkingSpreadsheet);

		pruefeUmgestellt(sheet, FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE,
				FormuleXAbstractSpielrundeSheet.TEAM_A_SPALTE, ersteZeile, teamA);
	}

	/**
	 * Supermêlée: Die Plus-/Minus-Formeln älterer Blätter enthalten feste Spaltennummern. Nach der Migration rechnen sie
	 * wieder mit den verschobenen Ergebnisspalten.
	 */
	@Test
	void supermeleeSpielrundeBekommtDieAnwurfSpalteUndRichtigePunkte() throws Exception {
		new TestSuperMeleeMeldeListeErstellen(wkingSpreadsheet, doc).run();
		var spielrunde = new SpielrundeSheet_Naechste(wkingSpreadsheet);
		spielrunde.run();
		XSpreadsheet sheet = spielrunde.getXSpreadSheet();
		ErgebnisseEintragen.inAlleOffenenPaarungen(wkingSpreadsheet, sheet, SpielrundeSheetKonstanten.ERGEBNIS_LAYOUT);
		int ersteZeile = SpielrundeSheetKonstanten.ERSTE_DATEN_ZEILE;
		anwurfSpalteEntfernen(sheet, SpielrundeSheetKonstanten.ANWURF_SPALTE);
		altePunkteFormelnSchreiben(sheet);
		String spielerA1 = text(sheet, SpielrundeSheetKonstanten.ANWURF_SPALTE, ersteZeile);

		schritt.migriere(wkingSpreadsheet);

		pruefeUmgestellt(sheet, SpielrundeSheetKonstanten.ANWURF_SPALTE,
				SpielrundeSheetKonstanten.ERSTE_SPALTE_RUNDESPIELPLAN, ersteZeile, spielerA1);
		Lo.qi(XCalculatable.class, doc).calculateAll();
		String ergebnisA = text(sheet, SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE, ersteZeile);
		String ergebnisB = text(sheet, SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE + 1, ersteZeile);
		assertThat(text(sheet, SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_PLUS, ersteZeile))
				.as("Pluspunkte Spieler A1 = Ergebnis A").isEqualTo(ergebnisA);
		assertThat(text(sheet, SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_MINUS, ersteZeile))
				.as("Minuspunkte Spieler A1 = Ergebnis B").isEqualTo(ergebnisB);
	}

	/** Plus-/Minus-Formeln, wie sie vor 5.40.56 mit festen Spaltennummern geschrieben wurden (altes Layout). */
	private static void altePunkteFormelnSchreiben(XSpreadsheet sheet) throws Exception {
		String alteFormel = "IF(INDIRECT(ADDRESS(ROW();%d;4;1))>0;INDIRECT(ADDRESS(((ROW( )+3)/6)+2;"
				+ "IF(ISODD(ROUNDDOWN((ROW())/3)+2);%d;%d);4;1));\"\")";
		// Im alten Layout steht jede Spalte eins weiter links; 1-basiert ist das der heutige 0-basierte Index.
		int nrSpalte = SpielrundeSheetKonstanten.ERSTE_SPALTE_VERTIKALE_ERGEBNISSE;
		int ergebnisA = SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE;
		int zeile = SpielrundeSheetKonstanten.ERSTE_DATEN_ZEILE;
		sheet.getCellByPosition(SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_PLUS - 1, zeile)
				.setFormula(String.format(alteFormel, nrSpalte, ergebnisA, ergebnisA + 1));
		sheet.getCellByPosition(SpielrundeSheetKonstanten.SPALTE_VERTIKALE_ERGEBNISSE_MINUS - 1, zeile)
				.setFormula(String.format(alteFormel, nrSpalte, ergebnisA + 1, ergebnisA));
	}

	/** Hängt an die Zelle eine Regel mit fester Spaltennummer an, wie sie ältere Versionen geschrieben haben. */
	private static void regelMitFesterSpaltennummer(XCell zelle, int spaltenNummer) throws Exception {
		XPropertySet eigenschaften = Lo.qi(XPropertySet.class, zelle);
		XSheetConditionalEntries regeln = Lo.qi(XSheetConditionalEntries.class,
				eigenschaften.getPropertyValue("ConditionalFormat"));
		regeln.addNew(new PropertyValue[] { eigenschaft("Operator", ConditionOperator.FORMULA),
				eigenschaft("Formula1", "INDIRECT(ADDRESS(ROW();" + spaltenNummer + "))=99"),
				eigenschaft("StyleName", "Default") });
		eigenschaften.setPropertyValue("ConditionalFormat", regeln);
	}

	private static PropertyValue eigenschaft(String name, Object wert) {
		PropertyValue eigenschaft = new PropertyValue();
		eigenschaft.Name = name;
		eigenschaft.Value = wert;
		return eigenschaft;
	}

	private static String regelFormeln(XCell zelle) throws Exception {
		XSheetConditionalEntries regeln = Lo.qi(XSheetConditionalEntries.class,
				Lo.qi(XPropertySet.class, zelle).getPropertyValue("ConditionalFormat"));
		StringBuilder formeln = new StringBuilder();
		for (int i = 0; i < regeln.getCount(); i++) {
			formeln.append(Lo.qi(XSheetCondition.class, regeln.getByIndex(i)).getFormula1()).append('\n');
		}
		return formeln.toString();
	}
}
