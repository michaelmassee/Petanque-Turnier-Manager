/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.time.Clock;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.helper.i18n.I18n;

/** Fragt bei PTM-Online ab, zu welchem Konto ein API-Schlüssel gehört. Blockiert: nie auf dem LO-Main-Thread aufrufen. */
public final class PtmOnlineKontoPruefung {

	private static final Logger logger = LogManager.getLogger(PtmOnlineKontoPruefung.class);

	private PtmOnlineKontoPruefung() {
	}

	/** Liefert immer ein Ergebnis, auch bei unerwarteten Fehlern. */
	public static PtmOnlineKontoErgebnis pruefe(String apiKey, String baseUrl, Clock uhr) {
		try {
			PtmOnlineKonto konto = new PtmOnlineApiClient(apiKey, baseUrl).holeKonto();
			return new PtmOnlineKontoErgebnis.Bestaetigt(PtmOnlineKontoNachweis.von(new PtmOnlineZugang(apiKey, baseUrl), konto,
					uhr.instant()));
		} catch (PtmOnlineSchluesselUngueltigException e) {
			logger.warn("PTM-Online lehnt den API-Schlüssel ab: {}", e.getMessage(), e);
			return new PtmOnlineKontoErgebnis.SchluesselUngueltig(e.getMessage());
		} catch (PtmOnlineException e) {
			logger.warn("PTM-Online-Kontoabfrage fehlgeschlagen: {}", e.getMessage(), e);
			return new PtmOnlineKontoErgebnis.NichtErreichbar(e.getMessage());
		} catch (RuntimeException e) {
			logger.error("PTM-Online-Kontoabfrage: unerwarteter Fehler", e);
			return new PtmOnlineKontoErgebnis.NichtErreichbar(I18n.get("ptmonline.optionen.test.unerwartet", e.getMessage()));
		}
	}
}
