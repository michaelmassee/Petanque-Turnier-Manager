/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Was die Sidebar zum Zustand der WhatsApp-Bridge anzeigt: kurzer Text, Symbol und ausführlicher Tooltip.
 *
 * @param zustand Kategorie des Zustands (bestimmt Text und Symbol)
 * @param detail  Zusatzinformation für den Tooltip, z.B. Fehlertext der Bridge; sonst leer
 */
public record WhatsAppStatusAnzeige(Zustand zustand, String detail) {

	private static final String PRAEFIX_GETRENNT = "disconnected:";
	private static final String PRAEFIX_FEHLER = "error:";
	private static final String ABGEMELDET = PRAEFIX_GETRENNT + "logged_out";
	private static final String CODE_ABGELEHNT = "405";

	/** Zustände der Sidebar-Zeile mit ihrem Symbol (Ampelfarbe) und ihren Texten. */
	public enum Zustand {
		VERBUNDEN("verbunden", Symbol.VERBUNDEN),
		ANMELDUNG_NOETIG("anmeldung", Symbol.WARNUNG),
		VERBINDET("verbindet", Symbol.WARNUNG),
		REAGIERT_NICHT("reagiert.nicht", Symbol.WARNUNG),
		WIRD_EINGERICHTET("wird.eingerichtet", Symbol.WARNUNG),
		ABGELEHNT("abgelehnt", Symbol.FEHLER),
		FEHLER("fehler", Symbol.FEHLER),
		NICHT_GESTARTET("nicht.gestartet", Symbol.INAKTIV);

		private final String schluessel;
		private final Symbol symbol;

		Zustand(String schluessel, Symbol symbol) {
			this.schluessel = schluessel;
			this.symbol = symbol;
		}
	}

	/** Symboldateien unter {@code images/sidebar/}. */
	public enum Symbol {
		VERBUNDEN("whatsapp-verbunden-20px.png"),
		WARNUNG("whatsapp-warnung-20px.png"),
		FEHLER("whatsapp-fehler-20px.png"),
		INAKTIV("whatsapp-inaktiv-20px.png");

		private final String datei;

		Symbol(String datei) {
			this.datei = datei;
		}

		/** @return Pfad relativ zum Bildverzeichnis der Extension */
		public String pfad() {
			return "sidebar/" + datei;
		}
	}

	public WhatsAppStatusAnzeige {
		detail = detail == null ? "" : detail;
	}

	static WhatsAppStatusAnzeige von(Zustand zustand) {
		return new WhatsAppStatusAnzeige(zustand, "");
	}

	/**
	 * Ordnet den von {@code /status} gemeldeten Zustand einer Anzeige zu.
	 */
	static WhatsAppStatusAnzeige aus(WhatsAppBridgeStatus status) {
		String text = status.status() == null ? "" : status.status();
		if (status.verbunden()) {
			return von(Zustand.VERBUNDEN);
		}
		if (status.brauchtQrCode() || ABGEMELDET.equals(text)) {
			return von(Zustand.ANMELDUNG_NOETIG);
		}
		if (text.equals(PRAEFIX_GETRENNT + CODE_ABGELEHNT)) {
			return new WhatsAppStatusAnzeige(Zustand.ABGELEHNT, CODE_ABGELEHNT);
		}
		if (text.startsWith(PRAEFIX_FEHLER)) {
			return new WhatsAppStatusAnzeige(Zustand.FEHLER, text.substring(PRAEFIX_FEHLER.length()).strip());
		}
		// starting, qr ohne Code (Übergang), disconnected:<code> mit laufendem Neuversuch
		return von(Zustand.VERBINDET);
	}

	/** @return kurzer Text für die Sidebar-Zeile */
	public String text() {
		return I18n.get("sidebar.info.whatsapp." + zustand.schluessel);
	}

	/** @return ausführlicher Text für den Tooltip */
	public String tooltip() {
		return I18n.get("sidebar.info.whatsapp.tooltip." + zustand.schluessel, detail);
	}

	public Symbol symbol() {
		return zustand.symbol;
	}
}
