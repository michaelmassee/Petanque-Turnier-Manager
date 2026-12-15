/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.exception;

/**
 * Ein Spieler- bzw. Teamname steht doppelt in der Meldeliste; die Meldeliste wird nicht aktualisiert, bis die
 * Turnierleitung den Namen bereinigt. Erwartbare Eingabe-Validierung, daher nur Warnung.
 */
@SuppressWarnings("serial")
public class DoppelterNameException extends GenerateException {

	private final String name;
	private final int zeile;

	/**
	 * @param name  doppelter Name, wie er in der Meldeliste steht
	 * @param zeile Zeilennummer, wie Calc sie anzeigt (ab 1)
	 */
	public DoppelterNameException(String name, int zeile, String msg) {
		super(msg, true);
		this.name = name;
		this.zeile = zeile;
	}

	public String getName() {
		return name;
	}

	public int getZeile() {
		return zeile;
	}
}
