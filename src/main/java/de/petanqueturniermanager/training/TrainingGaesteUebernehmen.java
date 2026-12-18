/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;

/**
 * Trägt Spieler aus dem Spieler-DB-Dialog sofort als anwesend ins Blatt „Teilnehmer“ ein (Regeln:
 * {@link TrainingGastPlan}) – wie die Übernahme in eine Meldeliste direkt beim Doppelklick, ohne SheetRunner, auf
 * dem LO-Main-Thread des Dialogs. Der Blattschutz wird dafür aufgehoben und danach wieder gesetzt.
 */
public final class TrainingGaesteUebernehmen {

	private final WorkingSpreadsheet workingSpreadsheet;

	public TrainingGaesteUebernehmen(WorkingSpreadsheet workingSpreadsheet) {
		this.workingSpreadsheet = workingSpreadsheet;
	}

	/** @return das Ergebnis mit allen Teilnehmern nach dem Eintragen */
	public TrainingGastPlan.Ergebnis uebernehme(List<TrainingDbEintrag> eintraege) throws GenerateException {
		var dokument = workingSpreadsheet.getWorkingSpreadsheetDocument();
		XSpreadsheet blatt = TrainingTeilnehmerBlatt.findeOderFehler(dokument);
		List<String> vereinsmannschaften = TrainingMannschaften.ausDokument(workingSpreadsheet);
		TrainingGastPlan.Ergebnis ergebnis = TrainingGastPlan.berechne(TrainingTeilnehmerBlatt.lese(blatt, dokument),
				eintraege, vereinsmannschaften);
		TrainingBlattschutz.entsperreAlle(dokument);
		try {
			TrainingTeilnehmerBlatt.schreibeDaten(new TrainingDokumentBlatt(workingSpreadsheet, blatt),
					ergebnis.teilnehmer(), vereinsmannschaften);
		} finally {
			TrainingBlattschutz.schuetzeAlle(dokument);
		}
		return ergebnis;
	}
}
