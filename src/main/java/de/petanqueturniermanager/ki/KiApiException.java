/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;

/** Der KI-Anbieter hat mit einem HTTP-Fehlerstatus geantwortet. */
public final class KiApiException extends IOException {

    private static final long serialVersionUID = 1L;

    private final int statusCode;

    public KiApiException(String anbieterName, int statusCode, String antwortBody) {
        super(anbieterName + " API Fehler " + statusCode + ": " + antwortBody);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
