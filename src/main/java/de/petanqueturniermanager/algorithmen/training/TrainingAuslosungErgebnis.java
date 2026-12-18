/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;
import java.util.stream.Stream;

/**
 * Ergebnis einer Trainingsauslosung samt Kennzahlen für die Kurzbilanz.
 *
 * @param spiele                   alle Spiele, ein spielfreies Spiel steht am Ende
 * @param anzahlSpieler            Anzahl der eingeteilten Anwesenden
 * @param ohneVollstaendigeFormation Spieler, deren feste Formation durch Abwesenheit auf sie allein
 *                                 geschrumpft ist; sie wurden automatisch eingeteilt
 * @param zuFesterFormation        Einzelne, die zu einer festen Formation dazugenommen wurden, weil es sonst nicht
 *                                 aufging (Bilanz-Hinweis)
 */
public record TrainingAuslosungErgebnis(List<TrainingSpiel> spiele, int anzahlSpieler,
		List<String> ohneVollstaendigeFormation, List<String> zuFesterFormation) {

	public TrainingAuslosungErgebnis {
		spiele = List.copyOf(spiele);
		ohneVollstaendigeFormation = List.copyOf(ohneVollstaendigeFormation);
		zuFesterFormation = List.copyOf(zuFesterFormation);
	}

	public long anzahlDoubletten() {
		return formationen().filter(f -> !f.istTriplette()).count();
	}

	public long anzahlTripletten() {
		return formationen().filter(TrainingFormation::istTriplette).count();
	}

	public long anzahlDoubletteGegenTriplette() {
		return spiele.stream().filter(TrainingSpiel::istDoubletteGegenTriplette).count();
	}

	public long anzahlInnerhalbEinerMannschaft() {
		return spiele.stream().filter(TrainingSpiel::istInnerhalbEinerMannschaft).count();
	}

	public boolean hatSpielfrei() {
		return spiele.stream().anyMatch(TrainingSpiel::istSpielfrei);
	}

	private Stream<TrainingFormation> formationen() {
		return spiele.stream().flatMap(s -> Stream.concat(Stream.of(s.a()), s.b().stream()));
	}
}
