/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

/** Was die Turnierleitung bei einem {@link Halt} selbst tun kann; die Infoleiste bietet dafür Schaltflächen an. */
public enum Abhilfe {

    /** Die Verbindung des Dokuments zum Online-Turnier trennen. */
    VERBINDUNG_TRENNEN,
    /** Die PTM-Online-Zugangsdaten (API-Schlüssel) prüfen. */
    ZUGANGSDATEN
}
