package de.petanqueturniermanager.helper.sheetsync;

import static com.google.common.base.Preconditions.checkNotNull;

import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.IntFunction;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.frame.XModel;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSpreadsheetView;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.turnierevent.ITurnierEvent;
import de.petanqueturniermanager.comp.turnierevent.ITurnierEventListener;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.perflog.PerfLog;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.supermelee.SpielTagNr;

/**
 * Reagiert auf Sheet-Aktivierungen (Tab-Wechsel, Fenster-Fokus) und löst einen Sheet-Sync
 * <b>nur dann</b> aus, wenn sich die semantisch relevanten Eingangsdaten seit dem letzten
 * Rebuild geändert haben.
 * <p>
 * Die Aktivierungs-Events kommen vom zentralen {@link SheetAktivierungsDispatcher}
 * (dieser Listener ist ein {@link SheetAktivierungsHandler} und registriert selbst
 * <b>keinen</b> UNO-Selection-Listener mehr).
 * <p>
 * Erkennung über kanonische SHA-256-Signatur ({@link EingabeSignatur}), Vergleich
 * mit persistiertem Hash im Dokument ({@link SheetSyncSignaturStore}). Trigger werden vor
 * dem Hash-Check über den {@link SheetSyncDebouncer} entkoppelt, damit Event-Stürme
 * zu einem Check zusammengezogen werden und der Hash-Check nicht im UI-Thread läuft.
 * <p>
 * Generisch nutzbar für jede Sheet-Art, deren Daten aus einer Eingabe-Quelle abgeleitet
 * werden (Rangliste aus Meldeliste+Spielrunden, Teilnehmerliste aus Meldeliste, …).
 * <p>
 * Architekturregeln siehe {@code turniersysteme/RANGLISTE_LISTENER.md}.
 * <p>
 * Zusätzlich {@link ITurnierEventListener}: Ein {@code PropertiesChanged}-Event (z.B.
 * Wechsel des Sortiermodus im Konfig-Dialog) ist nicht aus Sheet-Zellen ableitbar und
 * löst daher keine Sheet-Aktivierung aus. Reagiert der Listener auf das Event,
 * wird – sofern das Ziel-Sheet gerade aktiv ist – sofort ein Hash-Check geplant; bei
 * geänderter Signatur (Sortier-Zusatzkontext) folgt der Re-Sync live.
 * <p>
 * Ohne Tab-Wechsel zieht der {@link SheetSyncNachzieher} alle Einträge synchron nach
 * ({@link #zieheNach}), bevor Webserver, PTM-Online-Live oder ein Export abgeleitete Blätter lesen.
 * Jeder Neuaufbau läuft ohne Eintrag in der Rückgängig-Liste.
 */
public final class SheetSyncListener implements SheetAktivierungsHandler, ITurnierEventListener {

    private static final Logger logger = LogManager.getLogger(SheetSyncListener.class);

    /** Safety-Revalidation: nach diesem Intervall wird der gespeicherte Hash neu bestätigt. */
    private static final Duration VERIFY_INTERVAL = Duration.ofMinutes(10);

    private final XComponentContext xContext;
    private final BiPredicate<XSpreadsheetDocument, XSpreadsheet> zielSheetMatch;
    private final TurnierSystem erwartesTurnierSystem;
    private final BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory;
    /** Signatur-Engine pro (Doc, Ziel-Sheet). Spieltag-Variante: dynamisch pro Spieltag-Nr. */
    private final BiFunction<XSpreadsheetDocument, XSpreadsheet, EingabeSignatur> signaturLieferant;
    /** Persistenz-Schlüssel pro (Doc, Ziel-Sheet). Spieltag-Variante: inkl. Nr. */
    private final BiFunction<XSpreadsheetDocument, XSpreadsheet, String> schluesselLieferant;
    /** Fester Persistenz-Schlüssel bzw. Präfix der dynamischen Schlüssel – benennt den Eintrag ohne Dokument. */
    private final String schluesselKennung;
    /** Export-Ausgaben für {@link NachziehModus#FEHLENDE_ANLEGEN}; {@code null} ohne. */
    private final SheetSyncAusgabe.Lieferant exportAusgaben;
    /** {@code false}: Update baut Blätter neu an – nicht im Hintergrund ({@link NachziehModus#NUR_VORHANDENE}). */
    private final boolean imHintergrund;

