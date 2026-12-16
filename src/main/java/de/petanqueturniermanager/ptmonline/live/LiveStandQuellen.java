/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.live;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXKonfigurationSheet;
import de.petanqueturniermanager.formulex.rangliste.FormuleXRanglisteSheet;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXAbstractSpielrundeSheet;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.ko.konfiguration.KoKonfigurationSheet;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterKonfigurationSheet;
import de.petanqueturniermanager.maastrichter.rangliste.MaastrichterGruppenSpalteHelper;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerKonfigurationSheet;
import de.petanqueturniermanager.schweizer.rangliste.SchweizerRanglisteSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;

/**
 * Liefert je Turniersystem die Quelle des Live-Stands. KO, Kaskade und Poule übertragen keine Rangliste: dort
 * gibt es keinen durchgehenden Gesamtplatz (PTM-Online zeigt bei KO ebenfalls keine Rangliste).
 */
public final class LiveStandQuellen {

    /** Gemeinsames Layout der Schweizer Spielrunden und der Maastrichter-Vorrunden, mit Anwurf-Spalte. */
    private static final TeamSpielrundenLeser.Layout SCHWEIZER_SPIELRUNDE = new TeamSpielrundenLeser.Layout(
            SchweizerAbstractSpielrundeSheet.BAHN_NR_SPALTE, SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE,
            SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE, SchweizerAbstractSpielrundeSheet.TEAM_B_SPALTE,
            SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE, SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE);

    /** Layout der Formule-X-Spielrunden, mit Anwurf-Spalte. */
    private static final TeamSpielrundenLeser.Layout FORMULEX_SPIELRUNDE = new TeamSpielrundenLeser.Layout(
            FormuleXAbstractSpielrundeSheet.BAHN_NR_SPALTE, FormuleXAbstractSpielrundeSheet.ANWURF_SPALTE,
            FormuleXAbstractSpielrundeSheet.TEAM_A_SPALTE, FormuleXAbstractSpielrundeSheet.TEAM_B_SPALTE,
            FormuleXAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE, FormuleXAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE);

    /** Gemeinsames Layout der Schweizer Rangliste und der Maastrichter-Vorrunden-Rangliste. */
    private static final RanglistenBlattLeser.Spalten SCHWEIZER_LAYOUT = new RanglistenBlattLeser.Spalten(
            SchweizerRanglisteSheet.TEAM_NR_SPALTE, SchweizerRanglisteSheet.PLATZ_SPALTE,
            SchweizerRanglisteSheet.SIEGE_SPALTE, SchweizerRanglisteSheet.PUNKTE_PLUS_SPALTE,
            SchweizerRanglisteSheet.PUNKTE_MINUS_SPALTE)
            .mitBuchholz(SchweizerRanglisteSheet.BHZ_SPALTE, SchweizerRanglisteSheet.FBHZ_SPALTE);

    private static final RanglistenBlattLeser.Spalten SCHWEIZER_RANGLISTE = SCHWEIZER_LAYOUT.mitFreilos(
            SchweizerRanglisteSheet.freilosSpalteNach(SchweizerRanglisteSheet.PUNKTE_DIFF_SPALTE));

    /** Wie die Schweizer Rangliste, dazu die Gruppe der Finalrunde vor der Freilos-Spalte. */
    private static final RanglistenBlattLeser.Spalten MAASTRICHTER_VORRUNDEN_RANGLISTE = SCHWEIZER_LAYOUT
            .mitGruppe(MaastrichterGruppenSpalteHelper.GRUPPE_SPALTE)
            .mitFreilos(SchweizerRanglisteSheet.freilosSpalteNach(MaastrichterGruppenSpalteHelper.GRUPPE_SPALTE));

    private static final RanglistenBlattLeser.Spalten FORMULEX_RANGLISTE = new RanglistenBlattLeser.Spalten(
            FormuleXRanglisteSheet.TEAM_NR_SPALTE, FormuleXRanglisteSheet.PLATZ_SPALTE,
            FormuleXRanglisteSheet.SIEGE_SPALTE, FormuleXRanglisteSheet.PUNKTE_PLUS_SPALTE,
            FormuleXRanglisteSheet.PUNKTE_MINUS_SPALTE)
            .mitFormuleXWertung(FormuleXRanglisteSheet.WERTUNG_SPALTE);

    private LiveStandQuellen() {}

    /**
     * @param spieltagNr Spieltag der Verbindung (nur Supermelee)
     * @return leer, wenn das System keine Live-Ansicht unterstützt
     */
    public static Optional<LiveStandQuelle> fuer(WorkingSpreadsheet ws, TurnierSystem ts,
            @Nullable Integer spieltagNr) {
        return Optional.ofNullable(switch (ts) {
            case SUPERMELEE -> spieltagNr == null ? null : new SupermeleeLiveQuelle(ws, spieltagNr);
            case SCHWEIZER -> () -> schweizer(ws);
            case FORMULEX -> () -> formuleX(ws);
            case MAASTRICHTER -> () -> maastrichter(ws);
            case JGJ -> new JgjLiveQuelle(ws);
            case TRIPTETE -> new TripTeteLiveQuelle(ws);
            case POULE -> new PouleLiveQuelle(ws);
            case KASKADE -> new KaskadeLiveQuelle(ws);
            case KO -> () -> ko(ws);
            case LIGA, KEIN, TRAINING -> null;
        });
    }

