/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import com.google.gson.JsonObject;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.helper.cellvalue.NumberCellValue;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.PtmOnlineWebApi.Person;
import de.petanqueturniermanager.ptmonline.ui.PtmOnlineVerbindenTestZugang;
import de.petanqueturniermanager.basesheet.konfiguration.MeleeAnmeldungKonfiguration;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterGruppenModus;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterKonfigurationSheet;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterMeldeListeSheetNew;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterMeldeListeSheetUpdate;
import de.petanqueturniermanager.maastrichter.spielrunde.MaastrichterSpielrundeSheetNaechste;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeleeAnmeldungSheet;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetUpdate;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel.NeueMeldungTeilnahme;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeKonfigurationSheet;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeMode;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_New;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_Update;

/**
 * Grundlage der PTM-Online-Zusammenspiel-Tests: echtes Calc-Dokument mit Meldeliste (Schweizer oder Supermêlée),
 * verbunden über den echten Verbinden-Runner mit einem Turnier auf dem lokal gestarteten PTM-Online-Worker
 * ({@link LokalerPtmOnlineServer}). Jeder Test legt sein eigenes Online-Turnier an.
 * <p>
 * Die Zugangsdaten werden nur im Speicher ersetzt ({@link LibreOfficePtmOnlineSpeicher#setZugangsdatenForTest}); das
 * LibreOffice-Benutzerprofil mit den echten Zugangsdaten bleibt unberührt.
 */
abstract class BasePtmOnlineZusammenspielTest extends BaseCalcUITest {

    private static final Duration WARTEZEIT = Duration.ofSeconds(30);

    protected static LokalerPtmOnlineServer server;
    protected static PtmOnlineWebApi online;

    /** Turniersystem des Dokuments; bei Supermêlée zusätzlich der verbundene Spieltag. */
    protected TurnierSystem system;
    protected Integer spieltagNr;
    /** Online-Anmeldetyp: „forme“ (Teams), „melee“ (Einzelne, Teams entstehen in PTM) oder „supermelee“. */
    protected String anmeldeTyp;
    /** Turniersystem online (z. B. „schweizer“, „rangliste“, „ko“). */
    protected String onlineTyp;
    protected MeldelisteZiel ziel;
    protected PtmOnlineRegistrationMapping mapping;
    protected String turnierId;
    /** Zuletzt ausgeloste Schweizer Spielrunde. */
    protected SchweizerSpielrundeSheetNaechste letzteRunde;

    @BeforeAll
    static void lokalenWorkerStarten() {
        server = LokalerPtmOnlineServer.get();
        online = new PtmOnlineWebApi(server);
    }

    @BeforeEach
    void zugangSetzen() {
        MessageBox.setDialogeUeberspringen(true);
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(server.zugangsdaten());
        // Im Betrieb startet die Extension den Beobachter; er verschickt die gepufferten Aufträge nach einem
        // Turnier-Kommando (z. B. den Turnierstart) im Hintergrund. In der Test-JVM übernimmt das der Test.
        PtmOnlineLiveBeobachter.init(wkingSpreadsheet.getxContext());
    }

    /**
     * Läuft vor {@link de.petanqueturniermanager.BaseCalcUITest#afterTest()} (JUnit führt {@code @AfterEach} der
     * Unterklasse zuerst aus). Erst die Hintergrundläufe abwarten, dann schließt die Basisklasse das Dokument: Der
     * Live-Beobachter erfasst nach einem Versand (z.&nbsp;B. einer Ablehnung) noch im eigenen SheetRunner, während
     * die Wartebedingung des Tests schon erfüllt ist. Schloss der Test das Dokument mittendrin, griff der Runner beim
     * Wiederherstellen des Blattschutzes auf ein entsorgtes Blatt zu (ERROR-Log, Test rot).
     */
    @AfterEach
    void zugangZuruecksetzen() throws Exception {
        warteBisKeineVerarbeitungLaeuft();
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(null);
        MessageBox.setDialogeUeberspringen(false);
        if (turnierId != null) {
            PtmOnlineLiveSync.vergessen(wkingSpreadsheet.getWorkingSpreadsheetDocument(), turnierId);
        }
    }

