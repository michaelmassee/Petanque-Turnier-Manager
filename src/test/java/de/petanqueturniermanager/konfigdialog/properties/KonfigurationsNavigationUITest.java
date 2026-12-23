package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.Size;
import com.sun.star.awt.Key;
import com.sun.star.awt.KeyEvent;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XNumericField;
import com.sun.star.awt.XScrollBar;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XToolkitExperimental;
import com.sun.star.awt.XToolkitRobot;
import com.sun.star.awt.XWindow2;
import com.sun.star.awt.XWindow;
import com.sun.star.awt.tree.XTreeControl;
import com.sun.star.awt.tree.XTreeNode;
import com.sun.star.awt.tree.XMutableTreeNode;
import com.sun.star.awt.tree.XTreeDataModel;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.bridge.XUnoUrlResolver;
import com.sun.star.comp.helper.Bootstrap;
import com.sun.star.frame.XComponentLoader;
import com.sun.star.frame.XDesktop;
import com.sun.star.frame.XModel;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.KonfigurationSingleton;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;

/**
 * Echte native Controls, eigenes LO-Profil und eigener Port; berührt keine offenen Nutzer-Dokumente.
 * <p>
 * Bewusst nicht über {@code BaseCalcUITest}: Der nutzt das Nutzerprofil mit installierter Extension. Dieser Test
 * startet LibreOffice mit einem temporären Profil und nimmt die Dialogklassen direkt aus dem Test-Classpath, braucht
 * also weder {@code reinstallExtension} noch berührt er das Nutzerprofil.
 */
class KonfigurationsNavigationUITest {

    @TempDir
    static Path profil;
    private static Process office;
    private static XComponentContext context;
    private static XDesktop desktop;
    private WorkingSpreadsheet spreadsheet;

    @BeforeAll
    static void starteOffice() throws Exception {
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        office = new ProcessBuilder("soffice", "--headless", "--norestore", "--nofirststartwizard",
                "-env:UserInstallation=" + profil.toUri(), "--accept=socket,host=localhost,port=" + port + ";urp;")
                .redirectErrorStream(true).redirectOutput(profil.resolve("office.log").toFile()).start();
        var lokal = Bootstrap.createInitialComponentContext(null);
        var resolver = Lo.qi(XUnoUrlResolver.class, lokal.getServiceManager()
                .createInstanceWithContext("com.sun.star.bridge.UnoUrlResolver", lokal));
        long ende = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (context == null) {
            try {
                context = Lo.qi(XComponentContext.class,
                        resolver.resolve("uno:socket,host=localhost,port=" + port + ";urp;StarOffice.ComponentContext"));
            } catch (com.sun.star.uno.Exception e) {
                if (!office.isAlive() || System.nanoTime() >= ende) {
                    throw new IllegalStateException("Isoliertes LibreOffice konnte nicht gestartet werden", e);
                }
                Thread.sleep(100);
            }
        }
        desktop = Lo.qi(XDesktop.class, context.getServiceManager()
                .createInstanceWithContext("com.sun.star.frame.Desktop", context));
    }

