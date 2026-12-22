/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.frame.XModel;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.EventObject;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.XModifyBroadcaster;
import com.sun.star.util.XModifyListener;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.PtmOnlineAktivierung;
import de.petanqueturniermanager.comp.PetanqueTurnierMngrSingleton;
import de.petanqueturniermanager.comp.DocumentHelper;
import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Infoleiste;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.NativeDialogSperre;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.AuftragsSender;
import de.petanqueturniermanager.ptmonline.auftrag.versand.ErgebnismeldungsStand;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandErgebnis;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungenDto;
import de.petanqueturniermanager.ptmonline.dto.SyncStandDto;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaetsListener;

/**
 * Überträgt Schreibaufträge an PTM-Online, sobald sich ein verbundenes Turnierdokument ändert: Verbundene Dokumente
 * erhalten einen {@link XModifyListener}; nach einer Änderung wird kurz gewartet (weitere Eingaben werden gebündelt) und dann ein
 * Durchlauf gestartet. Turnier-Kommandos stoßen ihn über {@link #anstossen} an.
 * <p>
 * Ein Durchlauf hat zwei Seiten (T-09):
 * <ol>
 * <li>Dokument-Seite: ein stiller {@link PtmOnlineErfassungsRunner} wendet die Ergebnisse gesendeter Aufträge an und
 * erfasst neue aus einem Snapshot (Check-in, Live-Stand, ausstehender Turnierstart). Die Aufträge werden mit dem
 * Dokument gespeichert, bevor sie gesendet werden.</li>
 * <li>Hintergrund (Thread „PTM-Online-Live“): sendet die offenen Aufträge in Zählerreihenfolge. Er liest und schreibt
 * kein Dokument; seine Ergebnisse wendet der nächste Durchlauf an.</li>
 * </ol>
 * Auslosen und Ergebnis-Eingabe warten nie auf das Netz. Scheitert der Versand am Netz oder Server, bleiben die
 * Aufträge offen und werden mit wachsendem Abstand ({@link #VERZOEGERUNG_MS} bis {@link #MAX_WIEDERHOLUNG_MS})
 * erneut gesendet – auch nach einem Neustart von LibreOffice, mit denselben Auftrags-IDs. Kennt PTM-Online schon
 * neuere Aufträge dieses Dokuments ({@code document_forked}, z.&nbsp;B. nach einem Neustart ohne Speichern), hält der
 * Versand an und die Turnierleitung wird einmal gefragt, ob der Stand dieses Dokuments gelten soll
 * ({@link PtmOnlineDokumentstand}). Hat ein anderes Dokument übernommen, hält der Versand an und die Turnierleitung
 * wird einmal informiert. Verweigert PTM-Online den Zugriff ({@link PtmOnlineZugriffsfehler}: Schlüssel ungültig oder
 * Turnier eines anderen Kontos), halten Versand und Abruf ebenso an, bis neu verbunden wird oder sich die Zugangsdaten
 * ändern.
 */
public final class PtmOnlineLiveBeobachter implements IGlobalEventListener {

    private static final Logger logger = LogManager.getLogger(PtmOnlineLiveBeobachter.class);
    /** Ablehnung wegen Konflikt mit dem Online-Zustand. */
    private static final int HTTP_KONFLIKT = 409;
    /** Wartezeit ab der ersten Änderung einer gebündelten Änderungswelle. */
    static final long VERZOEGERUNG_MS = 3000;
    /** Wartezeit nach einem Turnier-Kommando: dessen Änderungen sind vollständig. */
    static final long ANSTOSS_MS = 500;
    /** Obergrenze des Abstands zwischen zwei Versuchen nach Fehlern. */
    static final long MAX_WIEDERHOLUNG_MS = 60_000;
    /**
     * Abstand des Abrufs offener Ergebnismeldungen (E-27). Nur solange Spieler Ergebnisse melden dürfen und das
     * Turnier läuft; der Huckepack der Sync-Antworten löst ihn bei neuen Meldungen sofort aus.
     */
    static final long ERGEBNISMELDUNGEN_ABRUF_MS = 60_000;
    /**
     * Abstand des Abrufs, solange das Sofort-Signal ({@link PtmOnlineAenderungsKanal}) verbunden ist: nur noch
     * Sicherheitsnetz, neue Meldungen kündigt das Signal an.
     */
    static final long ERGEBNISMELDUNGEN_SICHERHEITSNETZ_MS = 300_000;
    /** Bündelt mehrere kurz aufeinander folgende Signale zu einem Abruf. */
    static final long SIGNAL_BUENDELUNG_MS = 1_000;
    /**
     * Mindestabstand, in dem ein Durchlauf den Online-Zustand neu abruft – damit der im Sync-Zustand und in der Sidebar
     * angezeigte Turnierstatus (z.&nbsp;B. Entwurf → Anmeldung) nachgeführt wird. Nur für Server, die den Status noch
     * nicht per Huckepack ({@code X-PTM-Tournament-Status}) melden.
     */
    static final Duration ONLINE_STAND_ABSTAND = Duration.ofMinutes(5);

    private static volatile @Nullable PtmOnlineLiveBeobachter instanz;
    private static volatile @Nullable XComponentContext reaktivierungsKontext;

    private final XComponentContext xContext;
    private volatile boolean beendet;
    /** Feuert auf Fremd-Threads; die Infoleiste wird auf dem Main-Thread nachgeführt. */
    private final PtmOnlineAktivitaetsListener infoleistenListener = this::infoleisteNachfuehren;
    private final Map<String, Beobachtung> beobachtungen = new ConcurrentHashMap<>();
    private final ScheduledExecutorService ausfuehrung = new ScheduledThreadPoolExecutor(1, r -> {
        Thread thread = new Thread(r, "PTM-Online-Live");
        thread.setDaemon(true);
        return thread;
    }) {
        @Override
        protected void terminated() {
            // Auch beim regulären Shutdown erst freigeben, wenn alle Kind-Runner beendet sind.
            synchronized (PtmOnlineLiveBeobachter.class) {
                beobachtungen.clear();
                if (instanz == PtmOnlineLiveBeobachter.this) {
                    instanz = null;
                }
            }
            XComponentContext kontext = reaktivierungsKontext;
            if (kontext != null && PtmOnlineAktivierung.istAktiv()) {
                LoMainThread.post(kontext, () -> konfigurationGeaendert(kontext));
            }
        }
    };

    private PtmOnlineLiveBeobachter(XComponentContext xContext) {
        this.xContext = xContext;
    }

