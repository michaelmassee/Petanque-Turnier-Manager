/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Gemeinsame Basis der Training-Befehle. Training hat eine Konfiguration ({@link TrainingKonfigurationSheet}), aber
 * bewusst keinen Turniermodus; das Blatt, auf dem ein Befehl arbeitet, liefert {@link #getXSpreadSheet()}.
 *
 * <p>Das Blatt „Teilnehmer“ ist ohne Passwort geschützt. Jeder Befehl hebt den Schutz vor {@link #fuehreAus()}
 * auf und setzt ihn danach wieder, auch nach einem Fehler.
 */
abstract class AbstractTrainingSheetRunner extends SheetRunner implements ISheet {

	private final TrainingKonfigurationSheet konfiguration;

	protected AbstractTrainingSheetRunner(WorkingSpreadsheet workingSpreadsheet, String logPrefix) {
		super(workingSpreadsheet, TurnierSystem.TRAINING, logPrefix);
		konfiguration = new TrainingKonfigurationSheet(workingSpreadsheet);
	}

	/** Die eigentliche Arbeit des Befehls; das Blatt „Teilnehmer“ ist dabei nicht geschützt. */
	protected abstract void fuehreAus() throws GenerateException;

	@Override
	protected final void doRun() throws GenerateException {
		Optional<XSpreadsheet> vorher = TrainingTeilnehmerBlatt.finde(dokument());
		if (vorher.isPresent()) {
			TrainingBlattschutz.entsperre(vorher.get());
		}
		try {
			fuehreAus();
		} finally {
			// erneut suchen: der Befehl kann das Blatt angelegt haben
			TrainingTeilnehmerBlatt.finde(dokument()).ifPresent(TrainingBlattschutz::schuetze);
		}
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
		return TrainingMannschaften.ausProperty(new DocumentPropertiesHelper(getWorkingSpreadsheet())
				.getStringProperty(TrainingTagVorbereiten.PROPERTY_VEREINSMANNSCHAFTEN, ""));
	}

	/** Das Blatt im Namen dieses Befehls, für Helfer, die ein {@link ISheet} erwarten. */
	protected ISheet blatt(XSpreadsheet sheet) {
		return new TrainingBlatt(this, sheet);
	}
}
