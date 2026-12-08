/*
 * Erstellung 12.01.2020 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.info;


import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XWindow;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.EventObject;
import com.sun.star.ui.XSidebar;

import com.sun.star.beans.XPropertySet;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.comp.newrelease.ReleaseUpdateService;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.webserver.TurnierStatusErmittler;
import de.petanqueturniermanager.webserver.WebServerManager;
import de.petanqueturniermanager.comp.turnierevent.ITurnierEvent;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.sidebar.BaseSidebarContent;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.layout.AusblendbaresLayout;
import de.petanqueturniermanager.sidebar.layout.ControlLayout;
import de.petanqueturniermanager.sidebar.layout.HorizontalLayout;
import de.petanqueturniermanager.sidebar.layout.TextKuerzendesLayout;
import de.petanqueturniermanager.timer.TimerListener;
import de.petanqueturniermanager.timer.TimerManager;
import de.petanqueturniermanager.timer.TimerState;
import de.petanqueturniermanager.whatsapp.WhatsAppStatusAnzeige;
import de.petanqueturniermanager.whatsapp.WhatsAppStatusBeobachter;

/**
 * Zeigt die installierte Plugin-Version, das aktuelle Turniersystem, den Turnier-Timer, den Webserver-Status und – wenn
 * WhatsApp-Chats konfiguriert sind – den Zustand der WhatsApp-Bridge. Der Zustand der PTM-Online-Verbindung hat ein
 * eigenes Panel ({@code PtmOnlineSidebarContent}).
 *
 * @author Michael Massee
 */
public class InfoSidebarContent extends BaseSidebarContent implements TimerListener {

    private static final Logger logger = LogManager.getLogger(InfoSidebarContent.class);

    private volatile XFixedText versionLabel;
    private XFixedText turnierSystemLabel;
    private XFixedText turnierSchrittLabel;
    private volatile XFixedText timerLabel;
    private volatile XControl timerIconControl;
    private volatile XControl webserverIconControl;
    private volatile XFixedText webserverStatusLabel;
    private volatile WhatsAppZeile whatsAppZeile;
    /** Zuletzt vom {@link WhatsAppStatusBeobachter} gemeldete Anzeige (aus dessen Thread geschrieben). */
    private volatile Optional<WhatsAppStatusAnzeige> whatsAppAnzeige = Optional.empty();
    /** Zuletzt tatsächlich angezeigte WhatsApp-Anzeige; nur auf dem Main-Thread benutzt. */
    private Optional<WhatsAppStatusAnzeige> angezeigteWhatsAppAnzeige = Optional.empty();
    // Diese Listener feuern aus Hintergrund-Threads (SheetRunner-Worker, WebServerManager,
    // ReleaseUpdateService). Ihre Rümpfe rufen label.setText(...) auf – eine VCL-Operation,
    // die NUR auf dem LO-Main-Thread laufen darf (sonst Freeze/Deadlock auf der SolarMutex,
    // v.a. Windows). Daher via aufMainThread(...) marshallen.
    private final Runnable runnerZustandListener = () -> aufMainThread(this::runnerZustandAktualisieren);
    private final Runnable webserverStatusListener = () -> aufMainThread(this::webserverStatusAktualisieren);
    private final Runnable versionUpdateCallback = () -> aufMainThread(this::versionLabelAktualisieren);
    private final Consumer<Optional<WhatsAppStatusAnzeige>> whatsAppStatusListener = this::whatsAppStatusEmpfangen;

    /** Symbol, gekürzter Text und Sichtbarkeit der WhatsApp-Zeile. */
    private record WhatsAppZeile(XControl symbol, TextKuerzendesLayout text, AusblendbaresLayout sichtbarkeit) {
    }

    public InfoSidebarContent(WorkingSpreadsheet workingSpreadsheet, XWindow parentWindow, XSidebar xSidebar) {
        super(workingSpreadsheet, parentWindow, xSidebar);
        SheetRunner.addStateChangeListener(runnerZustandListener);
        WebServerManager.get().addStatusListener(webserverStatusListener);
        try {
            ReleaseUpdateService.get().addStatusListener(versionUpdateCallback);
        } catch (IllegalStateException e) {
            logger.debug("ReleaseUpdateService nicht initialisiert – Sidebar-Version statisch");
        }
        WhatsAppStatusBeobachter.get().anmelden(whatsAppStatusListener);
    }

