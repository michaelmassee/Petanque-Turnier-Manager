/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.status.Abhilfe;
import de.petanqueturniermanager.ptmonline.status.Halt;

/**
 * PTM-Online verweigert den Zugriff dauerhaft: Ein erneuter Versuch hat ohne Eingreifen der Turnierleitung keinen Erfolg.
 * Versand und Abruf des Dokuments werden deshalb angehalten statt wiederholt, und die Turnierleitung erfährt einmal,
 * warum und was zu tun ist.
 */
public enum PtmOnlineZugriffsfehler {

    /** 401: API-Schlüssel ungültig, gesperrt oder noch nicht freigeschaltet. */
    SCHLUESSEL_UNGUELTIG(401, VersandStopp.SCHLUESSEL_UNGUELTIG, "schluessel_ungueltig", List.of(Abhilfe.ZUGANGSDATEN)),
    /**
     * 403: Schlüssel gültig, aber das Online-Turnier gehört einem anderen Konto (Code {@code tournament_access_denied}).
     * Eine 403 ohne Code gilt ebenso – auf den Sync-Routen hat sie keine andere Ursache.
     */
    KEIN_TURNIERZUGRIFF(403, VersandStopp.KEIN_TURNIERZUGRIFF, "kein_turnierzugriff",
            List.of(Abhilfe.VERBINDUNG_TRENNEN, Abhilfe.ZUGANGSDATEN));

    private final int httpStatus;
    private final VersandStopp versandStopp;
    private final String schluessel;
    private final List<Abhilfe> abhilfen;

    PtmOnlineZugriffsfehler(int httpStatus, VersandStopp versandStopp, String schluessel, List<Abhilfe> abhilfen) {
        this.httpStatus = httpStatus;
        this.versandStopp = versandStopp;
        this.schluessel = schluessel;
        this.abhilfen = abhilfen;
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

    /** Halt mit kurzem Text für Sidebar und Infoleiste und den Abhilfen, die die Infoleiste anbietet. */
    public Halt halt() {
        return new Halt(I18n.get("sidebar.ptmonline.halt." + schluessel), abhilfen);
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
