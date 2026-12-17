package de.petanqueturniermanager.spielerdb.ui;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.MannschaftsUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel.MeldelisteSchreibException;
import de.petanqueturniermanager.spielerdb.SpielerDatensatz;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerDbUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.SpielerUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/**
 * Such- und Übernahme-Dialog für die Spieler-DB.
 *
 * <p>Zwei Modi:
 * <ul>
 *   <li><b>Verwaltung</b> (ohne Ziele): nur CRUD auf der DB, kein
 *       Übernehmen-Button.</li>
 *   <li><b>Übernahme</b> (mit Zielen): zusätzlich „In Meldeliste
 *       übernehmen". Bei Formation DOUBLETTE/TRIPLETTE wird ein Sammel-Panel
 *       eingeblendet, das 2 bzw. 3 Spieler sammelt und atomar als Block in
 *       aufeinanderfolgende Zeilen schreibt.</li>
 * </ul>
 *
 * <p>Gibt es mehrere Ziele (Mêlée-Anmeldung und Meldeliste), wählt eine Auswahl rechts oben die Liste; das erste
 * Ziel ist vorbelegt. Die Mêlée-Anmeldung nimmt immer Einzelspieler auf, das Sammel-Panel erscheint nur bei einem
 * Ziel mit Teamblöcken.
 *
 * <p>Live-Filter: Eingabe ab 2 Zeichen löst Prefix-Suche aus
 * (siehe {@link SpielerRepository#findByNamePart}). Doppelten-Schutz prüft
 * vor jeder Übernahme gegen die bestehenden Meldeliste-Namen. Ist im Filter
 * „Mannschaft“ eine Vereinsmannschaft gewählt und das Suchfeld leer, zeigt die
 * Liste alle ihre Spieler; ein Ziel, das ganze Mannschaften aufnimmt
 * ({@link MannschaftsUebernahmeZiel}), bekommt dazu den Button „Ganze Mannschaft
 * übernehmen“.
 */
public final class SpielerSucheDialog extends AbstractUnoDialog {

    private static final Logger logger = LogManager.getLogger(SpielerSucheDialog.class);

    private static final int B = 540;
    private static final int H = 290;
    private static final int SUCH_FELD_X = 8, SUCH_FELD_Y = 12, SUCH_FELD_W = 350, SUCH_FELD_H = 12;
    private static final int FILTER_X = 365, FILTER_Y = 14, FILTER_W = 170, FILTER_H = 10;
    private static final int VEREIN_LABEL_X = 8, VEREIN_LABEL_Y = 30, VEREIN_LABEL_W = 35;
    private static final int VEREIN_X = 45, VEREIN_Y = 28, VEREIN_W = 315, VEREIN_H = 12;
    private static final int LBLFILTER_LABEL_X = 8, LBLFILTER_LABEL_Y = 46, LBLFILTER_LABEL_W = 35;
    private static final int LBLFILTER_X = 45, LBLFILTER_Y = 44, LBLFILTER_W = 315, LBLFILTER_H = 12;
    private static final int MFILTER_LABEL_X = 8, MFILTER_LABEL_Y = 62, MFILTER_LABEL_W = 35;
    private static final int MFILTER_X = 45, MFILTER_Y = 60, MFILTER_W = 315, MFILTER_H = 12;
    private static final int LIST_X = 8, LIST_Y = 76, LIST_W = 350, LIST_H = 184;
    private static final int BTN_X = 365, BTN_W = 165, BTN_H = 14;
    private static final int MELDELISTE_STATUS_H = 14;
    private static final int TEAM_LIST_H = 74;
    private static final int FOOTER_Y = 262;
    private static final int LIMIT_TREFFER = 200;

    private final SpielerRepository spielerRepo;
    private final VereinRepository vereinRepo;
    private final LabelRepository labelRepo;
    private final VereinsmannschaftRepository mannschaftRepo;
    /** Wählbare Ziele, das vorbelegte zuerst; leer im Verwaltungs-Modus. */
    private final List<SpielerDbUebernahmeZiel> ziele;
    /** Wird nach jedem Wechsel des Ziels aufgerufen, z.&nbsp;B. um das Zielblatt anzuzeigen. */
    private final Consumer<SpielerDbUebernahmeZiel> beimZielwechsel;
    @Nullable private SpielerDbUebernahmeZiel aktuellesZiel;
    /** Übernahme-Adapter des aktuellen Ziels; {@code null} im Verwaltungs-Modus. */
    @Nullable private SpielerUebernahmeZiel ziel;

    @Nullable private UnoControlsHelper controls;
    @Nullable private XDialog xDialog;
    /** Single-Shot-Timer fürs automatische Leeren des Inline-Status-Labels nach erfolgreicher Übernahme. */
    @Nullable private Timer statusTimer;
    private static final int STATUS_ANZEIGEDAUER_MS = 3000;
    /** Listen, in die über die Dialog-Lebensdauer mindestens ein Spieler übernommen wurde. */
    private final Set<SpielerDbUebernahmeZiel.Art> artenMitUebernahme = EnumSet.noneOf(SpielerDbUebernahmeZiel.Art.class);