    private static final int VERSION_UPDATE_TEXT_COLOR = 0xFF0000;

    @Override
    protected void felderHinzufuegen() {
        XControl versionControl = GuiFactory.createLabel(getGuiFactoryCreateParam(), getPluginVersion(),
                new Rectangle(0, 0, 200, 20), null);
        if (versionControl == null) {
            return;
        }
        versionLabel = Lo.qi(XFixedText.class, versionControl);
        versionTextFarbeAktualisieren(versionControl);
        getLayout().addLayout(new ControlLayout(versionControl), 1);

        XControl turnierSystemControl = GuiFactory.createLabel(getGuiFactoryCreateParam(),
                turnierSystemAnzeige(),
                new Rectangle(0, 0, 200, 20), null);
        if (turnierSystemControl != null) {
            turnierSystemLabel = Lo.qi(XFixedText.class, turnierSystemControl);
            getLayout().addLayout(new ControlLayout(turnierSystemControl), 1);
        }

        var schrittBildUrl = ExtensionsHelper.from(getCurrentSpreadsheet().getxContext())
                .getImageUrlDir() + "sidebar/fortschritt-20px.png";
        XControl schrittIconControl = GuiFactory.createBildControl(
                getGuiFactoryCreateParam(), schrittBildUrl, new Rectangle(0, 0, 20, 20), null);

        XControl turnierSchrittControl = GuiFactory.createLabel(getGuiFactoryCreateParam(),
                turnierSchrittAnzeige(),
                new Rectangle(0, 0, 200, 20), null);
        if (turnierSchrittControl != null) {
            turnierSchrittLabel = Lo.qi(XFixedText.class, turnierSchrittControl);
            var schrittZeile = new HorizontalLayout();
            if (schrittIconControl != null) {
                schrittZeile.addLayout(new ControlLayout(schrittIconControl, 20), 0);
            }
            schrittZeile.addLayout(new ControlLayout(turnierSchrittControl), 1);
            getLayout().addLayout(schrittZeile, 1);
        }

        timerZeileHinzufuegen();
        webserverZeileHinzufuegen();
        whatsAppZeileHinzufuegen();
    }

    /**
     * Ohne initialisierten {@link TimerManager} (z.B. Panel ohne vorherige Panel-Factory) fehlt nur die Timer-Zeile,
     * statt dass das ganze Panel scheitert.
     */
    private void timerZeileHinzufuegen() {
        if (!TimerManager.istInitialisiert()) {
            logger.warn("TimerManager nicht initialisiert – Sidebar ohne Timer-Anzeige");
            return;
        }
        var timerState = TimerManager.get().getAktuellerZustand();
        XControl timerIconCtrl = GuiFactory.createBildControl(
                getGuiFactoryCreateParam(), bildUrl(timerIconDateiname(timerState)),
                new Rectangle(0, 0, 20, 20), null);
        timerIconControl = timerIconCtrl;

        XControl timerControl = GuiFactory.createLabel(getGuiFactoryCreateParam(),
                timerAnzeige(timerState),
                new Rectangle(0, 0, 200, 20), null);
        if (timerControl != null) {
            timerLabel = Lo.qi(XFixedText.class, timerControl);
            var timerZeile = new HorizontalLayout();
            if (timerIconCtrl != null) {
                timerZeile.addLayout(new ControlLayout(timerIconCtrl, 20), 0);
            }
            timerZeile.addLayout(new ControlLayout(timerControl), 1);
            getLayout().addLayout(timerZeile, 1);
            TimerManager.get().addListener(this);
        }
    }

