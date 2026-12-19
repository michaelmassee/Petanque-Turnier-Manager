package de.petanqueturniermanager.spielerdb.importer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;

/**
 * Ergebnis der Validierungs-Stufe: Pflichtfelder garantiert, Junction-Refs
 * konsistent (oder bereits ausgefiltert mit Warnung). Wird vom Importer
 * konsumiert.
 */
public record ValidierteDaten(
        List<ValSpieler> spieler,
        List<ValVerein> vereine,
        List<ValLabel> labels,
        List<ValSpielerLabel> spielerLabels,
        List<ValMannschaft> mannschaften,
        List<ValSpielerMannschaft> spielerMannschaften,
        VereinsdatenBestand vereinsdaten,
        List<ImportWarnung> warnungen) {

    public ValidierteDaten {
        spieler = List.copyOf(spieler);
        vereine = List.copyOf(vereine);
        labels = List.copyOf(labels);
        spielerLabels = List.copyOf(spielerLabels);
        mannschaften = List.copyOf(mannschaften);
        spielerMannschaften = List.copyOf(spielerMannschaften);
        warnungen = List.copyOf(warnungen);
    }

    /**
     * {@code altNr} ist die NR aus der Import-Datei, nur für Junction-Auflösung.
     * {@code quellZeile} ist die 1-basierte Zeilennummer in der Quell-Datei (für
     * Warnungs-Texte), {@code null} wenn die Quelle keinen Zeilenkontext hat.
     */
    public record ValSpieler(
            @Nullable Integer altNr,
            String vorname,
            String nachname,
            @Nullable Integer altVereinNr,
            @Nullable String vereinName,
            @Nullable String lizenznr,
            @Nullable Integer quellZeile) {

        /** Convenience-Konstruktor für Quellen ohne Datei-Zeilenkontext. */
        public ValSpieler(@Nullable Integer altNr, String vorname, String nachname,
                @Nullable Integer altVereinNr, @Nullable String vereinName,
                @Nullable String lizenznr) {
            this(altNr, vorname, nachname, altVereinNr, vereinName, lizenznr, null);
        }
    }

    public record ValVerein(@Nullable Integer altNr, String name) { }

    public record ValLabel(@Nullable Integer altNr, String name) { }

    public record ValSpielerLabel(int altSpielerNr, int altLabelNr) { }

    /** Vereinsmannschaft mit alter NR und alter Vereins-NR aus der Datei. */
    public record ValMannschaft(@Nullable Integer altNr, int altVereinNr, String name) { }

    /** {@code altMannschaftNr == null}: Spieler ist in der Quelle ausdrücklich ohne Mannschaft. */
    public record ValSpielerMannschaft(int altSpielerNr, @Nullable Integer altMannschaftNr) { }
}
