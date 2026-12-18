/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.List;
import java.util.stream.Stream;

/**
 * Ergebnis einer Trainingsauslosung samt Kennzahlen für die Kurzbilanz.
 *
 * @param runden                   alle Spiele des Tages (mindestens eins), jeweils mit denselben Formationen
 * @param anzahlSpieler            Anzahl der eingeteilten Anwesenden
 * @param ohneVollstaendigeFormation Spieler, deren feste Formation durch Abwesenheit auf sie allein
 *                                 geschrumpft ist; sie wurden automatisch eingeteilt
 * @param zuFesterFormation        Einzelne, die zu einer festen Formation dazugenommen wurden, weil es sonst nicht
 *                                 aufging (Bilanz-Hinweis)
 */
public record TrainingAuslosungErgebnis(List<TrainingRunde> runden, int anzahlSpieler,
		List<String> ohneVollstaendigeFormation, List<String> zuFesterFormation) {

	public TrainingAuslosungErgebnis {
		checkArgument(!runden.isEmpty(), "Keine Runde ausgelost");
		runden = List.copyOf(runden);
		ohneVollstaendigeFormation = List.copyOf(ohneVollstaendigeFormation);
		zuFesterFormation = List.copyOf(zuFesterFormation);
	}

	/** Die erste Runde; sie legt die Formationen des Tages fest. */
	public TrainingRunde ersteRunde() {
		return runden.get(0);
	}

	public long anzahlDoubletten() {
		return formationen().filter(f -> !f.istTriplette()).count();
	}

	public long anzahlTripletten() {
		return formationen().filter(TrainingFormation::istTriplette).count();
	}

	/** Alle Formationen des Tages, aus der ersten Runde. */
	public Stream<TrainingFormation> formationen() {
		return ersteRunde().spiele().stream().flatMap(s -> Stream.concat(Stream.of(s.a()), s.b().stream()));
	}
}
