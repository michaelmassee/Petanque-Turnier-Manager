/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Übernimmt eine Spielführer-Datei in das Blatt „Teilnehmer“. Die Datei bestimmt Anwesenheit und Formation der
 * Spieler, die im Blatt in ihrer Mannschaft stehen. Die Datei enthält alle Spieler, die beim Erstellen in der
 * Mannschaft standen; wer im Blatt in der Mannschaft steht, aber nicht in der Datei, ist erst danach dazugekommen
 * (umgesetzt oder aus der Spieler-DB übernommen) und bleibt unverändert. Das Blatt hat Vorrang: Spieler, die
 * inzwischen in einer anderen Mannschaft stehen, und Namen, die es im Blatt nicht gibt, werden nicht übernommen.
 * Erneutes Übernehmen derselben Datei ändert nichts.
 */
final class TrainingAbgleich {

	/**
	 * @param teilnehmer alle Teilnehmer nach der Übernahme
	 * @param umgesetzte Spieler aus der Datei, die im Blatt inzwischen in einer anderen Mannschaft stehen, als
	 *                   „Name (Mannschaft)“
	 * @param unbekannte Namen aus der Datei, die es im Blatt nicht gibt
	 */
	record Ergebnis(List<TrainingTeilnehmerZeile> teilnehmer, List<String> umgesetzte, List<String> unbekannte) {

		Ergebnis {
			teilnehmer = List.copyOf(teilnehmer);
			umgesetzte = List.copyOf(umgesetzte);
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
			TrainingDateiZeile zeile = teilnehmer.gehoertZu(mannschaft) ? nachName.remove(teilnehmer.namensSchluessel())
					: null;
			ergebnis.add(zeile == null ? teilnehmer : teilnehmer.mitAnwesenheit(zeile.anwesend(), zeile.formation()));
		}

		List<String> umgesetzte = new ArrayList<>();
		List<String> unbekannte = new ArrayList<>();
		for (TrainingDateiZeile uebrig : nachName.values()) {
			Optional<TrainingTeilnehmerZeile> imBlatt = bestand.stream()
					.filter(teilnehmer -> teilnehmer.namensSchluessel()
							.equals(TrainingTeilnehmerZeile.namensSchluessel(uebrig.name())))
					.findFirst();
			if (imBlatt.isPresent()) {
				umgesetzte.add(uebrig.name() + " (" + imBlatt.get().mannschaftOderGast() + ")");
			} else {
				unbekannte.add(uebrig.name());
			}
		}
		return new Ergebnis(ergebnis, umgesetzte, unbekannte);
	}
}
