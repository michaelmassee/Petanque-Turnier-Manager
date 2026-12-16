/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Übernimmt eine Spielführer-Datei in die Stammspieler. Die Datei bestimmt Anwesenheit und
 * Formation ihrer Mannschaft: Wer in der Datei fehlt, gilt als nicht anwesend und bleibt erhalten.
 * Neue Namen werden als Stammspieler der Mannschaft angehängt. Erneutes Übernehmen derselben Datei
 * ändert nichts.
 */
final class TrainingAbgleich {

	/**
	 * @param stammspieler alle Stammspieler nach der Übernahme
	 * @param neueSpieler  Anzahl angehängter Spieler
	 */
	record Ergebnis(List<TrainingStammspieler> stammspieler, int neueSpieler) {
	}

	private TrainingAbgleich() {
	}

	/**
	 * @param bestand    Stammspieler vor der Übernahme
	 * @param mannschaft Mannschaft in der Schreibweise des Stammspieler-Blatts
	 * @param zeilen     Spielerzeilen der Datei, ohne doppelte Namen
	 */
	static Ergebnis uebernehme(List<TrainingStammspieler> bestand, String mannschaft,
			List<TrainingDateiZeile> zeilen) {
		Map<String, TrainingDateiZeile> nachName = new HashMap<>();
		zeilen.forEach(zeile -> nachName.put(TrainingStammspieler.namensSchluessel(zeile.name()), zeile));

		List<TrainingStammspieler> ergebnis = new ArrayList<>();
		for (TrainingStammspieler spieler : bestand) {
			if (!spieler.gehoertZu(mannschaft)) {
				ergebnis.add(spieler);
				continue;
			}
			TrainingDateiZeile zeile = nachName.remove(spieler.namensSchluessel());
			ergebnis.add(zeile == null ? spieler.mitAnwesenheit(false, "")
					: spieler.mitAnwesenheit(zeile.anwesend(), zeile.formation()));
		}
		int neueSpieler = 0;
		for (TrainingDateiZeile zeile : zeilen) {
			if (nachName.containsKey(TrainingStammspieler.namensSchluessel(zeile.name()))) {
				ergebnis.add(new TrainingStammspieler(mannschaft, zeile.name(), zeile.anwesend(), zeile.formation()));
				neueSpieler++;
			}
		}
		return new Ergebnis(ergebnis, neueSpieler);
	}
}
