/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.training;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;

import de.petanqueturniermanager.algorithmen.common.WiederholungsarmePaarung;
import de.petanqueturniermanager.helper.random.RandomSource;

/**
 * Lost eine Runde eines Trainingstags aus: Die Anwesenden werden in Doubletten/Tripletten eingeteilt und diese zu
 * Spielen gepaart. Jede Runde entsteht neu aus den aktuell Anwesenden; die früheren Runden ({@link TrainingVerlauf})
 * bestimmen, welche der regelkonformen Auslosungen gewinnt. Regeln (siehe {@code turniersysteme/18_Training.md}):
 * <ol>
 * <li>Feste Formationen (gleicher Eintrag in „Formation“ innerhalb einer Mannschaft) bleiben unverändert. Mehr als
 * drei Anwesende sind ein Fehler; ein einzelner Anwesender wird automatisch eingeteilt.</li>
 * <li>Gäste füllen zuerst Mannschaften mit ungerader Spielerzahl auf, die übrigen bilden eigene Formationen.</li>
 * <li>Pro Mannschaft werden Doubletten gebildet, bei ungerader Zahl eine Triplette. Ein einzelner Übriger stockt eine
 * Doublette zur Triplette auf, bevorzugt in seiner Mannschaft; sonst gibt eine automatische Triplette einen Spieler an
 * ihn ab. Gibt es nur feste Formationen, stockt er eine feste Doublette auf; ist die einzige Formation eine feste
 * Triplette, werden sie und er zu zwei Doubletten.</li>
 * <li>Bei ungerader Formationszahl wird eine automatische Doublette aufgelöst, ihre Spieler stocken zwei andere
 * Doubletten auf. Hilfsweise werden zwei Tripletten zu drei Doubletten. Geht beides nicht, hat die Formation
 * spielfrei, deren Spieler bisher am seltensten spielfrei waren, bei Gleichstand die kleinere.</li>
 * <li>Offene Wunschgegner fester Formationen ({@link TrainingWunsch}) haben Vorrang vor allen folgenden Kriterien:
 * erst möglichst viele gegenseitige, dann möglichst viele insgesamt. Formationen mit Wunsch und ihre Wunschgegner haben
 * möglichst nicht spielfrei.</li>
 * <li>Unter den regelkonformen Auslosungen gewinnt die mit den wenigsten Mitspieler-Wiederholungen, dann den wenigsten
 * Gegner-Wiederholungen (je Spielerpaar), dann den wenigsten Spielen Doublette gegen Triplette, dann den wenigsten
 * Spielen innerhalb einer Mannschaft.</li>
 * </ol>
 */
public final class TrainingsAuslosung {

	public static final int MINDEST_ANWESENDE = 4;

	/** Zufällige Einteilungen in Formationen je Runde, wenn es frühere Runden oder Wunschgegner gibt. */
	private static final int VERSUCHE_AUFTEILUNG = 20;
	/** Startpaarungen des Tausch-Verfahrens je Einteilung, wenn es frühere Runden und viele Formationen gibt. */
	private static final int VERSUCHE_PAARUNG = 20;
	/** Zufällige Aufteilungen der Freien einer Mannschaft, wenn es frühere Runden gibt. */
	private static final int VERSUCHE_MANNSCHAFT = 30;

	private final Random random = RandomSource.asJavaRandom();

	/** Formation im Aufbau; Spieler lassen sich noch hinzufügen. */
	private static final class Gruppe {
		private final String mannschaft;
		private final String mannschaftSchluessel;
		private final boolean gast;
		private final boolean fest;
		private final List<TrainingTeilnehmer> spieler = new ArrayList<>();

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
		private final List<TrainingTeilnehmer> freie = new ArrayList<>();
		private final Map<String, List<TrainingTeilnehmer>> festeFormationen = new LinkedHashMap<>();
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
	private record Einzelner(TrainingTeilnehmer teilnehmer, Pool pool) {
		private String mannschaftSchluessel() {
			return pool.schluessel;
		}
	}