    /** Online-Turnier (Schweizer, Formée) und leere lokale Meldeliste in derselben Formation. */
    protected void turnierAnlegen(Formation formation, LocalDate datum) throws Exception {
        turnierAnlegen(formation, datum, new JsonObject());
    }

    /**
     * Wie {@link #turnierAnlegen(Formation, LocalDate)}; das Online-Turnier erhält zusätzlich die übergebenen
     * Einstellungen (sie dürfen bewusst vom Dokument abweichen, z.&nbsp;B. Formation oder Ranglistenmodus).
     */
    protected void turnierAnlegen(Formation formation, LocalDate datum, JsonObject onlineEinstellungen)
            throws Exception {
        schweizerAnlegen("forme", formation, datum, onlineEinstellungen);
        ziel = MeldelisteZielFactory.fuerPtmOnline(wkingSpreadsheet).orElseThrow();
    }

    /**
     * Schweizer mit Mêlée-Anmeldung: online melden sich Einzelne an, lokal stehen sie in der Mêlée-Anmeldeliste
     * (Sync-Ziel), die Teams der Formation entstehen erst beim Übernehmen in die Meldeliste.
     */
    protected void meleeTurnierAnlegen(Formation formation, LocalDate datum) throws Exception {
        schweizerAnlegen("melee", formation, datum, new JsonObject());
        MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
        wieImSheetRunner(() -> new SchweizerMeleeAnmeldungSheet(wkingSpreadsheet).generate());
        ziel = MeldelisteZielFactory.fuerPtmOnline(wkingSpreadsheet).orElseThrow();
    }

