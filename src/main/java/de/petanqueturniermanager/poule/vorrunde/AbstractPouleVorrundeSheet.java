/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.poule.vorrunde;

import java.util.List;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.basesheet.meldeliste.TeamSpaltenBreite;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeigeHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.ColumnProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisBlattLayout;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.poule.konfiguration.PouleKonfigurationSheet;
import de.petanqueturniermanager.poule.meldeliste.PouleMeldeListeSheetUpdate;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Abstrakte Basisklasse für alle Poule-Vorrunden-Sheets.
 * Enthält die gemeinsame Spaltenstruktur, Schreibmethoden und Formatierungslogik.
 */
public abstract class AbstractPouleVorrundeSheet extends SheetRunner implements ISheet {

    public static final int ERSTE_DATEN_ZEILE = 2;

    protected static final int SPALTE_BAHN      = 0;
    public static final int SPALTE_BESCHR       = 1;
    public static final int SPALTE_POULE_NR     = 2;
    public static final int SPALTE_TEAM_A_NR    = 3;
    protected static final int SPALTE_TEAM_A_NAME = 4;
    public static final int SPALTE_TEAM_B_NR    = 5;
    protected static final int SPALTE_TEAM_B_NAME = 6;
    public static final int SPALTE_ERG_A        = 7;
    public static final int SPALTE_ERG_B        = 8;
    protected static final int SPALTE_FEHLER    = 9;

    /** Lage der Paarungen (Teamnummer und -name) und Ergebnisse für die Prüfung vor der KO-Runde. */
    public static final ErgebnisBlattLayout ERGEBNIS_LAYOUT = new ErgebnisBlattLayout(ERSTE_DATEN_ZEILE,
            SPALTE_BESCHR, ErgebnisBlattLayout.OHNE_PRAEFIX, List.of(SPALTE_TEAM_A_NR, SPALTE_TEAM_A_NAME),
            List.of(SPALTE_TEAM_B_NR, SPALTE_TEAM_B_NAME), SPALTE_ERG_A, SPALTE_ERG_B);

    protected static final int VIERER_POULE_DATEN_ZEILEN = 5;
    protected static final int DREIER_POULE_DATEN_ZEILEN = 3;

    /** Gesamtzeilenanzahl pro 4er-Poule-Block. */
    public static final int VIERER_POULE_ZEILEN = VIERER_POULE_DATEN_ZEILEN;
    /** Gesamtzeilenanzahl pro 3er-Poule-Block. */
    public static final int DREIER_POULE_ZEILEN = DREIER_POULE_DATEN_ZEILEN;

    private static final int BAHN_SPALTE_BREITE = 900;
    private static final int BESCHR_SPALTE_BREITE = 3000;
    private static final int POULE_NR_SPALTE_BREITE = 2000;
    private static final int TEAM_NR_SPALTE_BREITE = 900;
    private static final int TEAM_NAME_SPALTE_BREITE = 4000;
    private static final int ERG_SPALTE_BREITE = 800;
    private static final int FEHLER_SPALTE_BREITE = 1500;


    private final PouleKonfigurationSheet konfigurationSheet;
    protected final PouleMeldeListeSheetUpdate meldeliste;

    @Override
    public abstract XSpreadsheet getXSpreadSheet() throws GenerateException;

    @Override
    public abstract TurnierSheet getTurnierSheet() throws GenerateException;

    protected AbstractPouleVorrundeSheet(WorkingSpreadsheet workingSpreadsheet, String logPrefix) {
        super(workingSpreadsheet, TurnierSystem.POULE, logPrefix);
        konfigurationSheet = new PouleKonfigurationSheet(workingSpreadsheet);
        meldeliste = new PouleMeldeListeSheetUpdate(workingSpreadsheet);
    }

    @Override
    protected PouleKonfigurationSheet getKonfigurationSheet() {
        return konfigurationSheet;
    }

    /**
     * Gibt an, ob die Bahn-Spalte im Sheet sichtbar ist.
     * Standard: false (Vorrunde zeigt keine Bahn-Spalte).
     * Spielplan-Sheets überschreiben diese Methode.
     */
    protected boolean zeigeBahnSpalte() throws GenerateException {
        return false;
    }

    /**
     * Gibt an, ob die Fehler-Spalte geschrieben werden soll.
     * Standard: true (Vorrunde: Ergebnisse werden hier eingetragen, Fehlerprüfung aktiv).
     * Spielplan-Sheets überschreiben auf false.
     */
    protected boolean schreibeFehlerSpalte() {
        return true;
    }

