/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static java.util.Objects.requireNonNull;

import java.util.List;
import java.util.stream.Stream;

/**
 * Ergebnis der Auslosung einer Trainingsrunde samt Kennzahlen für die Bilanz.
 *
 * @param runde                      die ausgeloste Runde
 * @param anzahlSpieler              Anzahl der eingeteilten Anwesenden
 * @param ohneVollstaendigeFormation Spieler, deren feste Formation durch Abwesenheit auf sie allein geschrumpft ist;
 *                                   sie wurden automatisch eingeteilt
 * @param zuFesterFormation          Einzelne, die zu einer festen Formation dazugenommen wurden, weil es sonst nicht
 *                                   aufging (Bilanz-Hinweis)
 */
public record TrainingAuslosungErgebnis(TrainingRunde runde, int anzahlSpieler,
		List<String> ohneVollstaendigeFormation, List<String> zuFesterFormation) {

	public TrainingAuslosungErgebnis {
		requireNonNull(runde);
		ohneVollstaendigeFormation = List.copyOf(ohneVollstaendigeFormation);
		zuFesterFormation = List.copyOf(zuFesterFormation);
	}

	public long anzahlDoubletten() {
		return formationen().filter(f -> !f.istTriplette()).count();
	}

	public long anzahlTripletten() {
		return formationen().filter(TrainingFormation::istTriplette).count();
	}

	/** Alle Formationen der Runde. */
	public Stream<TrainingFormation> formationen() {
		return runde.formationen();
	}
}
