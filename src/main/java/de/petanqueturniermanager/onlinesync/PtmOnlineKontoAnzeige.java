/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Was die Optionsseite „PTM Online“ in den Zeilen Konto, Schlüssel und Status zeigt. Die Statuszeile meldet nur, was
 * PTM-Online tatsächlich bestätigt hat – ausgefüllte Felder allein gelten als „nicht geprüft“.
 *
 * @param konto      „Name (E-Mail)“ oder leer
 * @param schluessel Bezeichnung des API-Schlüssels oder leer
 * @param status     Statuszeile
 */
public record PtmOnlineKontoAnzeige(String konto, String schluessel, String status) {

	private static final DateTimeFormatter ZEITPUNKT = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
			.withZone(ZoneId.systemDefault());

	/**
	 * Stand ohne neue Abfrage, aus den zuletzt bestätigten Angaben.
	 *
	 * @param nachweis zuletzt bestätigte Angaben oder {@code null}; passen sie nicht zum Zugang (Schlüssel und
	 *                 Server), gelten sie nicht
	 */
	public static PtmOnlineKontoAnzeige gespeicherterStand(PtmOnlineZugang zugang, boolean verbindungAktiv,
			PtmOnlineKontoNachweis nachweis) {
		if (zugang.ohneSchluessel()) {
			return ohneKonto(I18n.get("ptmonline.optionen.status.getrennt"));
		}
		if (nachweis == null || !nachweis.gehoertZu(zugang)) {
			return ohneKonto(I18n.get("ptmonline.optionen.status.nicht_geprueft"));
		}
		return bestaetigt(nachweis, verbindungAktiv);
	}

	/**
	 * Stand nach einer Abfrage.
	 *
	 * @param verbindungAktiv Haken „Verbindung aktiv“ beim Eintreffen der Antwort – nicht beim Start der Abfrage, denn
	 *                        er kann inzwischen umgeschaltet worden sein
	 * @param bisher          bisher bestätigte Angaben zum selben Schlüssel oder {@code null}; bleiben bei Netzfehlern
	 *                        sichtbar
	 */
	public static PtmOnlineKontoAnzeige nachAbfrage(PtmOnlineKontoErgebnis ergebnis, boolean verbindungAktiv,
			PtmOnlineKontoNachweis bisher) {
		return switch (ergebnis) {
		case PtmOnlineKontoErgebnis.Bestaetigt bestaetigt -> bestaetigt(bestaetigt.nachweis(), verbindungAktiv);
		case PtmOnlineKontoErgebnis.SchluesselUngueltig ungueltig -> ohneKonto(
				I18n.get("ptmonline.optionen.status.ungueltig"));
		case PtmOnlineKontoErgebnis.NichtErreichbar nichtErreichbar -> bisher == null
				? ohneKonto(I18n.get("ptmonline.optionen.test.fehler", nichtErreichbar.meldung()))
				: mitKonto(bisher, I18n.get("ptmonline.optionen.status.nicht_erreichbar", zeitpunkt(bisher)));
		};
	}

	/** Während einer laufenden Abfrage. */
	public PtmOnlineKontoAnzeige mitStatus(String neuerStatus) {
		return new PtmOnlineKontoAnzeige(konto, schluessel, neuerStatus);
	}

	/** Bestätigte Angaben; „verbunden“ nur mit Haken „Verbindung aktiv“, sonst bleibt PTM-Online ausgeschaltet. */
	private static PtmOnlineKontoAnzeige bestaetigt(PtmOnlineKontoNachweis nachweis, boolean verbindungAktiv) {
		String status = verbindungAktiv ? "ptmonline.optionen.status.bestaetigt"
				: "ptmonline.optionen.status.nicht_aktiv";
		return mitKonto(nachweis, I18n.get(status, zeitpunkt(nachweis)));
	}

	private static PtmOnlineKontoAnzeige mitKonto(PtmOnlineKontoNachweis nachweis, String status) {
		PtmOnlineKonto konto = nachweis.konto();
		String schluessel = konto.schluesselBezeichnung().isEmpty() ? ""
				: I18n.get("ptmonline.optionen.schluessel.wert", konto.schluesselBezeichnung());
		return new PtmOnlineKontoAnzeige(konto.anzeigeName(), schluessel, status);
	}

	private static PtmOnlineKontoAnzeige ohneKonto(String status) {
		return new PtmOnlineKontoAnzeige("", "", status);
	}

	/** Bestätigungszeitpunkt in der Zeitzone und im Datumsformat des Rechners. */
	static String zeitpunkt(PtmOnlineKontoNachweis nachweis) {
		return ZEITPUNKT.format(nachweis.bestaetigtAm());
	}
}
