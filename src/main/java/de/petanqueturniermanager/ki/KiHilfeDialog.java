/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.FontWeight;
import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.Selection;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindow;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.OptionsSeiteOeffner;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;

/**
 * Dialog „KI-Hilfe“: Fragen zu PTM stellen, Antworten mit Verlauf lesen.
 * <p>
 * Die Anfrage läuft in einem eigenen Thread; der Dialog bleibt bedienbar und zeigt „Denke nach…“.
 * „Abbrechen“ unterbricht den Thread und damit die HTTP-Anfrage. Ergebnisse kommen per
 * {@link LoMainThread#post} auf den Main-Thread zurück, bevor Controls angefasst werden.
 */
public final class KiHilfeDialog extends AbstractUnoDialog {

    private static final Logger logger = LogManager.getLogger(KiHilfeDialog.class);

    private static final String CTL_VERLAUF = "KiVerlauf";
    private static final String CTL_VERLAUF_LABEL = "KiVerlaufLabel";
    private static final String CTL_FRAGE_LABEL = "KiFrageLabel";
    private static final String CTL_FRAGE = "KiFrage";
    private static final String CTL_STATUS = "KiStatus";
    private static final String CTL_FRAGEN = "btnFragen";
    private static final String CTL_STOPP = "btnStopp";
    private static final String CTL_SCHLIESSEN = "btnSchliessen";
    private static final String UNBEKANNTE_VERSION = "?";
    /** Gesprächsverlauf als Ausgabe abgesetzt: heller Grund, feste dunkle Schrift (auch bei dunklem Thema lesbar). */
    private static final int VERLAUF_HINTERGRUND = 0xF1F4F8;
    private static final int VERLAUF_SCHRIFT = 0x1F1F1F;
    private static final String SPRECHER_MARKE = "► ";
    private static final String TRENNLINIE = "─".repeat(40);

    private final WorkingSpreadsheet ws;
    private final KiOptionen optionen;
    private final List<KiNachricht> verlauf = new ArrayList<>();

    private final Queue<Ergebnis> ergebnisse = new ConcurrentLinkedQueue<>();

    private @Nullable XControlContainer controls;
    private @Nullable Thread laufendeAnfrage;
    private boolean geschlossen;

    /** Ergebnis einer Anfrage; {@code anfrage} ordnet es dem Thread zu, der es erzeugt hat. */
    private record Ergebnis(Thread anfrage, @Nullable KiHilfeAntwort antwort, @Nullable Throwable fehler) {
    }

    private KiHilfeDialog(WorkingSpreadsheet ws, KiOptionen optionen) {
        super(ws.getxContext());
        this.ws = ws;
        this.optionen = optionen;
    }

    /** Öffnet den Dialog. Ohne vollständige Einrichtung erscheint stattdessen ein Hinweis mit Weg zu den Optionen. */
    public static void zeige(WorkingSpreadsheet ws) throws com.sun.star.uno.Exception {
        KiOptionen optionen = GlobalProperties.get().getKiOptionen();
        if (!optionen.istApiVollstaendig()) {
            MessageBoxResult wahl = MessageBox.from(ws, MessageBoxTypeEnum.QUESTION_YES_NO)
                    .caption(I18n.get("ki.hilfe.titel"))
                    .message(I18n.get("ki.hilfe.nicht.eingerichtet"))
                    .show();
            if (wahl == MessageBoxResult.YES) {
                OptionsSeiteOeffner.oeffne(ws, OptionsSeiteOeffner.SEITE_KI);
            }
            return;
        }
        Thread.ofVirtual().name("PTM-KI-Handbuch").start(KiHilfeDialog::aktualisiereHandbuch);
        new KiHilfeDialog(ws, optionen).erstelleUndAusfuehren();
    }

