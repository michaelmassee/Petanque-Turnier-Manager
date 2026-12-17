package de.petanqueturniermanager.spielerdb.ui;

import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.formulex.meldeliste.FormuleXMeldeListeSheetUpdate;
import de.petanqueturniermanager.jedergegenjeden.meldeliste.JGJMeldeListeSheet_Update;
import de.petanqueturniermanager.kaskade.meldeliste.KaskadeMeldeListeSheetUpdate;
import de.petanqueturniermanager.ko.meldeliste.KoMeldeListeSheetUpdate;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterMeldeListeSheetUpdate;
import de.petanqueturniermanager.poule.meldeliste.PouleMeldeListeSheetUpdate;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetUpdate;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_Update;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.SpielerDbUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteZielFactory;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.training.TrainingBefehle;
import de.petanqueturniermanager.training.TrainingStammspielerZiel;
import de.petanqueturniermanager.spielerdb.export.SpielerDbExportLoader;
import de.petanqueturniermanager.spielerdb.vorlage.SheetVorlageAdapter;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.spielerdb.vorlage.SpielerDbVorlageSheet;
import de.petanqueturniermanager.spielerdb.webview.SpielerDbWebViewServer;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.BrowserOeffner;

import java.io.IOException;
import java.net.URI;

/**
 * Bindeglied zwischen {@link de.petanqueturniermanager.comp.ProtocolHandler}
 * und den Spieler-DB-Dialogen. Stellt die DB-Connection her, fängt
 * Connection-Fehler einheitlich (Lock-Hinweis vs. generischer Init-Fehler) ab
 * und öffnet je nach Menüpunkt einen der drei Dialoge.
 */
public final class SpielerDbDispatcher {

    private static final Logger logger = LogManager.getLogger(SpielerDbDispatcher.class);

    private SpielerDbDispatcher() {}

    public static void oeffneSpielerVerwaltung(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        ProcessBox pb = ProcessBox.from();
        boolean warSichtbar = pb.istSichtbar();
        if (warSichtbar) {
            pb.hide();
        }
        try {
            new SpielerSucheDialog(ws.getxContext(),
                    new SpielerRepository(conn.get()),
                    new VereinRepository(conn.get()),
                    new LabelRepository(conn.get()),
                    new VereinsmannschaftRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.error("Spieler-Suche-Dialog fehlgeschlagen", e);
        } finally {
            if (warSichtbar) {
                pb.visibleWennAutomatisch();
            }
        }
    }

    /**
     * Übernahme aus der Spieler-DB. Bei eingeschalteter Mêlée-Anmeldung wählt der Dialog zwischen Mêlée-Anmeldung
     * (vorbelegt, wird bei Bedarf angelegt) und Meldeliste; im Training ist das Ziel das Blatt „Stammspieler“.
     */
    public static void uebernehmenInMeldeliste(WorkingSpreadsheet ws) {
        if (aktivesTurnierSystem(ws) == TurnierSystem.TRAINING) {
            uebernehmenInTraining(ws);
            return;
        }
        XComponentContext ctx = ws.getxContext();
        List<SpielerDbUebernahmeZiel> ziele = MeldelisteZielFactory.fuerSpielerDb(ws);
        if (ziele.isEmpty()) {
            zeigeFehlerKeinZiel(ctx, ws);
            return;
        }
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ctx);
        if (conn.isEmpty()) {
            return;
        }
        TurnierSystem ts = aktivesTurnierSystem(ws);
        ProcessBox pb = ProcessBox.from();
        boolean warSichtbar = pb.istSichtbar();
        if (warSichtbar) {
            pb.hide();
        }
        SpielerSucheDialog dialog = new SpielerSucheDialog(ctx,
                new SpielerRepository(conn.get()),
                new VereinRepository(conn.get()),
                new LabelRepository(conn.get()),
                new VereinsmannschaftRepository(conn.get()),
                ziele, neu -> aktiviereZielSheet(ws, neu));
        try (var _ = BlattschutzManager.get().scopeFuer(ts, ws)) {
            if (ziele.stream().anyMatch(SpielerDbUebernahmeZiel::istMeleeAnmeldung)) {
                MeldelisteZielFactory.stelleMeleeAnmeldungBereit(ws);
            }
            aktiviereZielSheet(ws, ziele.getFirst());
            dialog.zeigen();
            // Mêlée-Anmeldung synchron im Scope neu aufbauen (Nummern, Formate) – noch vor dem Meldeliste-Lauf,
            // der als eigener SheetRunner startet.
            if (dialog.getArtenMitUebernahme().contains(SpielerDbUebernahmeZiel.Art.MELEE_ANMELDUNG)) {
                MeldelisteZielFactory.aktualisiereMeleeAnmeldung(ws);
            }
        } catch (com.sun.star.uno.Exception | GenerateException e) {
            logger.error("Spieler-Suche-Dialog fehlgeschlagen", e);
            zeigeFehler(ctx, e);
        } finally {
            if (warSichtbar) {
                pb.visibleWennAutomatisch();
            }
        }
        // Nach Dialog-Schließen (Scope geschlossen, ProcessBox wiederhergestellt):
        // wurden Spieler in die Meldeliste übernommen, vergibt der Aktualisieren-Lauf die Team-Nr.
        if (dialog.getArtenMitUebernahme().contains(SpielerDbUebernahmeZiel.Art.MELDELISTE)) {
            starteMeldelisteUpdate(ws, ts);
        }
    }