	/** Eine regelkonforme Einteilung der Anwesenden in Formationen. */
	private record Aufteilung(List<TrainingFormation> spielbar, List<TrainingFormation> ohneGegner,
			List<String> ohneVollstaendigeFormation, List<String> zuFesterFormation) {

		private Stream<TrainingFormation> alle() {
			return Stream.concat(spielbar.stream(), ohneGegner.stream());
		}
	}

	/**
	 * Bewertung einer Auslosung; kleiner ist besser, nur bei gegenseitigen Wünschen größer. Die Reihenfolge der
	 * Kriterien entspricht ihrem Vorrang.
	 */
	private record Bewertung(int gegenseitigeWuensche, int verfehlteWuensche, int mitspieler, int gegner,
			long doubletteGegenTriplette, long innerhalbEinerMannschaft) implements Comparable<Bewertung> {

		private static final Comparator<Bewertung> REIHENFOLGE = Comparator
				.comparingInt((Bewertung b) -> -b.gegenseitigeWuensche()).thenComparingInt(Bewertung::verfehlteWuensche)
				.thenComparingInt(Bewertung::mitspieler).thenComparingInt(Bewertung::gegner)
				.thenComparingLong(Bewertung::doubletteGegenTriplette)
				.thenComparingLong(Bewertung::innerhalbEinerMannschaft);

		@Override
		public int compareTo(Bewertung andere) {
			return REIHENFOLGE.compare(this, andere);
		}
	}

	private record Kandidat(Aufteilung aufteilung, List<TrainingFormation[]> paarungen, Bewertung bewertung) {
	}

	/**
	 * @param rundeNr   Nummer der Runde am Tag (ab 1)
	 * @param anwesende alle anwesenden Spieler und Gäste
	 * @param verlauf   die früheren Runden des Tages; leer für die erste Runde
	 * @return die Runde und Kennzahlen für die Bilanz
	 * @throws TrainingAuslosungException bei zu wenigen Anwesenden oder einer zu großen festen Formation
	 */
	public TrainingAuslosungErgebnis auslosen(int rundeNr, List<TrainingTeilnehmer> anwesende,
			TrainingVerlauf verlauf) throws TrainingAuslosungException {
		return auslosen(rundeNr, anwesende, List.of(), verlauf);
	}

	/**
	 * Wie {@link #auslosen(int, List, TrainingVerlauf)}, mit Wunschgegnern.
	 *
	 * @param wuensche höchstens ein Wunsch je fester Formation; in früheren Runden erfüllte zählen nicht mehr
	 */
	public TrainingAuslosungErgebnis auslosen(int rundeNr, List<TrainingTeilnehmer> anwesende,
			List<TrainingWunsch> wuensche, TrainingVerlauf verlauf) throws TrainingAuslosungException {
		checkArgument(rundeNr >= 1, "Rundennummer ungültig: %s", rundeNr);
		if (anwesende.size() < MINDEST_ANWESENDE) {
			throw TrainingAuslosungException.zuWenigeAnwesende();
		}
		TrainingWunschliste offeneWuensche = TrainingWunschliste.offene(wuensche, anwesende, verlauf);
		int versuche = verlauf.istLeer() && offeneWuensche.istLeer() ? 1 : VERSUCHE_AUFTEILUNG;
		Kandidat bester = null;
		for (int versuch = 0; versuch < versuche; versuch++) {
			Aufteilung aufteilung = teileAuf(anwesende, offeneWuensche, verlauf);
			int mitspieler = mitspielerWiederholungen(aufteilung.alle(), verlauf);
			if (bester != null && offeneWuensche.istLeer() && mitspieler > bester.bewertung().mitspieler()) {
				continue;
			}
			Kandidat kandidat = paare(aufteilung, mitspieler, offeneWuensche, verlauf);
			if (bester == null || kandidat.bewertung().compareTo(bester.bewertung()) < 0) {
				bester = kandidat;
			}
		}
		Kandidat gewinner = Objects.requireNonNull(bester);
		List<TrainingFormation[]> paarungen = sortiertWieSupermelee(gewinner.paarungen());
		TrainingRunde runde = new TrainingRunde(rundeNr, alsSpiele(paarungen, gewinner.aufteilung().ohneGegner()),
				gewinner.bewertung().gegner(), gewinner.bewertung().mitspieler());
		return new TrainingAuslosungErgebnis(runde, anwesende.size(),
				gewinner.aufteilung().ohneVollstaendigeFormation(), gewinner.aufteilung().zuFesterFormation(),
				offeneWuensche.erfuellteIn(paarungen), offeneWuensche.unerfuellteIn(paarungen));
	}

