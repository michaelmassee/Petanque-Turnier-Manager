/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_WEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.HORI_JUSTIFY;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.VERT_JUSTIFY;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;
import com.sun.star.table.TableBorder2;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.algorithmen.formulex.FormuleX;
import de.petanqueturniermanager.algorithmen.formulex.FormuleXErgebnis;
import de.petanqueturniermanager.algorithmen.formulex.FormuleXRanglisteRechner;
import de.petanqueturniermanager.algorithmen.formulex.FormuleXTeamErgebnis;
import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.meldeliste.WertungsTeilnehmer;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.BahnBelegung;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisBlattLayout;
import de.petanqueturniermanager.basesheet.spielrunde.IZeitplanSpielrundeSheet;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXKonfigurationSheet;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetUpdate;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RundenWertungHelper;
import de.petanqueturniermanager.helper.sheet.SheetFreeze;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.model.TeamPaarung;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveAusloeser;
import de.petanqueturniermanager.supermelee.SpielRundeNr;

/**
 * Abstrakte Basisklasse für alle Formule X Spielrunden-Sheets.
 * <p>
 * Verwaltet Spaltenstruktur, Sheet-Formatierung und das Einlesen gespielter Runden.
 * Subklassen implementieren die konkrete Spielrunden-Logik (Nächste / Aktualisieren).
 */
public abstract class FormuleXAbstractSpielrundeSheet extends SheetRunner implements IZeitplanSpielrundeSheet, PtmOnlineLiveAusloeser {

    private static final Logger LOGGER = LogManager.getLogger(FormuleXAbstractSpielrundeSheet.class);

    public static final int SHEET_COLOR = SheetTabFarben.SPIELRUNDE;

    public static final int ERSTE_HEADER_ZEILE = 0;
    public static final int ZWEITE_HEADER_ZEILE = ERSTE_HEADER_ZEILE + 1;
    public static final int ERSTE_DATEN_ZEILE = ZWEITE_HEADER_ZEILE + 1;

    public static final int NR_CHARHEIGHT = 18;
    public static final int BAHN_NR_SPALTE = 0;
    /**
     * Anwurf „A“/„B“ je Begegnung ({@link AnwurfSpalte}). Gehört seit 5.40.56 fest zum Layout, bei ausgeschaltetem
     * „Anwurf auslosen“ leer und ausgeblendet; ältere Blätter stellt {@code AnwurfSpalteEinfuegen} um.
     */
    public static final int ANWURF_SPALTE = BAHN_NR_SPALTE + 1;
    public static final int TEAM_A_SPALTE = ANWURF_SPALTE + 1;
    public static final int TEAM_B_SPALTE = TEAM_A_SPALTE + 1;
    public static final int ERG_TEAM_A_SPALTE = TEAM_B_SPALTE + 1;
    public static final int ERG_TEAM_B_SPALTE = ERG_TEAM_A_SPALTE + 1;
    /**
     * Nur befuellt bei aktiver Rundenzeitplanung (isDurchgangAufteilungWirksam), sonst leer.
     * Siehe {@link de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet#ZEIT_SPALTE}
     * fuer die identische Semantik (Durchgang-Start-/Endzeit, Durchgaenge optisch per Trennlinie
     * statt Text-Label unterschieden).
     */
    public static final int ZEIT_SPALTE = ERG_TEAM_B_SPALTE + 1;
    public static final int FEHLER_SPALTE = ZEIT_SPALTE + 1;

    /** Lage der Paarungen und Ergebnisse für die Prüfung vor der nächsten Runde. */
    public static final ErgebnisBlattLayout ERGEBNIS_LAYOUT = ErgebnisBlattLayout.einspaltig(ERSTE_DATEN_ZEILE,
            BAHN_NR_SPALTE, ErgebnisBlattLayout.KEY_NR, TEAM_A_SPALTE, TEAM_B_SPALTE, ERG_TEAM_A_SPALTE,
            ERG_TEAM_B_SPALTE);

    private static final int MIN_MELDUNGEN = 4;

    private final FormuleXKonfigurationSheet konfigurationSheet;
    private final FormuleXMeldeListeSheetUpdate meldeListe;
    private final SpielrundeHelper spielrundeHelper;
    private SpielRundeNr spielRundeNrInSheet = null;
    private volatile boolean forceOk = false;

    protected FormuleXAbstractSpielrundeSheet(WorkingSpreadsheet workingSpreadsheet) {
        super(workingSpreadsheet, TurnierSystem.FORMULEX, "Formule X Spielrunde");
        konfigurationSheet = new FormuleXKonfigurationSheet(workingSpreadsheet);
        meldeListe = new FormuleXMeldeListeSheetUpdate(workingSpreadsheet);
        spielrundeHelper = new SpielrundeHelper(this, NR_CHARHEIGHT, NR_CHARHEIGHT, true,
                konfigurationSheet.getSpielRundeHintergrundFarbeGeradeStyle(),
                konfigurationSheet.getSpielRundeHintergrundFarbeUnGeradeStyle());
    }

