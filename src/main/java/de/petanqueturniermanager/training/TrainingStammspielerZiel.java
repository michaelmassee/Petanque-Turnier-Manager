/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.MannschaftsUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerUebernahmeZiel;

/**
 * Ziel der Spieler-DB-Übernahme in einem Training-Dokument: das Blatt „Stammspieler“. Der Dialog merkt Spieler nur
 * vor; eingetragen werden sie nach dem Schließen in einem Rutsch von {@link TrainingSpielerDbUebernahme}, mit den
 * Regeln aus {@link TrainingDbUebernahmePlan}. Gleiche Namen gleicht das Training selbst ab, der Dialog fragt daher
 * nicht nach.
 */
public final class TrainingStammspielerZiel implements SpielerUebernahmeZiel, MannschaftsUebernahmeZiel {

	/** Kopfzeile + 1-basierte Zählung: Datenzeile i steht in Zeile i + 2. */
	private static final int ZEILEN_VERSATZ = TrainingStammspielerBlatt.ERSTE_DATENZEILE + 1;

	private final List<TrainingStammspieler> bestand;
	private final List<TrainingDbEintrag> vorgemerkt = new ArrayList<>();

	TrainingStammspielerZiel(List<TrainingStammspieler> bestand) {
		this.bestand = List.copyOf(bestand);
	}

	/** Liest die Stammspieler einmal ein; fehlt das Blatt noch, beginnt die Übernahme mit einer leeren Liste. */
	public static TrainingStammspielerZiel fuer(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		return new TrainingStammspielerZiel(TrainingStammspielerBlatt.finde(dokument)
				.map(blatt -> TrainingStammspielerBlatt.lese(blatt, dokument)).orElse(List.of()));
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
			daten.add(new MeldelisteSpielerDaten(bestand.get(index).name(), "", null, index + ZEILEN_VERSATZ));
		}
		return daten;
	}

	@Override
	public Formation getFormation() {
		return Formation.TETE;
	}

	@Override
	public List<String> getVorhandeneSpielernamen() {
		return Stream.concat(bestand.stream().map(TrainingStammspieler::name),
				vorgemerkt.stream().map(TrainingDbEintrag::name)).toList();
	}

	@Override
	public String getStatusText() {
		return I18n.get("spielerdb.suche.training_status", bestand.size(), vorgemerkt.size());
	}

	@Override
	public int findeZeileMitName(String spielerName) {
		String schluessel = TrainingStammspieler.namensSchluessel(spielerName);
		for (int index = 0; index < bestand.size(); index++) {
			if (bestand.get(index).namensSchluessel().equals(schluessel)) {
				return index + ZEILEN_VERSATZ;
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
		spieler.forEach(s -> vorgemerkt.add(new TrainingDbEintrag(s.spielernameVollstaendig(),
				s.mannschaftName() == null ? "" : s.mannschaftName(), false)));
		return spieler.size();
	}

	@Override
	public int uebernehmeMannschaft(String mannschaftName, List<SpielerMitVerein> spieler) {
		spieler.forEach(s -> vorgemerkt.add(new TrainingDbEintrag(s.spielernameVollstaendig(), mannschaftName, true)));
		return spieler.size();
	}
}
