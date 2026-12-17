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
 * Berechnet, wie aus der Spieler-DB vorgemerkte Spieler in die Stammspieler kommen (ohne UNO):
 * <ul>
 * <li>Über „Ganze Mannschaft übernehmen“ vorgemerkte Mannschaften werden angelegt, falls das Blatt „Mannschaften“ sie
 * noch nicht kennt.</li>
 * <li>Ein Spieler kommt in seine DB-Mannschaft, wenn es sie im Blatt gibt, sonst ist er Gast.</li>
 * <li>Ein schon vorhandener Name ist derselbe Spieler: Nur seine Mannschaft wird auf die DB-Mannschaft nachgezogen.
 * Zum Gast herabgestuft wird niemand, Anwesenheit bleibt.</li>
 * <li>Stammspieler, die nicht übernommen werden, bleiben unverändert. Erneutes Übernehmen ändert nichts.</li>
 * </ul>
 * Namen und Mannschaften werden ohne Randleerzeichen und ohne Groß-/Kleinschreibung verglichen; die Schreibweise im
 * Dokument bleibt.
 */
final class TrainingDbUebernahmePlan {

	/**
	 * @param neueMannschaften anzulegende Mannschaften, in der Reihenfolge der Übernahme
	 * @param stammspieler     alle Stammspieler nach der Übernahme
	 * @param neueSpieler      Anzahl angehängter Spieler
	 * @param davonGaeste      davon als Gast angehängt
	 * @param wechsel          Anzahl vorhandener Spieler mit nachgezogener Mannschaft
	 */
	record Ergebnis(List<String> neueMannschaften, List<TrainingStammspieler> stammspieler, int neueSpieler,
			int davonGaeste, int wechsel) {

		Ergebnis {
			neueMannschaften = List.copyOf(neueMannschaften);
			stammspieler = List.copyOf(stammspieler);
		}
	}

	private TrainingDbUebernahmePlan() {
	}

	/**
	 * @param mannschaften Namen der Mannschaften im Blatt „Mannschaften“ (ohne Gast)
	 * @param bestand      Stammspieler vor der Übernahme, ohne doppelte Namen
	 * @param eintraege    vorgemerkte Spieler
	 */
	static Ergebnis berechne(List<String> mannschaften, List<TrainingStammspieler> bestand,
			List<TrainingDbEintrag> eintraege) {
		Map<String, String> bekannt = new LinkedHashMap<>();
		mannschaften.forEach(name -> bekannt.putIfAbsent(TrainingStammspieler.namensSchluessel(name), name));
		List<String> neueMannschaften = new ArrayList<>();
		for (TrainingDbEintrag eintrag : eintraege) {
			String schluessel = TrainingStammspieler.namensSchluessel(eintrag.dbMannschaft());
			if (eintrag.mannschaftAnlegen() && !schluessel.isEmpty() && !bekannt.containsKey(schluessel)) {
				bekannt.put(schluessel, eintrag.dbMannschaft());
				neueMannschaften.add(eintrag.dbMannschaft());
			}
		}

		List<TrainingStammspieler> ergebnis = new ArrayList<>(bestand);
		int neueSpieler = 0;
		int davonGaeste = 0;
		int wechsel = 0;
		for (TrainingDbEintrag eintrag : eintraege) {
			Optional<String> mannschaft = Optional
					.ofNullable(bekannt.get(TrainingStammspieler.namensSchluessel(eintrag.dbMannschaft())));
			int vorhanden = indexVon(ergebnis, eintrag.name());
			if (vorhanden < 0) {
				ergebnis.add(new TrainingStammspieler(mannschaft.orElse(TrainingStammspieler.gastBezeichnung()),
						eintrag.name(), false, ""));
				neueSpieler++;
				davonGaeste += mannschaft.isEmpty() ? 1 : 0;
			} else if (mannschaft.isPresent() && !ergebnis.get(vorhanden).gehoertZu(mannschaft.get())) {
				ergebnis.set(vorhanden, ergebnis.get(vorhanden).inMannschaft(mannschaft.get()));
				wechsel++;
			}
		}
		return new Ergebnis(neueMannschaften, ergebnis, neueSpieler, davonGaeste, wechsel);
	}

	private static int indexVon(List<TrainingStammspieler> stammspieler, String name) {
		String schluessel = TrainingStammspieler.namensSchluessel(name);
		for (int index = 0; index < stammspieler.size(); index++) {
			if (stammspieler.get(index).namensSchluessel().equals(schluessel)) {
				return index;
			}
		}
		return -1;
	}
}
