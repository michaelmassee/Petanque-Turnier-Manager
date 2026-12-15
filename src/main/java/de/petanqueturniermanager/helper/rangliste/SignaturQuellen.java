package de.petanqueturniermanager.helper.rangliste;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.TeamAnzeigePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXPropertiesSpalte;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.supermelee.spielrunde.SpielrundeSheetKonstanten;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheetsync.EingabeSignatur;
import de.petanqueturniermanager.helper.sheetsync.SignaturQuelle;
import de.petanqueturniermanager.liga.spielplan.LigaSpielPlanSheet;

/**
 * Builder-Helfer für die {@link EingabeSignatur}: stellt pro Turniersystem
 * die jeweilige Liste der {@link SignaturQuelle}n bereit.
 * <p>
 * Die Whitelist-Spalten pro Quelle ist <b>bewusst eng</b> gefasst (nur semantisch
 * relevante Eingabezellen: Spieler-/Team-Nr, Namen, Setzposition, Aktiv-Status,
 * Spielergebnisse). Hilfsspalten, Formeln und Formatierungen fließen nicht in den
 * Hash – das verhindert Phantom-Rebuilds bei reinen Anzeigeänderungen.
 * <p>
 * Sheet-Identität läuft ausschließlich über den Named-Range-Schlüssel; dynamische
 * Quellen (variabel viele Spielrunden) werden über
 * {@link SheetMetadataHelper#getSchluesselMitPrefix} ermittelt und nach Runden-Nr
 * sortiert in stabile IDs überführt.
 */
public final class SignaturQuellen {

    // ── Schweizer / Maastrichter / FormuleX: Spielrunden-Whitelist ──────────
    // TEAM_A, TEAM_B, ERG_TEAM_A, ERG_TEAM_B. Schweizer und Maastrichter haben davor die Anwurf-Spalte; sie ist keine
    // Eingabe und gehört nicht in die Signatur.
    private static final Set<Integer> SPIELRUNDE_SCHWEIZER_SPALTEN = Set.of(SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE,
            SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE, SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE,
            SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE);
    private static final Set<Integer> SPIELRUNDE_FORMULEX_SPALTEN = Set.of(FormuleXAbstractSpielrundeSheet.TEAM_A_SPALTE,
            FormuleXAbstractSpielrundeSheet.TEAM_B_SPALTE, FormuleXAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE,
            FormuleXAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE);
    private static final int SPIELRUNDE_SCHWEIZER_LIKE_ERSTE_DATEN_ZEILE = 2;
    private static final int SPIELRUNDE_SCHWEIZER_LIKE_MAX_ZEILEN = 1000;

    // ── Generische Meldeliste-Whitelist (Schweizer/Maastrichter/Poule/FormuleX/JGJ) ──
    // ERSTE_DATEN_ZEILE = 3, Spalten 0..15 decken: TeamNr (0), Spielernamen (1..N),
    // SetzPosition + Aktiv (max bis Spalte ~15 je nach Trip/Doppel/Triple-Modus).
    private static final Set<Integer> MELDELISTE_BREIT_SPALTEN = unmodifiableIntRange(0, 15);
    private static final int MELDELISTE_ERSTE_DATEN_ZEILE = 3;
    private static final int MELDELISTE_MAX_ZEILEN = 1000;

    // ── Kaskade Spielrunde ─────────────────────────────────────────────────
    // GRUPPE(0), SPIEL_NR(1), TEAM_A(2), TEAM_B(3), ERG_A(4), ERG_B(5)
    private static final Set<Integer> KASKADE_SPIELRUNDE_SPALTEN = Set.of(0, 1, 2, 3, 4, 5);
    private static final int KASKADE_SPIELRUNDE_ERSTE_DATEN_ZEILE = 3;
    private static final int KASKADE_SPIELRUNDE_MAX_ZEILEN = 1000;
    private static final int KASKADE_MELDELISTE_ERSTE_DATEN_ZEILE = 3;

