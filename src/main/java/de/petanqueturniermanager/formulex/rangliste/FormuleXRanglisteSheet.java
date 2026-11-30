/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.rangliste;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.algorithmen.formulex.FormuleX;
import de.petanqueturniermanager.algorithmen.formulex.FormuleXRanglisteRechner;
import de.petanqueturniermanager.algorithmen.formulex.FormuleXTeamErgebnis;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXKonfigurationSheet;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetUpdate;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXAbstractSpielrundeSheet;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.ColumnProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.rangliste.IRangliste;
import de.petanqueturniermanager.helper.rangliste.RangListeSorter;
import de.petanqueturniermanager.helper.rangliste.RangListeSpalte;
import de.petanqueturniermanager.helper.sheetsync.EingabeSignatur;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncSignaturStore;
import de.petanqueturniermanager.helper.rangliste.SignaturQuellen;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RundenWertungHelper;
import de.petanqueturniermanager.helper.sheet.RanglisteGeradeUngeradeFormatHelper;
import de.petanqueturniermanager.helper.sheet.SheetFreeze;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.helper.sheet.search.RangeSearchHelper;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.supermelee.SpielRundeNr;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeKonstanten;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeigeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.meldeliste.WertungsTeilnehmer;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;

/**
 * Erstellt die Rangliste für das Formule X Turniersystem.
 * <p>
 * Liest alle vorhandenen Spielrunden-Sheets ein und berechnet Wertung,
 * Siege, Punkte und Differenz. Sortierreihenfolge siehe
 * {@link de.petanqueturniermanager.algorithmen.formulex.FormuleXRanglisteRechner}.
 */
public class FormuleXRanglisteSheet extends SheetRunner implements IRangliste, ISheet {

    private static final Logger LOGGER = LogManager.getLogger(FormuleXRanglisteSheet.class);

    public static final int HEADER_ZEILE      = 0;
    public static final int ZWEITE_HEADER_ZEILE = 1;
    public static final int ERSTE_DATEN_ZEILE = 2;

    public static final int TEAM_NR_SPALTE      = 0; // A
    public static final int TEAM_NAME_SPALTE    = 1; // B
    public static final int PLATZ_SPALTE        = 2; // C
    public static final int SIEGE_SPALTE        = 3; // D
    public static final int WERTUNG_SPALTE      = 4; // E
    public static final int PUNKTE_PLUS_SPALTE  = 5; // F
    public static final int PUNKTE_MINUS_SPALTE = 6; // G
    public static final int PUNKTE_DIFF_SPALTE  = 7; // H
    public static final int VALIDATE_SPALTE     = PUNKTE_DIFF_SPALTE + 1; // I (versteckt)

    private static final int COL_WIDTH_NR   = 800;
    private static final int COL_WIDTH_NAME = 7000;
    private static final int COL_WIDTH_DATA = 1600;

    private final FormuleXKonfigurationSheet konfigurationSheet;
    private final RangListeSorter rangListeSorter;

    public FormuleXRanglisteSheet(WorkingSpreadsheet workingSpreadsheet) {
        super(workingSpreadsheet, TurnierSystem.FORMULEX);
        konfigurationSheet = new FormuleXKonfigurationSheet(workingSpreadsheet);
        rangListeSorter = new RangListeSorter(this);
    }

    @Override
    public FormuleXKonfigurationSheet getKonfigurationSheet() {
        return konfigurationSheet;
    }

    @Override
    public XSpreadsheet getXSpreadSheet() throws GenerateException {
        return SheetMetadataHelper.findeSheetUndHeile(
                getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE,
                SheetNamen.rangliste());
    }

    @Override
    public TurnierSheet getTurnierSheet() throws GenerateException {
        return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
    }

    @Override
    public void doRun() throws GenerateException {
        doRunIntern();
    }

