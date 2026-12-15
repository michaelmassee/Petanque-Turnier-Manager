/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.ptmonline;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XWindow;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.EventObject;
import com.sun.star.ui.XSidebar;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.Log4J;
import de.petanqueturniermanager.comp.PtmOnlineAktivierung;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.turnierevent.ITurnierEvent;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.onlinesync.SpieltagKontext;
import de.petanqueturniermanager.onlinesync.speicher.PtmOnlineSyncSpeicher;
import de.petanqueturniermanager.onlinesync.speicher.PtmOnlineSyncStatus;
import de.petanqueturniermanager.ptmonline.status.ProtokollEintrag;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaetsListener;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Stoerung;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Vermerk;
import de.petanqueturniermanager.sidebar.BaseSidebarContent;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.layout.AusblendbaresControlLayout;
import de.petanqueturniermanager.sidebar.layout.ControlLayout;
import de.petanqueturniermanager.sidebar.layout.TextKuerzendesLayout;

/**
 * Inhalt des Panels „PTM-Online“: Verbindung, letzte Übertragung und Status des Online-Turniers, dazu was gerade im
 * Hintergrund läuft, der letzte nennenswerte Vorgang sowie Störungen und ein angehaltener Versand
 * ({@link PtmOnlineAktivitaeten}). Bei Log-Level {@code debug} zusätzlich die letzten Protokolleinträge. Zeilen ohne
 * Inhalt sind ausgeblendet; zu lange Zeilen werden mit „…“ gekürzt, der volle Text steht im Tooltip.
 * <p>
 * Maßgeblich ist das Dokument dieser Sidebar (bei Supermelee der aktive Spieltag), nie der UI-Fokus – bei mehreren
 * offenen Turnieren zeigt jede Sidebar ihr eigenes Dokument.
 *
 * @author Michael Massee
 */
public class PtmOnlineSidebarContent extends BaseSidebarContent {

    private static final Logger logger = LogManager.getLogger(PtmOnlineSidebarContent.class);
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");
    static final int ANZAHL_PROTOKOLLZEILEN = PtmOnlineDokumentAktivitaet.PROTOKOLL_GROESSE;

    private volatile XFixedText verbindungLabel;
    /** Ausblendbare Zeilen in der Reihenfolge von {@link Zeilen#ausblendbare()}. */
    private volatile List<AusblendbareZeile> ausblendbareZeilen = List.of();
    // Feuert aus dem SheetRunner-Worker-Thread; setText ist VCL und darf nur auf den Main-Thread.
    private final Runnable runnerZustandListener = () -> aufMainThread(this::runnerZustandAktualisieren);
    // Feuert aus Hintergrund-Threads (PTM-Online-Live, PTM-Online-Status, SheetRunner).
    private final PtmOnlineAktivitaetsListener aktivitaetsListener = this::aktivitaetGeaendert;
    /** Bündelt Statusänderungen zu einer Aktualisierung auf dem Main-Thread. */
    private final AtomicBoolean aktualisierungGeplant = new AtomicBoolean();

    /** Zeile mit gekürztem Text (voller Text im Tooltip), die sich ausblenden lässt. */
    private record AusblendbareZeile(TextKuerzendesLayout text, AusblendbaresControlLayout sichtbarkeit) {
    }

    /**
     * Zeilen der Anzeige.
     *
     * @param verbindung    erste Zeile (verbunden, pausiert, nicht verbunden, nicht aktiviert)
     * @param letzterSync   Zeitpunkt der letzten erfolgreichen Übertragung, sofern verbunden und bekannt
     * @param onlineStatus  Status des Online-Turniers, sofern verbunden und bekannt
     * @param aktivitaet    laufender Hintergrundvorgang
     * @param zuletzt       letzter nennenswerter Vorgang
     * @param warnung       vorübergehende Störung
     * @param warnungDetail wartende Änderungen und nächster Versuch zur Störung
     * @param fehler        angehaltener Versand
     * @param protokoll     letzte Protokolleinträge (nur bei Log-Level {@code debug})
     */
    record Zeilen(String verbindung, Optional<String> letzterSync, Optional<String> onlineStatus,
            Optional<String> aktivitaet, Optional<String> zuletzt, Optional<String> warnung,
            Optional<String> warnungDetail, Optional<String> fehler, List<String> protokoll) {

        Zeilen {
            protokoll = List.copyOf(protokoll);
        }

        static Zeilen nur(String verbindungSchluessel) {
            return new Zeilen(I18n.get(verbindungSchluessel), Optional.empty(), Optional.empty(), Optional.empty(),
                    Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of());
        }

        /** Alle Zeilen unter der Verbindung; das Protokoll mit fester Länge, damit die Zahl der Zeilen feststeht. */
        List<Optional<String>> ausblendbare() {
            List<Optional<String>> zeilen = new ArrayList<>(List.of(letzterSync, onlineStatus, aktivitaet, zuletzt,
                    warnung, warnungDetail, fehler));
            for (int i = 0; i < ANZAHL_PROTOKOLLZEILEN; i++) {
                zeilen.add(i < protokoll.size() ? Optional.of(protokoll.get(i)) : Optional.empty());
            }
            return zeilen;
        }
    }