    // ── Poule Vorrunde ────────────────────────────────────────────────────
    // Nur Eingaben: SPALTE_POULE_NR(2) = stabiler Struktur-Wert, SPALTE_ERG_A(7)/ERG_B(8) =
    // manuell eingetragene Ergebnisse (verknuepfeMitVorrunde()==false im Vorrunde-Sheet).
    // TEAM_A_NR(3)/TEAM_B_NR(5) sind in den Sieger-/Verlierer-/Barrage-Zeilen Formeln
    // (schreibeSpielZeileFormula) → raus (Recalc-Flapping); die R1-Paarung wird ohnehin nur beim
    // Vollaufbau (forceCreate → commitVollaufbau) gesetzt, nicht inkrementell editiert.
    private static final Set<Integer> POULE_VORRUNDE_SPALTEN = Set.of(2, 7, 8);
    private static final int POULE_VORRUNDE_ERSTE_DATEN_ZEILE = 2;
    private static final int POULE_VORRUNDE_MAX_ZEILEN = 1000;

    // ── Supermelee Spielrunde ─────────────────────────────────────────────
    // Nur Eingaben (alles Werte, exakt wie SpielrundeSheet_Update.ergebnisseEinlesen() liest):
    // ERSTE_SPALTE_ERGEBNISSE + 0/1 = eingetragene Ergebnisse, ERSTE_SPIELERNR_SPALTE + 0..5 = Spieler-Zuordnung.
    // Die vertikalen Plus-/Minus-Spalten sind Formel-Aggregate → raus (Recalc-Flapping), ebenso der Anwurf.
    private static final Set<Integer> SUPERMELEE_SPIELRUNDE_SPALTEN = Set.of(
            SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE, SpielrundeSheetKonstanten.ERSTE_SPALTE_ERGEBNISSE + 1,
            SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE, SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE + 1,
            SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE + 2, SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE + 3,
            SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE + 4, SpielrundeSheetKonstanten.ERSTE_SPIELERNR_SPALTE + 5);
    private static final int SUPERMELEE_SPIELRUNDE_ERSTE_DATEN_ZEILE = 2;
    private static final int SUPERMELEE_SPIELRUNDE_MAX_ZEILEN = 1000;

    // ── Supermelee Meldeliste ─────────────────────────────────────────────
    // SPIELER_NR(0), Vorname(1), Nachname(2), SetzPos + Spieltag-Aktiv-Spalten (3..20)
    private static final Set<Integer> SUPERMELEE_MELDELISTE_SPALTEN = unmodifiableIntRange(0, 20);
    private static final int SUPERMELEE_MELDELISTE_ERSTE_DATEN_ZEILE = 2;
    private static final int SUPERMELEE_MELDELISTE_MAX_ZEILEN = 1000;

    // ── Supermelee Teilnehmer (Meldeliste-Subset für Spieltag-Teilnehmer-Sync) ──
    // Namensspalten + Spieltag-Aktiv-Spalten; SPIELER_NR(0) bewusst ausgeschlossen,
    // damit reine Re-Nummerierung keinen Teilnehmer-Rebuild auslöst.
    private static final Set<Integer> SUPERMELEE_TEILNEHMER_SPALTEN = unmodifiableIntRange(1, 20);

    // ── Spieltag-Rangliste (für Endrangliste-Eingabe) ─────────────────────
    // SPIELER_NR(0), Name(1), RANGLISTE(2), Spielrunden-Ergebnisse (3..20)
    private static final Set<Integer> SPIELTAG_RANGLISTE_SPALTEN = unmodifiableIntRange(0, 20);
    private static final int SPIELTAG_RANGLISTE_ERSTE_DATEN_ZEILE = 3;
    private static final int SPIELTAG_RANGLISTE_MAX_ZEILEN = 1000;

    private SignaturQuellen() {
    }

    private static Set<Integer> unmodifiableIntRange(int von, int bisInklusiv) {
        Set<Integer> set = new TreeSet<>();
        for (int i = von; i <= bisInklusiv; i++) {
            set.add(i);
        }
        return Set.copyOf(set);
    }