    private static LiveTurnierStand schweizer(WorkingSpreadsheet ws) throws GenerateException {
        boolean mitBahn = mitBahn(new SchweizerKonfigurationSheet(ws).getSpielrundeSpielbahn());
        List<List<LivePartie>> runden = new TeamSpielrundenLeser(ws, SCHWEIZER_SPIELRUNDE,
                SheetMetadataHelper::schluesselSchweizerSpielrunde, SheetNamen::spielrunde,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, mitBahn).leseRunden();
        RanglistenBlattLeser rangliste = new RanglistenBlattLeser(SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_RANGLISTE,
                SheetNamen.rangliste(), SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE, SCHWEIZER_RANGLISTE);
        return new LiveTurnierStand(new LiveRundenFolge().anhaengen(runden).runden(), rangliste.lese(ws));
    }

    private static LiveTurnierStand formuleX(WorkingSpreadsheet ws) throws GenerateException {
        boolean mitBahn = mitBahn(new FormuleXKonfigurationSheet(ws).getSpielrundeSpielbahn());
        List<List<LivePartie>> runden = new TeamSpielrundenLeser(ws,
                FORMULEX_SPIELRUNDE,
                SheetMetadataHelper::schluesselFormuleXSpielrunde, SheetNamen::formulexSpielrunde,
                FormuleXAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, mitBahn).leseRunden();
        RanglistenBlattLeser rangliste = new RanglistenBlattLeser(SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE,
                SheetNamen.rangliste(), FormuleXRanglisteSheet.ERSTE_DATEN_ZEILE, FORMULEX_RANGLISTE);
        return new LiveTurnierStand(new LiveRundenFolge().anhaengen(runden).runden(), rangliste.lese(ws));
    }

    /**
     * Vorrunden im Schweizer Layout, danach die gleichzeitig gespielten Finalrunden. Die Endrangliste hat zwei Teile:
     * die Rangliste der Vorrunden und die Sieger der entschiedenen Finalfelder.
     */
    private static LiveTurnierStand maastrichter(WorkingSpreadsheet ws) throws GenerateException {
        MaastrichterKonfigurationSheet konfig = new MaastrichterKonfigurationSheet(ws);
        boolean mitBahn = mitBahn(konfig.getSpielrundeSpielbahn());
        List<List<LivePartie>> vorrunden = new TeamSpielrundenLeser(ws, SCHWEIZER_SPIELRUNDE,
                SheetMetadataHelper::schluesselMaastrichterVorrunde, SheetNamen::maastrichterVorrunde,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, mitBahn).leseRunden();
        List<TurnierbaumLiveLeser.Feld> felder = TurnierbaumLiveLeser.leseFelder(ws,
                SheetMetadataHelper::schluesselMaastrichterFinalrunde, SheetNamen::koFinaleGruppe, konfig);
        List<List<List<LivePartie>>> finalrunden = felder.stream().map(TurnierbaumLiveLeser.Feld::runden).toList();
        List<LiveKoSieger> koSieger = felder.stream().flatMap(feld -> feld.sieger().stream()).toList();
        RanglistenBlattLeser rangliste = new RanglistenBlattLeser(
                SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDEN_RANGLISTE,
                SheetNamen.maastrichterVorrundenRangliste(), SchweizerRanglisteSheet.ERSTE_DATEN_ZEILE,
                MAASTRICHTER_VORRUNDEN_RANGLISTE);
        return new LiveTurnierStand(
                new LiveRundenFolge().anhaengen(vorrunden).parallelAnhaengen(finalrunden).runden(),
                rangliste.lese(ws), koSieger);
    }

    /** Ein einzelner Turnierbaum oder gleichzeitig gespielte Turnierbäume A–H. */
    private static LiveTurnierStand ko(WorkingSpreadsheet ws) {
        KoKonfigurationSheet konfig = new KoKonfigurationSheet(ws);
        List<List<LivePartie>> einzel = TurnierbaumLiveLeser.leseRunden(ws,
                SheetMetadataHelper.schluesselKoTurnierbaum(""), null, TurnierbaumLiveLeser.BahnSpalten.aus(konfig));
        LiveRundenFolge folge = new LiveRundenFolge();
        if (einzel.isEmpty()) {
            folge.parallelAnhaengen(TurnierbaumLiveLeser.leseBaeume(ws, SheetMetadataHelper::schluesselKoTurnierbaum,
                    SheetNamen::koTurnierbaumGruppe, konfig));
        } else {
            folge.anhaengen(einzel);
        }
        return LiveTurnierStand.ohneRangliste(folge.runden());
    }

    private static boolean mitBahn(SpielrundeSpielbahn spielbahn) {
        return spielbahn != SpielrundeSpielbahn.X;
    }
}