    /**
     * forceNextCheck pro (Doc-IdentityHash + Schlüssel): gesetzt nach erschöpften
     * Transient-Retries oder bei abgelaufener Safety-Revalidation. Beim nächsten Trigger
     * wird der Skip-Pfad umgangen.
     */
    private final ConcurrentHashMap<String, Boolean> forceNextCheck = new ConcurrentHashMap<>();

    // ── Factory-Methoden ────────────────────────────────────────────────────

    /**
     * Erzeugt einen Listener für Sheets mit festem Named-Range-Schlüssel.
     */
    public static SheetSyncListener fuerSchluessel(
            XComponentContext xContext,
            String namedRangeKey,
            TurnierSystem erwartesTurnierSystem,
            EingabeSignatur signatur,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        return new SheetSyncListener(xContext,
                (xDoc, sheet) -> SheetMetadataHelper.istRegistriertesSheet(xDoc, sheet, namedRangeKey),
                erwartesTurnierSystem,
                (xDoc, sheet) -> signatur,
                (xDoc, sheet) -> namedRangeKey,
                namedRangeKey, runnerFactory);
    }

    /**
     * Erzeugt einen Listener, der ein Eingabe-Blatt nachzieht, sobald ein <b>anderes</b> Blatt aktiviert wird –
     * also beim Verlassen des Eingabe-Blatts. Für Blätter, deren Abgleich das Blatt selbst ändert (Nummern
     * vergeben): Während der Eingabe darin läuft nichts. Persistenz-Schlüssel ist der Schlüssel des Eingabe-Blatts.
     */
    public static SheetSyncListener beimVerlassen(
            XComponentContext xContext,
            String eingabeBlattSchluessel,
            TurnierSystem erwartesTurnierSystem,
            EingabeSignatur signatur,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        return new SheetSyncListener(xContext,
                (xDoc, sheet) -> !SheetMetadataHelper.istRegistriertesSheet(xDoc, sheet, eingabeBlattSchluessel),
                erwartesTurnierSystem,
                (xDoc, sheet) -> signatur,
                (xDoc, sheet) -> eingabeBlattSchluessel,
                eingabeBlattSchluessel, runnerFactory);
    }

    /**
     * Erzeugt einen Listener für dynamisch nummerierte Sheets mit gemeinsamem
     * Persistenz-Schlüssel. Alle passenden Sheets teilen sich denselben Hash, weil ein
     * Rebuild die komplette Sheet-Gruppe aktualisiert.
     */
    public static SheetSyncListener fuerSchluesselPraefix(
            XComponentContext xContext,
            String namedRangeKey,
            String namedRangePrefix,
            TurnierSystem erwartesTurnierSystem,
            EingabeSignatur signatur,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        return new SheetSyncListener(xContext,
                (xDoc, sheet) -> SheetMetadataHelper.istRegistriertesSheet(xDoc, sheet, namedRangeKey)
                        || SheetMetadataHelper.hatPraefixSchluessel(xDoc, sheet, namedRangePrefix),
                erwartesTurnierSystem,
                (xDoc, sheet) -> signatur,
                (xDoc, sheet) -> namedRangeKey,
                namedRangeKey, runnerFactory);
    }

