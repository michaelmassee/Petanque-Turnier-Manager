/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.kompatibilitaet.DokumentKompatibilitaet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;

/**
 * Trägt Spieler aus dem Spieler-DB-Dialog sofort als anwesend ins Blatt „Teilnehmer“ ein (Regeln:
 * {@link TrainingGastPlan}) – wie die Übernahme in eine Meldeliste direkt beim Doppelklick, ohne SheetRunner, auf
 * dem LO-Main-Thread des Dialogs. Im Turniermodus wird der Blattschutz dafür aufgehoben und danach wieder gesetzt.
 */
public final class TrainingGaesteUebernehmen {

	private final WorkingSpreadsheet workingSpreadsheet;

	public TrainingGaesteUebernehmen(WorkingSpreadsheet workingSpreadsheet) {
		this.workingSpreadsheet = workingSpreadsheet;
	}

	/** @return das Ergebnis mit allen Teilnehmern nach dem Eintragen */
	public TrainingGastPlan.Ergebnis uebernehme(List<TrainingDbEintrag> eintraege) throws GenerateException {
		// Ohne SheetRunner stellt niemand sonst ein Dokument einer älteren Plugin-Version vorher um
		DokumentKompatibilitaet.stelleAktualisierbarSicher(workingSpreadsheet);
		var dokument = workingSpreadsheet.getWorkingSpreadsheetDocument();
		XSpreadsheet blatt = TrainingTeilnehmerBlatt.findeOderFehler(dokument);
		List<String> vereinsmannschaften = TrainingMannschaften.ausDokument(workingSpreadsheet);
		TrainingGastPlan.Ergebnis ergebnis = TrainingGastPlan.berechne(TrainingTeilnehmerBlatt.lese(blatt, dokument),
				eintraege, vereinsmannschaften);
		// Läuft im Dialog ohne SheetRunner: Blattschutz-Scope im Turniermodus selbst öffnen
		try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.TRAINING, workingSpreadsheet)) {
			BlattschutzManager.get().ensureUnprotectedInScope(blatt);
			TrainingTeilnehmerBlatt.schreibeDaten(new TrainingDokumentBlatt(workingSpreadsheet, blatt),
					ergebnis.teilnehmer(), vereinsmannschaften);
		}
		return ergebnis;
	}
}
