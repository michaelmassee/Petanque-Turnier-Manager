/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;

import de.petanqueturniermanager.spielerdb.MeldelisteZiel.MeldelisteSchreibException;

/**
 * Ein Übernahme-Ziel, das eine ganze Vereinsmannschaft auf einmal aufnimmt: Es legt die Mannschaft an, falls es sie
 * noch nicht kennt, und ordnet ihr alle Spieler zu. Der Such-Dialog bietet dafür den Button „Ganze Mannschaft
 * übernehmen“ an, sobald im Filter eine Mannschaft gewählt ist.
 */
public interface MannschaftsUebernahmeZiel {

    /**
     * @param mannschaftName Name der Vereinsmannschaft aus der Spieler-DB
     * @param spieler        alle Spieler dieser Mannschaft
     * @return Anzahl übernommener Spieler
     */
    int uebernehmeMannschaft(String mannschaftName, List<SpielerMitVerein> spieler) throws MeldelisteSchreibException;
}
