package de.petanqueturniermanager.spielerdb.importer;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.SpielerDbException;

/**
 * Fataler Fehler beim Lesen einer Import-Quelle (CSV, JSON, ODS). Der Text erreicht den Anwender über
 * „Import fehlgeschlagen: …“ und ist daher übersetzt ({@link I18n}, Schlüssel
 * {@code spielerdb.import.lesefehler.<schluessel>}).
 */
final class ImportLesefehler {

    private ImportLesefehler() {
    }

    /** Übersetzter Lesefehler ohne Ursache. */
    static SpielerDbException von(String schluessel, Object... args) {
        return new SpielerDbException(text(schluessel, args));
    }

    /** Übersetzter Lesefehler mit technischer Ursache (für das Log). */
    static SpielerDbException mitUrsache(Throwable ursache, String schluessel, Object... args) {
        return new SpielerDbException(text(schluessel, args), ursache);
    }

    private static String text(String schluessel, Object... args) {
        return I18n.get("spielerdb.import.lesefehler." + schluessel, args);
    }
}