    private void doRunIntern() throws GenerateException {
        LOGGER.debug("doRunIntern START – Thread='{}'", Thread.currentThread().getName());
        processBoxinfo("processbox.rangliste.einfuegen");

        NewSheet.from(this, SheetNamen.rangliste(), SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE)
                .pos(DefaultSheetPos.SCHWEIZER_ENDRANGLISTE)
                .forceCreate()
                .hideGrid()
                .tabColor(konfigurationSheet.getRanglisteTabFarbe())
                .create();

        XSpreadsheet sheet = getXSpreadSheet();
        if (sheet == null) {
            return;
        }

        FormuleXMeldeListeSheetUpdate meldeliste = new FormuleXMeldeListeSheetUpdate(getWorkingSpreadsheet());
        RanglistenDaten daten = leseRanglistenDaten(meldeliste);
        if (daten.ergebnisse().isEmpty()) {
            processBoxinfo("processbox.abbruch");
            return;
        }

        insertHeader(sheet);
        berechnungUndSchreiben(sheet, meldeliste, daten);

        if (SheetRunner.isRunning()) {
            getSheetHelper().setActiveSheet(sheet);
            SheetRunner.unterdrückeNaechstesSelectionChange();
            SheetFreeze.from(getTurnierSheet()).anzZeilen(ERSTE_DATEN_ZEILE).anzSpalten(3).doFreeze();
        }
        SheetSyncSignaturStore.commitVollaufbau(
                getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE,
                new EingabeSignatur(SignaturQuellen::fuerFormuleX));
        LOGGER.debug("doRunIntern ENDE – Thread='{}'", Thread.currentThread().getName());
    }

    /**
     * Ergebnisse der Teams, die in der Rangliste stehen.
     *
     * @param ergebnisse Ergebnisse der gelisteten Teams (siehe {@link WertungsTeilnehmer#gelistet})
     */
    protected record RanglistenDaten(List<FormuleXTeamErgebnis> ergebnisse) {

        protected RanglistenDaten {
            ergebnisse = List.copyOf(ergebnisse);
        }
    }

    /**
     * Liest die Spielrunden über alle Meldungen, unabhängig vom Aktiv-Wert: Ein ausgestiegenes Team (Aktiv 2) und
     * ebenso ein Team, dessen Aktiv-Zelle nach gespielten Partien geleert wurde, bleibt mit seinem bisherigen Ergebnis
     * stehen, und seine Gegner behalten ihre Punkte. Nur die Rundenerzeugung lost ausschließlich aktive Teams aus.
     */
    protected RanglistenDaten leseRanglistenDaten(FormuleXMeldeListeSheetUpdate meldeliste) throws GenerateException {
        int bisSpielrunde = konfigurationSheet.getAktiveSpielRunde().getNr();
        Set<Integer> teamsMitPartie = new HashSet<>();
        List<FormuleXTeamErgebnis> alleErgebnisse = leseAlleRunden(meldeliste.getAlleMeldungen(), bisSpielrunde,
                teamsMitPartie);
        Set<Integer> gelistet = WertungsTeilnehmer.gelistet(meldeliste.getAktiveUndAusgesetztMeldungen(),
                teamsMitPartie);
        return new RanglistenDaten(
                alleErgebnisse.stream().filter(erg -> gelistet.contains(erg.teamNr())).toList());
    }

