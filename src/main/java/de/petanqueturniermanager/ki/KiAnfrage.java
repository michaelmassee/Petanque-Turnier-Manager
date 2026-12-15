/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.List;

/**
 * Eine Anfrage an den KI-Anbieter.
 *
 * @param systemText Anweisungen, Turnierkontext und Handbuchauszug – gleich für alle Fragen eines Dialogs
 * @param verlauf    bisherige Fragen und Antworten, die letzte Nachricht ist die aktuelle Frage
 */
public record KiAnfrage(String systemText, List<KiNachricht> verlauf) {

    public KiAnfrage {
        systemText = systemText == null ? "" : systemText;
        verlauf = List.copyOf(verlauf);
        if (verlauf.isEmpty() || verlauf.getLast().rolle() != KiNachricht.Rolle.NUTZER) {
            throw new IllegalArgumentException("Der Verlauf muss mit einer Frage des Nutzers enden");
        }
    }
}
