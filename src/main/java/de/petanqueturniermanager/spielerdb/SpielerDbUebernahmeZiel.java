/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Ein wählbares Ziel der Spieler-DB-Übernahme bzw. Quelle des Abgleichs: die Meldeliste, bei
 * eingeschalteter Mêlée-Anmeldung das Mêlée-Anmeldung-Sheet, im Training die Stammspieler.
 *
 * @param art   welche Liste das Ziel ist
 * @param ziel  Schreib-/Lese-Adapter der Liste
 */
public record SpielerDbUebernahmeZiel(Art art, SpielerUebernahmeZiel ziel) {

	/** Art der Liste; bestimmt Bezeichnung in der Auswahl und den Aktualisieren-Lauf nach der Übernahme. */
	public enum Art {
		MELEE_ANMELDUNG("spielerdb.ziel.melee_anmeldung"), MELDELISTE("spielerdb.ziel.meldeliste"),
		TRAINING_STAMMSPIELER("spielerdb.ziel.training_stammspieler");

		private final String i18nKey;

		Art(String i18nKey) {
			this.i18nKey = i18nKey;
		}

		public String getI18nKey() {
			return i18nKey;
		}
	}

	public SpielerDbUebernahmeZiel {
		checkNotNull(art);
		checkNotNull(ziel);
	}

	public boolean istMeleeAnmeldung() {
		return art == Art.MELEE_ANMELDUNG;
	}
}
