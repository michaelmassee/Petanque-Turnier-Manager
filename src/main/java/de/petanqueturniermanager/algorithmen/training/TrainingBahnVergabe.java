/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.helper.random.RandomSource;

/**
 * Bahnen eines Trainingsspiels mit Lieblingsbahnen der Vereinsmannschaften. Jede Begegnung bekommt zuerst eine
 * freie Bahn aus dem Bereich der vorrangigen Mannschaft (ungerade Runden: Mannschaft A; gerade Runden: Mannschaft B), dann aus
 * dem Bereich der anderen, sonst eine übrige Bahn – aufsteigend oder zufällig wie der Bahnmodus. Gesperrte Bahnen und
 * Bahnen außerhalb des Vorrats werden nie vergeben; reichen die Bahnen nicht, geht es über dem Vorrat weiter. Gäste
 * haben keinen Bereich, spielfreie Formationen keine Bahn.
 */
public final class TrainingBahnVergabe {

	private TrainingBahnVergabe() {
	}

	/**
	 * @param spiele      Begegnungen in Zeilenreihenfolge
	 * @param rundeNr     Nummer der Runde am Tag (ab 1), bestimmt die vorrangige Mannschaft
	 * @param vorrat      Bahnen des Platzes
	 * @param bereiche    Lieblingsbahnen je Mannschaft (Name wie im Blatt, Groß-/Kleinschreibung egal)
	 * @param zufaellig   {@code true} im Bahnmodus „zufällig“, sonst aufsteigend
	 * @return Bahn je Zeile; leer für spielfrei
	 */
	public static List<Optional<Integer>> vergib(List<TrainingSpiel> spiele, int rundeNr, BahnVorrat vorrat,
			Map<String, ? extends Set<Integer>> bereiche, boolean zufaellig) {
		Map<String, Set<Integer>> nachSchluessel = new HashMap<>();
		bereiche.forEach((name, bahnen) -> nachSchluessel.put(TrainingTeilnehmer.normalisiere(name), bahnen));
		int anzPartien = (int) spiele.stream().filter(s -> !s.istSpielfrei()).count();
		TreeSet<Integer> frei = new TreeSet<>(verfuegbareBahnen(vorrat, nachSchluessel, anzPartien));
		boolean vorrangB = rundeNr % 2 == 0;

		List<Optional<Integer>> bahnen = new ArrayList<>(Collections.nCopies(spiele.size(), Optional.empty()));
		List<Integer> ohneBereich = new ArrayList<>();
		for (int index = 0; index < spiele.size(); index++) {
			TrainingSpiel spiel = spiele.get(index);
			if (spiel.istSpielfrei()) {
				continue;
			}
			TrainingFormation b = spiel.b().orElseThrow();
			TrainingFormation erste = vorrangB ? b : spiel.a();
			TrainingFormation zweite = vorrangB ? spiel.a() : b;
			Optional<Integer> bahn = ausBereich(frei, nachSchluessel, erste)
					.or(() -> ausBereich(frei, nachSchluessel, zweite));
			if (bahn.isPresent()) {
				frei.remove(bahn.get());
				bahnen.set(index, bahn);
			} else {
				ohneBereich.add(index);
			}
		}
		List<Integer> rest = new ArrayList<>(frei);
		if (zufaellig) {
			Collections.shuffle(rest, RandomSource.asJavaRandom());
		}
		// nur mit Vorrat möglich: ohne Vorrat hat der Pool mindestens so viele Bahnen wie Begegnungen
		int ueberlauf = vorrat.anzahlBahnen();
		for (int i = 0; i < ohneBereich.size(); i++) {
			int bahn = i < rest.size() ? rest.get(i) : ++ueberlauf;
			bahnen.set(ohneBereich.get(i), Optional.of(bahn));
		}
		return bahnen;
	}

	/** Mit Vorrat dessen freie Bahnen; ohne Vorrat so viele Bahnen ab 1, wie Begegnungen und Bereiche brauchen. */
	private static List<Integer> verfuegbareBahnen(BahnVorrat vorrat, Map<String, Set<Integer>> bereiche,
			int anzPartien) {
		if (vorrat.istAktiv()) {
			return vorrat.freieBahnen();
		}
		int hoechsteBereichsbahn = bereiche.values().stream().flatMap(Set::stream).mapToInt(Integer::intValue).max()
				.orElse(0);
		List<Integer> bahnen = new ArrayList<>();
		for (int bahn = 1; bahnen.size() < anzPartien || bahn <= hoechsteBereichsbahn; bahn++) {
			if (!vorrat.gesperrteBahnen().contains(bahn)) {
				bahnen.add(bahn);
			}
		}
		return bahnen;
	}

	private static Optional<Integer> ausBereich(TreeSet<Integer> frei, Map<String, Set<Integer>> bereiche,
			TrainingFormation formation) {
		Set<Integer> bereich = bereiche.getOrDefault(formation.mannschaftSchluessel(), Set.of());
		return frei.stream().filter(bereich::contains).findFirst();
	}
}
