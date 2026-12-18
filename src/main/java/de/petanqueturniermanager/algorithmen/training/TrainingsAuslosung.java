/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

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
 * </ol>
 */
public final class TrainingsAuslosung {

	public static final int MINDEST_ANWESENDE = 4;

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
	 * @param anwesende alle anwesenden Spieler und Gäste
	 * @return Spiele und Kennzahlen
	 * @throws TrainingAuslosungException bei zu wenigen Anwesenden oder einer zu großen festen Formation
	 */
	public TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende) throws TrainingAuslosungException {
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
		List<TrainingSpiel> spiele = paare(gruppen, ohneGegner);
		return new TrainingAuslosungErgebnis(spiele, anwesende.size(), ohneVollstaendigeFormation,
				zuFesterFormation);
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

	// ── Paarung ─────────────────────────────────────────────────────────────────────────────

	private List<TrainingSpiel> paare(List<Gruppe> gruppen, List<Gruppe> ohneGegner) {
		List<Gruppe> tripletten = new ArrayList<>(gruppen.stream().filter(g -> g.groesse() == TrainingFormation.TRIPLETTE).toList());
		List<Gruppe> doubletten = new ArrayList<>(gruppen.stream().filter(g -> g.groesse() != TrainingFormation.TRIPLETTE).toList());
		List<Gruppe[]> paarungen = new ArrayList<>();
		if (tripletten.size() % 2 != 0) {
			paarungen.add(paareTripletteMitDoublette(tripletten, doubletten));
		}
		paarungen.addAll(paareMoeglichstGemischt(tripletten));
		paarungen.addAll(paareMoeglichstGemischt(doubletten));
		Collections.shuffle(paarungen, random);

		List<TrainingSpiel> spiele = new ArrayList<>();
		for (Gruppe[] paar : paarungen) {
			spiele.add(new TrainingSpiel(spiele.size() + 1, paar[0].alsFormation(), paar[1].alsFormation()));
		}
		for (Gruppe gruppe : ohneGegner) {
			spiele.add(new TrainingSpiel(spiele.size() + 1, gruppe.alsFormation(), null));
		}
		return spiele;
	}

	private Gruppe[] paareTripletteMitDoublette(List<Gruppe> tripletten, List<Gruppe> doubletten) {
		Collections.shuffle(tripletten, random);
		for (Gruppe triplette : tripletten) {
			Optional<Gruppe> gegner = groessteAndereMannschaft(doubletten, triplette.mannschaftSchluessel);
			if (gegner.isPresent()) {
				tripletten.remove(triplette);
				doubletten.remove(gegner.get());
				return new Gruppe[] { triplette, gegner.get() };
			}
		}
		Gruppe triplette = tripletten.remove(0);
		return new Gruppe[] { triplette, doubletten.remove(random.nextInt(doubletten.size())) };
	}

	private Optional<Gruppe> groessteAndereMannschaft(List<Gruppe> kandidaten, String mannschaftSchluessel) {
		Map<String, List<Gruppe>> nachMannschaft = nachMannschaft(kandidaten);
		return nachMannschaft.entrySet().stream().filter(e -> !e.getKey().equals(mannschaftSchluessel))
				.max(Comparator.comparingInt(e -> e.getValue().size()))
				.map(e -> e.getValue().get(random.nextInt(e.getValue().size())));
	}

	/**
	 * Paart jeweils eine Formation der größten mit einer der zweitgrößten verbleibenden Mannschaft.
	 * So bleiben am wenigsten Spiele innerhalb einer Mannschaft übrig.
	 */
	private List<Gruppe[]> paareMoeglichstGemischt(List<Gruppe> gruppen) {
		List<Deque<Gruppe>> mannschaften = new ArrayList<>();
		for (List<Gruppe> gruppenEinerMannschaft : nachMannschaft(gruppen).values()) {
			List<Gruppe> gemischt = new ArrayList<>(gruppenEinerMannschaft);
			Collections.shuffle(gemischt, random);
			mannschaften.add(new ArrayDeque<>(gemischt));
		}
		Collections.shuffle(mannschaften, random);
		List<Gruppe[]> paarungen = new ArrayList<>();
		while (true) {
			mannschaften.removeIf(Deque::isEmpty);
			if (mannschaften.isEmpty()) {
				return paarungen;
			}
			mannschaften.sort(Comparator.comparingInt((Deque<Gruppe> d) -> d.size()).reversed());
			Gruppe erste = mannschaften.get(0).pop();
			Deque<Gruppe> gegnerMannschaft = mannschaften.size() > 1 ? mannschaften.get(1) : mannschaften.get(0);
			paarungen.add(new Gruppe[] { erste, gegnerMannschaft.pop() });
		}
	}

	private static Map<String, List<Gruppe>> nachMannschaft(List<Gruppe> gruppen) {
		Map<String, List<Gruppe>> nachMannschaft = new LinkedHashMap<>();
		for (Gruppe gruppe : gruppen) {
			nachMannschaft.computeIfAbsent(gruppe.mannschaftSchluessel, m -> new ArrayList<>()).add(gruppe);
		}
		return nachMannschaft;
	}
}
