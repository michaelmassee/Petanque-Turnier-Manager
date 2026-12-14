/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.live;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Eine Partie einer Spielrunde, wie sie das Turnierdokument führt.
 *
 * @param teamA       lokale Nummern der Seite A: Team-Nr (Formée/Mêlée-Team) bzw. Spieler-Nummern (Supermelee)
 * @param teamB       wie {@code teamA}; leer = Freilos
 * @param punkteA     eingetragene Punkte der Seite A, {@code null} = noch kein Ergebnis
 * @param punkteB     eingetragene Punkte der Seite B, {@code null} = noch kein Ergebnis
 * @param bahn        Spielbahn, {@code null} wenn das Turnier keine Bahnen führt
 * @param stufe       Anzeige über der Partie (z.&nbsp;B. „Halbfinale“, „Poule 3“), {@code null} wenn nicht nötig
 * @param ergebnisOrt Zellen des Ergebnisses, {@code null} wo eine gemeldete Partie nicht direkt eingetragen werden
 *                    kann (Turnierbaum, Poule, Kaskade, Trip-Tête)
 * @param teamNummern {@code true}, wenn jede Seite genau eine Team-Nr der Meldeliste ist; bei Spielerlisten
 *                    (Supermelee) gibt es keine Teamnummer
 * @param anwurf      ausgewürfelter Anwurf „A“/„B“, {@code null} ohne Auslosung und beim Freilos
 */
public record LivePartie(List<Integer> teamA, List<Integer> teamB, @Nullable Integer punkteA,
        @Nullable Integer punkteB, @Nullable String bahn, @Nullable String stufe, @Nullable ErgebnisOrt ergebnisOrt,
        boolean teamNummern, @Nullable String anwurf) {

    public LivePartie {
        teamA = List.copyOf(teamA);
        teamB = List.copyOf(teamB);
    }

    /** Partie zweier Spielerlisten (Supermelee) ohne bekannten Ergebnisort und ohne Teamnummern. */
    public LivePartie(List<Integer> teamA, List<Integer> teamB, @Nullable Integer punkteA, @Nullable Integer punkteB,
            @Nullable String bahn, @Nullable String stufe) {
        this(teamA, teamB, punkteA, punkteB, bahn, stufe, null, false, null);
    }

    /** Partie zweier Teams mit je einer Team-Nr. */
    public static LivePartie teams(int teamA, int teamB, @Nullable Integer punkteA, @Nullable Integer punkteB,
            @Nullable String bahn, @Nullable String stufe) {
        return new LivePartie(List.of(teamA), List.of(teamB), punkteA, punkteB, bahn, stufe, null, true, null);
    }

    /** Freilos für ein Team, ohne Ergebnis im Blatt. */
    public static LivePartie freilos(int team, @Nullable String bahn, @Nullable String stufe) {
        return freilos(team, null, null, bahn, stufe);
    }

    /** Freilos für ein Team mit der Wertung, die das Blatt für das Freilos einträgt (z.&nbsp;B. 13:7). */
    public static LivePartie freilos(int team, @Nullable Integer punkteA, @Nullable Integer punkteB,
            @Nullable String bahn, @Nullable String stufe) {
        return new LivePartie(List.of(team), List.of(), punkteA, punkteB, bahn, stufe, null, true, null);
    }

    public boolean istFreilos() {
        return teamB.isEmpty();
    }

    /** Team-Nr der Seite A aus der Meldeliste, {@code null} bei Spielerlisten. */
    public @Nullable Integer teamNummerA() {
        return teamNummer(teamA);
    }

    /** Team-Nr der Seite B aus der Meldeliste, {@code null} bei Spielerlisten und beim Freilos. */
    public @Nullable Integer teamNummerB() {
        return teamNummer(teamB);
    }

    private @Nullable Integer teamNummer(List<Integer> seite) {
        return teamNummern && seite.size() == 1 ? seite.getFirst() : null;
    }

    /** Dieselbe Partie mit den Zellen ihres Ergebnisses. */
    public LivePartie mitErgebnisOrt(ErgebnisOrt ort) {
        return new LivePartie(teamA, teamB, punkteA, punkteB, bahn, stufe, ort, teamNummern, anwurf);
    }

    /** Dieselbe Partie mit einer anderen Anzeige über der Partie. */
    public LivePartie mitStufe(@Nullable String andereStufe) {
        return new LivePartie(teamA, teamB, punkteA, punkteB, bahn, andereStufe, ergebnisOrt, teamNummern, anwurf);
    }

    /** Dieselbe Partie mit dem ausgewürfelten Anwurf; ein leerer Text zählt als kein Anwurf. */
    public LivePartie mitAnwurf(@Nullable String kennung) {
        String wert = kennung == null || kennung.isBlank() ? null : kennung.strip();
        return new LivePartie(teamA, teamB, punkteA, punkteB, bahn, stufe, ergebnisOrt, teamNummern, wert);
    }
}
