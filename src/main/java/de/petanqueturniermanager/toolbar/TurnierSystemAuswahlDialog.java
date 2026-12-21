/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.toolbar;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XDialog2;
import com.sun.star.awt.XListBox;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XMultiServiceFactory;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetNew;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJMeldeListeSheet_New;
import de.petanqueturniermanager.kaskade.meldeliste.KaskadeMeldeListeSheetNew;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.ko.meldeliste.KoMeldeListeSheetNew;
import de.petanqueturniermanager.liga.meldeliste.LigaMeldeListeSheetNew;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterMeldeListeSheetNew;
import de.petanqueturniermanager.poule.meldeliste.PouleMeldeListeSheetNew;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_New;
import de.petanqueturniermanager.training.TrainingBefehle;
import de.petanqueturniermanager.triptete.meldeliste.TripTeteMeldeListeSheetNew;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Modaler Dialog zur Auswahl des Turniersystems beim Start eines neuen Turniers.
 * Zeigt alle verfügbaren Turniersysteme und am Ende das Training in einer ListBox an und startet
 * nach Bestätigung das gewählte System bzw. den Dialog für einen neuen Trainingstag.
 */
public class TurnierSystemAuswahlDialog extends AbstractUnoDialog {

    private static final Logger logger = LogManager.getLogger(TurnierSystemAuswahlDialog.class);

    private static final String CTL_BESCHRIFTUNG  = "lblBeschriftung";
    private static final String CTL_LISTBOX       = "lbTurnierSystem";
    private static final String CTL_BTN_OK        = "btnOk";
    private static final String CTL_BTN_ABBRECHEN = "btnAbbrechen";

    /** Turniersysteme alphabetisch, danach das Training (kein Turnier), wie im Hauptmenü hinter dem Trenner. */
    protected static final TurnierSystem[] AUSWAHL_SYSTEME = Stream.concat(Arrays.stream(new TurnierSystem[] {
            TurnierSystem.FORMULEX,
            TurnierSystem.JGJ,
            TurnierSystem.KO,
            TurnierSystem.KASKADE,
            TurnierSystem.LIGA,
            TurnierSystem.MAASTRICHTER,
            TurnierSystem.POULE,
            TurnierSystem.SCHWEIZER,
            TurnierSystem.SUPERMELEE,
            TurnierSystem.TRIPTETE
    }).sorted(Comparator.comparing(TurnierSystem::getBezeichnung, Collator.getInstance())),
            Stream.of(TurnierSystem.TRAINING))
            .toArray(TurnierSystem[]::new);

    protected final WorkingSpreadsheet ws;
    protected XListBox listBox;

    public TurnierSystemAuswahlDialog(WorkingSpreadsheet ws) {
        super(ws.getxContext());
        this.ws = ws;
    }

    public void zeige() throws com.sun.star.uno.Exception {
        erstelleUndAusfuehren();
    }

    @Override
    protected XWindowPeer holeParentPeer() {
        // Container-Fenster des aufrufenden Calc-Frames als Parent setzen, damit
        // nach Schließen des Dialogs der Focus beim Ursprungs-Dokument bleibt
        // (sonst entscheidet der WM bei mehreren offenen Calc-Fenstern beliebig).
        var peer = ws != null ? ws.getContainerWindowPeer() : null;
        logger.trace("[FOKUS-TRACE] {}: holeParentPeer ws={} peer={}",
                getClass().getSimpleName(),
                ws == null ? "null" : "set",
                peer == null ? "null" : "set");
        return peer;
    }

    @Override
    protected String getTitel() {
        return I18n.get("toolbar.start.dialog.titel");
    }

    @Override
    protected int getBreite() {
        return 160;
    }

    @Override
    protected int getHoehe() {
        return 110;
    }

    @Override
    protected void erstelleFelder(
            XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog
    ) throws com.sun.star.uno.Exception {

        label(xMSF, cont, CTL_BESCHRIFTUNG, I18n.get("toolbar.start.dialog.beschriftung"),
                new Rahmen(5, 5, 148, 10), false);

        fuegeListBoxEin(xMSF, cont, new Rahmen(5, 18, 148, 60));

        // OK ist Standard-Schaltfläche: Enter (auch in der Liste) bestätigt die Auswahl
        XPropertySet okButton = button(xMSF, cont, CTL_BTN_OK, I18n.get("toolbar.start.dialog.ok"),
                new Rahmen(35, 88, 50, 14), (short) PushButtonType.OK_value);
        okButton.setPropertyValue("DefaultButton", Boolean.TRUE);
        button(xMSF, cont, CTL_BTN_ABBRECHEN, I18n.get("toolbar.start.dialog.abbrechen"),
                new Rahmen(90, 88, 65, 14), (short) PushButtonType.CANCEL_value);

        XControlContainer xcc = Lo.qi(XControlContainer.class, xDialog);
        XControl ctrl = xcc.getControl(CTL_LISTBOX);
        listBox = ctrl != null ? Lo.qi(XListBox.class, ctrl) : null;
        if (listBox != null) {
            listBox.addActionListener(new DoppelklickBestaetigt(Lo.qi(XDialog2.class, xDialog)));
        }
    }