    @Override
    public FormuleXKonfigurationSheet getKonfigurationSheet() {
        return konfigurationSheet;
    }

    @Override
    public XSpreadsheet getXSpreadSheet() throws GenerateException {
        var rundeNr = getSpielRundeNr();
        return SheetMetadataHelper.findeSheetUndHeile(
                getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                getSpielrundeSchluessel(rundeNr.getNr()), getLegacySheetName(rundeNr));
    }

    @Override
    public String getSpielrundeSchluessel(int rundeNr) {
        return SheetMetadataHelper.schluesselFormuleXSpielrunde(rundeNr);
    }

    @Override
    public String getSheetName(SpielRundeNr nr) {
        return SheetNamen.formulexSpielrunde(nr.getNr());
    }

    protected final String getLegacySheetName(SpielRundeNr nr) {
        return nr.getNr() + ". Spielrunde";
    }

    @Override
    public final TurnierSheet getTurnierSheet() throws GenerateException {
        return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
    }

    @Override
    public final SpielRundeNr getSpielRundeNr() throws GenerateException {
        return getKonfigurationSheet().getAktiveSpielRunde();
    }

    @Override
    public int getErsteHeaderZeile() {
        return ERSTE_HEADER_ZEILE;
    }

    @Override
    public int getZweiteHeaderZeile() {
        return ZWEITE_HEADER_ZEILE;
    }

    @Override
    public int getErsteDatenZeile() {
        return ERSTE_DATEN_ZEILE;
    }

    @Override
    public int getBahnNrSpalte() {
        return BAHN_NR_SPALTE;
    }

    @Override
    public int getZeitSpalte() {
        return ZEIT_SPALTE;
    }

    @Override
    public int getNrCharHeight() {
        return NR_CHARHEIGHT;
    }

    public SpielRundeNr getSpielRundeNrInSheet() {
        return spielRundeNrInSheet;
    }

    public void setSpielRundeNrInSheet(SpielRundeNr spielRundeNrInSheet) {
        this.spielRundeNrInSheet = spielRundeNrInSheet;
    }

    public FormuleXMeldeListeSheetUpdate getMeldeListe() {
        return meldeListe;
    }

    protected final boolean canStart(TeamMeldungen meldungen) throws GenerateException {
        if (getSpielRundeNr().getNr() < 1) {
            getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
            MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
                    .message(I18n.get("formulex.spielrunde.fehler.ungueltige.spielrunde", getSpielRundeNr().getNr()))
                    .show();
            return false;
        }
        if (meldungen.size() < MIN_MELDUNGEN) {
            getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
            MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
                    .message(I18n.get("formulex.spielrunde.fehler.zu.wenige.meldungen", meldungen.size()))
                    .show();
            return false;
        }
        return true;
    }

    /**
     * Trägt das Ergebnis des Einlesens gespielter Runden: pro Team einen
     * {@link FormuleXErgebnis} mit aggregierten eigene/kassierte Punkte und Gegnern,
     * sowie die spielweise aufsummierte Formule-X-Wertung. Die Wertungssumme muss
     * <b>außerhalb</b> der aggregierten Records geführt werden, weil
     * {@link FormuleX#berechneWertung(FormuleXErgebnis, int,
     * de.petanqueturniermanager.algorithmen.formulex.FreilosPunkte)} pro Einzelspiel
     * konzipiert ist und auf Aggregaten ({@code Σ eigenePunkte > Σ kassiertePunkte})
     * falsche Sieger-/Verlierer-Entscheidungen trifft.
     */
    protected record SpielrundenAkkumulation(List<FormuleXErgebnis> ergebnisse,
            Map<Integer, Integer> wertungProTeam, Map<Integer, Integer> siegeProTeam,
            Map<Integer, List<FormuleXTeamErgebnis.SpielErgebnisGegen>> spielErgebnisseProTeam,
            Set<Integer> teamsMitPartie) {

        protected SpielrundenAkkumulation {
            teamsMitPartie = Set.copyOf(teamsMitPartie);
        }

        /**
         * Sortiert die aggregierten Ergebnisse nach den Formule-X-Ranglisten-Kriterien
         * (Siege → Wertung → Punktedifferenz → eigene Punkte → Direktvergleich → Teamnummer,
         * siehe {@link FormuleXRanglisteRechner}) und liefert die {@link FormuleXErgebnis}-Liste
         * in dieser Reihenfolge zurück – für die Paarung der nächsten Runde.
         */
        List<FormuleXErgebnis> sortiertNachRangliste() {
            List<FormuleXTeamErgebnis> teamErgebnisse = ergebnisse.stream()
                    .map(e -> new FormuleXTeamErgebnis(e.teamNr(),
                            siegeProTeam.getOrDefault(e.teamNr(), 0),
                            wertungProTeam.getOrDefault(e.teamNr(), 0),
                            e.punktedifferenz(),
                            e.eigenePunkte(),
                            spielErgebnisseProTeam.getOrDefault(e.teamNr(), List.of())))
                    .toList();
            List<FormuleXTeamErgebnis> sortiert = new FormuleXRanglisteRechner().sortiere(teamErgebnisse);

            Map<Integer, FormuleXErgebnis> ergebnisNachTeamNr = ergebnisse.stream()
                    .collect(Collectors.toMap(FormuleXErgebnis::teamNr, e -> e));
            return sortiert.stream().map(te -> ergebnisNachTeamNr.get(te.teamNr())).toList();
        }
    }

