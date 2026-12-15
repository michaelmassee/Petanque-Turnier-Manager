/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;

/** Der Anbieter hat geantwortet, aber ohne Text – etwa weil ein Inhaltsfilter gegriffen hat. */
public final class KiLeereAntwortException extends IOException {

    private static final long serialVersionUID = 1L;

    public KiLeereAntwortException() {
        super("KI-Antwort ist leer");
    }
}
