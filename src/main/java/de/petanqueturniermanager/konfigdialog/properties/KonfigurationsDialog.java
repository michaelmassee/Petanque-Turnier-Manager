package de.petanqueturniermanager.konfigdialog.properties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sun.star.awt.FontWeight;
import com.sun.star.awt.ItemEvent;
import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.Rectangle;
import com.sun.star.awt.Size;
import com.sun.star.awt.TextEvent;
import com.sun.star.awt.WindowEvent;
import com.sun.star.awt.XCheckBox;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XItemListener;
import com.sun.star.awt.XListBox;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XUnitConversion;
import com.sun.star.awt.XWindow;
import com.sun.star.awt.XWindow2;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.awt.tree.XMutableTreeDataModel;
import com.sun.star.awt.tree.XMutableTreeNode;
import com.sun.star.awt.tree.XTreeControl;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.util.MeasureUnit;
import com.sun.star.view.SelectionType;
import com.sun.star.view.XSelectionChangeListener;

import de.petanqueturniermanager.basesheet.konfiguration.KonfigurationSingleton;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.AbstractWindowListener;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.gui.BaseField;
import de.petanqueturniermanager.konfigdialog.properties.element.AddConfigElementsToWindow;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.sidebar.layout.Layout;
import de.petanqueturniermanager.sidebar.layout.VerticalLayout;

/** Dokumentbezogene Konfiguration im Bedienmuster der LO-Optionen: nativer Baum und native Eingabepanels. */
final class KonfigurationsDialog extends AbstractUnoDialog {

    private static final int MIN_BREITE_DIALOGEINHEITEN = 320;
    /** So viele Dialogeinheiten entsprechen bei normaler Systemschrift etwa einer Feldzeile (29 Pixel). */
    private static final int ZEILE_IN_DIALOGEINHEITEN = 14;
    private static final int MAX_ZEILEN = 8;

    private final WorkingSpreadsheet spreadsheet;
    private final Class<? extends KonfigurationsBereich> startBereich;
    private final List<InhaltsSeite> inhalte = new ArrayList<>();
    private final List<Feld> felder = new ArrayList<>();
    private final Map<ConfigProperty<?>, Boolean> bedienbarkeit = new HashMap<>();
    private Masse masse = Masse.mit(1.0);
    private XControl navigation;
    private XTreeControl baum;
    private XControl inhaltsPanel;
    private XControl titel;
    private XControl schliessen;
    private XWindow2 dialogFenster;
    private int minimaleBreite;
    private int minimaleHoehe;
    private int aktiveSeite = -1;
    private boolean geschlossen;
    private boolean layoutVorgemerkt;
    private boolean navigationVorgemerkt;
    private boolean mindestgroesseVorgemerkt;
    private boolean aktualisierungVorgemerkt;

    KonfigurationsDialog(WorkingSpreadsheet spreadsheet, Class<? extends KonfigurationsBereich> startBereich) {
        super(spreadsheet.getxContext());
        this.spreadsheet = spreadsheet;
        this.startBereich = startBereich;
    }

    void zeige() throws com.sun.star.uno.Exception {
        erstelleUndAusfuehren();
    }

    @Override
    protected String getTitel() {
        return new DocumentPropertiesHelper(spreadsheet).getTurnierSystemAusDocument().getBezeichnung()
                + " – " + I18n.get("konfig.dialog.titel");
    }

    @Override
    protected int getBreite() {
        return 480;
    }

    @Override
    protected int getHoehe() {
        return 250;
    }

    @Override
    protected boolean istVeraenderbar() {
        return true;
    }

    @Override
    protected XWindowPeer holeParentPeer() {
        return spreadsheet.getContainerWindowPeer();
    }