	/**
	 * Zeilenreihenfolge wie in der Supermêlée-Spielrunde, aufsteigend nach Teamgröße: erst Doublette gegen Doublette,
	 * dann Doublette gegen Triplette (die Doublette auf Seite A), dann Triplette gegen Triplette; innerhalb einer
	 * Gruppe zufällig. Spielfrei hängt {@link #alsSpiele} danach ans Ende.
	 */
	private List<TrainingFormation[]> sortiertWieSupermelee(List<TrainingFormation[]> paarungen) {
		List<TrainingFormation[]> sortiert = new ArrayList<>();
		for (TrainingFormation[] paar : paarungen) {
			boolean tripletteVorn = paar[0].istTriplette() && !paar[1].istTriplette();
			sortiert.add(tripletteVorn ? new TrainingFormation[] { paar[1], paar[0] } : paar);
		}
		Collections.shuffle(sortiert, random);
		sortiert.sort(Comparator.comparingInt(TrainingsAuslosung::anzahlTripletten));
		return sortiert;
	}

	private static int anzahlTripletten(TrainingFormation[] paar) {
		return (paar[0].istTriplette() ? 1 : 0) + (paar[1].istTriplette() ? 1 : 0);
	}

	// ── Einteilung in Formationen ───────────────────────────────────────────────────────────

	private Aufteilung teileAuf(List<TrainingTeilnehmer> anwesende, TrainingWunschliste wuensche,
			TrainingVerlauf verlauf) throws TrainingAuslosungException {
		List<Pool> pools = bildePools(anwesende);
		List<Gruppe> gruppen = new ArrayList<>();
		List<String> ohneVollstaendigeFormation = new ArrayList<>();
		for (Pool pool : pools) {
			gruppen.addAll(festeFormationen(pool, ohneVollstaendigeFormation));
		}
		fuelleMitGaestenAuf(pools);
		List<Einzelner> einzelne = new ArrayList<>();
		for (Pool pool : pools) {
			gruppen.addAll(automatischeFormationen(pool, einzelne, verlauf));
		}
		List<String> zuFesterFormation = new ArrayList<>();
		List<Gruppe> ohneGegner = new ArrayList<>(
				verteileEinzelne(einzelne, gruppen, zuFesterFormation).stream().toList());
		if (gruppen.size() % 2 != 0) {
			gleicheAnzahlAus(gruppen, wuensche, verlauf).ifPresent(spielfrei -> {
				gruppen.remove(spielfrei);
				ohneGegner.add(spielfrei);
			});
		}
		return new Aufteilung(alsFormationen(gruppen), alsFormationen(ohneGegner), ohneVollstaendigeFormation,
				zuFesterFormation);
	}

	private static List<TrainingFormation> alsFormationen(List<Gruppe> gruppen) {
		return gruppen.stream().map(Gruppe::alsFormation).toList();
	}