    /**
     * Liest alle gespielten Runden ein und akkumuliert pro Team:
     * eigenePunkte (Summe), kassiertePunkte (Summe), alle Gegner, Freilos-Flag
     * sowie die spielweise berechnete Formule-X-Wertung.
     * <p>
     * Die Historie umfasst alle Meldungen, unabhängig vom Aktiv-Wert: Begegnungen mit ausgestiegenen Teams oder
     * Teams, deren Aktiv-Zelle geleert wurde, zählen für den weiterhin aktiven Gegner unverändert (Siege, Wertung,
     * Punkte), sonst wiche die Auslosung von der Rangliste ab (siehe {@link WertungsTeilnehmer}). Erst die
     * Ergebnis-Liste für die Paarung enthält nur die aktiven Teams. Runden, die ein Team während eines Ausstiegs
     * verpasst, zählen nicht (keine Default-Wertung).
     *
     * @param aktiveMeldungen aktive Teams (Teilnehmer der neuen Runde)
     * @param abSpielrunde    erste einzulesende Runde (inkl.)
     * @param bisSpielrunde   letzte einzulesende Runde (inkl.)
     * @return Akkumulation mit Ergebnis-Liste und Wertung pro Team
     */
    protected SpielrundenAkkumulation gespieltenRundenEinlesen(TeamMeldungen aktiveMeldungen, int abSpielrunde,
            int bisSpielrunde) throws GenerateException {

        Map<Integer, int[]> rawPointsMap = new HashMap<>(); // teamNr → [0]=eigenePunkte, [1]=kassiertePunkte
        Map<Integer, List<Integer>> gegnerMap = new HashMap<>();
        Set<Integer> freilosTeams = new HashSet<>();
        Set<Integer> teamsMitPartie = new HashSet<>();
        Map<Integer, Integer> wertungProTeam = new HashMap<>();
        Map<Integer, Integer> siegeProTeam = new HashMap<>();
        Map<Integer, List<FormuleXTeamErgebnis.SpielErgebnisGegen>> spielErgebnisseProTeam = new HashMap<>();

        Set<Integer> historischeTeamNrn = historischeTeamNrn(aktiveMeldungen);
        for (int teamNr : historischeTeamNrn) {
            rawPointsMap.put(teamNr, new int[2]);
            gegnerMap.put(teamNr, new ArrayList<>());
            wertungProTeam.put(teamNr, 0);
            siegeProTeam.put(teamNr, 0);
            spielErgebnisseProTeam.put(teamNr, new ArrayList<>());
        }

        int gespielteRunden = Math.max(bisSpielrunde, 1);
        var formuleX = new FormuleX();
        int siegaufschlag = formuleX.getSiegaufschlag(gespielteRunden);
        int freilosWertung = formuleX.getFreilosWertung(gespielteRunden, getKonfigurationSheet().getFreilosPunkte());

        if (bisSpielrunde >= abSpielrunde && bisSpielrunde >= 1) {
            int spielrunde = Math.max(abSpielrunde, 1);
            processBoxinfo("processbox.gespielte.runden.einlesen", spielrunde, bisSpielrunde);
            var xDoc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();

            for (; spielrunde <= bisSpielrunde; spielrunde++) {
                SheetRunner.testDoCancelTask();
                String rundenSchluessel = getSpielrundeSchluessel(spielrunde);
                XSpreadsheet sheet = SheetMetadataHelper.findeSheetUndHeile(xDoc,
                        rundenSchluessel, getSheetName(SpielRundeNr.from(spielrunde)));
                if (sheet == null || RundenWertungHelper.istNichtGewertet(xDoc, sheet, rundenSchluessel)) {
                    // nicht gewertete Runden zählen weder in Wertung noch in Paarungshistorie
                    continue;
                }
                leseRundeEin(sheet, historischeTeamNrn, teamsMitPartie, rawPointsMap, gegnerMap, freilosTeams,
                        wertungProTeam, siegeProTeam, spielErgebnisseProTeam, siegaufschlag, freilosWertung);
            }
        }

        List<FormuleXErgebnis> ergebnisse = new ArrayList<>();
        for (Team team : aktiveMeldungen.teams()) {
            int[] pts = rawPointsMap.getOrDefault(team.getNr(), new int[2]);
            List<Integer> gegnerNrn = gegnerMap.getOrDefault(team.getNr(), new ArrayList<>());
            boolean hatteFreilos = freilosTeams.contains(team.getNr());
            ergebnisse.add(new FormuleXErgebnis(team.getNr(), pts[0], pts[1], gegnerNrn, hatteFreilos));
        }
        return new SpielrundenAkkumulation(ergebnisse, wertungProTeam, siegeProTeam, spielErgebnisseProTeam,
                teamsMitPartie);
    }

