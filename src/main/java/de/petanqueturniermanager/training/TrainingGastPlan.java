/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Berechnet ohne UNO, wie im Spieler-DB-Dialog vorgemerkte Spieler ins Blatt „Teilnehmer“ kommen. Alle sind danach
 * anwesend:
 * <ul>
 * <li>Steht der Spieler schon im Blatt (gleiche Spieler-Nr), wird er nur auf anwesend gesetzt.</li>
 * <li>Steht seine DB-Mannschaft im Blatt, kommt er ans Ende dieser Mannschaft. Gehört sie zum Verein, steht aber
 * (noch) nicht im Blatt, kommt er mit ihr ans Ende; beim Schreiben ordnet {@link TrainingMannschaften#sortiere} die
 * Mannschaft ein. Sonst wird er Gast am Ende des Blatts.</li>
 * </ul>
 * Erneutes Übernehmen ändert nichts.
 */
final class TrainingGastPlan {

	/**
	 * @param teilnehmer      alle Teilnehmer nach der Übernahme
	 * @param neu             Anzahl angehängter Spieler
	 * @param davonGaeste     davon als Gast angehängt
	 * @param jetztAnwesend   Anzahl vorhandener Spieler, die auf anwesend gesetzt wurden
	 */
	record Ergebnis(List<TrainingTeilnehmerZeile> teilnehmer, int neu, int davonGaeste, int jetztAnwesend) {

		Ergebnis {
			teilnehmer = List.copyOf(teilnehmer);
		}
	}

	private TrainingGastPlan() {
	}

	/**
	 * @param vereinsmannschaften die beim Start gemerkten Mannschaften des Vereins
	 */
	static Ergebnis berechne(List<TrainingTeilnehmerZeile> bestand, List<TrainingDbEintrag> eintraege,
			List<String> vereinsmannschaften) {
		List<String> mannschaften = TrainingMannschaften.alle(vereinsmannschaften, bestand);
		List<TrainingTeilnehmerZeile> ergebnis = new ArrayList<>(bestand);
		int neu = 0;
		int davonGaeste = 0;
		int jetztAnwesend = 0;
		for (TrainingDbEintrag eintrag : eintraege) {
			int vorhanden = indexVon(ergebnis, eintrag.spielerNr());
			if (vorhanden >= 0) {
				TrainingTeilnehmerZeile zeile = ergebnis.get(vorhanden);
				if (!zeile.anwesend()) {
					ergebnis.set(vorhanden, zeile.mitAnwesenheit(true, zeile.formation()));
					jetztAnwesend++;
				}
				continue;
			}
			Optional<String> mannschaft = TrainingMannschaften.finde(mannschaften, eintrag.dbMannschaft());
			if (mannschaft.isPresent()) {
				TrainingTeilnehmerZeile neuer = new TrainingTeilnehmerZeile(mannschaft.get(), eintrag.vorname(),
						eintrag.nachname(), true, "", eintrag.spielerNr());
				int letzter = letzterIndexVon(ergebnis, mannschaft.get());
				if (letzter < 0) {
					ergebnis.add(neuer);
				} else {
					ergebnis.add(letzter + 1, neuer);
				}
			} else {
				ergebnis.add(new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(),
						eintrag.vorname(), eintrag.nachname(), true, "", eintrag.spielerNr()));
				davonGaeste++;
			}
			neu++;
		}
		return new Ergebnis(ergebnis, neu, davonGaeste, jetztAnwesend);
	}

	private static int indexVon(List<TrainingTeilnehmerZeile> teilnehmer, int spielerNr) {
		for (int index = 0; index < teilnehmer.size(); index++) {
			if (teilnehmer.get(index).hatSpielerNr() && teilnehmer.get(index).spielerNr() == spielerNr) {
				return index;
			}
		}
		return -1;
	}

	private static int letzterIndexVon(List<TrainingTeilnehmerZeile> teilnehmer, String mannschaft) {
		int letzter = -1;
		for (int index = 0; index < teilnehmer.size(); index++) {
			if (teilnehmer.get(index).gehoertZu(mannschaft)) {
				letzter = index;
			}
		}
		return letzter;
	}
}
