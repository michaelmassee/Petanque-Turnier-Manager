/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerUebernahmeZiel;

/**
 * Ziel der Spieler-DB-Übernahme in einem Training-Dokument: das Blatt „Teilnehmer“. Der Dialog merkt Spieler nur
 * vor; eingetragen (und als anwesend markiert) werden sie nach dem Schließen in einem Rutsch von
 * {@link TrainingGaesteUebernehmen}. Bereits anwesende Spieler gelten als vorhanden; Abwesende lassen sich so per
 * Doppelklick auf anwesend setzen. Gleiche Spieler gleicht das Training über die Spieler-Nr selbst ab, der Dialog
 * fragt daher nicht nach.
 */
public final class TrainingTeilnehmerZiel implements SpielerUebernahmeZiel {

	private final List<TrainingTeilnehmerZeile> bestand;
	private final List<TrainingDbEintrag> vorgemerkt = new ArrayList<>();

	TrainingTeilnehmerZiel(List<TrainingTeilnehmerZeile> bestand) {
		this.bestand = List.copyOf(bestand);
	}

	/** Die im Dialog vorgemerkten Spieler, in der Reihenfolge der Übernahme. */
	public List<TrainingDbEintrag> vorgemerkt() {
		return List.copyOf(vorgemerkt);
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
		return Stream.concat(bestand.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::name), vorgemerkt.stream().map(TrainingDbEintrag::name)).toList();
	}

	@Override
	public String getStatusText() {
		return I18n.get("spielerdb.suche.training_status",
				bestand.stream().filter(TrainingTeilnehmerZeile::anwesend).count(), vorgemerkt.size());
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
	public int schreibeBlock(List<SpielerMitVerein> spieler) {
		spieler.forEach(s -> vorgemerkt.add(new TrainingDbEintrag(s.nr(), s.vorname(), s.nachname(),
				s.mannschaftName() == null ? "" : s.mannschaftName())));
		return spieler.size();
	}
}
