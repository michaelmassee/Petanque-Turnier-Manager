/*
 * Erstellung 07.02.2020 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.Size;
import com.sun.star.awt.WindowEvent;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XUnitConversion;
import com.sun.star.awt.XWindow;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.util.MeasureUnit;

import de.petanqueturniermanager.basesheet.konfiguration.KonfigurationSingleton;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.AbstractWindowListener;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.konfigdialog.properties.element.AddConfigElementsToWindow;
import de.petanqueturniermanager.sidebar.layout.Layout;
import de.petanqueturniermanager.sidebar.layout.VerticalLayout;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * @author Michael Massee
 */
abstract class BasePropertiesDialog extends AbstractUnoDialog {

    private static final Logger logger = LogManager.getLogger(BasePropertiesDialog.class);

    private static final int DIALOG_MIN_HEIGHT = 30;
    private static final int DIALOG_MAX_HEIGHT = 600;
    private static final int DIALOG_WIDTH = 200;
    private static final int BORDER = 5;
    /** Reserve in Dialogeinheiten für den unteren Dialogrand. */
    private static final int DIALOG_UNTERE_SICHERHEITSRESERVE = 10;
    /**
     * Notnagel, falls der Peer keine Einheitenumrechnung liefert: Pixel je Dialogeinheit (vertikal).
     * Bewusst klein gewählt, damit der Dialog eher zu hoch als abgeschnitten ist.
     */
    private static final double PIXEL_JE_DIALOGEINHEIT_NOTNAGEL = 1.5;
    /** Breite der eigenen Scrollleiste in Dialogeinheiten. */
    private static final int SCROLLBAR_BREITE = 10;
    /** Breite der Scrollleiste in Pixeln, falls der Peer keine Einheitenumrechnung liefert. */
    private static final int SCROLLBAR_BREITE_NOTNAGEL_PIXEL = 16;
    /** Höchstens dieser Anteil der Bildschirm-Arbeitsfläche, Rest für Titelleiste und Fensterrahmen. */
    private static final int ANTEIL_ARBEITSFLAECHE_PROZENT = 85;
    private static final int ZEILEN_ABSTAND = 2;

    WorkingSpreadsheet currentSpreadsheet;
    private Layout layout;
    private ScrollbarerDialogInhalt scrollbarerInhalt;

    public BasePropertiesDialog(WorkingSpreadsheet currentSpreadsheet) {
        super(checkNotNull(currentSpreadsheet).getxContext());
        this.currentSpreadsheet = currentSpreadsheet;
    }

    /**
     * Prüft das Turniersystem, blendet die ProcessBox aus und zeigt den Dialog.
     */
    public final void createDialog() throws com.sun.star.uno.Exception {
        TurnierSystem turnierSystemAusDocument = new DocumentPropertiesHelper(currentSpreadsheet)
                .getTurnierSystemAusDocument();
        if (turnierSystemAusDocument == TurnierSystem.KEIN) {
            MessageBox.from(currentSpreadsheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("msg.caption.kein.turnier"))
                    .message(I18n.get("msg.text.kein.turnier")).show();
            return;
        }

        ProcessBox.from().hide(); // sonst überlappt
        erstelleUndAusfuehren();
    }

    @Override
    protected int getBreite() {
        return DIALOG_WIDTH;
    }

    @Override
    protected int getHoehe() {
        return DIALOG_MIN_HEIGHT;
    }

    @Override
    protected boolean istVeraenderbar() {
        return true;
    }

    @Override
    protected String getTitel() {
        try {
            TurnierSystem ts = new DocumentPropertiesHelper(currentSpreadsheet)
                    .getTurnierSystemAusDocument();
            return ts.getBezeichnung() + "  " + getTitle();
        } catch (Exception e) {
            logger.error(e.getMessage(), e);
            return getTitle();
        }
    }

    @Override
    protected final void erstelleFelder(
            XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog
    ) throws com.sun.star.uno.Exception {

        // Window-Adapter für Resize (xDialog ist dasselbe UNO-Objekt wie xControl)
        XWindow xWindow = Lo.qi(XWindow.class, xDialog);
        if (xWindow != null) {
            xWindow.addWindowListener(windowAdapter);
        }

        layout = new VerticalLayout(0, ZEILEN_ABSTAND);

        GuiFactoryCreateParam guiFactoryCreateParam = new GuiFactoryCreateParam(
                mcf, xContext, xToolkit, peer);
        AddConfigElementsToWindow addConfigElementsToWindow =
                new AddConfigElementsToWindow(guiFactoryCreateParam, currentSpreadsheet, layout);
        List<ConfigProperty<?>> konfigProperties =
                KonfigurationSingleton.getKonfigProperties(currentSpreadsheet);
        if (konfigProperties != null) {
            var stream = konfigProperties.stream().filter(getKonfigFieldFilter());
            var comparator = getKonfigFieldComparator();
            if (comparator != null) {
                stream = stream.sorted(comparator);
            }
            stream.forEach(addConfigElementsToWindow::addPropToPanel);
        }

        erstelleNachHauptFelder(guiFactoryCreateParam, addConfigElementsToWindow);

        XUnitConversion umrechnung = Lo.qi(XUnitConversion.class, peer);
        scrollbarerInhalt = ScrollbarerDialogInhalt.erstelle(guiFactoryCreateParam, layout, BORDER,
                scrollBarBreiteInPixel(umrechnung));

        int inhaltHoehe = inDialogEinheiten(umrechnung, layout.getHeight() + (BORDER * 2));
        int hoechstHoehe = inDialogEinheiten(umrechnung, xToolkit.getWorkArea().Height);
        dlgProps.setPropertyValue("Height", Integer.valueOf(berechneDialogHoehe(inhaltHoehe, hoechstHoehe)));
    }

