/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.live;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;

/**
 * Liest Spielrunden im Team-Layout „Bahn | (Anwurf) | Team A | Team B | Ergebnis A | Ergebnis B“ (Schweizer,
 * Formule X, Maastrichter-Vorrunden): ein Blatt je Runde, eine Partie je Zeile, Team B leer = Freilos. Gelesen wird
 * ab Runde 1, bis ein Rundenblatt fehlt.
 */
final class TeamSpielrundenLeser {

    /**
     * Spalten des Rundenblatts.
     *
     * @param anwurf Spalte mit dem Anwurf „A“/„B“, {@link #KEIN_ANWURF} bei Layouts ohne Anwurf-Spalte
     */
    record Layout(int bahn, int anwurf, int teamA, int teamB, int ergebnisA, int ergebnisB) {

        static final int KEIN_ANWURF = -1;

        /** „Bahn | Team A | Team B | Ergebnis A | Ergebnis B“ ohne Anwurf-Spalte (Formule X). */
        static Layout ohneAnwurf(int bahn) {
            return new Layout(bahn, KEIN_ANWURF, bahn + 1, bahn + 2, bahn + 3, bahn + 4);
        }

        boolean mitAnwurf() {
            return anwurf != KEIN_ANWURF;
        }
    }

    private final WorkingSpreadsheet ws;
    private final Layout layout;
    private final IntFunction<String> schluessel;
    private final IntFunction<String> fallbackName;
    private final int ersteDatenZeile;
    private final boolean mitBahn;

    /**
     * @param schluessel      Metadaten-Schlüssel des Rundenblatts je Rundennummer
     * @param fallbackName    Blattname je Rundennummer für Dokumente ohne Metadaten
     * @param ersteDatenZeile erste Partie-Zeile (0-basiert)
     * @param mitBahn         {@code true}, wenn die erste Spalte Spielbahnen enthält (sonst laufende Nummer)
     */
    TeamSpielrundenLeser(WorkingSpreadsheet ws, Layout layout, IntFunction<String> schluessel,
            IntFunction<String> fallbackName, int ersteDatenZeile, boolean mitBahn) {
        this.ws = ws;
        this.layout = layout;
        this.schluessel = schluessel;
        this.fallbackName = fallbackName;
        this.ersteDatenZeile = ersteDatenZeile;
        this.mitBahn = mitBahn;
    }

    /** @return Partien je Runde, in Rundenreihenfolge */
    List<List<LivePartie>> leseRunden() throws GenerateException {
        List<List<LivePartie>> runden = new ArrayList<>();
        for (int nr = 1; nr <= LiveBlattLeser.MAX_RUNDEN; nr++) {
            SheetRunner.testDoCancelTask();
            String blattSchluessel = schluessel.apply(nr);
            String blattName = fallbackName.apply(nr);
            XSpreadsheet blatt = LiveBlattLeser.blatt(ws, blattSchluessel, blattName);
            if (blatt == null) {
                break;
            }
            runden.add(lesePartien(LiveBlattLeser.datenzeilen(ws, blatt, ersteDatenZeile, layout.ergebnisB()),
                    zeile -> ErgebnisOrt.inZeile(blattSchluessel, blattName, zeile, layout.ergebnisA())));
        }
        return runden;
    }

    private List<LivePartie> lesePartien(LiveZellbereich zellen, IntFunction<ErgebnisOrt> ergebnisOrt) {
        List<LivePartie> partien = new ArrayList<>();
        for (int zeile = zellen.ersteZeile(); zeile <= zellen.letzteZeile(); zeile++) {
            int teamA = zellen.teamNr(layout.teamA(), zeile);
            if (teamA <= 0) {
                break;
            }
            String bahn = mitBahn ? zellen.text(layout.bahn(), zeile) : null;
            int teamB = zellen.teamNr(layout.teamB(), zeile);
            Integer punkteA = zellen.punkte(layout.ergebnisA(), zeile);
            Integer punkteB = zellen.punkte(layout.ergebnisB(), zeile);
            partien.add(teamB <= 0 ? LivePartie.freilos(teamA, punkteA, punkteB, bahn, null)
                    : LivePartie.teams(teamA, teamB, punkteA, punkteB, bahn, null)
                            .mitErgebnisOrt(ergebnisOrt.apply(zeile))
                            .mitAnwurf(layout.mitAnwurf() ? zellen.text(layout.anwurf(), zeile) : null));
        }
        return partien;
    }
}
