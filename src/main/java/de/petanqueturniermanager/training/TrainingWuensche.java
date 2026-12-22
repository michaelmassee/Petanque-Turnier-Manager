/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.petanqueturniermanager.algorithmen.common.MaximalePaarung;
import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Liest und prüft die Wunschgegner aus den Zeilen des Blatts „Teilnehmer“ – die einzige Stelle für diese Regeln, für
 * die Auslosung ebenso wie für die Rotmarkierung im Blatt ({@link TrainingHinweise}). Es zählen die Einträge der
 * Anwesenden, von oben nach unten: Je Formation gilt der oberste gültige Eintrag, und eine bestimmte Formation kann
 * nur für eine andere Formation Wunschgegner sein. Eine Mannschaft kann insgesamt nur so oft gewünscht werden, wie sie
 * Formationen stellt ({@link TrainingFreieFormationen}). Ausnahme von der Reihenfolge: Wünschen sich zwei Formationen
 * gegenseitig, gehen sie wie in der Auslosung vor. Ungültige Einträge brechen nichts ab.
 *
 * @param gueltige höchstens ein Wunsch je Formation
 * @param fehler   Grund je Zeilenindex, warum der Eintrag dieser Zeile nicht berücksichtigt wird
 * @param infos    je Zeilenindex, worauf ein gültiger Wunsch noch wartet
 */
record TrainingWuensche(List<TrainingWunsch> gueltige, Map<Integer, String> fehler, Map<Integer, String> infos) {

	TrainingWuensche {
		gueltige = List.copyOf(gueltige);
		fehler = Map.copyOf(fehler);
		infos = Map.copyOf(infos);
	}

	static TrainingWuensche aus(List<TrainingTeilnehmerZeile> teilnehmer) {
		return new Pruefung(teilnehmer).pruefe();
	}

	/** Namen der Spieler, deren Eintrag nicht berücksichtigt wird, in Blattreihenfolge. */
	List<String> nichtBeruecksichtigt(List<TrainingTeilnehmerZeile> teilnehmer) {
		return fehler.keySet().stream().sorted().map(index -> teilnehmer.get(index).name()).toList();
	}

	/** Eine feste Formation in Meldungen, z.&nbsp;B. „1. Mannschaft/2“; ohne Nummer nur die Mannschaft. */
	static String anzeige(TrainingFormationsBezug formation) {
		return formation.istBestimmteFormation() ? formation.mannschaft() + "/" + formation.formation()
				: formation.mannschaft();
	}

	/** Prüft alle Zeilen: zuerst gegenseitige Wünsche, dann die übrigen, jeweils von oben nach unten. */
	private static final class Pruefung {

		private final List<TrainingTeilnehmerZeile> teilnehmer;
		private final TrainingAnwesende anwesende;
		/** Alle Formationen und Mannschaften des Blatts, auch mit ausschließlich Abwesenden. */
		private final Set<String> formationenImBlatt;
		private final Set<String> mannschaftenImBlatt;

		private final Map<String, TrainingWunsch> jeFormation = new LinkedHashMap<>();
		private final Map<String, TrainingWunsch> jeZielFormation = new HashMap<>();
		private final Map<Integer, String> fehler = new HashMap<>();
		private final Map<Integer, String> infos = new HashMap<>();

		private Pruefung(List<TrainingTeilnehmerZeile> teilnehmer) {
			this.teilnehmer = teilnehmer;
			anwesende = TrainingAnwesende.aus(teilnehmer);
			List<TrainingFormationsBezug> bezuege = teilnehmer.stream().map(TrainingTeilnehmerZeile::formationsBezug)
					.toList();
			formationenImBlatt = bezuege.stream().map(TrainingFormationsBezug::schluessel)
					.collect(Collectors.toUnmodifiableSet());
			mannschaftenImBlatt = bezuege.stream().map(TrainingAnwesende::mannschaftSchluessel)
					.collect(Collectors.toUnmodifiableSet());
		}

		private TrainingWuensche pruefe() {
			Map<Integer, TrainingWunsch> eintraege = new LinkedHashMap<>();
			for (int index = 0; index < teilnehmer.size(); index++) {
				TrainingTeilnehmerZeile zeile = teilnehmer.get(index);
				if (zeile.anwesend() && !zeile.wunsch().istLeer()) {
					eintraege.put(index, zeile.alsWunsch());
				}
			}
			Set<TrainingWunsch> gegenseitige = gegenseitige(eintraege.values());
			eintraege.forEach((index, wunsch) -> {
				if (istEnthalten(wunsch, gegenseitige)) {
					pruefe(index, wunsch);
				}
			});
			eintraege.forEach((index, wunsch) -> {
				if (!istEnthalten(wunsch, gegenseitige)) {
					pruefe(index, wunsch);
				}
			});
			return new TrainingWuensche(new ArrayList<>(jeFormation.values()), fehler, infos);
		}

		/**
		 * Die Wünsche von Formationen, die sich gegenseitig wünschen: so viele Paare wie möglich, jede Formation höchstens
		 * in einem; unter gleich vielen entscheidet die Reihenfolge im Blatt. Je Formation zählt der oberste für sich
		 * gültige Eintrag.
		 */
		private Set<TrainingWunsch> gegenseitige(Collection<TrainingWunsch> eintraege) {
			Map<String, TrainingWunsch> oberste = new LinkedHashMap<>();
			eintraege.stream().filter(wunsch -> pruefeEintrag(wunsch).isEmpty())
					.forEach(wunsch -> oberste.putIfAbsent(wunsch.von().schluessel(), wunsch));
			List<TrainingWunsch> kandidaten = new ArrayList<>(oberste.values());
			Set<TrainingWunsch> gegenseitige = new LinkedHashSet<>();
			for (int[] paar : MaximalePaarung.paare(kandidaten.size(),
					(a, b) -> wuenschenSichGegenseitig(kandidaten.get(a), kandidaten.get(b)))) {
				gegenseitige.add(kandidaten.get(paar[0]));
				gegenseitige.add(kandidaten.get(paar[1]));
			}
			return gegenseitige;
		}