    // ── Bausteine ───────────────────────────────────────────────────────────

    public static SignaturQuelle meldelisteSchweizerLike(String stabileId, String schluessel) {
        return new SignaturQuelle(stabileId, schluessel, MELDELISTE_ERSTE_DATEN_ZEILE,
                MELDELISTE_MAX_ZEILEN, MELDELISTE_BREIT_SPALTEN, true);
    }

    /** Erzeugt eine SignaturQuelle für eine Schweizer-Spielrunde oder Maastrichter-Vorrunde. */
    private static SignaturQuelle spielrundeSchweizer(String stabileId, String schluessel) {
        return new SignaturQuelle(stabileId, schluessel,
                SPIELRUNDE_SCHWEIZER_LIKE_ERSTE_DATEN_ZEILE,
                SPIELRUNDE_SCHWEIZER_LIKE_MAX_ZEILEN,
                SPIELRUNDE_SCHWEIZER_SPALTEN, true);
    }

    /** Erzeugt eine SignaturQuelle für eine FormuleX-Spielrunde. */
    private static SignaturQuelle spielrundeFormuleX(String stabileId, String schluessel) {
        return new SignaturQuelle(stabileId, schluessel,
                SPIELRUNDE_SCHWEIZER_LIKE_ERSTE_DATEN_ZEILE,
                SPIELRUNDE_SCHWEIZER_LIKE_MAX_ZEILEN,
                SPIELRUNDE_FORMULEX_SPALTEN, true);
    }

    // ── System-Builder ──────────────────────────────────────────────────────

