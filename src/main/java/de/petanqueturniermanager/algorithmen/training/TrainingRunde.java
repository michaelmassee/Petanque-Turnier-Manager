/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;
import java.util.stream.Stream;

/**
 * Eine Runde des Trainingstags: alle Begegnungen, die gleichzeitig gespielt werden.
 *
 * @param nr                       Rundennummer ab 1
 * @param spiele                   Begegnungen, eine spielfreie Formation steht am Ende
 * @param gegnerWiederholungen     Spielerpaare, die sich in dieser Runde erneut als Gegner gegenüberstehen
 * @param mitspielerWiederholungen Spielerpaare, die erneut in einer Formation stehen (feste Formationen zählen nicht)
 */
public record TrainingRunde(int nr, List<TrainingSpiel> spiele, int gegnerWiederholungen,
		int mitspielerWiederholungen) {

	public TrainingRunde {
		spiele = List.copyOf(spiele);
	}

	/** Alle Formationen der Runde, auch die spielfreie. */
	public Stream<TrainingFormation> formationen() {
		return spiele.stream().flatMap(s -> Stream.concat(Stream.of(s.a()), s.b().stream()));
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
