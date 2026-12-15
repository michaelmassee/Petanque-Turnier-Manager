/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;

/**
 * PTM-Online verweigert den Zugriff dauerhaft: Ein erneuter Versuch hat ohne Eingreifen der Turnierleitung keinen Erfolg.
 * Versand und Abruf des Dokuments werden deshalb angehalten statt wiederholt, und die Turnierleitung erfährt einmal,
 * warum und was zu tun ist.
 */
public enum PtmOnlineZugriffsfehler {

    /** 401: API-Schlüssel ungültig, gesperrt oder noch nicht freigeschaltet. */
    SCHLUESSEL_UNGUELTIG(401, VersandStopp.SCHLUESSEL_UNGUELTIG, "schluessel_ungueltig"),
    /**
     * 403: Schlüssel gültig, aber das Online-Turnier gehört einem anderen Konto (Code {@code tournament_access_denied}).
     * Eine 403 ohne Code gilt ebenso – auf den Sync-Routen hat sie keine andere Ursache.
     */
    KEIN_TURNIERZUGRIFF(403, VersandStopp.KEIN_TURNIERZUGRIFF, "kein_turnierzugriff");

    private final int httpStatus;
    private final VersandStopp versandStopp;
    private final String schluessel;

    PtmOnlineZugriffsfehler(int httpStatus, VersandStopp versandStopp, String schluessel) {
        this.httpStatus = httpStatus;
        this.versandStopp = versandStopp;
        this.schluessel = schluessel;
    }

    public static Optional<PtmOnlineZugriffsfehler> aus(VersandStopp stopp) {
        return Arrays.stream(values()).filter(fehler -> fehler.versandStopp == stopp).findFirst();
    }

    public static Optional<PtmOnlineZugriffsfehler> aus(IOException e) {
        if (e instanceof PtmOnlineHttpException http) {
            return Arrays.stream(values()).filter(fehler -> fehler.httpStatus == http.getStatusCode()).findFirst();
        }
        return Optional.empty();
    }

    /**
     * Meldung für einen Versandstopp wegen verweigerten Zugriffs.
     *
     * @throws IllegalArgumentException wenn der Stopp kein Zugriffsfehler ist
     */
    public static String meldungFuer(VersandStopp stopp) {
        return aus(stopp).map(PtmOnlineZugriffsfehler::meldung)
                .orElseThrow(() -> new IllegalArgumentException("Kein Zugriffsfehler: " + stopp));
    }

    public int httpStatus() {
        return httpStatus;
    }

    /** Kurzer Text für den Halt in der Sidebar. */
    public String haltText() {
        return I18n.get("sidebar.ptmonline.halt." + schluessel);
    }

    /** Kurzer Grund als Satzteil, z.&nbsp;B. in Hinweisen zum Trennen. */
    public String grund() {
        return I18n.get("ptmonline.zugriff.grund." + schluessel);
    }

    /** Hinweis nach dem Trennen: nur im Dokument getrennt, online unverändert. */
    public String nurLokalGetrennt() {
        return I18n.get("ptmonline.trennen.nur_lokal", grund());
    }

    /** Erklärung mit Abhilfe für Meldungsfenster und Fehlermeldungen der Menüaktionen. */
    public String meldung() {
        return I18n.get("ptmonline.fehler." + schluessel);
    }
}
