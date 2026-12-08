/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Zustand der WhatsApp-Bridge laut {@code /status}.
 *
 * @param status  Zustand der Verbindung, z.B. {@code ready}, {@code qr}, {@code disconnected:405}
 * @param qr      Inhalt des QR-Codes zum Koppeln, leer wenn keiner ansteht
 * @param stempel Fingerabdruck der laufenden Bridge-Dateien (siehe {@link WhatsAppBridgeStempel}); leer bei
 *                Bridges vor Version 5.40.51
 */
public record WhatsAppBridgeStatus(String status, String qr, String stempel) {

	private static final String PRAEFIX_GETRENNT = "disconnected:";
	private static final String ABGEMELDET = PRAEFIX_GETRENNT + "logged_out";
	/** WhatsApp lehnt die Verbindung ab, meist wegen einer veralteten Client-Version (Issue #45). */
	private static final String CODE_ABGELEHNT = "405";

	public boolean verbunden() {
		return "ready".equalsIgnoreCase(status) || "connected".equalsIgnoreCase(status);
	}

	public boolean brauchtQrCode() {
		return qr != null && !qr.isBlank();
	}

	/**
	 * @return verständliche Beschreibung des Zustands für Meldungen an den Anwender
	 */
	public String beschreibung() {
		return beschreibe(status);
	}

	/**
	 * Übersetzt die technischen Zustände {@code disconnected:<code>} in Text. Andere Zustände bleiben unverändert.
	 */
	static String beschreibe(String status) {
		if (status == null || !status.startsWith(PRAEFIX_GETRENNT)) {
			return status == null ? "" : status;
		}
		if (ABGEMELDET.equals(status)) {
			return I18n.get("whatsapp.bridge.status.abgemeldet");
		}
		String code = status.substring(PRAEFIX_GETRENNT.length());
		if (CODE_ABGELEHNT.equals(code)) {
			return I18n.get("whatsapp.bridge.status.abgelehnt", code);
		}
		return I18n.get("whatsapp.bridge.status.getrennt", code);
	}
}