    private static void aktualisiereHandbuch() {
        try {
            WikiWissenQuelle.standard().aktualisiereFallsVeraltet();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    protected XWindowPeer holeParentPeer() {
        return ws.getContainerWindowPeer();
    }

    @Override
    protected String getTitel() {
        return I18n.get("ki.hilfe.titel");
    }

    @Override
    protected int getBreite() {
        return 320;
    }

    @Override
    protected int getHoehe() {
        return 238;
    }

    @Override
    protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF, XNameContainer cont,
            XToolkit xToolkit, XWindowPeer peer, XPropertySet dlgProps, XDialog xDialog)
            throws com.sun.star.uno.Exception {
        label(xMSF, cont, "KiHinweis", I18n.get("ki.hilfe.hinweis"), new Rahmen(6, 4, 308, 18), true);

        label(xMSF, cont, CTL_VERLAUF_LABEL, I18n.get("ki.hilfe.verlauf.label"), new Rahmen(6, 25, 308, 9), false);
        fett(cont, CTL_VERLAUF_LABEL);
        XPropertySet verlaufFeld = textfeld(xMSF, cont, CTL_VERLAUF, new Rahmen(6, 35, 308, 122), true);
        verlaufFeld.setPropertyValue("BackgroundColor", Integer.valueOf(VERLAUF_HINTERGRUND));
        verlaufFeld.setPropertyValue("TextColor", Integer.valueOf(VERLAUF_SCHRIFT));
        verlaufFeld.setPropertyValue("Text", I18n.get("ki.hilfe.verlauf.leer"));

        label(xMSF, cont, CTL_STATUS, "", new Rahmen(6, 160, 308, 10), false);

        label(xMSF, cont, CTL_FRAGE_LABEL, I18n.get("ki.hilfe.frage.label"), new Rahmen(6, 174, 238, 9), false);
        fett(cont, CTL_FRAGE_LABEL);
        textfeld(xMSF, cont, CTL_FRAGE, new Rahmen(6, 184, 238, 48), false);
        button(xMSF, cont, CTL_FRAGEN, I18n.get("ki.hilfe.fragen"), new Rahmen(250, 184, 64, 14),
                (short) PushButtonType.STANDARD_value);
        button(xMSF, cont, CTL_STOPP, I18n.get("ki.hilfe.abbrechen"), new Rahmen(250, 201, 64, 14),
                (short) PushButtonType.STANDARD_value);
        button(xMSF, cont, CTL_SCHLIESSEN, I18n.get("ki.hilfe.schliessen"), new Rahmen(250, 218, 64, 14),
                (short) PushButtonType.CANCEL_value);

        legeTabReihenfolgeFest(cont);

        controls = Lo.qi(XControlContainer.class, xDialog);
        setzeEnabled(CTL_STOPP, false);
        beiKlick(CTL_FRAGEN, this::stelleFrage);
        beiKlick(CTL_STOPP, this::brichAb);
        // Läuft erst in der Modal-Schleife von execute(), also nach dem Anzeigen des Dialogs
        LoMainThread.post(ws.getxContext(), this::fokusAufFrage);
    }

    /**
     * Eingabe zuerst, der Verlauf zuletzt: Er bleibt per Tab erreichbar, damit lange Antworten auch ohne Maus
     * gescrollt, markiert und kopiert werden können.
     */
    private static void legeTabReihenfolgeFest(XNameContainer cont) throws com.sun.star.uno.Exception {
        String[] reihenfolge = { CTL_FRAGE, CTL_FRAGEN, CTL_STOPP, CTL_SCHLIESSEN, CTL_VERLAUF };
        for (short index = 0; index < reihenfolge.length; index++) {
            XPropertySet props = Lo.qi(XPropertySet.class, cont.getByName(reihenfolge[index]));
            props.setPropertyValue("TabIndex", Short.valueOf(index));
        }
    }

    /** Läuft nach dem Schließen des Dialogs – eine noch laufende Anfrage wird abgebrochen. */
    @Override
    protected void nachDemSchliessen() {
        geschlossen = true;
        brichAb();
    }

    private void stelleFrage() {
        String frage = text(CTL_FRAGE).strip();
        if (frage.isEmpty() || laufendeAnfrage != null) {
            return;
        }
        verlauf.add(KiNachricht.frage(frage));
        setzeText(CTL_FRAGE, "");
        zeigeVerlauf(null);
        setzeStatus(I18n.get("ki.hilfe.denke.nach"));
        setzeEnabled(CTL_FRAGEN, false);
        setzeEnabled(CTL_STOPP, true);
        List<KiNachricht> anfrageVerlauf = List.copyOf(verlauf);
        laufendeAnfrage = Thread.ofPlatform().name("PTM-KI-Hilfe").daemon()
                .start(() -> beantworte(anfrageVerlauf));
        fokusAufFrage();
    }

    /** Hintergrund-Thread: keine UI, nur Ergebnis merken und auf den Main-Thread posten. */
    private void beantworte(List<KiNachricht> anfrageVerlauf) {
        Thread anfrage = Thread.currentThread();
        try {
            TurnierKontext kontext = optionen.turnierdatenSenden() ? TurnierKontextSammler.sammle(ws) : null;
            KiHilfeAntwort antwort = new KiHilfeService(optionen).beantworte(anfrageVerlauf, pluginVersion(), kontext);
            ergebnisse.add(new Ergebnis(anfrage, antwort, null));
        } catch (InterruptedException e) {
            anfrage.interrupt();
            logger.info("KI-Anfrage abgebrochen");
            return;
        } catch (Throwable e) {
            // Bewusst Throwable: auch ein Error (z. B. beim Laden einer Klasse) muss im Dialog ankommen,
            // sonst endet der Thread lautlos und der Nutzer wartet vergeblich.
            logger.error("KI-Anfrage fehlgeschlagen", e);
            ergebnisse.add(new Ergebnis(anfrage, null, e));
        }
        LoMainThread.post(ws.getxContext(), this::uebernehmeErgebnis);
    }

    private String pluginVersion() {
        return ExtensionsHelper.from(ws.getxContext()).versionNummerOptional().orElse(UNBEKANNTE_VERSION);
    }

    /** Main-Thread: übernimmt das Ergebnis der laufenden Anfrage; Ergebnisse abgebrochener Anfragen verfallen. */
    private void uebernehmeErgebnis() {
        Ergebnis ergebnis;
        while ((ergebnis = ergebnisse.poll()) != null) {
            if (!geschlossen && ergebnis.anfrage() == laufendeAnfrage) {
                zeigeErgebnis(ergebnis);
            }
        }
    }

    private void zeigeErgebnis(Ergebnis ergebnis) {
        laufendeAnfrage = null;
        KiHilfeAntwort antwort = ergebnis.antwort();
        if (antwort != null) {
            verlauf.add(KiNachricht.antwort(antwort.text()));
            zeigeVerlauf(null);
            setzeStatus(antwort.ohneHandbuch() ? I18n.get("ki.hilfe.ohne.handbuch") : "");
        } else {
            nimmFrageZurueck();
            Throwable fehler = ergebnis.fehler();
            zeigeVerlauf(fehler == null ? null : KiFehlerText.fuer(fehler));
            setzeStatus("");
        }
        setzeEnabled(CTL_FRAGEN, true);
        setzeEnabled(CTL_STOPP, false);
        fokusAufFrage();
    }

    /**
     * Die unbeantwortete Frage verlässt den Verlauf und steht wieder im Eingabefeld – zum erneuten Senden.
     * Ein inzwischen getippter Entwurf bleibt erhalten.
     */
    private void nimmFrageZurueck() {
        setzeText(CTL_FRAGE, eingabeNachRuecknahme(verlauf.removeLast().text(), text(CTL_FRAGE)));
    }

    /**
     * Inhalt des Eingabefelds, wenn eine unbeantwortete Frage zurückkommt: Das Feld bleibt während der
     * Anfrage bearbeitbar, ein dort begonnener Entwurf darf nicht verloren gehen – er folgt der Frage.
     */
    static String eingabeNachRuecknahme(String frage, String entwurf) {
        return entwurf.isBlank() ? frage : frage + "\n\n" + entwurf.strip();
    }

    private void brichAb() {
        Thread anfrage = laufendeAnfrage;
        if (anfrage == null) {
            return;
        }
        anfrage.interrupt();
        laufendeAnfrage = null;
        if (!geschlossen) {
            nimmFrageZurueck();
            zeigeVerlauf(null);
            setzeStatus(I18n.get("ki.hilfe.abgebrochen"));
            setzeEnabled(CTL_FRAGEN, true);
            setzeEnabled(CTL_STOPP, false);
            fokusAufFrage();
        }
    }

    /** Zeigt den Verlauf, optional gefolgt von einem Hinweis (z. B. einer Fehlermeldung), und scrollt ans Ende. */
    private void zeigeVerlauf(@Nullable String hinweis) {
        String text = verlaufAlsText(verlauf, hinweis, I18n.get("ki.hilfe.sprecher.nutzer"),
                I18n.get("ki.hilfe.sprecher.ki"), I18n.get("ki.hilfe.verlauf.leer"));
        setzeText(CTL_VERLAUF, text);
        XTextComponent feld = textKomponente(CTL_VERLAUF);
        if (feld != null) {
            feld.setSelection(new Selection(text.length(), text.length()));
        }
    }

    /**
     * Verlauf als Text: Jeder Beitrag beginnt mit einer markierten Sprecherzeile, jede neue Frage wird durch
     * eine Trennlinie vom vorherigen Austausch abgesetzt. Ohne Beiträge und Hinweis erscheint {@code leer}.
     */
    static String verlaufAlsText(List<KiNachricht> nachrichten, @Nullable String hinweis, String nutzer, String ki,
            String leer) {
        if (nachrichten.isEmpty() && hinweis == null) {
            return leer;
        }
        StringBuilder out = new StringBuilder();
        for (KiNachricht nachricht : nachrichten) {
            boolean istFrage = nachricht.rolle() == KiNachricht.Rolle.NUTZER;
            if (istFrage && !out.isEmpty()) {
                out.append(TRENNLINIE).append("\n\n");
            }
            out.append(SPRECHER_MARKE).append(istFrage ? nutzer : ki).append('\n')
                    .append(nachricht.text().strip()).append("\n\n");
        }
        if (hinweis != null) {
            out.append(hinweis).append('\n');
        }
        return out.toString();
    }

    /** Cursor ins Eingabefeld – nach dem Senden, einer Antwort oder einem Abbruch geht es dort weiter. */
    private void fokusAufFrage() {
        XWindow feld = control(CTL_FRAGE, XWindow.class);
        if (feld != null) {
            feld.setFocus();
        }
    }

    private void beiKlick(String name, Runnable aktion) {
        XButton knopf = control(name, XButton.class);
        if (knopf == null) {
            return;
        }
        knopf.addActionListener(new XActionListener() {
            @Override
            public void actionPerformed(ActionEvent event) {
                aktion.run();
            }

            @Override
            public void disposing(EventObject event) {
                // nichts freizugeben
            }
        });
    }

    private String text(String name) {
        XTextComponent feld = textKomponente(name);
        return feld == null ? "" : feld.getText();
    }

    private void setzeText(String name, String wert) {
        XTextComponent feld = textKomponente(name);
        if (feld != null) {
            feld.setText(wert);
        }
    }

    private void setzeStatus(String wert) {
        XPropertySet modell = modell(CTL_STATUS);
        if (modell != null) {
            setzeEigenschaft(modell, "Label", wert);
        }
    }

    private void setzeEnabled(String name, boolean aktiv) {
        XPropertySet modell = modell(name);
        if (modell != null) {
            setzeEigenschaft(modell, "Enabled", Boolean.valueOf(aktiv));
        }
    }

    private static void setzeEigenschaft(XPropertySet modell, String name, Object wert) {
        try {
            modell.setPropertyValue(name, wert);
        } catch (com.sun.star.uno.Exception e) {
            logger.warn("Eigenschaft {} im KI-Dialog nicht setzbar", name, e);
        }
    }

    private @Nullable XTextComponent textKomponente(String name) {
        return control(name, XTextComponent.class);
    }

    private @Nullable XPropertySet modell(String name) {
        XControl control = controls == null ? null : controls.getControl(name);
        return control == null ? null : Lo.qi(XPropertySet.class, control.getModel());
    }

    private <T> @Nullable T control(String name, Class<T> typ) {
        XControl control = controls == null ? null : controls.getControl(name);
        return control == null ? null : Lo.qi(typ, control);
    }

    private static void fett(XNameContainer cont, String name) throws com.sun.star.uno.Exception {
        Lo.qi(XPropertySet.class, cont.getByName(name)).setPropertyValue("FontWeight", Float.valueOf(FontWeight.BOLD));
    }

    private static XPropertySet textfeld(XMultiServiceFactory xMSF, XNameContainer cont, String name, Rahmen rahmen,
            boolean nurLesen) throws com.sun.star.uno.Exception {
        XPropertySet props = Lo.qi(XPropertySet.class, xMSF.createInstance("com.sun.star.awt.UnoControlEditModel"));
        props.setPropertyValue("PositionX", rahmen.x());
        props.setPropertyValue("PositionY", rahmen.y());
        props.setPropertyValue("Width", rahmen.breite());
        props.setPropertyValue("Height", rahmen.hoehe());
        props.setPropertyValue("MultiLine", Boolean.TRUE);
        props.setPropertyValue("VScroll", Boolean.TRUE);
        props.setPropertyValue("ReadOnly", Boolean.valueOf(nurLesen));
        cont.insertByName(name, props);
        return props;
    }
}