    /**
     * Quellen für die Schweizer Rangliste: Meldeliste + alle existierenden
     * Schweizer-Spielrunden (sortiert nach Runden-Nr).
     */
    public static List<SignaturQuelle> fuerSchweizer(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("SCHWEIZER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELDELISTE));
        sammelePraefixSchluessel(xDoc, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_SPIELRUNDE_PREFIX,
                "SCHWEIZER-SPIELRUNDE-", quellen, SignaturQuellen::spielrundeSchweizer);
        return quellen;
    }

    /** Quellen für Maastrichter Vorrunden-Rangliste. */
    public static List<SignaturQuelle> fuerMaastrichter(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("MAASTRICHTER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_MELDELISTE));
        sammelePraefixSchluessel(xDoc, SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX,
                "MAASTRICHTER-VORRUNDE-", quellen, SignaturQuellen::spielrundeSchweizer);
        return quellen;
    }

    /** Quellen für FormuleX Rangliste. */
    public static List<SignaturQuelle> fuerFormuleX(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("FORMULEX-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_FORMULEX_MELDELISTE));
        sammelePraefixSchluessel(xDoc, SheetMetadataHelper.SCHLUESSEL_FORMULEX_SPIELRUNDE_PREFIX,
                "FORMULEX-SPIELRUNDE-", quellen, SignaturQuellen::spielrundeFormuleX);
        return quellen;
    }

    // ── Ranglisten-Signaturen mit Konfigurations-Kontext ──────────────────────
    // Je eine Fabrik für Sync-Listener und Vollaufbau, damit beide denselben Hash bilden.

    /** Signatur der Schweizer Rangliste: Eingabe-Blätter plus Freilos-Punkte und Team-Anzeige. */
    public static EingabeSignatur schweizerRanglisteSignatur() {
        return new EingabeSignatur(SignaturQuellen::fuerSchweizer,
                xDoc -> schweizerFreilosKontext(xDoc) + ";" + ranglisteTeamAnzeigeKontext(xDoc));
    }

    /**
     * Signatur der Maastrichter Vorrunden-Rangliste (Schweizer Wertung): Eingabe-Blätter plus Freilos-Punkte und
     * Team-Anzeige.
     */
    public static EingabeSignatur maastrichterRanglisteSignatur() {
        return new EingabeSignatur(SignaturQuellen::fuerMaastrichter,
                xDoc -> schweizerFreilosKontext(xDoc) + ";" + ranglisteTeamAnzeigeKontext(xDoc));
    }

    /** Signatur der Formule-X-Rangliste: Eingabe-Blätter plus Freilos-Punkte und Team-Anzeige. */
    public static EingabeSignatur formuleXRanglisteSignatur() {
        return new EingabeSignatur(SignaturQuellen::fuerFormuleX,
                xDoc -> formuleXFreilosKontext(xDoc) + ";" + ranglisteTeamAnzeigeKontext(xDoc));
    }

    /** Signatur der Kaskade-Gruppenrangliste: Eingabe-Blätter plus Team-Anzeige. */
    public static EingabeSignatur kaskadeGruppenranglisteSignatur() {
        return new EingabeSignatur(SignaturQuellen::fuerKaskade, SignaturQuellen::ranglisteTeamAnzeigeKontext);
    }

    /** Quellen für Liga-Rangliste: Meldeliste + Spielplan. */
    public static List<SignaturQuelle> fuerLiga(XSpreadsheetDocument xDoc) {
        return List.of(
                meldelisteSchweizerLike("LIGA-MELDELISTE", SheetMetadataHelper.SCHLUESSEL_LIGA_MELDELISTE),
                new SignaturQuelle("LIGA-SPIELPLAN",
                        SheetMetadataHelper.SCHLUESSEL_LIGA_SPIELPLAN,
                        LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE,
                        /* maxZeilen */ 5000,
                        // Nur Eingaben: SPIELE_A(10),SPIELE_B(11),SPIELPNKT_A(12),SPIELPNKT_B(13) +
                        // Paarung TEAM_A_NR(14),TEAM_B_NR(15). PUNKTE_A(8)/PUNKTE_B(9) sind Formeln → raus.
                        Set.of(10, 11, 12, 13, 14, 15), true));
    }

    /** Quellen für Liga-Terminlisten: Meldeliste + alle im Aushang sichtbaren Spielplan-Daten. */
    public static List<SignaturQuelle> fuerLigaTermineProTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(
                meldelisteSchweizerLike("LIGA-TERMINE-MELDELISTE",
                        SheetMetadataHelper.SCHLUESSEL_LIGA_MELDELISTE),
                new SignaturQuelle("LIGA-TERMINE-SPIELPLAN",
                        SheetMetadataHelper.SCHLUESSEL_LIGA_SPIELPLAN,
                        LigaSpielPlanSheet.ERSTE_SPIELTAG_DATEN_ZEILE,
                        /* maxZeilen */ 5000,
                        // Nur Eingaben. PUNKTE_A/PUNKTE_B sind Formelspalten (aus SPIELE_A/B abgeleitet)
                        // → raus, sonst Hash-Flapping/Phantom-Rebuild beim Tabwechsel (analog fuerLiga).
                        Set.of(
                                LigaSpielPlanSheet.SPIEL_NR_SPALTE,
                                LigaSpielPlanSheet.DATUM_SPALTE,
                                LigaSpielPlanSheet.UHRZEIT_SPALTE,
                                LigaSpielPlanSheet.ORT_SPALTE,
                                LigaSpielPlanSheet.SPIELE_A_SPALTE,
                                LigaSpielPlanSheet.SPIELE_B_SPALTE,
                                LigaSpielPlanSheet.SPIELPNKT_A_SPALTE,
                                LigaSpielPlanSheet.SPIELPNKT_B_SPALTE,
                                LigaSpielPlanSheet.TEAM_A_NR_SPALTE,
                                LigaSpielPlanSheet.TEAM_B_NR_SPALTE),
                        true));
    }

    /** Quellen für JGJ-Rangliste. */
    public static List<SignaturQuelle> fuerJGJ(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("JGJ-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_JGJ_MELDELISTE));
        // JGJ-Spielplan ist ein einziges Sheet, kein Prefix-Set.
        quellen.add(new SignaturQuelle("JGJ-SPIELPLAN",
                SheetMetadataHelper.SCHLUESSEL_JGJ_SPIELPLAN,
                /* ersteZeile */ 2,
                /* maxZeilen */ 5000,
                // Nur Eingaben: SPIELPNKT_A(3),SPIELPNKT_B(4) + Paarung TEAM_A_NR(14),TEAM_B_NR(15).
                // NAME_A/B(1,2), EINGABE_VALIDIERUNG(5), SPIELE_A/B(12,13) sind Formeln → raus.
                Set.of(3, 4, 14, 15), true));
        return quellen;
    }

    /** Quellen für Trip-Tête-Rangliste. */
    public static List<SignaturQuelle> fuerTripTete(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("TRIPTETE-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_TRIPTETE_MELDELISTE));
        // Spielplan: nur Eingaben – Triplette/Doublette/Tête-Ergebnisse A/B (6..11) +
        // Paarung TEAM_A_NR(19),TEAM_B_NR(20). NAME(4,5), PUNKTE(12,13), SIEGE(14,15),
        // SP_PUNKTE(16,17) sind Formeln → raus.
        quellen.add(new SignaturQuelle("TRIPTETE-SPIELPLAN",
                SheetMetadataHelper.SCHLUESSEL_TRIPTETE_SPIELPLAN,
                /* ersteZeile */ 2,
                /* maxZeilen */ 5000,
                Set.of(6, 7, 8, 9, 10, 11, 19, 20), true));
        return quellen;
    }

    /** Quellen für Poule-Vorrunden-Rangliste. */
    public static List<SignaturQuelle> fuerPoule(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(meldelisteSchweizerLike("POULE-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_POULE_MELDELISTE));
        quellen.add(new SignaturQuelle("POULE-VORRUNDE",
                SheetMetadataHelper.SCHLUESSEL_POULE_VORRUNDE,
                POULE_VORRUNDE_ERSTE_DATEN_ZEILE, POULE_VORRUNDE_MAX_ZEILEN,
                POULE_VORRUNDE_SPALTEN, true));
        return quellen;
    }

    /** Quellen für Kaskade Gruppen-Rangliste. */
    public static List<SignaturQuelle> fuerKaskade(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(new SignaturQuelle("KASKADE-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_KASKADE_MELDELISTE,
                KASKADE_MELDELISTE_ERSTE_DATEN_ZEILE, MELDELISTE_MAX_ZEILEN,
                MELDELISTE_BREIT_SPALTEN, true));
        sammelePraefixSchluessel(xDoc, SheetMetadataHelper.SCHLUESSEL_KASKADE_RUNDE_PREFIX,
                "KASKADE-RUNDE-", quellen,
                (id, key) -> new SignaturQuelle(id, key,
                        KASKADE_SPIELRUNDE_ERSTE_DATEN_ZEILE, KASKADE_SPIELRUNDE_MAX_ZEILEN,
                        KASKADE_SPIELRUNDE_SPALTEN, true));
        return quellen;
    }

    // ── Teilnehmerlisten ──────────────────────────────────────────────────────
    // Teilnehmerlisten hängen – anders als Ranglisten – ausschließlich von der
    // Meldeliste ab (keine Spielrunden). Eigene stabileId pro System für getrennte
    // Hash-Persistierung. Whitelist deckt Nr, Namen und Aktiv-Status der Meldeliste ab.

    /** Quelle für die Schweizer-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerSchweizerTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("SCHWEIZER-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELDELISTE));
    }

    /** Quelle für die JGJ-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerJGJTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("JGJ-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_JGJ_MELDELISTE));
    }

    /** Quelle für die K.-O.-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerKoTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("KO-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_KO_MELDELISTE));
    }

    /** Quelle für die Trip-Tête-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerTripTeteTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("TRIPTETE-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_TRIPTETE_MELDELISTE));
    }

    /** Quelle für die Maastrichter-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerMaastrichterTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("MAASTRICHTER-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_MELDELISTE));
    }

    /** Quelle für die Formule-X-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerFormuleXTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("FORMULEX-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_FORMULEX_MELDELISTE));
    }

    /** Quelle für die Poule-A/B-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerPouleTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(meldelisteSchweizerLike("POULE-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_POULE_MELDELISTE));
    }

    /** Quelle für die Kaskaden-KO-Teilnehmerliste. */
    public static List<SignaturQuelle> fuerKaskadeTeilnehmer(XSpreadsheetDocument xDoc) {
        return List.of(new SignaturQuelle("KASKADE-TEILNEHMER-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_KASKADE_MELDELISTE,
                KASKADE_MELDELISTE_ERSTE_DATEN_ZEILE, MELDELISTE_MAX_ZEILEN,
                MELDELISTE_BREIT_SPALTEN, true));
    }

    /**
     * Quellen für eine konkrete Supermelee-Spieltag-Rangliste:
     * Meldeliste + alle Spielrunden dieses Spieltags.
     */
    public static List<SignaturQuelle> fuerSupermeleeSpieltag(XSpreadsheetDocument xDoc,
            int spieltagNr) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(new SignaturQuelle("SUPERMELEE-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_MELDELISTE,
                SUPERMELEE_MELDELISTE_ERSTE_DATEN_ZEILE, SUPERMELEE_MELDELISTE_MAX_ZEILEN,
                SUPERMELEE_MELDELISTE_SPALTEN, true));
        String prefix = SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_SPIELRUNDE_PREFIX
                + spieltagNr + "_";
        sammelePraefixSchluessel(xDoc, prefix,
                "SUPERMELEE-SPIELTAG-" + spieltagNr + "-RUNDE-", quellen,
                (id, key) -> new SignaturQuelle(id, key,
                        SUPERMELEE_SPIELRUNDE_ERSTE_DATEN_ZEILE,
                        SUPERMELEE_SPIELRUNDE_MAX_ZEILEN,
                        SUPERMELEE_SPIELRUNDE_SPALTEN, true));
        return quellen;
    }

    /**
     * Quellen für eine Supermelee-Spieltag-Teilnehmerliste: nur Meldeliste,
     * mit eng gefasster Whitelist (Namen + Spieltag-Aktiv-Spalten, ohne Spieler-Nr).
     * <p>
     * Der {@code spieltagNr}-Parameter ist Teil der Signatur, damit unterschiedliche
     * Spieltage eigenständige Hashes erzeugen (die stabile Quell-ID enthält die Nr).
     */
    public static List<SignaturQuelle> fuerSupermeleeTeilnehmer(XSpreadsheetDocument xDoc,
            int spieltagNr) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(new SignaturQuelle(
                "SUPERMELEE-TEILNEHMER-MELDELISTE-" + spieltagNr,
                SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_MELDELISTE,
                SUPERMELEE_MELDELISTE_ERSTE_DATEN_ZEILE, SUPERMELEE_MELDELISTE_MAX_ZEILEN,
                SUPERMELEE_TEILNEHMER_SPALTEN, true));
        return quellen;
    }

    /**
     * Quellen für Supermelee-Endrangliste: Meldeliste + alle Spieltag-Ranglisten
     * (sortiert nach Spieltag-Nr).
     */
    public static List<SignaturQuelle> fuerSupermeleeEnd(XSpreadsheetDocument xDoc) {
        List<SignaturQuelle> quellen = new ArrayList<>();
        quellen.add(new SignaturQuelle("SUPERMELEE-MELDELISTE",
                SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_MELDELISTE,
                SUPERMELEE_MELDELISTE_ERSTE_DATEN_ZEILE, SUPERMELEE_MELDELISTE_MAX_ZEILEN,
                SUPERMELEE_MELDELISTE_SPALTEN, true));
        sammelePraefixSchluessel(xDoc,
                SheetMetadataHelper.SCHLUESSEL_SPIELTAG_RANGLISTE_PREFIX,
                "SUPERMELEE-SPIELTAG-RANGLISTE-", quellen,
                (id, key) -> new SignaturQuelle(id, key,
                        SPIELTAG_RANGLISTE_ERSTE_DATEN_ZEILE, SPIELTAG_RANGLISTE_MAX_ZEILEN,
                        SPIELTAG_RANGLISTE_SPALTEN, false));
        return quellen;
    }

    // ── Zusatz-Kontext: Sortier-Konfiguration ──────────────────────────────────
    // Die Sortierung von Teilnehmer- und Checkin-Listen ist eine Dokument-Property,
    // keine Sheet-Zelle. Damit ein Wechsel der Sortierung in der Turnier-Konfiguration
    // einen einmaligen Re-Sync (= Umsortieren) der jeweiligen Liste auslöst, fließt der
    // Property-Wert über den {@link EingabeSignatur}-Zusatz-Kontext in den Hash ein.

    /** Zusatz-Kontext für Teilnehmerlisten: aktueller {@link TeilnehmerListeSortModus}. */
    public static String teilnehmerSortKontext(XSpreadsheetDocument xDoc) {
        return sortModusKontext(xDoc, BasePropertiesSpalte.KONFIG_PROP_TEILNEHMER_LISTE_SORT_MODUS);
    }

    /** Zusatz-Kontext für Checkin-Listen: aktueller {@link TeilnehmerListeSortModus}. */
    public static String checkinSortKontext(XSpreadsheetDocument xDoc) {
        return sortModusKontext(xDoc, BasePropertiesSpalte.KONFIG_PROP_CHECKIN_LISTE_SORT_MODUS);
    }

    private static String sortModusKontext(XSpreadsheetDocument xDoc, String propertySchluessel) {
        String wert = new DocumentPropertiesHelper(xDoc)
                .getStringProperty(propertySchluessel, TeilnehmerListeSortModus.NAME.getKey());
        return propertySchluessel + "=" + wert;
    }

    // ── Zusatz-Kontext: Freilos-Punkte ─────────────────────────────────────────
    // Schweizer (auch Maastrichter Vorrunde) und Formule X buchen Freilose beim Berechnen der Rangliste
    // mit den Freilos-Punkten (+/-) aus den Dokument-Properties. Ohne sie im Hash bliebe die Rangliste
    // nach einer Änderung in der Konfiguration veraltet. Die Defaults müssen denen der Konfiguration
    // entsprechen: Legt der erste Konfig-Zugriff die fehlende Property an, bleibt der Hash gleich.

    /** Zusatz-Kontext für Schweizer und Maastrichter: konfigurierte Freilos-Punkte. */
    public static String schweizerFreilosKontext(XSpreadsheetDocument xDoc) {
        return freilosKontext(xDoc, SchweizerPropertiesSpalte.KONFIG_PROP_FREISPIEL_PUNKTE_PLUS,
                SchweizerPropertiesSpalte.DEFAULT_FREISPIEL_PUNKTE_PLUS,
                SchweizerPropertiesSpalte.KONFIG_PROP_FREISPIEL_PUNKTE_MINUS,
                SchweizerPropertiesSpalte.DEFAULT_FREISPIEL_PUNKTE_MINUS);
    }

    /** Zusatz-Kontext für die Formule-X-Rangliste: konfigurierte Freilos-Punkte. */
    public static String formuleXFreilosKontext(XSpreadsheetDocument xDoc) {
        return freilosKontext(xDoc, FormuleXPropertiesSpalte.KONFIG_PROP_FREISPIEL_PUNKTE_PLUS,
                FormuleXPropertiesSpalte.DEFAULT_FREISPIEL_PUNKTE_PLUS,
                FormuleXPropertiesSpalte.KONFIG_PROP_FREISPIEL_PUNKTE_MINUS,
                FormuleXPropertiesSpalte.DEFAULT_FREISPIEL_PUNKTE_MINUS);
    }

    // ── Zusatz-Kontext: Team-Anzeige der Rangliste ─────────────────────────────
    // Die Namensspalte der Rangliste (Kopf, Inhalt, Sichtbarkeit) folgt der Property „Rangliste Team Anzeige“.
    // Ohne sie im Hash würde ein Wechsel erst mit der nächsten Eingabe sichtbar. Der Default muss dem der
    // Konfiguration entsprechen (alle Systeme: NAME).

    /** Zusatz-Kontext für Ranglisten mit wählbarer Team-Anzeige: gespeicherter Wert der Property. */
    public static String ranglisteTeamAnzeigeKontext(XSpreadsheetDocument xDoc) {
        String schluessel = TeamAnzeigePropertiesSpalte.KONFIG_PROP_RANGLISTE_TEAM_ANZEIGE;
        return schluessel + "=" + new DocumentPropertiesHelper(xDoc).getStringProperty(schluessel,
                TeamAnzeige.NAME.name());
    }

    private static String freilosKontext(XSpreadsheetDocument xDoc, String plusSchluessel, int plusDefault,
            String minusSchluessel, int minusDefault) {
        DocumentPropertiesHelper properties = new DocumentPropertiesHelper(xDoc);
        return plusSchluessel + "=" + properties.getIntProperty(plusSchluessel, plusDefault) + ";"
                + minusSchluessel + "=" + properties.getIntProperty(minusSchluessel, minusDefault);
    }

    // ── Helfer für Prefix-Suche ─────────────────────────────────────────────

    @FunctionalInterface
    private interface QuellenFabrik {
        SignaturQuelle erzeugen(String stabileId, String schluessel);
    }

    /**
     * Sucht alle Named-Range-Schlüssel mit dem Prefix, sortiert sie deterministisch
     * (lexikographisch nach Schlüsselname, was bei den verwendeten Schemata gleichbedeutend
     * mit "nach laufender Nummer" ist – siehe z.B. {@code __PTM_SCHWEIZER_SPIELRUNDE_3__}),
     * und fügt für jeden eine Quelle hinzu.
     */
    private static void sammelePraefixSchluessel(XSpreadsheetDocument xDoc, String prefix,
            String stabileIdPrefix, List<SignaturQuelle> ziel, QuellenFabrik fabrik) {
        String[] schluessel = SheetMetadataHelper.getSchluesselMitPrefix(xDoc, prefix);
        List<String> sortiert = new ArrayList<>(Arrays.asList(schluessel));
        sortiert.sort(Comparator.comparing(SignaturQuellen::numerischerSortierschluessel)
                .thenComparing(Comparator.naturalOrder()));
        for (String s : sortiert) {
            String suffix = s.startsWith(prefix) ? s.substring(prefix.length()) : s;
            String stabileId = stabileIdPrefix + entferneSchluesselSuffix(suffix);
            ziel.add(fabrik.erzeugen(stabileId, s));
        }
    }

    /**
     * Numerischer Sortierschlüssel: extrahiert die erste Zahl aus dem Namen für stabile
     * "nach Nummer"-Sortierung (1, 2, 3, …, 10, 11 – statt 1, 10, 11, 2, 3 lexikographisch).
     */
    private static long numerischerSortierschluessel(String name) {
        long nummer = 0;
        boolean gefunden = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c >= '0' && c <= '9') {
                nummer = nummer * 10 + (c - '0');
                gefunden = true;
            } else if (gefunden) {
                return nummer;
            }
        }
        return gefunden ? nummer : Long.MAX_VALUE;
    }

    /** Entfernt das abschließende {@code __} aus einem Named-Range-Suffix. */
    private static String entferneSchluesselSuffix(String suffix) {
        if (suffix.endsWith(SheetMetadataHelper.SCHLUESSEL_SUFFIX)) {
            return suffix.substring(0,
                    suffix.length() - SheetMetadataHelper.SCHLUESSEL_SUFFIX.length());
        }
        return suffix;
    }
}
