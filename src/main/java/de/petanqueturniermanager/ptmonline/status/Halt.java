/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import java.util.List;

/**
 * Endgültiger Halt des Versands, bis die Turnierleitung eingreift.
 *
 * @param grund     fertig übersetzter Grund
 * @param abhilfen  was die Turnierleitung dagegen tun kann, in Anzeigereihenfolge; leer, wenn nichts davon hilft
 */
public record Halt(String grund, List<Abhilfe> abhilfen) {

    public Halt {
        abhilfen = List.copyOf(abhilfen);
    }

    /** Halt ohne angebotene Abhilfe. */
    public Halt(String grund) {
        this(grund, List.of());
    }
}