    /**
     * Trägt für Teams, die in den Runden bis {@code bisSpielrunde} gespielt haben, deren Aktiv-Zelle aber leer ist,
     * „ausgestiegen“ ein (Wert 2). Die Wertung behandelt sie ohnehin so; der Eintrag macht es in der Meldeliste und
     * bei PTM-Online sichtbar.
     */
    protected void leereAktivZellenAlsAusgestiegenEintragen(int bisSpielrunde) throws GenerateException {
        FormuleXMeldeListeSheetUpdate meldeliste = getMeldeListe();
        Set<Integer> teamsMitPartie = gespieltenRundenEinlesen(meldeliste.getAlleMeldungen(), 1, bisSpielrunde)
                .teamsMitPartie();
        WertungsTeilnehmer.alsAusgestiegenEintragen(meldeliste, meldeliste.getAktivSpalte(),
                FormuleXMeldeListeSheetUpdate.AKTIV_WERT_AUSGESTIEGEN, WertungsTeilnehmer.ohneAktivWertMitPartie(
                        meldeliste.getAktiveUndAusgesetztMeldungen(), teamsMitPartie));
    }

    /**
     * Teams, deren bisherige Begegnungen in die Auswertung eingehen: alle Meldungen, unabhängig vom Aktiv-Wert, und
     * zusätzlich die übergebenen aktiven Teams. Gelöschte Meldungen fehlen.
     */
    private Set<Integer> historischeTeamNrn(TeamMeldungen aktiveMeldungen) throws GenerateException {
        Set<Integer> teamNrn = new LinkedHashSet<>();
        aktiveMeldungen.teams().forEach(team -> teamNrn.add(team.getNr()));
        getMeldeListe().getAlleMeldungen().teams().forEach(team -> teamNrn.add(team.getNr()));
        return teamNrn;
    }