    /** Rohe (ungefilterte) Trefferliste aus dem Repository – Quelle für Re-Renderings nach Sammelliste-Mutationen. */
    private List<SpielerMitVerein> rohTreffer = List.of();
    /** Aktuell sichtbare, gefilterte Liste – maßgeblich für Indizierung in {@link #ausgewaehlt()}. */
    private List<SpielerMitVerein> trefferListe = List.of();
    private final List<SpielerMitVerein> teamAuswahl = new ArrayList<>();
    /** Cache der bereits in der Meldeliste stehenden Spieler (normiert). Leer im Verwaltungs-Modus. */
    private Set<String> bereitsGemeldeteNormiert = Set.of();
    /**
     * Items der Vereins-Filter-Dropdown:
     * <ul>
     *   <li>Index 0: „(alle Vereine)" → kein Filter</li>
     *   <li>Index 1: „(ohne Verein)" → nur Spieler mit {@code vereinNr == null}</li>
     *   <li>Index ≥ 2: Vereinsnamen alphabetisch — exakter Vergleich gegen
     *       {@link SpielerMitVerein#vereinName()}</li>
     * </ul>
     */
    private List<String> vereinsnamenSortiert = List.of();
    /** Item-Liste der Label-Filter-Dropdown — analog zu {@link #vereinsnamenSortiert}. */
    private List<String> labelnamenSortiert = List.of();
    /** Mannschaften der Mannschafts-Filter-Dropdown ab Index 2 (Index 0 = alle, 1 = ohne Mannschaft). */
    private List<VereinsmannschaftDatensatz> mannschaftenSortiert = List.of();

    /** Verwaltungs-Modus: nur Pflege der Spieler-DB, keine Übernahme. */
    public SpielerSucheDialog(XComponentContext xContext, SpielerRepository spielerRepo,
            VereinRepository vereinRepo, LabelRepository labelRepo, VereinsmannschaftRepository mannschaftRepo) {
        this(xContext, spielerRepo, vereinRepo, labelRepo, mannschaftRepo, List.of(), neu -> { /* kein Ziel */ });
    }

    /**
     * Übernahme-Modus.
     *
     * @param ziele           wählbare Ziele, das vorbelegte zuerst
     * @param beimZielwechsel wird nach jedem Wechsel des Ziels in der Auswahl aufgerufen
     */
    public SpielerSucheDialog(XComponentContext xContext, SpielerRepository spielerRepo,
            VereinRepository vereinRepo, LabelRepository labelRepo, VereinsmannschaftRepository mannschaftRepo,
            List<SpielerDbUebernahmeZiel> ziele, Consumer<SpielerDbUebernahmeZiel> beimZielwechsel) {
        super(xContext);
        this.spielerRepo = spielerRepo;
        this.vereinRepo = vereinRepo;
        this.labelRepo = labelRepo;
        this.mannschaftRepo = mannschaftRepo;
        this.ziele = List.copyOf(ziele);
        this.beimZielwechsel = checkNotNull(beimZielwechsel);
        if (!this.ziele.isEmpty()) {
            setzeZiel(this.ziele.getFirst());
        }
    }

    public void zeigen() throws com.sun.star.uno.Exception {
        try {
            erstelleUndAusfuehren();
        } finally {
            stoppeStatusTimer();
            controls = null;
        }
    }

    /**
     * Listen, in die über die Dialog-Lebensdauer mindestens ein Spieler übernommen wurde. Der Aufrufer stößt
     * daraufhin nach dem Schließen den passenden Aktualisieren-Lauf an (z.&nbsp;B. Team-Nr-Vergabe der Meldeliste).
     */
    public Set<SpielerDbUebernahmeZiel.Art> getArtenMitUebernahme() {
        return Set.copyOf(artenMitUebernahme);
    }

    @Override protected String getTitel() {
        SpielerDbUebernahmeZiel aktuell = aktuellesZiel;
        if (aktuell == null) {
            return I18n.get("spielerdb.suche.titel");
        }
        if (aktuell.istMeleeAnmeldung()) {
            return I18n.get("spielerdb.suche.titel_uebernahme_melee", aktuell.ziel().getSystemBezeichnung());
        }
        if (aktuell.art() == SpielerDbUebernahmeZiel.Art.TRAINING_STAMMSPIELER) {
            return I18n.get("spielerdb.suche.titel_uebernahme_training");
        }
        return I18n.get("spielerdb.suche.titel_uebernahme",
                aktuell.ziel().getSystemBezeichnung(), aktuell.ziel().getFormation().getBezeichnung());
    }
    @Override protected int getBreite() { return B; }
    @Override protected int getHoehe() { return H; }
    @Override protected boolean istVeraenderbar() { return false; }

    private void setzeZiel(SpielerDbUebernahmeZiel neu) {
        this.aktuellesZiel = neu;
        this.ziel = neu.ziel();
    }

    private boolean istUebernahmeModus() { return ziel != null; }
    /** Ob eines der wählbaren Ziele Teamblöcke sammelt – dann wird das Sammel-Panel angelegt. */
    private boolean hatBlockZiel() {
        return ziele.stream().anyMatch(z -> z.ziel().getFormation().getAnzSpieler() > 1);
    }
    private boolean istBlockModus() { return ziel != null && spielerProBlock() > 1; }
    private int spielerProBlock() { return ziel == null ? 1 : ziel.getFormation().getAnzSpieler(); }
    /** Ob eines der wählbaren Ziele ganze Mannschaften aufnimmt – dann wird der Button dafür angelegt. */
    private boolean hatMannschaftsZiel() {
        return ziele.stream().anyMatch(z -> z.ziel() instanceof MannschaftsUebernahmeZiel);
    }