    /**
     * Training: Der Dialog merkt Spieler nur vor (einzeln oder als ganze Mannschaft); nach dem Schließen trägt ein
     * Training-SheetRunner sie in einem Rutsch in die Stammspieler ein.
     */
    private static void uebernehmenInTraining(WorkingSpreadsheet ws) {
        XComponentContext ctx = ws.getxContext();
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ctx);
        if (conn.isEmpty()) {
            return;
        }
        TrainingStammspielerZiel ziel = TrainingStammspielerZiel.fuer(ws);
        ProcessBox pb = ProcessBox.from();
        boolean warSichtbar = pb.istSichtbar();
        if (warSichtbar) {
            pb.hide();
        }
        try {
            new SpielerSucheDialog(ctx,
                    new SpielerRepository(conn.get()),
                    new VereinRepository(conn.get()),
                    new LabelRepository(conn.get()),
                    new VereinsmannschaftRepository(conn.get()),
                    List.of(new SpielerDbUebernahmeZiel(SpielerDbUebernahmeZiel.Art.TRAINING_STAMMSPIELER, ziel)),
                    neu -> { /* nur ein Ziel */ }).zeigen();
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Spieler-Suche-Dialog (Training) fehlgeschlagen", e);
            zeigeFehler(ctx, e);
            return;
        } finally {
            if (warSichtbar) {
                pb.visibleWennAutomatisch();
            }
        }
        if (ziel.vorgemerkt().isEmpty()) {
            return;
        }
        try {
            TrainingBefehle.spielerDbUebernehmen(ws, ziel.vorgemerkt());
        } catch (GenerateException e) {
            logger.error("Übernahme in die Stammspieler fehlgeschlagen", e);
            zeigeFehler(ctx, e);
        }
    }

    /**
     * Startet den system-passenden "Meldeliste aktualisieren"-Lauf als {@link SheetRunner}
     * (asynchron, eigener Thread, eigener Blattschutz-Scope) — analog zum Menü-Dispatch in
     * {@code ProtocolHandler}. LIGA/KEIN sind nicht erreichbar, da
     * {@link MeldelisteZielFactory#fuerAktivesSheet} dafür kein Ziel liefert; der Zweig bleibt
     * defensiv ohne Aktion.
     */
    private static void starteMeldelisteUpdate(WorkingSpreadsheet ws, TurnierSystem ts) {
        try {
            SheetRunner runner = switch (ts) {
                case SUPERMELEE -> new MeldeListeSheet_Update(ws).testTurnierSystem(TurnierSystem.SUPERMELEE);
                case SCHWEIZER -> new SchweizerMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.SCHWEIZER);
                case FORMULEX -> new FormuleXMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.FORMULEX);
                case KO -> new KoMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.KO).backUpDocument();
                case JGJ -> new JGJMeldeListeSheet_Update(ws).testTurnierSystem(TurnierSystem.JGJ).backUpDocument();
                case MAASTRICHTER -> new MaastrichterMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.MAASTRICHTER).backUpDocument();
                case KASKADE -> new KaskadeMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.KASKADE).backUpDocument();
                case POULE -> new PouleMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.POULE).backUpDocument();
                case TRIPTETE -> new de.petanqueturniermanager.triptete.meldeliste.TripTeteMeldeListeSheetUpdate(ws).testTurnierSystem(TurnierSystem.TRIPTETE).backUpDocument();
                case LIGA, KEIN, TRAINING -> null;
            };
            if (runner != null) {
                runner.start();
            }
        } catch (GenerateException e) {
            logger.error("Meldeliste-Aktualisieren nach Spieler-Übernahme fehlgeschlagen", e);
        }
    }

    /** Abgleich mit der Spieler-DB; bei eingeschalteter Mêlée-Anmeldung wählt der Dialog die Liste. */
    public static void abgleichMitMeldeliste(WorkingSpreadsheet ws) {
        XComponentContext ctx = ws.getxContext();
        List<SpielerDbUebernahmeZiel> ziele = MeldelisteZielFactory.fuerSpielerDb(ws);
        if (ziele.isEmpty()) {
            zeigeFehlerKeinZiel(ctx, ws);
            return;
        }
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ctx);
        if (conn.isEmpty()) {
            return;
        }
        ProcessBox pb = ProcessBox.from();
        boolean warSichtbar = pb.istSichtbar();
        if (warSichtbar) {
            pb.hide();
        }
        try (var _ = BlattschutzManager.get().scopeFuer(aktivesTurnierSystem(ws), ws)) {
            new SpielerDbAbgleichDialog(ctx,
                    new SpielerRepository(conn.get()),
                    new VereinRepository(conn.get()),
                    ziele,
                    new LabelRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.error("Spieler-DB-Abgleich-Dialog fehlgeschlagen", e);
        } finally {
            if (warSichtbar) {
                pb.visibleWennAutomatisch();
            }
        }
    }

    public static void vorlageErstellen(WorkingSpreadsheet ws) {
        XComponentContext ctx = ws.getxContext();
        try (var _ = BlattschutzManager.get().scopeFuer(aktivesTurnierSystem(ws), ws)) {
            SpielerDbVorlageSheet.bereitstellen(ws);
        } catch (GenerateException | RuntimeException e) {
            logger.error("Vorlage-Sheet konnte nicht angelegt werden", e);
            MessageBox.from(ctx, MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("spielerdb.fehler.titel"))
                    .message(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())
                    .show();
        }
    }

    public static void abgleichMitVorlage(WorkingSpreadsheet ws) {
        XComponentContext ctx = ws.getxContext();
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ctx);
        if (conn.isEmpty()) {
            return;
        }
        SheetVorlageAdapter quelle = new SheetVorlageAdapter(ws);
        // Eager-Probe: Sheet-Existenz und Header-Validierung VOR Dialog-Öffnung,
        // damit Fehlermeldungen als saubere MessageBox erscheinen statt als
        // leerer Dialog mit „0 Spieler gefunden".
        try {
            quelle.leseAlleSpielerRoh();
        } catch (SheetVorlageAdapter.VorlageNichtVerfuegbarException e) {
            MessageBox.from(ctx, MessageBoxTypeEnum.WARN_OK)
                    .caption(I18n.get("spielerdb.menu.toplevel"))
                    .message(e.getMessage())
                    .show();
            return;
        }

        ProcessBox pb = ProcessBox.from();
        boolean warSichtbar = pb.istSichtbar();
        if (warSichtbar) {
            pb.hide();
        }
        try (var _ = BlattschutzManager.get().scopeFuer(aktivesTurnierSystem(ws), ws)) {
            new SpielerDbAbgleichDialog(ctx,
                    new SpielerRepository(conn.get()),
                    new VereinRepository(conn.get()),
                    quelle, quelle,
                    new LabelRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.error("Spieler-DB-Abgleich-Dialog (Vorlage) fehlgeschlagen", e);
        } finally {
            if (warSichtbar) {
                pb.visibleWennAutomatisch();
            }
        }
    }

    public static void oeffneVereinsVerwaltung(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        try {
            new VereinVerwaltenDialog(ws.getxContext(),
                    new VereinRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Verein-Verwalten-Dialog fehlgeschlagen", e);
        }
    }

    public static void oeffneMannschaftsVerwaltung(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        try {
            new VereinsmannschaftVerwaltenDialog(ws.getxContext(),
                    new VereinRepository(conn.get()),
                    new VereinsmannschaftRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Vereinsmannschaft-Verwalten-Dialog fehlgeschlagen", e);
        }
    }

    public static void exportSpielerDb(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        try {
            SpielerDbExportLoader exportLoader = new SpielerDbExportLoader(
                    new SpielerRepository(conn.get()),
                    new VereinRepository(conn.get()),
                    new LabelRepository(conn.get()),
                    new VereinsmannschaftRepository(conn.get()));
            new SpielerDbExportDialog(ws.getxContext(), exportLoader, conn.get()).zeigen();
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.error("Spieler-DB-Export-Dialog fehlgeschlagen", e);
        }
    }

    public static void importSpielerDb(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        try {
            new SpielerDbImportDialog(ws.getxContext(), conn.get()).zeigen();
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.error("Spieler-DB-Import-Dialog fehlgeschlagen", e);
        }
    }

    /**
     * Startet (idempotent) den lokalen Web-Viewer und öffnet ihn im Standard-Browser.
     * Server bindet stets auf {@code 127.0.0.1} mit dynamisch vergebenem Port.
     */
    public static void zeigeWebView(WorkingSpreadsheet ws) {
        XComponentContext ctx = ws.getxContext();
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ctx);
        if (conn.isEmpty()) {
            return;
        }
        URI url;
        try {
            url = SpielerDbWebViewServer.starteOderHole(conn.get());
        } catch (SpielerDbException e) {
            logger.error("Web-Viewer konnte nicht gestartet werden", e);
            MessageBox.from(ctx, MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("spielerdb.fehler.titel"))
                    .message(I18n.get("spielerdb.webview.fehler.start",
                            e.getMessage() == null ? "" : e.getMessage()))
                    .show();
            return;
        }
        oeffneImBrowser(ctx, url);
    }

    private static void oeffneImBrowser(XComponentContext ctx, URI url) {
        try {
            BrowserOeffner.oeffne(url);
        } catch (IOException e) {
            logger.warn("Browser konnte nicht geöffnet werden", e);
            MessageBox.from(ctx, MessageBoxTypeEnum.INFO_OK)
                    .caption(I18n.get("spielerdb.menu.toplevel"))
                    .message(I18n.get("spielerdb.webview.url_kopieren", url.toString()))
                    .show();
        }
    }

    public static void oeffneLabelVerwaltung(WorkingSpreadsheet ws) {
        Optional<SpielerDbConnection> conn = oeffneOderMelde(ws.getxContext());
        if (conn.isEmpty()) {
            return;
        }
        try {
            new LabelVerwaltenDialog(ws.getxContext(),
                    new LabelRepository(conn.get())).zeigen();
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Label-Verwalten-Dialog fehlgeschlagen", e);
        }
    }

    /**
     * Zeigt die passende Fehlermeldung, wenn {@link MeldelisteZielFactory#fuerAktivesSheet}
     * kein Ziel liefern konnte: Bei einem erkannten, aber nicht unterstützten
     * Turniersystem (z.&nbsp;B. Liga) wird der Systemname genannt; sonst der
     * generische „keine Meldeliste"-Hinweis.
     */
    private static void zeigeFehlerKeinZiel(XComponentContext ctx, WorkingSpreadsheet ws) {
        Optional<TurnierSystem> nichtUnterstuetzt = MeldelisteZielFactory.nichtUnterstuetztesSystem(ws);
        Optional<TurnierSystem> formationNichtUnterstuetzt = MeldelisteZielFactory.formationNichtUnterstuetzt(ws);
        String text;
        if (nichtUnterstuetzt.isPresent()) {
            text = I18n.get("spielerdb.fehler.system_nicht_unterstuetzt", nichtUnterstuetzt.get().getBezeichnung());
        } else if (formationNichtUnterstuetzt.isPresent()) {
            text = I18n.get("spielerdb.fehler.formation_nicht_unterstuetzt");
        } else {
            text = I18n.get("spielerdb.fehler.keine_meldeliste");
        }
        MessageBox.from(ctx, MessageBoxTypeEnum.WARN_OK)
                .caption(I18n.get("spielerdb.menu.toplevel"))
                .message(text)
                .show();
    }

    /**
     * Zeigt das Blatt des Ziels im Vordergrund, damit der Anwender beim Übernehmen den Schreibkontext sieht. Fehler
     * werden nur geloggt — die Aktivierung ist UX-Komfort und darf den Dialog-Workflow nicht blockieren.
     */
    private static void aktiviereZielSheet(WorkingSpreadsheet ws, SpielerDbUebernahmeZiel ziel) {
        try {
            SheetHelper sh = new SheetHelper(ws);
            Optional<XSpreadsheet> blatt = ziel.istMeleeAnmeldung()
                    ? MeldelisteZielFactory.meleeAnmeldungsBlatt(ws)
                    : Optional.ofNullable(sh.findByName(SheetNamen.meldeliste()));
            blatt.ifPresent(sh::setActiveSheet);
        } catch (RuntimeException e) {
            logger.warn("Ziel-Sheet der Spieler-Übernahme konnte nicht aktiviert werden", e);
        }
    }

    private static void zeigeFehler(XComponentContext ctx, Exception e) {
        MessageBox.from(ctx, MessageBoxTypeEnum.ERROR_OK)
                .caption(I18n.get("spielerdb.fehler.titel"))
                .message(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())
                .show();
    }

    private static TurnierSystem aktivesTurnierSystem(WorkingSpreadsheet ws) {
        return new DocumentPropertiesHelper(ws).getTurnierSystemAusDocument();
    }

    private static Optional<SpielerDbConnection> oeffneOderMelde(XComponentContext ctx) {
        try {
            return Optional.of(SpielerDbConnection.getInstance());
        } catch (SpielerDbException e) {
            logger.error("Spieler-DB konnte nicht geöffnet werden", e);
            String text = e.istLockFehler()
                    ? I18n.get("spielerdb.fehler.db_locked")
                    : I18n.get("spielerdb.fehler.dbinit",
                            e.getMessage() == null ? "" : e.getMessage());
            MessageBox.from(ctx, MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("spielerdb.fehler.titel"))
                    .message(text)
                    .show();
            return Optional.empty();
        } catch (RuntimeException | LinkageError e) {
            // LinkageError: schützt vor stillem JVM-Tod bei künftigen
            // Classloader-Konflikten (vgl. HSQLDB-Shading, build.gradle).
            logger.error("Spieler-DB: unerwarteter Fehler beim Initialisieren", e);
            MessageBox.from(ctx, MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("spielerdb.fehler.titel"))
                    .message(I18n.get("spielerdb.fehler.dbinit",
                            e.getClass().getSimpleName() + ": " + e.getMessage()))
                    .show();
            return Optional.empty();
        }
    }
}
