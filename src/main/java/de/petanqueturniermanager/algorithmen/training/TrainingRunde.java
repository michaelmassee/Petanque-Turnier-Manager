/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;

/**
 * Ein Spiel des Trainingstags (Anzeige „Spiel 1“, „Spiel 2“, …): alle Begegnungen, die gleichzeitig gespielt
 * werden. Die Formationen sind in allen Runden dieselben, nur die Gegner wechseln.
 *
 * @param nr             laufende Nummer ab 1
 * @param spiele         Begegnungen, eine spielfreie Formation steht am Ende
 * @param wiederholungen Begegnungen, deren Formationen in einer früheren Runde schon gegeneinander gespielt haben
 */
public record TrainingRunde(int nr, List<TrainingSpiel> spiele, int wiederholungen) {

	public TrainingRunde {
		spiele = List.copyOf(spiele);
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
}