    @Override
    protected void beiOkGeklickt() throws Exception {
        var gewaehltesTurnierSystem = ausgewaehltesTurnierSystem();
        if (gewaehltesTurnierSystem.isEmpty()) {
            return;
        }
        logger.info("Turnier-Start: {}", gewaehltesTurnierSystem.get().getBezeichnung());
        starteNeueTurnierInDokument(ws, gewaehltesTurnierSystem.get());
    }

    /** Das in der Liste gewählte Turniersystem, leer ohne gültige Auswahl. */
    protected Optional<TurnierSystem> ausgewaehltesTurnierSystem() {
        if (listBox == null) {
            return Optional.empty();
        }
        short ausgewaehltIndex = listBox.getSelectedItemPos();
        if (ausgewaehltIndex < 0 || ausgewaehltIndex >= AUSWAHL_SYSTEME.length) {
            return Optional.empty();
        }
        return Optional.of(AUSWAHL_SYSTEME[ausgewaehltIndex]);
    }

    protected static void starteNeueTurnierInDokument(WorkingSpreadsheet zielWs, TurnierSystem system)
            throws Exception {
        switch (system) {
            case SUPERMELEE   -> new MeldeListeSheet_New(zielWs).startSilent();
            case SCHWEIZER    -> new SchweizerMeldeListeSheetNew(zielWs).startSilent();
            case MAASTRICHTER -> new MaastrichterMeldeListeSheetNew(zielWs).startSilent();
            case POULE        -> new PouleMeldeListeSheetNew(zielWs).startSilent();
            case LIGA         -> new LigaMeldeListeSheetNew(zielWs).startSilent();
            case JGJ          -> new JGJMeldeListeSheet_New(zielWs).startSilent();
            case KO           -> new KoMeldeListeSheetNew(zielWs).startSilent();
            case KASKADE      -> new KaskadeMeldeListeSheetNew(zielWs).startSilent();
            case FORMULEX     -> new FormuleXMeldeListeSheetNew(zielWs).startSilent();
            case TRIPTETE     -> new TripTeteMeldeListeSheetNew(zielWs).startSilent();
            case TRAINING     -> TrainingBefehle.trainingstagVorbereiten(zielWs);
            default           -> logger.warn("Unbekanntes Turniersystem für Start-Aktion: {}", system);
        }
    }

    /** ListBox mit allen Turniersystemen, der erste Eintrag ist vorausgewählt. */
    private static void fuegeListBoxEin(XMultiServiceFactory xMSF, XNameContainer cont, Rahmen rahmen)
            throws com.sun.star.uno.Exception {
        String[] bezeichnungen = Arrays.stream(AUSWAHL_SYSTEME).map(TurnierSystem::getBezeichnung)
                .toArray(String[]::new);
        XPropertySet props = Lo.qi(XPropertySet.class,
                xMSF.createInstance("com.sun.star.awt.UnoControlListBoxModel"));
        props.setPropertyValue("PositionX", rahmen.x());
        props.setPropertyValue("PositionY", rahmen.y());
        props.setPropertyValue("Width", rahmen.breite());
        props.setPropertyValue("Height", rahmen.hoehe());
        props.setPropertyValue("StringItemList", bezeichnungen);
        props.setPropertyValue("MultiSelection", Boolean.FALSE);
        props.setPropertyValue("SelectedItems", new short[] { 0 });
        cont.insertByName(CTL_LISTBOX, props);
    }

    /** Doppelklick auf einen Listeneintrag beendet den Dialog wie OK. */
    private record DoppelklickBestaetigt(XDialog2 dialog) implements XActionListener {

        private static final int ERGEBNIS_OK = 1;

        @Override
        public void actionPerformed(ActionEvent event) {
            if (dialog != null) {
                dialog.endDialog(ERGEBNIS_OK);
            }
        }

        @Override
        public void disposing(EventObject event) {
            // Dialog wird nach execute() verworfen, nichts freizugeben
        }
    }
}
