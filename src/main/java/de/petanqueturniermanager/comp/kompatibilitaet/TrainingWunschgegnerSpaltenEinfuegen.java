/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.training.TrainingWunschgegnerSpalten;

/**
 * 5.50.20: Das Blatt „Teilnehmer“ des Trainings hat vor der ausgeblendeten Spieler-Nr die Spalten „Wunschgegner“ und
 * „Gegner-Formation“. In bestehenden Trainingsdokumenten werden sie leer eingefügt; Anwesenheit, Formationen und
 * Runden bleiben erhalten. Erkannt wird das alte Layout an der Überschrift der Spieler-Nr, dadurch ist der Schritt
 * idempotent.
 */
final class TrainingWunschgegnerSpaltenEinfuegen implements DokumentMigration {

	@Override
	public String abVersion() {
		return "5.50.20";
	}

	@Override
	public boolean istMigrierbar() {
		return true;
	}

	@Override
	public boolean istNoetigOhneVersion(WorkingSpreadsheet ws) {
		return TrainingWunschgegnerSpalten.blattOhneSpalten(ws).isPresent();
	}

	@Override
	public void migriere(WorkingSpreadsheet ws) throws GenerateException {
		Optional<XSpreadsheet> blatt = TrainingWunschgegnerSpalten.blattOhneSpalten(ws);
		if (blatt.isPresent()) {
			BlattschutzManager.get().mitEntsperrt(blatt.get(), () -> {
				TrainingWunschgegnerSpalten.fuegeEin(ws, blatt.get());
				return null;
			});
		}
	}
}