    /**
     * Erzeugt einen Listener für Supermelee-Spieltag-Ranglisten (dynamische Schlüssel).
     * Pro Spieltag-Nr gibt es eine eigene Signatur und einen eigenen Persistenz-Schlüssel.
     *
     * @param signaturProSpieltagNr  Funktion {@code spieltagNr → EingabeSignatur}.
     *                               Wird intern pro Nr gecached.
     */
    public static SheetSyncListener fuerSpieltagRangliste(
            XComponentContext xContext,
            TurnierSystem erwartesTurnierSystem,
            IntFunction<EingabeSignatur> signaturProSpieltagNr,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        return fuerSpieltagSheet(xContext, erwartesTurnierSystem,
                SheetMetadataHelper::findeSpieltagNr,
                "SUPERMELEE_SPIELTAG_",
                signaturProSpieltagNr, runnerFactory);
    }

    /**
     * Erzeugt einen Listener für Supermelee-Spieltag-Teilnehmerlisten.
     * Pro Spieltag-Nr gibt es eine eigene Signatur und einen eigenen Persistenz-Schlüssel.
     */
    public static SheetSyncListener fuerSpieltagTeilnehmer(
            XComponentContext xContext,
            TurnierSystem erwartesTurnierSystem,
            IntFunction<EingabeSignatur> signaturProSpieltagNr,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        return fuerSpieltagSheet(xContext, erwartesTurnierSystem,
                SheetMetadataHelper::findeTeilnehmerSpieltagNr,
                "SUPERMELEE_TEILNEHMER_",
                signaturProSpieltagNr, runnerFactory);
    }

    /**
     * Generischer Spieltag-Sheet-Listener: matcht alle Sheets, für die der
     * {@code spieltagNrLookup} eine Nr liefert, und persistiert pro Nr.
     */
    public static SheetSyncListener fuerSpieltagSheet(
            XComponentContext xContext,
            TurnierSystem erwartesTurnierSystem,
            BiFunction<XSpreadsheetDocument, XSpreadsheet, Optional<SpielTagNr>> spieltagNrLookup,
            String persistenzPrefix,
            IntFunction<EingabeSignatur> signaturProSpieltagNr,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        ConcurrentHashMap<Integer, EingabeSignatur> cache = new ConcurrentHashMap<>();
        BiFunction<XSpreadsheetDocument, XSpreadsheet, Optional<Integer>> nrLookup =
                (xDoc, sheet) -> spieltagNrLookup.apply(xDoc, sheet).map(SpielTagNr::getNr);
        return new SheetSyncListener(xContext,
                (xDoc, sheet) -> nrLookup.apply(xDoc, sheet).isPresent(),
                erwartesTurnierSystem,
                (xDoc, sheet) -> nrLookup.apply(xDoc, sheet)
                        .map(n -> cache.computeIfAbsent(n, signaturProSpieltagNr::apply))
                        .orElse(null),
                (xDoc, sheet) -> nrLookup.apply(xDoc, sheet)
                        .map(n -> persistenzPrefix + n).orElse(null),
                persistenzPrefix, runnerFactory);
    }

    SheetSyncListener(XComponentContext xContext,
            BiPredicate<XSpreadsheetDocument, XSpreadsheet> zielSheetMatch,
            TurnierSystem erwartesTurnierSystem,
            BiFunction<XSpreadsheetDocument, XSpreadsheet, EingabeSignatur> signaturLieferant,
            BiFunction<XSpreadsheetDocument, XSpreadsheet, String> schluesselLieferant,
            String schluesselKennung,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory) {
        this(xContext, zielSheetMatch, erwartesTurnierSystem, signaturLieferant, schluesselLieferant,
                schluesselKennung, runnerFactory, null, true);
    }

    private SheetSyncListener(XComponentContext xContext,
            BiPredicate<XSpreadsheetDocument, XSpreadsheet> zielSheetMatch,
            TurnierSystem erwartesTurnierSystem,
            BiFunction<XSpreadsheetDocument, XSpreadsheet, EingabeSignatur> signaturLieferant,
            BiFunction<XSpreadsheetDocument, XSpreadsheet, String> schluesselLieferant,
            String schluesselKennung,
            BiFunction<WorkingSpreadsheet, XSpreadsheet, SheetRunner> runnerFactory,
            SheetSyncAusgabe.Lieferant exportAusgaben, boolean imHintergrund) {
        this.xContext = checkNotNull(xContext);
        this.zielSheetMatch = checkNotNull(zielSheetMatch);
        this.erwartesTurnierSystem = checkNotNull(erwartesTurnierSystem);
        this.signaturLieferant = checkNotNull(signaturLieferant);
        this.schluesselLieferant = checkNotNull(schluesselLieferant);
        this.schluesselKennung = checkNotNull(schluesselKennung);
        this.runnerFactory = checkNotNull(runnerFactory);
        this.exportAusgaben = exportAusgaben;
        this.imHintergrund = imHintergrund;
    }

