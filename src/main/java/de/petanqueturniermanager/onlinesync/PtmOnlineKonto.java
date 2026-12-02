/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import org.apache.commons.lang3.StringUtils;

/**
 * Konto und API-Schlüssel, mit denen dieser Rechner bei PTM-Online angemeldet ist (Antwort von
 * {@code GET /api/sync/whoami}).
 *
 * @param schluesselBezeichnung Bezeichnung des API-Schlüssels, wie in PTM-Online vergeben
 * @param name                  Vor- und Nachname des Kontos, kann leer sein
 * @param email                 E-Mail-Adresse des Kontos
 */
public record PtmOnlineKonto(String schluesselBezeichnung, String name, String email) {

	public PtmOnlineKonto {
		schluesselBezeichnung = StringUtils.trimToEmpty(schluesselBezeichnung);
		name = StringUtils.trimToEmpty(name);
		email = StringUtils.trimToEmpty(email);
	}

	/** „Name (E-Mail)“, ohne Namen nur die E-Mail-Adresse. */
	public String anzeigeName() {
		if (name.isEmpty()) {
			return email;
		}
		return email.isEmpty() ? name : name + " (" + email + ")";
	}
}
