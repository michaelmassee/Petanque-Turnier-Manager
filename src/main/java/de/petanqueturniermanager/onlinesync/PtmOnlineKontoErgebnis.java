/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

/** Ergebnis einer Kontoabfrage bei PTM-Online, siehe {@link PtmOnlineKontoPruefung}. */
public sealed interface PtmOnlineKontoErgebnis {

	/** PTM-Online hat Konto und Schlüssel bestätigt. */
	record Bestaetigt(PtmOnlineKontoNachweis nachweis) implements PtmOnlineKontoErgebnis {
	}

	/** Schlüssel unbekannt, gesperrt oder gelöscht: zwischengespeicherte Angaben gelten nicht mehr. */
	record SchluesselUngueltig(String meldung) implements PtmOnlineKontoErgebnis {
	}

	/** Netz- oder Serverfehler: Ob die zwischengespeicherten Angaben noch stimmen, ist offen. */
	record NichtErreichbar(String meldung) implements PtmOnlineKontoErgebnis {
	}
}