    /**
     * Berechnet alle Ranglisten-Daten aus den Spielrunden und schreibt sie ins Sheet.
     * Wird sowohl vom vollständigen Neuaufbau als auch vom inkrementellen Update verwendet.
     */
    protected void berechnungUndSchreiben(XSpreadsheet sheet, FormuleXMeldeListeSheetUpdate meldeliste,
            RanglistenDaten daten) throws GenerateException {
        LOGGER.debug("berechnungUndSchreiben – {} Teams, Thread='{}'",
                daten.ergebnisse().size(), Thread.currentThread().getName());

        List<FormuleXTeamErgebnis> sortiert = new FormuleXRanglisteRechner().sortiere(daten.ergebnisse());

        Map<Integer, String> teamNrZuName = leseTeamnamen(meldeliste);
        insertDatenAlsWerte(sheet, sortiert, teamNrZuName);
        getSheetHelper().setOptimaleBreitePlusMarge(sheet, TEAM_NR_SPALTE, SheetHelper.OPTIMALE_BREITE_MARGE);

        if (!sortiert.isEmpty()) {
            new RangListeSpalte(PLATZ_SPALTE, this).upDateRanglisteSpalte();
            getRangListeSorter().insertSortValidateSpalte(true);

            int letzteZeilePlatz = ERSTE_DATEN_ZEILE + sortiert.size() - 1;
            getSheetHelper().setPropertiesInRange(sheet,
                    RangePosition.from(PLATZ_SPALTE, ERSTE_DATEN_ZEILE, PLATZ_SPALTE, letzteZeilePlatz),
                    CellProperties.from()
                            .margin(MeldeListeKonstanten.CELL_MARGIN)
                            .setBorder(BorderFactory.from().allThin().boldLn().forTop().forRight().toBorder())
                            .setCharWeight(com.sun.star.awt.FontWeight.BOLD));
        }

        if (!sortiert.isEmpty()) {
            int letzteZeile = ERSTE_DATEN_ZEILE + sortiert.size() - 1;
            RangePosition datenRange = RangePosition.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE,
                    PUNKTE_DIFF_SPALTE, letzteZeile);
            RanglisteGeradeUngeradeFormatHelper.from(this, datenRange)
                    .geradeFarbe(konfigurationSheet.getRanglisteHintergrundFarbeGerade())
                    .ungeradeFarbe(konfigurationSheet.getRanglisteHintergrundFarbeUnGerade())
                    .validateSpalte(validateSpalte())
                    .apply();
        }

