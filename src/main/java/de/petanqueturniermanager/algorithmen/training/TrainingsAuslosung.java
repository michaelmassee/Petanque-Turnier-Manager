/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;

import de.petanqueturniermanager.algorithmen.common.WiederholungsarmePaarung;
import de.petanqueturniermanager.helper.random.RandomSource;

/**
 * Lost die Anwesenden eines Trainingstags in Doubletten/Tripletten aus und paart diese zu Spielen.
 * Regeln (siehe {@code turniersysteme/18_Training.md}):
 * <ol>
 * <li>Feste Formationen (gleicher Eintrag in „Formation“ innerhalb einer Mannschaft) bleiben
 * unverändert. Mehr als drei Anwesende sind ein Fehler; ein einzelner Anwesender wird automatisch
 * eingeteilt.</li>
 * <li>Gäste füllen zuerst Mannschaften mit ungerader Spielerzahl auf, die übrigen bilden eigene
 * Formationen.</li>
 * <li>Pro Mannschaft werden Doubletten gebildet, bei ungerader Zahl eine Triplette. Ein einzelner
 * Übriger stockt eine Doublette zur Triplette auf, bevorzugt in seiner Mannschaft; sonst gibt eine automatische
 * Triplette einen Spieler an ihn ab. Gibt es nur feste Formationen, stockt er eine feste Doublette auf; ist die
 * einzige Formation eine feste Triplette, werden sie und er zu zwei Doubletten.</li>
 * <li>Bei ungerader Formationszahl wird eine automatische Doublette aufgelöst, ihre Spieler stocken
 * zwei andere Doubletten auf. Hilfsweise werden zwei Tripletten zu drei Doubletten. Geht beides
 * nicht, hat eine Formation spielfrei.</li>
 * <li>Gepaart wird zuerst nach gleicher Größe, dann möglichst gegen eine andere Mannschaft.</li>
 * <li>Weitere Spiele des Tages behalten die Formationen. Sie vermeiden zuerst Gegner aus früheren Spielen, dann gelten
 * die Regeln der ersten Runde; spielfrei hat, wer bisher am seltensten spielfrei war.</li>
 * </ol>
 */
public final class TrainingsAuslosung {

	public static final int MINDEST_ANWESENDE = 4;
	public static final int MAX_SPIELE = 3;

	/** Zufällige Kandidatenreihenfolgen je Folgerunde; die beste Paarung gewinnt. */
	private static final int VERSUCHE_FOLGERUNDE = 200;

	private final Random random = RandomSource.asJavaRandom();

	/** Formation im Aufbau; Spieler lassen sich noch hinzufügen. */
	private static final class Gruppe {
		private final String mannschaft;
		private final String mannschaftSchluessel;
		private final boolean gast;
		private final boolean fest;
		private final List<String> spieler = new ArrayList<>();

		private Gruppe(String mannschaft, String mannschaftSchluessel, boolean gast, boolean fest) {
			this.mannschaft = mannschaft;
			this.mannschaftSchluessel = mannschaftSchluessel;
			this.gast = gast;
			this.fest = fest;
		}

		private int groesse() {
			return spieler.size();
		}

		private boolean istAutomatischeDoublette() {
			return !fest && groesse() == TrainingFormation.DOUBLETTE;
		}

		private boolean istAutomatischeTriplette() {
			return !fest && groesse() == TrainingFormation.TRIPLETTE;
		}

		private boolean istFesteDoublette() {
			return fest && groesse() == TrainingFormation.DOUBLETTE;
		}

		private boolean istFesteTriplette() {
			return fest && groesse() == TrainingFormation.TRIPLETTE;
		}

		private TrainingFormation alsFormation() {
			return new TrainingFormation(mannschaft, spieler, fest, gast);
		}
	}

	/** Anwesende einer Mannschaft (bzw. aller Gäste). */
	private static final class Pool {
		private final String mannschaft;
		private final String schluessel;
		private final boolean gast;
		private final List<String> freie = new ArrayList<>();
		private final Map<String, List<String>> festeFormationen = new LinkedHashMap<>();
		private final Map<String, String> formationsAnzeige = new LinkedHashMap<>();

