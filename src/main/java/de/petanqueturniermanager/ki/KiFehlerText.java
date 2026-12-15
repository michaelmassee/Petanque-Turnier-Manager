/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Übersetzt einen Fehler der KI-Anfrage in eine verständliche Meldung für den Antwortbereich.
 * Den rohen Fehler mit API-Antwort bekommt nur das Log.
 */
final class KiFehlerText {

    private static final int HTTP_ZU_VIELE_ANFRAGEN = 429;
    private static final int HTTP_SERVERFEHLER = 500;

    private KiFehlerText() {
    }

    static String fuer(Throwable fehler) {
        Throwable ursache = innersteBekannte(fehler);
        if (ursache instanceof KiApiException api) {
            return apiFehler(api.statusCode());
        }
        if (ursache instanceof KiLeereAntwortException) {
            return I18n.get("ki.hilfe.fehler.leer");
        }
        if (ursache instanceof HttpTimeoutException && !(ursache instanceof HttpConnectTimeoutException)) {
            return I18n.get("ki.hilfe.fehler.timeout");
        }
        if (ursache instanceof ConnectException || ursache instanceof HttpConnectTimeoutException
                || ursache instanceof UnknownHostException || ursache instanceof UnresolvedAddressException) {
            return I18n.get("ki.hilfe.fehler.verbindung");
        }
        return I18n.get("ki.hilfe.fehler.unerwartet", fehler.getClass().getSimpleName());
    }

    private static String apiFehler(int status) {
        if (status == HTTP_ZU_VIELE_ANFRAGEN) {
            return I18n.get("ki.hilfe.fehler.kontingent", status);
        }
        if (status >= HTTP_SERVERFEHLER) {
            return I18n.get("ki.hilfe.fehler.anbieter", status);
        }
        return I18n.get("ki.hilfe.fehler.abgelehnt", status);
    }

    private static Throwable innersteBekannte(Throwable fehler) {
        Throwable aktuell = fehler;
        while (aktuell != null) {
            if (aktuell instanceof KiApiException || aktuell instanceof KiLeereAntwortException
                    || aktuell instanceof HttpTimeoutException || aktuell instanceof ConnectException
                    || aktuell instanceof UnknownHostException || aktuell instanceof UnresolvedAddressException) {
                return aktuell;
            }
            aktuell = aktuell.getCause();
        }
        return fehler;
    }
}
