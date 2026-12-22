/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

import de.petanqueturniermanager.algorithmen.common.MaximalePaarung;

/**
 * Paart die spielbaren Formationen einer Runde mit den geringsten Kosten. Die Kosten einer Begegnung sind
 * lexikografisch: zuerst die Wunschgegner (gegenseitige vor einseitigen), dann die Zahl der Spielerpaare, die schon gegeneinander gespielt haben, dann Doublette gegen
 * Triplette, dann ein Spiel innerhalb einer Mannschaft. Gezählt werden also wiederholte <em>Spielerpaare</em>, nicht
 * wiederholte Begegnungen: Eine Begegnung mit vier bekannten Gegnerpaaren ist schlechter als zwei mit je einem.
 * <p>
 * Bis {@link #MAX_EXAKT} Formationen wird exakt über alle Paarungen optimiert (dynamische Programmierung über
 * Teilmengen); darüber verbessert ein Paartausch-Verfahren die übergebenen Startpaarungen, bis kein Tausch zweier
 * Begegnungen die Kosten mehr senkt. Gleich gute Paarungen entscheidet die zufällige Reihenfolge.
 */
final class TrainingPaarungOptimierer {

	/** Bis zu dieser Zahl Formationen ist die exakte Optimierung schnell genug (2^14 Teilmengen). */
	static final int MAX_EXAKT = 14;

	/**
	 * Gewichte der lexikografischen Kosten. Sie trennen die Kriterien, solange eine Runde weniger als
	 * {@link #MAX_BEGEGNUNGEN} Begegnungen hat: Die Summe aller niedrigeren Kriterien bleibt kleiner als eine Einheit
	 * des nächsthöheren.
	 */
	private static final long GEWICHT_INNERHALB = 1;
	private static final long GEWICHT_DOUBLETTE_GEGEN_TRIPLETTE = 1_000;
	private static final long GEWICHT_GEGNERPAAR = 1_000_000;
	private static final long GEWICHT_UNERFUELLTER_WUNSCH = 100_000_000_000L;
	private static final long GEWICHT_NICHT_GEGENSEITIG = 1_000_000_000_000_000L;
	private static final int MAX_BEGEGNUNGEN = 1_000;
	/** Höchstens so viele Wünsche erfüllt eine Begegnung: die beider Formationen. */
	private static final int GEGENSEITIG = 2;
	/** Mindestzahl der Startpaarungen des Tausch-Verfahrens, wenn es offene Wunschgegner gibt. */
	private static final int VERSUCHE_MIT_WUENSCHEN = 30;

	private final TrainingVerlauf verlauf;
	private final TrainingWunschliste wuensche;
	private final Random random;
	/** Kosten je Formation und Gegner für das Tausch-Verfahren, das dieselben Begegnungen sehr oft vergleicht. */
	private final Map<TrainingFormation, Map<TrainingFormation, Long>> gemerkteKosten = new IdentityHashMap<>();

	TrainingPaarungOptimierer(TrainingVerlauf verlauf, TrainingWunschliste wuensche, Random random) {
		this.verlauf = verlauf;
		this.wuensche = wuensche;
		this.random = random;
	}

	/**
	 * @param formationen   gerade Anzahl spielbarer Formationen
	 * @param startPaarung  liefert je Aufruf eine (zufällige) Startpaarung für das Tausch-Verfahren
	 * @param versuche      Anzahl Startpaarungen oberhalb von {@link #MAX_EXAKT}
	 * @return die Paarung mit den geringsten Kosten
	 */
	List<TrainingFormation[]> paare(List<TrainingFormation> formationen,
			Supplier<List<TrainingFormation[]>> startPaarung, int versuche) {
		checkArgument(formationen.size() % 2 == 0, "Keine gerade Anzahl Formationen: %s", formationen.size());
		checkArgument(formationen.size() / 2 < MAX_BEGEGNUNGEN, "Zu viele Formationen: %s", formationen.size());
		if (formationen.size() <= MAX_EXAKT) {
			return exakt(formationen);
		}
		List<TrainingFormation[]> beste = null;
		long wenigsteKosten = Long.MAX_VALUE;
		merkeKosten(formationen);
		List<TrainingFormation[]> wunschpaare = wunschpaare(formationen);
		int starts = wuensche.istLeer() ? versuche : Math.max(versuche, VERSUCHE_MIT_WUENSCHEN);
		for (int versuch = 0; versuch < starts; versuch++) {
			// Der erste Start enthält die größtmögliche Zahl gegenseitiger Wünsche; ein Tausch verringert sie nie.
			List<TrainingFormation[]> wunschreihenfolge = versuch == 0 ? mitGegenseitigenZuerst(formationen, wunschpaare)
					: gemischt(wunschpaare);
			List<TrainingFormation[]> paarung = verbessereDurchTausch(
					mitWunschpaarungen(startPaarung.get(), wunschreihenfolge));
			long kosten = kosten(paarung);
			if (kosten < wenigsteKosten) {
				wenigsteKosten = kosten;
				beste = paarung;
			}
		}
		return beste == null ? List.of() : beste;
	}

