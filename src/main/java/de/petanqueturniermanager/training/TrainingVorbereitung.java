/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import de.petanqueturniermanager.spielerdb.SpielerMitVerein;

/**
 * Stand aus der Spieler-DB für einen neuen Trainingstag.
 *
 * @param vereinNr      gewählter Verein (wird im Dokument gemerkt)
 * @param vereinName    Name des Vereins, für den Titel des Blatts
 * @param mannschaftNrs gewählte Vereinsmannschaften (werden im Dokument gemerkt)
 * @param vereinsmannschaften Namen aller Mannschaften des Vereins (werden im Dokument gemerkt), Auswahl der Spalte
 *                      „Mannschaft“
 * @param zeilen        alle Spieler der gewählten Mannschaften, sortiert nach Mannschaft, Nachname, Vorname
 */
public record TrainingVorbereitung(int vereinNr, String vereinName, List<Integer> mannschaftNrs,
		List<String> vereinsmannschaften, List<TrainingTeilnehmerZeile> zeilen) {

	public TrainingVorbereitung {
		requireNonNull(vereinName);
		mannschaftNrs = List.copyOf(mannschaftNrs);
		vereinsmannschaften = List.copyOf(vereinsmannschaften);
		zeilen = List.copyOf(zeilen);
	}

	/**
	 * @param spielerJeMannschaft Mannschaftsname → Spieler, in der Reihenfolge der Mannschaften; die Spieler so, wie
	 *                            die Spieler-DB sie liefert (Nachname, Vorname)
	 */
	public static TrainingVorbereitung aus(int vereinNr, String vereinName, List<Integer> mannschaftNrs,
			List<String> vereinsmannschaften, Map<String, List<SpielerMitVerein>> spielerJeMannschaft) {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		spielerJeMannschaft.forEach((mannschaft, spieler) -> spieler.forEach(s -> zeilen
				.add(new TrainingTeilnehmerZeile(mannschaft, s.vorname(), s.nachname(), false, "", s.nr()))));
		return new TrainingVorbereitung(vereinNr, vereinName, mannschaftNrs, vereinsmannschaften, zeilen);
	}
}