    @AfterAll
    static void beendeOffice() throws Exception {
        try {
            if (desktop != null) {
                desktop.terminate();
            }
        } finally {
            if (desktop == null && office != null) {
                office.descendants().forEach(ProcessHandle::destroy);
                office.destroy();
            }
            if (office != null && !office.waitFor(5, TimeUnit.SECONDS)) {
                office.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    @BeforeEach
    void neuesDokument() throws Exception {
        I18n.initFuerTest(Locale.GERMAN);
        spreadsheet = neuesSpreadsheet();
    }

    private static WorkingSpreadsheet neuesSpreadsheet() throws Exception {
        var hidden = new PropertyValue();
        hidden.Name = "Hidden";
        hidden.Value = Boolean.TRUE;
        var dokument = Lo.qi(XComponentLoader.class, desktop).loadComponentFromURL("private:factory/scalc", "_blank", 0,
                new PropertyValue[] { hidden });
        return new WorkingSpreadsheet(context, Lo.qi(XSpreadsheetDocument.class, dokument));
    }

    @AfterEach
    void schliesseDokument() {
        Lo.qi(XComponent.class, spreadsheet.getWorkingSpreadsheetDocument()).dispose();
        I18n.initFuerTest(Locale.GERMAN);
    }

    @ParameterizedTest
    @EnumSource(value = TurnierSystem.class, names = "KEIN", mode = EnumSource.Mode.EXCLUDE)
    void alleSystemeZeigenAlleFelderOhneAbschneidenOderScrollbars(TurnierSystem system) throws Exception {
        pruefeAufbau(system);
    }

    @ParameterizedTest
    @ValueSource(strings = { "de", "en", "fr", "es", "nl" })
    void alleSprachenPassenInDieNativenPanels(String sprache) throws Exception {
        I18n.initFuerTest(Locale.forLanguageTag(sprache));
        pruefeAufbau(TurnierSystem.SUPERMELEE);
    }

    @ParameterizedTest
    @EnumSource(value = TurnierSystem.class, names = "KEIN", mode = EnumSource.Mode.EXCLUDE)
    void dialogIstVergroesserbarUndHaeltBeimVerkleinernAlleFelderErreichbar(TurnierSystem system) throws Exception {
        setzeSystem(spreadsheet, system);
        var dialog = new KonfigurationsDialog(spreadsheet, TurnierDialog.class).baueDialog();
        try {
            var props = Lo.qi(XPropertySet.class, dialog.control().getModel());
            assertThat(props.getPropertyValue("Sizeable")).isEqualTo(Boolean.TRUE);
            assertThat(Lo.qi(XControlContainer.class, dialog.control()).getControls())
                    .as("Nur Suchleiste (3), Baum, Konfigurationspanel und Schließen-Button, kein Speicherhinweis")
                    .hasSize(6);
            Lo.qi(XWindow.class, dialog.control()).setVisible(true);
            var fenster = Lo.qi(XWindow2.class, dialog.control().getPeer());
            Size anfang = fenster.getOutputSize();
            for (Size ziel : List.of(new Size(anfang.Width + 120, anfang.Height + 90),
                    new Size(anfang.Width - 120, anfang.Height - 40), new Size(200, 120), anfang)) {
                fenster.setOutputSize(ziel);
                for (int schritt = 0; schritt < 5; schritt++) {
                    toolkit().processEventsToIdle();
                    Thread.sleep(20);
                }
                Size erreicht = fenster.getOutputSize();
                assertThat(erreicht.Width).isGreaterThanOrEqualTo(ziel.Width);
                assertThat(erreicht.Height).isGreaterThanOrEqualTo(ziel.Height);
                if (ziel.Width > anfang.Width) {
                    assertThat(erreicht.Width).isEqualTo(ziel.Width);
                    assertThat(erreicht.Height).isEqualTo(ziel.Height);
                }
                try {
                    pruefeNavigation(dialog.control());
                } catch (AssertionError e) {
                    throw new AssertionError("System " + system + ", Ziel " + ziel.Width + "x" + ziel.Height
                            + ", tatsächliche Größe " + erreicht.Width + "x" + erreicht.Height, e);
                }
            }
        } finally {
            dialog.dialog().dispose();
        }
    }

    private void pruefeAufbau(TurnierSystem system) throws Exception {
        setzeSystem(spreadsheet, system);
        var dialog = new KonfigurationsDialog(spreadsheet, FarbenDialog.class).baueDialog();
        try {
            List<XControl> controls = alleControls(dialog.control());
            List<ConfigProperty<?>> properties = KonfigurationSingleton.getKonfigProperties(spreadsheet);
            List<String> hilfetexte = new ArrayList<>();
            for (XControl control : controls) {
                assertThat(Lo.qi(XScrollBar.class, control)).isNull();
                var props = Lo.qi(XPropertySet.class, control.getModel());
                if (props.getPropertySetInfo().hasPropertyByName("HelpText")) {
                    hilfetexte.add((String) props.getPropertyValue("HelpText"));
                }
            }
            for (var property : properties) {
                if (!property.isIntern()) {
                    assertThat(hilfetexte).as("Feld %s im System %s muss erreichbar sein", property.getKey(), system)
                            .contains(property.getHelpText());
                }
            }
            pruefeRechtecke(dialog.control());
            XControl navigation = direktesKind(dialog.control(), XTreeControl.class);
            var baum = Lo.qi(XTreeControl.class, navigation);
            assertThat(Lo.qi(XWindow.class, navigation).getPosSize().X).as("Native Baumnavigation links")
                    .isLessThan(Lo.qi(XWindow.class, direktesKind(dialog.control(), XControlContainer.class))
                            .getPosSize().X);
            var model = baumModell(navigation);
            assertThatThrownBy(() -> baum.isNodeVisible(model.getRoot()))
                    .as("Die Wurzel darf keinen eigenen Eintrag im Baum haben")
                    .isInstanceOf(IllegalArgumentException.class);
            XTreeNode ausgewaehlt = Lo.qi(XTreeNode.class, baum.getSelection());
            while (!UnoRuntime.areSame(ausgewaehlt.getParent(), model.getRoot())) {
                ausgewaehlt = ausgewaehlt.getParent();
            }
            assertThat(ausgewaehlt.getDisplayValue()).as("Menü-Einstieg öffnet den gewählten Bereich")
                    .isEqualTo(new FarbenDialog(spreadsheet).getTitle());
            Lo.qi(XWindow.class, dialog.control()).setVisible(true);
            toolkit().processEventsToIdle();
            pruefeNavigation(dialog.control());
        } finally {
            dialog.dialog().dispose();
        }
    }

    @Test
    void nativeTastaturWechseltDenBereichUndEscapeSchliesstDenDialog() throws Exception {
        setzeSystem(spreadsheet, TurnierSystem.SCHWEIZER);
        var dialog = new KonfigurationsDialog(spreadsheet, TurnierDialog.class).baueDialog();
        try (var executor = Executors.newSingleThreadExecutor()) {
            var ergebnis = executor.submit(() -> dialog.xDialog().execute());
            try {
                long ende = System.nanoTime() + Duration.ofSeconds(5).toNanos();
                while (!Lo.qi(XWindow2.class, dialog.control().getPeer()).isVisible() && System.nanoTime() < ende) {
                    Thread.sleep(20);
                }
                XControl navigation = direktesKind(dialog.control(), XTreeControl.class);
                var baum = Lo.qi(XTreeControl.class, navigation);
                sendeTaste(navigation, Key.HOME);
                XTreeNode vorher = Lo.qi(XTreeNode.class, baum.getSelection());
                sendeTaste(navigation, Key.DOWN);
                assertThat(UnoRuntime.areSame(vorher, Lo.qi(XTreeNode.class, baum.getSelection()))).isFalse();
                sendeTaste(navigation, Key.UP);
                assertThat(UnoRuntime.areSame(vorher, Lo.qi(XTreeNode.class, baum.getSelection()))).isTrue();
                sendeTaste(dialog.control(), Key.ESCAPE);
                assertThat(ergebnis.get(5, TimeUnit.SECONDS)).isZero();
            } finally {
                dialog.xDialog().endExecute();
            }
        } finally {
            dialog.dialog().dispose();
        }
    }

    @Test
    void sucheFiltertDenBaumMarkiertTrefferUndLaesstSichLeeren() throws Exception {
        setzeSystem(spreadsheet, TurnierSystem.SUPERMELEE);
        var property = KonfigurationSingleton.getKonfigProperties(spreadsheet).stream()
                .filter(p -> BasePropertiesSpalte.KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE.equals(p.getKey())).findFirst()
                .orElseThrow();
        var aufbau = new KonfigurationsDialog(spreadsheet, FarbenDialog.class).baueDialog();
        try {
            XControl dialog = aufbau.control();
            Lo.qi(XWindow.class, dialog).setVisible(true);
            toolkit().processEventsToIdle();
            XControl suchFeld = direktesKind(dialog, XTextComponent.class);
            assertThat(Lo.qi(XWindow2.class, suchFeld.getPeer()).hasFocus()).as("Cursor steht im Suchfeld").isTrue();
            int alleSeiten = seitenImBaum(dialog).size();
            int startSeite = sichtbareSeite(dialog);

            suche(dialog, property.getLabelText());
            assertThat(seitenImBaum(dialog)).hasSizeLessThan(alleSeiten).contains(sichtbareSeite(dialog));
            assertThat(markierteHilfetexte(dialog)).contains(property.getHelpText());
            assertThat(Lo.qi(XWindow2.class, suchFeld.getPeer()).hasFocus()).as("Cursor bleibt im Suchfeld").isTrue();
            int trefferSeite = sichtbareSeite(dialog);
            assertThat(trefferSeite).isNotEqualTo(startSeite);
            pruefeNavigation(dialog);

            suche(dialog, "gibtesganzsichernicht");
            assertThat(seitenImBaum(dialog)).isEmpty();
            assertThat(sichtbareSeite(dialog)).isEqualTo(-1);
            assertThat(markierteHilfetexte(dialog)).isEmpty();
            assertThat(alleControls(dialog)).filteredOn(c -> Lo.qi(XFixedText.class, c) != null)
                    .extracting(c -> Lo.qi(XFixedText.class, c).getText())
                    .contains(I18n.get("konfig.suche.keine.treffer"));

            suche(dialog, "");
            assertThat(seitenImBaum(dialog)).hasSize(alleSeiten);
            assertThat(sichtbareSeite(dialog)).isNotEqualTo(-1);
            assertThat(markierteHilfetexte(dialog)).isEmpty();
            pruefeNavigation(dialog);
        } finally {
            aufbau.dialog().dispose();
        }
    }

    @Test
    void leerenKnopfSetztDieSucheZurueckUndBehaeltDieSeite() throws Exception {
        setzeSystem(spreadsheet, TurnierSystem.SUPERMELEE);
        var aufbau = new KonfigurationsDialog(spreadsheet, TurnierDialog.class).baueDialog();
        try {
            XControl dialog = aufbau.control();
            Lo.qi(XWindow.class, dialog).setVisible(true);
            toolkit().processEventsToIdle();
            int alleSeiten = seitenImBaum(dialog).size();
            suche(dialog, new FarbenDialog(spreadsheet).getTitle());
            int gefundeneSeite = sichtbareSeite(dialog);
            assertThat(seitenImBaum(dialog)).hasSizeLessThan(alleSeiten);

            XControl leeren = direktesKind(dialog, XButton.class);
            assertThat(hilfetext(leeren)).isEqualTo(I18n.get("konfig.suche.leeren"));
            sendeTaste(leeren, Key.SPACE);
            toolkit().processEventsToIdle();

            XControl suchFeld = direktesKind(dialog, XTextComponent.class);
            assertThat(Lo.qi(XTextComponent.class, suchFeld).getText()).isEmpty();
            assertThat(Lo.qi(XWindow2.class, suchFeld.getPeer()).hasFocus()).isTrue();
            assertThat(seitenImBaum(dialog)).hasSize(alleSeiten);
            assertThat(sichtbareSeite(dialog)).isEqualTo(gefundeneSeite);
        } finally {
            aufbau.dialog().dispose();
        }
    }

    @Test
    void sucheWirktNurImEigenenDialogBeiZweiOffenenDokumenten() throws Exception {
        WorkingSpreadsheet anderes = neuesSpreadsheet();
        try {
            setzeSystem(spreadsheet, TurnierSystem.SUPERMELEE);
            setzeSystem(anderes, TurnierSystem.LIGA);
            var aufbau = new KonfigurationsDialog(spreadsheet, TurnierDialog.class).baueDialog();
            var andererAufbau = new KonfigurationsDialog(anderes, TurnierDialog.class).baueDialog();
            try {
                Lo.qi(XWindow.class, aufbau.control()).setVisible(true);
                Lo.qi(XWindow.class, andererAufbau.control()).setVisible(true);
                Lo.qi(XModel.class, anderes.getWorkingSpreadsheetDocument()).getCurrentController().getFrame()
                        .activate();
                toolkit().processEventsToIdle();
                List<Integer> andereSeiten = seitenImBaum(andererAufbau.control());
                int alleSeiten = seitenImBaum(aufbau.control()).size();

                suche(aufbau.control(), new FarbenDialog(spreadsheet).getTitle());

                assertThat(seitenImBaum(aufbau.control())).isNotEmpty().hasSizeLessThan(alleSeiten);
                assertThat(seitenImBaum(andererAufbau.control())).isEqualTo(andereSeiten);
                assertThat(markierteHilfetexte(andererAufbau.control())).isEmpty();
            } finally {
                andererAufbau.dialog().dispose();
                aufbau.dialog().dispose();
            }
        } finally {
            Lo.qi(XComponent.class, anderes.getWorkingSpreadsheetDocument()).dispose();
        }
    }

    private static void suche(XControl dialog, String suchtext) throws Exception {
        Lo.qi(XTextComponent.class, direktesKind(dialog, XTextComponent.class)).setText(suchtext);
        toolkit().processEventsToIdle();
    }

    /** Erstes Control dieser Art direkt im Dialog, in Tabulator-Reihenfolge. */
    private static XControl direktesKind(XControl dialog, Class<?> art) {
        return Stream.of(Lo.qi(XControlContainer.class, dialog).getControls())
                .filter(control -> Lo.qi(art, control) != null).findFirst().orElseThrow();
    }

    private static XTreeDataModel baumModell(XControl navigation) throws Exception {
        return Lo.qi(XTreeDataModel.class,
                Lo.qi(XPropertySet.class, navigation.getModel()).getPropertyValue("DataModel"));
    }

    private static List<XControl> seitenPanels(XControl dialog) {
        XControl panel = direktesKind(dialog, XControlContainer.class);
        return Stream.of(Lo.qi(XControlContainer.class, panel).getControls())
                .filter(control -> Lo.qi(XControlContainer.class, control) != null).toList();
    }

    private static int sichtbareSeite(XControl dialog) {
        List<XControl> panels = seitenPanels(dialog);
        return IntStream.range(0, panels.size())
                .filter(index -> Lo.qi(XWindow2.class, panels.get(index).getPeer()).isVisible()).findFirst().orElse(-1);
    }

    private static List<Integer> seitenImBaum(XControl dialog) throws Exception {
        XTreeNode wurzel = baumModell(direktesKind(dialog, XTreeControl.class)).getRoot();
        List<Integer> seiten = new ArrayList<>();
        for (int index = 0; index < wurzel.getChildCount(); index++) {
            XTreeNode gruppe = wurzel.getChildAt(index);
            for (int kind = 0; kind < gruppe.getChildCount(); kind++) {
                seiten.add(seitenNummer(gruppe.getChildAt(kind)));
            }
            if (gruppe.getChildCount() == 0) {
                seiten.add(seitenNummer(gruppe));
            }
        }
        return seiten;
    }

    private static int seitenNummer(XTreeNode knoten) {
        return ((Number) Lo.qi(XMutableTreeNode.class, knoten).getDataValue()).intValue();
    }

    /**
     * Markierte Beschriftungen erkennt man an der festen Schriftfarbe. Farbfelder setzen nur den Hintergrund;
     * Schaltflächen sind ausgenommen, weil „Bearbeiten“ immer eine eigene Schriftfarbe hat.
     */
    private static List<String> markierteHilfetexte(XControl dialog) throws Exception {
        List<String> markiert = new ArrayList<>();
        for (XControl control : alleControls(dialog)) {
            var props = Lo.qi(XPropertySet.class, control.getModel());
            if (Lo.qi(XButton.class, control) == null && props.getPropertySetInfo().hasPropertyByName("TextColor")
                    && props.getPropertyValue("TextColor") instanceof Integer) {
                markiert.add(hilfetext(control));
            }
        }
        return markiert;
    }

    private static void sendeTaste(XControl control, short code) throws Exception {
        Lo.qi(XWindow.class, control.getPeer()).setFocus();
        toolkit().processEventsToIdle();
        var event = new KeyEvent();
        event.Source = control.getPeer();
        event.KeyCode = code;
        var robot = Lo.qi(XToolkitRobot.class, toolkit());
        robot.keyPress(event);
        robot.keyRelease(event);
        toolkit().processEventsToIdle();
    }

    private static XToolkitExperimental toolkit() throws Exception {
        return Lo.qi(XToolkitExperimental.class, context.getServiceManager()
                .createInstanceWithContext("com.sun.star.awt.Toolkit", context));
    }

    private static void pruefeNavigation(XControl dialog) throws Exception {
        XControl navigation = direktesKind(dialog, XTreeControl.class);
        var baum = Lo.qi(XTreeControl.class, navigation);
        var model = baumModell(navigation);
        List<XControl> panels = seitenPanels(dialog);
        List<XTreeNode> knoten = new ArrayList<>();
        for (int index = 0; index < model.getRoot().getChildCount(); index++) {
            XTreeNode gruppe = model.getRoot().getChildAt(index);
            knoten.add(gruppe);
            for (int kind = 0; kind < gruppe.getChildCount(); kind++) {
                knoten.add(gruppe.getChildAt(kind));
            }
        }
        for (XTreeNode knotenEintrag : knoten) {
            baum.makeNodeVisible(knotenEintrag);
            baum.select(knotenEintrag);
            toolkit().processEventsToIdle();
            int aktiv = ((Number) Lo.qi(XMutableTreeNode.class, knotenEintrag).getDataValue()).intValue();
            for (int index = 0; index < panels.size(); index++) {
                assertThat(Lo.qi(XWindow2.class, panels.get(index).getPeer()).isVisible())
                        .as("Genau das ausgewählte Konfigurationspanel muss sichtbar sein").isEqualTo(index == aktiv);
            }
        }
        // Die Geometrie aller Panels prüfen, einschließlich der gerade unsichtbaren Seiten.
        pruefeRechtecke(dialog);
    }

    @Test
    void bearbeitenSchreibtNurInDasZugehoerigeDokumentAuchBeiFremdemFokus() throws Exception {
        WorkingSpreadsheet anderes = neuesSpreadsheet();
        try {
            setzeSystem(spreadsheet, TurnierSystem.SUPERMELEE);
            setzeSystem(anderes, TurnierSystem.SUPERMELEE);
            String key = BasePropertiesSpalte.KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE;
            var properties = new DocumentPropertiesHelper(spreadsheet);
            var andereProperties = new DocumentPropertiesHelper(anderes);
            properties.setStringPropertyOhneEvent(key, "21");
            andereProperties.setStringPropertyOhneEvent(key, "84");
            var dialog = new KonfigurationsDialog(spreadsheet, TurnierDialog.class).baueDialog();
            try {
                var property = KonfigurationSingleton.getKonfigProperties(spreadsheet).stream()
                        .filter(p -> key.equals(p.getKey())).findFirst().orElseThrow();
                XControl feld = alleControls(dialog.control()).stream().filter(c -> Lo.qi(XNumericField.class, c) != null)
                        .filter(c -> property.getHelpText().equals(hilfetext(c))).findFirst().orElseThrow();
                assertThat(Lo.qi(XNumericField.class, feld).getValue()).isEqualTo(21);
                Lo.qi(XModel.class, anderes.getWorkingSpreadsheetDocument()).getCurrentController().getFrame().activate();
                Lo.qi(XNumericField.class, feld).setValue(42);
                Lo.qi(XTextComponent.class, feld).setText("42");
                var toolkit = Lo.qi(XToolkitExperimental.class, context.getServiceManager()
                        .createInstanceWithContext("com.sun.star.awt.Toolkit", context));
                toolkit.processEventsToIdle();
                assertThat(properties.getIntProperty(key, -1)).isEqualTo(42);
                assertThat(andereProperties.getIntProperty(key, -1)).isEqualTo(84);
            } finally {
                dialog.dialog().dispose();
            }
        } finally {
            Lo.qi(XComponent.class, anderes.getWorkingSpreadsheetDocument()).dispose();
        }
    }

    private static String hilfetext(XControl control) {
        try {
            return (String) Lo.qi(XPropertySet.class, control.getModel()).getPropertyValue("HelpText");
        } catch (com.sun.star.uno.Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setzeSystem(WorkingSpreadsheet ws, TurnierSystem system) {
        new DocumentPropertiesHelper(ws).setStringPropertyOhneEvent(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
                Integer.toString(system.getId()));
    }

    private static List<XControl> alleControls(XControl control) {
        List<XControl> controls = new ArrayList<>();
        XControlContainer container = Lo.qi(XControlContainer.class, control);
        if (container != null) {
            for (var kind : container.getControls()) {
                controls.add(kind);
                controls.addAll(alleControls(kind));
            }
        }
        return controls;
    }

    private static void pruefeRechtecke(XControl control) {
        XControlContainer container = Lo.qi(XControlContainer.class, control);
        if (container == null) {
            return;
        }
        Rectangle rahmen = Lo.qi(XWindow.class, control).getPosSize();
        XControl[] kinder = container.getControls();
        for (int index = 0; index < kinder.length; index++) {
            Rectangle rechteck = Lo.qi(XWindow.class, kinder[index]).getPosSize();
            assertThat(rechteck.X).isGreaterThanOrEqualTo(0);
            assertThat(rechteck.Y).isGreaterThanOrEqualTo(0);
            assertThat(rechteck.X + rechteck.Width).as("Control rechts abgeschnitten: %s", hilfetext(kinder[index]))
                    .isLessThanOrEqualTo(rahmen.Width);
            assertThat(rechteck.Y + rechteck.Height).as("Control unten abgeschnitten: %s", hilfetext(kinder[index]))
                    .isLessThanOrEqualTo(rahmen.Height);
            if (Lo.qi(XWindow2.class, kinder[index].getPeer()).isVisible()) {
                var flaeche = new java.awt.Rectangle(rechteck.X, rechteck.Y, rechteck.Width, rechteck.Height);
                for (int anderes = index + 1; anderes < kinder.length; anderes++) {
                    if (!Lo.qi(XWindow2.class, kinder[anderes].getPeer()).isVisible()) {
                        continue;
                    }
                    Rectangle b = Lo.qi(XWindow.class, kinder[anderes]).getPosSize();
                    assertThat(flaeche.intersects(new java.awt.Rectangle(b.X, b.Y, b.Width, b.Height)))
                            .as("Zwei Controls überlappen sich").isFalse();
                }
            }
            pruefeRechtecke(kinder[index]);
        }
    }
}
