/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;
import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.training.TrainingHinweis.Art;

/**
 * Prüft die Zeilen des Blatts „Teilnehmer“ und liefert je Zeile höchstens einen Hinweis; Fehler gehen vor. Geprüft
 * werden nur Anwesende.
 */
final class TrainingHinweise {

	private final List<TrainingTeilnehmerZeile> teilnehmer;
	private final List<List<String>> erfuellteWuensche;
	private final TrainingAnwesende anwesende;
	private final TrainingWuensche wuensche;
	/** Zeilenindizes je Spieler-Nr, nur Anwesende. */
	private final Map<Integer, List<Integer>> zeilenJeSpielerNr;

	private TrainingHinweise(List<TrainingTeilnehmerZeile> teilnehmer, List<List<String>> erfuellteWuensche) {
		this.teilnehmer = teilnehmer;
		this.erfuellteWuensche = erfuellteWuensche;
		anwesende = TrainingAnwesende.aus(teilnehmer);
		wuensche = TrainingWuensche.aus(teilnehmer);
		zeilenJeSpielerNr = zeilenJeSpielerNr(teilnehmer);
	}

	/**
	 * @param erfuellteWuensche je Zeile die in früheren Runden erfüllten Wünsche des Spielers
	 *                          ({@link TrainingRunden#leseErfuellteWuensche}); fehlende Zeilen haben keine
	 * @return ein Eintrag je Zeile, in deren Reihenfolge
	 */
	static List<TrainingHinweis> aus(List<TrainingTeilnehmerZeile> teilnehmer, List<List<String>> erfuellteWuensche) {
		return new TrainingHinweise(teilnehmer, erfuellteWuensche).alle();
	}

	private List<TrainingHinweis> alle() {
		List<TrainingHinweis> hinweise = IntStream.range(0, teilnehmer.size()).mapToObj(this::hinweis)
				.collect(Collectors.toList());
		zuWenigeAnwesende().ifPresent(info -> IntStream.range(0, teilnehmer.size())
				.filter(index -> teilnehmer.get(index).anwesend() && !hinweise.get(index).istFehler()).findFirst()
				.ifPresent(index -> hinweise.set(index, info)));
		return List.copyOf(hinweise);
	}

	/** Betrifft das ganze Blatt und steht bei der ersten anwesenden Zeile ohne Fehler; nicht, solange niemand da ist. */
	private Optional<TrainingHinweis> zuWenigeAnwesende() {
		long anzahl = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend).count();
		return anzahl == 0 || anzahl >= TrainingsAuslosung.MINDEST_ANWESENDE ? Optional.empty()
				: Optional.of(new TrainingHinweis(Art.INFO, I18n.get("training.hinweis.info.zu.wenige", anzahl,
						TrainingsAuslosung.MINDEST_ANWESENDE)));
	}

	private TrainingHinweis hinweis(int index) {
		TrainingTeilnehmerZeile zeile = teilnehmer.get(index);
		if (!zeile.anwesend()) {
			return TrainingHinweis.KEINER;
		}
		return pruefeFormation(zeile).or(() -> pruefeSpieler(zeile)).or(() -> pruefeWunsch(index, zeile))
				.or(() -> infoZurFormation(zeile)).orElse(TrainingHinweis.KEINER);
	}

	private Optional<TrainingHinweis> pruefeFormation(TrainingTeilnehmerZeile zeile) {
		long anzahl = anwesende.anzahl(zeile.formationsBezug());
		return anzahl <= TrainingTeilnehmerBlatt.MAX_SPIELER_JE_FORMATION ? Optional.empty()
				: Optional.of(new TrainingHinweis(Art.FEHLER_FORMATION, I18n.get("training.hinweis.formation.zu.gross",
						zeile.formation(), anzahl, TrainingTeilnehmerBlatt.MAX_SPIELER_JE_FORMATION)));
	}

	private Optional<TrainingHinweis> pruefeSpieler(TrainingTeilnehmerZeile zeile) {
		if (!zeile.hatSpielerNr()) {
			return Optional.of(new TrainingHinweis(Art.FEHLER_SPIELER, I18n.get("training.hinweis.spieler.ohne.nr")));
		}
		List<Integer> zeilen = zeilenJeSpielerNr.get(zeile.spielerNr());
		return zeilen.size() == 1 ? Optional.empty()
				: Optional.of(new TrainingHinweis(Art.FEHLER_SPIELER,
						I18n.get("training.hinweis.spieler.mehrfach", zeilenFuerMeldung(zeilen))));
	}

	private Optional<TrainingHinweis> pruefeWunsch(int index, TrainingTeilnehmerZeile zeile) {
		if (zeile.wunsch().istLeer()) {
			return Optional.empty();
		}
		String fehler = wuensche.fehler().get(index);
		if (fehler != null) {
			return Optional.of(new TrainingHinweis(Art.FEHLER_WUNSCH, fehler));
		}
		TrainingWunsch wunsch = zeile.alsWunsch();
		if (istErfuellt(wunsch)) {
			return Optional.of(new TrainingHinweis(Art.INFO,
					I18n.get("training.hinweis.info.gegner.gespielt", TrainingWuensche.anzeige(wunsch.ziel()))));
		}
		return Optional.ofNullable(wuensche.infos().get(index)).map(info -> new TrainingHinweis(Art.INFO, info));
	}

	/** Wie in der Auslosung: Mindestens zwei Anwesende der Formation hatten diesen Wunschgegner im selben Spiel. */
	private boolean istErfuellt(TrainingWunsch wunsch) {
		String formation = wunsch.von().schluessel();
		return IntStream.range(0, Math.min(teilnehmer.size(), erfuellteWuensche.size()))
				.filter(index -> teilnehmer.get(index).anwesend()
						&& teilnehmer.get(index).formationsBezug().schluessel().equals(formation))
				.boxed().flatMap(index -> erfuellteWuensche.get(index).stream())
				.filter(eintrag -> TrainingRunden.istErfuellterWunsch(eintrag, wunsch.ziel()))
				.collect(Collectors.groupingBy(eintrag -> eintrag, Collectors.counting())).values().stream()
				.anyMatch(gemeinsame -> gemeinsame >= TrainingFormation.DOUBLETTE);
	}

	private Optional<TrainingHinweis> infoZurFormation(TrainingTeilnehmerZeile zeile) {
		return zeile.formation().isEmpty() || anwesende.istVollstaendig(zeile.formationsBezug()) ? Optional.empty()
				: Optional.of(new TrainingHinweis(Art.INFO,
						I18n.get("training.hinweis.info.formation.einer", zeile.formation())));
	}

	/** Zeilenindizes der Anwesenden je Spieler-Nr, ohne Zeilen ohne Nummer. */
	static Map<Integer, List<Integer>> zeilenJeSpielerNr(List<TrainingTeilnehmerZeile> teilnehmer) {
		return IntStream.range(0, teilnehmer.size()).boxed()
				.filter(index -> teilnehmer.get(index).anwesend() && teilnehmer.get(index).hatSpielerNr())
				.collect(Collectors.groupingBy(index -> teilnehmer.get(index).spielerNr(), HashMap::new,
						Collectors.toList()));
	}

	/** Zeilennummern wie im Blatt, z.&nbsp;B. „3, 7“. */
	static String zeilenFuerMeldung(List<Integer> indizes) {
		return indizes.stream().map(TrainingTeilnehmerBlatt::zeileFuerMeldung).map(String::valueOf)
				.collect(Collectors.joining(", "));
	}
}
