/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheetsync.EingabeSignatur;
import de.petanqueturniermanager.helper.sheetsync.SignaturQuelle;

/**
 * Automatischer Abgleich des Blatts „Mannschaften“, sobald der Anwender ein anderes Blatt aufruft (Sheet-Sync):
 * Gast-Zeile, Nummern und UUIDs wie in der Meldeliste, umbenannte Mannschaften in „Stammspieler“ nachziehen. Ein
 * doppelter Name bricht still ab – die rote Markierung im Blatt zeigt ihn, die Meldung kommt erst beim nächsten
 * Training-Befehl.
 */
public class TrainingMannschaftenSheetUpdate extends AbstractTrainingSheetRunner {

	public TrainingMannschaftenSheetUpdate(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, "TrainingMannschaftenUpdate");
	}

	/** Nr und Name aller Datenzeilen ab der Gast-Zeile; ein fehlendes Blatt ist kein Fehler. */
	public static EingabeSignatur signatur() {
		return new EingabeSignatur(xDoc -> List.of(new SignaturQuelle("TRAINING-MANNSCHAFTEN",
				SheetMetadataHelper.SCHLUESSEL_TRAINING_MANNSCHAFTEN, TrainingMannschaftenBlatt.GAST_ZEILE,
				TrainingMannschaftenBlatt.LETZTE_DATENZEILE - TrainingMannschaftenBlatt.GAST_ZEILE + 1,
				Set.of(TrainingMannschaftenBlatt.SPALTE_NR, TrainingMannschaftenBlatt.SPALTE_NAME), false)));
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return TrainingMannschaftenBlatt.finde(dokument()).orElse(null);
	}

	@Override
	protected void doRun() throws GenerateException {
		Optional<XSpreadsheet> mannschaften = TrainingMannschaftenBlatt.finde(dokument());
		if (mannschaften.isEmpty()) {
			return;
		}
		TrainingMannschaftenPlan.Ergebnis plan = TrainingMannschaftenBlatt
				.abgleichenSoweitMoeglich(blatt(mannschaften.get()));
		if (plan.dublette().isPresent()) {
			getLogger().info("Mannschaften nicht abgeglichen, doppelter Name: {}", plan.dublette().get().name());
			return;
		}
		Optional<XSpreadsheet> stammspieler = TrainingStammspielerBlatt.finde(dokument());
		if (stammspieler.isPresent()) {
			zieheUmbenennungNach(plan.mannschaften(), stammspieler.get());
		}
	}
}
