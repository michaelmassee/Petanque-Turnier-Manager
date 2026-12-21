/*
 * Erstellung 21.12.2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

/**
 * Rechnet für einen vertikal scrollbaren Dialoginhalt aus, ob gescrollt werden muss und wie weit
 * höchstens. Alle Werte in Pixeln.
 *
 * @param inhaltHoehe    Höhe des gesamten Inhalts
 * @param sichtbareHoehe Höhe des sichtbaren Bereichs im Dialog
 */
record ScrollBereich(int inhaltHoehe, int sichtbareHoehe) {

	/** Ob der Inhalt nicht vollständig in den sichtbaren Bereich passt. */
	boolean istScrollenNoetig() {
		return inhaltHoehe > sichtbareHoehe;
	}

	/** Größter sinnvoller Versatz: der untere Inhaltsrand schließt mit dem sichtbaren Bereich ab. */
	int maxVersatz() {
		return Math.max(0, inhaltHoehe - sichtbareHoehe);
	}

	/** Begrenzt einen Versatz auf {@code 0 .. maxVersatz()}. */
	int begrenzeVersatz(int versatz) {
		return Math.clamp(versatz, 0, maxVersatz());
	}
}
