/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog;

import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlModel;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindow;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.helper.Lo;

/**
 * Abstrakte Basisklasse für modale UNO-Dialoge.
 * Kapselt den Dialog-Boilerplate (Modell, Control, Toolkit, Peer) und
 * ruft nach OK {@link #beiOkGeklickt()} auf.
 */
public abstract class AbstractUnoDialog {

    protected final XComponentContext xContext;

    protected AbstractUnoDialog(XComponentContext xContext) {
        this.xContext = xContext;
    }

    /**
     * Erstellt den UNO-Dialog, zeigt ihn an und ruft bei OK {@link #beiOkGeklickt()} auf.
     */
    protected final void erstelleUndAusfuehren() throws com.sun.star.uno.Exception {
        DialogAufbau aufbau = baueDialog();
        try {
            short ergebnis = aufbau.xDialog().execute();
            nachDemSchliessen();
            if (ergebnis == 1) {
                try {
                    beiOkGeklickt();
                } catch (com.sun.star.uno.Exception e) {
                    throw e;
                } catch (Exception e) {
                    throw new com.sun.star.uno.Exception(e.getMessage(), e);
                }
            }
        } finally {
            aufbau.dialog().dispose();
        }
    }

    /**
     * Baut den Dialog auf, ohne ihn modal auszuführen. Für Einbettung und UITests, die Layout und native Controls
     * prüfen, ohne an {@code execute()} zu blockieren. Der Aufrufer gibt den Dialog per {@code dispose()} frei.
     */
    public final DialogAufbau baueDialog() throws com.sun.star.uno.Exception {
        XMultiComponentFactory mcf = xContext.getServiceManager();

        // Dialog-Modell anlegen
        Object dialogModel = mcf.createInstanceWithContext(
                "com.sun.star.awt.UnoControlDialogModel", xContext);
        XPropertySet dlgProps = Lo.qi(XPropertySet.class, dialogModel);
        dlgProps.setPropertyValue("PositionX", Integer.valueOf(50));
        dlgProps.setPropertyValue("PositionY", Integer.valueOf(50));
        dlgProps.setPropertyValue("Width",    Integer.valueOf(getBreite()));
        dlgProps.setPropertyValue("Height",   Integer.valueOf(getHoehe()));
        dlgProps.setPropertyValue("Moveable", Boolean.TRUE);
        dlgProps.setPropertyValue("Sizeable", Boolean.valueOf(istVeraenderbar()));
        dlgProps.setPropertyValue("Title",    getTitel());

        // Dialog-Control anlegen
        Object dialog = mcf.createInstanceWithContext(
                "com.sun.star.awt.UnoControlDialog", xContext);
        XControl xControl = Lo.qi(XControl.class, dialog);
        xControl.setModel(Lo.qi(XControlModel.class, dialogModel));
        XDialog xDialog = Lo.qi(XDialog.class, dialog);

        // Toolkit + Peer erzeugen
        Object toolkit = mcf.createInstanceWithContext(
                "com.sun.star.awt.Toolkit", xContext);
        XToolkit xToolkit = Lo.qi(XToolkit.class, toolkit);
        XWindow xWindow = Lo.qi(XWindow.class, xControl);
        xWindow.setVisible(false);
        // Parent-Peer = Container-Window des aufrufenden LO-Frames. Damit erkennt der
        // Window-Manager den Dialog als Transient/Child des Frames; nach Schließen kehrt
        // der Tastatur-Focus deterministisch zum aufrufenden Dokument zurück.
        // Ohne Parent (null) entscheidet der WM rein anhand der Stack-Order – bei mehreren
        // offenen Calc-Fenstern springt der Focus dann auf das zuletzt aktive andere Fenster.
        xControl.createPeer(xToolkit, holeParentPeer());
        XWindowPeer windowPeer = xControl.getPeer();

        XComponent dialogKomponente = Lo.qi(XComponent.class, dialog);
        try {
            erstelleFelder(
                    mcf,
                    Lo.qi(XMultiServiceFactory.class, dialogModel),
                    Lo.qi(XNameContainer.class, dialogModel),
                    xToolkit, windowPeer, dlgProps, xDialog);
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            dialogKomponente.dispose();
            throw e;
        }
        return new DialogAufbau(dialogKomponente, xDialog, xControl);
    }

    /** Enthält auch das Control für Einbettung, Layoutprüfung und Zugriff auf die nativen Kinder. */
    public record DialogAufbau(XComponent dialog, XDialog xDialog, XControl control) {
    }

    /** Titel der Titelleiste. */
    protected abstract String getTitel();

    /** Breite des Dialogs in UNO-Einheiten. */
    protected abstract int getBreite();

    /** Anfangshöhe des Dialogs in UNO-Einheiten. */
    protected abstract int getHoehe();

    /** Ob der Dialog vom Benutzer in der Größe verändert werden kann. Standard: false. */
    protected boolean istVeraenderbar() {
        return false;
    }