    private void leseRundeEin(XSpreadsheet sheet, Set<Integer> historischeTeamNrn, Set<Integer> teamsMitPartie,
            Map<Integer, int[]> rawPointsMap,
            Map<Integer, List<Integer>> gegnerMap, Set<Integer> freilosTeams,
            Map<Integer, Integer> wertungProTeam, Map<Integer, Integer> siegeProTeam,
            Map<Integer, List<FormuleXTeamErgebnis.SpielErgebnisGegen>> spielErgebnisseProTeam, int siegaufschlag,
            int freilosWertung) throws GenerateException {
        RangePosition readRange = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, ERG_TEAM_B_SPALTE,
                ERSTE_DATEN_ZEILE + 999);
        RangeData rowsData = RangeHelper
                .from(sheet, getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), readRange).getDataFromRange();

        for (RowData row : rowsData) {
            if (row.size() < 2) {
                break;
            }
            int nrA = row.get(0).getIntVal(0); // TEAM_A (relativ: 0)
            if (nrA <= 0) {
                break;
            }
            if (!historischeTeamNrn.contains(nrA)) {
                continue; // Meldung gelöscht
            }
            teamsMitPartie.add(nrA);

            int nrB = row.get(1).getIntVal(0); // TEAM_B (relativ: 1)
            if (nrB <= 0) {
                freilosTeams.add(nrA);
                wertungProTeam.merge(nrA, freilosWertung, Integer::sum);
                siegeProTeam.merge(nrA, 1, Integer::sum); // Freilos zählt als Sieg (Doku 4.2)
                continue;
            }
            if (!historischeTeamNrn.contains(nrB)) {
                continue; // Meldung gelöscht
            }
            teamsMitPartie.add(nrB);

            gegnerMap.computeIfAbsent(nrA, k -> new ArrayList<>()).add(nrB);
            gegnerMap.computeIfAbsent(nrB, k -> new ArrayList<>()).add(nrA);

            int ergA = (row.size() > 2) ? row.get(2).getIntVal(0) : 0; // ERG_TEAM_A (relativ: 2)
            int ergB = (row.size() > 3) ? row.get(3).getIntVal(0) : 0; // ERG_TEAM_B (relativ: 3)

            rawPointsMap.computeIfAbsent(nrA, k -> new int[2])[0] += ergA;
            rawPointsMap.computeIfAbsent(nrA, k -> new int[2])[1] += ergB;
            rawPointsMap.computeIfAbsent(nrB, k -> new int[2])[0] += ergB;
            rawPointsMap.computeIfAbsent(nrB, k -> new int[2])[1] += ergA;

            if (ergA > 0 || ergB > 0) {
                spielErgebnisseProTeam.computeIfAbsent(nrA, k -> new ArrayList<>())
                        .add(new FormuleXTeamErgebnis.SpielErgebnisGegen(nrB, ergA, ergB));
                spielErgebnisseProTeam.computeIfAbsent(nrB, k -> new ArrayList<>())
                        .add(new FormuleXTeamErgebnis.SpielErgebnisGegen(nrA, ergB, ergA));
            }

            if (ergA > ergB) {
                wertungProTeam.merge(nrA, siegaufschlag + ergA + (ergA - ergB), Integer::sum);
                wertungProTeam.merge(nrB, ergB, Integer::sum);
                siegeProTeam.merge(nrA, 1, Integer::sum);
            } else if (ergB > ergA) {
                wertungProTeam.merge(nrB, siegaufschlag + ergB + (ergB - ergA), Integer::sum);
                wertungProTeam.merge(nrA, ergA, Integer::sum);
                siegeProTeam.merge(nrB, 1, Integer::sum);
            } else if (ergA > 0) {
                // Unentschieden mit erfassten Punkten: beide bekommen Verlierer-Formel
                wertungProTeam.merge(nrA, ergA, Integer::sum);
                wertungProTeam.merge(nrB, ergB, Integer::sum);
            }
        }
    }

    protected boolean neueSpielrunde(TeamMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
            SpielrundenAkkumulation akkumulierung) throws GenerateException {
        return neueSpielrunde(meldungen, neueSpielrundeNr, akkumulierung, isForceOk());
    }

    protected boolean neueSpielrunde(TeamMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
            SpielrundenAkkumulation akkumulierung, boolean force) throws GenerateException {
        checkNotNull(meldungen);

        processBoxinfo("processbox.neue.spielrunde", neueSpielrundeNr.getNr());
        processBoxinfo("processbox.anzahl.meldungen", meldungen.size());

        if (!NewSheet.from(this, getSheetName(getSpielRundeNr()), getSpielrundeSchluessel(getSpielRundeNr().getNr()))
                .pos(DefaultSheetPos.SCHWEIZER_WORK).setForceCreate(force).setActiv().hideGrid().create()
                .isDidCreate()) {
            ProcessBox.from().info(I18n.get("formulex.spielrunde.abbruch"));
            return false;
        }

        getKonfigurationSheet().setAktiveSpielRunde(getSpielRundeNr());

        FormuleX formuleX = new FormuleX();
        List<TeamPaarung> paarungen;

        if (neueSpielrundeNr.getNr() == 1) {
            paarungen = formuleX.ersteRunde(meldungen.teams());
        } else {
            List<FormuleXErgebnis> sortiert = akkumulierung.sortiertNachRangliste();
            paarungen = formuleX.weitereRunde(sortiert);
        }

        teamPaarungenEinfuegen(paarungen);
        datenErsteSpalte(paarungen);
        datenformatieren();
        fehlerSpalteFormatieren();
        header();
        trennlinienSetzen();
        durchgangTrennlinienSetzen(paarungen);
        druckBereichSetzen();
        SheetFreeze.from(getTurnierSheet()).anzZeilen(ERSTE_DATEN_ZEILE).doFreeze();

        return true;
    }

    private void teamPaarungenEinfuegen(List<TeamPaarung> paarungen) throws GenerateException {
        if (paarungen == null) {
            return;
        }
        int freispielPlus = getKonfigurationSheet().getFreispielPunktePlus();
        int freispielMinus = getKonfigurationSheet().getFreispielPunkteMinus();
        List<String> anwurf = AnwurfSpalte.wuerfle(paarungen, getKonfigurationSheet().isAnwurfAuslosen());
        RangeData rangeData = new RangeData();

        for (int i = 0; i < paarungen.size(); i++) {
            SheetRunner.testDoCancelTask();
            TeamPaarung teamPaarung = paarungen.get(i);
            RowData row = rangeData.addNewRow();
            row.add(new CellData(anwurf.get(i))); // Anwurf „A“/„B“, leer beim Freilos oder ohne Auslosung
            row.add(new CellData("")); // Team A folgt per Formel (teamFormelnSchreiben)
            row.add(new CellData("")); // Team B bzw. leer = Freilos
            if (!teamPaarung.hasB()) {
                // Freilos: kein Gegner; ERG-Spalten mit Freispiel-Property-Werten vorbelegen
                row.add(new CellData(freispielPlus));
                row.add(new CellData(freispielMinus));
            }
        }

        Position startPos = Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE);
        RangeHelper.from(this, rangeData.getRangePosition(startPos)).setDataInRange(rangeData);
        teamFormelnSchreiben(paarungen);

        durchgangInfoSpaltenSchreiben(paarungen);
    }

    /**
     * Schreibt jede Teamzelle als Formel mit der UUID des Teams, die die aktuelle Teamnummer zeigt. Auswertung und
     * Folgerunden lesen diese Anzeige; eine geänderte Teamnummer ändert daher nicht die Zuordnung.
     */
    private void teamFormelnSchreiben(List<TeamPaarung> paarungen) throws GenerateException {
        if (paarungen.isEmpty()) {
            return;
        }
        MeldelisteUuidIndex uuidIndex = MeldelisteUuidIndex.lese(getWorkingSpreadsheet());
        String nrBereich = MeldeListeHelper.nrBereichMeldeliste();
        String[][] formeln = new String[paarungen.size()][2];
        for (int i = 0; i < paarungen.size(); i++) {
            TeamPaarung paarung = paarungen.get(i);
            formeln[i][0] = uuidIndex.uuidSchluessel(paarung.getA().getNr()).nrAnzeige(nrBereich);
            formeln[i][1] = paarung.hasB() ? uuidIndex.uuidSchluessel(paarung.getB().getNr()).nrAnzeige(nrBereich) : "";
        }
        RangePosition teamBereich = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, TEAM_B_SPALTE,
                ERSTE_DATEN_ZEILE + paarungen.size() - 1);
        getSheetHelper().setFormulaArrayInRange(getXSpreadSheet(), teamBereich, formeln);
        // Die Runden-Erzeugung läuft mit deaktivierter Automatikberechnung; ohne Rechenlauf blieben die neuen
        // Formelzellen bis zum nächsten Nutzer-Trigger leer.
        getxCalculatable().calculateAll();
        getSheetHelper().pruefeBereichAufFormelFehler(getXSpreadSheet(), teamBereich);
    }

    private void datenErsteSpalte(List<TeamPaarung> paarungen) throws GenerateException {
        Integer headerColor = getKonfigurationSheet().getSpielRundeHeaderFarbe();
        Integer letzteZeile = letztePositionRechtsUnten().getZeile();
        SpielrundeSpielbahn spielrundeSpielbahn = getKonfigurationSheet().getSpielrundeSpielbahn();
        BahnBelegung belegung = bahnBelegung(paarungen);
        spielrundeHelper.datenErsteSpalte(spielrundeSpielbahn, ERSTE_DATEN_ZEILE, letzteZeile, BAHN_NR_SPALTE,
                ERSTE_HEADER_ZEILE, headerColor, belegung);
        bahnNrDuplikatPruefungFallsDurchgaenge(belegung);
    }

    private void datenformatieren() throws GenerateException {
        processBoxinfo("processbox.formatiere.daten");

        XSpreadsheet sheet = getXSpreadSheet();
        Position datenStart = Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE);
        Position datenEnd = letztePositionRechtsUnten();

        RangePosition datenRangeInclErg = RangePosition.from(datenStart, datenEnd);
        TableBorder2 border = BorderFactory.from().allThin().toBorder();
        getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, TABLE_BORDER2, border);

        SpielrundeHintergrundFarbeGeradeStyle geradeColor = getKonfigurationSheet()
                .getSpielRundeHintergrundFarbeGeradeStyle();
        SpielrundeHintergrundFarbeUnGeradeStyle unGeradeColor = getKonfigurationSheet()
                .getSpielRundeHintergrundFarbeUnGeradeStyle();

        RangePosition datenRangeSpielpaarungen = RangePosition.from(datenRangeInclErg).endeSpalte(TEAM_B_SPALTE);
        spielrundeHelper.formatiereGeradeUngradeSpielpaarungen(this, datenRangeSpielpaarungen, geradeColor,
                unGeradeColor);

        getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, HORI_JUSTIFY, CellHoriJustify.CENTER);
        getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, VERT_JUSTIFY, CellVertJustify2.CENTER);

        AnwurfSpalte.datenFormatieren(getSheetHelper(), sheet,
                RangePosition.from(datenRangeInclErg).endeSpalte(ANWURF_SPALTE));

        // Team-Spalten: große Schrift
        RangePosition teamSpalten = RangePosition.from(datenRangeInclErg).startSpalte(TEAM_A_SPALTE)
                .endeSpalte(TEAM_B_SPALTE);
        getSheetHelper().setPropertyInRange(sheet, teamSpalten, CHAR_HEIGHT, 32);
        getSheetHelper().setPropertyInRange(sheet, teamSpalten, CHAR_WEIGHT, FontWeight.BOLD);

        // Ergebnis-Spalten: große Schrift + Validierung
        datenEnd = letztePositionRechtsUnten();
        RangePosition ergebnisRange = RangePosition.from(
                Position.from(ERG_TEAM_A_SPALTE, ERSTE_DATEN_ZEILE), Position.from(datenEnd));

        getSheetHelper().setPropertyInRange(sheet, ergebnisRange, CHAR_HEIGHT, 32);
        getSheetHelper().setPropertyInRange(sheet, ergebnisRange, CHAR_WEIGHT, FontWeight.BOLD);
        spielrundeHelper.formatiereErgebnissRange(this, ergebnisRange, ERG_TEAM_A_SPALTE);

        if (datenEnd != null) {
            // Freilos-Ergebniszellen aus der editierbaren Markierung ausnehmen –
            // sie sind per Property vorbelegt und gesperrt (siehe FormuleXBlattschutzKonfiguration).
            List<RangePosition> editierbarRanges = ermittleEditierbareErgebnisRanges(
                    getXSpreadSheet(), getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                    datenEnd.getZeile());
            for (RangePosition range : editierbarRanges) {
                EditierbaresZelleFormatHelper.anwenden(this, range);
            }
        }
    }

    /**
     * Liefert die editierbaren Ergebnis-Zellbereiche für die Spielrunde – Freilos-Zeilen (Team B leer)
     * werden ausgespart, sodass deren ERG-Zellen weder die Editierbar-Hintergrundfarbe noch eine
     * editierbare Freigabe im Blattschutz erhalten.
     */
    public static List<RangePosition> ermittleEditierbareErgebnisRanges(XSpreadsheet sheet,
            XSpreadsheetDocument xDoc, int letzteZeile) throws GenerateException {
        return SpielrundeHelper.ergebnisBereicheOhneFreilos(sheet, xDoc, TEAM_B_SPALTE, ERG_TEAM_A_SPALTE,
                ERG_TEAM_B_SPALTE, ERSTE_DATEN_ZEILE, letzteZeile);
    }

    private void header() throws GenerateException {
        processBoxinfo("processbox.formatiere.header");
        Integer headerColor = getKonfigurationSheet().getSpielRundeHeaderFarbe();

        Position headerStart = Position.from(TEAM_A_SPALTE, ERSTE_HEADER_ZEILE);

        StringCellValue headerValue = StringCellValue.from(getXSpreadSheet(), headerStart)
                .setVertJustify(CellVertJustify2.CENTER).setHoriJustify(CellHoriJustify.CENTER)
                .setBorder(BorderFactory.from().allThin().toBorder()).setCellBackColor(headerColor)
                .setCharHeight(NR_CHARHEIGHT).setShrinkToFit(true).setEndPosMergeSpaltePlus(3)
                .setValue(I18n.get("formulex.spielrunde.header.spielrunde", getSpielRundeNr().getNr()));
        getSheetHelper().setStringValueInCell(headerValue);

        StringCellValue headerValueZeile2 = StringCellValue
                .from(getXSpreadSheet(), headerStart.zeile(ZWEITE_HEADER_ZEILE))
                .setVertJustify(CellVertJustify2.CENTER)
                .setHoriJustify(CellHoriJustify.CENTER)
                .setBorder(BorderFactory.from().allThin().boldLn().forBottom().toBorder())
                .setCellBackColor(headerColor)
                .setCharHeight(NR_CHARHEIGHT).setShrinkToFit(true);

        headerValueZeile2.setValue("A");
        getSheetHelper().setStringValueInCell(headerValueZeile2);

        headerValueZeile2.setValue("B").spaltePlus(1);
        getSheetHelper().setStringValueInCell(headerValueZeile2);

        headerValueZeile2.setValue(I18n.get("schweizer.spielrunde.spalte.ergebnis")).spaltePlus(1)
                .setEndPosMergeSpaltePlus(1);
        getSheetHelper().setStringValueInCell(headerValueZeile2);

        AnwurfSpalte.kopfUndBreite(getSheetHelper(), getXSpreadSheet(), ANWURF_SPALTE, ERSTE_HEADER_ZEILE, headerColor,
                getKonfigurationSheet().isAnwurfAuslosen());

        rundenStartzeitFeld();
    }

    private void fehlerSpalteFormatieren() throws GenerateException {
        XSpreadsheet sheet = getXSpreadSheet();
        Position letztePos = letztePositionRechtsUnten();
        if (letztePos == null) {
            return;
        }
        int letzteZeile = letztePos.getZeile();

        getSheetHelper().setColumnWidth(sheet, Position.from(FEHLER_SPALTE, ERSTE_HEADER_ZEILE), 1800);

        for (int zeile = ERSTE_DATEN_ZEILE; zeile <= letzteZeile; zeile++) {
            String ergA = Position.from(ERG_TEAM_A_SPALTE, zeile).getAddress();
            String ergB = Position.from(ERG_TEAM_B_SPALTE, zeile).getAddress();

            // @formatter:off
            String formel = "IF(OR(" +
                    "AND(ISBLANK(" + ergA + ");ISBLANK(" + ergB + "));" +
                    "AND(" + ergA + "<14;" + ergB + "<14;" + ergA + ">-1;" + ergB + ">-1;" + ergA + "<>" + ergB + ")" +
                    ");\"\";\"" + I18n.get("formulex.spielrunde.fehler.formel") + "\")";
            // @formatter:on

            StringCellValue cv = StringCellValue
                    .from(sheet, Position.from(FEHLER_SPALTE, zeile), formel)
                    .setCharColor(ColorHelper.CHAR_COLOR_RED)
                    .setCharWeight(FontWeight.BOLD)
                    .setCharHeight(14)
                    .setHoriJustify(CellHoriJustify.CENTER);
            getSheetHelper().setFormulaInCell(cv);
        }
    }

    private void trennlinienSetzen() throws GenerateException {
        XSpreadsheet sheet = getXSpreadSheet();
        Position letztePos = letztePositionRechtsUnten();
        if (letztePos == null) {
            return;
        }
        int letzteZeile = letztePos.getZeile();

        RangePosition bahnNrRange = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE,
                BAHN_NR_SPALTE, letzteZeile);
        getSheetHelper().setPropertyInRange(sheet, bahnNrRange, TABLE_BORDER2,
                BorderFactory.from().allThin().doubleLn().forRight().toBorder());

        RangePosition teamBRange = RangePosition.from(TEAM_B_SPALTE, ERSTE_HEADER_ZEILE,
                TEAM_B_SPALTE, letzteZeile);
        getSheetHelper().setPropertyInRange(sheet, teamBRange, TABLE_BORDER2,
                BorderFactory.from().allThin().boldLn().forRight().toBorder());

        RangePosition headerUntenRange = RangePosition.from(BAHN_NR_SPALTE, ZWEITE_HEADER_ZEILE,
                ERG_TEAM_B_SPALTE, ZWEITE_HEADER_ZEILE);
        getSheetHelper().setPropertyInRange(sheet, headerUntenRange, TABLE_BORDER2,
                BorderFactory.from().boldLn().forBottom().toBorder());

        // Bahn- und Anwurf-Kopf sind über beide Kopfzeilen verbunden: Die untere Linie rendert LO an der Ankerzelle.
        RangePosition verbundeneKoepfe = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE, ANWURF_SPALTE,
                ERSTE_HEADER_ZEILE);
        getSheetHelper().setPropertyInRange(sheet, verbundeneKoepfe, TABLE_BORDER2,
                BorderFactory.from().boldLn().forBottom().toBorder());
    }

    private void druckBereichSetzen() throws GenerateException {
        processBoxinfo("processbox.print.bereich");
        Position letztePos = letztePositionRechtsUnten();
        if (letztePos == null) {
            return;
        }
        // Bei aktiver Zeitplanung wird der Druckbereich bis ZEIT_SPALTE erweitert (ohne FEHLER_SPALTE).
        int letzteDruckSpalte = getKonfigurationSheet().isZeitplanAktiv() ? ZEIT_SPALTE : ERG_TEAM_B_SPALTE;
        RangePosition druckBereich = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE,
                Position.from(letzteDruckSpalte, letztePos.getZeile()));
        PrintArea.from(getXSpreadSheet(), getWorkingSpreadsheet()).setPrintArea(druckBereich);
        SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(this, getXSpreadSheet(), getWorkingSpreadsheet());
    }

    public Position letztePositionRechtsUnten() throws GenerateException {
        Position spielerNrPos = Position.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE);
        RangePosition erstSpielrNrRange = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, TEAM_A_SPALTE,
                ERSTE_DATEN_ZEILE + 999);
        RangeData nrDaten = RangeHelper.from(this, erstSpielrNrRange).getDataFromRange();

        int index = IntStream.range(0, nrDaten.size()).filter(nrDatenIdx -> {
            String val = nrDaten.get(nrDatenIdx).get(0).getStringVal();
            return val == null || val.isEmpty();
        }).findFirst().orElse(-1);

        if (index == 0) {
            return null;
        }
        if (index > 0) {
            spielerNrPos.zeilePlus(index - 1);
        }
        return spielerNrPos.spalte(ERG_TEAM_B_SPALTE);
    }

    @VisibleForTesting
    public boolean isForceOk() {
        return forceOk;
    }

    @VisibleForTesting
    public void setForceOk(boolean forceOk) {
        this.forceOk = forceOk;
    }
}
