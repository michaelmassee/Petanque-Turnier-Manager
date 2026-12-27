package de.petanqueturniermanager.spielerdb.importer;

import java.util.List;

import de.petanqueturniermanager.spielerdb.SpielerDbException;

/** Liefert den Text der Blätter eines Calc-Dokuments; trennt {@link CalcRohdatenLeser} von der UNO-API. */
interface CalcBlattQuelle {

    boolean hatBlatt(String name);

    /**
     * Zeilen des Blatts ab der Kopfzeile, wie angezeigt, bis zur ersten vollständig leeren Datenzeile. Jede Zeile hat
     * genau {@code spalten} Einträge, leere Zellen sind leere Texte.
     */
    List<List<String>> leseZeilen(String name, int spalten) throws SpielerDbException;
}
