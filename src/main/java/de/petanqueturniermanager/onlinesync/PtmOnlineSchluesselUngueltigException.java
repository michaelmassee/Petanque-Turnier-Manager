/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

/**
 * PTM-Online lehnt den API-Schlüssel ab (HTTP 401/403): unbekannt, gesperrt oder gelöscht. Anders als bei Netz- oder
 * Serverfehlern ist damit sicher, dass zwischengespeicherte Kontoangaben nicht mehr gelten.
 */
public class PtmOnlineSchluesselUngueltigException extends PtmOnlineException {

	private static final long serialVersionUID = 1L;

	public PtmOnlineSchluesselUngueltigException(String message) {
		super(message);
	}
}