    /**
     * Liefert das Parent-Window des Dialogs. Unterklassen, die einen sinnvollen
     * Parent (z.B. das Container-Fenster des aufrufenden LO-Frames) liefern können,
     * sollten diese Methode überschreiben. Standard: {@code null} (kein Parent).
     */
    protected XWindowPeer holeParentPeer() {
        return null;
    }

    /**
     * Unterklassen fügen hier ihre UNO-Steuerelemente zum Dialog hinzu.
     *
     * @param mcf       XMultiComponentFactory für das Erzeugen von Diensten
     * @param xMSF      XMultiServiceFactory des Dialog-Modells (zum Erzeugen von Control-Modellen)
     * @param cont      XNameContainer des Dialog-Modells (zum Einfügen von Control-Modellen)
     * @param xToolkit  Toolkit für Peer-Erzeugung
     * @param peer      Fenster-Peer des Dialogs
     * @param dlgProps  Properties des Dialog-Modells
     * @param xDialog   Der laufende Dialog (z.B. für endExecute())
     */
    protected abstract void erstelleFelder(
            XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog
    ) throws com.sun.star.uno.Exception;

    /**
     * Wird nach jedem Schließen des Dialogs aufgerufen (OK, Abbrechen oder Fenster-X), noch vor
     * {@link #beiOkGeklickt()}. Standard-Implementierung ist leer.
     */
    protected void nachDemSchliessen() {
        // Standard: keine Aktion
    }

    /**
     * Wird nach Klick auf OK aufgerufen. Standard-Implementierung ist leer.
     */
    protected void beiOkGeklickt() throws Exception {
        // Standard: keine Aktion
    }

    /** Fügt ein Beschriftungsfeld ein; {@code mehrzeilig} bricht lange Texte um. */
    protected static void label(XMultiServiceFactory xMSF, XNameContainer cont, String name, String text,
            Rahmen rahmen, boolean mehrzeilig) throws com.sun.star.uno.Exception {
        XPropertySet props = modell(xMSF, "com.sun.star.awt.UnoControlFixedTextModel", rahmen);
        props.setPropertyValue("Label", text);
        props.setPropertyValue("MultiLine", Boolean.valueOf(mehrzeilig));
        cont.insertByName(name, props);
    }

    /** Fügt ein ganzzahliges Zahlenfeld mit Drehknopf ein. */
    protected static void numericField(XMultiServiceFactory xMSF, XNameContainer cont, String name, int wert,
            int min, int max, Rahmen rahmen) throws com.sun.star.uno.Exception {
        XPropertySet props = modell(xMSF, "com.sun.star.awt.UnoControlNumericFieldModel", rahmen);
        props.setPropertyValue("Value", (double) wert);
        props.setPropertyValue("ValueMin", (double) min);
        props.setPropertyValue("ValueMax", (double) max);
        props.setPropertyValue("DecimalAccuracy", Short.valueOf((short) 0));
        props.setPropertyValue("Spin", Boolean.TRUE);
        cont.insertByName(name, props);
    }

    /**
     * Fügt ein Kontrollkästchen ein.
     *
     * @return Modell des Kästchens: Property {@code State} (1 = angehakt) und {@code Enabled}
     */
    protected static XPropertySet checkBox(XMultiServiceFactory xMSF, XNameContainer cont, String name, String text,
            Rahmen rahmen, boolean angehakt) throws com.sun.star.uno.Exception {
        XPropertySet props = modell(xMSF, "com.sun.star.awt.UnoControlCheckBoxModel", rahmen);
        props.setPropertyValue("Label", text);
        props.setPropertyValue("State", Short.valueOf((short) (angehakt ? 1 : 0)));
        cont.insertByName(name, props);
        return props;
    }

    /**
     * Fügt eine Schaltfläche ein, {@code pushButtonType} aus {@code com.sun.star.awt.PushButtonType}.
     *
     * @return Modell der Schaltfläche, z.B. für {@code DefaultButton}
     */
    protected static XPropertySet button(XMultiServiceFactory xMSF, XNameContainer cont, String name, String text,
            Rahmen rahmen, short pushButtonType) throws com.sun.star.uno.Exception {
        XPropertySet props = modell(xMSF, "com.sun.star.awt.UnoControlButtonModel", rahmen);
        props.setPropertyValue("Label", text);
        props.setPropertyValue("PushButtonType", pushButtonType);
        cont.insertByName(name, props);
        return props;
    }

    private static XPropertySet modell(XMultiServiceFactory xMSF, String service, Rahmen rahmen)
            throws com.sun.star.uno.Exception {
        XPropertySet props = Lo.qi(XPropertySet.class, xMSF.createInstance(service));
        props.setPropertyValue("PositionX", rahmen.x());
        props.setPropertyValue("PositionY", rahmen.y());
        props.setPropertyValue("Width", rahmen.breite());
        props.setPropertyValue("Height", rahmen.hoehe());
        return props;
    }

    /** Lage und Größe eines Steuerelements in UNO-Dialogeinheiten. */
    public record Rahmen(int x, int y, int breite, int hoehe) {
    }
}
