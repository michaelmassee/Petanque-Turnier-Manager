package de.petanqueturniermanager.spielerdb;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Stammdaten eines Spielers. {@code nr} ist {@code null} für noch nicht
 * persistierte Datensätze. {@code vereinNr}, {@code lizenznr} und
 * {@code mannschaftNr} sind optional; {@code labelNrs} ist die Liste
 * zugewiesener Label-IDs (0..n). Die Mannschaft muss zum Verein des Spielers
 * gehören.
 */
public record SpielerDatensatz(
        @Nullable Integer nr,
        String vorname,
        String nachname,
        @Nullable Integer vereinNr,
        List<Integer> labelNrs,
        @Nullable String lizenznr,
        @Nullable Integer mannschaftNr) {

    public SpielerDatensatz {
        labelNrs = labelNrs == null ? List.of() : List.copyOf(labelNrs);
    }

    /** Neuer Spieler ohne Vereinsmannschaft. */
    public static SpielerDatensatz neu(String vorname, String nachname,
            @Nullable Integer vereinNr, List<Integer> labelNrs, @Nullable String lizenznr) {
        return new SpielerDatensatz(null, vorname, nachname, vereinNr, labelNrs, lizenznr, null);
    }

    /** Kopie mit anderer Vereinsmannschaft ({@code null} = keine). */
    public SpielerDatensatz mitMannschaft(@Nullable Integer neueMannschaftNr) {
        return new SpielerDatensatz(nr, vorname, nachname, vereinNr, labelNrs, lizenznr, neueMannschaftNr);
    }
}
