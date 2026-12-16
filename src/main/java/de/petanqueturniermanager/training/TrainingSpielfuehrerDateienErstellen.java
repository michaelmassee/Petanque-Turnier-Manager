/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;

/**
 * Menü „Spielführer-Dateien erstellen“: schreibt für jede Mannschaft des Blatts „Mannschaften“ eine
 * vorbefüllte Datei in den gewählten Ordner, auch für Mannschaften ohne Spieler. Gäste bekommen keine Datei.
 * Vorhandene Dateien werden erst nach einer gemeinsamen Rückfrage überschrieben; bei „Nein“ wird nichts geschrieben.
 */
public class TrainingSpielfuehrerDateienErstellen extends AbstractTrainingSheetRunner {

	private final Path ordner;

	public TrainingSpielfuehrerDateienErstellen(WorkingSpreadsheet workingSpreadsheet, Path ordner) {
		super(workingSpreadsheet, "TrainingDateienErstellen");
		this.ordner = ordner;
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return stammspielerBlatt();
	}

	@Override
	protected void doRun() throws GenerateException {
		Stand stand = abgleichen();
		TrainingStammspielerBlatt.pruefeDoppelteNamen(stammspielerBlatt(), dokument());
		TrainingMannschaften mannschaften = new TrainingMannschaften(stand.mannschaften(), stand.stammspieler());
		if (mannschaften.istLeer()) {
			throw new GenerateException(
					I18n.get("training.fehler.keine.mannschaften", SheetNamen.trainingMannschaften()), true);
		}

		Map<TrainingMannschaft, Path> dateien = new LinkedHashMap<>();
		mannschaften.mannschaften()
				.forEach(m -> dateien.put(m, ordner.resolve(TrainingSpielfuehrerDatei.dateiname(m.name()))));
		if (!ueberschreibenErlaubt(dateien.values().stream().filter(Files::exists).count())) {
			processBoxinfo("msg.text.verarbeitung.abgebrochen");
			return;
		}
		for (Map.Entry<TrainingMannschaft, Path> datei : dateien.entrySet()) {
			processBoxinfo("training.processbox.datei", datei.getValue().getFileName());
			TrainingSpielfuehrerDatei.schreibe(getxContext(), datei.getValue(), datei.getKey(),
					mannschaften.spielerVon(datei.getKey()));
		}
		MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK)
				.caption(I18n.get("training.dateien.erstellt.titel"))
				.message(I18n.get("training.dateien.erstellt", dateien.size(), ordner)).show();
	}

	private boolean ueberschreibenErlaubt(long vorhandene) {
		if (vorhandene == 0) {
			return true;
		}
		return MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
				.caption(I18n.get("training.dateien.ueberschreiben.titel"))
				.message(I18n.get("training.dateien.ueberschreiben", vorhandene)).show() == MessageBoxResult.YES;
	}
}
