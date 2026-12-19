package de.petanqueturniermanager.spielerdb.importer;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Nicht-fataler Hinweis aus der Import-Pipeline. Wird gesammelt und am Ende
 * dem Anwender präsentiert (zusätzlich zu den Counts pro Entity); der Text ist
 * daher übersetzt ({@link I18n}).
 */
public record ImportWarnung(String text) {

    /** Übersetzte Warnung zum Schlüssel {@code spielerdb.import.warnung.<schluessel>}. */
    static ImportWarnung von(String schluessel, Object... args) {
        return new ImportWarnung(I18n.get("spielerdb.import.warnung." + schluessel, args));
    }

    /** „Zeile n: “ für Quellen mit Zeilennummern (CSV, Calc), sonst leer. */
    static String zeilenPraefix(@Nullable Integer quellZeile) {
        return quellZeile == null ? "" : herkunftZeile(quellZeile) + ": ";
    }

    /** „Zeile n“ als Herkunftsangabe einer Meldung. */
    static String herkunftZeile(int quellZeile) {
        return I18n.get("spielerdb.import.herkunft.zeile", quellZeile);
    }
}