    private void webserverZeileHinzufuegen() {
        XControl wsIconCtrl = GuiFactory.createBildControl(
                getGuiFactoryCreateParam(), bildUrl(webserverIconDateiname()),
                new Rectangle(0, 0, 20, 20), null);
        webserverIconControl = wsIconCtrl;

        XControl wsStatusCtrl = GuiFactory.createLabel(getGuiFactoryCreateParam(),
                webserverStatusAnzeige(),
                new Rectangle(0, 0, 200, 20), null);
        if (wsStatusCtrl != null) {
            webserverStatusLabel = Lo.qi(XFixedText.class, wsStatusCtrl);
            var wsZeile = new HorizontalLayout();
            if (wsIconCtrl != null) {
                wsZeile.addLayout(new ControlLayout(wsIconCtrl, 20), 0);
            }
            wsZeile.addLayout(new ControlLayout(wsStatusCtrl), 1);
            getLayout().addLayout(wsZeile, 1);
        }
    }

    /**
     * Zeile mit dem Zustand der WhatsApp-Bridge. Ohne konfigurierte Chats ist sie ausgeblendet; der Inhalt kommt
     * ausschließlich vom {@link WhatsAppStatusBeobachter}, das Panel fragt die Bridge nie selbst ab.
     */
    private void whatsAppZeileHinzufuegen() {
        Optional<WhatsAppStatusAnzeige> anzeige = WhatsAppStatusBeobachter.get().aktuelleAnzeige();
        String symbolPfad = anzeige.map(a -> a.symbol().pfad())
                .orElse(WhatsAppStatusAnzeige.Symbol.INAKTIV.pfad());
        XControl symbolCtrl = GuiFactory.createBildControl(getGuiFactoryCreateParam(), bildUrl(symbolPfad),
                new Rectangle(0, 0, 20, 20), null);
        XControl textCtrl = GuiFactory.createLabel(getGuiFactoryCreateParam(), "", new Rectangle(0, 0, 200, 20), null);
        if (symbolCtrl == null || textCtrl == null) {
            return;
        }
        var text = new TextKuerzendesLayout(textCtrl, new ControlLayout(textCtrl));
        var zeile = new HorizontalLayout();
        zeile.addLayout(new ControlLayout(symbolCtrl, 20), 0);
        zeile.addLayout(text, 1);
        var sichtbarkeit = new AusblendbaresLayout(zeile, List.of(symbolCtrl, textCtrl), anzeige.isPresent());
        anzeige.ifPresent(a -> text.setText(a.text(), a.tooltip()));
        getLayout().addLayout(sichtbarkeit, 1);
        angezeigteWhatsAppAnzeige = anzeige;
        whatsAppZeile = new WhatsAppZeile(symbolCtrl, text, sichtbarkeit);
    }

    /**
     * Empfängt eine geänderte Anzeige vom {@link WhatsAppStatusBeobachter} – auf dessen Thread. Merkt sie nur vor und
     * verschiebt die UI-Arbeit auf den Main-Thread.
     */
    void whatsAppStatusEmpfangen(Optional<WhatsAppStatusAnzeige> anzeige) {
        whatsAppAnzeige = anzeige;
        aufMainThread(this::whatsAppZeileAktualisieren);
    }

    /** @return vollständiger Text der WhatsApp-Zeile; leer, wenn sie ausgeblendet ist oder fehlt */
    String whatsAppZeileText() {
        var zeile = whatsAppZeile;
        if (zeile == null || zeile.sichtbarkeit().getHeight() == 0) {
            return "";
        }
        return zeile.text().getText();
    }

    /** Läuft auf dem Main-Thread; ändert Controls nur, wenn sich die Anzeige wirklich geändert hat. */
    private void whatsAppZeileAktualisieren() {
        var zeile = whatsAppZeile;
        Optional<WhatsAppStatusAnzeige> anzeige = whatsAppAnzeige;
        if (zeile == null || anzeige.equals(angezeigteWhatsAppAnzeige)) {
            return;
        }
        angezeigteWhatsAppAnzeige = anzeige;
        try {
            anzeige.ifPresent(a -> {
                zeile.text().setText(a.text(), a.tooltip());
                setzeBild(zeile.symbol(), a.symbol().pfad());
            });
            if (zeile.sichtbarkeit().setSichtbar(anzeige.isPresent())) {
                requestLayout();
            }
        } catch (DisposedException e) {
            logger.debug("Sidebar bereits disposed beim WhatsApp-Status-Update – ignoriert", e);
        } catch (RuntimeException e) {
            logger.error("Fehler beim Aktualisieren der WhatsApp-Statuszeile", e);
        }
    }

