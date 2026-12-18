/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;

/**
 * Die Mannschaften eines Trainingstags. Beim Start merkt sich das Dokument die Namen aller Vereinsmannschaften aus
 * der Spieler-DB; sie bilden zusammen mit „Gast“ die Auswahl der Spalte „Mannschaft“, über die Spieler für den
 * Trainingstag umgesetzt werden. Die Spieler-DB bleibt unverändert. Fehlt die gemerkte Liste, gelten die
 * Mannschaften im Blatt „Teilnehmer“.
 */
final class TrainingMannschaften {

	/** Trennt die Namen in der Dokument-Property; ein Zeilenumbruch kommt in keinem Mannschaftsnamen vor. */
	private static final String TRENNER = "\n";

	private TrainingMannschaften() {
	}

	/** Wert der Dokument-Property {@link TrainingTagVorbereiten#PROPERTY_VEREINSMANNSCHAFTEN}. */
	static String alsProperty(List<String> vereinsmannschaften) {
		return String.join(TRENNER, vereinsmannschaften);
	}

	/** Die beim Start gemerkten Vereinsmannschaften des Dokuments; leer bei einem Trainingstag ohne Liste. */
	static List<String> ausDokument(WorkingSpreadsheet workingSpreadsheet) {
		return ausProperty(new DocumentPropertiesHelper(workingSpreadsheet)
				.getStringProperty(TrainingTagVorbereiten.PROPERTY_VEREINSMANNSCHAFTEN, ""));
	}

	/** Liest die Dokument-Property; leere Einträge werden übergangen. */
	static List<String> ausProperty(String wert) {
		return Arrays.stream(wert.split(TRENNER)).map(String::strip).filter(name -> !name.isEmpty()).toList();
	}

	/**
	 * Die Mannschaften im Blatt „Teilnehmer“ ohne Gäste, in der Reihenfolge ihres ersten Vorkommens, jede einmal
	 * (ohne Groß-/Kleinschreibung).
	 */
	static List<String> imBlatt(List<TrainingTeilnehmerZeile> teilnehmer) {
		Map<String, String> mannschaften = new LinkedHashMap<>();
		teilnehmer.stream().filter(zeile -> !zeile.istGast()).forEach(zeile -> mannschaften
				.putIfAbsent(TrainingTeilnehmerZeile.namensSchluessel(zeile.mannschaft()), zeile.mannschaft()));
		return List.copyOf(mannschaften.values());
	}

	/**
	 * Alle wählbaren Mannschaften ohne „Gast“: zuerst die Vereinsmannschaften, dann Mannschaften, die nur im Blatt
	 * stehen (ältere Trainingstage ohne gemerkte Liste, inzwischen umbenannte Mannschaften).
	 */
	static List<String> alle(List<String> vereinsmannschaften, List<TrainingTeilnehmerZeile> teilnehmer) {
		List<String> alle = new ArrayList<>(vereinsmannschaften);
		imBlatt(teilnehmer).stream().filter(mannschaft -> finde(alle, mannschaft).isEmpty()).forEach(alle::add);
		return List.copyOf(alle);
	}

	/** Die Auswahlliste der Spalte „Mannschaft“: alle Mannschaften und „Gast“. */
	static List<String> auswahl(List<String> vereinsmannschaften, List<TrainingTeilnehmerZeile> teilnehmer) {
		List<String> auswahl = new ArrayList<>(alle(vereinsmannschaften, teilnehmer));
		auswahl.add(TrainingTeilnehmerZeile.gastBezeichnung());
		return List.copyOf(auswahl);
	}

	/** Die Mannschaft aus {@code mannschaften} in deren Schreibweise, ohne Groß-/Kleinschreibung verglichen. */
	static Optional<String> finde(List<String> mannschaften, String gesucht) {
		String schluessel = TrainingTeilnehmerZeile.namensSchluessel(gesucht);
		return mannschaften.stream()
				.filter(mannschaft -> TrainingTeilnehmerZeile.namensSchluessel(mannschaft).equals(schluessel))
				.findFirst();
	}

	/**
	 * Ordnet die Zeilen nach Mannschaft in der Reihenfolge von {@link #alle}, Gäste am Ende. Innerhalb einer
	 * Mannschaft bleibt die Reihenfolge erhalten; ein umgesetzter Spieler kommt so in den Block seiner neuen
	 * Mannschaft.
	 */
	static List<TrainingTeilnehmerZeile> sortiere(List<TrainingTeilnehmerZeile> teilnehmer,
			List<String> vereinsmannschaften) {
		List<String> reihenfolge = alle(vereinsmannschaften, teilnehmer).stream()
				.map(TrainingTeilnehmerZeile::namensSchluessel).toList();
		Comparator<TrainingTeilnehmerZeile> nachMannschaft = Comparator.comparingInt(
				zeile -> zeile.istGast() ? reihenfolge.size()
						: reihenfolge.indexOf(TrainingTeilnehmerZeile.namensSchluessel(zeile.mannschaft())));
		return teilnehmer.stream().sorted(nachMannschaft).toList();
	}
}
