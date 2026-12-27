package de.petanqueturniermanager.spielerdb.export;

import java.util.Set;

/**
 * Logische Einheit, die exportiert werden kann. Vereinsmannschaften samt
 * Zuordnung der Spieler gehören zu {@link #VEREINE}: Ohne ihren Verein sind sie
 * nicht eindeutig, sie werden daher immer mit den Vereinen geschrieben und
 * gelesen. {@link #VEREINSDATEN} (Kontakt, Farbe, Bahnen, Logo) ist wählbar, wirkt
 * aber nur zusammen mit {@link #VEREINE}. {@link #SPIELER_LABELS} ist
 * die Junction-Tabelle Spieler↔Label und wird vom Loader automatisch ergänzt,
 * sobald sowohl {@link #SPIELER} als auch {@link #LABELS} im Scope liegen —
 * der Dialog blendet diesen Eintrag daher nicht separat ein. Trotzdem ist die
 * Relation hier first-class, damit Loader, Exporter und ein späterer Importer
 * sie explizit behandeln können.
 */
public enum ExportEntity {
    SPIELER,
    VEREINE,
    VEREINSDATEN,
    LABELS,
    SPIELER_LABELS;

    /** Gehören die Vereinsdaten zum Umfang? Ohne ihre Vereine wären sie nicht zuzuordnen. */
    public static boolean mitVereinsdaten(Set<ExportEntity> umfang) {
        return umfang.contains(VEREINE) && umfang.contains(VEREINSDATEN);
    }
}
