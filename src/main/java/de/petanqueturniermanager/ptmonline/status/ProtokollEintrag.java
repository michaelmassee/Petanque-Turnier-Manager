/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import java.time.Instant;

/**
 * Ein Eintrag im Aktivitätsprotokoll eines Dokuments.
 *
 * @param zeitpunkt letztes Auftreten (bei zusammengefassten Einträgen das jüngste)
 * @param text      fertig übersetzter Text
 * @param fehler    {@code true} für Störungen und Fehlschläge
 */
public record ProtokollEintrag(Instant zeitpunkt, String text, boolean fehler) {

    /** Derselbe Eintrag, erneut aufgetreten. */
    ProtokollEintrag erneut(Instant neuerZeitpunkt) {
        return new ProtokollEintrag(neuerZeitpunkt, text, fehler);
    }
}
