/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.time.Instant;

/**
 * Zuletzt von PTM-Online bestätigte Kontoangaben samt Zeitpunkt. Der Fingerabdruck bindet sie an den Zugang (API-
 * Schlüssel und Server), für den sie gelten: Nach einem Wechsel von Schlüssel oder Server passen sie nicht mehr und
 * werden nicht angezeigt.
 *
 * @param konto                bestätigte Kontoangaben
 * @param bestaetigtAm         Zeitpunkt der Bestätigung durch PTM-Online
 * @param zugangFingerabdruck  {@link PtmOnlineZugang#fingerabdruck()} des bestätigten Zugangs
 */
public record PtmOnlineKontoNachweis(PtmOnlineKonto konto, Instant bestaetigtAm, String zugangFingerabdruck) {

	public static PtmOnlineKontoNachweis von(PtmOnlineZugang zugang, PtmOnlineKonto konto, Instant bestaetigtAm) {
		return new PtmOnlineKontoNachweis(konto, bestaetigtAm, zugang.fingerabdruck());
	}

	public boolean gehoertZu(PtmOnlineZugang zugang) {
		return zugangFingerabdruck.equals(zugang.fingerabdruck());
	}
}
