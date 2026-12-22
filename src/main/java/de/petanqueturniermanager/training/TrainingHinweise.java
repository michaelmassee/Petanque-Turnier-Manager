/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.stream.IntStream;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Prüft die Zeilen des Blatts „Teilnehmer“ und liefert je Zeile höchstens einen Hinweis; Fehler gehen vor. Geprüft
 * werden nur Anwesende. Die Rotmarkierung einer zu großen Formation ist davon unabhängig
 * ({@link TrainingTeilnehmerBlatt#formationZuGrossBedingung}).
 */
final class TrainingHinweise {

	private TrainingHinweise() {
	}

	/** @return ein Eintrag je Zeile, in deren Reihenfolge */
	static List<TrainingHinweis> aus(List<TrainingTeilnehmerZeile> teilnehmer) {
		TrainingWuensche wuensche = TrainingWuensche.aus(teilnehmer);
		TrainingAnwesende anwesende = TrainingAnwesende.aus(teilnehmer);
		return IntStream.range(0, teilnehmer.size())
				.mapToObj(index -> hinweis(index, teilnehmer.get(index), wuensche, anwesende)).toList();
	}

	private static TrainingHinweis hinweis(int index, TrainingTeilnehmerZeile zeile, TrainingWuensche wuensche,
			TrainingAnwesende anwesende) {
		if (!zeile.anwesend()) {
			return TrainingHinweis.KEINER;
		}
		if (!zeile.hatSpielerNr()) {
			return new TrainingHinweis(TrainingHinweis.Art.FEHLER_SPIELER,
					I18n.get("training.hinweis.spieler.ohne.nr"));
		}
		if (wuensche.fehler().containsKey(index)) {
			return new TrainingHinweis(TrainingHinweis.Art.FEHLER_WUNSCH, wuensche.fehler().get(index));
		}
		if (wuensche.infos().containsKey(index)) {
			return new TrainingHinweis(TrainingHinweis.Art.INFO, wuensche.infos().get(index));
		}
		if (!zeile.formation().isEmpty() && !anwesende.istVollstaendig(zeile.formationsBezug())) {
			return new TrainingHinweis(TrainingHinweis.Art.INFO,
					I18n.get("training.hinweis.info.formation.einer", zeile.formation()));
		}
		return TrainingHinweis.KEINER;
	}
}
