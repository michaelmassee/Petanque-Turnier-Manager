/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.sun.star.ui.dialogs.ExecutableDialogResults;
import com.sun.star.ui.dialogs.FilePicker;
import com.sun.star.ui.dialogs.FolderPicker;
import com.sun.star.ui.dialogs.TemplateDescription;
import com.sun.star.ui.dialogs.XFilePicker3;
import com.sun.star.ui.dialogs.XFolderPicker2;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Startet die Befehle des Menüs „PTM-Training“. Datei- und Ordnerauswahl laufen hier, also auf dem
 * LO-Main-Thread des Dispatch, bevor der jeweilige SheetRunner startet.
 */
public final class TrainingBefehle {

	private static final String FILTER_TABELLEN = "*.ods;*.xlsx";

	private TrainingBefehle() {
	}

	public static void stammspielerAnlegen(WorkingSpreadsheet ws) throws GenerateException {
		new TrainingStammspielerAnlegen(ws).testKeinAnderesTurnierVorhanden().start();
	}

	/** Trägt die im Spieler-DB-Dialog vorgemerkten Spieler in die Stammspieler ein. */
	public static void spielerDbUebernehmen(WorkingSpreadsheet ws, List<TrainingDbEintrag> eintraege)
			throws GenerateException {
		new TrainingSpielerDbUebernahme(ws, eintraege).testTurnierSystem(TurnierSystem.TRAINING).backUpDocument()
				.start();
	}

	public static void auslosen(WorkingSpreadsheet ws) throws GenerateException {
		new TrainingAuslosen(ws).testTurnierSystem(TurnierSystem.TRAINING).backUpDocument().start();
	}

	public static void spielfuehrerDateienErstellen(WorkingSpreadsheet ws) throws GenerateException {
		Optional<Path> ordner = waehleOrdner(ws.getxContext());
		if (ordner.isPresent()) {
			new TrainingSpielfuehrerDateienErstellen(ws, ordner.get()).testTurnierSystem(TurnierSystem.TRAINING)
					.start();
		}
	}

	public static void spielfuehrerDateienEinlesen(WorkingSpreadsheet ws) throws GenerateException {
		List<Path> dateien = waehleDateien(ws.getxContext());
		if (!dateien.isEmpty()) {
			new TrainingSpielfuehrerDateienEinlesen(ws, dateien).testTurnierSystem(TurnierSystem.TRAINING)
					.backUpDocument().start();
		}
	}

	private static Optional<Path> waehleOrdner(XComponentContext xContext) {
		XFolderPicker2 auswahl = FolderPicker.create(xContext);
		auswahl.setTitle(I18n.get("training.dateien.ordner.titel"));
		if (auswahl.execute() != ExecutableDialogResults.OK) {
			return Optional.empty();
		}
		return Optional.of(Path.of(URI.create(auswahl.getDirectory())));
	}

	private static List<Path> waehleDateien(XComponentContext xContext) {
		XFilePicker3 auswahl = FilePicker.createWithMode(xContext, TemplateDescription.FILEOPEN_SIMPLE);
		auswahl.setTitle(I18n.get("training.dateien.waehlen.titel"));
		auswahl.setMultiSelectionMode(true);
		auswahl.appendFilter(I18n.get("training.dateien.filter"), FILTER_TABELLEN);
		if (auswahl.execute() != ExecutableDialogResults.OK) {
			return List.of();
		}
		return Arrays.stream(auswahl.getSelectedFiles()).map(url -> Path.of(URI.create(url))).toList();
	}
}
