/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel.MeldelisteSchreibException;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerUebernahmeZiel;

/**
 * Ziel der Spieler-DB-Übernahme in einem Training-Dokument: das Blatt „Teilnehmer“. Wie bei einer Meldeliste trägt
 * jeder Doppelklick den Spieler sofort ein, als anwesend ({@link TrainingGaesteUebernehmen}). Bereits anwesende
 * Spieler gelten als vorhanden; Abwesende lassen sich so per Doppelklick auf anwesend setzen. Gleiche Spieler gleicht
 * das Training über die Spieler-Nr selbst ab, der Dialog fragt daher nicht nach. Die Vereinsmannschaft eines Spielers
 * zählt nur, wenn er zum Verein des Trainingstags gehört: Ein Gast aus einem fremden Verein mit gleich benannter
 * Mannschaft („1. Mannschaft“) bleibt so Gast.
 */
public final class TrainingTeilnehmerZiel implements SpielerUebernahmeZiel {

	/** Trägt Spieler ins Blatt ein und liefert alle Teilnehmer danach. */
	@FunctionalInterface
	interface Eintragen {
		List<TrainingTeilnehmerZeile> uebernehme(List<TrainingDbEintrag> eintraege) throws MeldelisteSchreibException;
	}

	private final int vereinNr;
	private final Eintragen eintragen;
	private List<TrainingTeilnehmerZeile> bestand;

	/**
	 * @param vereinNr Verein des Trainingstags ({@link TrainingTagVorbereiten#PROPERTY_VEREIN}), 0 wenn unbekannt
	 */
	TrainingTeilnehmerZiel(List<TrainingTeilnehmerZeile> bestand, int vereinNr, Eintragen eintragen) {
		this.bestand = List.copyOf(bestand);
		this.vereinNr = vereinNr;
		this.eintragen = eintragen;
	}

	@Override
	public String getSystemBezeichnung() {
		return TurnierSystem.TRAINING.getBezeichnung();
	}

	@Override
	public List<MeldelisteSpielerDaten> leseAlleSpielerRoh() {
		List<MeldelisteSpielerDaten> daten = new ArrayList<>(bestand.size());
		for (int index = 0; index < bestand.size(); index++) {
			daten.add(new MeldelisteSpielerDaten(bestand.get(index).vorname(), bestand.get(index).nachname(), null,
					TrainingTeilnehmerBlatt.zeileFuerMeldung(index)));
		}
		return daten;
	}

	@Override
	public Formation getFormation() {
		return Formation.TETE;
	}

	@Override
	public List<String> getVorhandeneSpielernamen() {
		return bestand.stream().filter(TrainingTeilnehmerZeile::anwesend).map(TrainingTeilnehmerZeile::name).toList();
	}

	@Override
	public String getStatusText() {
		return I18n.get("spielerdb.suche.training_status",
				bestand.stream().filter(TrainingTeilnehmerZeile::anwesend).count());
	}

	@Override
	public int findeZeileMitName(String spielerName) {
		String schluessel = TrainingTeilnehmerZeile.namensSchluessel(spielerName);
		for (int index = 0; index < bestand.size(); index++) {
			if (bestand.get(index).namensSchluessel().equals(schluessel)) {
				return TrainingTeilnehmerBlatt.zeileFuerMeldung(index);
			}
		}
		return -1;
	}

	@Override
	public boolean fragtBeiVorhandenemNamen() {
		return false;
	}

	@Override
	public int schreibeBlock(List<SpielerMitVerein> spieler) throws MeldelisteSchreibException {
		bestand = List.copyOf(eintragen.uebernehme(spieler.stream().map(s -> new TrainingDbEintrag(s.nr(),
				s.vorname(), s.nachname(), vereinsmannschaft(s))).toList()));
		return spieler.size();
	}

	/** Mannschaft des Spielers, falls er zum Verein des Trainingstags gehört; sonst leer (Gast). */
	private String vereinsmannschaft(SpielerMitVerein spieler) {
		boolean eigenerVerein = vereinNr != 0 && spieler.vereinNr() != null && spieler.vereinNr() == vereinNr;
		return eigenerVerein && spieler.mannschaftName() != null ? spieler.mannschaftName() : "";
	}
}
