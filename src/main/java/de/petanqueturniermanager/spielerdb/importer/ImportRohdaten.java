package de.petanqueturniermanager.spielerdb.importer;

import java.util.List;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;

/**
 * Rohe (noch nicht validierte) Daten aus einer Import-Quelle. Alle Felder
 * sind als String/Integer-Boxed eingelesen, damit der Validator klare
 * Fehlermeldungen zu Null/Empty/Leerstring liefern kann.
 *
 * <p>Listen für Entities außerhalb des Scopes bleiben leer (statt null).
 *
 * <p>{@code warnungen} sind Hinweise, die schon beim Lesen anfallen (z. B. ein
 * nicht zuzuordnender Name in Calc); der Validator reicht sie weiter.
 *
 * <p>{@code nr}-Felder sind die <b>alten</b> NRs aus der Import-Datei und
 * werden ausschließlich für die Junction-Auflösung verwendet — niemals als
 * Ziel-IDs in der DB.
 */
public record ImportRohdaten(
        List<RohSpieler> spieler,
        List<RohVerein> vereine,
        List<RohLabel> labels,
        List<RohSpielerLabel> spielerLabels,
        List<RohMannschaft> mannschaften,
        List<RohSpielerMannschaft> spielerMannschaften,
        VereinsdatenBestand vereinsdaten,
        List<ImportWarnung> warnungen) {

    public ImportRohdaten {
        spieler = List.copyOf(spieler);
        vereine = List.copyOf(vereine);
        labels = List.copyOf(labels);
        spielerLabels = List.copyOf(spielerLabels);
        mannschaften = List.copyOf(mannschaften);
        spielerMannschaften = List.copyOf(spielerMannschaften);
        warnungen = List.copyOf(warnungen);
    }

    /** Quellen, deren Reader selbst keine Hinweise liefert (JSON). */
    public ImportRohdaten(List<RohSpieler> spieler, List<RohVerein> vereine, List<RohLabel> labels,
            List<RohSpielerLabel> spielerLabels, List<RohMannschaft> mannschaften,
            List<RohSpielerMannschaft> spielerMannschaften, VereinsdatenBestand vereinsdaten) {
        this(spieler, vereine, labels, spielerLabels, mannschaften, spielerMannschaften, vereinsdaten, List.of());
    }

    /** Quellen ohne Vereinsdaten (JSON älterer Versionen). */
    public ImportRohdaten(List<RohSpieler> spieler, List<RohVerein> vereine, List<RohLabel> labels,
            List<RohSpielerLabel> spielerLabels, List<RohMannschaft> mannschaften,
            List<RohSpielerMannschaft> spielerMannschaften) {
        this(spieler, vereine, labels, spielerLabels, mannschaften, spielerMannschaften, VereinsdatenBestand.LEER);
    }

    /** Quellen ohne Vereinsmannschaften (CSV, JSON älterer Versionen). */
    public ImportRohdaten(List<RohSpieler> spieler, List<RohVerein> vereine, List<RohLabel> labels,
            List<RohSpielerLabel> spielerLabels) {
        this(spieler, vereine, labels, spielerLabels, List.of(), List.of());
    }

    /**
     * Roh-Spieler aus einer Import-Quelle.
     *
     * @param quellZeile 1-basierte Zeilennummer in der Quell-Datei (sofern
     *                   vorhanden — z.B. CSV). Wird in Warnungen verwendet,
     *                   um konkrete Datei-Stellen zu benennen. Quellen ohne
     *                   Zeilenkontext (JSON-Array, Calc-Sheet) liefern
     *                   {@code null}.
     */
    public record RohSpieler(
            @Nullable Integer nr,
            String vorname,
            String nachname,
            @Nullable Integer vereinNr,
            @Nullable String vereinName,
            @Nullable String lizenznr,
            @Nullable Integer quellZeile) {

        /** Convenience-Konstruktor für Quellen ohne Datei-Zeilenkontext. */
        public RohSpieler(@Nullable Integer nr, String vorname, String nachname,
                @Nullable Integer vereinNr, @Nullable String vereinName,
                @Nullable String lizenznr) {
            this(nr, vorname, nachname, vereinNr, vereinName, lizenznr, null);
        }
    }

    public record RohVerein(
            @Nullable Integer nr,
            String name) { }

    public record RohLabel(
            @Nullable Integer nr,
            String name) { }

    public record RohSpielerLabel(int spielerNr, int labelNr) { }

    /** Vereinsmannschaft; {@code vereinNr} ist die alte NR des Vereins in derselben Datei. */
    public record RohMannschaft(
            @Nullable Integer nr,
            @Nullable Integer vereinNr,
            String name) { }

    /**
     * Zuordnung Spieler → Vereinsmannschaft, beide als alte NRs der Datei. {@code mannschaftNr == null} heißt: Der
     * Spieler ist in der Quelle ausdrücklich keiner Mannschaft zugeordnet.
     */
    public record RohSpielerMannschaft(int spielerNr, @Nullable Integer mannschaftNr) { }
}