	private void merkeKosten(List<TrainingFormation> formationen) {
		for (TrainingFormation a : formationen) {
			Map<TrainingFormation, Long> jeGegner = new IdentityHashMap<>();
			formationen.stream().filter(b -> b != a).forEach(b -> jeGegner.put(b, berechneKosten(a, b)));
			gemerkteKosten.put(a, jeGegner);
		}
	}

	/** Kosten einer Begegnung, siehe Klassenbeschreibung. */
	long kosten(TrainingFormation a, TrainingFormation b) {
		Long gemerkt = gemerkteKosten.getOrDefault(a, Map.of()).get(b);
		return gemerkt == null ? berechneKosten(a, b) : gemerkt;
	}

	private long berechneKosten(TrainingFormation a, TrainingFormation b) {
		TrainingSpiel spiel = new TrainingSpiel(1, a, b);
		return gegnerpaare(a, b) * GEWICHT_GEGNERPAAR
				+ (spiel.istDoubletteGegenTriplette() ? GEWICHT_DOUBLETTE_GEGEN_TRIPLETTE : 0)
				+ (spiel.istInnerhalbEinerMannschaft() ? GEWICHT_INNERHALB : 0) + wunschKosten(a, b);
	}

	/** Gemessen am Ideal, dass sich in jeder Begegnung beide Formationen wünschen; ohne Wünsche immer 0. */
	private long wunschKosten(TrainingFormation a, TrainingFormation b) {
		if (wuensche.istLeer()) {
			return 0;
		}
		int erfuellt = wuensche.erfuellt(a, b);
		return (GEGENSEITIG - erfuellt) * GEWICHT_UNERFUELLTER_WUNSCH
				+ (erfuellt == GEGENSEITIG ? 0 : GEWICHT_NICHT_GEGENSEITIG);
	}

	long kosten(List<TrainingFormation[]> paarung) {
		return paarung.stream().mapToLong(paar -> kosten(paar[0], paar[1])).sum();
	}

	/** Spielerpaare beider Formationen, die schon gegeneinander gespielt haben. */
	int gegnerpaare(TrainingFormation a, TrainingFormation b) {
		int wiederholungen = 0;
		for (int x : a.spielerNr()) {
			for (int y : b.spielerNr()) {
				if (verlauf.gegner(x, y) > 0) {
					wiederholungen++;
				}
			}
		}
		return wiederholungen;
	}

	// ── Exakt über Teilmengen ────────────────────────────────────────────────────────────────

	private List<TrainingFormation[]> exakt(List<TrainingFormation> formationen) {
		List<TrainingFormation> reihenfolge = new ArrayList<>(formationen);
		Collections.shuffle(reihenfolge, random);
		int anzahl = reihenfolge.size();
		long[][] kosten = new long[anzahl][anzahl];
		for (int i = 0; i < anzahl; i++) {
			for (int j = i + 1; j < anzahl; j++) {
				kosten[i][j] = kosten(reihenfolge.get(i), reihenfolge.get(j));
				kosten[j][i] = kosten[i][j];
			}
		}
		long[] minimum = new long[1 << anzahl];
		int[] partner = new int[1 << anzahl];
		Arrays.fill(minimum, -1);
		int alle = (1 << anzahl) - 1;
		restKosten(alle, kosten, minimum, partner);

		List<TrainingFormation[]> paarung = new ArrayList<>();
		for (int offen = alle; offen != 0;) {
			int erste = Integer.numberOfTrailingZeros(offen);
			int zweite = partner[offen];
			paarung.add(new TrainingFormation[] { reihenfolge.get(erste), reihenfolge.get(zweite) });
			offen &= ~(1 << erste) & ~(1 << zweite);
		}
		return paarung;
	}

	/** Geringste Kosten, die noch offenen Formationen (Bitmaske) zu paaren; merkt den Partner der ersten offenen. */
	private static long restKosten(int offen, long[][] kosten, long[] minimum, int[] partner) {
		if (offen == 0) {
			return 0;
		}
		if (minimum[offen] >= 0) {
			return minimum[offen];
		}
		int erste = Integer.numberOfTrailingZeros(offen);
		int ohneErste = offen & ~(1 << erste);
		long bestes = Long.MAX_VALUE;
		for (int rest = ohneErste; rest != 0; rest &= rest - 1) {
			int zweite = Integer.numberOfTrailingZeros(rest);
			long summe = kosten[erste][zweite] + restKosten(ohneErste & ~(1 << zweite), kosten, minimum, partner);
			if (summe < bestes) {
				bestes = summe;
				partner[offen] = zweite;
			}
		}
		minimum[offen] = bestes;
		return bestes;
	}

	// ── Paartausch ───────────────────────────────────────────────────────────────────────────