    private String bildUrl(String pfad) {
        return ExtensionsHelper.from(getCurrentSpreadsheet().getxContext()).getImageUrlDir() + pfad;
    }

    private void setzeBild(XControl bild, String pfad) {
        if (bild == null) {
            return;
        }
        try {
            var model = Lo.qi(XPropertySet.class, bild.getModel());
            if (model != null) {
                model.setPropertyValue("ImageURL", bildUrl(pfad));
            }
        } catch (Exception e) {
            logger.error("Fehler beim Aktualisieren des Sidebar-Symbols {}", pfad, e);
        }
    }

    @Override
    public void onChange(TimerState state) {
        // Feuert aus dem TimerManager-Thread → VCL-Updates auf den Main-Thread verschieben.
        aufMainThread(() -> timerAnzeigeAktualisieren(state));
    }

    private void timerAnzeigeAktualisieren(TimerState state) {
        var label = timerLabel;
        if (label != null) {
            try {
                label.setText(timerAnzeige(state));
            } catch (Exception e) {
                logger.error("Fehler beim Aktualisieren des Timer-Labels", e);
            }
        }
        setzeBild(timerIconControl, timerIconDateiname(state));
    }

    @Override
    protected void felderAktualisieren(ITurnierEvent eventObj) {
        var label = turnierSystemLabel;
        if (label != null) {
            try {
                label.setText(turnierSystemAnzeige());
            } catch (Exception e) {
                logger.error("Fehler beim Aktualisieren des Turniersystem-Labels", e);
            }
        }
        var schrittLabel = turnierSchrittLabel;
        if (schrittLabel != null) {
            try {
                schrittLabel.setText(turnierSchrittAnzeige());
            } catch (Exception e) {
                logger.error("Fehler beim Aktualisieren des TurnierSchritt-Labels", e);
            }
        }
    }

    @Override
    protected void vorFensterDispose() {
        controlsVergessen();
    }

    private void controlsVergessen() {
        timerLabel = null;
        timerIconControl = null;
        versionLabel = null;
        turnierSystemLabel = null;
        turnierSchrittLabel = null;
        webserverStatusLabel = null;
        webserverIconControl = null;
        whatsAppZeile = null;
    }

    @Override
    protected void onDisposing(EventObject event) {
        controlsVergessen();
        WhatsAppStatusBeobachter.get().abmelden(whatsAppStatusListener);
        if (TimerManager.istInitialisiert()) {
            try {
                TimerManager.get().removeListener(this);
            } catch (Exception e) {
                logger.error("Fehler beim Entfernen des TimerListeners", e);
            }
        }
        SheetRunner.removeStateChangeListener(runnerZustandListener);
        WebServerManager.get().removeStatusListener(webserverStatusListener);
        try {
            ReleaseUpdateService.get().removeStatusListener(versionUpdateCallback);
        } catch (IllegalStateException e) {
            // Service nie initialisiert worden – ok.
        }
    }

    /**
     * Verschiebt eine UI-Aktualisierung via {@link LoMainThread#post} auf den LO-Main-Thread.
     * Wird von den aus Hintergrund-Threads gefeuerten Listenern genutzt, damit VCL-Operationen
     * (z.B. {@code setText}) nicht off-thread laufen.
     */
    private void aufMainThread(Runnable aktion) {
        var ws = getCurrentSpreadsheet();
        if (ws == null) {
            return;
        }
        LoMainThread.post(ws.getxContext(), aktion);
    }

    private void runnerZustandAktualisieren() {
        if (SheetRunner.isRunning()) {
            return;
        }
        var label = turnierSchrittLabel;
        if (label == null) {
            return;
        }
        try {
            label.setText(turnierSchrittAnzeige());
        } catch (DisposedException e) {
            logger.debug("Dokument bereits disposed beim TurnierSchritt-Label-Update – ignoriert");
        } catch (Exception e) {
            logger.error("Fehler beim Aktualisieren des TurnierSchritt-Labels nach Runner-Stop", e);
        }
    }