		private Pool(String mannschaft, String schluessel, boolean gast) {
			this.mannschaft = mannschaft;
			this.schluessel = schluessel;
			this.gast = gast;
		}

		private Gruppe neueGruppe(boolean fest) {
			return new Gruppe(mannschaft, schluessel, gast, fest);
		}
	}

	/** Einzelner Spieler, der keine eigene Formation bilden kann. */
	private record Einzelner(String name, String mannschaftSchluessel, Pool pool) {
	}

	/**
	 * @param anwesende   alle anwesenden Spieler und Gäste
	 * @param anzahlSpiele Spiele des Tages (1 bis {@link #MAX_SPIELE}); die Formationen bleiben, die Gegner wechseln
	 * @return Spiele und Kennzahlen
	 * @throws TrainingAuslosungException bei zu wenigen Anwesenden oder einer zu großen festen Formation
	 */
	public TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende, int anzahlSpiele)
			throws TrainingAuslosungException {
		checkArgument(anzahlSpiele >= 1 && anzahlSpiele <= MAX_SPIELE, "Anzahl Spiele ungültig: %s", anzahlSpiele);
		if (anwesende.size() < MINDEST_ANWESENDE) {
			throw TrainingAuslosungException.zuWenigeAnwesende();
		}
		List<Pool> pools = bildePools(anwesende);
		List<Gruppe> gruppen = new ArrayList<>();
		List<String> ohneVollstaendigeFormation = new ArrayList<>();
		for (Pool pool : pools) {
			gruppen.addAll(festeFormationen(pool, ohneVollstaendigeFormation));
		}
		fuelleMitGaestenAuf(pools);
		List<Einzelner> einzelne = new ArrayList<>();
		for (Pool pool : pools) {
			gruppen.addAll(automatischeFormationen(pool, einzelne));
		}
		List<String> zuFesterFormation = new ArrayList<>();
		List<Gruppe> ohneGegner = new ArrayList<>(
				verteileEinzelne(einzelne, gruppen, zuFesterFormation).stream().toList());
		if (gruppen.size() % 2 != 0) {
			gleicheAnzahlAus(gruppen).ifPresent(spielfrei -> {
				gruppen.remove(spielfrei);
				ohneGegner.add(spielfrei);
			});
		}
		List<TrainingSpiel> ersteRunde = paareErsteRunde(alsFormationen(gruppen), alsFormationen(ohneGegner));
		List<TrainingRunde> runden = new ArrayList<>();
		runden.add(new TrainingRunde(1, ersteRunde, 0));
		Verlauf verlauf = new Verlauf(ersteRunde.stream()
				.flatMap(s -> Stream.concat(Stream.of(s.a()), s.b().stream())).toList());
		verlauf.trageEin(ersteRunde);
		for (int nr = 2; nr <= anzahlSpiele; nr++) {
			runden.add(folgeRunde(nr, verlauf));
		}
		return new TrainingAuslosungErgebnis(runden, anwesende.size(), ohneVollstaendigeFormation,
				zuFesterFormation);
	}

	private static List<TrainingFormation> alsFormationen(List<Gruppe> gruppen) {
		return gruppen.stream().map(Gruppe::alsFormation).toList();
	}

	// ── Pools und feste Formationen ─────────────────────────────────────────────────────────

	private List<Pool> bildePools(List<TrainingTeilnehmer> anwesende) {
		Map<String, Pool> pools = new LinkedHashMap<>();
		for (TrainingTeilnehmer teilnehmer : anwesende) {
			Pool pool = pools.computeIfAbsent(teilnehmer.mannschaftSchluessel(),
					schluessel -> new Pool(teilnehmer.mannschaft().strip(), schluessel, teilnehmer.gast()));
			String formation = teilnehmer.formationSchluessel();
			if (formation.isEmpty()) {
				pool.freie.add(teilnehmer.name());
			} else {
				pool.festeFormationen.computeIfAbsent(formation, f -> new ArrayList<>()).add(teilnehmer.name());
				pool.formationsAnzeige.putIfAbsent(formation, teilnehmer.formation().strip());
			}
		}
		List<Pool> ergebnis = new ArrayList<>(pools.values());
		ergebnis.sort(Comparator.comparing(p -> p.schluessel));
		return ergebnis;
	}

	private static List<Gruppe> festeFormationen(Pool pool, List<String> ohneVollstaendigeFormation)
			throws TrainingAuslosungException {
		List<Gruppe> feste = new ArrayList<>();
		for (Map.Entry<String, List<String>> eintrag : pool.festeFormationen.entrySet()) {
			List<String> spieler = eintrag.getValue();
			if (spieler.size() > TrainingFormation.TRIPLETTE) {
				throw TrainingAuslosungException.formationZuGross(pool.mannschaft,
						pool.formationsAnzeige.get(eintrag.getKey()));
			}
			if (spieler.size() == 1) {
				ohneVollstaendigeFormation.add(spieler.get(0));
				pool.freie.add(spieler.get(0));
			} else {
				Gruppe gruppe = pool.neueGruppe(true);
				gruppe.spieler.addAll(spieler);
				feste.add(gruppe);
			}
		}
		return feste;
	}

	// ── Gäste auffüllen, automatische Formationen ───────────────────────────────────────────

	private void fuelleMitGaestenAuf(List<Pool> pools) {
		Optional<Pool> gastPool = pools.stream().filter(p -> p.gast).findFirst();
		if (gastPool.isEmpty()) {
			return;
		}
		List<String> gaeste = gastPool.get().freie;
		Collections.shuffle(gaeste, random);
		List<Pool> ungerade = new ArrayList<>(
				pools.stream().filter(p -> !p.gast && p.freie.size() % 2 != 0).toList());
		Collections.shuffle(ungerade, random);
		for (Pool pool : ungerade) {
			if (gaeste.isEmpty()) {
				return;
			}
			pool.freie.add(gaeste.remove(gaeste.size() - 1));
		}
	}

	private List<Gruppe> automatischeFormationen(Pool pool, List<Einzelner> einzelne) {
		List<String> freie = new ArrayList<>(pool.freie);
		Collections.shuffle(freie, random);
		List<Gruppe> gruppen = new ArrayList<>();
		if (freie.size() == 1) {
			einzelne.add(new Einzelner(freie.get(0), pool.schluessel, pool));
			return gruppen;
		}
		int index = 0;
		if (freie.size() % 2 != 0) {
			gruppen.add(gruppeAus(pool, freie.subList(0, TrainingFormation.TRIPLETTE)));
			index = TrainingFormation.TRIPLETTE;
		}
		for (; index < freie.size(); index += TrainingFormation.DOUBLETTE) {
			gruppen.add(gruppeAus(pool, freie.subList(index, index + TrainingFormation.DOUBLETTE)));
		}
		return gruppen;
	}

	private static Gruppe gruppeAus(Pool pool, List<String> spieler) {
		Gruppe gruppe = pool.neueGruppe(false);
		gruppe.spieler.addAll(spieler);
		return gruppe;
	}

	/**
	 * Einzelne bilden untereinander Doubletten (Doublette hat Vorrang). Bleibt einer übrig, gilt in dieser
	 * Reihenfolge: Er stockt eine automatische Doublette zur Triplette auf; eine automatische Triplette gibt einen
	 * Spieler an ihn ab; er stockt eine feste Doublette auf; ist die einzige Formation eine feste Triplette, werden
	 * sie und er zu zwei Doubletten (sonst spielte niemand). Jeweils bevorzugt in seiner Mannschaft.
	 *
	 * @param zuFesterFormation erhält den Einzelnen, wenn er zu einer festen Formation dazukommt
	 * @return der allein Übrige, falls nichts davon möglich ist
	 */
	private Optional<Gruppe> verteileEinzelne(List<Einzelner> einzelne, List<Gruppe> gruppen,
			List<String> zuFesterFormation) {
		List<Einzelner> uebrige = new ArrayList<>(einzelne);
		Collections.shuffle(uebrige, random);
		Einzelner rest = uebrige.size() % 2 != 0 ? uebrige.remove(uebrige.size() - 1) : null;
		for (int index = 0; index < uebrige.size(); index += TrainingFormation.DOUBLETTE) {
			gruppen.add(gruppeAusEinzelnen(uebrige.subList(index, index + TrainingFormation.DOUBLETTE)));
		}
		if (rest == null) {
			return Optional.empty();
		}
		Optional<Gruppe> ziel = waehleDoublette(gruppen, rest.mannschaftSchluessel());
		if (ziel.isPresent()) {
			ziel.get().spieler.add(rest.name());
			return Optional.empty();
		}
		Optional<Gruppe> abgebende = waehle(gruppen, Gruppe::istAutomatischeTriplette, rest.mannschaftSchluessel());
		if (abgebende.isPresent()) {
			List<String> spielerDerTriplette = abgebende.get().spieler;
			Gruppe doublette = rest.pool().neueGruppe(false);
			doublette.spieler.add(rest.name());
			doublette.spieler.add(spielerDerTriplette.remove(spielerDerTriplette.size() - 1));
			gruppen.add(doublette);
			return Optional.empty();
		}
		Optional<Gruppe> festeDoublette = waehle(gruppen, Gruppe::istFesteDoublette, rest.mannschaftSchluessel());
		if (festeDoublette.isPresent()) {
			festeDoublette.get().spieler.add(rest.name());
			zuFesterFormation.add(rest.name());
			return Optional.empty();
		}
		if (gruppen.size() == 1 && gruppen.get(0).istFesteTriplette()) {
			Gruppe triplette = gruppen.remove(0);
			gruppen.add(doubletteAus(triplette, triplette.spieler.get(0), triplette.spieler.get(1)));
			Gruppe doublette = rest.pool().neueGruppe(false);
			doublette.spieler.add(rest.name());
			doublette.spieler.add(triplette.spieler.get(2));
			gruppen.add(doublette);
			zuFesterFormation.add(rest.name());
			return Optional.empty();
		}
		Gruppe allein = rest.pool().neueGruppe(false);
		allein.spieler.add(rest.name());
		return Optional.of(allein);
	}

	private static Gruppe gruppeAusEinzelnen(List<Einzelner> einzelne) {
		Gruppe gruppe = einzelne.get(0).pool().neueGruppe(false);
		einzelne.forEach(e -> gruppe.spieler.add(e.name()));
		return gruppe;
	}

	private Optional<Gruppe> waehleDoublette(List<Gruppe> gruppen, String mannschaftSchluessel) {
		return waehle(gruppen, Gruppe::istAutomatischeDoublette, mannschaftSchluessel);
	}

	/** Eine zufällige passende Formation, bevorzugt aus der Mannschaft {@code mannschaftSchluessel}. */
	private Optional<Gruppe> waehle(List<Gruppe> gruppen, Predicate<Gruppe> passt, String mannschaftSchluessel) {
		List<Gruppe> kandidaten = new ArrayList<>(gruppen.stream().filter(passt).toList());
		if (kandidaten.isEmpty()) {
			return Optional.empty();
		}
		Collections.shuffle(kandidaten, random);
		return kandidaten.stream().filter(g -> g.mannschaftSchluessel.equals(mannschaftSchluessel)).findFirst()
				.or(() -> Optional.of(kandidaten.get(0)));
	}

	// ── Gerade Anzahl Formationen ───────────────────────────────────────────────────────────

	/**
	 * Macht die Anzahl der Formationen gerade.
	 *
	 * @return die Formation, die spielfrei hat, falls es nicht anders aufgeht
	 */
	private Optional<Gruppe> gleicheAnzahlAus(List<Gruppe> gruppen) {
		if (loeseDoubletteAuf(gruppen) || teileZweiTriplettenAuf(gruppen)) {
			return Optional.empty();
		}
		return Optional.of(gruppen.get(random.nextInt(gruppen.size())));
	}

	private boolean loeseDoubletteAuf(List<Gruppe> gruppen) {
		List<Gruppe> doubletten = new ArrayList<>(gruppen.stream().filter(Gruppe::istAutomatischeDoublette).toList());
		if (doubletten.size() < 3) {
			return false;
		}
		Collections.shuffle(doubletten, random);
		Gruppe aufzuloesen = doubletten.stream()
				.max(Comparator.comparingLong(d -> doubletten.stream()
						.filter(andere -> andere != d && andere.mannschaftSchluessel.equals(d.mannschaftSchluessel))
						.count()))
				.orElseThrow();
		gruppen.remove(aufzuloesen);
		for (String spieler : aufzuloesen.spieler) {
			waehleDoublette(gruppen, aufzuloesen.mannschaftSchluessel).orElseThrow().spieler.add(spieler);
		}
		return true;
	}

	private boolean teileZweiTriplettenAuf(List<Gruppe> gruppen) {
		List<Gruppe> tripletten = new ArrayList<>(gruppen.stream().filter(Gruppe::istAutomatischeTriplette).toList());
		if (tripletten.size() < 2) {
			return false;
		}
		Collections.shuffle(tripletten, random);
		Gruppe erste = tripletten.get(0);
		Gruppe zweite = tripletten.stream().skip(1)
				.filter(t -> t.mannschaftSchluessel.equals(erste.mannschaftSchluessel)).findFirst()
				.orElse(tripletten.get(1));
		gruppen.remove(erste);
		gruppen.remove(zweite);
		gruppen.add(doubletteAus(erste, erste.spieler.get(0), erste.spieler.get(1)));
		gruppen.add(doubletteAus(zweite, zweite.spieler.get(0), zweite.spieler.get(1)));
		gruppen.add(doubletteAus(erste, erste.spieler.get(2), zweite.spieler.get(2)));
		return true;
	}

	private static Gruppe doubletteAus(Gruppe vorlage, String erster, String zweiter) {
		Gruppe gruppe = new Gruppe(vorlage.mannschaft, vorlage.mannschaftSchluessel, vorlage.gast, false);
		gruppe.spieler.add(erster);
		gruppe.spieler.add(zweiter);
		return gruppe;
	}

	// ── Paarung der ersten Runde ────────────────────────────────────────────────────────────

	private List<TrainingSpiel> paareErsteRunde(List<TrainingFormation> formationen,
			List<TrainingFormation> ohneGegner) {
		List<TrainingFormation[]> paarungen = bevorzugtePaarung(formationen);
		Collections.shuffle(paarungen, random);
		return alsSpiele(paarungen, ohneGegner);
	}

	private static List<TrainingSpiel> alsSpiele(List<TrainingFormation[]> paarungen,
			List<TrainingFormation> ohneGegner) {
		List<TrainingSpiel> spiele = new ArrayList<>();
		for (TrainingFormation[] paar : paarungen) {
			spiele.add(new TrainingSpiel(spiele.size() + 1, paar[0], paar[1]));
		}
		for (TrainingFormation formation : ohneGegner) {
			spiele.add(new TrainingSpiel(spiele.size() + 1, formation, null));
		}
		return spiele;
	}

	/**
	 * Paarung nach den Regeln ohne Rücksicht auf frühere Runden: zuerst gleiche Größe (Doublette gegen Triplette nur
	 * bei ungerader Triplettenzahl), dann möglichst wenige Spiele innerhalb einer Mannschaft.
	 * <p>
	 * Bei ungerader Triplettenzahl wird jede mögliche Begegnung Triplette gegen Doublette durchprobiert und die übrigen
	 * Formationen je Größe gepaart; gewinnt die Variante mit den wenigsten Spielen innerhalb einer Mannschaft, unter
	 * gleich guten der Zufall. Die erste Wahl allein entscheidet das nicht: Stellt sie die Triplette einer Mannschaft
	 * gegen die Doublette der anderen, kann sie beide Mannschaften zu Spielen untereinander zwingen.
	 */
	private List<TrainingFormation[]> bevorzugtePaarung(List<TrainingFormation> formationen) {
		List<TrainingFormation> tripletten = formationen.stream().filter(TrainingFormation::istTriplette).toList();
		List<TrainingFormation> doubletten = formationen.stream().filter(f -> !f.istTriplette()).toList();
		if (tripletten.size() % 2 == 0) {
			return gemischtJeGroesse(tripletten, doubletten);
		}
		List<List<TrainingFormation[]>> beste = new ArrayList<>();
		long wenigsteInnerhalb = Long.MAX_VALUE;
		for (TrainingFormation triplette : tripletten) {
			for (TrainingFormation doublette : doubletten) {
				List<TrainingFormation[]> variante = new ArrayList<>();
				variante.add(new TrainingFormation[] { triplette, doublette });
				variante.addAll(gemischtJeGroesse(ohne(tripletten, triplette), ohne(doubletten, doublette)));
				long innerhalb = variante.stream().filter(paar -> gleicheMannschaft(paar[0], paar[1])).count();
				if (innerhalb < wenigsteInnerhalb) {
					wenigsteInnerhalb = innerhalb;
					beste.clear();
				}
				if (innerhalb == wenigsteInnerhalb) {
					beste.add(variante);
				}
			}
		}
		return beste.get(random.nextInt(beste.size()));
	}

	/** Tripletten gegen Tripletten, Doubletten gegen Doubletten, jeweils möglichst gemischt. */
	private List<TrainingFormation[]> gemischtJeGroesse(List<TrainingFormation> tripletten,
			List<TrainingFormation> doubletten) {
		List<TrainingFormation[]> paarungen = new ArrayList<>(paareMoeglichstGemischt(tripletten));
		paarungen.addAll(paareMoeglichstGemischt(doubletten));
		return paarungen;
	}

	private static List<TrainingFormation> ohne(List<TrainingFormation> formationen, TrainingFormation weg) {
		List<TrainingFormation> rest = new ArrayList<>(formationen);
		rest.remove(weg);
		return rest;
	}

	private static boolean gleicheMannschaft(TrainingFormation a, TrainingFormation b) {
		return a.mannschaftSchluessel().equals(b.mannschaftSchluessel());
	}

	/**
	 * Paart die Formationen mit möglichst wenigen Spielen innerhalb einer Mannschaft – exakt minimal über
	 * {@link WiederholungsarmePaarung}, wobei eine Begegnung derselben Mannschaft als zu vermeidende „Wiederholung“
	 * zählt. Die zufällige Reihenfolge bestimmt, welche der gleich guten Paarungen herauskommt.
	 */
	private List<TrainingFormation[]> paareMoeglichstGemischt(List<TrainingFormation> formationen) {
		List<TrainingFormation> reihenfolge = new ArrayList<>(formationen);
		Collections.shuffle(reihenfolge, random);
		return paareMinimal(reihenfolge, TrainingsAuslosung::gleicheMannschaft);
	}

	/**
	 * Paart die Formationen mit möglichst wenigen unerwünschten Begegnungen über {@link WiederholungsarmePaarung};
	 * jede Formation nimmt den ersten in der Reihenfolge folgenden Gegner, mit dem das Minimum erreichbar bleibt.
	 */
	private static List<TrainingFormation[]> paareMinimal(List<TrainingFormation> reihenfolge,
			BiPredicate<TrainingFormation, TrainingFormation> unerwuenscht) {
		return WiederholungsarmePaarung.paare(reihenfolge.size(),
				(a, b) -> unerwuenscht.test(reihenfolge.get(a), reihenfolge.get(b)),
				WiederholungsarmePaarung.GegnerWahl.NAECHSTER_IN_RANGLISTE).stream()
				.map(paar -> new TrainingFormation[] { reihenfolge.get(paar.a()), reihenfolge.get(paar.b()) })
				.toList();
	}

	// ── Folgerunden ─────────────────────────────────────────────────────────────────────────

	/** Gemeinsamer Stand aller Runden eines Tages: wer schon gegeneinander gespielt und wer spielfrei hatte. */
	private static final class Verlauf {
		private final List<TrainingFormation> formationen;
		/** Nach Identität: dieselben Formationsobjekte in allen Runden. */
		private final Map<TrainingFormation, Integer> index = new IdentityHashMap<>();
		private final boolean[][] gespielt;
		private final int[] spielfrei;

		private Verlauf(List<TrainingFormation> formationen) {
			this.formationen = List.copyOf(formationen);
			for (int i = 0; i < formationen.size(); i++) {
				index.put(formationen.get(i), i);
			}
			gespielt = new boolean[formationen.size()][formationen.size()];
			spielfrei = new int[formationen.size()];
		}

		private boolean habenGespielt(TrainingFormation a, TrainingFormation b) {
			return gespielt[index.get(a)][index.get(b)];
		}

		private void trageEin(List<TrainingSpiel> spiele) {
			for (TrainingSpiel spiel : spiele) {
				int a = index.get(spiel.a());
				if (spiel.istSpielfrei()) {
					spielfrei[a]++;
				} else {
					int b = index.get(spiel.b().orElseThrow());
					gespielt[a][b] = true;
					gespielt[b][a] = true;
				}
			}
		}
	}

	/** Bewertung einer Paarung; kleiner ist besser, die Reihenfolge der Kriterien entspricht ihrem Vorrang. */
	private record Bewertung(int wiederholungen, long doubletteGegenTriplette, long innerhalbEinerMannschaft)
			implements Comparable<Bewertung> {

		private static final Comparator<Bewertung> REIHENFOLGE = Comparator.comparingInt(Bewertung::wiederholungen)
				.thenComparingLong(Bewertung::doubletteGegenTriplette)
				.thenComparingLong(Bewertung::innerhalbEinerMannschaft);

		@Override
		public int compareTo(Bewertung andere) {
			return REIHENFOLGE.compare(this, andere);
		}
	}

	private record Kandidat(List<TrainingFormation[]> paarungen, Bewertung bewertung) {
	}

	/**
	 * Lost ein weiteres Spiel mit denselben Formationen aus. Spielfrei hat die Formation, die bisher am seltensten
	 * spielfrei war. Die Paarung vermeidet zuerst Wiederholungen (exakt minimal über
	 * {@link WiederholungsarmePaarung}), dann Doublette gegen Triplette, dann Spiele innerhalb einer Mannschaft. Die
	 * bevorzugte Paarung der ersten Runde gibt dabei die Reihenfolge der Gegnerkandidaten vor; von mehreren
	 * zufälligen Reihenfolgen gewinnt die beste.
	 */
	private TrainingRunde folgeRunde(int nr, Verlauf verlauf) {
		List<TrainingFormation> spielbar = new ArrayList<>();
		List<TrainingFormation> ohneGegner = new ArrayList<>();
		for (TrainingFormation formation : verlauf.formationen) {
			(formation.spieler().size() < TrainingFormation.DOUBLETTE ? ohneGegner : spielbar).add(formation);
		}
		if (spielbar.size() % 2 != 0) {
			TrainingFormation frei = waehleSpielfrei(spielbar, verlauf);
			spielbar.remove(frei);
			ohneGegner.add(frei);
		}
		Kandidat bester = paareOhneWiederholung(spielbar, verlauf);
		for (int versuch = 1; versuch < VERSUCHE_FOLGERUNDE; versuch++) {
			Kandidat kandidat = paareOhneWiederholung(spielbar, verlauf);
			if (kandidat.bewertung().compareTo(bester.bewertung()) < 0) {
				bester = kandidat;
			}
		}
		List<TrainingFormation[]> paarungen = new ArrayList<>(bester.paarungen());
		Collections.shuffle(paarungen, random);
		List<TrainingSpiel> spiele = alsSpiele(paarungen, ohneGegner);
		verlauf.trageEin(spiele);
		return new TrainingRunde(nr, spiele, bester.bewertung().wiederholungen());
	}

	private TrainingFormation waehleSpielfrei(List<TrainingFormation> spielbar, Verlauf verlauf) {
		List<TrainingFormation> kandidaten = new ArrayList<>(spielbar);
		Collections.shuffle(kandidaten, random);
		return kandidaten.stream().min(Comparator.comparingInt(f -> verlauf.spielfrei[verlauf.index.get(f)]))
				.orElseThrow();
	}

	private Kandidat paareOhneWiederholung(List<TrainingFormation> spielbar, Verlauf verlauf) {
		List<TrainingFormation> reihenfolge = new ArrayList<>();
		for (TrainingFormation[] paar : bevorzugtePaarung(spielbar)) {
			reihenfolge.add(paar[0]);
			reihenfolge.add(paar[1]);
		}
		List<TrainingFormation[]> paarungen = paareMinimal(reihenfolge, verlauf::habenGespielt);
		int wiederholungen = (int) paarungen.stream().filter(paar -> verlauf.habenGespielt(paar[0], paar[1])).count();
		List<TrainingSpiel> spiele = alsSpiele(paarungen, List.of());
		return new Kandidat(paarungen, new Bewertung(wiederholungen,
				spiele.stream().filter(TrainingSpiel::istDoubletteGegenTriplette).count(),
				spiele.stream().filter(TrainingSpiel::istInnerhalbEinerMannschaft).count()));
	}
}
