/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

/**
 * Die Anwesenden lassen sich nicht auslosen. Die Meldung an den Anwender baut der Aufrufer aus
 * {@link #grund()} und den Angaben zur Formation.
 */
public final class TrainingAuslosungException extends Exception {

	private static final long serialVersionUID = 1L;

	public enum Grund {
		/** Weniger Anwesende als {@link TrainingsAuslosung#MINDEST_ANWESENDE}. */
		ZU_WENIGE_ANWESENDE,
		/** Eine feste Formation hat mehr als drei Anwesende. */
		FORMATION_ZU_GROSS
	}

	private final Grund grund;
	private final String mannschaft;
	private final String formation;

	private TrainingAuslosungException(Grund grund, String mannschaft, String formation) {
		super(grund + " " + mannschaft + " " + formation);
		this.grund = grund;
		this.mannschaft = mannschaft;
		this.formation = formation;
	}

	static TrainingAuslosungException zuWenigeAnwesende() {
		return new TrainingAuslosungException(Grund.ZU_WENIGE_ANWESENDE, "", "");
	}

	static TrainingAuslosungException formationZuGross(String mannschaft, String formation) {
		return new TrainingAuslosungException(Grund.FORMATION_ZU_GROSS, mannschaft, formation);
	}

	public Grund grund() {
		return grund;
	}

	public String mannschaft() {
		return mannschaft;
	}

	public String formation() {
		return formation;
	}
}
