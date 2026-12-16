/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import de.petanqueturniermanager.basesheet.meldeliste.NrZellFormel;
import de.petanqueturniermanager.basesheet.meldeliste.TeamNummernPlan;

/**
 * Abgleich des Blatts „Mannschaften“, UNO-frei. Nummern und UUIDs vergibt {@link TeamNummernPlan} wie in der
 * Meldeliste ({@code PTM.ALG.TNRUUID(nr;"uuid")} in der Nr-Zelle): neue Zeilen bekommen die nächste Nummer,
 * vorhandene Nummern bleiben, eine kopierte UUID wird neu vergeben.
 * <ul>
 * <li>Die erste Datenzeile ist fest „Gast“ ohne Nummer. Steht dort eine Mannschaft, rückt sie mit Nr und UUID ans
 * Ende der Liste.</li>
 * <li>Eine Nr-Zelle ohne Namen wird geleert.</li>
 * <li>Ein doppelter Name (auch „Gast“ in einer weiteren Zeile) wird gemeldet, die Liste bleibt dann unverändert.</li>
 * </ul>
 */
final class TrainingMannschaftenPlan {

	/**
	 * Inhalt einer Datenzeile.
	 *
	 * @param formel Formeltext der Nr-Zelle, leer bei leerer Zelle
	 * @param nr     angezeigte Nummer, {@code <= 0} ohne Nummer
	 * @param name   Name der Mannschaft, leer bei leerer Zelle
	 */
	record Zeile(String formel, int nr, String name) {

		Zeile {
			name = name.strip();
		}

		boolean istLeer() {
			return formel.isEmpty() && name.isEmpty();
		}
	}

	/**
	 * @param zeilen          Datenzeilen nach dem Abgleich, ab der Gast-Zeile
	 * @param geaendert       ob {@code zeilen} vom gelesenen Stand abweichen
	 * @param mannschaften    Mannschaften ohne Gast, in Zeilenreihenfolge
	 * @param doppelterName   ein mehrfach vorkommender Name; dann ist sonst nichts geändert
	 */
	record Ergebnis(List<Zeile> zeilen, boolean geaendert, List<TrainingMannschaft> mannschaften,
			Optional<String> doppelterName) {
	}

	private TrainingMannschaftenPlan() {
	}

	/**
	 * @param gelesen  Datenzeilen ab der Gast-Zeile
	 * @param gast     Bezeichnung der Gäste
	 * @param neueUuid Quelle für neue UUIDs
	 */
	static Ergebnis berechne(List<Zeile> gelesen, String gast, Supplier<String> neueUuid) {
		List<Zeile> zeilen = new ArrayList<>(gelesen);
		if (zeilen.isEmpty()) {
			zeilen.add(new Zeile("", 0, ""));
		}
		stelleGastZeileSicher(zeilen, gast);
		leereNrOhneNamen(zeilen);

		Optional<String> doppelt = TrainingNamenspruefung.ersterDoppelterName(
				zeilen.stream().map(Zeile::name).filter(name -> !name.isEmpty()).toList());
		if (doppelt.isPresent()) {
			return new Ergebnis(gelesen, false, List.of(), doppelt);
		}
		vergibNummern(zeilen, neueUuid);
		return new Ergebnis(zeilen, !zeilen.equals(gelesen), mannschaften(zeilen), Optional.empty());
	}

	private static void stelleGastZeileSicher(List<Zeile> zeilen, String gast) {
		Zeile erste = zeilen.get(0);
		Zeile gastZeile = new Zeile("", 0, gast);
		if (erste.equals(gastZeile)) {
			return;
		}
		boolean istMannschaft = !erste.name().isEmpty() && !erste.name().equalsIgnoreCase(gast);
		if (istMannschaft) {
			int ende = zeilen.size();
			while (ende > 1 && zeilen.get(ende - 1).istLeer()) {
				ende--;
			}
			zeilen.add(ende, erste);
		}
		zeilen.set(0, gastZeile);
	}

	private static void leereNrOhneNamen(List<Zeile> zeilen) {
		for (int index = 1; index < zeilen.size(); index++) {
			Zeile zeile = zeilen.get(index);
			if (zeile.name().isEmpty() && !zeile.formel().isEmpty()) {
				zeilen.set(index, new Zeile("", 0, ""));
			}
		}
	}

	private static void vergibNummern(List<Zeile> zeilen, Supplier<String> neueUuid) {
		List<TeamNummernPlan.NrZelle> zellen = new ArrayList<>();
		for (Zeile zeile : zeilen.subList(1, zeilen.size())) {
			zellen.add(new TeamNummernPlan.NrZelle(zeile.formel(), zeile.nr(), !zeile.name().isEmpty()));
		}
		for (TeamNummernPlan.Aenderung aenderung : TeamNummernPlan.berechne(zellen,
				TeamNummernPlan.Strategie.HOCHZAEHLEN, neueUuid)) {
			int index = aenderung.index() + 1;
			zeilen.set(index, new Zeile(aenderung.formel(), aenderung.nr(), zeilen.get(index).name()));
		}
	}

	private static List<TrainingMannschaft> mannschaften(List<Zeile> zeilen) {
		List<TrainingMannschaft> mannschaften = new ArrayList<>();
		Set<String> uuids = new HashSet<>();
		for (Zeile zeile : zeilen.subList(1, zeilen.size())) {
			if (zeile.name().isEmpty()) {
				continue;
			}
			NrZellFormel.lese(zeile.formel(), NrZellFormel.Art.TEAM).filter(f -> uuids.add(f.uuid()))
					.ifPresent(f -> mannschaften.add(new TrainingMannschaft(f.uuid(), zeile.nr(), zeile.name())));
		}
		return mannschaften;
	}
}
