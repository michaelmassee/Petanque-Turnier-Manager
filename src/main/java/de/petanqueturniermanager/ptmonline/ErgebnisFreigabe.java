/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.Arrays;
import java.util.Optional;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Wann ein von Spielern in der Live-Ansicht gemeldetes Ergebnis gilt (E-52, Werte wie {@code resultReportMode} in
 * PTM-Online, E-51). Die Freigabe durch den Gegner läuft komplett online; PTM bekommt nur freigegebene und strittige
 * Meldungen.
 * <ul>
 * <li>{@link #SOFORT}: PTM trägt die Meldung ohne Klick ein, sofern die Partie noch kein Ergebnis hat.</li>
 * <li>{@link #GEGNER}: erst nach Freigabe durch das gegnerische Team, dann wie {@link #SOFORT}; abgelehnt erscheint
 * sie als „Ergebnis strittig“ in der Konfliktliste.</li>
 * <li>{@link #TURNIERLEITUNG}: jede Meldung kommt in die Konfliktliste.</li>
 * </ul>
 */
public enum ErgebnisFreigabe {

    SOFORT("immediate", "ptmonline.ergebnis_freigabe.sofort"),
    GEGNER("opponent", "ptmonline.ergebnis_freigabe.gegner"),
    TURNIERLEITUNG("director", "ptmonline.ergebnis_freigabe.turnierleitung");

    /** Standard für neue Dokumente, wie in PTM-Online. */
    public static final ErgebnisFreigabe STANDARD = SOFORT;

    private final String onlineWert;
    private final String bezeichnungSchluessel;

    ErgebnisFreigabe(String onlineWert, String bezeichnungSchluessel) {
        this.onlineWert = onlineWert;
        this.bezeichnungSchluessel = bezeichnungSchluessel;
    }

    /** Wert für {@code resultReportMode} in den Spieleinstellungen. */
    public String onlineWert() {
        return onlineWert;
    }

    public String getBezeichnung() {
        return I18n.get(bezeichnungSchluessel);
    }

    /** Schlüssel des Eintrags in der Property (Enum-Name). */
    public String getKey() {
        return name();
    }

    static Optional<ErgebnisFreigabe> ausKey(String key) {
        return Arrays.stream(values()).filter(freigabe -> freigabe.name().equalsIgnoreCase(key)).findFirst();
    }

    /**
     * Modus des Dokuments. Liest nur: Eine fehlende Property wird nicht angelegt (läuft auch im Hintergrund). Ältere
     * Dokumente kennen nur den Schalter {@link BasePropertiesSpalte#KONFIG_PROP_PTMONLINE_ERGEBNISSE_PRUEFEN}:
     * eingeschaltet gilt {@link #TURNIERLEITUNG}, sonst {@link #SOFORT} – so wie PTM bisher eingetragen hat.
     */
    public static ErgebnisFreigabe ausDokument(WorkingSpreadsheet ws) {
        return DocumentPropertiesHelper.nurLesend(() -> aus(new DocumentPropertiesHelper(ws)));
    }

    static ErgebnisFreigabe aus(DocumentPropertiesHelper properties) {
        return aus(properties.getStringProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE, ""),
                properties.getBooleanProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNISSE_PRUEFEN, false));
    }

    /**
     * @param gespeichert          Wert der Auswahl, leer wenn nicht gesetzt
     * @param turnierleitungPrueft Wert des älteren Schalters
     */
    static ErgebnisFreigabe aus(String gespeichert, boolean turnierleitungPrueft) {
        return ausKey(gespeichert).orElse(turnierleitungPrueft ? TURNIERLEITUNG : SOFORT);
    }

    /**
     * Übernimmt den alten Schalter einmalig in die Auswahl, bevor deren Standardwert ins Dokument geschrieben wird –
     * sonst würde aus „Turnierleitung prüft“ still „sofort“. Ohne alten Schalter geschieht nichts.
     */
    public static void migriereAltenSchalter(DocumentPropertiesHelper properties) {
        if (properties.hatProperty(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNISSE_PRUEFEN)) {
            properties.initStringPropertyIfAbsent(BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE,
                    aus(properties).getKey());
        }
    }
}
