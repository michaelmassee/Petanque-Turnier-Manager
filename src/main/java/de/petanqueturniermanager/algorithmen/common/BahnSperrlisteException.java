/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

/**
 * Die Liste gesperrter Bahnen enthält einen Eintrag, der weder eine Bahnnummer noch ein Bereich {@code von-bis} ist.
 */
public class BahnSperrlisteException extends IllegalArgumentException {

	private static final long serialVersionUID = 1L;

	private final String ungueltigerEintrag;

	public BahnSperrlisteException(String ungueltigerEintrag) {
		super("Ungueltiger Eintrag in der Liste gesperrter Bahnen: " + ungueltigerEintrag);
		this.ungueltigerEintrag = ungueltigerEintrag;
	}

	/** @return der erste nicht lesbare Eintrag, für die Fehlermeldung an den Anwender */
	public String getUngueltigerEintrag() {
		return ungueltigerEintrag;
	}
}