    public PtmOnlineSidebarContent(WorkingSpreadsheet workingSpreadsheet, XWindow parentWindow, XSidebar xSidebar) {
        super(workingSpreadsheet, parentWindow, xSidebar);
        SheetRunner.addStateChangeListener(runnerZustandListener);
        PtmOnlineAktivitaeten.addListener(aktivitaetsListener);
    }

    @Override
    protected void felderHinzufuegen() {
        Zeilen zeilen = zeilen();
        XControl verbindungCtrl = neuesLabel(zeilen.verbindung());
        if (verbindungCtrl == null) {
            return;
        }
        verbindungLabel = Lo.qi(XFixedText.class, verbindungCtrl);
        getLayout().addLayout(new ControlLayout(verbindungCtrl), 1);
        List<AusblendbareZeile> neu = new ArrayList<>();
        for (Optional<String> text : zeilen.ausblendbare()) {
            XControl ctrl = neuesLabel("");
            if (ctrl != null) {
                var sichtbarkeit = new AusblendbaresControlLayout(ctrl, text.isPresent());
                var zeile = new AusblendbareZeile(new TextKuerzendesLayout(ctrl, sichtbarkeit), sichtbarkeit);
                zeile.text().setText(text.orElse(""));
                getLayout().addLayout(zeile.text(), 1);
                neu.add(zeile);
            }
        }
        ausblendbareZeilen = List.copyOf(neu);
    }

    private XControl neuesLabel(String text) {
        return GuiFactory.createLabel(getGuiFactoryCreateParam(), text, new Rectangle(0, 0, 200, 20), null);
    }

    @Override
    protected void felderAktualisieren(ITurnierEvent event) {
        aktualisieren();
    }

    /** Verbinden, Abgleich, Pausieren/Fortsetzen, Trennen und die Live-Erfassung laufen als SheetRunner. */
    private void runnerZustandAktualisieren() {
        if (!SheetRunner.isRunning()) {
            aktualisieren();
        }
    }

    /** Fremd-Thread: nur für das Dokument dieser Sidebar, mehrere Änderungen ergeben eine Aktualisierung. */
    private void aktivitaetGeaendert(String dokumentOid) {
        var ws = getCurrentSpreadsheet();
        if (ws == null || !dokumentOid.equals(PtmOnlineAktivitaeten.oid(ws.getWorkingSpreadsheetDocument()))) {
            return;
        }
        if (aktualisierungGeplant.compareAndSet(false, true)) {
            aufMainThread(this::aktivitaetAktualisieren);
        }
    }

    private void aktivitaetAktualisieren() {
        aktualisierungGeplant.set(false);
        aktualisieren();
    }

    private void aufMainThread(Runnable aktion) {
        var ws = getCurrentSpreadsheet();
        if (ws != null) {
            LoMainThread.post(ws.getxContext(), aktion);
        }
    }

    /** Nur auf dem Main-Thread: Texte setzen und Zeilen ein- oder ausblenden. */
    private void aktualisieren() {
        var label = verbindungLabel;
        if (label == null) {
            return;
        }
        try {
            Zeilen zeilen = zeilen();
            label.setText(zeilen.verbindung());
            List<Optional<String>> texte = zeilen.ausblendbare();
            List<AusblendbareZeile> vorhanden = ausblendbareZeilen;
            boolean layoutGeaendert = false;
            for (int i = 0; i < vorhanden.size() && i < texte.size(); i++) {
                layoutGeaendert |= zeileAktualisieren(vorhanden.get(i), texte.get(i));
            }
            if (layoutGeaendert) {
                requestLayout();
            }
        } catch (DisposedException e) {
            logger.debug("Dokument bereits disposed beim PTM-Online-Status-Update – ignoriert", e);
        } catch (RuntimeException e) {
            logger.error("Fehler beim Aktualisieren des PTM-Online-Status", e);
        }
    }

    /** Setzt den Text einer ausblendbaren Zeile; liefert, ob sich ihre Sichtbarkeit geändert hat. */
    private static boolean zeileAktualisieren(AusblendbareZeile zeile, Optional<String> text) {
        zeile.text().setText(text.orElse(""));
        return zeile.sichtbarkeit().setSichtbar(text.isPresent());
    }

