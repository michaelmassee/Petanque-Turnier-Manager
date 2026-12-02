/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Zuletzt von PTM-Online bestätigte Kontoangaben samt Zeitpunkt. Der Fingerabdruck bindet sie an den API-Schlüssel,
 * für den sie gelten: Nach einem Schlüsselwechsel passen sie nicht mehr und werden nicht angezeigt.
 *
 * @param konto                   bestätigte Kontoangaben
 * @param bestaetigtAm            Zeitpunkt der Bestätigung durch PTM-Online
 * @param schluesselFingerabdruck SHA-256 (hex) des API-Schlüssels
 */
public record PtmOnlineKontoNachweis(PtmOnlineKonto konto, Instant bestaetigtAm, String schluesselFingerabdruck) {

	public static PtmOnlineKontoNachweis von(String apiKey, PtmOnlineKonto konto, Instant bestaetigtAm) {
		return new PtmOnlineKontoNachweis(konto, bestaetigtAm, fingerabdruck(apiKey));
	}

	public boolean gehoertZu(String apiKey) {
		return schluesselFingerabdruck.equals(fingerabdruck(apiKey));
	}

	public static String fingerabdruck(String apiKey) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256")
					.digest(apiKey.trim().getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 ist in jeder Java-Laufzeit vorhanden", e);
		}
	}
}
