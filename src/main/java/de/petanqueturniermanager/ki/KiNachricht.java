/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import static java.util.Objects.requireNonNull;

/** Ein Wortbeitrag im Verlauf der KI-Hilfe: Frage des Nutzers oder Antwort der KI. */
public record KiNachricht(Rolle rolle, String text) {

    /** Wer den Beitrag verfasst hat. */
    public enum Rolle {
        NUTZER,
        KI
    }

    public KiNachricht {
        requireNonNull(rolle);
        text = text == null ? "" : text;
    }

    public static KiNachricht frage(String text) {
        return new KiNachricht(Rolle.NUTZER, text);
    }

    public static KiNachricht antwort(String text) {
        return new KiNachricht(Rolle.KI, text);
    }
}
