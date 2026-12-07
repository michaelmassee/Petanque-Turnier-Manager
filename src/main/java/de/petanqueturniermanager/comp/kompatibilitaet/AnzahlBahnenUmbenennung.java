/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.Optional;

import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;

/**
 * 5.40.46: Die Anzahl Bahnen ist nicht mehr nur eine Zeitplan-Einstellung, sondern der Bahnvorrat aller Systeme.
 * Die Property „Zeitplan Anzahl Bahnen“ heißt deshalb „Anzahl Bahnen“; der Wert wird übernommen und der alte
 * Schlüssel entfernt.
 */
final class AnzahlBahnenUmbenennung implements DokumentMigration {

	static final String ALTER_SCHLUESSEL = "Zeitplan Anzahl Bahnen";

	@Override
	public String abVersion() {
		return "5.40.46";
	}

	@Override
	public boolean istMigrierbar() {
		return true;
	}

	/** Ohne Version: der alte Schlüssel trägt noch einen Wert. */
	@Override
	public boolean istNoetigOhneVersion(WorkingSpreadsheet ws) {
		return !new DocumentPropertiesHelper(ws).getStringProperty(ALTER_SCHLUESSEL, "").isBlank();
	}

	@Override
	public void migriere(WorkingSpreadsheet ws) {
		DocumentPropertiesHelper properties = new DocumentPropertiesHelper(ws);
		String alterWert = properties.getStringProperty(ALTER_SCHLUESSEL, "");
		if (alterWert.isBlank()) {
			return;
		}
		zuUebernehmenderWert(alterWert,
				properties.getStringProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN, ""))
				.ifPresent(wert -> properties.setStringProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN,
						wert));
		properties.entferneProperty(ALTER_SCHLUESSEL);
	}

	/**
	 * UNO-frei. Der alte Wert wird nur übernommen, wenn die neue Property noch nicht bewusst gesetzt ist (fehlt oder
	 * steht auf dem Default 0, den ein Lesezugriff vor der Migration angelegt haben kann).
	 *
	 * @return der zu schreibende Wert, leer wenn nichts zu tun ist
	 */
	static Optional<String> zuUebernehmenderWert(String alterWert, String neuerWert) {
		if (alterWert.isBlank()) {
			return Optional.empty();
		}
		boolean neuNochNichtGesetzt = neuerWert.isBlank() || "0".equals(neuerWert.strip());
		return neuNochNichtGesetzt ? Optional.of(alterWert.strip()) : Optional.empty();
	}
}
