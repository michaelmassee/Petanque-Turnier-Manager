/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Übernimmt eine Spielführer-Datei in das Blatt „Teilnehmer“. Die Datei bestimmt Anwesenheit und Formation ihrer
 * Mannschaft: Wer in der Datei fehlt, gilt als nicht anwesend. Namen, die es in der Mannschaft nicht gibt, werden
 * nicht übernommen – Spieler kommen nur aus der Spieler-DB. Erneutes Übernehmen derselben Datei ändert nichts.
 */
final class TrainingAbgleich {

	/**
	 * @param teilnehmer alle Teilnehmer nach der Übernahme
	 * @param unbekannte Namen aus der Datei, die nicht in der Mannschaft stehen
	 */
	record Ergebnis(List<TrainingTeilnehmerZeile> teilnehmer, List<String> unbekannte) {

		Ergebnis {
			teilnehmer = List.copyOf(teilnehmer);
			unbekannte = List.copyOf(unbekannte);
		}
	}

	private TrainingAbgleich() {
	}

	/**
	 * @param bestand    Teilnehmer vor der Übernahme
	 * @param mannschaft Mannschaft in der Schreibweise des Blatts „Teilnehmer“
	 * @param zeilen     Spielerzeilen der Datei, ohne doppelte Namen
	 */
	static Ergebnis uebernehme(List<TrainingTeilnehmerZeile> bestand, String mannschaft,
			List<TrainingDateiZeile> zeilen) {
		Map<String, TrainingDateiZeile> nachName = new LinkedHashMap<>();
		zeilen.forEach(zeile -> nachName.put(TrainingTeilnehmerZeile.namensSchluessel(zeile.name()), zeile));

		List<TrainingTeilnehmerZeile> ergebnis = new ArrayList<>(bestand.size());
		for (TrainingTeilnehmerZeile teilnehmer : bestand) {
			if (!teilnehmer.gehoertZu(mannschaft)) {
				ergebnis.add(teilnehmer);
				continue;
			}
			TrainingDateiZeile zeile = nachName.remove(teilnehmer.namensSchluessel());
			ergebnis.add(zeile == null ? teilnehmer.mitAnwesenheit(false, "")
					: teilnehmer.mitAnwesenheit(zeile.anwesend(), zeile.formation()));
		}
		return new Ergebnis(ergebnis, nachName.values().stream().map(TrainingDateiZeile::name).toList());
	}

	/** Die Mannschaften im Blatt „Teilnehmer“ ohne Gäste, in der Reihenfolge ihres ersten Vorkommens. */
	static List<String> mannschaften(List<TrainingTeilnehmerZeile> teilnehmer) {
		Map<String, String> mannschaften = new LinkedHashMap<>();
		teilnehmer.stream().filter(t -> !t.istGast()).forEach(
				t -> mannschaften.putIfAbsent(TrainingTeilnehmerZeile.namensSchluessel(t.mannschaft()), t.mannschaft()));
		return List.copyOf(mannschaften.values());
	}
}