    @Override
    protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF, XNameContainer cont,
            XToolkit toolkit, XWindowPeer peer, XPropertySet props, XDialog dialog) throws com.sun.star.uno.Exception {
        XUnitConversion umrechnung = Lo.qi(XUnitConversion.class, peer);
        Rectangle arbeitsflaeche = toolkit.getWorkArea();
        Size logischeArbeitsflaeche = inDialogEinheiten(umrechnung,
                new Size(arbeitsflaeche.Width * 85 / 100, arbeitsflaeche.Height * 85 / 100));
        props.setPropertyValue("Width", Math.min(getBreite(), logischeArbeitsflaeche.Width));
        props.setPropertyValue("Height", Math.min(600, logischeArbeitsflaeche.Height));
        masse = Masse.mit(skalierung(umrechnung));
        dialogFenster = Lo.qi(XWindow2.class, peer);
        Size groesse = dialogFenster.getOutputSize();
        int minBreitePixel = umrechnung == null ? MIN_BREITE_DIALOGEINHEITEN * 2
                : umrechnung.convertSizeToPixel(new Size(MIN_BREITE_DIALOGEINHEITEN, 0), MeasureUnit.APPFONT).Width;
        minimaleBreite = Math.min(groesse.Width, minBreitePixel);

        var param = new GuiFactoryCreateParam(mcf, xContext, toolkit, peer)
                .mitControlContainer(Lo.qi(XControlContainer.class, dialog)).mitSkalierung(masse.faktor());
        var modell = Lo.qi(XMutableTreeDataModel.class,
                mcf.createInstanceWithContext("com.sun.star.awt.tree.MutableTreeDataModel", xContext));
        var wurzel = modell.createNode(I18n.get("konfig.dialog.titel"), false);
        wurzel.setDataValue(-1);
        modell.setRoot(wurzel);
        navigation = GuiFactory.createControl(param, "com.sun.star.awt.tree.TreeControl",
                Map.of("RootDisplayed", Boolean.FALSE, "SelectionType", SelectionType.SINGLE,
                        "ShowsRootHandles", Boolean.TRUE, "Editable", Boolean.FALSE, "Border", (short) 1),
                new Rectangle(0, 0, 210, 300));
        baum = Lo.qi(XTreeControl.class, navigation);
        inhaltsPanel = GuiFactory.createControl(param, "com.sun.star.awt.UnoControlContainer", Map.of(),
                new Rectangle(0, 0, 400, 300));
        var panelParam = containerParam(param, inhaltsPanel);
        titel = GuiFactory.createLabel(panelParam, "", new Rectangle(0, 0, 1, masse.titelHoehe()),
                new HashMap<>(Map.of("FontWeight", FontWeight.BOLD)));

        int zeilen = Math.clamp((groesse.Height - masse.festeHoehe()) / (masse.zeilenHoehe() + masse.abstand()), 2,
                MAX_ZEILEN);
        List<KonfigurationsBereich> einstiege = List.of(new TurnierDialog(spreadsheet), new BahnenDialog(spreadsheet),
                new ZeitplanDialog(spreadsheet), new FarbenDialog(spreadsheet), new KopfFusszeilenDialog(spreadsheet),
                new SpielrundeFooterDialog(spreadsheet), new ExportUploadKonfigDialog(spreadsheet),
                new PtmOnlineKonfigDialog(spreadsheet));
        List<ConfigProperty<?>> properties = KonfigurationSingleton.getKonfigProperties(spreadsheet);
        var plan = KonfigurationsPlan.erstelle(einstiege, properties == null ? List.of() : properties, zeilen);
        XMutableTreeNode startKnoten = null;
        for (var bereich : plan) {
            int ersteSeite = inhalte.size();
            var gruppe = modell.createNode(bereich.titel(), false);
            gruppe.setDataValue(ersteSeite);
            wurzel.appendChild(gruppe);
            for (var seite : bereich.seiten()) {
                XMutableTreeNode knoten = gruppe;
                String seitenTitel = bereich.titel();
                if (bereich.seiten().size() > 1) {
                    knoten = modell.createNode(seite.titel(), false);
                    knoten.setDataValue(inhalte.size());
                    gruppe.appendChild(knoten);
                    seitenTitel += " / " + seite.titel();
                }
                if (startKnoten == null
                        || (bereich.dialogTyp() == startBereich && inhalte.size() == ersteSeite)) {
                    startKnoten = knoten;
                }
                fuegeSeiteEin(panelParam, seite, seitenTitel);
            }
        }
        // Erst das fertig befüllte Modell anhängen: Beim nachträglichen Einfügen von Knoten legt LO die Wurzel
        // trotz RootDisplayed=false als sichtbaren Eintrag an (TreeControlPeer::updateTree).
        Lo.qi(XPropertySet.class, navigation.getModel()).setPropertyValue("DataModel", modell);
        schliessen = GuiFactory.createButton(param, I18n.get("konfig.dialog.schliessen"), null,
                new Rectangle(0, 0, masse.knopfBreite(), masse.knopfHoehe()),
                Map.of("PushButtonType", (short) PushButtonType.CANCEL.getValue()));
        aktualisiereBedienbarkeit();
        int hoehe = inDialogEinheiten(umrechnung, new Size(0, benoetigteHoehe())).Height + 4;
        props.setPropertyValue("Height", Math.min(hoehe, logischeArbeitsflaeche.Height));
        minimaleHoehe = dialogFenster.getOutputSize().Height;
        anordnen(dialogFenster.getOutputSize());
        if (startKnoten != null) {
            baum.makeNodeVisible(startKnoten);
            baum.select(startKnoten);
            zeigeSeite(((Number) startKnoten.getDataValue()).intValue());
        }
        baum.addSelectionChangeListener(new XSelectionChangeListener() {
            @Override
            public void selectionChanged(EventObject event) {
                navigationVormerken();
            }

            @Override
            public void disposing(EventObject event) {
                // Der native Baum verwaltet den Listener.
            }
        });
        Lo.qi(XWindow.class, dialog).addWindowListener(new AbstractWindowListener() {
            @Override
            public void windowResized(WindowEvent event) {
                layoutVormerken();
            }

            @Override
            public void windowShown(EventObject event) {
                layoutVormerken();
            }

            @Override
            public void disposing(EventObject event) {
                geschlossen = true;
                felder.clear();
                inhalte.clear();
                bedienbarkeit.clear();
            }
        });
    }

    private static GuiFactoryCreateParam containerParam(GuiFactoryCreateParam param, XControl container) {
        return new GuiFactoryCreateParam(param.getxMCF(), param.getContext(), param.getToolkit(), container.getPeer())
                .mitControlContainer(Lo.qi(XControlContainer.class, container)).mitSkalierung(param.getSkalierung());
    }

    private void fuegeSeiteEin(GuiFactoryCreateParam param, KonfigurationsPlan.Seite plan, String seitenTitel) {
        XControl seite = GuiFactory.createControl(param, "com.sun.star.awt.UnoControlContainer", Map.of(),
                new Rectangle(0, 0, 400, 300));
        Lo.qi(XWindow.class, seite).setVisible(false);
        GuiFactoryCreateParam seitenParam = containerParam(param, seite);
        Layout layout = new VerticalLayout(0, masse.abstand());
        var elemente = new AddConfigElementsToWindow(seitenParam, spreadsheet, layout);
        for (var property : plan.properties()) {
            int vorher = seitenParam.getControlContainer().getControls().length;
            elemente.addPropToPanel(property);
            XControl[] controls = seitenParam.getControlContainer().getControls();
            Feld feld = new Feld(property, List.of(Arrays.copyOfRange(controls, vorher, controls.length)));
            felder.add(feld);
            for (XControl control : feld.controls()) {
                XCheckBox checkBox = Lo.qi(XCheckBox.class, control);
                XListBox auswahl = Lo.qi(XListBox.class, control);
                XTextComponent text = Lo.qi(XTextComponent.class, control);
                if (checkBox != null) {
                    checkBox.addItemListener(aktualisierung);
                }
                if (auswahl != null) {
                    auswahl.addItemListener(aktualisierung);
                }
                if (text != null) {
                    text.addTextListener(aktualisierung);
                }
            }
        }
        inhalte.add(new InhaltsSeite(seite, layout, seitenTitel));
    }

    private int benoetigteHoehe() {
        return inhalte.stream().mapToInt(s -> s.layout().getHeight()).max().orElse(0) + masse.festeHoehe();
    }

    /**
     * Wie groß eine Feldzeile auf diesem System tatsächlich ist, relativ zu den 29 Pixeln bei normaler Schrift. Nie
     * kleiner als 1,0: Auf üblichen Systemen bleibt das Aussehen gleich, bei großer Systemschrift oder HiDPI wächst
     * der Dialog mit, statt Texte abzuschneiden.
     */
    private static double skalierung(XUnitConversion umrechnung) {
        if (umrechnung == null) {
            return 1.0;
        }
        int zeileInPixel = umrechnung.convertSizeToPixel(new Size(0, ZEILE_IN_DIALOGEINHEITEN), MeasureUnit.APPFONT).Height;
        return Math.max(1.0, zeileInPixel / (double) BaseField.STANDARD_ZEILENHOEHE);
    }

    private void anordnen(Size groesse) {
        if (geschlossen || navigation == null) {
            return;
        }
        int rand = masse.rand();
        int baumBreite = Math.clamp(groesse.Width / 4, masse.baumMinBreite(), masse.baumMaxBreite());
        int hoehe = Math.max(1, groesse.Height - rand * 2 - masse.fussHoehe());
        int panelBreite = Math.max(1, groesse.Width - baumBreite - rand * 3);
        positioniere(navigation, new Rectangle(rand, rand, baumBreite, hoehe));
        positioniere(inhaltsPanel, new Rectangle(baumBreite + rand * 2, rand, panelBreite, hoehe));
        positioniere(titel, new Rectangle(rand, rand, Math.max(1, panelBreite - rand * 2), masse.titelHoehe()));
        Rectangle seitenRechteck = new Rectangle(rand, rand * 2 + masse.titelHoehe(),
                Math.max(1, panelBreite - rand * 2), Math.max(1, hoehe - rand * 3 - masse.titelHoehe()));
        for (var inhalt : inhalte) {
            positioniere(inhalt.seite(), seitenRechteck);
            inhalt.layout().layout(new Rectangle(0, 0, seitenRechteck.Width, seitenRechteck.Height));
        }
        if (schliessen != null) {
            positioniere(schliessen, new Rectangle(groesse.Width - rand - masse.knopfBreite(),
                    groesse.Height - rand - masse.knopfHoehe(), masse.knopfBreite(), masse.knopfHoehe()));
        }
    }

    private static void positioniere(XControl control, Rectangle rechteck) {
        GuiFactory.setWindowPosSize(Lo.qi(XWindow.class, control), rechteck);
    }

    private void navigationVormerken() {
        if (!geschlossen && !navigationVorgemerkt) {
            navigationVorgemerkt = true;
            LoMainThread.post(xContext, this::zeigeAuswahl);
        }
    }

    private void zeigeAuswahl() {
        navigationVorgemerkt = false;
        if (!geschlossen) {
            var knoten = Lo.qi(XMutableTreeNode.class, baum.getSelection());
            if (knoten != null && knoten.getDataValue() instanceof Number index) {
                zeigeSeite(index.intValue());
            }
        }
    }

    private void zeigeSeite(int index) {
        if (index < 0 || index >= inhalte.size() || index == aktiveSeite) {
            return;
        }
        if (aktiveSeite >= 0) {
            Lo.qi(XWindow.class, inhalte.get(aktiveSeite).seite()).setVisible(false);
        }
        aktiveSeite = index;
        var inhalt = inhalte.get(index);
        Lo.qi(XFixedText.class, titel).setText(inhalt.titel());
        Lo.qi(XWindow.class, inhalt.seite()).setVisible(true);
    }

    private void layoutVormerken() {
        if (!geschlossen && !layoutVorgemerkt) {
            layoutVorgemerkt = true;
            LoMainThread.post(xContext, this::nachGroessenwechselAnordnen);
        }
    }

    private void nachGroessenwechselAnordnen() {
        layoutVorgemerkt = false;
        if (!geschlossen) {
            anordnen(dialogFenster.getOutputSize());
            sichereMindestgroesse();
        }
    }

    private void sichereMindestgroesse() {
        if (geschlossen || mindestgroesseVorgemerkt) {
            return;
        }
        Size groesse = dialogFenster.getOutputSize();
        if (groesse.Width < minimaleBreite || groesse.Height < minimaleHoehe) {
            mindestgroesseVorgemerkt = true;
            LoMainThread.post(xContext, this::mindestgroesseAnwenden);
        }
    }

    private void mindestgroesseAnwenden() {
        try {
            if (!geschlossen) {
                Size groesse = dialogFenster.getOutputSize();
                Size minimum = new Size(Math.max(groesse.Width, minimaleBreite), Math.max(groesse.Height, minimaleHoehe));
                if (minimum.Width != groesse.Width || minimum.Height != groesse.Height) {
                    dialogFenster.setOutputSize(minimum);
                    anordnen(dialogFenster.getOutputSize());
                }
            }
        } finally {
            mindestgroesseVorgemerkt = false;
        }
    }

    private static Size inDialogEinheiten(XUnitConversion umrechnung, Size pixel) {
        if (umrechnung == null) {
            return new Size((int) Math.ceil(pixel.Width / 2.0), (int) Math.ceil(pixel.Height / 1.5));
        }
        return umrechnung.convertSizeToLogic(pixel, MeasureUnit.APPFONT);
    }

    private void aktualisiereBedienbarkeit() {
        aktualisierungVorgemerkt = false;
        if (geschlossen) {
            return;
        }
        for (Feld feld : felder) {
            boolean aktiv = feld.property().istAktiv(spreadsheet);
            if (!Boolean.valueOf(aktiv).equals(bedienbarkeit.put(feld.property(), aktiv))) {
                for (XControl control : feld.controls()) {
                    Lo.qi(XWindow.class, control).setEnable(aktiv);
                }
            }
        }
    }

    private final Aktualisierung aktualisierung = new Aktualisierung();

    private final class Aktualisierung implements XItemListener, XTextListener {
        @Override
        public void itemStateChanged(ItemEvent event) {
            vormerken();
        }

        @Override
        public void textChanged(TextEvent event) {
            vormerken();
        }

        private void vormerken() {
            if (!geschlossen && !aktualisierungVorgemerkt) {
                aktualisierungVorgemerkt = true;
                LoMainThread.post(xContext, KonfigurationsDialog.this::aktualisiereBedienbarkeit);
            }
        }

        @Override
        public void disposing(EventObject event) {
            // Lebensdauer gehört dem Dialog.
        }
    }

    private record Feld(ConfigProperty<?> property, List<XControl> controls) {
    }

    private record InhaltsSeite(XControl seite, Layout layout, String titel) {
    }

    /** Pixelmaße des Dialogs, mit dem Faktor aus {@link #skalierung(XUnitConversion)} umgerechnet. */
    record Masse(double faktor, int rand, int abstand, int titelHoehe, int fussHoehe, int zeilenHoehe, int knopfBreite,
            int knopfHoehe, int baumMinBreite, int baumMaxBreite) {

        static Masse mit(double faktor) {
            return new Masse(faktor, px(8, faktor), px(3, faktor), px(29, faktor), px(37, faktor),
                    px(BaseField.STANDARD_ZEILENHOEHE, faktor), px(110, faktor), px(29, faktor), px(180, faktor),
                    px(260, faktor));
        }

        private static int px(int standardPixel, double faktor) {
            return (int) Math.round(standardPixel * faktor);
        }

        /** Höhe ohne Feldzeilen: Ränder, Seitentitel und Fußzeile mit der Schaltfläche. */
        int festeHoehe() {
            return rand * 5 + titelHoehe + fussHoehe;
        }
    }
}