    /**
     * Rechnet eine Pixelhöhe in Dialogeinheiten (APPFONT) um. Wie viele Pixel eine Dialogeinheit
     * hat, hängt von Systemschrift und Skalierung ab (z.B. Linux Mint anders als Windows) – daher
     * über den Dialog-Peer statt mit einem festen Faktor.
     */
    private static int inDialogEinheiten(XUnitConversion umrechnung, int hoeheInPixel) {
        if (umrechnung != null) {
            try {
                return umrechnung.convertSizeToLogic(new Size(0, hoeheInPixel), MeasureUnit.APPFONT).Height;
            } catch (com.sun.star.lang.IllegalArgumentException e) {
                logger.error(e.getMessage(), e);
            }
        }
        return (int) Math.ceil(hoeheInPixel / PIXEL_JE_DIALOGEINHEIT_NOTNAGEL);
    }

    private static int scrollBarBreiteInPixel(XUnitConversion umrechnung) {
        if (umrechnung != null) {
            try {
                return umrechnung.convertSizeToPixel(new Size(SCROLLBAR_BREITE, 0), MeasureUnit.APPFONT).Width;
            } catch (com.sun.star.lang.IllegalArgumentException e) {
                logger.error(e.getMessage(), e);
            }
        }
        return SCROLLBAR_BREITE_NOTNAGEL_PIXEL;
    }

    /**
     * Dialoghöhe in Dialogeinheiten: Inhalt plus Reserve für den unteren Rand, höchstens ein Anteil der
     * Bildschirm-Arbeitsfläche (Platz für Titelleiste und Fensterrahmen). Passt der Inhalt nicht hinein,
     * scrollt der Dialog ({@link ScrollbarerDialogInhalt}).
     *
     * @param inhaltHoehe       Höhe der Layout-Zeilen in Dialogeinheiten
     * @param arbeitsflaecheHoehe Höhe der Bildschirm-Arbeitsfläche in Dialogeinheiten
     */
    static int berechneDialogHoehe(int inhaltHoehe, int arbeitsflaecheHoehe) {
        int hoechstHoehe = Math.min(DIALOG_MAX_HEIGHT, arbeitsflaecheHoehe * ANTEIL_ARBEITSFLAECHE_PROZENT / 100);
        int hoehe = inhaltHoehe + DIALOG_UNTERE_SICHERHEITSRESERVE;
        return Math.max(Math.min(hoehe, hoechstHoehe), DIALOG_MIN_HEIGHT);
    }

    /**
     * Erweiterungspunkt: wird nach den Haupt-Feldern aufgerufen.
     * Unterklassen können hier zusätzliche Elemente (z. B. Trennlinie + Tab-Farben) hinzufügen.
     */
    protected void erstelleNachHauptFelder(GuiFactoryCreateParam param,
            AddConfigElementsToWindow addConfigElementsToWindow) throws com.sun.star.uno.Exception {
        // Standard: keine weiteren Felder
    }

    /**
     * @return Titel-Suffix (ohne TurnierSystem-Bezeichnung)
     */
    protected abstract String getTitle();

    private void doLayout(WindowEvent windowEvent) {
        if (scrollbarerInhalt != null) {
            scrollbarerInhalt.groesseGeaendert(windowEvent.Width, windowEvent.Height);
        } else if (layout != null) {
            layout.layout(new Rectangle(BORDER, BORDER, windowEvent.Width - (BORDER * 2),
                    windowEvent.Height - (BORDER * 2)));
        }
    }

    private final AbstractWindowListener windowAdapter = new AbstractWindowListener() {
        @Override
        public void windowResized(WindowEvent windowEvent) {
            try {
                doLayout(windowEvent);
            } catch (RuntimeException e) {
                logger.error(e.getMessage(), e);
            }
        }

        @Override
        public void disposing(EventObject event) {
            currentSpreadsheet = null;
            layout = null;
            scrollbarerInhalt = null;
        }
    };

    protected abstract Predicate<ConfigProperty<?>> getKonfigFieldFilter();

    /**
     * Optionale Sortier-Reihenfolge der gefilterten Properties; {@code null} = Original-Reihenfolge
     * der konfigurierten {@code KONFIG_PROPERTIES}-Liste beibehalten.
     */
    protected Comparator<ConfigProperty<?>> getKonfigFieldComparator() {
        return null;
    }
}
