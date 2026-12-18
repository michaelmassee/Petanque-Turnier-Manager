/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.spielerdb.MeinVerein;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;

/**
 * Vorbelegung mit „Mein Verein“ aus den globalen Einstellungen (Training-Start, Spieler erfassen,
 * Vereinsmannschaften verwalten). Fehlt der Verein in der Spieler-DB, etwa nach dem Austausch der DB, wird er ohne
 * Rückfrage angelegt; der Name wurde beim Eintragen bereits bereinigt und bestätigt.
 */
public final class MeinVereinVorbelegung {

	private static final Logger logger = LogManager.getLogger(MeinVereinVorbelegung.class);

	private MeinVereinVorbelegung() {
	}

	/** Der eingetragene Verein aus der DB; leer, wenn keiner eingetragen ist oder die DB nicht mitspielt. */
	public static Optional<VereinDatensatz> verein(VereinRepository repo) {
		String name = GlobalProperties.get().getMeinVerein();
		if (name.isEmpty()) {
			return Optional.empty();
		}
		try {
			return MeinVerein.stelleSicher(repo, name).map(MeinVerein.Abgleich::verein);
		} catch (SpielerDbException e) {
			logger.error("Mein Verein „{}“ konnte nicht in der Spieler-DB gefunden oder angelegt werden", name, e);
			return Optional.empty();
		}
	}
}
