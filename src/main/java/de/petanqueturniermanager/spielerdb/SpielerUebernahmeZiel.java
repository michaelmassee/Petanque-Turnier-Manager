/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.List;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel.MeldelisteSchreibException;

/**
 * Was der Übernahme-Dialog der Spieler-DB ({@link de.petanqueturniermanager.spielerdb.ui.SpielerSucheDialog}) von
 * seinem Ziel braucht: Formation, vorhandene Namen, Statuszeile und das Übernehmen selbst. Turnier-Meldelisten erweitern
 * das zu {@link MeldelisteZiel}; Ziele ohne Meldeliste (z.&nbsp;B. die Stammspieler im Training) implementieren nur
 * diese Schnittstelle.
 */
public interface SpielerUebernahmeZiel extends AbgleichQuelle {

    /** Formation der Liste (TETE/DOUBLETTE/TRIPLETTE/MELEE); bestimmt, wie viele Spieler ein Block hat. */
    Formation getFormation();

    /** Aktuell in der Liste eingetragene Spielernamen (case-insensitiv getrimmt). */
    List<String> getVorhandeneSpielernamen();

    /** Aktuelle Zahlen der Liste als Text für die Statuszeile des Dialogs. */
    String getStatusText();

    /**
     * Sucht einen Namen (case-insensitiv getrimmt) in der bestehenden Liste.
     *
     * @return 1-basierte Zeile oder {@code -1} wenn nicht vorhanden.
     */
    int findeZeileMitName(String spielerName);

    /**
     * Übernimmt einen Block (1, 2 oder 3 Spieler — passend zu {@link #getFormation()}).
     *
     * @return Anzahl tatsächlich übernommener Spieler bzw. Zeilen.
     * @throws MeldelisteSchreibException bei Sheet-Fehlern oder voller Liste.
     */
    int schreibeBlock(List<SpielerMitVerein> spieler) throws MeldelisteSchreibException;

    /**
     * Ob der Dialog vor dem Übernehmen eines schon eingetragenen Namens nachfragt. Ziele, die gleiche Namen selbst
     * abgleichen (derselbe Name ist derselbe Spieler), liefern {@code false}.
     */
    default boolean fragtBeiVorhandenemNamen() {
        return true;
    }
}
