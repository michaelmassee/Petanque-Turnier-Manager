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
 * <li>Eine Nummer, die schon eine Zeile weiter oben trägt, wird ersetzt: Die Zeile behält ihre UUID und bekommt die
 * nächste Nummer. Die Nummer ist nur Anzeige, die Mannschaft erkennt das Plugin an der UUID.</li>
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
	 * @param dublette        ein mehrfach vorkommender Name, {@link TrainingNamenspruefung.Dublette#index()} zählt
	 *                        ab der Gast-Zeile im gelesenen Stand; dann ist sonst nichts geändert
	 */
	record Ergebnis(List<Zeile> zeilen, boolean geaendert, List<TrainingMannschaft> mannschaften,
			Optional<TrainingNamenspruefung.Dublette> dublette) {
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

		Optional<TrainingNamenspruefung.Dublette> dublette = dublette(gelesen, gast);
		if (dublette.isPresent()) {
			return new Ergebnis(gelesen, false, List.of(), dublette);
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

	/**
	 * Sucht im gelesenen Stand, damit die Position die Zeile im Blatt ist. Steht in der ersten Zeile nicht „Gast“,
	 * kommt „Gast“ trotzdem dazu – die Gast-Regel setzt die Zeile ja ein.
	 */
	private static Optional<TrainingNamenspruefung.Dublette> dublette(List<Zeile> gelesen, String gast) {
		List<String> namen = new ArrayList<>(gelesen.stream().map(Zeile::name).toList());
		boolean gastErgaenzt = namen.isEmpty() || !namen.get(0).equalsIgnoreCase(gast);
		if (gastErgaenzt) {
			namen.add(0, gast);
		}
		int versatz = gastErgaenzt ? 1 : 0;
		return TrainingNamenspruefung.ersteDublette(namen)
				.map(d -> new TrainingNamenspruefung.Dublette(d.name(), d.index() - versatz));
	}

	private static void vergibNummern(List<Zeile> zeilen, Supplier<String> neueUuid) {
		List<TeamNummernPlan.NrZelle> zellen = new ArrayList<>();
		Set<Integer> vergeben = new HashSet<>();
		for (Zeile zeile : zeilen.subList(1, zeilen.size())) {
			boolean hatNamen = !zeile.name().isEmpty();
			// Eine doppelte Nr gilt als fehlend: TeamNummernPlan behält die UUID und vergibt die nächste Nr.
			int nr = hatNamen && zeile.nr() > 0 && !vergeben.add(zeile.nr()) ? 0 : zeile.nr();
			zellen.add(new TeamNummernPlan.NrZelle(zeile.formel(), nr, hatNamen));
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