    @Override
    protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog) throws com.sun.star.uno.Exception {

        this.xDialog = xDialog;
        XControlContainer xcc = Lo.qi(XControlContainer.class, xDialog);
        this.controls = new UnoControlsHelper(xMSF, cont, xcc);

        // Suchfeld
        controls.fixedText("lblSuche", I18n.get("spielerdb.suche.feld"),
                SUCH_FELD_X, SUCH_FELD_Y - 10, SUCH_FELD_W, 10);
        controls.edit("txtSuche", "", SUCH_FELD_X, SUCH_FELD_Y, SUCH_FELD_W, SUCH_FELD_H);

        // Filter-Checkbox: nur im Übernahme-Modus sinnvoll, weil sich die
        // „bereits gemeldeten Spieler" auf die aktive Meldeliste beziehen.
        if (istUebernahmeModus()) {
            controls.checkBox("chkFilterGemeldet",
                    I18n.get("spielerdb.suche.filter.gemeldete_ausblenden"),
                    FILTER_X, FILTER_Y, FILTER_W, FILTER_H, true);
            aktualisiereGemeldeteCache();
        }

        // Vereins-Filter (Dropdown). Sichtbar in beiden Modi: hilft auch in der
        // reinen Verwaltung beim Eingrenzen großer Bestände.
        controls.fixedText("lblFilterVerein",
                I18n.get("spielerdb.suche.filter.verein.label"),
                VEREIN_LABEL_X, VEREIN_LABEL_Y, VEREIN_LABEL_W, 10);
        controls.dropdownListBox("lstFilterVerein",
                ladeVereinsFilterItems(),
                VEREIN_X, VEREIN_Y, VEREIN_W, VEREIN_H);

        // Label-Filter (Dropdown).
        controls.fixedText("lblFilterLabel",
                I18n.get("spielerdb.suche.filter.label.label"),
                LBLFILTER_LABEL_X, LBLFILTER_LABEL_Y, LBLFILTER_LABEL_W, 10);
        controls.dropdownListBox("lstFilterLabel",
                ladeLabelFilterItems(),
                LBLFILTER_X, LBLFILTER_Y, LBLFILTER_W, LBLFILTER_H);

        // Mannschafts-Filter (Dropdown).
        controls.fixedText("lblFilterMannschaft",
                I18n.get("spielerdb.suche.filter.mannschaft.label"),
                MFILTER_LABEL_X, MFILTER_LABEL_Y, MFILTER_LABEL_W, 10);
        controls.dropdownListBox("lstFilterMannschaft",
                ladeMannschaftsFilterItems(),
                MFILTER_X, MFILTER_Y, MFILTER_W, MFILTER_H);

        // Ziel-Auswahl: nur bei mehreren Zielen (Mêlée-Anmeldung und Meldeliste), erstes vorbelegt.
        if (ziele.size() > 1) {
            controls.fixedText("lblZiel", I18n.get("spielerdb.suche.ziel.label"),
                    BTN_X, VEREIN_LABEL_Y, BTN_W, 10);
            controls.dropdownListBox("lstZiel",
                    ziele.stream().map(z -> I18n.get(z.art().getI18nKey())).toArray(String[]::new),
                    BTN_X, LBLFILTER_Y, BTN_W, LBLFILTER_H);
        }

        // Trefferliste
        controls.listBox("lstTreffer", LIST_X, LIST_Y, LIST_W, LIST_H);

        // Buttons rechts
        int by = LIST_Y;
        if (istUebernahmeModus()) {
            controls.button("btnUebernehmen", uebernehmenLabel(), BTN_X, by, BTN_W, BTN_H);
            controls.enabled("btnUebernehmen", false);
            by += 18;
        }
        if (hatMannschaftsZiel()) {
            controls.button("btnGanzeMannschaft", I18n.get("spielerdb.suche.btn.ganze_mannschaft"),
                    BTN_X, by, BTN_W, BTN_H);
            controls.enabled("btnGanzeMannschaft", false);
            controls.registriereActionListener("btnGanzeMannschaft", this::beimGanzeMannschaft);
            by += 18;
        }
        controls.button("btnNeu", I18n.get("spielerdb.suche.btn.neu"), BTN_X, by, BTN_W, BTN_H);
        by += 18;
        controls.button("btnBearbeiten", I18n.get("spielerdb.suche.btn.bearbeiten"), BTN_X, by, BTN_W, BTN_H);
        controls.enabled("btnBearbeiten", false);
        by += 18;
        controls.button("btnLoeschen", I18n.get("spielerdb.suche.btn.loeschen"), BTN_X, by, BTN_W, BTN_H);
        controls.enabled("btnLoeschen", false);
        by += 18;

        if (istUebernahmeModus()) {
            controls.fixedText("lblMeldelisteStatus", "", BTN_X, by, BTN_W, MELDELISTE_STATUS_H);
            aktualisiereMeldelisteStatus();
            by += MELDELISTE_STATUS_H + 4;
        }

        if (hatBlockZiel()) {
            controls.fixedText("lblTeam", "", BTN_X, by, BTN_W, 10);
            by += 14;
            controls.button("btnVerwerfen", I18n.get("spielerdb.suche.btn.verwerfen"), BTN_X, by, BTN_W, BTN_H);
            controls.enabled("btnVerwerfen", false);
            controls.registriereActionListener("btnVerwerfen", this::beimVerwerfen);
            by += 18;
            // Sichtbare Liste der bereits gewählten Team-Mitglieder. Doppelklick
            // entfernt einen Eintrag wieder aus der Sammlung.
            controls.listBox("lstTeamAuswahl", BTN_X, by, BTN_W, TEAM_LIST_H);
            controls.registriereListBoxAuswahl("lstTeamAuswahl",
                    () -> { /* Single-Click ohne Aktion */ },
                    this::beimTeamAuswahlDoppelklick);
            aktualisiereTeamAnzeige();
        }

        // Hinweis-Text
        if (istUebernahmeModus()) {
            controls.fixedText("lblHinweis", hinweisText(), LIST_X, FOOTER_Y, LIST_W, 10);
            // Inline-Erfolgs-Status (rechts unten, neben dem Hinweis-Text). Wird nach
            // erfolgreicher Übernahme von schreibeUndMelde() gesetzt und nach kurzer
            // Zeit automatisch wieder geleert. Ersetzt die früher modale INFO-MessageBox.
            controls.fixedText("lblStatus", "", BTN_X, FOOTER_Y, BTN_W, 10);
        }

        // Schließen
        controls.button("btnSchliessen", I18n.get("spielerdb.suche.btn.schliessen"),
                B - 70, H - 22, 60, 14, (short) PushButtonType.OK_value);

        // Listener
        controls.registriereTextListener("txtSuche", this::beimSuchTextGeaendert);
        controls.registriereListBoxAuswahl("lstTreffer", this::beimAuswahl, this::beimDoppelklick);
        controls.registriereActionListener("btnNeu", this::beimNeu);
        controls.registriereActionListener("btnBearbeiten", this::beimBearbeiten);
        controls.registriereActionListener("btnLoeschen", this::beimLoeschen);
        if (istUebernahmeModus()) {
            controls.registriereActionListener("btnUebernehmen", this::beimUebernehmen);
            // Filter-Wechsel re-triggert die aktuelle Suche, damit Aus-/Einblenden sofort wirkt.
            controls.registriereCheckBoxListener("chkFilterGemeldet", this::beimSuchTextGeaendert);
            zeigeSammelPanel(istBlockModus());
        }
        if (ziele.size() > 1) {
            controls.registriereListBoxAuswahl("lstZiel",
                    this::beimZielAuswahl, () -> { /* Doppelklick ohne Aktion */ });
        }
        // Vereins-Filter: Auswahl-Wechsel triggert Re-Render der Trefferliste.
        controls.registriereListBoxAuswahl("lstFilterVerein",
                this::beimSuchTextGeaendert, () -> { /* Doppelklick ohne Aktion */ });
        controls.registriereListBoxAuswahl("lstFilterLabel",
                this::beimSuchTextGeaendert, () -> { /* Doppelklick ohne Aktion */ });
        controls.registriereListBoxAuswahl("lstFilterMannschaft",
                this::beimMannschaftsFilterGeaendert, () -> { /* Doppelklick ohne Aktion */ });

        // Initial-Trefferliste
        ladeAlle();
    }

    // ---- Ziel-Auswahl ----

    private String uebernehmenLabel() {
        if (istBlockModus()) {
            return I18n.get("spielerdb.suche.btn.team_schreiben");
        }
        SpielerDbUebernahmeZiel aktuell = aktuellesZiel;
        if (aktuell == null) {
            return I18n.get("spielerdb.suche.btn.uebernehmen");
        }
        return switch (aktuell.art()) {
            case MELEE_ANMELDUNG -> I18n.get("spielerdb.suche.btn.uebernehmen_melee");
            case TRAINING_STAMMSPIELER -> I18n.get("spielerdb.suche.btn.uebernehmen_training");
            case MELDELISTE -> I18n.get("spielerdb.suche.btn.uebernehmen");
        };
    }

    private boolean istTrainingZiel() {
        SpielerDbUebernahmeZiel aktuell = aktuellesZiel;
        return aktuell != null && aktuell.art() == SpielerDbUebernahmeZiel.Art.TRAINING_STAMMSPIELER;
    }

    private String hinweisText() {
        if (istBlockModus()) {
            return I18n.get("spielerdb.suche.hinweis_doppelklick_team");
        }
        return istTrainingZiel()
                ? I18n.get("spielerdb.suche.hinweis_doppelklick_training")
                : I18n.get("spielerdb.suche.hinweis_doppelklick");
    }

    private void zeigeSammelPanel(boolean sichtbar) {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        for (String name : List.of("lblTeam", "btnVerwerfen", "lstTeamAuswahl")) {
            c.sichtbar(name, sichtbar);
        }
    }

    /**
     * Wechselt das Ziel: Sammel-Panel, Beschriftungen, Titel, Status und der Filter „bereits gemeldet“ beziehen sich
     * danach auf die neue Liste. Eine halb gesammelte Team-Auswahl wird verworfen.
     */
    private void beimZielAuswahl() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        short idx = c.ausgewaehlterIndex("lstZiel");
        if (idx < 0 || idx >= ziele.size() || ziele.get(idx).equals(aktuellesZiel)) {
            return;
        }
        SpielerDbUebernahmeZiel neu = ziele.get(idx);
        setzeZiel(neu);
        teamAuswahl.clear();
        aktualisiereTeamAnzeige();
        zeigeSammelPanel(istBlockModus());
        c.label("btnUebernehmen", uebernehmenLabel());
        c.enabled("btnUebernehmen", false);
        c.label("lblHinweis", hinweisText());
        aktualisiereGanzeMannschaftButton(c);
        XDialog dialog = this.xDialog;
        if (dialog != null) {
            dialog.setTitle(getTitel());
        }
        aktualisiereGemeldeteCache();
        aktualisiereMeldelisteStatus();
        setzeTreffer(rohTreffer);
        beimZielwechsel.accept(neu);
    }

    // ---- Suche / Anzeige ----

    private void beimSuchTextGeaendert() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        String text = c.leseText("txtSuche").strip();
        if (text.isEmpty()) {
            ladeAlle();
            return;
        }
        if (text.length() < 2) {
            // Live-Filter erst ab 2 Zeichen, sonst Trefferliste leeren um „Welt"-Resultate zu vermeiden
            setzeTreffer(List.of());
            return;
        }
        sucheUndAnzeigen(text);
    }

    /**
     * Trefferliste ohne Suchtext: alle Spieler der gefilterten Mannschaft, sonst die ersten {@link #LIMIT_TREFFER}
     * alphabetisch.
     */
    private void ladeAlle() {
        UnoControlsHelper c = this.controls;
        Optional<VereinsmannschaftDatensatz> mannschaft = c == null ? Optional.empty() : gefilterteMannschaft(c);
        try {
            setzeTreffer(mannschaft.isPresent() && mannschaft.get().nr() != null
                    ? spielerRepo.findByMannschaft(mannschaft.get().nr())
                    : spielerRepo.findByNamePart("", LIMIT_TREFFER));
        } catch (SpielerDbException e) {
            logger.error("Initial-Liste laden fehlgeschlagen", e);
            zeigeFehler(I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
        }
    }

    private void sucheUndAnzeigen(String praefix) {
        try {
            setzeTreffer(spielerRepo.findByNamePart(praefix, LIMIT_TREFFER));
        } catch (SpielerDbException e) {
            logger.error("Suche fehlgeschlagen", e);
        }
    }

    private void setzeTreffer(List<SpielerMitVerein> treffer) {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        this.rohTreffer = treffer;
        List<SpielerMitVerein> sichtbar = filtereSichtbar(c, treffer);
        this.trefferListe = sichtbar;
        c.setzeListItems("lstTreffer",
                sichtbar.stream().map(SpielerSucheDialog::formatZeile).toArray(String[]::new));
        c.enabled("btnBearbeiten", false);
        c.enabled("btnLoeschen", false);
        if (!istBlockModus()) {
            c.enabled("btnUebernehmen", false);
        }
    }

    /**
     * Liefert die in der Hauptliste sichtbaren Treffer:
     * <ul>
     *   <li>Spieler, die bereits in der Team-Sammelliste rechts stehen, werden
     *       <b>immer</b> ausgeblendet (Block-Modus; im Single-Modus ist
     *       {@code teamAuswahl} leer und der Filter wirkungslos).</li>
     *   <li>Spieler, die bereits in der Meldeliste stehen, werden zusätzlich
     *       ausgeblendet, wenn der Übernahme-Modus aktiv ist und die
     *       Filter-Checkbox angekreuzt ist.</li>
     * </ul>
     */
    private List<SpielerMitVerein> filtereSichtbar(UnoControlsHelper c, List<SpielerMitVerein> treffer) {
        Set<Integer> teamAuswahlNr = teamAuswahl.stream()
                .map(SpielerMitVerein::nr)
                .collect(Collectors.toUnmodifiableSet());
        boolean filterMeldeliste = istUebernahmeModus()
                && c.istAngekreuzt("chkFilterGemeldet")
                && !bereitsGemeldeteNormiert.isEmpty();
        StammdatenFilter vereinFilter = aktuellerVereinFilter(c);
        StammdatenFilter labelFilter = aktuellerLabelFilter(c);
        MannschaftsFilter mannschaftFilter = aktuellerMannschaftsFilter(c);
        if (teamAuswahlNr.isEmpty() && !filterMeldeliste
                && vereinFilter.istAlle() && labelFilter.istAlle() && mannschaftFilter.istAlle()) {
            return treffer;
        }
        return treffer.stream()
                .filter(s -> !teamAuswahlNr.contains(s.nr()))
                .filter(s -> !filterMeldeliste
                        || !bereitsGemeldeteNormiert.contains(norm(s.spielernameVollstaendig())))
                .filter(s -> vereinFilter.passt(s.vereinNr() == null ? List.of() : List.of(s.vereinNr()),
                        s.vereinName() == null ? List.of() : List.of(s.vereinName())))
                .filter(s -> labelFilter.passt(s.labelNrs(), s.labelNamen()))
                .filter(s -> mannschaftFilter.passt(s.mannschaftNr()))
                .collect(Collectors.toUnmodifiableList());
    }

    /**
     * Lädt alle Vereinsnamen einmalig und baut die Item-Liste der
     * Vereins-Dropdown auf: „(alle Vereine)", „(ohne Verein)", dann
     * Vereinsnamen alphabetisch.
     */
    private String[] ladeVereinsFilterItems() {
        try {
            vereinsnamenSortiert = vereinRepo.findAll().stream()
                    .map(v -> v.name())
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toUnmodifiableList());
        } catch (SpielerDbException e) {
            logger.warn("Vereine für Filter laden fehlgeschlagen", e);
            vereinsnamenSortiert = List.of();
        }
        return baueFilterItems(vereinsnamenSortiert,
                I18n.get("spielerdb.suche.filter.verein.alle"),
                I18n.get("spielerdb.suche.filter.verein.ohne"));
    }

    private String[] ladeLabelFilterItems() {
        try {
            labelnamenSortiert = labelRepo.findAll().stream()
                    .map(l -> l.name())
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toUnmodifiableList());
        } catch (SpielerDbException e) {
            logger.warn("Labels für Filter laden fehlgeschlagen", e);
            labelnamenSortiert = List.of();
        }
        return baueFilterItems(labelnamenSortiert,
                I18n.get("spielerdb.suche.filter.label.alle"),
                I18n.get("spielerdb.suche.filter.label.ohne"));
    }

    /** Mannschaften als „Mannschaft (Verein)“, sortiert nach Verein und Mannschaft. */
    private String[] ladeMannschaftsFilterItems() {
        List<String> anzeige = new ArrayList<>();
        try {
            Map<Integer, String> vereinsnamen = vereinRepo.findAll().stream()
                    .filter(v -> v.nr() != null)
                    .collect(Collectors.toMap(VereinDatensatz::nr, VereinDatensatz::name));
            mannschaftenSortiert = mannschaftRepo.findAll();
            for (VereinsmannschaftDatensatz m : mannschaftenSortiert) {
                anzeige.add(I18n.get("spielerdb.suche.filter.mannschaft.eintrag", m.name(),
                        vereinsnamen.getOrDefault(m.vereinNr(), "")));
            }
        } catch (SpielerDbException e) {
            logger.warn("Mannschaften für Filter laden fehlgeschlagen", e);
            mannschaftenSortiert = List.of();
            anzeige.clear();
        }
        return baueFilterItems(anzeige,
                I18n.get("spielerdb.suche.filter.mannschaft.alle"),
                I18n.get("spielerdb.suche.filter.mannschaft.ohne"));
    }

    private static String[] baueFilterItems(List<String> namen, String labelAlle, String labelOhne) {
        List<String> items = new ArrayList<>(namen.size() + 2);
        items.add(labelAlle);
        items.add(labelOhne);
        items.addAll(namen);
        return items.toArray(String[]::new);
    }

    private StammdatenFilter aktuellerVereinFilter(UnoControlsHelper c) {
        return baueFilter(c, "lstFilterVerein", vereinsnamenSortiert);
    }

    private StammdatenFilter aktuellerLabelFilter(UnoControlsHelper c) {
        return baueFilter(c, "lstFilterLabel", labelnamenSortiert);
    }

    private static StammdatenFilter baueFilter(UnoControlsHelper c, String controlName,
            List<String> namenSortiert) {
        short idx = c.ausgewaehlterIndex(controlName);
        if (idx <= 0) {
            return StammdatenFilter.alle();
        }
        if (idx == 1) {
            return StammdatenFilter.ohne();
        }
        int nameIdx = idx - 2;
        if (nameIdx < 0 || nameIdx >= namenSortiert.size()) {
            return StammdatenFilter.alle();
        }
        return StammdatenFilter.name(namenSortiert.get(nameIdx));
    }

    private Optional<VereinsmannschaftDatensatz> gefilterteMannschaft(UnoControlsHelper c) {
        int idx = c.ausgewaehlterIndex("lstFilterMannschaft") - 2;
        return idx >= 0 && idx < mannschaftenSortiert.size()
                ? Optional.of(mannschaftenSortiert.get(idx))
                : Optional.empty();
    }

    private MannschaftsFilter aktuellerMannschaftsFilter(UnoControlsHelper c) {
        if (c.ausgewaehlterIndex("lstFilterMannschaft") == 1) {
            return new MannschaftsFilter(null, true);
        }
        return new MannschaftsFilter(gefilterteMannschaft(c).map(VereinsmannschaftDatensatz::nr).orElse(null), false);
    }

    /** Filter „Mannschaft“: alle, nur Spieler ohne Mannschaft, oder nur die Spieler einer Mannschaft. */
    private record MannschaftsFilter(@Nullable Integer nr, boolean nurOhne) {
        boolean istAlle() { return nr == null && !nurOhne; }
        boolean passt(@Nullable Integer mannschaftNr) {
            if (nurOhne) {
                return mannschaftNr == null;
            }
            return nr == null || nr.equals(mannschaftNr);
        }
    }

    /**
     * Generischer Filter für die Stammdaten-Dropdowns „Verein" und „Label":
     * <ul>
     *   <li>{@link #alle()} — kein Filter</li>
     *   <li>{@link #ohne()} — nur Spieler ohne Zuordnung (leere Listen)</li>
     *   <li>{@link #name(String)} — nur Spieler, deren Zuordnungs-Liste den
     *       Namen enthält (case-insensitiv). Verein wird als Liste der Länge ≤ 1
     *       übergeben, Labels als n-elementige Liste.</li>
     * </ul>
     */
    private record StammdatenFilter(@Nullable String name, boolean nurOhne) {
        static StammdatenFilter alle() { return new StammdatenFilter(null, false); }
        static StammdatenFilter ohne() { return new StammdatenFilter(null, true); }
        static StammdatenFilter name(String name) { return new StammdatenFilter(name, false); }
        boolean istAlle() { return name == null && !nurOhne; }
        boolean passt(List<Integer> referenzNrs, List<String> referenzNamen) {
            if (istAlle()) {
                return true;
            }
            if (nurOhne) {
                return referenzNrs.isEmpty();
            }
            if (name == null) {
                return false;
            }
            for (String n : referenzNamen) {
                if (name.equalsIgnoreCase(n)) {
                    return true;
                }
            }
            return false;
        }
    }

    private void aktualisiereGemeldeteCache() {
        if (ziel == null) {
            bereitsGemeldeteNormiert = Set.of();
            return;
        }
        bereitsGemeldeteNormiert = ziel.getVorhandeneSpielernamen().stream()
                .map(SpielerSucheDialog::norm)
                .collect(Collectors.toUnmodifiableSet());
    }

    private void aktualisiereMeldelisteStatus() {
        UnoControlsHelper c = this.controls;
        if (c == null || ziel == null) {
            return;
        }
        c.label("lblMeldelisteStatus", ziel.getStatusText());
    }

    private static String formatZeile(SpielerMitVerein s) {
        StringBuilder sb = new StringBuilder();
        sb.append(s.nachname()).append(", ").append(s.vorname());
        if (s.vereinName() != null) {
            sb.append("  —  ").append(s.vereinName());
        }
        if (s.mannschaftName() != null) {
            sb.append(" / ").append(s.mannschaftName());
        }
        if (s.lizenznr() != null) {
            sb.append("  [").append(s.lizenznr()).append("]");
        }
        return sb.toString();
    }

    private Optional<SpielerMitVerein> ausgewaehlt() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return Optional.empty();
        }
        short idx = c.ausgewaehlterIndex("lstTreffer");
        if (idx < 0 || idx >= trefferListe.size()) {
            return Optional.empty();
        }
        return Optional.of(trefferListe.get(idx));
    }

    private void beimAuswahl() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        boolean haveSel = ausgewaehlt().isPresent();
        c.enabled("btnBearbeiten", haveSel);
        c.enabled("btnLoeschen", haveSel);
        if (!istBlockModus()) {
            c.enabled("btnUebernehmen", haveSel && istUebernahmeModus());
        }
    }

    private void beimDoppelklick() {
        if (!istUebernahmeModus()) {
            beimBearbeiten();
            return;
        }
        if (istBlockModus()) {
            fuegeZurTeamAuswahlHinzu();
        } else {
            beimUebernehmen();
        }
    }

    // ---- CRUD-Aktionen ----

    private void beimNeu() {
        try {
            SpielerErfassenDialog d = new SpielerErfassenDialog(xContext, spielerRepo, vereinRepo, labelRepo, mannschaftRepo, null);
            Optional<SpielerDatensatz> erg = d.zeigen();
            if (erg.isPresent()) {
                aktualisiereSucheNachAenderung();
            }
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Erfassen-Dialog fehlgeschlagen", e);
        }
    }

    private void beimBearbeiten() {
        Optional<SpielerMitVerein> sel = ausgewaehlt();
        if (sel.isEmpty()) {
            return;
        }
        try {
            SpielerErfassenDialog d = new SpielerErfassenDialog(xContext, spielerRepo, vereinRepo, labelRepo, mannschaftRepo,
                    sel.get());
            Optional<SpielerDatensatz> erg = d.zeigen();
            if (erg.isPresent()) {
                aktualisiereSucheNachAenderung();
            }
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Bearbeiten-Dialog fehlgeschlagen", e);
        }
    }

    private void beimLoeschen() {
        Optional<SpielerMitVerein> sel = ausgewaehlt();
        if (sel.isEmpty()) {
            return;
        }
        SpielerMitVerein s = sel.get();
        MessageBoxResult res = MessageBox.from(xContext, MessageBoxTypeEnum.QUESTION_YES_NO)
                .caption(I18n.get("spielerdb.frage.titel"))
                .message(I18n.get("spielerdb.frage.spieler_loeschen", s.spielernameVollstaendig()))
                .show();
        if (res != MessageBoxResult.YES) {
            return;
        }
        try {
            spielerRepo.delete(s.nr());
            aktualisiereSucheNachAenderung();
        } catch (SpielerDbException e) {
            logger.error("Spieler löschen fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    private void aktualisiereSucheNachAenderung() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        beimSuchTextGeaendert();
    }

    // ---- Übernahme: einzeln und Block ----

    private void beimUebernehmen() {
        if (ziel == null) {
            return;
        }
        if (istBlockModus()) {
            schreibeTeam();
        } else {
            ausgewaehlt().ifPresent(this::uebernehmeEinzeln);
        }
    }

    private void uebernehmeEinzeln(SpielerMitVerein s) {
        if (ziel == null) {
            return;
        }
        if (!doppeltErlaubt(List.of(s))) {
            return;
        }
        schreibeUndMelde(List.of(s));
    }

    private void fuegeZurTeamAuswahlHinzu() {
        Optional<SpielerMitVerein> sel = ausgewaehlt();
        if (sel.isEmpty() || ziel == null) {
            return;
        }
        if (teamAuswahl.size() >= spielerProBlock()) {
            return;
        }
        // Doppel-Eintrag in Team-Auswahl ablehnen
        Set<Integer> bereits = new HashSet<>();
        teamAuswahl.forEach(p -> bereits.add(p.nr()));
        if (bereits.contains(sel.get().nr())) {
            return;
        }
        teamAuswahl.add(sel.get());
        aktualisiereTeamAnzeige();
        setzeTreffer(rohTreffer);
        if (teamAuswahl.size() == spielerProBlock()) {
            UnoControlsHelper c = this.controls;
            if (c != null) {
                c.enabled("btnUebernehmen", true);
            }
        }
    }

    private void aktualisiereTeamAnzeige() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        c.label("lblTeam", I18n.get("spielerdb.suche.team_sammeln",
                teamAuswahl.size(), spielerProBlock()));
        c.enabled("btnVerwerfen", !teamAuswahl.isEmpty());
        c.setzeListItems("lstTeamAuswahl",
                teamAuswahl.stream()
                        .map(SpielerMitVerein::spielernameVollstaendig)
                        .toArray(String[]::new));
    }

    private void beimVerwerfen() {
        teamAuswahl.clear();
        aktualisiereTeamAnzeige();
        setzeTreffer(rohTreffer);
        UnoControlsHelper c = this.controls;
        if (c != null) {
            c.enabled("btnUebernehmen", false);
        }
    }

    /**
     * Doppelklick in der Team-Auswahl-Liste rechts entfernt den getroffenen
     * Spieler wieder aus der Sammlung. Ergänzt das Hinzufügen per Doppelklick
     * in der Trefferliste links und macht das Korrigieren einer Fehlauswahl
     * symmetrisch ohne Verwerfen-Button-Klick.
     */
    private void beimTeamAuswahlDoppelklick() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        short idx = c.ausgewaehlterIndex("lstTeamAuswahl");
        if (idx < 0 || idx >= teamAuswahl.size()) {
            return;
        }
        teamAuswahl.remove(idx);
        aktualisiereTeamAnzeige();
        setzeTreffer(rohTreffer);
        if (teamAuswahl.size() < spielerProBlock()) {
            c.enabled("btnUebernehmen", false);
        }
    }

    private void schreibeTeam() {
        if (ziel == null || teamAuswahl.size() != spielerProBlock()) {
            return;
        }
        if (!doppeltErlaubt(teamAuswahl)) {
            return;
        }
        schreibeUndMelde(new ArrayList<>(teamAuswahl));
        teamAuswahl.clear();
        aktualisiereTeamAnzeige();
        setzeTreffer(rohTreffer);
        UnoControlsHelper c = this.controls;
        if (c != null) {
            c.enabled("btnUebernehmen", false);
        }
    }

    /**
     * Prüft Doppelten-Schutz für eine geplante Übernahme. Liefert {@code true},
     * wenn keiner der Spieler doppelt ist <i>oder</i> der Nutzer für jeden
     * Doppel-Treffer „Trotzdem hinzufügen" bestätigt hat.
     */
    private boolean doppeltErlaubt(List<SpielerMitVerein> spieler) {
        if (ziel == null || !ziel.fragtBeiVorhandenemNamen()) {
            return true;
        }
        for (SpielerMitVerein s : spieler) {
            int zeile = ziel.findeZeileMitName(s.spielernameVollstaendig());
            if (zeile < 0) {
                continue;
            }
            MessageBoxResult res = MessageBox.from(xContext, MessageBoxTypeEnum.QUESTION_YES_NO)
                    .caption(I18n.get("spielerdb.frage.titel"))
                    .message(I18n.get("spielerdb.frage.spieler_doppelt",
                            s.spielernameVollstaendig(), zeile))
                    .show();
            if (res != MessageBoxResult.YES) {
                return false;
            }
        }
        return true;
    }

    private void schreibeUndMelde(List<SpielerMitVerein> spieler) {
        SpielerUebernahmeZiel z = ziel;
        if (z == null) {
            return;
        }
        try {
            nachUebernahme(z.schreibeBlock(spieler));
        } catch (MeldelisteSchreibException e) {
            logger.error("Block-Schreiben fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    /**
     * Ist im Filter eine Mannschaft gewählt, übernimmt das Ziel alle ihre Spieler auf einmal, unabhängig von Suchtext
     * und den übrigen Filtern.
     */
    private void beimGanzeMannschaft() {
        UnoControlsHelper c = this.controls;
        if (c == null || !(ziel instanceof MannschaftsUebernahmeZiel mannschaftsZiel)) {
            return;
        }
        Optional<VereinsmannschaftDatensatz> mannschaft = gefilterteMannschaft(c);
        if (mannschaft.isEmpty() || mannschaft.get().nr() == null) {
            return;
        }
        try {
            List<SpielerMitVerein> spieler = spielerRepo.findByMannschaft(mannschaft.get().nr());
            nachUebernahme(mannschaftsZiel.uebernehmeMannschaft(mannschaft.get().name(), spieler));
        } catch (SpielerDbException e) {
            logger.error("Spieler der Mannschaft laden fehlgeschlagen", e);
            zeigeFehler(I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
        } catch (MeldelisteSchreibException e) {
            logger.error("Mannschaft übernehmen fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    private void beimMannschaftsFilterGeaendert() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        aktualisiereGanzeMannschaftButton(c);
        beimSuchTextGeaendert();
    }

    private void aktualisiereGanzeMannschaftButton(UnoControlsHelper c) {
        c.enabled("btnGanzeMannschaft",
                ziel instanceof MannschaftsUebernahmeZiel && gefilterteMannschaft(c).isPresent());
    }

    private void nachUebernahme(int anzahl) {
        SpielerDbUebernahmeZiel aktuell = aktuellesZiel;
        if (aktuell != null && anzahl > 0) {
            artenMitUebernahme.add(aktuell.art());
        }
        zeigeKurzStatus(I18n.get(istTrainingZiel() ? "spielerdb.info.vorgemerkt" : "spielerdb.info.uebernommen",
                anzahl));
        // Frisch übernommene Spieler aus der sichtbaren Trefferliste entfernen,
        // wenn der Filter aktiv ist — sonst tauchen sie weiter auf.
        aktualisiereGemeldeteCache();
        aktualisiereMeldelisteStatus();
        setzeTreffer(rohTreffer);
    }

    /**
     * Zeigt einen kurzen Inline-Status rechts unten im Dialog und leert das Label
     * automatisch nach {@link #STATUS_ANZEIGEDAUER_MS}. Ersetzt die frühere modale
     * INFO-MessageBox nach erfolgreicher Übernahme — kein Klick nötig.
     */
    private static final int STATUS_FARBE_ERFOLG = 0x008000;

    private void zeigeKurzStatus(String text) {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        c.label("lblStatus", text);
        c.labelTextColor("lblStatus", STATUS_FARBE_ERFOLG);
        stoppeStatusTimer();
        Timer t = new Timer("SpielerSucheDialog-Status", true);
        statusTimer = t;
        // Der Timer-Thread fasst kein Control an: Das Leeren läuft auf dem LO-Main-Thread.
        t.schedule(new TimerTask() {
            @Override public void run() {
                LoMainThread.post(xContext, SpielerSucheDialog.this::leereKurzStatus);
            }
        }, STATUS_ANZEIGEDAUER_MS);
    }

    private void leereKurzStatus() {
        UnoControlsHelper cc = controls;
        if (cc == null) {
            return;
        }
        try {
            cc.label("lblStatus", "");
        } catch (RuntimeException ex) {
            // Dialog wurde inzwischen geschlossen — Label-Zugriff schlägt fehl,
            // ist aber nicht weiter relevant.
            logger.debug("Status-Label leeren fehlgeschlagen (Dialog vermutlich zu)", ex);
        }
    }

    private void stoppeStatusTimer() {
        Timer t = statusTimer;
        if (t != null) {
            t.cancel();
            statusTimer = null;
        }
    }

    private void zeigeFehler(@Nullable String text) {
        MessageBox.from(xContext, MessageBoxTypeEnum.ERROR_OK)
                .caption(I18n.get("spielerdb.fehler.titel"))
                .message(text == null ? "" : text)
                .show();
    }

    /**
     * Case-insensitiv-getrimmter Vergleichs-Schlüssel für Spielernamen,
     * konsistent zum Doppelten-Schutz in {@code MeldelisteZiel.findeZeileMitName}.
     */
    private static String norm(String s) {
        return s.strip().toLowerCase(Locale.ROOT);
    }
}
