/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

/**
 * Hinweis zu einer Zeile des Blatts „Teilnehmer“.
 *
 * @param art  bestimmt Farbe und rot markierte Zellen
 * @param text der Grund in Worten; leer bei {@link Art#KEINER}
 */
record TrainingHinweis(Art art, String text) {

	static final TrainingHinweis KEINER = new TrainingHinweis(Art.KEINER, "");

	/** Der Code ist das Ergebnis der Calc-Funktion {@code PTM.TRAINING.HINWEISART}. */
	enum Art {
		KEINER(0),
		/** Nur zur Kenntnis, nichts zu korrigieren. */
		INFO(1),
		/** Der Wunschgegner wird nicht berücksichtigt. */
		FEHLER_WUNSCH(2),
		/** Mit diesem Spieler lässt sich nicht auslosen. */
		FEHLER_SPIELER(3);

		private final int code;

		Art(int code) {
			this.code = code;
		}

		int code() {
			return code;
		}
	}
}