    /** Anzeige für das Dokument dieser Sidebar. */
    Zeilen zeilen() {
        if (!PtmOnlineAktivierung.istAktiv()) {
            return Zeilen.nur("sidebar.ptmonline.nicht_aktiv");
        }
        var ws = getCurrentSpreadsheet();
        var system = getTurnierSystemAusDocument();
        if (ws == null || system == null || system == TurnierSystem.KEIN) {
            return Zeilen.nur("sidebar.ptmonline.nicht_verbunden");
        }
        Integer spieltagNr = null;
        try {
            spieltagNr = SpieltagKontext.aktiverSpieltagOderNull(ws, system);
        } catch (GenerateException e) {
            logger.warn("Aktiver Spieltag für den PTM-Online-Status nicht ermittelbar", e);
        }
        PtmOnlineSyncStatus status = PtmOnlineSyncSpeicher.leseStatus(ws, spieltagNr);
        if (!status.verbunden()) {
            return Zeilen.nur("sidebar.ptmonline.nicht_verbunden");
        }
        Ansicht ansicht = PtmOnlineAktivitaeten.ansicht(PtmOnlineAktivitaeten.oid(ws.getWorkingSpreadsheetDocument()));
        Optional<String> warnung = ansicht.stoerung()
                .map(stoerung -> I18n.get("sidebar.ptmonline.warnung", stoerung.grund()));
        return new Zeilen(
                I18n.get(status.pausiert() ? "sidebar.ptmonline.pausiert" : "sidebar.ptmonline.verbunden"),
                juengster(status.letzterSync(), ansicht.letzteUebertragung())
                        .map(zeitpunkt -> I18n.get("sidebar.ptmonline.letzter_sync", uhrzeit(zeitpunkt))),
                status.onlineStatusAnzeige()
                        .map(onlineStatus -> I18n.get("sidebar.ptmonline.onlinestatus", onlineStatus)),
                ansicht.aktivitaet(),
                ansicht.zuletzt().map(PtmOnlineSidebarContent::zuletzt),
                warnung,
                ansicht.stoerung().flatMap(PtmOnlineSidebarContent::warnungDetail),
                fehler(ansicht),
                protokollSichtbar() ? ansicht.protokoll().stream().map(PtmOnlineSidebarContent::protokollzeile).toList()
                        : List.of());
    }

    private static Optional<Instant> juengster(Optional<Instant> gespeichert, Optional<Instant> sitzung) {
        return Stream.concat(gespeichert.stream(), sitzung.stream()).max(Instant::compareTo);
    }

    private static Optional<String> fehler(Ansicht ansicht) {
        return ansicht.halt().map(halt -> I18n.get("sidebar.ptmonline.fehler", halt.grund()));
    }

    private static String zuletzt(Vermerk vermerk) {
        return I18n.get("sidebar.ptmonline.zuletzt", vermerk.text(), uhrzeit(vermerk.zeitpunkt()));
    }

    /** „3 Änderungen warten, neuer Versuch 10:47“ – soweit bekannt. */
    static Optional<String> warnungDetail(Stoerung stoerung) {
        List<String> teile = new ArrayList<>();
        if (stoerung.wartend() > 0) {
            teile.add(I18n.get("sidebar.ptmonline.warnung.wartend", stoerung.wartend()));
        }
        stoerung.naechsterVersuch()
                .ifPresent(zeitpunkt -> teile.add(I18n.get("sidebar.ptmonline.warnung.versuch", uhrzeit(zeitpunkt))));
        return teile.isEmpty() ? Optional.empty() : Optional.of(String.join(", ", teile));
    }

    private static String protokollzeile(ProtokollEintrag eintrag) {
        return I18n.get(eintrag.fehler() ? "sidebar.ptmonline.protokoll.fehler" : "sidebar.ptmonline.protokoll.erfolg",
                uhrzeit(eintrag.zeitpunkt()), eintrag.text());
    }

    /** Das Protokoll ist Diagnose: nur bei Log-Level {@code debug}. */
    private static boolean protokollSichtbar() {
        return LogManager.getLogger(Log4J.LOGGERNAME).isDebugEnabled();
    }

    private static String uhrzeit(Instant zeitpunkt) {
        return UHRZEIT.format(zeitpunkt.atZone(ZoneId.systemDefault()));
    }

    @Override
    protected void vorFensterDispose() {
        felderVergessen();
    }

    @Override
    protected void onDisposing(EventObject event) {
        felderVergessen();
        SheetRunner.removeStateChangeListener(runnerZustandListener);
        PtmOnlineAktivitaeten.removeListener(aktivitaetsListener);
    }

    private void felderVergessen() {
        verbindungLabel = null;
        ausblendbareZeilen = List.of();
    }
}