    /** Einmalig beim Start des Plugins; die Instanz wird als globaler Event-Listener registriert. */
    public static synchronized PtmOnlineLiveBeobachter init(XComponentContext xContext) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        logger.trace("PTM-Online Live init: angefragter Kontext={}, bestehender Kontext={}",
                System.identityHashCode(xContext), beobachter == null ? null : System.identityHashCode(beobachter.xContext));
        if (beobachter == null) {
            beobachter = new PtmOnlineLiveBeobachter(xContext);
            PtmOnlineAktivitaeten.addListener(beobachter.infoleistenListener);
            instanz = beobachter;
        } else if (beobachter.beendet) {
            throw new IllegalStateException("PTM-Online-Live-Beobachter wird noch beendet");
        }
        return beobachter;
    }

    /**
     * Regulärer Plugin-Shutdown: verhindert neue Arbeit und bricht geplante und laufende Arbeit ab. Wartet nicht
     * auf UNO-Kind-Runner: der Aufrufer kann der LibreOffice-Hauptthread sein, den diese Runner noch benötigen.
     * Der Executor gibt die statische Instanz nach dem Ende der Arbeit selbst frei. Keine UNO-Aufrufe beim Stoppen.
     */
    public static void dispose() {
        reaktivierungsKontext = null;
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter != null) {
            beobachter.stoppen();
        }
    }

    /** Optionsänderung: Stop ohne UNO-Warten; Aktivierung übernimmt auch schon offene Dokumente. */
    public static void konfigurationGeaendert(XComponentContext context) {
        PtmOnlineLiveBeobachter bisher = instanz;
        if (!PtmOnlineAktivierung.istAktiv()) {
            reaktivierungsKontext = null;
            if (bisher != null) {
                PetanqueTurnierMngrSingleton.removeGlobalEventListener(bisher);
                var entfernen = java.util.List.copyOf(bisher.beobachtungen.values());
                bisher.stoppen();
                LoMainThread.post(context, () -> entfernen.forEach(Beobachtung::abmelden));
            }
            return;
        }
        boolean neu;
        synchronized (PtmOnlineLiveBeobachter.class) {
            bisher = instanz;
            if (bisher != null && bisher.beendet) {
                reaktivierungsKontext = context;
                return;
            }
            reaktivierungsKontext = null;
            neu = bisher == null;
            if (neu) bisher = init(context);
        }
        if (neu) PetanqueTurnierMngrSingleton.addGlobalEventListener(bisher);
        // Geänderte Zugangsdaten können einen verweigerten Zugriff beheben; onLoad stößt die Dokumente neu an.
        bisher.beobachtungen.values().forEach(Beobachtung::zugriffsHaltAufheben);
        var desktop = DocumentHelper.getCurrentDesktop(context);
        if (desktop != null) {
            var dokumente = desktop.getComponents().createEnumeration();
            try {
                while (dokumente.hasMoreElements()) bisher.onLoad(dokumente.nextElement());
            } catch (com.sun.star.uno.Exception e) {
                logger.debug("Offene Dokumente für PTM-Online nicht vollständig erfasst", e);
            }
        }
    }

    /**
     * Ohne UNO-Aufrufe. Verwirft zuletzt den Aktivitätsstatus aller Dokumente, damit die Sidebar keine alte Störung
     * oder keinen alten Halt weiter zeigt; stehende Infoleisten räumt {@link Beobachtung#abmelden()} ab.
     */
    private void stoppen() {
        PtmOnlineAktivitaeten.removeListener(infoleistenListener);
        // Sofort-Signale ohne UNO trennen, bevor die Ausführung (Ping, Neuverbinden) endet.
        beobachtungen.values().forEach(Beobachtung::aenderungsKanalSchliessen);
        synchronized (this) {
            beendet = true;
            for (Runnable aufgabe : ausfuehrung.shutdownNow()) {
                if (aufgabe instanceof Future<?> future) {
                    future.cancel(false);
                }
            }
        }
        PtmOnlineAktivitaeten.allesVergessen();
    }

    /** Nur für Tests: denselben Shutdown ausführen und vor dem Office-Wechsel auf dessen Abschluss warten. */
    public static void zuruecksetzenFuerTest() {
        reaktivierungsKontext = null;
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter == null) {
            return;
        }
        beobachter.stoppen();
        try {
            if (!beobachter.ausfuehrung.awaitTermination(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("PTM-Online-Hintergrundarbeit endet vor dem Office-Wechsel nicht");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Warten auf PTM-Online-Hintergrundarbeit unterbrochen", e);
        }
        logger.trace("PTM-Online Live: Test-Beobachter beendet und Kontext freigegeben");
    }

    /**
     * Durchlauf nach einem Turnier-Kommando anstoßen (wartet nicht). Beobachtet das Dokument dabei auch, falls es vor
     * dem Plugin-Start geladen oder erst in dieser Sitzung verbunden wurde.
     */
    public static void anstossen(XSpreadsheetDocument xDoc) {
        if (!PtmOnlineAktivierung.istAktiv()) return;
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter != null) {
            beobachter.registriere(xDoc).ifPresent(Beobachtung::anstossen);
        }
    }

    /**
     * Holt die offenen Ergebnismeldungen sofort ab, statt auf den nächsten regelmäßigen Abruf zu warten (wartet nicht).
     * Braucht einen vorausgegangenen Durchlauf des Dokuments.
     */
    static void ergebnismeldungenAbholen(XSpreadsheetDocument xDoc) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter != null) {
            beobachter.registriere(xDoc).ifPresent(beobachtung -> beobachtung.planeMeldungsAbruf(0));
        }
    }

    /** Nur für Tests: ob das Sofort-Signal von PTM-Online für dieses Dokument verbunden ist. */
    static boolean istSofortSignalVerbunden(XSpreadsheetDocument xDoc) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        Beobachtung beobachtung = beobachter == null ? null
                : beobachter.beobachtungen.get(UnoRuntime.generateOid(xDoc));
        PtmOnlineAenderungsKanal kanal = beobachtung == null ? null : beobachtung.aenderungsKanal.get();
        return kanal != null && kanal.istVerbunden();
    }

    /**
     * Ein Runner (Abgleich, „Gemeldete Ergebnisse abholen“) hat die Ergebnismeldungen selbst abgeholt und die
     * Konfliktliste nachgeführt. Der Hintergrund übernimmt diesen Stand, damit sein nächster Durchlauf nicht mit
     * einem älteren Abruf frisch eingetragene Fälle wieder entfernt.
     */
    static void ergebnismeldungenAbgeholt(XSpreadsheetDocument xDoc, String tournamentId,
            ErgebnismeldungenDto abruf) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter == null) {
            return;
        }
        beobachter.registriere(xDoc).ifPresent(beobachtung -> {
            beobachtung.ergebnismeldungen = new PtmOnlineErfassungsRunner.ErgebnismeldungsAbruf(tournamentId,
                    abruf.reports());
            if (abruf.istAktiv()) {
                beobachtung.planeMeldungsAbruf(beobachtung.meldungsAbrufAbstand());
            }
        });
    }

    /**
     * Abgleich oder Rundenstart hat den vollständigen Teilnahme-Stand erfasst; Check-in-Erkennung und
     * Meldelisten-Abgleich übernehmen ihn als bekannt. Die Zuordnungen stehen danach auch im Dokument, damit eine
     * Löschung ein Speichern und Wiederöffnen vor dem nächsten Hintergrundlauf übersteht. Läuft im SheetRunner, bevor
     * die Turnierleitung wieder Zeilen ändern oder löschen kann.
     */
    static void teilnahmeErfasst(XSpreadsheetDocument xDoc, PtmOnlineRegistrationMapping mapping,
            PtmOnlineStatusAuftrag status, Map<String, String> onlineIds) throws GenerateException {
        PtmOnlineMeldelistenSync.merkeImDokument(mapping, status, onlineIds);
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter != null) {
            beobachter.registriere(xDoc).ifPresent(beobachtung -> {
                beobachtung.checkin.uebernehmen(status);
                beobachtung.meldelistenSync.uebernehmen(status, onlineIds);
            });
        }
    }

    /**
     * Nach „Sync fortsetzen“: während der Pause aufgelaufene Änderungen komplett erfassen, auch wenn der Stand
     * gegenüber der letzten Erfassung unverändert scheint.
     */
    public static void nachPauseUebertragen(XSpreadsheetDocument xDoc, String tournamentId) {
        PtmOnlineLiveSync.vergessen(xDoc, tournamentId);
        PtmOnlineSpieleinstellungen.vergessen(xDoc, tournamentId);
        anstossen(xDoc);
    }

    /**
     * Neue Bindung (Verbinden, Übernehmen) oder nach Rückfrage übernommener Dokumentstand ({@link
     * PtmOnlineDokumentstand}): ein wegen Kopie oder Ablösung angehaltener Versand läuft wieder, der Live-Stand wird
     * vollständig neu erfasst.
     */
    public static void bindungErneuert(XSpreadsheetDocument xDoc, String tournamentId) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        if (beobachter != null) {
            beobachter.registriere(xDoc).ifPresent(Beobachtung::bindungErneuert);
        }
        nachPauseUebertragen(xDoc, tournamentId);
    }

    /**
     * Ein Lauf im Hintergrund dieses Dokuments (z.&nbsp;B. der automatische Abgleich der Anmeldungen) wurde mit
     * verweigertem Zugriff abgewiesen: Versand und Abruf anhalten und die Turnierleitung einmal informieren.
     */
    static void zugriffVerweigert(XSpreadsheetDocument xDoc, PtmOnlineZugriffsfehler fehler, String tournamentId,
            String quelle) {
        PtmOnlineLiveBeobachter beobachter = instanz;
        Beobachtung beobachtung = beobachter == null ? null
                : beobachter.beobachtungen.get(UnoRuntime.generateOid(xDoc));
        if (beobachtung != null) {
            beobachtung.halteWegenZugriff(fehler, tournamentId, quelle);
        }
    }

    /** Fremd-Thread: nur die Infoleiste des beobachteten Dokuments auf dem Main-Thread nachführen lassen. */
    private void infoleisteNachfuehren(String oid) {
        Beobachtung beobachtung = beobachtungen.get(oid);
        if (beobachtung != null && !beendet) {
            beobachtung.planeInfoleiste();
        }
    }

    /**
     * Gespeicherte, noch offene Aufträge nach dem Laden senden (P-55) und online geänderte Anmeldungen übernehmen, die
     * eingegangen sind, während das Dokument geschlossen war (E-40).
     */
    @Override
    public void onLoad(Object source) {
        beobachteGemaessSchreibschutz(source, false);
    }

    /**
     * Der Schreibschutz kann wechseln, ohne dass LibreOffice das Dokument neu lädt (Bearbeitungsmodus). Bearbeitbar
     * geworden: Beobachtung wie nach dem Laden; schreibgeschützt geworden: Beobachtung beenden.
     */
    @Override
    public void onModeChanged(Object source) {
        beobachteGemaessSchreibschutz(source, true);
    }

    /** Ein schreibgeschütztes Dokument wird nie beobachtet ({@link PtmOnlineSchreibschutz}). */
    private void beobachteGemaessSchreibschutz(Object source, boolean moduswechsel) {
        if (beendet || !PtmOnlineAktivierung.istAktiv()) {
            return;
        }
        XSpreadsheetDocument xDoc = Lo.qi(XSpreadsheetDocument.class, Lo.qi(XModel.class, source));
        if (xDoc == null || new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument() == TurnierSystem.KEIN) {
            return;
        }
        String oid = UnoRuntime.generateOid(xDoc);
        if (PtmOnlineSchreibschutz.istSchreibgeschuetzt(xDoc)) {
            Beobachtung beobachtung = beobachtungen.get(oid);
            if (beobachtung != null) {
                beobachtung.beenden();
            }
            if (istVerbunden(xDoc)) {
                logger.info("PTM-Online Live: Dokument {} schreibgeschützt geöffnet, Abgleich ruht", oid);
                LoMainThread.post(xContext, new PtmOnlineSchreibschutz.Hinweis(xDoc, true)::aktualisiere);
            }
            return;
        }
        if (moduswechsel) {
            LoMainThread.post(xContext, new PtmOnlineSchreibschutz.Hinweis(xDoc, false)::aktualisiere);
            if (beobachtungen.containsKey(oid)) {
                // Der Modus wechselt auch aus anderen Gründen; eine laufende Beobachtung braucht keinen Neustart.
                return;
            }
        }
        registriere(xDoc).ifPresent(Beobachtung::nachDemLaden);
    }

    private boolean istVerbunden(XSpreadsheetDocument xDoc) {
        try {
            return PtmOnlineVerbindung.hatVerbindung(new WorkingSpreadsheet(xContext, xDoc),
                    new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument());
        } catch (GenerateException e) {
            logger.debug("PTM-Online Live: lokale Verbindung nicht lesbar", e);
            return false;
        }
    }

    private Optional<Beobachtung> registriere(XSpreadsheetDocument xDoc) {
        if (beendet || !PtmOnlineAktivierung.istAktiv() || PtmOnlineSchreibschutz.istSchreibgeschuetzt(xDoc)
                || !istVerbunden(xDoc)) {
            return Optional.empty();
        }
        XModifyBroadcaster broadcaster = Lo.qi(XModifyBroadcaster.class, xDoc);
        if (broadcaster == null) {
            return Optional.empty();
        }
        return Optional.of(beobachtungen.computeIfAbsent(UnoRuntime.generateOid(xDoc), oid -> {
            Beobachtung beobachtung = new Beobachtung(oid, xDoc);
            broadcaster.addModifyListener(beobachtung);
            logger.debug("PTM-Online Live: Dokument {} wird beobachtet", oid);
            return beobachtung;
        }));
    }

    /**
     * Änderungs-Listener eines Dokuments mit „offen“-Merker: je Welle von Änderungen genau ein Durchlauf, nach
     * Fehlern Wiederholung mit wachsendem Abstand.
     */
    final class Beobachtung implements XModifyListener {

        private final String oid;
        private final XSpreadsheetDocument xDoc;
        private volatile boolean geschlossen;
        private final AtomicBoolean offen = new AtomicBoolean();
        private final AtomicBoolean eingeplant = new AtomicBoolean();
        /**
         * Versand angehalten (Kopie im Einsatz, Bindung abgelöst, Zugriff verweigert) bis zu einer neuen Bindung; bei
         * verweigertem Zugriff auch bis zu geänderten Zugangsdaten.
         */
        private final AtomicBoolean angehalten = new AtomicBoolean();
        /** Grund des Halts, wenn PTM-Online den Zugriff verweigert hat. */
        private volatile @Nullable PtmOnlineZugriffsfehler zugriffsHalt;
        /** Offene Rückfrage nach {@code document_forked}, bis die Turnierleitung geantwortet hat. */
        private final AtomicReference<@Nullable DokumentstandFrage> dokumentstandFrage = new AtomicReference<>();
        /** Nur in SheetRunnern dieses Dokuments verwendet (nie gleichzeitig). */
        private final PtmOnlineCheckin checkin = new PtmOnlineCheckin();
        /** Nur in SheetRunnern dieses Dokuments verwendet (nie gleichzeitig). */
        private final PtmOnlineMeldelistenSync meldelistenSync = new PtmOnlineMeldelistenSync();
        /** Letzter Abruf des Online-Zustands; nach neuer Bindung verworfen. */
        private volatile PtmOnlineErfassungsRunner.@Nullable OnlineStandAbruf onlineStand;
        /** Zeitpunkt des letzten erfolgreichen Abrufs von {@link #onlineStand}. */
        private volatile @Nullable Instant onlineStandAbgerufen;
        /** Der Server meldet den Turnierstatus per Huckepack; der regelmäßige Abruf entfällt dann. */
        private volatile boolean statusPerHuckepack;
        /**
         * Ein Auftrag wurde mit 409 abgelehnt: Ablehnungen tragen keinen Huckepack, der Online-Zustand kann sich also
         * unbemerkt geändert haben (z.&nbsp;B. Start online zurückgesetzt). Der nächste Durchlauf ruft ihn neu ab.
         */
        private volatile boolean standVeraltet;
        /** Zuletzt abgeholte offene Ergebnismeldungen; nach neuer Bindung verworfen. */
        private volatile PtmOnlineErfassungsRunner.@Nullable ErgebnismeldungsAbruf ergebnismeldungen;
        /** Client und Turnier des letzten Durchlaufs, für den Abruf der Ergebnismeldungen. */
        private volatile @Nullable TournamentSyncClient letzterClient;
        private volatile @Nullable String letzteTurnierId;
        /** Geplanter Abruf der Ergebnismeldungen; nur unter der Sperre des Beobachters verändert. */
        private @Nullable ScheduledFuture<?> naechsterMeldungsAbruf;
        /** Geplante Übernahme online geänderter Anmeldungen (E-40); nur unter der Sperre des Beobachters verändert. */
        private @Nullable ScheduledFuture<?> naechsteAnmeldungsUebernahme;
        /** Sofort-Signal, solange das Dokument verbunden ist und der Versand nicht angehalten wurde. */
        private final AtomicReference<@Nullable PtmOnlineAenderungsKanal> aenderungsKanal = new AtomicReference<>();
        /** Nur vom Thread „PTM-Online-Live“ verändert. */
        private final AtomicLong naechsteWiederholungMs = new AtomicLong(VERZOEGERUNG_MS);
        /** Zuletzt in der Infoleiste gezeigter Inhalt; nur auf dem Main-Thread geschrieben. */
        private volatile Infoleiste.@Nullable Inhalt infoleistenInhalt;
        /** Bündelt Statusänderungen zu einem Nachführen der Infoleiste. */
        private final AtomicBoolean infoleisteGeplant = new AtomicBoolean();
        /** Nur vom Thread „PTM-Online-Live“ verwendet. */
        private final PtmOnlineStandAbrufWiederholung standAbrufWiederholung = new PtmOnlineStandAbrufWiederholung(
                VERZOEGERUNG_MS, MAX_WIEDERHOLUNG_MS);

        Beobachtung(String oid, XSpreadsheetDocument xDoc) {
            this.oid = oid;
            this.xDoc = xDoc;
        }

        @Override
        public void modified(EventObject event) {
            offen.set(true);
            planeEin(VERZOEGERUNG_MS);
        }

        @Override
        public void disposing(EventObject event) {
            geschlossen = true;
            aenderungsKanalSchliessen();
            beobachtungen.remove(oid);
            PtmOnlineAktivitaeten.vergessen(oid);
            PtmOnlineAuftraege.vergessen(xDoc);
            PtmOnlineTimer.vergessen(xDoc);
        }

        /** Fremd-Thread: nur wenn eine Infoleiste nötig ist oder steht, einmal auf den Main-Thread. */
        void planeInfoleiste() {
            boolean betroffen = infoleistenInhalt != null || PtmOnlineAktivitaeten.ansicht(oid).infoleiste();
            if (betroffen && infoleisteGeplant.compareAndSet(false, true)) {
                LoMainThread.post(xContext, this::infoleisteAktualisieren);
            }
        }

        /**
         * Nur auf dem Main-Thread. Läuft auch nach dem Trennen ({@link #geschlossen}), damit eine stehende Infoleiste
         * verschwindet; bei einem geschlossenen Dokument fängt {@link PtmOnlineInfoleiste} die Ausnahme.
         */
        private void infoleisteAktualisieren() {
            infoleisteGeplant.set(false);
            if (!beendet) {
                infoleistenInhalt = PtmOnlineInfoleiste.aktualisiere(xDoc, PtmOnlineAktivitaeten.ansicht(oid),
                        infoleistenInhalt);
            }
        }

        /**
         * Nur auf dem Main-Thread, nach dem Deaktivieren: Änderungen nicht mehr beobachten und eine stehende
         * Infoleiste entfernen (der Status ist dann schon verworfen).
         */
        void abmelden() {
            geschlossen = true;
            try {
                XModifyBroadcaster broadcaster = Lo.qi(XModifyBroadcaster.class, xDoc);
                if (broadcaster != null) {
                    broadcaster.removeModifyListener(this);
                }
            } catch (DisposedException e) {
                logger.debug("PTM-Online Live: Dokument {} bereits geschlossen", oid, e);
                return;
            }
            infoleistenInhalt = PtmOnlineInfoleiste.aktualisiere(xDoc, PtmOnlineAktivitaeten.ansicht(oid),
                    infoleistenInhalt);
            PtmOnlineNamensHinweis.entferne(xContext, xDoc);
        }

        /**
         * Das Dokument bleibt offen, wird aber nicht mehr beobachtet: getrennt oder schreibgeschützt geworden. Geplante
         * Läufe enden am Merker {@link #geschlossen}.
         */
        void beenden() {
            geschlossen = true;
            aenderungsKanalSchliessen();
            PtmOnlineNamensHinweis.entferne(xContext, xDoc);
            // Noch beobachtet: die Benachrichtigung räumt eine stehende Infoleiste ab.
            PtmOnlineAktivitaeten.vergessen(oid);
            beobachtungen.remove(oid, this);
            XModifyBroadcaster broadcaster = Lo.qi(XModifyBroadcaster.class, xDoc);
            if (broadcaster != null) {
                broadcaster.removeModifyListener(this);
            }
        }

        void anstossen() {
            offen.set(true);
            planeEin(ANSTOSS_MS);
        }

        void nachDemLaden() {
            anstossen();
            planeAnmeldungsUebernahme(ANSTOSS_MS);
        }

        /** Sofort-Signal: PTM-Online hat sich geändert (Ergebnismeldung, Anmeldung …). */
        private void onlineGeaendert() {
            planeMeldungsAbruf(SIGNAL_BUENDELUNG_MS);
            planeAnmeldungsUebernahme(SIGNAL_BUENDELUNG_MS);
        }

        /** Plant die Übernahme der Anmeldungen; eine früher geplante bleibt, eine spätere wird vorgezogen. */
        private void planeAnmeldungsUebernahme(long verzoegerungMs) {
            synchronized (PtmOnlineLiveBeobachter.this) {
                if (beendet || geschlossen || !PtmOnlineAktivierung.istAktiv()) {
                    return;
                }
                ScheduledFuture<?> geplant = naechsteAnmeldungsUebernahme;
                if (geplant != null && !geplant.isDone()) {
                    if (geplant.getDelay(TimeUnit.MILLISECONDS) <= verzoegerungMs) {
                        return;
                    }
                    geplant.cancel(false);
                }
                naechsteAnmeldungsUebernahme = ausfuehrung.schedule(this::uebernehmeAnmeldungen, verzoegerungMs,
                        TimeUnit.MILLISECONDS);
            }
        }

        /**
         * Übernimmt online geänderte Anmeldungen vor dem Turnierstart (E-40, Thread „PTM-Online-Live“). Belegt gerade
         * ein anderer Lauf das Dokument, wird verschoben; ist PTM-Online nicht erreichbar, später erneut versucht.
         */
        private void uebernehmeAnmeldungen() {
            if (beendet || geschlossen || angehalten.get() || !PtmOnlineAktivierung.istAktiv()) {
                return;
            }
            if (SheetRunner.isRunning() || NativeDialogSperre.istOffen()) {
                planeAnmeldungsUebernahme(VERZOEGERUNG_MS);
                return;
            }
            try {
                TurnierSystem ts = new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument();
                PtmOnlineAnmeldungsUebernahme uebernahme = new PtmOnlineAnmeldungsUebernahme(
                        new WorkingSpreadsheet(xContext, xDoc), ts);
                uebernahme.ohneRueckgaengig();
                fuehreAus(uebernahme, "PTM-Online: Online-Änderungen der Anmeldungen nicht übernommen");
                if (uebernahme.isAbrufGescheitert()) {
                    planeAnmeldungsUebernahme(ERGEBNISMELDUNGEN_ABRUF_MS);
                }
            } catch (DisposedException e) {
                logger.debug("PTM-Online Live: Dokument {} geschlossen", oid, e);
            } catch (LaufVerschoben e) {
                logger.debug("{}", e.getMessage(), e);
                planeAnmeldungsUebernahme(VERZOEGERUNG_MS);
            } catch (GenerateException | RuntimeException e) {
                logger.warn("PTM-Online: Übernahme der Anmeldungen fehlgeschlagen, neuer Versuch in {} ms",
                        ERGEBNISMELDUNGEN_ABRUF_MS, e);
                planeAnmeldungsUebernahme(ERGEBNISMELDUNGEN_ABRUF_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.debug("PTM-Online: Übernahme der Anmeldungen unterbrochen", e);
            }
        }

        void bindungErneuert() {
            // Neue Bindung = neues Lease: das Sofort-Signal verbindet beim nächsten Abruf neu.
            aenderungsKanalSchliessen();
            zugriffsHalt = null;
            angehalten.set(false);
            PtmOnlineAktivitaeten.haltAufgehoben(oid);
            onlineStand = null;
            onlineStandAbgerufen = null;
            ergebnismeldungen = null;
            // Die neue Bindung verwirft offene Teilnahme-Aufträge; ohne Zurücksetzen gälte ihr Check-in als gemeldet.
            checkin.vergessen();
            String tournamentId = letzteTurnierId;
            if (tournamentId != null) {
                PtmOnlineErgebnismeldungen.vergessen(xDoc, tournamentId);
            }
        }

        private void planeEin(long verzoegerungMs) {
            synchronized (PtmOnlineLiveBeobachter.this) {
                if (!beendet && !geschlossen && PtmOnlineAktivierung.istAktiv() && eingeplant.compareAndSet(false, true)) {
                    ausfuehrung.schedule(this::durchlauf, verzoegerungMs, TimeUnit.MILLISECONDS);
                }
            }
        }

        private void durchlauf() {
            eingeplant.set(false);
            if (beendet || geschlossen || !PtmOnlineAktivierung.istAktiv()) {
                return;
            }
            // Ein modaler Dialog mit eigener Event-Loop (z. B. Farbwahl) ist offen: UNO-Zugriff aus diesem
            // Hintergrund-Thread bringt LibreOffice zum Absturz (siehe NativeDialogSperre) – später erneut.
            if (SheetRunner.isRunning() || NativeDialogSperre.istOffen()) {
                planeEin(VERZOEGERUNG_MS);
                return;
            }
            if (!offen.getAndSet(false)) {
                return;
            }
            try {
                TurnierSystem ts = new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument();
                WorkingSpreadsheet ws = new WorkingSpreadsheet(xContext, xDoc);
                if (!PtmOnlineVerbindung.hatVerbindung(ws, ts)) {
                    beenden();
                    return;
                }
                uebertrage(ws, ts);
            } catch (DisposedException e) {
                logger.debug("PTM-Online Live: Dokument {} geschlossen", oid, e);
                beobachtungen.remove(oid);
            } catch (LaufVerschoben e) {
                logger.debug("{}", e.getMessage(), e);
                offen.set(true);
                planeEin(VERZOEGERUNG_MS);
            } catch (GenerateException | RuntimeException e) {
                logger.warn("PTM-Online Live: Durchlauf fehlgeschlagen, neuer Versuch in {} ms",
                        naechsteWiederholungMs.get(), e);
                PtmOnlineAktivitaeten.beendet(oid);
                PtmOnlineAktivitaeten.gestoert(oid, Kanal.VERSAND, I18n.get("sidebar.ptmonline.stoerung.durchlauf"),
                        Instant.now().plusMillis(naechsteWiederholungMs.get()), 0);
                wiederholen();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.debug("PTM-Online Live: Durchlauf unterbrochen", e);
            }
        }

        private void uebertrage(WorkingSpreadsheet ws, TurnierSystem ts) throws GenerateException, InterruptedException {
            pruefeNichtBeendet();
            Optional<PtmOnlineErfassungsRunner.Erfassung> erfassung = erfasse(ws, ts);
            pruefeNichtBeendet();
            if (erfassung.isEmpty()) {
                return;
            }
            PtmOnlineErfassungsRunner.Erfassung e = erfassung.get();
            if (angehalten.get()) {
                // Ergebnisse sind angewendet; weder Online-Zustand abrufen noch senden.
                zeigeHinweise(e.anwendung());
                return;
            }
            zeigeHinweise(e.anwendung());
            if (e.nachlauf()) {
                // Gelöschte Meldungen erst nach einem weiteren Lauf stornieren – auch ohne weitere Dokumentänderung.
                offen.set(true);
                planeEin(VERZOEGERUNG_MS);
            }
            String tournamentId = e.verbindung().tournamentId();
            TournamentSyncClient client = e.verbindung().gebundenerClient();
            letzterClient = client;
            letzteTurnierId = tournamentId;
            if (e.brauchtStand()) {
                Optional<SyncStandDto> stand = holeOnlineStand(client, tournamentId);
                onlineStand = new PtmOnlineErfassungsRunner.OnlineStandAbruf(tournamentId, stand);
                if (stand.isPresent()) {
                    onlineStandAbgerufen = Instant.now();
                }
                if (stand.filter(s -> s.istRunning() && s.playerResultReportingEnabled()).isPresent()) {
                    planeMeldungsAbruf(0);
                }
                anstossen();
                return;
            }
            aenderungsKanalSicherstellen(client, tournamentId);
            VersandStopp stopp = sende(e.bestand(), client, e.pausiert());
            pruefeNichtBeendet();
            if (!e.bestand().ergebnisseZumAnwenden().isEmpty()) {
                // Ergebnisse im nächsten Durchlauf im Dokument anwenden.
                anstossen();
            }
            reagiere(stopp, ws, ts, e.verbindung(), e.bestand());
            if (stopp == VersandStopp.FERTIG) {
                aktualisiereOnlineStandBeiBedarf(client, e.bestand(), tournamentId);
            }
        }

        /**
         * Rückfall für Server ohne Status-Huckepack: ruft den Online-Zustand höchstens alle
         * {@link #ONLINE_STAND_ABSTAND} neu ab. Hat sich der Turnierstatus geändert, übernimmt ihn der nächste
         * Durchlauf in den Sync-Zustand. Ein gescheiterter Abruf behält den bisherigen Stand.
         * <p>
         * Sind die online vorhandenen Runden noch nicht abgeglichen (erster Abruf gescheitert), wird nach jedem
         * erfolgreichen Versand sofort erneut abgerufen; der nächste Durchlauf löscht dann überzählige Runden. Scheitert
         * auch dieser Abruf, wird mit wachsendem Abstand ein neuer Durchlauf eingeplant – auch ohne weitere
         * Dokumentänderung.
         */
        private void aktualisiereOnlineStandBeiBedarf(TournamentSyncClient client, AuftragsBestand bestand,
                String tournamentId) throws InterruptedException {
            boolean rundenOffen = PtmOnlineLiveSync.brauchtOnlineRunden(bestand, tournamentId);
            Instant zuletzt = onlineStandAbgerufen;
            boolean veraltet = standVeraltet;
            if (!rundenOffen && !veraltet && (statusPerHuckepack
                    || (zuletzt != null && zuletzt.plus(ONLINE_STAND_ABSTAND).isAfter(Instant.now())))) {
                return;
            }
            Optional<SyncStandDto> stand = holeOnlineStand(client, tournamentId);
            OptionalLong wiederholung = standAbrufWiederholung.nachAbruf(rundenOffen, stand.isPresent());
            if (wiederholung.isPresent()) {
                logger.debug("PTM-Online: Runden-Abgleich offen, neuer Abruf in {} ms", wiederholung.getAsLong());
                offen.set(true);
                planeEin(wiederholung.getAsLong());
            }
            if (stand.isEmpty()) {
                return;
            }
            onlineStandAbgerufen = Instant.now();
            standVeraltet = false;
            PtmOnlineErfassungsRunner.OnlineStandAbruf bisher = onlineStand;
            Optional<String> bisherigerStatus = bisher == null || !bisher.tournamentId().equals(tournamentId)
                    ? Optional.empty() : bisher.stand().map(SyncStandDto::status);
            onlineStand = new PtmOnlineErfassungsRunner.OnlineStandAbruf(tournamentId, stand);
            if (rundenOffen || veraltet || !bisherigerStatus.equals(Optional.ofNullable(stand.get().status()))) {
                anstossen();
            }
        }

        /** Dokument-Seite im eigenen, stillen SheetRunner; der Hintergrund wartet darauf. */
        private Optional<PtmOnlineErfassungsRunner.Erfassung> erfasse(WorkingSpreadsheet ws, TurnierSystem ts)
                throws GenerateException, InterruptedException {
            PtmOnlineErfassungsRunner runner = new PtmOnlineErfassungsRunner(ws, ts, checkin, meldelistenSync, onlineStand,
                    ergebnismeldungen);
            fuehreAus(runner, "PTM-Online: Aufträge konnten nicht erfasst werden");
            return runner.erfassung();
        }

        private Optional<SyncStandDto> holeOnlineStand(TournamentSyncClient client, String tournamentId)
                throws InterruptedException {
            try {
                SyncStandDto stand = client.fetchSyncStand(tournamentId);
                PtmOnlineAktivitaeten.erreicht(oid, Kanal.ABRUF);
                return Optional.of(stand);
            } catch (IOException e) {
                logger.debug("PTM-Online: Online-Zustand von {} nicht abrufbar, erfasse ohne", tournamentId, e);
                Optional<PtmOnlineZugriffsfehler> zugriffsfehler = PtmOnlineZugriffsfehler.aus(e);
                if (zugriffsfehler.isPresent()) {
                    halteWegenZugriff(zugriffsfehler.get(), tournamentId, e.getMessage());
                } else {
                    PtmOnlineAktivitaeten.gestoert(oid, Kanal.ABRUF, PtmOnlineFehlerText.fuer(e), null, 0);
                }
                return Optional.empty();
            }
        }

        /**
         * Sendet die offenen Aufträge. Vor jedem Auftrag wird geprüft, ob das Dokument noch beobachtet wird: Wird es
         * währenddessen schreibgeschützt oder getrennt ({@link #beenden()}), geht kein weiterer Auftrag hinaus; die
         * übrigen bleiben offen.
         *
         * @throws InterruptedException auch, wenn die Beobachtung während des Versands endet
         */
        VersandStopp sende(AuftragsBestand bestand, AuftragsSender client, boolean pausiert)
                throws InterruptedException {
            bestand.versandSperre().lockInterruptibly();
            try {
                // Kein Nachstellen hier: Ein Ersatzauftrag ginge sonst ungespeichert hinaus. Das erledigt die
                // unmittelbar vorausgehende Erfassung im Dokument-Kontext.
                List<SyncAuftrag> auftraege = bestand.zuSenden(pausiert);
                PtmOnlineVersandBericht bericht = PtmOnlineVersandBericht.beginne(oid, auftraege);
                VersandStopp stopp;
                try {
                    AuftragsSender sender = nurSolangeBeobachtet(bestand.mitVersandVermerk(client));
                    stopp = PtmOnlineAuftraege.sendeMitEndstandSperre(auftraege, sender, ergebnis -> {
                        bestand.gesendet(ergebnis);
                        bericht.gesendet(ergebnis);
                        beachteAblehnung(ergebnis);
                        beachteHuckepack(ergebnis.antwort().ergebnismeldungen());
                        beachteTurnierStatus(ergebnis.antwort().turnierStatus());
                    });
                } finally {
                    PtmOnlineAktivitaeten.beendet(oid);
                }
                bericht.abgeschlossen(stopp, naechsteWiederholungMs.get());
                return stopp;
            } finally {
                bestand.versandSperre().unlock();
            }
        }

        /**
         * Prüft vor jedem Auftrag, ob noch beobachtet wird. Muss den Versandvermerk umschließen: Ein abgebrochener
         * Auftrag darf nicht als möglicherweise angekommen gelten, sonst ließe er sich (z.&nbsp;B. ein Storno einer
         * wiederhergestellten Meldung) nicht mehr zurücknehmen.
         */
        private AuftragsSender nurSolangeBeobachtet(AuftragsSender sender) {
            return auftrag -> {
                pruefeNichtBeendet();
                return sender.sende(auftrag);
            };
        }

        /** Eine Ablehnung wegen Konflikt (409) kann auf einen online geänderten Zustand zurückgehen. */
        private void beachteAblehnung(VersandErgebnis ergebnis) {
            if (!ergebnis.angenommen() && ergebnis.antwort().status() == HTTP_KONFLIKT) {
                standVeraltet = true;
            }
        }

        /**
         * Huckepack einer Sync-Antwort: Weicht die Zahl offener Meldungen vom zuletzt abgeholten Stand ab, wird sofort
         * abgeholt; bei eingeschalteter Meldung läuft sonst der regelmäßige Abruf. Ist die Meldung abgeschaltet und
         * stehen noch Meldungen in der Liste, räumt ein letzter Abruf sie weg.
         */
        private void beachteHuckepack(@Nullable ErgebnismeldungsStand stand) {
            if (stand == null) {
                return;
            }
            PtmOnlineErfassungsRunner.ErgebnismeldungsAbruf bekannt = ergebnismeldungen;
            int bekannteOffene = bekannt == null ? -1 : bekannt.meldungen().size();
            if (stand.aktiv()) {
                planeMeldungsAbruf(stand.offen() != bekannteOffene ? 0 : meldungsAbrufAbstand());
            } else if (bekannteOffene > 0) {
                planeMeldungsAbruf(0);
            }
        }

        /**
         * Huckepack mit dem Turnierstatus: Weicht er vom bekannten Online-Zustand ab (z.&nbsp;B. online von Entwurf auf
         * Anmeldung gestellt), übernimmt ihn der nächste Durchlauf in den Sync-Zustand. Ohne bekannten Zustand nichts zu
         * tun – den holt der erste Durchlauf nach dem Öffnen oder Verbinden ohnehin.
         * <p>
         * Der Huckepack nennt nur den Status; der nachgeführte Stand gilt daher als unvollständig (z.&nbsp;B. fehlt nach
         * einem online zurückgesetzten Start dessen {@code runningResetAt}). Braucht eine Erfassung den vollständigen
         * Stand (erster Live-Stand nach Abgleich), ruft sie ihn erst ab.
         */
        private void beachteTurnierStatus(@Nullable String turnierStatus) {
            if (turnierStatus == null) {
                return;
            }
            statusPerHuckepack = true;
            PtmOnlineErfassungsRunner.OnlineStandAbruf bekannt = onlineStand;
            if (bekannt == null) {
                return;
            }
            bekannt.mitGemeldetemStatus(turnierStatus).ifPresent(neu -> {
                onlineStand = neu;
                anstossen();
            });
        }

        /** Plant den Abruf der Ergebnismeldungen; ein früher geplanter Abruf bleibt, ein späterer wird vorgezogen. */
        private void planeMeldungsAbruf(long verzoegerungMs) {
            synchronized (PtmOnlineLiveBeobachter.this) {
                if (beendet || geschlossen || !PtmOnlineAktivierung.istAktiv()) {
                    return;
                }
                ScheduledFuture<?> geplant = naechsterMeldungsAbruf;
                if (geplant != null && !geplant.isDone()) {
                    if (geplant.getDelay(TimeUnit.MILLISECONDS) <= verzoegerungMs) {
                        return;
                    }
                    geplant.cancel(false);
                }
                naechsterMeldungsAbruf = ausfuehrung.schedule(this::holeErgebnismeldungen, verzoegerungMs,
                        TimeUnit.MILLISECONDS);
            }
        }

        /**
         * Holt die offenen Ergebnismeldungen (Thread „PTM-Online-Live“). Ein geänderter Stand stößt einen Durchlauf
         * an, der die Konfliktliste nachführt; ein geänderter Turnierstatus ebenso. Regelmäßig abgeholt wird nur,
         * solange die Meldung eingeschaltet ist und das Turnier läuft – sonst erst wieder nach einem Huckepack oder
         * einem Sofort-Signal.
         */
        void holeErgebnismeldungen() {
            TournamentSyncClient client = letzterClient;
            String tournamentId = letzteTurnierId;
            if (beendet || geschlossen || angehalten.get() || client == null || tournamentId == null) {
                return;
            }
            ErgebnismeldungenDto abruf;
            try {
                abruf = client.fetchErgebnismeldungen(tournamentId);
                PtmOnlineAktivitaeten.erreicht(oid, Kanal.ABRUF);
            } catch (IOException e) {
                Optional<PtmOnlineZugriffsfehler> zugriffsfehler = PtmOnlineZugriffsfehler.aus(e);
                if (zugriffsfehler.isPresent()) {
                    logger.debug("PTM-Online: Ergebnismeldungen von {} nicht abrufbar", tournamentId, e);
                    halteWegenZugriff(zugriffsfehler.get(), tournamentId, e.getMessage());
                    return;
                }
                logger.debug("PTM-Online: Ergebnismeldungen von {} nicht abrufbar, neuer Versuch in {} ms",
                        tournamentId, ERGEBNISMELDUNGEN_ABRUF_MS, e);
                PtmOnlineAktivitaeten.gestoert(oid, Kanal.ABRUF, PtmOnlineFehlerText.fuer(e),
                        Instant.now().plusMillis(ERGEBNISMELDUNGEN_ABRUF_MS), 0);
                planeMeldungsAbruf(ERGEBNISMELDUNGEN_ABRUF_MS);
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.debug("PTM-Online: Abruf der Ergebnismeldungen unterbrochen", e);
                return;
            }
            var neu = new PtmOnlineErfassungsRunner.ErgebnismeldungsAbruf(tournamentId, abruf.reports());
            if (!neu.equals(ergebnismeldungen)) {
                ergebnismeldungen = neu;
                anstossen();
            }
            beachteAbgerufenenStatus(tournamentId, abruf.status());
            aenderungsKanalSicherstellen(client, tournamentId);
            if (abruf.istAktiv()) {
                planeMeldungsAbruf(meldungsAbrufAbstand());
            }
        }

        /**
         * Der Abruf der Ergebnismeldungen nennt auch den Turnierstatus. Weicht er vom bekannten Online-Zustand ab
         * (z.&nbsp;B. online von Entwurf auf Anmeldung gestellt, ohne dass das Dokument seither etwas gesendet hat),
         * ruft der nächste Durchlauf den vollständigen Online-Zustand ab und übernimmt ihn in den Sync-Zustand und damit in
         * die Sidebar.
         */
        private void beachteAbgerufenenStatus(String tournamentId, String status) {
            if (status.isBlank()) {
                return;
            }
            PtmOnlineErfassungsRunner.OnlineStandAbruf bekannt = onlineStand;
            if (bekannt != null && bekannt.kenntStatus(tournamentId, status)) {
                return;
            }
            standVeraltet = true;
            anstossen();
        }

        /** Mit verbundenem Sofort-Signal reicht ein seltener Abruf als Sicherheitsnetz. */
        long meldungsAbrufAbstand() {
            PtmOnlineAenderungsKanal kanal = aenderungsKanal.get();
            return kanal != null && kanal.istVerbunden() ? ERGEBNISMELDUNGEN_SICHERHEITSNETZ_MS
                    : ERGEBNISMELDUNGEN_ABRUF_MS;
        }

        /**
         * Öffnet das Sofort-Signal des Turniers, falls noch keins besteht. Ein aufgegebenes Signal (Zugang abgelehnt,
         * zu viele Verbindungen) bleibt bis zur nächsten Bindung zu, damit nicht bei jedem Abruf neu verbunden wird.
         */
        private void aenderungsKanalSicherstellen(TournamentSyncClient client, String tournamentId) {
            PtmOnlineAenderungsKanal bisher = aenderungsKanal.get();
            if ((bisher != null && bisher.gehoertZu(tournamentId)) || beendet || geschlossen || angehalten.get()) {
                return;
            }
            var neu = new PtmOnlineAenderungsKanal(tournamentId, ausfuehrung,
                    listener -> client.oeffneAenderungsSignal(tournamentId, listener), this::onlineGeaendert);
            if (aenderungsKanal.compareAndSet(bisher, neu)) {
                if (bisher != null) {
                    bisher.stoppen();
                }
                neu.starten();
            }
        }

        void aenderungsKanalSchliessen() {
            PtmOnlineAenderungsKanal kanal = aenderungsKanal.getAndSet(null);
            if (kanal != null) {
                kanal.stoppen();
            }
        }

        void reagiere(VersandStopp stopp, WorkingSpreadsheet ws, TurnierSystem ts,
                PtmOnlineVerbindung verbindung, AuftragsBestand bestand) throws GenerateException, InterruptedException {
            switch (stopp) {
                case FERTIG -> naechsteWiederholungMs.set(VERZOEGERUNG_MS);
                case SCHLUESSEL_UNGUELTIG, KEIN_TURNIERZUGRIFF -> halteWegenZugriff(
                        PtmOnlineZugriffsfehler.aus(stopp).orElseThrow(), verbindung.tournamentId(), "Versand");
                case NETZ, SERVERFEHLER -> {
                    logger.debug("PTM-Online: Versand unterbrochen ({}), neuer Versuch in {} ms", stopp,
                            naechsteWiederholungMs.get());
                    wiederholen();
                }
                case DOKUMENT_GEFORKT -> {
                    PtmOnlineAktivitaeten.angehalten(oid, new Halt(I18n.get("sidebar.ptmonline.halt.dokument_geforkt")));
                    frageNachDokumentstand(
                            new DokumentstandFrage(bestand, verbindung.gebundenerClient(), verbindung.tournamentId()));
                }
                case BINDUNG_ABGELOEST -> {
                    PtmOnlineAktivitaeten.angehalten(oid, new Halt(I18n.get("sidebar.ptmonline.halt.bindung_abgeloest")));
                    halteAn("ptmonline.fehler.bindung_abgeloest");
                }
                // Die Verbindung wird aufgehoben und der Stand dabei verworfen; die Turnierleitung erfährt es per Hinweis.
                case TURNIER_GELOESCHT -> verbindungAufheben(ws, ts, verbindung);
            }
        }

        /** Hält den Versand bis zu einer neuen Bindung an und informiert die Turnierleitung einmal. */
        private void halteAn(String meldungSchluessel) {
            aenderungsKanalSchliessen();
            if (angehalten.compareAndSet(false, true)) {
                zeigeWarnung(I18n.get(meldungSchluessel));
            }
        }

        /**
         * PTM-Online verweigert den Zugriff: Versand und Abruf bis zu einer neuen Bindung oder geänderten Zugangsdaten
         * anhalten, statt endlos zu wiederholen. Grund und Abhilfe erfährt die Turnierleitung einmal; protokolliert wird
         * genau eine Zeile.
         *
         * @param quelle wobei der Zugriff verweigert wurde (Versand oder Fehlertext des Abrufs)
         */
        void halteWegenZugriff(PtmOnlineZugriffsfehler fehler, String tournamentId, String quelle) {
            aenderungsKanalSchliessen();
            if (angehalten.compareAndSet(false, true)) {
                zugriffsHalt = fehler;
                logger.warn("PTM-Online: Zugriff auf Turnier {} verweigert ({}, HTTP {}), Abgleich dieses Dokuments "
                        + "angehalten – {}", tournamentId, fehler, fehler.httpStatus(), quelle);
                PtmOnlineAktivitaeten.angehalten(oid, fehler.halt());
                zeigeWarnung(fehler.meldung());
            }
        }

        /** Geänderte Zugangsdaten: ein Halt wegen verweigerten Zugriffs gilt nicht mehr. */
        void zugriffsHaltAufheben() {
            if (zugriffsHalt != null) {
                zugriffsHalt = null;
                angehalten.set(false);
                PtmOnlineAktivitaeten.haltAufgehoben(oid);
            }
        }

        private void zeigeWarnung(String meldung) {
            LoMainThread.post(xContext, () -> {
                if (!beendet) {
                    MessageBox.from(xContext, MessageBoxTypeEnum.WARN_OK).caption(I18n.get("ptmonline.menu.toplevel"))
                            .message(meldung).show();
                }
            });
        }

        /**
         * PTM-Online kennt neuere Aufträge dieses Dokuments: Versand anhalten und die Turnierleitung einmal fragen,
         * ob der Stand dieses Dokuments gelten soll. Die Rückfrage läuft auf dem Main-Thread.
         */
        private void frageNachDokumentstand(DokumentstandFrage frage) {
            aenderungsKanalSchliessen();
            if (angehalten.compareAndSet(false, true)) {
                dokumentstandFrage.set(frage);
                LoMainThread.post(xContext, this::stelleDokumentstandFrage);
            }
        }

        /** Main-Thread: Rückfrage; bei „Ja“ übernimmt der Hintergrund den Server-Zähler. */
        private void stelleDokumentstandFrage() {
            DokumentstandFrage frage = dokumentstandFrage.get();
            if (beendet || geschlossen || frage == null) {
                return;
            }
            if (!PtmOnlineDokumentstand.frageUebernahme(xContext)) {
                dokumentstandFrage.compareAndSet(frage, null);
                logger.info("PTM-Online: Stand des Dokuments soll nicht gelten, Versand bleibt angehalten");
                return;
            }
            planeDokumentstandUebernahme(0);
        }

        /** Hintergrund: Server-Zähler übernehmen und den vollständigen Stand des Dokuments neu erfassen. */
        private void uebernehmeDokumentstand() {
            DokumentstandFrage frage = dokumentstandFrage.getAndSet(null);
            if (frage == null || beendet || geschlossen) {
                return;
            }
            try {
                PtmOnlineDokumentstand.uebernehme(frage.bestand(), frage.client(), frage.tournamentId());
            } catch (IOException e) {
                // Die Antwort der Turnierleitung gilt weiter: nur der Abruf des Zählerstands wird wiederholt.
                logger.warn("PTM-Online: Zählerstand nicht abrufbar, neuer Versuch in {} ms", naechsteWiederholungMs.get(),
                        e);
                dokumentstandFrage.set(frage);
                planeDokumentstandUebernahme(naechsteWiederholungMs.get());
                verdoppleWiederholungsabstand();
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.debug("PTM-Online: Übernahme des Dokumentstands unterbrochen", e);
                return;
            }
            // Versand läuft wieder; die nächste Erfassung überträgt Runden, Rangliste und Einstellungen vollständig.
            bindungErneuert();
            PtmOnlineLiveSync.vergessen(frage.bestand(), frage.tournamentId());
            PtmOnlineSpieleinstellungen.vergessen(frage.bestand(), frage.tournamentId());
            anstossen();
        }

        private void planeDokumentstandUebernahme(long verzoegerungMs) {
            synchronized (PtmOnlineLiveBeobachter.this) {
                if (!beendet && !geschlossen) {
                    ausfuehrung.schedule(this::uebernehmeDokumentstand, verzoegerungMs, TimeUnit.MILLISECONDS);
                }
            }
        }

        /**
         * Das Online-Turnier wurde in PTM-Online gelöscht: statt endlos zu wiederholen, wird das Blatt „PTMOnline
         * Sync“ archiviert (gilt dann als nicht verbunden) und einmal darauf hingewiesen. Das Turnier läuft im
         * Dokument normal weiter.
         */
        private void verbindungAufheben(WorkingSpreadsheet ws, TurnierSystem ts, PtmOnlineVerbindung verbindung)
                throws GenerateException, InterruptedException {
            logger.warn("PTM-Online: Online-Turnier {} wurde gelöscht, Verbindung wird aufgehoben",
                    verbindung.tournamentId());
            aenderungsKanalSchliessen();
            PtmOnlineLiveSync.vergessen(ws.getWorkingSpreadsheetDocument(), verbindung.tournamentId());
            PtmOnlineSpieleinstellungen.vergessen(ws.getWorkingSpreadsheetDocument(), verbindung.tournamentId());
            fuehreAus(new PtmOnlineArchivRunner(ws, ts, verbindung.mapping()),
                    "PTM-Online: Blatt konnte nach dem Löschen des Online-Turniers nicht archiviert werden");
            LoMainThread.post(xContext, this::zeigeTurnierGeloescht);
        }

        private void zeigeTurnierGeloescht() {
            if (beendet) {
                return;
            }
            MessageBox.from(xContext, MessageBoxTypeEnum.WARN_OK).caption(I18n.get("ptmonline.menu.toplevel"))
                    .message(I18n.get("ptmonline.turnier.geloescht")).show();
        }

        /** Meldet Anlagen, die PTM-Online abgelehnt hat (bereits angemeldet oder nach dem Turnierstart). */
        private void zeigeHinweise(PtmOnlineAuftraege.Anwendung anwendung) {
            List<String> hinweise = new ArrayList<>();
            if (!anwendung.abgelehnt().isEmpty()) {
                hinweise.add(RegistrationImportTask.onlineAbgelehntHinweis(anwendung.abgelehnt()));
            }
            if (!anwendung.nachStart().isEmpty()) {
                hinweise.add(I18n.get("ptmonline.hinweis.nach_start_lokal",
                        String.join(", ", anwendung.nachStart())));
            }
            if (!hinweise.isEmpty()) {
                PtmOnlineSpielrundeSync.zeigeFehlerSammlung(xContext, hinweise);
            }
        }

        /** Führt einen stillen Lauf aus und wartet darauf; ist gerade ein anderer Lauf aktiv, wird verschoben. */
        private void fuehreAus(SheetRunner runner, String fehlertext)
                throws GenerateException, InterruptedException {
            pruefeNichtBeendet();
            // Läuft während der Ergebniserfassung – die Zelleingabe des Anwenders darf nicht abbrechen.
            runner.eingabeschonend().startSilent();
            if (runner.getState() == Thread.State.NEW) {
                throw new LaufVerschoben("Lauf verschoben, ein anderer Lauf ist aktiv");
            }
            warteAufRunner(runner);
            if (runner.isLetzterLaufFehlgeschlagen()) {
                throw new GenerateException(fehlertext);
            }
        }

        private void wiederholen() {
            offen.set(true);
            planeEin(naechsteWiederholungMs.get());
            verdoppleWiederholungsabstand();
        }

        private void verdoppleWiederholungsabstand() {
            naechsteWiederholungMs.updateAndGet(abstand -> Math.min(abstand * 2, MAX_WIEDERHOLUNG_MS));
        }

        /** Bricht ab, wenn der Beobachter oder diese Beobachtung beendet ist (getrennt, schreibgeschützt, geschlossen). */
        private void pruefeNichtBeendet() throws InterruptedException {
            if (beendet || geschlossen || !PtmOnlineAktivierung.istAktiv() || Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("PTM-Online-Live-Beobachter wurde beendet");
            }
        }
    }

    /** Offene Rückfrage nach {@code document_forked}: was bei „Ja“ übernommen wird. */
    private record DokumentstandFrage(AuftragsBestand bestand, TournamentSyncClient client, String tournamentId) {}

    /** Ein Abbruch des wartenden Schedulers darf keinen weiterlaufenden UNO-Kind-Thread zurücklassen. */
    static void warteAufRunner(Thread runner) throws InterruptedException {
        try {
            runner.join();
        } catch (InterruptedException e) {
            runner.interrupt();
            boolean fertig = false;
            while (!fertig) {
                try {
                    runner.join();
                    fertig = true;
                } catch (InterruptedException erneut) {
                    runner.interrupt();
                }
            }
            Thread.currentThread().interrupt();
            throw e;
        }
    }

    /** Ein anderer SheetRunner belegt gerade das Dokument; die Erfassung folgt im nächsten Durchlauf. */
    private static final class LaufVerschoben extends GenerateException {

        private static final long serialVersionUID = 1L;

        LaufVerschoben(String grund) {
            super("PTM-Online Live: " + grund);
        }
    }
}