	/** Alle Begegnungen, die mindestens einen Wunsch erfüllen. */
	private List<TrainingFormation[]> wunschpaare(List<TrainingFormation> formationen) {
		List<TrainingFormation[]> wunschpaare = new ArrayList<>();
		if (wuensche.istLeer()) {
			return wunschpaare;
		}
		for (int i = 0; i < formationen.size(); i++) {
			for (int j = i + 1; j < formationen.size(); j++) {
				if (wuensche.erfuellt(formationen.get(i), formationen.get(j)) > 0) {
					wunschpaare.add(new TrainingFormation[] { formationen.get(i), formationen.get(j) });
				}
			}
		}
		return wunschpaare;
	}

	/** Zufällige Reihenfolge, gegenseitige Wünsche vor einseitigen. */
	private List<TrainingFormation[]> gemischt(List<TrainingFormation[]> wunschpaare) {
		if (wunschpaare.isEmpty()) {
			return wunschpaare;
		}
		List<TrainingFormation[]> gemischt = new ArrayList<>(wunschpaare);
		Collections.shuffle(gemischt, random);
		gemischt.sort(Comparator.comparingInt(paar -> -wuensche.erfuellt(paar[0], paar[1])));
		return gemischt;
	}

	/** Wie {@link #gemischt}, davor so viele miteinander verträgliche gegenseitige Wünsche wie möglich. */
	private List<TrainingFormation[]> mitGegenseitigenZuerst(List<TrainingFormation> formationen,
			List<TrainingFormation[]> wunschpaare) {
		List<TrainingFormation[]> reihenfolge = new ArrayList<>();
		if (wunschpaare.stream().anyMatch(paar -> wuensche.erfuellt(paar[0], paar[1]) == GEGENSEITIG)) {
			MaximalePaarung
					.paare(formationen.size(),
							(a, b) -> wuensche.erfuellt(formationen.get(a), formationen.get(b)) == GEGENSEITIG)
					.forEach(paar -> reihenfolge
							.add(new TrainingFormation[] { formationen.get(paar[0]), formationen.get(paar[1]) }));
		}
		reihenfolge.addAll(gemischt(wunschpaare));
		return reihenfolge;
	}

	/**
	 * Setzt in der Startpaarung Wunschbegegnungen in der angegebenen Reihenfolge um. Die übrigen Begegnungen bleiben; Formationen, die dadurch ihren Gegner verlieren, treffen aufeinander.
	 */
	private List<TrainingFormation[]> mitWunschpaarungen(List<TrainingFormation[]> start,
			List<TrainingFormation[]> wunschpaare) {
		if (wunschpaare.isEmpty()) {
			return start;
		}
		List<TrainingFormation[]> paarung = new ArrayList<>();
		Set<TrainingFormation> vergeben = new HashSet<>();
		for (TrainingFormation[] paar : wunschpaare) {
			if (!vergeben.contains(paar[0]) && !vergeben.contains(paar[1])) {
				paarung.add(paar);
				Collections.addAll(vergeben, paar);
			}
		}
		List<TrainingFormation> ohneGegner = new ArrayList<>();
		for (TrainingFormation[] paar : start) {
			List<TrainingFormation> frei = Arrays.stream(paar).filter(f -> !vergeben.contains(f)).toList();
			if (frei.size() == paar.length) {
				paarung.add(paar);
			} else {
				ohneGegner.addAll(frei);
			}
		}
		for (int i = 0; i < ohneGegner.size(); i += 2) {
			paarung.add(new TrainingFormation[] { ohneGegner.get(i), ohneGegner.get(i + 1) });
		}
		return paarung;
	}

	/**
	 * Tauscht die Gegner zweier Begegnungen, solange das die Kosten senkt: Aus (a–b, c–d) wird a–c, b–d oder a–d, b–c.
	 */
	List<TrainingFormation[]> verbessereDurchTausch(List<TrainingFormation[]> start) {
		List<TrainingFormation[]> paarung = new ArrayList<>(start.stream().map(TrainingFormation[]::clone).toList());
		boolean verbessert = true;
		while (verbessert) {
			verbessert = false;
			for (int p = 0; p < paarung.size(); p++) {
				for (int q = p + 1; q < paarung.size(); q++) {
					verbessert |= tauscheWennBesser(paarung, p, q);
				}
			}
		}
		return paarung;
	}

	private boolean tauscheWennBesser(List<TrainingFormation[]> paarung, int p, int q) {
		TrainingFormation a = paarung.get(p)[0];
		TrainingFormation b = paarung.get(p)[1];
		TrainingFormation c = paarung.get(q)[0];
		TrainingFormation d = paarung.get(q)[1];
		long jetzt = kosten(a, b) + kosten(c, d);
		long ueberKreuz = kosten(a, c) + kosten(b, d);
		long gegenueber = kosten(a, d) + kosten(b, c);
		if (ueberKreuz < jetzt && ueberKreuz <= gegenueber) {
			paarung.set(p, new TrainingFormation[] { a, c });
			paarung.set(q, new TrainingFormation[] { b, d });
			return true;
		}
		if (gegenueber < jetzt) {
			paarung.set(p, new TrainingFormation[] { a, d });
			paarung.set(q, new TrainingFormation[] { b, c });
			return true;
		}
		return false;
	}
}