    /**
     * Gibt an, ob die ERG-Zellen per Formel mit dem Vorrunde-Sheet verknüpft werden.
     * Standard: false (Vorrunde: leere Zellen für manuelle Eintragung).
     * Spielplan-Sheets überschreiben auf true.
     */
    protected boolean verknuepfeMitVorrunde() {
        return false;
    }

    /**
     * Letzte Datenspalte des Sheets (Ohne Fehler-Spalte).
     */
    final protected int letzeSpalte() {
        return SPALTE_ERG_B;
    }


    // ---------------------------------------------------------------
    // Header
    // ---------------------------------------------------------------

    protected void headerSchreiben(XSpreadsheet xSheet) throws GenerateException {
        var headerFarbe = konfigurationSheet.getMeldeListeHeaderFarbe();

        if (zeigeBahnSpalte()) {
            getSheetHelper().setStringValueInCell(
                    schreibeHeaderZelle(xSheet, SPALTE_BAHN, 0,
                            I18n.get("poule.vorrunde.header.bahn"), headerFarbe)
                            .setEndPosMergeZeilePlus(1));
        }

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_BESCHR, 0,
                        I18n.get("poule.vorrunde.header.beschreibung"), headerFarbe)
                        .setEndPosMergeZeilePlus(1));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_POULE_NR, 0,
                        I18n.get("poule.vorrunde.header.poule"), headerFarbe)
                        .setEndPosMergeZeilePlus(1));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_A_NR, 0,
                        I18n.get("poule.vorrunde.header.team.a"), headerFarbe)
                        .setEndPosMergeSpalte(SPALTE_TEAM_A_NAME));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_B_NR, 0,
                        I18n.get("poule.vorrunde.header.team.b"), headerFarbe)
                        .setEndPosMergeSpalte(SPALTE_TEAM_B_NAME));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_ERG_A, 0,
                        I18n.get("poule.vorrunde.header.ergebnis"), headerFarbe)
                        .setEndPosMergeSpalte(SPALTE_ERG_B));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_A_NR, 1,
                        I18n.get("column.header.nr"), headerFarbe));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_A_NAME, 1,
                        I18n.get(TeamAnzeigeHelper.headerI18nKey(konfigurationSheet.getSpielplanTeamAnzeige())), headerFarbe));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_B_NR, 1,
                        I18n.get("column.header.nr"), headerFarbe));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_TEAM_B_NAME, 1,
                        I18n.get(TeamAnzeigeHelper.headerI18nKey(konfigurationSheet.getSpielplanTeamAnzeige())), headerFarbe));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_ERG_A, 1,
                        I18n.get("poule.vorrunde.header.ergebnis.a"), headerFarbe));

        getSheetHelper().setStringValueInCell(
                schreibeHeaderZelle(xSheet, SPALTE_ERG_B, 1,
                        I18n.get("poule.vorrunde.header.ergebnis.b"), headerFarbe));
    }

    private StringCellValue schreibeHeaderZelle(XSpreadsheet xSheet, int spalte, int zeile,
            String text, int farbe) {
        return StringCellValue.from(xSheet, Position.from(spalte, zeile), text)
                .setCellBackColor(farbe)
                .setBorder(BorderFactory.from().allThin().toBorder())
                .setCharWeight(FontWeight.BOLD)
                .setHoriJustify(CellHoriJustify.CENTER)
                .setVertJustify(CellVertJustify2.CENTER)
                .setShrinkToFit(true);
    }

    // ---------------------------------------------------------------
    // Spaltenbreiten
    // ---------------------------------------------------------------

    protected void spaltenBreitenSetzen(XSpreadsheet xSheet) throws GenerateException {
        if (zeigeBahnSpalte()) {
            getSheetHelper().setColumnProperties(xSheet, SPALTE_BAHN,
                    ColumnProperties.from().setWidth(BAHN_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        } else {
            getSheetHelper().setColumnProperties(xSheet, SPALTE_BAHN,
                    ColumnProperties.from().isVisible(false));
        }
        getSheetHelper().setColumnProperties(xSheet, SPALTE_BESCHR,
                ColumnProperties.from().setWidth(BESCHR_SPALTE_BREITE));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_POULE_NR,
                ColumnProperties.from().setWidth(POULE_NR_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_TEAM_A_NR,
                ColumnProperties.from().setWidth(TEAM_NR_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        int teamNameBreite = TeamSpaltenBreite.fuer(konfigurationSheet.getSpielplanTeamAnzeige(),
                konfigurationSheet.isMeldeListeTeamnameAnzeigen(), konfigurationSheet.getMeldeListeFormation(),
                TEAM_NAME_SPALTE_BREITE);
        getSheetHelper().setColumnProperties(xSheet, SPALTE_TEAM_A_NAME,
                ColumnProperties.from().setWidth(teamNameBreite));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_TEAM_B_NR,
                ColumnProperties.from().setWidth(TEAM_NR_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_TEAM_B_NAME,
                ColumnProperties.from().setWidth(teamNameBreite));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_ERG_A,
                ColumnProperties.from().setWidth(ERG_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        getSheetHelper().setColumnProperties(xSheet, SPALTE_ERG_B,
                ColumnProperties.from().setWidth(ERG_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        if (schreibeFehlerSpalte()) {
            getSheetHelper().setColumnProperties(xSheet, SPALTE_FEHLER,
                    ColumnProperties.from().setWidth(FEHLER_SPALTE_BREITE).setHoriJustify(CellHoriJustify.CENTER));
        } else {
            getSheetHelper().setColumnProperties(xSheet, SPALTE_FEHLER,
                    ColumnProperties.from().isVisible(false));
        }
    }

    // ---------------------------------------------------------------
    // Poule-Blöcke schreiben
    // ---------------------------------------------------------------

    protected void schreibeViererPoule(XSpreadsheet xSheet, PouleSeedingService.Poule poule,
            int basisZeile, int vorrundeStartZeile, MeldelisteUuidIndex uuidIndex) throws GenerateException {

        var teams = poule.teams();

        getSheetHelper().setStringValueInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_POULE_NR, basisZeile),
                        I18n.get("poule.vorrunde.poule.nr", poule.pouleNr()))
                        .setEndPosMergeZeilePlus(VIERER_POULE_DATEN_ZEILEN - 1)
                        .setHoriJustify(CellHoriJustify.CENTER)
                        .setVertJustify(CellVertJustify2.CENTER)
                        .setCharWeight(FontWeight.BOLD)
                        .setBorder(BorderFactory.from().allThin().toBorder()));

        int rSpielA = basisZeile;
        int rSpielB = basisZeile + 1;
        int rSieger = basisZeile + 2;
        int rVerlierer = basisZeile + 3;
        int rBarrage = basisZeile + 4;

        schreibeSpielZeileR1(xSheet, rSpielA,
                I18n.get("poule.vorrunde.spiel.a"),
                teams.get(0).getNr(), teams.get(1).getNr(),
                vorrundeStartZeile, uuidIndex);

        schreibeSpielZeileR1(xSheet, rSpielB,
                I18n.get("poule.vorrunde.spiel.b"),
                teams.get(2).getNr(), teams.get(3).getNr(),
                vorrundeStartZeile + 1, uuidIndex);

        schreibeSpielZeileFormula(xSheet, rSieger,
                I18n.get("poule.vorrunde.siegerspiel"),
                siegerFormel(rSpielA), siegerFormel(rSpielB),
                vorrundeStartZeile + 2);

        schreibeSpielZeileFormula(xSheet, rVerlierer,
                I18n.get("poule.vorrunde.verliererspiel"),
                verliererFormel(rSpielA), verliererFormel(rSpielB),
                vorrundeStartZeile + 3);

        schreibeSpielZeileFormula(xSheet, rBarrage,
                I18n.get("poule.vorrunde.barrage"),
                verliererFormel(rSieger), siegerFormel(rVerlierer),
                vorrundeStartZeile + 4);
    }

    protected void schreibeDreierPoule(XSpreadsheet xSheet, PouleSeedingService.Poule poule,
            int basisZeile, int vorrundeStartZeile, MeldelisteUuidIndex uuidIndex) throws GenerateException {

        var teams = poule.teams();

        getSheetHelper().setStringValueInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_POULE_NR, basisZeile),
                        I18n.get("poule.vorrunde.poule.nr", poule.pouleNr()))
                        .setEndPosMergeZeilePlus(DREIER_POULE_DATEN_ZEILEN - 1)
                        .setHoriJustify(CellHoriJustify.CENTER)
                        .setVertJustify(CellVertJustify2.CENTER)
                        .setCharWeight(FontWeight.BOLD)
                        .setBorder(BorderFactory.from().allThin().toBorder()));

        schreibeSpielZeileR1(xSheet, basisZeile,
                I18n.get("poule.vorrunde.spiel.1"),
                teams.get(0).getNr(), teams.get(1).getNr(),
                vorrundeStartZeile, uuidIndex);

        schreibeSpielZeileR1(xSheet, basisZeile + 1,
                I18n.get("poule.vorrunde.spiel.2"),
                teams.get(0).getNr(), teams.get(2).getNr(),
                vorrundeStartZeile + 1, uuidIndex);

        schreibeSpielZeileR1(xSheet, basisZeile + 2,
                I18n.get("poule.vorrunde.spiel.3"),
                teams.get(1).getNr(), teams.get(2).getNr(),
                vorrundeStartZeile + 2, uuidIndex);
    }

    private void schreibeSpielZeileR1(XSpreadsheet xSheet, int zeile, String beschreibung,
            int teamANr, int teamBNr, int vorrundeZeile, MeldelisteUuidIndex uuidIndex) throws GenerateException {

        // Bahn-Spalte: nur in Spielplan-Sheets (zeigeBahnSpalte()), dann leer (manuelle Eintragung)

        getSheetHelper().setStringValueInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_BESCHR, zeile), beschreibung));

        // Nr-Zellen der ersten Runde tragen die UUID des Teams und zeigen dessen aktuelle Nummer. Namen,
        // Sieger-/Verlierer-Formeln und Leser arbeiten mit dieser Anzeige; eine geänderte Teamnummer ändert
        // daher nicht die Zuordnung.
        String nrBereich = MeldeListeHelper.nrBereichMeldeliste();
        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet, Position.from(SPALTE_TEAM_A_NR, zeile),
                uuidIndex.uuidSchluessel(teamANr).nrAnzeige(nrBereich)));

        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet,
                Position.from(SPALTE_TEAM_A_NAME, zeile),
                vlookupDirekt(Position.from(SPALTE_TEAM_A_NR, zeile).getAddress())));

        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet, Position.from(SPALTE_TEAM_B_NR, zeile),
                uuidIndex.uuidSchluessel(teamBNr).nrAnzeige(nrBereich)));

        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet,
                Position.from(SPALTE_TEAM_B_NAME, zeile),
                vlookupDirekt(Position.from(SPALTE_TEAM_B_NR, zeile).getAddress())));

        // Früh prüfen, ob eine der gerade geschriebenen Team-Namen-Formeln (z.B. wegen einer
        // nicht auflösbaren PTM.ALG.*-Add-in-Funktion) einen Berechnungsfehler liefert, statt
        // das erst als schwer verständlichen Folgefehler an anderer Stelle auffallen zu lassen.
        getSheetHelper().pruefeBereichAufFormelFehler(xSheet,
                RangePosition.from(SPALTE_TEAM_A_NAME, zeile, SPALTE_TEAM_B_NAME, zeile));

        schreibeErgZellen(xSheet, zeile, vorrundeZeile);

        if (schreibeFehlerSpalte()) {
            schreibeFehlerFormel(xSheet, zeile, false);
        }
    }

    private void schreibeSpielZeileFormula(XSpreadsheet xSheet, int zeile, String beschreibung,
            String teamAFormel, String teamBFormel, int vorrundeZeile) throws GenerateException {

        // Bahn-Spalte: nur in Spielplan-Sheets (zeigeBahnSpalte()), dann leer (manuelle Eintragung)

        getSheetHelper().setStringValueInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_BESCHR, zeile), beschreibung));

        getSheetHelper().setFormulaInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_TEAM_A_NR, zeile), teamAFormel));

        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet,
                Position.from(SPALTE_TEAM_A_NAME, zeile),
                vlookupMitGuard(Position.from(SPALTE_TEAM_A_NR, zeile).getAddress())));

        getSheetHelper().setFormulaInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_TEAM_B_NR, zeile), teamBFormel));

        getSheetHelper().setFormulaInCell(StringCellValue.from(xSheet,
                Position.from(SPALTE_TEAM_B_NAME, zeile),
                vlookupMitGuard(Position.from(SPALTE_TEAM_B_NR, zeile).getAddress())));

        // Früh prüfen, ob eine der gerade geschriebenen Team-Namen-Formeln (z.B. wegen einer
        // nicht auflösbaren PTM.ALG.*-Add-in-Funktion) einen Berechnungsfehler liefert, statt
        // das erst als schwer verständlichen Folgefehler an anderer Stelle auffallen zu lassen.
        getSheetHelper().pruefeBereichAufFormelFehler(xSheet,
                RangePosition.from(SPALTE_TEAM_A_NAME, zeile, SPALTE_TEAM_B_NAME, zeile));

        schreibeErgZellen(xSheet, zeile, vorrundeZeile);

        if (schreibeFehlerSpalte()) {
            schreibeFehlerFormel(xSheet, zeile, true);
        }
    }

    /**
     * Schreibt die ERG-Zellen A und B.
     * Im Vorrunde-Sheet bleiben sie leer (manuelle Eintragung).
     * In Spielplan-Sheets werden Formeln eingetragen, die auf die entsprechenden
     * Zellen im Vorrunde-Sheet verweisen.
     */
    private void schreibeErgZellen(XSpreadsheet xSheet, int zeile, int vorrundeZeile)
            throws GenerateException {
        if (!verknuepfeMitVorrunde()) {
            return;
        }
        getSheetHelper().setFormulaInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_ERG_A, zeile),
                        vorrundeZellRef(SPALTE_ERG_A, vorrundeZeile)));
        getSheetHelper().setFormulaInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_ERG_B, zeile),
                        vorrundeZellRef(SPALTE_ERG_B, vorrundeZeile)));
    }

    /**
     * Erstellt einen absoluten Zellverweis auf das Poule-Vorrunde-Sheet.
     * Beispiel: {@code $'Poule Vorrunde'.$H$3}
     */
    private String vorrundeZellRef(int spalte, int zeile) {
        return "$'" + SheetNamen.pouleVorrunde() + "'.$" + (char) ('A' + spalte) + "$" + (zeile + 1);
    }

    // ---------------------------------------------------------------
    // Formel-Hilfsmethoden
    // ---------------------------------------------------------------

    /**
     * Formel: Teamnummer des Siegers in {@code refZeile} (höhere Punktzahl).
     */
    protected String siegerFormel(int refZeile) {
        var ergA = Position.from(SPALTE_ERG_A, refZeile).getAddress();
        var ergB = Position.from(SPALTE_ERG_B, refZeile).getAddress();
        var teamA = Position.from(SPALTE_TEAM_A_NR, refZeile).getAddress();
        var teamB = Position.from(SPALTE_TEAM_B_NR, refZeile).getAddress();
        return "IF(AND(ISNUMBER(" + ergA + ");ISNUMBER(" + ergB + "));"
                + "IF(" + ergA + ">" + ergB + ";" + teamA + ";" + teamB + ");\"\")";
    }

    /**
     * Formel: Teamnummer des Verlierers in {@code refZeile} (niedrigere Punktzahl).
     */
    protected String verliererFormel(int refZeile) {
        var ergA = Position.from(SPALTE_ERG_A, refZeile).getAddress();
        var ergB = Position.from(SPALTE_ERG_B, refZeile).getAddress();
        var teamA = Position.from(SPALTE_TEAM_A_NR, refZeile).getAddress();
        var teamB = Position.from(SPALTE_TEAM_B_NR, refZeile).getAddress();
        return "IF(AND(ISNUMBER(" + ergA + ");ISNUMBER(" + ergB + "));"
                + "IF(" + ergA + "<" + ergB + ";" + teamA + ";" + teamB + ");\"\")";
    }

    /**
     * Direkte VLOOKUP-Formel (R1: Team-Nr ist garantiert eine Zahl).
     */
    private String vlookupDirekt(String nrAdresse) {
        return TeamAnzeigeHelper.formel(nrAdresse, konfigurationSheet.getSpielplanTeamAnzeige(),
                konfigurationSheet.isMeldeListeTeamnameAnzeigen(),
                konfigurationSheet.getMeldeListeFormation(),
                konfigurationSheet.isMeldeListeVereinsnameAnzeigen());
    }

    /**
     * VLOOKUP mit ISNUMBER-Guard (R2/R3: Team-Nr ist eine Formel, die "" liefern kann).
     */
    private String vlookupMitGuard(String nrAdresse) {
        return "IF(ISNUMBER(" + nrAdresse + ");" + vlookupDirekt(nrAdresse) + ";\"\")";
    }

    /**
     * Schreibt die Validierungs-Fehlerformel in die FEHLER-Spalte.
     *
     * @param mitTeamGuard true für R2/R3-Zeilen, bei denen die Team-Nr eine Formel ist
     */
    private void schreibeFehlerFormel(XSpreadsheet xSheet, int zeile, boolean mitTeamGuard)
            throws GenerateException {
        var ergA = Position.from(SPALTE_ERG_A, zeile).getAddress();
        var ergB = Position.from(SPALTE_ERG_B, zeile).getAddress();
        var leer = "AND(ISBLANK(" + ergA + ");ISBLANK(" + ergB + "))";
        var gueltig = "AND(" + ergA + "<14;" + ergB + "<14;" + ergA + ">-1;" + ergB + ">-1;" + ergA + "<>" + ergB + ")";
        var fehlerText = "\"" + I18n.get("poule.vorrunde.fehler.formel") + "\"";

        String formel;
        if (mitTeamGuard) {
            var teamA = Position.from(SPALTE_TEAM_A_NR, zeile).getAddress();
            var teamB = Position.from(SPALTE_TEAM_B_NR, zeile).getAddress();
            formel = "IF(OR(NOT(ISNUMBER(" + teamA + "));NOT(ISNUMBER(" + teamB + ")));\"\";IF("
                    + leer + ";\"\";IF(" + gueltig + ";\"\";" + fehlerText + ")))";
        } else {
            formel = "IF(" + leer + ";\"\";IF(" + gueltig + ";\"\";" + fehlerText + "))";
        }

        getSheetHelper().setFormulaInCell(
                StringCellValue.from(xSheet, Position.from(SPALTE_FEHLER, zeile), formel)
                        .setCharColor(ColorHelper.CHAR_COLOR_RED)
                        .setCharWeight(FontWeight.BOLD)
                        .setHoriJustify(CellHoriJustify.CENTER));
    }

    // ---------------------------------------------------------------
    // Formatierung
    // ---------------------------------------------------------------

    protected void formatierungDurchfuehren(XSpreadsheet xSheet, int letzteDatenZeile) throws GenerateException {
        var datenRange = RangePosition.from(SPALTE_BAHN, ERSTE_DATEN_ZEILE, letzeSpalte(), letzteDatenZeile);

        getSheetHelper().setPropertiesInRange(xSheet, datenRange,
                CellProperties.from().setBorder(BorderFactory.from().allThin().toBorder()));


        int geradeColor = konfigurationSheet.getMeldeListeHintergrundFarbeGerade();
        int unGeradeColor = konfigurationSheet.getMeldeListeHintergrundFarbeUnGerade();
        var zebraRange = RangePosition.from(SPALTE_BAHN, ERSTE_DATEN_ZEILE, SPALTE_ERG_B, letzteDatenZeile);
        SheetHelper.faerbeZeilenAbwechselnd(this, zebraRange, geradeColor, unGeradeColor);

        var ergebnissRange = RangePosition.from(SPALTE_ERG_A, ERSTE_DATEN_ZEILE, SPALTE_ERG_B, letzteDatenZeile);
        var spielrundeHelper = new SpielrundeHelper(this,
                new SpielrundeHintergrundFarbeGeradeStyle(geradeColor),
                new SpielrundeHintergrundFarbeUnGeradeStyle(unGeradeColor));
        spielrundeHelper.formatiereErgebnissRange(this, ergebnissRange, SPALTE_ERG_A);
        if (!verknuepfeMitVorrunde()) {
            EditierbaresZelleFormatHelper.anwenden(this, ergebnissRange);
        }
    }

    protected void schreibePouleBlockTrenner(XSpreadsheet xSheet, int letzteZeile) throws GenerateException {
        var dickerRahmenUnten = BorderFactory.from().boldLn().forBottom().toBorder();
        getSheetHelper().setPropertiesInRange(xSheet,
                RangePosition.from(SPALTE_BAHN, letzteZeile, letzeSpalte(), letzteZeile),
                CellProperties.from().setBorder(dickerRahmenUnten));
        var dickerRahmenOben = BorderFactory.from().boldLn().forTop().toBorder();
        getSheetHelper().setPropertiesInRange(xSheet,
                RangePosition.from(SPALTE_BAHN, letzteZeile + 1, letzeSpalte(), letzteZeile + 1),
                CellProperties.from().setBorder(dickerRahmenOben));
    }

    protected void printBereichSetzen(XSpreadsheet xSheet, int letzteDatenZeile) throws GenerateException {
        PrintArea.from(xSheet, getWorkingSpreadsheet())
                .setPrintArea(RangePosition.from(
                        Position.from(SPALTE_BAHN, 0),
                        Position.from(letzeSpalte(), letzteDatenZeile)));
        SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(this, xSheet, getWorkingSpreadsheet());
    }
}