	private List<Pool> bildePools(List<TrainingTeilnehmer> anwesende) {
		Map<String, Pool> pools = new LinkedHashMap<>();
		for (TrainingTeilnehmer teilnehmer : anwesende) {
			Pool pool = pools.computeIfAbsent(teilnehmer.mannschaftSchluessel(),
					schluessel -> new Pool(teilnehmer.mannschaft().strip(), schluessel, teilnehmer.gast()));
			String formation = teilnehmer.formationSchluessel();
			if (formation.isEmpty()) {
				pool.freie.add(teilnehmer);
			} else {
				pool.festeFormationen.computeIfAbsent(formation, f -> new ArrayList<>()).add(teilnehmer);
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
		for (Map.Entry<String, List<TrainingTeilnehmer>> eintrag : pool.festeFormationen.entrySet()) {
			List<TrainingTeilnehmer> spieler = eintrag.getValue();
			if (spieler.size() > TrainingFormation.TRIPLETTE) {
				throw TrainingAuslosungException.formationZuGross(pool.mannschaft,
						pool.formationsAnzeige.get(eintrag.getKey()));
			}
			if (spieler.size() == 1) {
				ohneVollstaendigeFormation.add(spieler.get(0).name());
				pool.freie.add(spieler.get(0));
			} else {
				Gruppe gruppe = pool.neueGruppe(true);
				gruppe.spieler.addAll(spieler);
				feste.add(gruppe);
			}
		}
		return feste;
	}

	private void fuelleMitGaestenAuf(List<Pool> pools) {
		Optional<Pool> gastPool = pools.stream().filter(p -> p.gast).findFirst();
		if (gastPool.isEmpty()) {
			return;
		}
		List<TrainingTeilnehmer> gaeste = gastPool.get().freie;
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

	/**
	 * Teilt die Freien einer Mannschaft in Doubletten, bei ungerader Zahl mit einer Triplette. Gibt es frühere Runden,
	 * gewinnt unter mehreren zufälligen Aufteilungen die mit den wenigsten Mitspieler-Wiederholungen.
	 */
	private List<Gruppe> automatischeFormationen(Pool pool, List<Einzelner> einzelne, TrainingVerlauf verlauf) {
		if (pool.freie.size() == 1) {
			einzelne.add(new Einzelner(pool.freie.get(0), pool));
			return List.of();
		}
		int versuche = verlauf.istLeer() ? 1 : VERSUCHE_MANNSCHAFT;
		List<List<TrainingTeilnehmer>> beste = List.of();
		int wenigsteWiederholungen = Integer.MAX_VALUE;
		for (int versuch = 0; versuch < versuche && wenigsteWiederholungen > 0; versuch++) {
			List<TrainingTeilnehmer> freie = new ArrayList<>(pool.freie);
			Collections.shuffle(freie, random);
			List<List<TrainingTeilnehmer>> aufteilung = teileInFormationen(freie);
			int wiederholungen = aufteilung.stream().mapToInt(spieler -> mitspielerWiederholungen(spieler, verlauf))
					.sum();
			if (wiederholungen < wenigsteWiederholungen) {
				wenigsteWiederholungen = wiederholungen;
				beste = aufteilung;
			}
		}
		List<Gruppe> gruppen = new ArrayList<>();
		for (List<TrainingTeilnehmer> spieler : beste) {
			Gruppe gruppe = pool.neueGruppe(false);
			gruppe.spieler.addAll(spieler);
			gruppen.add(gruppe);
		}
		return gruppen;
	}

	/** Doubletten in Listenreihenfolge, bei ungerader Zahl vorneweg eine Triplette. */
	private static List<List<TrainingTeilnehmer>> teileInFormationen(List<TrainingTeilnehmer> freie) {
		List<List<TrainingTeilnehmer>> formationen = new ArrayList<>();
		int index = 0;
		if (freie.size() % 2 != 0) {
			formationen.add(freie.subList(0, TrainingFormation.TRIPLETTE));
			index = TrainingFormation.TRIPLETTE;
		}
		for (; index < freie.size(); index += TrainingFormation.DOUBLETTE) {
			formationen.add(freie.subList(index, index + TrainingFormation.DOUBLETTE));
		}
		return formationen;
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
		TrainingTeilnehmer spieler = rest.teilnehmer();
		Optional<Gruppe> ziel = waehle(gruppen, Gruppe::istAutomatischeDoublette, rest.mannschaftSchluessel());
		if (ziel.isPresent()) {
			ziel.get().spieler.add(spieler);
			return Optional.empty();
		}
		Optional<Gruppe> abgebende = waehle(gruppen, Gruppe::istAutomatischeTriplette, rest.mannschaftSchluessel());
		if (abgebende.isPresent()) {
			List<TrainingTeilnehmer> spielerDerTriplette = abgebende.get().spieler;
			Gruppe doublette = rest.pool().neueGruppe(false);
			doublette.spieler.add(spieler);
			doublette.spieler.add(spielerDerTriplette.remove(spielerDerTriplette.size() - 1));
			gruppen.add(doublette);
			return Optional.empty();
		}
		Optional<Gruppe> festeDoublette = waehle(gruppen, Gruppe::istFesteDoublette, rest.mannschaftSchluessel());
		if (festeDoublette.isPresent()) {
			festeDoublette.get().spieler.add(spieler);
			zuFesterFormation.add(spieler.name());
			return Optional.empty();
		}
		if (gruppen.size() == 1 && gruppen.get(0).istFesteTriplette()) {
			Gruppe triplette = gruppen.remove(0);
			gruppen.add(doubletteAus(triplette, triplette.spieler.get(0), triplette.spieler.get(1)));
			Gruppe doublette = rest.pool().neueGruppe(false);
			doublette.spieler.add(spieler);
			doublette.spieler.add(triplette.spieler.get(2));
			gruppen.add(doublette);
			zuFesterFormation.add(spieler.name());
			return Optional.empty();
		}
		Gruppe allein = rest.pool().neueGruppe(false);
		allein.spieler.add(spieler);
		return Optional.of(allein);
	}

	private static Gruppe gruppeAusEinzelnen(List<Einzelner> einzelne) {
		Gruppe gruppe = einzelne.get(0).pool().neueGruppe(false);
		einzelne.forEach(e -> gruppe.spieler.add(e.teilnehmer()));
		return gruppe;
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
	private Optional<Gruppe> gleicheAnzahlAus(List<Gruppe> gruppen, TrainingWunschliste wuensche,
			TrainingVerlauf verlauf) {
		if (loeseDoubletteAuf(gruppen) || teileZweiTriplettenAuf(gruppen)) {
			return Optional.empty();
		}
		return Optional.of(waehleSpielfrei(gruppen, wuensche, verlauf));
	}

	/**
	 * Spielfrei hat die Formation, deren Spieler bisher am seltensten spielfrei waren (gemessen am Spieler mit den
	 * meisten Spielfrei-Runden), bei Gleichstand die kleinere, damit möglichst viele spielen; unter gleich guten
	 * entscheidet der Zufall. Formationen mit offenem Wunsch und ihre Wunschgegner sind erst an der Reihe, wenn keine
	 * andere übrig ist ({@link TrainingWunschliste#schutzVorSpielfrei}).
	 */
	private Gruppe waehleSpielfrei(List<Gruppe> gruppen, TrainingWunschliste wuensche, TrainingVerlauf verlauf) {
		List<TrainingFormation> alle = alsFormationen(gruppen);
		List<Gruppe> kandidaten = new ArrayList<>(gruppen);
		Collections.shuffle(kandidaten, random);
		return kandidaten.stream().min(Comparator
				.comparingInt((Gruppe gruppe) -> wuensche.schutzVorSpielfrei(gruppe.alsFormation(), alle))
				.thenComparingInt(gruppe -> gruppe.spieler.stream().mapToInt(s -> verlauf.spielfrei(s.nr())).max()
						.orElse(0))
				.thenComparingInt(Gruppe::groesse)).orElseThrow();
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
		for (TrainingTeilnehmer spieler : aufzuloesen.spieler) {
			waehle(gruppen, Gruppe::istAutomatischeDoublette, aufzuloesen.mannschaftSchluessel).orElseThrow().spieler
					.add(spieler);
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

	private static Gruppe doubletteAus(Gruppe vorlage, TrainingTeilnehmer erster, TrainingTeilnehmer zweiter) {
		Gruppe gruppe = new Gruppe(vorlage.mannschaft, vorlage.mannschaftSchluessel, vorlage.gast, false);
		gruppe.spieler.add(erster);
		gruppe.spieler.add(zweiter);
		return gruppe;
	}

	// ── Wiederholungen ──────────────────────────────────────────────────────────────────────

	private static int mitspielerWiederholungen(Stream<TrainingFormation> formationen, TrainingVerlauf verlauf) {
		return formationen.mapToInt(f -> mitspielerWiederholungen(f.mitglieder(), verlauf)).sum();
	}

	/** Spielerpaare der Formation, die schon zusammen gespielt haben; gewollte feste Partner zählen nicht. */
	private static int mitspielerWiederholungen(List<TrainingTeilnehmer> spieler, TrainingVerlauf verlauf) {
		int wiederholungen = 0;
		for (int i = 0; i < spieler.size(); i++) {
			for (int j = i + 1; j < spieler.size(); j++) {
				TrainingTeilnehmer erster = spieler.get(i);
				TrainingTeilnehmer zweiter = spieler.get(j);
				if (!erster.istFesterPartnerVon(zweiter) && verlauf.mitspieler(erster.nr(), zweiter.nr()) > 0) {
					wiederholungen++;
				}
			}
		}
		return wiederholungen;
	}

	// ── Paarung ─────────────────────────────────────────────────────────────────────────────

	/**
	 * Paart die spielbaren Formationen einer Einteilung mit den geringsten Kosten ({@link TrainingPaarungOptimierer}):
	 * zuerst Wunschgegner, dann wenige Spielerpaare, die schon Gegner waren, dann wenig Doublette gegen Triplette, dann wenig Spiele
	 * innerhalb einer Mannschaft. Startpunkte des Tausch-Verfahrens bei vielen Formationen liefert die bevorzugte
	 * Paarung ({@link #bevorzugtePaarung}), auf der {@link WiederholungsarmePaarung} bekannte Begegnungen meidet.
	 */
	private Kandidat paare(Aufteilung aufteilung, int mitspieler, TrainingWunschliste wuensche,
			TrainingVerlauf verlauf) {
		TrainingPaarungOptimierer optimierer = new TrainingPaarungOptimierer(verlauf, wuensche, random);
		BiPredicate<TrainingFormation, TrainingFormation> schonGegner = (a, b) -> optimierer.gegnerpaare(a, b) > 0;
		List<TrainingFormation[]> paarungen = optimierer.paare(aufteilung.spielbar(),
				() -> startPaarung(aufteilung.spielbar(), schonGegner), verlauf.istLeer() ? 1 : VERSUCHE_PAARUNG);
		int gegner = paarungen.stream().mapToInt(paar -> optimierer.gegnerpaare(paar[0], paar[1])).sum();
		List<TrainingSpiel> spiele = alsSpiele(paarungen, List.of());
		int gegenseitige = (int) paarungen.stream().filter(paar -> wuensche.erfuellt(paar[0], paar[1]) > 1).count();
		return new Kandidat(aufteilung, paarungen, new Bewertung(gegenseitige,
				wuensche.unerfuellteIn(paarungen).size(), mitspieler, gegner,
				spiele.stream().filter(TrainingSpiel::istDoubletteGegenTriplette).count(),
				spiele.stream().filter(TrainingSpiel::istInnerhalbEinerMannschaft).count()));
	}

	/** Bevorzugte Paarung als Kandidatenreihenfolge, darauf bekannte Begegnungen gemieden. */
	private List<TrainingFormation[]> startPaarung(List<TrainingFormation> spielbar,
			BiPredicate<TrainingFormation, TrainingFormation> schonGegner) {
		List<TrainingFormation> reihenfolge = new ArrayList<>();
		for (TrainingFormation[] paar : bevorzugtePaarung(spielbar)) {
			reihenfolge.add(paar[0]);
			reihenfolge.add(paar[1]);
		}
		return paareMinimal(reihenfolge, schonGegner);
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
}
