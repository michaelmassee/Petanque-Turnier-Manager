/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.dto;

import java.util.List;

/**
 * Antwort auf {@code GET …/result-reports}: ob Spieler Ergebnisse melden dürfen, der Turnierstatus und die offenen
 * Meldungen (leer, solange die Ergebnismeldung abgeschaltet ist). {@code awaitingOpponentCount}: Meldungen, die noch
 * auf die Freigabe durch den Gegner warten (E-52); PTM bekommt sie nicht als Fall, fragt aber vor der nächsten
 * Spielrunde nach.
 */
public record ErgebnismeldungenDto(boolean enabled, String status, List<ErgebnismeldungDto> reports,
        int awaitingOpponentCount) {

    public ErgebnismeldungenDto(boolean enabled, String status, List<ErgebnismeldungDto> reports) {
        this(enabled, status, reports, 0);
    }

    public ErgebnismeldungenDto {
        status = status == null ? "" : status;
        reports = reports == null ? List.of() : List.copyOf(reports);
    }

    /** Nur dann lohnt sich das regelmäßige Abholen: Meldung eingeschaltet und Turnier läuft. */
    public boolean istAktiv() {
        return enabled && "running".equals(status);
    }
}