    /**
     * Ergänzt Ausgaben, die vor einem Export ({@link NachziehModus#FEHLENDE_ANLEGEN}) zusätzlich nachgezogen
     * werden: fehlende Blätter anlegen, abhängige Blätter (z.&nbsp;B. Direktvergleich) neu aufbauen.
     */
    public SheetSyncListener mitExportAusgaben(SheetSyncAusgabe.Lieferant ausgaben) {
        return new SheetSyncListener(xContext, zielSheetMatch, erwartesTurnierSystem, signaturLieferant,
                schluesselLieferant, schluesselKennung, runnerFactory, checkNotNull(ausgaben), imHintergrund);
    }

    /**
     * Für Einträge, deren Update Blätter löscht und neu anlegt (kein reines Datenbereich-Update): beim
     * Hintergrund-Nachziehen ({@link NachziehModus#NUR_VORHANDENE}) auslassen, da ein Blattwechsel den Anwender
     * aus seiner Eingabe reißen könnte. Tab-Wechsel und Export bleiben unverändert.
     */
    public SheetSyncListener nichtImHintergrund() {
        return new SheetSyncListener(xContext, zielSheetMatch, erwartesTurnierSystem, signaturLieferant,
                schluesselLieferant, schluesselKennung, runnerFactory, exportAusgaben, false);
    }

    public TurnierSystem getTurnierSystem() {
        return erwartesTurnierSystem;
    }

    /** Fester Persistenz-Schlüssel oder, bei je Spieltag eigenen Schlüsseln, deren gemeinsamer Präfix. */
    public String getSchluesselKennung() {
        return schluesselKennung;
    }

    /** Ob das Blatt ohne Tab-Wechsel nachgezogen wird ({@link NachziehModus#NUR_VORHANDENE}). */
    public boolean laeuftImHintergrund() {
        return imHintergrund;
    }

    private boolean istPassendesDokument(XSpreadsheetDocument xDoc) {
        return new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument() == erwartesTurnierSystem;
    }

    // ── Nachziehen ohne Tab-Wechsel (vom SheetSyncNachzieher) ───────────────

    /** Ein Ziel-Blatt mit seinem Persistenz-Schlüssel und seiner Signatur. */
    private record Ziel(String schluessel, XSpreadsheet sheet, EingabeSignatur signatur) {
    }

