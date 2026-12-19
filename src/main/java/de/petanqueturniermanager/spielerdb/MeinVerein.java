/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.util.Optional;

/**
 * Abgleich der globalen Einstellung „Mein Verein“ mit der Spieler-DB. Gespeichert wird nur der Name; er wird
 * bereinigt ({@link VereinsName}) und ohne Groß-/Kleinschreibung mit den – ebenfalls bereinigten – Vereinsnamen der
 * DB verglichen, sodass auch unbereinigt gespeicherte Altnamen gefunden werden. Fehlt der Verein in der DB, wird er
 * angelegt.
 */
public final class MeinVerein {

	/**
	 * @param verein   der Verein aus der DB, in deren Schreibweise
	 * @param angelegt {@code true}, wenn er dafür neu angelegt wurde
	 */
	public record Abgleich(VereinDatensatz verein, boolean angelegt) {
	}

	private MeinVerein() {
	}

	/** Der Verein aus der DB zum (bereinigten) Namen; leer, wenn es ihn nicht gibt oder der Name leer ist. */
	public static Optional<VereinDatensatz> finde(VereinRepository repo, String name) throws SpielerDbException {
		String bereinigt = VereinsName.bereinige(name);
		return bereinigt.isEmpty() ? Optional.empty() : repo.findByName(name);
	}

	/**
	 * Bezeichnet der eingestellte Name {@code name} den Verein {@code verein}? Entscheidend ist der Verein, den
	 * {@link #finde} liefert – nicht die bereinigte Form: Neben „Boule-Club: West“ kann es „Boule-Club West“ geben,
	 * beide haben dieselbe bereinigte Form, „Mein Verein“ ist aber nur einer davon.
	 */
	public static boolean bezeichnet(VereinRepository repo, String name, VereinDatensatz verein)
			throws SpielerDbException {
		Integer nr = verein.nr();
		return nr != null && finde(repo, name).map(VereinDatensatz::nr).filter(nr::equals).isPresent();
	}

	/**
	 * Findet den Verein oder legt ihn an.
	 *
	 * @return leer, wenn der bereinigte Name leer ist
	 */
	public static Optional<Abgleich> stelleSicher(VereinRepository repo, String name) throws SpielerDbException {
		String bereinigt = VereinsName.bereinige(name);
		if (bereinigt.isEmpty()) {
			return Optional.empty();
		}
		Optional<VereinDatensatz> vorhanden = repo.findByName(name);
		if (vorhanden.isPresent()) {
			return Optional.of(new Abgleich(vorhanden.get(), false));
		}
		return Optional.of(new Abgleich(repo.insert(bereinigt), true));
	}
}
