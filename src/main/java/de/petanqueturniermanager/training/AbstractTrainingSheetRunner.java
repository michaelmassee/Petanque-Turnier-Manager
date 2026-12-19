/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Gemeinsame Basis der Training-Befehle. Training hat eine Konfiguration ({@link TrainingKonfigurationSheet}), aber
 * bewusst keinen Turniermodus; das Blatt, auf dem ein Befehl arbeitet, liefert {@link #getXSpreadSheet()}.
 *
 * <p>Blattschutz wie bei den Turnieren nur im Turniermodus ({@link TrainingBlattschutzKonfiguration}).
 */
abstract class AbstractTrainingSheetRunner extends SheetRunner implements ISheet {

	private final TrainingKonfigurationSheet konfiguration;

	protected AbstractTrainingSheetRunner(WorkingSpreadsheet workingSpreadsheet, String logPrefix) {
		super(workingSpreadsheet, TurnierSystem.TRAINING, logPrefix);
		konfiguration = new TrainingKonfigurationSheet(workingSpreadsheet);
	}

	/** Die eigentliche Arbeit des Befehls; die Training-Blätter sind dabei nicht geschützt. */
	protected abstract void fuehreAus() throws GenerateException;

	/**
	 * Im Turniermodus hat der {@link SheetRunner} den Blattschutz-Scope geöffnet; die Training-Blätter werden vorab
	 * entsperrt, weil Datengültigkeit und Zellschutz keinen eigenen Entsperr-Auslöser haben. Ohne Turniermodus
	 * passiert dabei nichts. Am Ende des Laufs schützt der Scope wieder.
	 */
	@Override
	protected final void doRun() throws GenerateException {
		TrainingBlattschutzKonfiguration.blaetter(dokument())
				.forEach(BlattschutzManager.get()::ensureUnprotectedInScope);
		fuehreAus();
	}

	@Override
	protected TrainingKonfigurationSheet getKonfigurationSheet() {
		return konfiguration;
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	protected XSpreadsheetDocument dokument() {
		return getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
	}

	protected XSpreadsheet teilnehmerBlatt() throws GenerateException {
		return TrainingTeilnehmerBlatt.findeOderFehler(dokument());
	}

	/** Die beim Start gemerkten Vereinsmannschaften; leer bei einem Trainingstag ohne gemerkte Liste. */
	protected List<String> vereinsmannschaften() {
		return TrainingMannschaften.ausDokument(getWorkingSpreadsheet());
	}

	/** Das Blatt im Namen dieses Befehls, für Helfer, die ein {@link ISheet} erwarten. */
	protected ISheet blatt(XSpreadsheet sheet) {
		return new TrainingBlatt(this, sheet);
	}
}