    private void schweizerAnlegen(String typ, Formation formation, LocalDate datum, JsonObject onlineEinstellungen)
            throws Exception {
        system = TurnierSystem.SCHWEIZER;
        spieltagNr = null;
        anmeldeTyp = typ;
        onlineTyp = "schweizer";
        String onlineFormation = onlineEinstellungen.has("formation")
                ? onlineEinstellungen.get("formation").getAsString()
                : formation.name().toLowerCase(Locale.ROOT);
        turnierId = online.turnierAnlegen("E2E " + getClass().getSimpleName(), "schweizer", anmeldeTyp,
                onlineFormation, datum, onlineEinstellungen);
        // Teamname-Spalte wie beim Verbinden eines leeren Dokuments: genau dann, wenn online Teamnamen erfasst werden.
        boolean teamnameSpalte = onlineEinstellungen.has("teamNameEnabled")
                && onlineEinstellungen.get("teamNameEnabled").getAsBoolean();
        new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(formation, teamnameSpalte, false);
        docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, system.getId());
        dokumentSchalterWieOnline(onlineEinstellungen);
    }

    /**
     * Das verbundene Dokument ist Master und überträgt Live-Ansicht und Ergebnismeldung (Default an). Was ein Test
     * online vorgibt, setzt er deshalb auch im Dokument. Ergebnismeldungen prüft hier die Turnierleitung in der
     * Konfliktliste; das direkte Eintragen schaltet ein Test ausdrücklich ein.
     */
    protected void dokumentSchalterWieOnline(JsonObject onlineEinstellungen) {
        if (onlineEinstellungen.has("liveViewEnabled")) {
            docPropHelper.setBooleanProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_LIVE_ANSICHT,
                    onlineEinstellungen.get("liveViewEnabled").getAsBoolean());
        }
        if (onlineEinstellungen.has("playerResultReportingEnabled")) {
            docPropHelper.setBooleanProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNISMELDUNG,
                    onlineEinstellungen.get("playerResultReportingEnabled").getAsBoolean());
        }
        docPropHelper.setStringProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE,
                ErgebnisFreigabe.TURNIERLEITUNG.getKey());
    }

    /**
     * Maastrichter: Online-Turnier (Formée) und leere lokale Meldeliste. Vorrunden im Schweizer System, danach
     * KO-Finalgruppen à {@code gruppenGroesse} Teams; im Turnierbaum stehen Teamnummern, keine Bahnen.
     */
    protected void maastrichterTurnierAnlegen(Formation formation, LocalDate datum, JsonObject onlineEinstellungen,
            int anzVorrunden, int gruppenGroesse) throws Exception {
        system = TurnierSystem.MAASTRICHTER;
        spieltagNr = null;
        anmeldeTyp = "forme";
        onlineTyp = "maastrichter";
        turnierId = online.turnierAnlegen("E2E " + getClass().getSimpleName(), onlineTyp, anmeldeTyp,
                formation.name().toLowerCase(Locale.ROOT), datum, onlineEinstellungen);
        docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, system.getId());
        dokumentSchalterWieOnline(onlineEinstellungen);
        MaastrichterKonfigurationSheet konfiguration = new MaastrichterKonfigurationSheet(wkingSpreadsheet);
        konfiguration.setAnzVorrunden(anzVorrunden);
        konfiguration.setGruppenGroesse(gruppenGroesse);
        konfiguration.setMaastrichterGruppenModus(MaastrichterGruppenModus.NACH_GROESSE);
        konfiguration.setSpielbaumTeamAnzeige(TeamAnzeige.NR);
        konfiguration.setSpielbaumSpielbahn(SpielrundeSpielbahn.X);
        wieImSheetRunner(() -> new MaastrichterMeldeListeSheetNew(wkingSpreadsheet).erstelleMeldeliste(formation,
                false, false, TeamAnzeige.NR));
        ziel = MeldelisteZielFactory.fuerPtmOnline(wkingSpreadsheet).orElseThrow();
    }

    /** Leere Supermêlée-Meldeliste (Triplette) mit Spieltag 1 als aktivem Spieltag. */
    protected void supermeleeMeldelisteAnlegen() throws Exception {
        system = TurnierSystem.SUPERMELEE;
        anmeldeTyp = "supermelee";
        onlineTyp = "rangliste";
        new MeldeListeSheet_New(wkingSpreadsheet).createMeldelisteWithParams(SuperMeleeMode.Triplette);
        docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, system.getId());
        aktivenSpieltagUebernehmen();
    }

    /**
     * Jeder Supermêlée-Spieltag ist online ein eigenes Turnier (E-25): legt es an; verbunden wird es mit dem aktiven
     * Spieltag.
     */
    protected void supermeleeSpieltagOnlineAnlegen(LocalDate datum) throws Exception {
        turnierId = online.turnierAnlegen("E2E Supermêlée Spieltag " + spieltagNr, "rangliste", "supermelee",
                "triplette", datum);
    }

    /** Nach einem Spieltagwechsel: Spieltag-Nr und Sync-Ziel des neuen aktiven Spieltags. */
    protected void aktivenSpieltagUebernehmen() throws Exception {
        spieltagNr = new SuperMeleeKonfigurationSheet(wkingSpreadsheet).getAktiveSpieltag().getNr();
        ziel = MeldelisteZielFactory.fuerPtmOnline(wkingSpreadsheet).orElseThrow();
        mapping = null;
    }

    /** Wie „Verbinden“ im Menü: Server-Bindung, Blatt „PTMOnline Sync“, Schreib-Lease. */
    protected void verbinden() throws Exception {
        OnlineTournamentDto turnier = new OnlineTournamentDto();
        turnier.id = turnierId;
        turnier.name = "E2E";
        turnier.type = onlineTyp;
        turnier.registrationType = anmeldeTyp;
        turnier.status = "registration";
        assertThat(PtmOnlineVerbindenTestZugang.verbinden(wkingSpreadsheet, system, spieltagNr,
                server.zugangsdaten(), turnier, BasePtmOnlineZusammenspielTest::starteUndWarte))
                .as("Verbinden erfolgreich").isTrue();
        mapping = new PtmOnlineRegistrationMapping(wkingSpreadsheet, system, spieltagNr);
        assertThat(mapping.getTournamentId()).contains(turnierId);
    }

    /** Manueller Abgleich (Menü „Abgleichen“). */
    protected void abgleichen() throws Exception {
        PtmOnlineAbgleichSheetRunner runner = new PtmOnlineAbgleichSheetRunner(wkingSpreadsheet, system, spieltagNr,
                server.zugangsdaten(), mapping, turnierId, ziel);
        starteUndWarte(runner);
        assertThat(runner.isLetzterLaufFehlgeschlagen()).as("Abgleich ohne Fehler").isFalse();
    }

    /** Vor Ort erfasste Meldung (noch nicht eingecheckt); liefert die 1-basierte Zeile. */
    protected int lokaleMeldung(Person... personen) throws Exception {
        List<SpielerMitVerein> spieler = new ArrayList<>();
        for (Person person : personen) {
            spieler.add(new SpielerMitVerein(0, person.vorname(), person.nachname(), null, null, List.of(), List.of(),
                    null));
        }
        // Wie die Erfassung über die Spieler-Datenbank: im Blattschutz-Scope (der Turnier-Modus kann schon an sein).
        int[] zeile = new int[1];
        wieImSheetRunner(() -> zeile[0] = ziel.schreibeBlockUndLiefereZeile(spieler, NeueMeldungTeilnahme.INAKTIV));
        return zeile[0];
    }

    /**
     * Check-in wie die Turnierleitung vor Ort: Aktiv-Spalte bzw. bei Supermêlée die Spalte des aktiven Spieltags
     * (Eintrag = am Spieltag gemeldet).
     */
    protected void einchecken(int zeile1Basiert) throws Exception {
        if (system == TurnierSystem.SUPERMELEE) {
            MeldeListeSheet_Update meldeliste = new MeldeListeSheet_Update(wkingSpreadsheet);
            sheetHlp.setNumberValueInCell(NumberCellValue.from(meldeliste.getXSpreadSheet(),
                    Position.from(meldeliste.spieltagSpalte(SpielTagNr.from(spieltagNr)), zeile1Basiert - 1))
                    .setValue(1));
            return;
        }
        SchweizerMeldeListeSheetUpdate meldeliste = system == TurnierSystem.MAASTRICHTER
                ? new MaastrichterMeldeListeSheetUpdate(wkingSpreadsheet)
                : new SchweizerMeldeListeSheetUpdate(wkingSpreadsheet);
        sheetHlp.setNumberValueInCell(NumberCellValue.from(meldeliste.getXSpreadSheet(),
                Position.from(meldeliste.getAktivSpalte(), zeile1Basiert - 1))
                .setValue(SchweizerMeldeListeSheetUpdate.AKTIV_WERT_NIMMT_TEIL));
    }

    protected int zeile(Person person) {
        int zeile = ziel.findeZeileMitName(person.name());
        assertThat(zeile).as("Zeile von %s", person.name()).isPositive();
        return zeile;
    }

    /** Namen je Meldelistenzeile, sortiert – eine Meldung je Eintrag. */
    protected Map<Integer, Set<String>> lokaleMeldungen() {
        Map<Integer, Set<String>> meldungen = new LinkedHashMap<>();
        for (MeldelisteSpielerDaten spieler : ziel.leseAlleSpielerRoh()) {
            meldungen.computeIfAbsent(spieler.zeile1Basiert(), z -> new TreeSet<>())
                    .add(spieler.vorname() + " " + spieler.nachname());
        }
        return meldungen;
    }

    protected static Set<String> namen(Person... personen) {
        Set<String> namen = new TreeSet<>();
        Arrays.stream(personen).map(Person::name).forEach(namen::add);
        return namen;
    }

    /** Namen „Vorname Nachname“ aller Personen einer Online-Anmeldung. */
    protected static Set<String> personen(JsonObject anmeldung) {
        Set<String> namen = new TreeSet<>();
        for (String praefix : List.of("", "partner", "partner2")) {
            String vorname = praefix.isEmpty() ? "firstName" : praefix + "FirstName";
            String nachname = praefix.isEmpty() ? "lastName" : praefix + "LastName";
            if (anmeldung.has(vorname) && !anmeldung.get(vorname).isJsonNull()) {
                namen.add(anmeldung.get(vorname).getAsString() + " " + anmeldung.get(nachname).getAsString());
            }
        }
        return namen;
    }

    /** Die Online-Anmeldung mit genau diesen Personen, z. B. die einer vor Ort erfassten und hochgeladenen Meldung. */
    protected JsonObject onlineAnmeldungVon(Person... team) throws Exception {
        Set<String> gesucht = namen(team);
        return online.anmeldungen(turnierId).stream().filter(a -> personen(a).equals(gesucht)).findFirst()
                .orElseThrow(() -> new AssertionError("Keine Online-Anmeldung mit " + gesucht));
    }

    /** Konfliktarten der offenen Fälle in der Konfliktliste (Schlüssel „ART|uuid|ids“). */
    protected Set<KonfliktArt> konfliktArten() throws Exception {
        Set<KonfliktArt> arten = new TreeSet<>();
        for (String schluessel : mapping.konfliktListe().leseFaelle().keySet()) {
            arten.add(KonfliktArt.valueOf(schluessel.substring(0, schluessel.indexOf('|'))));
        }
        return arten;
    }

    /** Nächste Schweizer Spielrunde wie über das Menü; liefert die ausgelosten Team-Nummern. */
    protected Set<Integer> schweizerRundeAuslosen() throws Exception {
        return rundeAuslosen(new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet));
    }

    /** Nächste Maastrichter-Vorrunde (Schweizer System) wie über das Menü; liefert die ausgelosten Team-Nummern. */
    protected Set<Integer> maastrichterVorrundeAuslosen() throws Exception {
        return rundeAuslosen(new MaastrichterSpielrundeSheetNaechste(wkingSpreadsheet));
    }

    private Set<Integer> rundeAuslosen(SchweizerSpielrundeSheetNaechste runde) throws Exception {
        runde.getKonfigurationSheet().setSpielrundeSpielbahn(SpielrundeSpielbahn.N);
        warteBisKeineVerarbeitungLaeuft();
        wieImSheetRunner(runde::doRun);
        assertThat(runde.getXSpreadSheet()).as("Spielrunde angelegt").isNotNull();
        letzteRunde = runde;
        int erste = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
        Set<Integer> teams = new HashSet<>();
        for (RowData zeile : RangeHelper.from(runde.getXSpreadSheet(), wkingSpreadsheet.getWorkingSpreadsheetDocument(),
                RangePosition.from(SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, erste,
                        SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE, erste + 10))
                .getDataFromRange()) {
            for (int spalte = 0; spalte < 2; spalte++) {
                int nr = zeile.get(spalte).getIntVal(0);
                if (nr > 0) {
                    teams.add(nr);
                }
            }
        }
        return teams;
    }

    /** Vollständige Triplette-Teams, online angemeldet; Online-ID → Team. */
    protected Map<String, Person[]> vollstaendigeTeams(int anzahl) throws Exception {
        Map<String, Person[]> teams = new LinkedHashMap<>();
        for (int i = 1; i <= anzahl; i++) {
            Person[] team = { Person.gast("Voll" + i, "Erster"), Person.gast("Voll" + i, "Zweiter"),
                    Person.gast("Voll" + i, "Dritter") };
            teams.put(online.anmelden(turnierId, team), team);
        }
        return teams;
    }

    /** Paarungen der zuletzt ausgelosten Runde: {Blattzeile, Team A, Team B}. */
    protected List<int[]> paareImBlatt() throws Exception {
        int erste = SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE;
        List<int[]> paare = new ArrayList<>();
        int zeile = erste;
        for (RowData daten : RangeHelper.from(letzteRunde.getXSpreadSheet(),
                wkingSpreadsheet.getWorkingSpreadsheetDocument(),
                RangePosition.from(SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, erste,
                        SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE, erste + 10))
                .getDataFromRange()) {
            int teamA = daten.get(0).getIntVal(0);
            int teamB = daten.get(1).getIntVal(0);
            if (teamA > 0 && teamB > 0) {
                paare.add(new int[] { zeile, teamA, teamB });
            }
            zeile++;
        }
        return paare;
    }

    /** Ergebnis einer Partie der zuletzt ausgelosten Runde, wie die Turnierleitung es einträgt. */
    protected void ergebnisEintragen(int zeile, int punkteA, int punkteB) throws Exception {
        var blatt = letzteRunde.getXSpreadSheet();
        sheetHlp.setNumberValueInCell(NumberCellValue.from(blatt,
                Position.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE, zeile)).setValue(punkteA));
        sheetHlp.setNumberValueInCell(NumberCellValue.from(blatt,
                Position.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE, zeile)).setValue(punkteB));
    }

    /**
     * Direkte Aufrufe ({@code doRun()}, {@code uebernehmen()} …) laufen hier in einem echten SheetRunner statt nur im
     * Blattschutz-Scope: Der PTM-Online-Beobachter startet seinen Erfassungslauf nach jeder Dokumentänderung, sobald
     * kein Lauf aktiv ist. Ohne Laufsperre sperrte er am Ende seines Scopes die Blätter, während der Test noch schrieb
     * (leere RuntimeException aus {@code setFormulaArray}, meist im ersten Test der JVM).
     */
    @Override
    protected void wieImSheetRunner(LaufAktion aktion) throws Exception {
        TestLauf lauf = new TestLauf(aktion);
        starteUndWarte(lauf);
        if (lauf.fehler != null) {
            throw new AssertionError("Direkter Aufruf fehlgeschlagen", lauf.fehler);
        }
    }

    /** Führt eine Testaktion als Lauf aus; ihr Fehler wird an den Test zurückgegeben statt nur geloggt. */
    private final class TestLauf extends SheetRunner {

        private final LaufAktion aktion;
        private volatile Throwable fehler;

        TestLauf(LaufAktion aktion) {
            super(wkingSpreadsheet, docPropHelper.getTurnierSystemAusDocument(), "E2E");
            this.aktion = aktion;
        }

        @Override
        protected IKonfigurationSheet getKonfigurationSheet() {
            return null;
        }

        @Override
        protected void doRun() {
            try {
                aktion.ausfuehren();
            } catch (Exception | AssertionError e) {
                fehler = e;
            }
        }
    }

    /**
     * Startet einen Runner wie über das Menü und wartet auf sein Ende. Läuft gerade eine andere Verarbeitung (z. B. die
     * Erfassung des Beobachters nach einem Abgleich), weist PTM den Start mit „Verarbeitung läuft bereits“ ab – dann
     * wie die Turnierleitung erneut versuchen, statt den Lauf stillschweigend zu verlieren.
     */
    protected static void starteUndWarte(SheetRunner runner) throws Exception {
        Instant frist = Instant.now().plus(WARTEZEIT);
        while (true) {
            warteBisKeineVerarbeitungLaeuft();
            runner.start();
            if (runner.getState() != Thread.State.NEW) {
                runner.join();
                return;
            }
            if (Instant.now().isAfter(frist)) {
                throw new AssertionError("Runner nicht gestartet, Verarbeitung blockiert: " + runner.getClass());
            }
            Thread.sleep(100);
        }
    }

    /** Für Kommandos, die der Test direkt im eigenen Thread ausführt (doRun): erst laufende Verarbeitung abwarten. */
    protected static void warteBisKeineVerarbeitungLaeuft() throws Exception {
        warteBis("keine laufende Verarbeitung", () -> !SheetRunner.isRunning());
    }

    /** Wartet auf einen asynchron übertragenen Stand (Auftragsversand im Hintergrund). */
    protected static void warteBis(String was, Callable<Boolean> bedingung) throws Exception {
        Instant frist = Instant.now().plus(WARTEZEIT);
        while (!Boolean.TRUE.equals(bedingung.call())) {
            if (Instant.now().isAfter(frist)) {
                throw new AssertionError("Nicht erreicht nach " + WARTEZEIT.toSeconds() + " s: " + was);
            }
            Thread.sleep(500);
        }
    }
}
