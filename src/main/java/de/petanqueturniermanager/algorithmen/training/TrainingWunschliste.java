/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.List;

/**
 * Die offenen Wunschgegner einer Runde und was sie für Paarung und Spielfrei bedeuten. Ein Wunsch gilt einmal am Tag:
 * Hat die Formation (mindestens zwei ihrer Spieler) den Wunschgegner in einer früheren Runde schon bekommen, ist er
 * nicht mehr offen.
 */
final class TrainingWunschliste {

	/** So viele Spieler müssen übereinstimmen, damit eine Formation als dieselbe wie in einer früheren Runde gilt. */
	private static final int GEMEINSAME_SPIELER = TrainingFormation.DOUBLETTE;

	private final List<TrainingWunsch> offen;

	private TrainingWunschliste(List<TrainingWunsch> offen) {
		this.offen = List.copyOf(offen);
	}

	static TrainingWunschliste leer() {
		return new TrainingWunschliste(List.of());
	}

	/** Die Wünsche, die in den früheren Runden noch nicht erfüllt wurden. */
	static TrainingWunschliste offene(List<TrainingWunsch> wuensche, List<TrainingTeilnehmer> anwesende,
			TrainingVerlauf verlauf) {
		return new TrainingWunschliste(wuensche.stream().filter(wunsch -> {
			List<Integer> spieler = anwesende.stream().filter(wunsch.von()::enthaelt).map(TrainingTeilnehmer::nr)
					.toList();
			return !verlauf.istWunschErfuellt(spieler, wunsch.ziel().schluessel(), GEMEINSAME_SPIELER);
		}).toList());
	}

	boolean istLeer() {
		return offen.isEmpty();
	}

	/** Anzahl der Wünsche, welche die Begegnung erfüllt: 2, wenn sich beide Formationen gegenseitig wünschen. */
	int erfuellt(TrainingFormation a, TrainingFormation b) {
		return (int) offen.stream().filter(wunsch -> wunsch.istErfuelltDurch(a, b)).count();
	}

	List<TrainingWunsch> erfuellteIn(List<TrainingFormation[]> paarungen) {
		return offen.stream().filter(wunsch -> istErfuelltIn(wunsch, paarungen)).toList();
	}

	List<TrainingWunsch> unerfuellteIn(List<TrainingFormation[]> paarungen) {
		return offen.stream().filter(wunsch -> !istErfuelltIn(wunsch, paarungen)).toList();
	}

	private static boolean istErfuelltIn(TrainingWunsch wunsch, List<TrainingFormation[]> paarungen) {
		return paarungen.stream().anyMatch(paar -> wunsch.istErfuelltDurch(paar[0], paar[1]));
	}

	/**
	 * Schutz vor „spielfrei“, größer ist wichtiger: 2 für den einzigen möglichen Wunschgegner einer anderen Formation
	 * (ohne ihn ist deren Wunsch unerfüllbar), 1 für eine Formation, deren Wunschgegner da ist, sonst 0.
	 */
	int schutzVorSpielfrei(TrainingFormation formation, List<TrainingFormation> alle) {
		int schutz = 0;
		for (TrainingWunsch wunsch : offen) {
			List<TrainingFormation> gegner = alle.stream()
					.filter(kandidat -> wunsch.ziel().passtAuf(kandidat) && !wunsch.von().passtAuf(kandidat)).toList();
			boolean wuenschendeSpielt = alle.stream().anyMatch(wunsch.von()::passtAuf);
			if (wuenschendeSpielt && gegner.size() == 1 && gegner.contains(formation)) {
				return 2;
			}
			if (!gegner.isEmpty() && wunsch.von().passtAuf(formation)) {
				schutz = 1;
			}
		}
		return schutz;
	}
}
