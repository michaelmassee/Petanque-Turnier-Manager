/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Liest Vorgaben von „Mein Verein“ aus der Spieler-DB für Stellen außerhalb der Spieler-DB-Dialoge (Bahnvorrat
 * neuer Dokumente, Logo in der Druckkopfzeile). Ist kein Verein eingetragen, fehlt er in der DB oder ist die DB
 * nicht erreichbar, gibt es keine Vorgabe – die Abläufe laufen dann wie ohne „Mein Verein“.
 */
public final class MeinVereinVorgaben {

	private static final Logger logger = LogManager.getLogger(MeinVereinVorgaben.class);

	private MeinVereinVorgaben() {
	}

	/** Die Bahnen des Platzes; leer, wenn keine angegeben sind. */
	public static Optional<VereinBahnen> bahnen(String meinVerein) {
		return lese(meinVerein, (repo, vereinNr) -> Optional.of(repo.findBahnen(vereinNr))
				.filter(VereinBahnen::istAngegeben));
	}

	public static Optional<VereinLogo> logo(String meinVerein) {
		return lese(meinVerein, VereinDatenRepository::findLogo);
	}

	@FunctionalInterface
	private interface Abfrage<T> {
		Optional<T> lese(VereinDatenRepository repo, int vereinNr) throws SpielerDbException;
	}

	private static <T> Optional<T> lese(String meinVerein, Abfrage<T> abfrage) {
		if (meinVerein.isBlank()) {
			return Optional.empty();
		}
		try {
			SpielerDbConnection conn = SpielerDbConnection.getInstance();
			Optional<VereinDatensatz> verein = MeinVerein.finde(new VereinRepository(conn), meinVerein);
			if (verein.isEmpty() || verein.get().nr() == null) {
				return Optional.empty();
			}
			return abfrage.lese(new VereinDatenRepository(conn), verein.get().nr());
		} catch (SpielerDbException | RuntimeException e) {
			logger.warn("Vorgaben von Mein Verein „{}“ nicht lesbar – ohne Vorgabe weiter", meinVerein, e);
			return Optional.empty();
		}
	}
}
