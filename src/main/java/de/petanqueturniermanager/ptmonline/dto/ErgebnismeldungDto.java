/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Offene Ergebnismeldung eines Spielers aus der Live-Ansicht ({@code GET …/result-reports}), die auf die Entscheidung
 * der Turnierleitung im Dokument wartet (E-27, E-28). Die Partie ist über Rundennummer und die Online-IDs ihrer Seiten
 * bestimmt, so wie das Dokument sie übertragen hat.
 *
 * @param scoreA     Punkte von Seite A
 * @param scoreB     Punkte von Seite B
 * @param reportedBy Bezeichnung der meldenden Anmeldung
 * @param state      Zustand nach dem Freigabemodus (E-52): {@code confirmed} gilt (sofort oder vom Gegner
 *                   freigegeben), {@code director} prüft die Turnierleitung, {@code disputed} hat der Gegner
 *                   abgelehnt; {@code null} bei älteren PTM-Online-Versionen
 */
public record ErgebnismeldungDto(String id, int roundNumber, List<String> teamA, List<String> teamB, int scoreA,
        int scoreB, String reportedBy, String createdAt, @Nullable String state) {

    public static final String STATE_CONFIRMED = "confirmed";
    public static final String STATE_DISPUTED = "disputed";

    /** Ohne Zustand, wie von PTM-Online vor E-52 geliefert. */
    public ErgebnismeldungDto(String id, int roundNumber, List<String> teamA, List<String> teamB, int scoreA,
            int scoreB, String reportedBy, String createdAt) {
        this(id, roundNumber, teamA, teamB, scoreA, scoreB, reportedBy, createdAt, null);
    }

    public ErgebnismeldungDto {
        teamA = teamA == null ? List.of() : List.copyOf(teamA);
        teamB = teamB == null ? List.of() : List.copyOf(teamB);
        reportedBy = reportedBy == null ? "" : reportedBy;
        createdAt = createdAt == null ? "" : createdAt;
    }

    /** Vom Gegner abgelehnt: Die Turnierleitung entscheidet (Fall „Ergebnis strittig“). */
    public boolean istStrittig() {
        return STATE_DISPUTED.equals(state);
    }
}