    String getPluginVersion() {
        var context = getCurrentSpreadsheet().getxContext();
        String installiert;
        boolean updateVerfuegbar = false;
        String neu = null;
        try {
            var service = ReleaseUpdateService.get();
            installiert = service.getInstallierteVersion()
                    .orElse(ExtensionsHelper.from(context).getVersionNummer());
            updateVerfuegbar = service.isUpdateVerfuegbar()
                    || GlobalProperties.get().isNewVersionCheckImmerTrue();
            if (updateVerfuegbar) {
                neu = service.getNeuesteVersionTag().orElse(null);
            }
        } catch (IllegalStateException e) {
            installiert = ExtensionsHelper.from(context).getVersionNummer();
        }
        if (installiert == null) {
            return "–";
        }
        if (updateVerfuegbar && neu != null) {
            return I18n.get("sidebar.info.version.neu", installiert, neu);
        }
        return I18n.get("sidebar.info.version", installiert);
    }

    private void versionLabelAktualisieren() {
        var label = versionLabel;
        if (label != null) {
            try {
                label.setText(getPluginVersion());
                versionTextFarbeAktualisieren(Lo.qi(XControl.class, label));
            } catch (Exception e) {
                logger.error("Fehler beim Aktualisieren des Versions-Labels", e);
            }
        }
    }

    private void versionTextFarbeAktualisieren(XControl control) {
        if (control == null) {
            return;
        }
        try {
            var modell = control.getModel();
            if (isVersionUpdateVerfuegbar()) {
                var props = Lo.qi(XPropertySet.class, modell);
                if (props != null) {
                    props.setPropertyValue("TextColor", Integer.valueOf(VERSION_UPDATE_TEXT_COLOR));
                }
            } else {
                var state = Lo.qi(com.sun.star.beans.XPropertyState.class, modell);
                if (state != null) {
                    state.setPropertyToDefault("TextColor");
                }
            }
        } catch (Exception e) {
            logger.error("Fehler beim Setzen der Versions-Textfarbe", e);
        }
    }

    private boolean isVersionUpdateVerfuegbar() {
        try {
            var service = ReleaseUpdateService.get();
            return service.isUpdateVerfuegbar()
                    || GlobalProperties.get().isNewVersionCheckImmerTrue();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    String turnierSystemAnzeige() {
        var system = getTurnierSystemAusDocument();
        var bezeichnung = (system != null) ? system.getBezeichnung() : "";
        return I18n.get("sidebar.info.turniersystem", bezeichnung);
    }

    String turnierSchrittAnzeige() {
        return TurnierStatusErmittler.ermitteln(getCurrentSpreadsheet());
    }

    private String timerAnzeige(TimerState state) {
        var anzeige = state.bezeichnung().isBlank()
                ? state.anzeige()
                : state.anzeige() + " " + state.bezeichnung();
        return I18n.get("sidebar.info.timer", anzeige);
    }

    private String timerIconDateiname(TimerState state) {
        return switch (state.zustand()) {
            case LAEUFT -> "sidebar/timer-start-20px.png";
            case PAUSIERT -> "sidebar/timer-pause-20px.png";
            default -> "sidebar/timer-stop-20px.png";
        };
    }

    private String webserverStatusAnzeige() {
        return WebServerManager.get().isLaeuft()
                ? I18n.get("sidebar.info.webserver.aktiv")
                : I18n.get("sidebar.info.webserver.gestoppt");
    }

    private String webserverIconDateiname() {
        return WebServerManager.get().isLaeuft()
                ? "sidebar/webserver-starten-20px.png"
                : "sidebar/webserver-stoppen-20px.png";
    }

    private void webserverStatusAktualisieren() {
        var label = webserverStatusLabel;
        if (label != null) {
            try {
                label.setText(webserverStatusAnzeige());
            } catch (Exception e) {
                logger.error("Fehler beim Aktualisieren des Webserver-Status-Labels", e);
            }
        }
        setzeBild(webserverIconControl, webserverIconDateiname());
    }
}