        int letzteZeile;
        if (sortiert.isEmpty()) {
            letzteZeile = ZWEITE_HEADER_ZEILE;
        } else {
            insertFooter(sheet, sortiert.size());
            letzteZeile = ERSTE_DATEN_ZEILE + sortiert.size() + 1;
        }
        setzeDruckbereich(sheet, letzteZeile);
        getxCalculatable().calculateAll();
    }

    /**
     * Indizes in das per-Team Statistik-Array {@code stats}:
     * <ul>
     *   <li>{@link #STATS_EIGENE} – Summe eigene Punkte über alle Runden</li>
     *   <li>{@link #STATS_KASSIERT} – Summe kassierte Punkte über alle Runden</li>
     *   <li>{@link #STATS_SIEGE} – Anzahl Siege (inkl. Freilose)</li>
     *   <li>{@link #STATS_WERTUNG} – kumulierte Formule-X-Wertung, spielweise aufsummiert</li>
     * </ul>
     */
    private static final int STATS_EIGENE = 0;
    private static final int STATS_KASSIERT = 1;
    private static final int STATS_SIEGE = 2;
    private static final int STATS_WERTUNG = 3;
    private static final int STATS_LEN = 4;

    private List<FormuleXTeamErgebnis> leseAlleRunden(TeamMeldungen meldungen, int bisSpielrunde,
            Set<Integer> teamsMitPartie) throws GenerateException {
        Map<Integer, int[]> statsMap = new HashMap<>();
        Map<Integer, List<FormuleXTeamErgebnis.SpielErgebnisGegen>> spielErgebnisseMap = new HashMap<>();

        for (Team team : meldungen.teams()) {
            statsMap.put(team.getNr(), new int[STATS_LEN]);
            spielErgebnisseMap.put(team.getNr(), new ArrayList<>());
        }

        var formuleX = new FormuleX();
        int siegaufschlag = formuleX.getSiegaufschlag(bisSpielrunde);
        int freilosWertung = formuleX.getFreilosWertung(bisSpielrunde, getKonfigurationSheet().getFreilosPunkte());
        var xDoc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
        for (int runde = 1; runde <= bisSpielrunde; runde++) {
            SheetRunner.testDoCancelTask();
            String rundenSchluessel = SheetMetadataHelper.schluesselFormuleXSpielrunde(runde);
            XSpreadsheet rundeSheet = SheetMetadataHelper.findeSheetUndHeile(xDoc,
                    rundenSchluessel, SpielRundeNr.from(runde).getNr() + ". Spielrunde");
            if (rundeSheet == null) {
                LOGGER.debug("leseAlleRunden: Runde {} – Sheet nicht gefunden, übersprungen", runde);
                continue;
            }
            if (RundenWertungHelper.istNichtGewertet(xDoc, rundeSheet, rundenSchluessel)) {
                LOGGER.debug("leseAlleRunden: Runde {} – nicht gewertet, übersprungen", runde);
                continue;
            }
            leseRundeEin(rundeSheet, meldungen, teamsMitPartie, statsMap, spielErgebnisseMap, siegaufschlag,
                    freilosWertung);
        }

        List<FormuleXTeamErgebnis> ergebnisse = new ArrayList<>();
        for (Team team : meldungen.teams()) {
            int[] stats = statsMap.getOrDefault(team.getNr(), new int[STATS_LEN]);
            List<FormuleXTeamErgebnis.SpielErgebnisGegen> spielErgebnisse =
                    spielErgebnisseMap.getOrDefault(team.getNr(), List.of());
            ergebnisse.add(new FormuleXTeamErgebnis(team.getNr(), stats[STATS_SIEGE], stats[STATS_WERTUNG],
                    stats[STATS_EIGENE] - stats[STATS_KASSIERT], stats[STATS_EIGENE], spielErgebnisse));
        }
        return ergebnisse;
    }

    private void leseRundeEin(XSpreadsheet rundeSheet, TeamMeldungen meldungen, Set<Integer> teamsMitPartie,
            Map<Integer, int[]> statsMap, Map<Integer, List<FormuleXTeamErgebnis.SpielErgebnisGegen>> spielErgebnisseMap,
            int siegaufschlag, int freilosWertung) throws GenerateException {
        var readRange = RangePosition.from(
                FormuleXAbstractSpielrundeSheet.TEAM_A_SPALTE,
                FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE,
                FormuleXAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE,
                FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + 999);
        var rowsData = RangeHelper
                .from(rundeSheet, getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), readRange)
                .getDataFromRange();

        for (var row : rowsData) {
            if (row.size() < 2) {
                break;
            }
            int nrA = row.get(0).getIntVal(0);
            if (nrA <= 0) {
                break;
            }
            if (meldungen.getTeam(nrA) == null) {
                continue; // Meldung gelöscht
            }
            teamsMitPartie.add(nrA);

            int nrB = row.get(1).getIntVal(0);
            if (nrB <= 0) {
                int[] s = statsMap.computeIfAbsent(nrA, k -> new int[STATS_LEN]);
                s[STATS_SIEGE]++; // Freilos zählt als Sieg (Doku 4.2)
                s[STATS_WERTUNG] += freilosWertung;
                continue;
            }
            if (meldungen.getTeam(nrB) == null) {
                continue; // Meldung gelöscht
            }
            teamsMitPartie.add(nrB);

            int ergA = (row.size() > 2) ? row.get(2).getIntVal(0) : 0;
            int ergB = (row.size() > 3) ? row.get(3).getIntVal(0) : 0;

            if (ergA > 0 || ergB > 0) {
                int[] sA = statsMap.computeIfAbsent(nrA, k -> new int[STATS_LEN]);
                int[] sB = statsMap.computeIfAbsent(nrB, k -> new int[STATS_LEN]);
                sA[STATS_EIGENE] += ergA;
                sA[STATS_KASSIERT] += ergB;
                sB[STATS_EIGENE] += ergB;
                sB[STATS_KASSIERT] += ergA;
                spielErgebnisseMap.computeIfAbsent(nrA, k -> new ArrayList<>())
                        .add(new FormuleXTeamErgebnis.SpielErgebnisGegen(nrB, ergA, ergB));
                spielErgebnisseMap.computeIfAbsent(nrB, k -> new ArrayList<>())
                        .add(new FormuleXTeamErgebnis.SpielErgebnisGegen(nrA, ergB, ergA));
                if (ergA > ergB) {
                    sA[STATS_SIEGE]++;
                    sA[STATS_WERTUNG] += siegaufschlag + ergA + (ergA - ergB);
                    sB[STATS_WERTUNG] += ergB;
                } else if (ergB > ergA) {
                    sB[STATS_SIEGE]++;
                    sB[STATS_WERTUNG] += siegaufschlag + ergB + (ergB - ergA);
                    sA[STATS_WERTUNG] += ergA;
                } else {
                    // Unentschieden: kein Sieg, beide bekommen Verlierer-Formel (= eigene Punkte)
                    sA[STATS_WERTUNG] += ergA;
                    sB[STATS_WERTUNG] += ergB;
                }
            }
        }
    }

    private Map<Integer, String> leseTeamnamen(FormuleXMeldeListeSheetUpdate meldeliste) throws GenerateException {
        Map<Integer, String> result = new HashMap<>();
        TeamAnzeige anzeige = konfigurationSheet.getRanglisteTeamAnzeige();
        if (anzeige == TeamAnzeige.NR) {
            return result;
        }
        XSpreadsheet mlSheet = meldeliste.getXSpreadSheet();
        if (mlSheet == null) {
            return result;
        }

        XSpreadsheetDocument doc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
        int nrSpalte    = meldeliste.getNrSpalte();
        int ersteZeile  = meldeliste.getErsteDatenZeile();

        if (anzeige == TeamAnzeige.NAME) {
            int nameSpalte = meldeliste.getTeamnameSpalte();
            int maxSpalte  = Math.max(nrSpalte, nameSpalte);
            var data = RangeHelper
                    .from(mlSheet, doc, RangePosition.from(0, ersteZeile, maxSpalte, ersteZeile + 999))
                    .getDataFromRange();
            for (RowData row : data) {
                if (row.size() <= nrSpalte) {
                    break;
                }
                int nr = row.get(nrSpalte).getIntVal(0);
                if (nr <= 0) {
                    break;
                }
                String name = nameSpalte < row.size() ? row.get(nameSpalte).getStringVal() : null;
                result.put(nr, name != null ? name.trim() : "");
            }
        } else {
            int anzSpieler = konfigurationSheet.getMeldeListeFormation().getAnzSpieler();
            int[] vorSpalten  = new int[anzSpieler];
            int[] nachSpalten = new int[anzSpieler];
            int maxSpalte = nrSpalte;
            for (int s = 0; s < anzSpieler; s++) {
                vorSpalten[s]  = meldeliste.getVornameSpalte(s);
                nachSpalten[s] = meldeliste.getNachnameSpalte(s);
                maxSpalte = Math.max(maxSpalte, Math.max(vorSpalten[s], nachSpalten[s]));
            }
            var data = RangeHelper
                    .from(mlSheet, doc, RangePosition.from(0, ersteZeile, maxSpalte, ersteZeile + 999))
                    .getDataFromRange();
            for (RowData row : data) {
                if (row.size() <= nrSpalte) {
                    break;
                }
                int nr = row.get(nrSpalte).getIntVal(0);
                if (nr <= 0) {
                    break;
                }
                var sb = new StringBuilder();
                for (int s = 0; s < anzSpieler; s++) {
                    String vn = vorSpalten[s]  < row.size() ? row.get(vorSpalten[s]).getStringVal()  : null;
                    String nn = nachSpalten[s] < row.size() ? row.get(nachSpalten[s]).getStringVal() : null;
                    String spielerName = erstelleSpielerName(vn, nn);
                    if (!spielerName.isEmpty()) {
                        if (sb.length() > 0) {
                            sb.append(" / ");
                        }
                        sb.append(spielerName);
                    }
                }
                result.put(nr, sb.toString());
            }
        }
        return result;
    }

    private static String erstelleSpielerName(String vorname, String nachname) {
        String vn = vorname  != null ? vorname.trim()  : "";
        String nn = nachname != null ? nachname.trim() : "";
        if (vn.isEmpty() && nn.isEmpty()) {
            return "";
        }
        if (vn.isEmpty()) {
            return nn;
        }
        if (nn.isEmpty()) {
            return vn;
        }
        return vn + " " + nn;
    }

    /**
     * Zweizeiliger Header analog zum Schweizer System: Nr/Team/Platz/Siege/Wertung
     * überspannen beide Header-Zeilen vertikal, die drei Punkte-Spalten (+/-/Δ) bilden
     * eine horizontal zusammengeführte Gruppe "Punkte" in Zeile 1 mit Sub-Headern in Zeile 2.
     */
    private void insertHeader(XSpreadsheet sheet) throws GenerateException {
        Integer headerColor = konfigurationSheet.getRanglisteHeaderFarbe();
        TeamAnzeige teamAnzeige = konfigurationSheet.getRanglisteTeamAnzeige();

        int[][] spaltenBreiten = {
                { TEAM_NAME_SPALTE,    COL_WIDTH_NAME  },
                { PLATZ_SPALTE,        COL_WIDTH_NR   },
                { SIEGE_SPALTE,        COL_WIDTH_DATA  },
                { WERTUNG_SPALTE,      COL_WIDTH_DATA  },
                { PUNKTE_PLUS_SPALTE,  COL_WIDTH_DATA  },
                { PUNKTE_MINUS_SPALTE, COL_WIDTH_DATA  },
                { PUNKTE_DIFF_SPALTE,  COL_WIDTH_DATA  },
        };
        for (int[] sw : spaltenBreiten) {
            getSheetHelper().setColumnProperties(sheet, sw[0],
                    ColumnProperties.from().setWidth(sw[1])
                            .setHoriJustify(CellHoriJustify.CENTER).setVertJustify(CellVertJustify2.CENTER));
        }
        getSheetHelper().setColumnVisible(sheet, TEAM_NAME_SPALTE, !teamAnzeige.istNummer());

        // ── Zeile 1+2: Einzel-Spalten, vertikal zusammengeführt ─────────────────
        // headerCellProps wird von allen Spalten geteilt (setCellProperties() weist die
        // Referenz zu, mutiert also dasselbe Objekt) – Sonderformatierungen wie Rotate90
        // dürfen deshalb NIE direkt darauf gesetzt werden, sonst "brennen" sie in alle
        // nachfolgend verarbeiteten Spalten ein (siehe Platz-Spalte weiter unten).
        String[] texte = {
                I18n.get("column.header.nr"),
                I18n.get(TeamAnzeigeHelper.headerI18nKey(teamAnzeige)),
                I18n.get("column.header.siege"),
                I18n.get("formulex.rangliste.spalte.wertung"),
        };
        int[] spalten = {
                TEAM_NR_SPALTE, TEAM_NAME_SPALTE, SIEGE_SPALTE, WERTUNG_SPALTE,
        };

        var headerCellProps = CellProperties.from()
                .setBorder(BorderFactory.from().allThin().boldLn().forBottom().toBorder())
                .setCellBackColor(headerColor)
                .margin(MeldeListeKonstanten.CELL_MARGIN);
        for (int i = 0; i < spalten.length; i++) {
            getSheetHelper().setStringValueInCell(StringCellValue
                    .from(sheet, Position.from(spalten[i], HEADER_ZEILE), texte[i])
                    .setCellProperties(headerCellProps)
                    .setHoriJustify(CellHoriJustify.CENTER)
                    .setVertJustify(CellVertJustify2.CENTER)
                    .setEndPosMergeZeilePlus(1)
                    .setShrinkToFit(true));
        }

        // Platz-Spalte: eigenes CellProperties-Objekt (siehe Kommentar oben), hochkant + fett.
        getSheetHelper().setStringValueInCell(StringCellValue
                .from(sheet, Position.from(PLATZ_SPALTE, HEADER_ZEILE), I18n.get("column.header.platz"))
                .setCellProperties(CellProperties.from()
                        .setBorder(BorderFactory.from().allThin().boldLn().forBottom().toBorder())
                        .setCellBackColor(headerColor)
                        .margin(MeldeListeKonstanten.CELL_MARGIN))
                .setHoriJustify(CellHoriJustify.CENTER)
                .setVertJustify(CellVertJustify2.CENTER)
                .setEndPosMergeZeilePlus(1)
                .setShrinkToFit(true)
                .setRotate90()
                .setCharWeight(com.sun.star.awt.FontWeight.BOLD));

        // ── Zeile 1: "Punkte" horizontal über 3 Spalten zusammengeführt ─────────
        getSheetHelper().setStringValueInCell(StringCellValue
                .from(sheet, Position.from(PUNKTE_PLUS_SPALTE, HEADER_ZEILE), I18n.get("column.header.punkte"))
                .setCellBackColor(headerColor)
                .setBorder(BorderFactory.from().allThin().toBorder())
                .setHoriJustify(CellHoriJustify.CENTER)
                .setEndPosMergeSpalte(PUNKTE_DIFF_SPALTE)
                .setShrinkToFit(true));

        // ── Zeile 2: Sub-Header für die Punkte-Spalten ──────────────────────────
        String[] subTexte = {
                I18n.get("schweizer.rangliste.spalte.punkte.plus"),
                I18n.get("schweizer.rangliste.spalte.punkte.minus"),
                I18n.get("schweizer.rangliste.spalte.punkte.differenz"),
        };
        int[] subCols = { PUNKTE_PLUS_SPALTE, PUNKTE_MINUS_SPALTE, PUNKTE_DIFF_SPALTE };
        for (int i = 0; i < subCols.length; i++) {
            getSheetHelper().setStringValueInCell(StringCellValue
                    .from(sheet, Position.from(subCols[i], ZWEITE_HEADER_ZEILE), subTexte[i])
                    .setCellBackColor(headerColor)
                    .setBorder(BorderFactory.from().allThin().boldLn().forBottom().toBorder())
                    .setHoriJustify(CellHoriJustify.CENTER)
                    .setVertJustify(CellVertJustify2.CENTER)
                    .setShrinkToFit(true));
        }
    }

    private void insertDatenAlsWerte(XSpreadsheet sheet, List<FormuleXTeamErgebnis> sortiert,
            Map<Integer, String> teamNrZuName) throws GenerateException {
        if (sortiert.isEmpty()) {
            return;
        }

        int letzteZeile = ERSTE_DATEN_ZEILE + sortiert.size() - 1;

        RangeData block1 = new RangeData();
        for (FormuleXTeamErgebnis erg : sortiert) {
            RowData row = block1.addNewRow();
            row.newInt(erg.teamNr());
            row.newString(teamNrZuName.getOrDefault(erg.teamNr(), ""));
        }
        RangeHelper.from(this,
                block1.getRangePosition(Position.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE)))
                .setDataInRange(block1);

        RangeData block2 = new RangeData();
        for (FormuleXTeamErgebnis erg : sortiert) {
            RowData row = block2.addNewRow();
            row.newInt(erg.siege());
            row.newInt(erg.wertung());
            row.newInt(erg.eigenePunkte());
            row.newInt(erg.eigenePunkte() - erg.punktedifferenz()); // kassierte Punkte
            row.newInt(erg.punktedifferenz());
        }
        RangeHelper.from(this,
                block2.getRangePosition(Position.from(SIEGE_SPALTE, ERSTE_DATEN_ZEILE)))
                .setDataInRange(block2);

        getSheetHelper().setPropertiesInRange(sheet,
                RangePosition.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE, TEAM_NR_SPALTE, letzteZeile),
                CellProperties.from()
                        .margin(MeldeListeKonstanten.CELL_MARGIN)
                        .setCharColor(ColorHelper.CHAR_COLOR_GRAY_SPIELER_NR)
                        .setBorder(BorderFactory.from().allThin().doubleLn().forRight().toBorder())
                        .centerJustify());

        getSheetHelper().setPropertiesInRange(sheet,
                RangePosition.from(TEAM_NAME_SPALTE, ERSTE_DATEN_ZEILE, TEAM_NAME_SPALTE, letzteZeile),
                CellProperties.from().margin(MeldeListeKonstanten.CELL_MARGIN).setAllThinBorder().setHoriJustify(CellHoriJustify.LEFT));

        getSheetHelper().setPropertiesInRange(sheet,
                RangePosition.from(SIEGE_SPALTE, ERSTE_DATEN_ZEILE, PUNKTE_DIFF_SPALTE, letzteZeile),
                CellProperties.from().margin(MeldeListeKonstanten.CELL_MARGIN).setAllThinBorder().setHoriJustify(CellHoriJustify.CENTER));

        // Nr-Spalte: durchgängig doppelte rechte Linie (Header + Daten)
        getSheetHelper().setPropertiesInRange(sheet,
                RangePosition.from(TEAM_NR_SPALTE, HEADER_ZEILE, TEAM_NR_SPALTE, letzteZeile),
                CellProperties.from().setBorder(BorderFactory.from().doubleLn().forRight().toBorder()));

        // Platz-Spalte: fett + durchgängig dicke rechte Linie (Header + Daten)
        getSheetHelper().setPropertiesInRange(sheet,
                RangePosition.from(PLATZ_SPALTE, HEADER_ZEILE, PLATZ_SPALTE, letzteZeile),
                CellProperties.from()
                        .setCharWeight(com.sun.star.awt.FontWeight.BOLD)
                        .setBorder(BorderFactory.from().boldLn().forRight().toBorder()));
    }

    private void insertFooter(XSpreadsheet sheet, int anzTeams) throws GenerateException {
        processBoxinfo("processbox.fusszeile.einfuegen");
        int footerZeile = ERSTE_DATEN_ZEILE + anzTeams + 1;
        getSheetHelper().setStringValueInCell(StringCellValue
                .from(sheet, Position.from(TEAM_NR_SPALTE, footerZeile),
                        I18n.get("formulex.rangliste.reihenfolge.platzierung"))
                .setHoriJustify(CellHoriJustify.LEFT)
                .setCharHeight(8)
                .setEndPosMergeSpalte(PUNKTE_DIFF_SPALTE));
    }

    private void setzeDruckbereich(XSpreadsheet sheet, int letzteZeile) throws GenerateException {
        PrintArea.from(sheet, getWorkingSpreadsheet())
                .setPrintArea(RangePosition.from(
                        Position.from(TEAM_NR_SPALTE, HEADER_ZEILE),
                        Position.from(PUNKTE_DIFF_SPALTE, letzteZeile)));
    }

    // ── IRangliste ──────────────────────────────────────────────────────────────

    @Override
    public int getErsteDatenZiele() throws GenerateException {
        return ERSTE_DATEN_ZEILE;
    }

    @Override
    public int getErsteSpalte() throws GenerateException {
        return TEAM_NR_SPALTE;
    }

    @Override
    public int getLetzteSpalte() throws GenerateException {
        return PUNKTE_DIFF_SPALTE;
    }

    @Override
    public int getErsteSummeSpalte() throws GenerateException {
        return SIEGE_SPALTE;
    }

    @Override
    public int getManuellSortSpalte() throws GenerateException {
        return -1;
    }

    @Override
    public int validateSpalte() throws GenerateException {
        return VALIDATE_SPALTE;
    }

    @Override
    public void calculateAll() {
        // nicht benötigt
    }

    @Override
    public List<Position> getRanglisteSpalten() throws GenerateException {
        return List.of(
                Position.from(SIEGE_SPALTE, ERSTE_DATEN_ZEILE),
                Position.from(WERTUNG_SPALTE, ERSTE_DATEN_ZEILE),
                Position.from(PUNKTE_DIFF_SPALTE, ERSTE_DATEN_ZEILE),
                Position.from(PUNKTE_PLUS_SPALTE, ERSTE_DATEN_ZEILE));
    }

    @Override
    public int sucheLetzteZeileMitSpielerNummer() throws GenerateException {
        var searchProp = new HashMap<String, Object>();
        searchProp.put(RangeSearchHelper.SEARCH_BACKWARDS, true);
        Position result = RangeSearchHelper
                .from(this, RangePosition.from(TEAM_NR_SPALTE, ERSTE_DATEN_ZEILE, TEAM_NR_SPALTE,
                        ERSTE_DATEN_ZEILE + 999))
                .searchNachRegExprInSpalte("^\\d", searchProp);
        return result != null ? result.getZeile() : ERSTE_DATEN_ZEILE;
    }

    @Override
    public int getLetzteMitDatenZeileInSpielerNrSpalte() throws GenerateException {
        return sucheLetzteZeileMitSpielerNummer();
    }

    protected RangListeSorter getRangListeSorter() {
        return rangListeSorter;
    }
}
