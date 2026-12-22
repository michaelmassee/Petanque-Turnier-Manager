/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Liest und prüft die Wunschgegner aus den Zeilen des Blatts „Teilnehmer“ – die einzige Stelle für diese Regeln, für
 * die Auslosung ebenso wie für die Rotmarkierung im Blatt ({@link TrainingWunschHinweis}). Es zählen die Einträge der
 * Anwesenden, von oben nach unten: Je Formation gilt der oberste gültige Eintrag, und eine bestimmte Formation kann
 * nur für eine andere Formation Wunschgegner sein. Eine Mannschaft kann insgesamt nur so oft gewünscht werden, wie sie
 * Formationen stellt ({@link TrainingFreieFormationen}). Ungültige Einträge brechen nichts ab.
 *
 * @param gueltige höchstens ein Wunsch je Formation
 * @param hinweise Grund je Zeilenindex, warum der Eintrag dieser Zeile nicht berücksichtigt wird
 */
record TrainingWuensche(List<TrainingWunsch> gueltige, Map<Integer, String> hinweise) {

	TrainingWuensche {
		gueltige = List.copyOf(gueltige);
		hinweise = Map.copyOf(hinweise);
	}

	static TrainingWuensche aus(List<TrainingTeilnehmerZeile> teilnehmer) {
		Set<String> eingetrageneFormationen = teilnehmer.stream().map(zeile -> formationVon(zeile).schluessel())
				.collect(Collectors.toUnmodifiableSet());
		Map<String, TrainingWunsch> jeFormation = new LinkedHashMap<>();
		Map<String, TrainingWunsch> jeZielFormation = new HashMap<>();
		Map<Integer, String> hinweise = new HashMap<>();
		Map<String, TrainingFreieFormationen> jeMannschaft = teilnehmer.stream()
				.filter(TrainingTeilnehmerZeile::anwesend).map(TrainingWuensche::formationVon)
				.collect(Collectors.groupingBy(TrainingWuensche::mannschaftSchluessel,
						Collectors.collectingAndThen(Collectors.toList(), TrainingFreieFormationen::aus)));
		for (int index = 0; index < teilnehmer.size(); index++) {
			TrainingTeilnehmerZeile zeile = teilnehmer.get(index);
			if (!zeile.anwesend() || zeile.wunsch().istLeer()) {
				continue;
			}
			TrainingWunsch wunsch = alsWunsch(zeile);
			Optional<String> hinweis = pruefeEintrag(wunsch, eingetrageneFormationen)
					.or(() -> pruefeGegenAndere(wunsch, jeFormation, jeZielFormation, jeMannschaft));
			if (hinweis.isPresent()) {
				hinweise.put(index, hinweis.get());
				continue;
			}
			jeFormation.putIfAbsent(wunsch.von().schluessel(), wunsch);
			if (wunsch.ziel().istBestimmteFormation()) {
				jeZielFormation.putIfAbsent(wunsch.ziel().schluessel(), wunsch);
			}
		}
		return new TrainingWuensche(new ArrayList<>(jeFormation.values()), hinweise);
	}

	/** Namen der Spieler, deren Eintrag nicht berücksichtigt wird, in Blattreihenfolge. */
	List<String> nichtBeruecksichtigt(List<TrainingTeilnehmerZeile> teilnehmer) {
		return hinweise.keySet().stream().sorted().map(index -> teilnehmer.get(index).name()).toList();
	}

	/** Regeln, die nur den Eintrag selbst betreffen. Ein (noch) abwesender Gegner ist kein Fehler. */
	private static Optional<String> pruefeEintrag(TrainingWunsch wunsch, Set<String> eingetrageneFormationen) {
		TrainingFormationsBezug ziel = wunsch.ziel();
		if (!wunsch.von().istBestimmteFormation()) {
			return hinweis("ohne.formation");
		}
		if (ziel.mannschaft().isEmpty()) {
			return hinweis("ohne.mannschaft");
		}
		if (!ziel.istBestimmteFormation()) {
			return Optional.empty();
		}
		if (ziel.schluessel().equals(wunsch.von().schluessel())) {
			return hinweis("eigene.formation");
		}
		return eingetrageneFormationen.contains(ziel.schluessel()) ? Optional.empty() : hinweis("formation.unbekannt");
	}

	/** Regeln gegenüber den weiter oben stehenden Einträgen. */
	private static Optional<String> pruefeGegenAndere(TrainingWunsch wunsch, Map<String, TrainingWunsch> jeFormation,
			Map<String, TrainingWunsch> jeZielFormation, Map<String, TrainingFreieFormationen> jeMannschaft) {
		TrainingWunsch eigener = jeFormation.get(wunsch.von().schluessel());
		if (eigener != null) {
			return eigener.ziel().schluessel().equals(wunsch.ziel().schluessel()) ? Optional.empty()
					: hinweis("verschieden");
		}
		TrainingWunsch anderer = jeZielFormation.get(wunsch.ziel().schluessel());
		if (anderer != null) {
			return hinweis("vergeben", anzeige(wunsch.ziel()), anzeige(anderer.von()));
		}
		return pruefeFreieFormationen(wunsch, jeFormation.values(), jeMannschaft);
	}

	/** Ob die gewünschte Mannschaft neben den weiter oben stehenden Wünschen noch eine Formation frei hat. */
	private static Optional<String> pruefeFreieFormationen(TrainingWunsch wunsch, Collection<TrainingWunsch> bisherige,
			Map<String, TrainingFreieFormationen> jeMannschaft) {
		String mannschaft = mannschaftSchluessel(wunsch.ziel());
		List<TrainingWunsch> andere = bisherige.stream()
				.filter(bisheriger -> mannschaftSchluessel(bisheriger.ziel()).equals(mannschaft)).toList();
		TrainingFreieFormationen formationen = jeMannschaft.get(mannschaft);
		if (andere.isEmpty() || formationen == null
				|| formationen.reichenFuer(Stream.concat(andere.stream(), Stream.of(wunsch)).toList())) {
			return Optional.empty();
		}
		return hinweis("keine.freie.formation", wunsch.ziel().mannschaft(), andere.stream()
				.map(anderer -> anzeige(anderer.von())).collect(Collectors.joining(", ")));
	}

	private static String mannschaftSchluessel(TrainingFormationsBezug formation) {
		return new TrainingFormationsBezug(formation.mannschaft(), formation.gast(), "").schluessel();
	}

	private static Optional<String> hinweis(String grund, Object... angaben) {
		return Optional.of(I18n.get("training.hinweis.wunsch." + grund, angaben));
	}

	/** Eine feste Formation in Meldungen, z.&nbsp;B. „1. Mannschaft/2“. */
	static String anzeige(TrainingFormationsBezug formation) {
		return formation.mannschaft() + "/" + formation.formation();
	}

	private static TrainingWunsch alsWunsch(TrainingTeilnehmerZeile zeile) {
		TrainingWunschEintrag eintrag = zeile.wunsch();
		return new TrainingWunsch(formationVon(zeile),
				new TrainingFormationsBezug(eintrag.mannschaft(), eintrag.istGast(), eintrag.formation()));
	}

	private static TrainingFormationsBezug formationVon(TrainingTeilnehmerZeile zeile) {
		return new TrainingFormationsBezug(zeile.mannschaftOderGast(), zeile.istGast(), zeile.formation());
	}
}