		private static boolean wuenschenSichGegenseitig(TrainingWunsch a, TrainingWunsch b) {
			return meint(a.ziel(), b.von()) && meint(b.ziel(), a.von());
		}

		private static boolean istEnthalten(TrainingWunsch gesucht, Set<TrainingWunsch> wuensche) {
			return wuensche.stream().anyMatch(wunsch -> wunsch.von().schluessel().equals(gesucht.von().schluessel())
					&& wunsch.ziel().schluessel().equals(gesucht.ziel().schluessel()));
		}

		private static boolean meint(TrainingFormationsBezug ziel, TrainingFormationsBezug formation) {
			return ziel.istBestimmteFormation() ? ziel.schluessel().equals(formation.schluessel())
					: TrainingAnwesende.mannschaftSchluessel(ziel)
							.equals(TrainingAnwesende.mannschaftSchluessel(formation));
		}

		private void pruefe(int index, TrainingWunsch wunsch) {
			Optional<String> grund = pruefeEintrag(wunsch).or(() -> pruefeGegenAndere(wunsch));
			if (grund.isPresent()) {
				fehler.put(index, grund.get());
				return;
			}
			wartetAuf(wunsch.ziel()).ifPresent(info -> infos.put(index, info));
			jeFormation.putIfAbsent(wunsch.von().schluessel(), wunsch);
			if (wunsch.ziel().istBestimmteFormation()) {
				jeZielFormation.putIfAbsent(wunsch.ziel().schluessel(), wunsch);
			}
		}

		/** Regeln, die nur den Eintrag selbst betreffen. Ein (noch) abwesender Gegner ist kein Fehler. */
		private Optional<String> pruefeEintrag(TrainingWunsch wunsch) {
			TrainingFormationsBezug von = wunsch.von();
			TrainingFormationsBezug ziel = wunsch.ziel();
			if (!von.istBestimmteFormation()) {
				return grund("ohne.formation");
			}
			if (ziel.mannschaft().isEmpty()) {
				return grund("ohne.mannschaft");
			}
			// Gäste kommen auch spontan dazu, deshalb stehen sie nicht vorab im Blatt
			if (!ziel.gast() && !mannschaftenImBlatt.contains(TrainingAnwesende.mannschaftSchluessel(ziel))) {
				return grund("mannschaft.fehlt", ziel.mannschaft());
			}
			if (ziel.schluessel().equals(von.schluessel())) {
				return grund("eigene.formation");
			}
			if (ziel.istBestimmteFormation() && !formationenImBlatt.contains(ziel.schluessel())) {
				return grund("formation.unbekannt");
			}
			return anwesende.istVollstaendig(von) ? Optional.empty() : grund("unvollstaendig", von.formation());
		}

		/** Regeln gegenüber den schon angenommenen Einträgen. */
		private Optional<String> pruefeGegenAndere(TrainingWunsch wunsch) {
			TrainingWunsch eigener = jeFormation.get(wunsch.von().schluessel());
			if (eigener != null) {
				return eigener.ziel().schluessel().equals(wunsch.ziel().schluessel()) ? Optional.empty()
						: grund("verschieden");
			}
			TrainingWunsch anderer = jeZielFormation.get(wunsch.ziel().schluessel());
			if (anderer != null) {
				return grund("vergeben", anzeige(wunsch.ziel()), anzeige(anderer.von()));
			}
			return pruefeFreieFormationen(wunsch, jeFormation.values());
		}

		/** Ob die gewünschte Mannschaft neben den schon angenommenen Wünschen noch eine Formation frei hat. */
		private Optional<String> pruefeFreieFormationen(TrainingWunsch wunsch, Collection<TrainingWunsch> bisherige) {
			String mannschaft = TrainingAnwesende.mannschaftSchluessel(wunsch.ziel());
			TrainingFreieFormationen formationen = anwesende.jeMannschaft().get(mannschaft);
			if (formationen == null) {
				return Optional.empty();
			}
			if (!formationen.reichenFuer(List.of(wunsch))) {
				return grund("keine.andere.formation", wunsch.ziel().mannschaft());
			}
			List<TrainingWunsch> andere = bisherige.stream().filter(bisheriger -> TrainingAnwesende
					.mannschaftSchluessel(bisheriger.ziel()).equals(mannschaft)).toList();
			if (formationen.reichenFuer(Stream.concat(andere.stream(), Stream.of(wunsch)).toList())) {
				return Optional.empty();
			}
			return grund("keine.freie.formation", wunsch.ziel().mannschaft(),
					andere.stream().map(anderer -> anzeige(anderer.von())).collect(Collectors.joining(", ")));
		}

		private Optional<String> wartetAuf(TrainingFormationsBezug ziel) {
			if (!anwesende.jeMannschaft().containsKey(TrainingAnwesende.mannschaftSchluessel(ziel))) {
				return Optional.of(I18n.get("training.hinweis.info.gegner.niemand", anzeige(ziel)));
			}
			return ziel.istBestimmteFormation() && !anwesende.istVollstaendig(ziel)
					? Optional.of(I18n.get("training.hinweis.info.gegner.unvollstaendig", anzeige(ziel)))
					: Optional.empty();
		}

		private static Optional<String> grund(String schluessel, Object... angaben) {
			return Optional.of(I18n.get("training.hinweis.wunsch." + schluessel, angaben));
		}
	}
}
