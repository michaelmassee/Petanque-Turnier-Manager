/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.IntStream;

import de.petanqueturniermanager.helper.random.RandomSource;

/**
 * Verteilt die Partien einer Runde (bzw. eines Durchgangs) auf die Bahnen eines {@link BahnVorrat}.
 * <ul>
 * <li><b>Kein Vorrat</b> ({@code anzahlBahnen == 0}): Bahnen fortlaufend ab 1, gesperrte Bahnen werden
 * übersprungen. Ohne Sperrliste also {@code 1..n} wie bisher.</li>
 * <li><b>Weniger Partien als freie Bahnen</b>: Die Partien werden gleichmäßig über das ganze Gelände
 * {@code 1..anzahlBahnen} gespreizt. Jede ideale Position wird auf die nächstgelegene freie, noch unbelegte Bahn
 * verschoben (bei Gleichstand die kleinere), damit zwischen den Spielen wirklich Platz bleibt. Beispiel: 6 Partien
 * auf 10 Bahnen ergeben 1, 3, 5, 6, 8, 10.</li>
 * <li><b>Mindestens so viele Partien wie freie Bahnen</b>: Alle freien Bahnen werden belegt, überzählige Partien
 * bekommen fortlaufende Nummern hinter der höchsten Bahn ({@link BahnVergabe#anzahlUeberlauf()} &gt; 0). Die Vergabe
 * scheitert nie.</li>
 * </ul>
 */
public final class BahnVerteiler {

	private BahnVerteiler() {
		// Hilfsklasse
	}

	/**
	 * Ergebnis einer Bahnvergabe.
	 *
	 * @param bahnen          Bahnnummer je Partie, in Partie-Reihenfolge
	 * @param anzahlUeberlauf Anzahl Partien, die mangels freier Bahn eine Nummer hinter dem Vorrat bekommen haben
	 */
	public record BahnVergabe(List<Integer> bahnen, int anzahlUeberlauf) {

		public BahnVergabe {
			bahnen = List.copyOf(bahnen);
		}

		/** @return {@code true}, wenn mehr Partien als freie Bahnen vorhanden waren */
		public boolean hatUeberlauf() {
			return anzahlUeberlauf > 0;
		}
	}

	/**
	 * Bahnen aufsteigend in Partie-Reihenfolge (Modus „durchnummerieren“).
	 *
	 * @param vorrat      vorhandene Bahnen
	 * @param anzPartien  Anzahl Partien, die eine Bahn brauchen (ohne Freilose)
	 */
	public static BahnVergabe aufsteigend(BahnVorrat vorrat, int anzPartien) {
		checkArgument(anzPartien >= 0, "anzPartien darf nicht negativ sein");
		if (!vorrat.istAktiv()) {
			return new BahnVergabe(fortlaufendOhneGesperrte(vorrat, anzPartien), 0);
		}
		List<Integer> freie = vorrat.freieBahnen();
		if (anzPartien >= freie.size()) {
			int anzahlUeberlauf = anzPartien - freie.size();
			List<Integer> bahnen = new ArrayList<>(freie);
			bahnen.addAll(fortlaufend(vorrat.anzahlBahnen() + 1, anzahlUeberlauf));
			return new BahnVergabe(bahnen, anzahlUeberlauf);
		}
		return new BahnVergabe(gespreizt(vorrat.anzahlBahnen(), freie, anzPartien), 0);
	}

	/**
	 * Dieselben Bahnen wie {@link #aufsteigend}, aber zufällig auf die Partien verteilt (Modus „zufällig“). Mischt über
	 * {@link RandomSource}, ohne Vorrat in derselben Zufallsfolge wie die bisherige Vergabe {@code 1..n}.
	 *
	 * @param vorrat     vorhandene Bahnen
	 * @param anzPartien Anzahl Partien, die eine Bahn brauchen (ohne Freilose)
	 */
	public static BahnVergabe zufaellig(BahnVorrat vorrat, int anzPartien) {
		BahnVergabe aufsteigend = aufsteigend(vorrat, anzPartien);
		List<Integer> gemischt = new ArrayList<>(aufsteigend.bahnen());
		Collections.shuffle(gemischt, RandomSource.asJavaRandom());
		return new BahnVergabe(gemischt, aufsteigend.anzahlUeberlauf());
	}

	private static List<Integer> gespreizt(int anzahlBahnen, List<Integer> freie, int anzPartien) {
		TreeSet<Integer> unbelegt = new TreeSet<>(freie);
		List<Integer> belegt = new ArrayList<>(anzPartien);
		for (int i = 0; i < anzPartien; i++) {
			Integer bahn = naechsteBahn(unbelegt, idealePosition(anzahlBahnen, anzPartien, i));
			unbelegt.remove(bahn);
			belegt.add(bahn);
		}
		Collections.sort(belegt);
		return belegt;
	}

	/** Gleichmäßig über {@code 1..anzahlBahnen}, erste Partie auf Bahn 1, letzte auf der höchsten Bahn. */
	private static double idealePosition(int anzahlBahnen, int anzPartien, int index) {
		if (anzPartien == 1) {
			return 1;
		}
		return 1 + (double) index * (anzahlBahnen - 1) / (anzPartien - 1);
	}

	private static Integer naechsteBahn(TreeSet<Integer> unbelegt, double ideal) {
		Integer darunter = unbelegt.floor((int) Math.floor(ideal));
		Integer darueber = unbelegt.ceiling((int) Math.ceil(ideal));
		if (darunter == null) {
			return darueber;
		}
		if (darueber == null) {
			return darunter;
		}
		return ideal - darunter <= darueber - ideal ? darunter : darueber;
	}

	/** Ohne Vorrat: ab Bahn 1 aufwärts, jede gesperrte Bahn wird übersprungen. */
	private static List<Integer> fortlaufendOhneGesperrte(BahnVorrat vorrat, int anzahl) {
		return IntStream.iterate(1, bahn -> bahn + 1).filter(bahn -> !vorrat.gesperrteBahnen().contains(bahn))
				.limit(anzahl).boxed().toList();
	}

	private static List<Integer> fortlaufend(int start, int anzahl) {
		return IntStream.range(start, start + anzahl).boxed().toList();
	}
}
