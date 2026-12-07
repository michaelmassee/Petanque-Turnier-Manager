/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.konfiguration;

import de.petanqueturniermanager.algorithmen.common.BahnSperrlisteException;
import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Bahnvorrat eines Turniers: wie viele Bahnen das Gelände hat und welche davon gesperrt sind. Die Bahnvergabe verteilt
 * die Partien über diesen Vorrat (siehe {@link de.petanqueturniermanager.algorithmen.common.BahnVerteiler}); bei
 * aktiver Rundenzeitplanung bestimmt die Anzahl freier Bahnen außerdem die Größe eines Durchgangs.
 * <p>
 * Systeme ohne konfigurierbaren Vorrat liefern über die Defaults {@link BahnVorrat#OHNE}.
 */
public interface IBahnVorratKonfiguration {

	String KONFIG_PROP_ANZAHL_BAHNEN = "Anzahl Bahnen";
	String KONFIG_PROP_GESPERRTE_BAHNEN = "Gesperrte Bahnen";

	/** @return Anzahl vorhandener Bahnen, 0 = kein Bahnvorrat konfiguriert */
	default int getAnzahlBahnen() {
		return 0;
	}

	/** @return gesperrte Bahnen in Bereichssyntax, z.&nbsp;B. {@code "4, 11, 20-22"} */
	default String getGesperrteBahnen() {
		return "";
	}

	/**
	 * @return der konfigurierte Bahnvorrat
	 * @throws GenerateException als Eingabe-Hinweis, wenn die Liste gesperrter Bahnen nicht lesbar ist
	 */
	default BahnVorrat getBahnVorrat() throws GenerateException {
		try {
			return BahnVorrat.von(getAnzahlBahnen(), getGesperrteBahnen());
		} catch (BahnSperrlisteException e) {
			throw new GenerateException(I18n.get("bahnen.sperrliste.ungueltig", e.getUngueltigerEintrag()), true);
		}
	}
}
