/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Zugang zu PTM-Online: API-Schlüssel und Server. Bestätigte Kontoangaben gelten nur für genau diesen Zugang – derselbe
 * Schlüssel an einem anderen Server ist nicht geprüft.
 *
 * @param apiKey  API-Schlüssel (umgebende Leerzeichen zählen nicht)
 * @param baseUrl Basis-URL des Servers (umgebende Leerzeichen und abschließende „/“ zählen nicht)
 */
public record PtmOnlineZugang(String apiKey, String baseUrl) {

	public PtmOnlineZugang {
		apiKey = apiKey == null ? "" : apiKey.trim();
		baseUrl = baseUrl == null ? "" : ohneAbschliessendenSchraegstrich(baseUrl.trim());
	}

	public boolean ohneSchluessel() {
		return apiKey.isEmpty();
	}

	/** SHA-256 (hex) über Basis-URL und Schlüssel; der Schlüssel selbst wird so nie gespeichert. */
	public String fingerabdruck() {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256")
					.digest((baseUrl + '\n' + apiKey).getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 ist in jeder Java-Laufzeit vorhanden", e);
		}
	}

	private static String ohneAbschliessendenSchraegstrich(String url) {
		int ende = url.length();
		while (ende > 0 && url.charAt(ende - 1) == '/') {
			ende--;
		}
		return url.substring(0, ende);
	}
}
