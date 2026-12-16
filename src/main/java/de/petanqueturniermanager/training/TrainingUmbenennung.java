/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Zieht umbenannte Mannschaften in den Spielerzeilen nach, UNO-frei. Der Name jeder Mannschaft vom letzten Lauf
 * steht je UUID als JSON in einer Dokument-Property; weicht der aktuelle Name ab, werden alle Spieler mit dem alten
 * Namen auf den neuen umgestellt. Getauschte Namen funktionieren, weil jede Spielerzeile genau einmal umgestellt wird.
 */
final class TrainingUmbenennung {

	/** Dokument-Property mit dem Namen je Mannschafts-UUID vom letzten Lauf. */
	static final String PROPERTY = "PTM Training Mannschaftsnamen";

	private static final Gson GSON = new Gson();
	private static final Type NAMEN_TYP = new TypeToken<Map<String, String>>() {
	}.getType();

	/**
	 * @param stammspieler Spieler nach der Umstellung
	 * @param umgestellt   Anzahl umgestellter Spielerzeilen
	 */
	record Ergebnis(List<TrainingStammspieler> stammspieler, int umgestellt) {
	}

	private TrainingUmbenennung() {
	}

	/** @return Name je UUID; leer bei fehlender oder unlesbarer Property */
	static Map<String, String> leseNamen(String json) {
		if (json == null || json.isBlank()) {
			return Map.of();
		}
		try {
			Map<String, String> namen = GSON.fromJson(json, NAMEN_TYP);
			return namen == null ? Map.of() : namen;
		} catch (JsonParseException e) {
			return Map.of();
		}
	}

	static String alsJson(List<TrainingMannschaft> mannschaften) {
		Map<String, String> namen = new LinkedHashMap<>();
		mannschaften.forEach(m -> namen.put(m.uuid(), m.name()));
		return GSON.toJson(namen);
	}

	static Ergebnis wendeAn(List<TrainingStammspieler> stammspieler, Map<String, String> alteNamen,
			List<TrainingMannschaft> mannschaften) {
		Map<String, String> neuerNameJeAltemNamen = new HashMap<>();
		for (TrainingMannschaft mannschaft : mannschaften) {
			String alt = alteNamen.get(mannschaft.uuid());
			if (alt != null && !alt.isBlank() && !alt.equals(mannschaft.name())) {
				neuerNameJeAltemNamen.put(TrainingStammspieler.namensSchluessel(alt), mannschaft.name());
			}
		}
		if (neuerNameJeAltemNamen.isEmpty()) {
			return new Ergebnis(stammspieler, 0);
		}
		List<TrainingStammspieler> ergebnis = new ArrayList<>();
		int umgestellt = 0;
		for (TrainingStammspieler spieler : stammspieler) {
			String neu = spieler.istGast() ? null
					: neuerNameJeAltemNamen.get(TrainingStammspieler.namensSchluessel(spieler.mannschaft()));
			if (neu == null) {
				ergebnis.add(spieler);
			} else {
				ergebnis.add(new TrainingStammspieler(neu, spieler.name(), spieler.anwesend(), spieler.formation()));
				umgestellt++;
			}
		}
		return new Ergebnis(ergebnis, umgestellt);
	}
}