    /**
     * Prüft ohne zu schreiben, ob eines der vorhandenen Ziel-Blätter laut Signatur veraltet ist. Darf außerhalb
     * eines SheetRunners laufen (nur Lesezugriffe), Aufrufer prüft vorher das Turniersystem.
     */
    boolean istVeraltet(XSpreadsheetDocument xDoc, List<XSpreadsheet> blaetter) {
        if (!imHintergrund) {
            return false;
        }
        for (Ziel ziel : ziele(xDoc, blaetter)) {
            if (ziel.signatur().berechne(xDoc, 1) instanceof SignaturErgebnis.Ok ok
                    && !hashUnveraendert(xDoc, ziel.schluessel(), ok.hash())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Zieht alle veralteten Ziel-Blätter synchron nach. <b>Muss im laufenden SheetRunner laufen</b>; der Aufrufer
     * prüft vorher das Turniersystem und hält die Rückgängig-Liste gesperrt.
     *
     * @param blaetter alle Blätter des Dokuments (einmal je Durchlauf ermittelt)
     * @return {@code true}, wenn mindestens ein Blatt neu aufgebaut wurde
     */
    boolean zieheNach(WorkingSpreadsheet ws, List<XSpreadsheet> blaetter, NachziehModus modus,
            Runnable vorAenderung) throws GenerateException {
        if (modus == NachziehModus.NUR_VORHANDENE && !imHintergrund) {
            return false;
        }
        XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
        Set<String> erledigt = new HashSet<>();
        boolean aktualisiert = false;
        if (modus == NachziehModus.FEHLENDE_ANLEGEN && exportAusgaben != null) {
            for (SheetSyncAusgabe ausgabe : exportAusgaben.ermittle(ws)) {
                if (erledigt.add(ausgabe.persistenzSchluessel())) {
                    aktualisiert |= aktualisiere(xDoc, ausgabe, vorAenderung);
                }
            }
        }
        for (Ziel ziel : ziele(xDoc, blaetter)) {
            if (erledigt.add(ziel.schluessel())) {
                aktualisiert |= aktualisiere(xDoc, new SheetSyncAusgabe(ziel.schluessel(), ziel.signatur(), false,
                        () -> runnerFactory.apply(ws, ziel.sheet()).fuehreInLaufendemRunnerAus()), vorAenderung);
            }
        }
        return aktualisiert;
    }

    /** Vorhandene Ziel-Blätter, je Persistenz-Schlüssel nur das erste (ein Rebuild deckt die Gruppe ab). */
    private List<Ziel> ziele(XSpreadsheetDocument xDoc, List<XSpreadsheet> blaetter) {
        Map<String, Ziel> ziele = new LinkedHashMap<>();
        for (XSpreadsheet sheet : blaetter) {
            if (!zielSheetMatch.test(xDoc, sheet)) {
                continue;
            }
            String schluessel = schluesselLieferant.apply(xDoc, sheet);
            if (schluessel == null || ziele.containsKey(schluessel)) {
                continue;
            }
            EingabeSignatur signatur = signaturLieferant.apply(xDoc, sheet);
            if (signatur != null) {
                ziele.put(schluessel, new Ziel(schluessel, sheet, signatur));
            }
        }
        return List.copyOf(ziele.values());
    }

    private static boolean aktualisiere(XSpreadsheetDocument xDoc, SheetSyncAusgabe ausgabe,
            Runnable vorAenderung) throws GenerateException {
        String schluessel = ausgabe.persistenzSchluessel();
        SignaturErgebnis ergebnis = ausgabe.signatur().berechne(xDoc, 1);
        if (ergebnis instanceof SignaturErgebnis.Ok ok) {
            if (!ausgabe.ausgabeFehlt() && hashUnveraendert(xDoc, schluessel, ok.hash())) {
                SheetSyncSignaturStore.aktualisiereVerifyZeit(xDoc, schluessel);
                return false;
            }
            vorAenderung.run();
            ausgabe.aktion().ausfuehren();
            SheetSyncSignaturStore.speichereNachRebuild(xDoc, schluessel, ok.hash(),
                    ausgabe.ausgabeFehlt() ? "nachziehenAusgabeFehlt" : "nachziehen");
            logger.debug("Sheet-Sync nachgezogen (key={})", schluessel);
            return true;
        }
        if (ausgabe.ausgabeFehlt()) {
            vorAenderung.run();
            ausgabe.aktion().ausfuehren();
            return true;
        }
        logger.debug("Nachziehen übersprungen, Signatur nicht berechenbar (key={}): {}", schluessel, ergebnis);
        return false;
    }

    private static boolean hashUnveraendert(XSpreadsheetDocument xDoc, String schluessel, String hash) {
        return SheetSyncSignaturStore.ladeHash(xDoc, schluessel).filter(hash::equals).isPresent();
    }

    // ── Sheet-Aktivierung (vom Dispatcher) ──────────────────────────────────

    /**
     * Ein Sheet wurde aktiviert. Betrifft es dieses Ziel-Sheet im passenden Turniersystem,
     * wird ein entprellter Hash-Check geplant. Bei {@link #TRIGGER_FOCUS} zusätzlich die
     * periodische Safety-Revalidation prüfen.
     * <p>
     * {@code isRunning}/Suppression/Token-Dedup übernimmt bereits der Dispatcher.
     */
    @Override
    public void aufSheetAktiviert(XSpreadsheetDocument xDoc, XSpreadsheet sheet, String trigger,
            String traceId) {
        boolean perf = PerfLog.isEnabled();
        long startNs = System.nanoTime();
        String key = null;
        String ergebnis = "start";
        try {
            if (!zielSheetMatch.test(xDoc, sheet)) {
                ergebnis = "keinZielSheet";
                return;
            }
            if (!istPassendesDokument(xDoc)) {
                ergebnis = "falschesTurniersystem";
                return;
            }
            key = schluesselLieferant.apply(xDoc, sheet);
            if (TRIGGER_FOCUS.equals(trigger) && key != null
                    && SheetSyncSignaturStore.verifyVeraltet(xDoc, key, VERIFY_INTERVAL)) {
                markiereForce(xDoc, key);
            }
            plane(xDoc, sheet, trigger, traceId, key);
            ergebnis = "geplant";
        } catch (RuntimeException t) {
            ergebnis = "fehler";
            logger.error("Fehler beim Sheet-Sync (trigger={})", trigger, t);
        } finally {
            if (perf) {
                PerfLog.log(logger,
                        "[TAB-TIMING] SheetSync.aufSheetAktiviert trace={} trigger={} system={} sheet={} key={} ergebnis={} gesamt={} ms thread={}",
                        traceId, trigger, erwartesTurnierSystem, SheetFokusToken.sheetName(sheet),
                        key, ergebnis, (System.nanoTime() - startNs) / 1_000_000L,
                        Thread.currentThread().getName());
            }
        }
    }

    // ── PropertiesChanged ───────────────────────────────────────────────────

    /**
     * Reagiert auf einen Konfig-Property-Wechsel: Ist das Ziel-Sheet im auslösenden
     * Dokument gerade aktiv, wird ein Hash-Check geplant. Nur bei tatsächlich geänderter
     * Signatur (z.B. neuer Sortier-Zusatzkontext) startet danach der Re-Sync – andere
     * Property-Änderungen lassen den Hash unverändert und werden so übersprungen.
     */
    @Override
    public void onPropertiesChanged(ITurnierEvent eventObj) {
        try {
            if (eventObj == null) return;
            XSpreadsheetDocument xDoc = eventObj.getWorkingSpreadsheetDocument();
            if (xDoc == null) return;
            if (SheetRunner.isRunning()) return;
            if (!istPassendesDokument(xDoc)) return;

            XSpreadsheet aktuellesSheet = aktivesSheet(xDoc);
            if (aktuellesSheet == null) return;
            if (!zielSheetMatch.test(xDoc, aktuellesSheet)) return;

            plane(xDoc, aktuellesSheet, "propertiesChanged", null, null);
        } catch (RuntimeException t) {
            logger.error("Fehler beim PropertiesChanged-Sheet-Sync", t);
        }
    }

    /**
     * Prüft per Probe-Call, ob das Dokument bereits disposed ist. Bei einem geschlossenen
     * Dokument wirft jede UNO-Methode eine {@link DisposedException}.
     */
    private static boolean istDisposed(XSpreadsheetDocument xDoc) {
        XComponent comp = UnoRuntime.queryInterface(XComponent.class, xDoc);
        if (comp == null) {
            return true;
        }
        try {
            xDoc.getSheets();
            return false;
        } catch (DisposedException ignored) {
            return true;
        } catch (RuntimeException e) {
            logger.debug("Dokument-Lebendigkeit nicht prüfbar, behandle als disposed", e);
            return true;
        }
    }

    private static XSpreadsheet aktivesSheet(XSpreadsheetDocument xDoc) {
        XModel xModel = Lo.qi(XModel.class, xDoc);
        if (xModel == null) return null;
        XSpreadsheetView view = Lo.qi(XSpreadsheetView.class, xModel.getCurrentController());
        if (view == null) return null;
        return view.getActiveSheet();
    }

    // ── Plan + Check ────────────────────────────────────────────────────────

    private void plane(XSpreadsheetDocument xDoc, XSpreadsheet sheet, String grund,
            String traceId, String vorberechneterKey) {
        String key = vorberechneterKey != null ? vorberechneterKey : schluesselLieferant.apply(xDoc, sheet);
        if (key == null) {
            logger.warn("Kein Persistenz-Schlüssel ermittelbar – Sync übersprungen");
            return;
        }
        EingabeSignatur sig = signaturLieferant.apply(xDoc, sheet);
        if (sig == null) {
            logger.warn("Keine Signatur-Engine ermittelbar (key={}) – Sync übersprungen", key);
            return;
        }
        if (PerfLog.isEnabled()) {
            PerfLog.log(logger, "[TAB-TIMING] SheetSync.schedule trace={} trigger={} key={} system={} sheet={} thread={}",
                    traceId, grund, key, erwartesTurnierSystem, SheetFokusToken.sheetName(sheet), Thread.currentThread().getName());
        }
        SheetSyncDebouncer.get().schedule(xDoc, key,
                () -> pruefeUndStarte(xDoc, sheet, sig, key, grund, 1));
    }

    private void pruefeUndStarte(XSpreadsheetDocument xDoc, XSpreadsheet sheet,
            EingabeSignatur signatur, String key, String grund, int versuch) {
        // Race-Schutz: Das Dokument kann zwischen dem Einplanen und dem Feuern dieses
        // debounced Tasks geschlossen worden sein – cancelAlle() im disposing-Handler greift
        // für einen bereits laufenden Task nicht mehr. Jeder UNO-Call würde dann eine
        // DisposedException werfen (Store-Zugriff, WorkingSpreadsheet-Aufbau). Lautlos abbrechen.
        if (istDisposed(xDoc)) {
            logger.debug("Sheet-Sync übersprungen – Dokument bereits geschlossen (key={})", key);
            return;
        }
        long startNs = System.nanoTime();
        long hashStartNs = startNs;
        SignaturErgebnis ergebnis = signatur.berechne(xDoc, versuch);
        long hashDauerMs = (System.nanoTime() - hashStartNs) / 1_000_000L;
        switch (ergebnis) {
            case SignaturErgebnis.Ok ok -> handleOk(xDoc, sheet, key, grund, ok.hash());
            case SignaturErgebnis.SheetFehlt fehlt -> handleSheetFehlt(xDoc, sheet, key, fehlt);
            case SignaturErgebnis.TransientFehler te ->
                handleTransient(xDoc, sheet, signatur, key, grund, te);
            case SignaturErgebnis.PermanenterFehler pe -> logger.warn(
                    "Sheet-Sync-Signatur fehlgeschlagen (permanent, key={}): {}", key, pe.grund(),
                    pe.cause());
        }
        long gesamtMs = (System.nanoTime() - startNs) / 1_000_000L;
        PerfLog.log(logger, "[WORKER-TIMING] SheetSyncListener.pruefeUndStarte key={} system={} hash={} ms gesamt={} ms ergebnis={} thread={}",
                key, erwartesTurnierSystem, hashDauerMs, gesamtMs,
                ergebnis.getClass().getSimpleName(), Thread.currentThread().getName());
    }

    private void handleOk(XSpreadsheetDocument xDoc, XSpreadsheet sheet, String key,
            String grund, String hash) {
        boolean force = verbrauchForce(xDoc, key);
        Optional<String> gespeichert = SheetSyncSignaturStore.ladeHash(xDoc, key);
        if (!force && gespeichert.isPresent() && gespeichert.get().equals(hash)) {
            SheetSyncSignaturStore.aktualisiereVerifyZeit(xDoc, key);
            logger.debug("Sheet-Sync übersprungen (Hash unverändert, key={})", key);
            return;
        }
        if (SheetRunner.isRunning()) {
            logger.debug("Sheet-Sync ausgelassen – SheetRunner läuft (key={})", key);
            return;
        }
        String effektiverGrund = force ? "forcedRevalidation"
                : (gespeichert.isEmpty() ? "erstaufbau" : "hashMismatch");
        logger.debug("Sheet-Sync START – key={}, trigger={}, grund={}",
                key, grund, effektiverGrund);
        // Hash vor dem asynchronen Runner speichern: stimmt mit den jetzt gelesenen Eingaben
        // überein. Sollte der Rebuild scheitern, wird beim nächsten Trigger der dann frische
        // Hash neu verglichen.
        SheetSyncSignaturStore.speichereNachRebuild(xDoc, key, hash, effektiverGrund);
        runnerFactory.apply(new WorkingSpreadsheet(xContext, xDoc), sheet).ohneRueckgaengig().eingabeschonend()
                .startSilent();
    }

    private void handleSheetFehlt(XSpreadsheetDocument xDoc, XSpreadsheet sheet, String key,
            SignaturErgebnis.SheetFehlt fehlt) {
        if (!fehlt.erwartet()) {
            logger.debug("Sheet-Sync-Quelle '{}' fehlt (optional) – skip", fehlt.stabileId());
            return;
        }
        if (SheetSyncSignaturStore.recoveryBereitsVersucht(xDoc, key)) {
            logger.debug("Sheet-Sync-Quelle '{}' fehlt erwartet, Recovery bereits versucht – skip",
                    fehlt.stabileId());
            return;
        }
        if (istDisposed(xDoc)) {
            logger.debug("Sheet-Sync-Recovery übersprungen – Dokument bereits geschlossen (key={})", key);
            return;
        }
        if (SheetRunner.isRunning()) {
            return;
        }
        logger.warn("Sheet-Sync-Quelle '{}' fehlt erwartet (key={}) – Recovery-Rebuild",
                fehlt.stabileId(), key);
        SheetSyncSignaturStore.markiereRecoveryVersucht(xDoc, key);
        if (istDisposed(xDoc)) {
            logger.debug("Sheet-Sync-Recovery-Runner übersprungen – Dokument bereits geschlossen (key={})", key);
            return;
        }
        runnerFactory.apply(new WorkingSpreadsheet(xContext, xDoc), sheet).ohneRueckgaengig().startSilent();
    }

    private void handleTransient(XSpreadsheetDocument xDoc, XSpreadsheet sheet,
            EingabeSignatur signatur, String key, String grund,
            SignaturErgebnis.TransientFehler te) {
        if (te.versuch() < SheetSyncDebouncer.MAX_RETRY) {
            int naechster = te.versuch() + 1;
            logger.debug("Sheet-Sync-Signatur transient fehlgeschlagen (key={}, versuch={}): {} – Retry",
                    key, te.versuch(), te.grund());
            SheetSyncDebouncer.get().scheduleRetry(xDoc, key, naechster,
                    () -> pruefeUndStarte(xDoc, sheet, signatur, key, grund, naechster));
        } else {
            logger.warn("Sheet-Sync-Signatur transient fehlgeschlagen (key={}, versuch={}): {} – "
                    + "forceNextCheck gesetzt", key, te.versuch(), te.grund(), te.cause());
            markiereForce(xDoc, key);
        }
    }

    private void markiereForce(XSpreadsheetDocument xDoc, String key) {
        forceNextCheck.put(forceKey(xDoc, key), Boolean.TRUE);
    }

    private boolean verbrauchForce(XSpreadsheetDocument xDoc, String key) {
        return forceNextCheck.remove(forceKey(xDoc, key)) != null;
    }

    private static String forceKey(XSpreadsheetDocument xDoc, String key) {
        return System.identityHashCode(xDoc) + ":" + key;
    }
}
