/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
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
 * Menü „Spielführer-Dateien erstellen“: schreibt für jede Mannschaft des Blatts „Teilnehmer“ eine vorbefüllte
 * Datei mit ihren Spielern in den gewählten Ordner. Gäste bekommen keine Datei. Vorhandene Dateien werden erst nach
 * einer gemeinsamen Rückfrage überschrieben; bei „Nein“ wird nichts geschrieben. Jede Mannschaft bekommt eine eigene
 * Datei, auch wenn ihre Namen denselben Dateinamen ergäben.
 */
public class TrainingSpielfuehrerDateienErstellen extends AbstractTrainingSheetRunner {

	/** Entscheidet, ob vorhandene Dateien überschrieben werden dürfen. */
	@FunctionalInterface
	interface UeberschreibenFrage {
		/**
		 * @param vorhandene Anzahl der Dateien, die es im Ordner schon gibt (mindestens 1)
		 * @return {@code true}, wenn alle geschrieben werden dürfen
		 */
		boolean erlaubt(long vorhandene);
	}

	private final Path ordner;
	private final UeberschreibenFrage ueberschreibenFrage;

	public TrainingSpielfuehrerDateienErstellen(WorkingSpreadsheet workingSpreadsheet, Path ordner) {
		super(workingSpreadsheet, "TrainingDateienErstellen");
		this.ordner = ordner;
		this.ueberschreibenFrage = this::frageNachUeberschreiben;
	}

	/** Mit eigener Antwort auf die Rückfrage, etwa im Test (dort beantwortet die MessageBox jede Frage mit „Ja“). */
	TrainingSpielfuehrerDateienErstellen(WorkingSpreadsheet workingSpreadsheet, Path ordner,
			UeberschreibenFrage ueberschreibenFrage) {
		super(workingSpreadsheet, "TrainingDateienErstellen");
		this.ordner = ordner;
		this.ueberschreibenFrage = ueberschreibenFrage;
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return teilnehmerBlatt();
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument());
		List<String> mannschaften = TrainingMannschaften.imBlatt(teilnehmer);
		if (mannschaften.isEmpty()) {
			throw new GenerateException(
					I18n.get("training.fehler.keine.mannschaften", SheetNamen.trainingTeilnehmer()), true);
		}

		Map<String, Path> dateien = new LinkedHashMap<>();
		TrainingSpielfuehrerDatei.dateinamen(mannschaften)
				.forEach((mannschaft, dateiname) -> dateien.put(mannschaft, ordner.resolve(dateiname)));
		if (!ueberschreibenErlaubt(dateien.values().stream().filter(Files::exists).count())) {
			processBoxinfo("msg.text.verarbeitung.abgebrochen");
			return;
		}
		TrainingSpielfuehrerDatei.GegnerAuswahl gegnerAuswahl = new TrainingSpielfuehrerDatei.GegnerAuswahl(
				TrainingMannschaften.auswahl(vereinsmannschaften(), teilnehmer),
				TrainingTeilnehmerBlatt.formationsNummern(teilnehmer.size()));
		for (Map.Entry<String, Path> datei : dateien.entrySet()) {
			processBoxinfo("training.processbox.datei", datei.getValue().getFileName());
			List<TrainingTeilnehmerZeile> spieler = teilnehmer.stream().filter(t -> t.gehoertZu(datei.getKey()))
					.toList();
			TrainingSpielfuehrerDatei.schreibe(getxContext(), datei.getValue(), datei.getKey(), spieler,
					gegnerAuswahl);
		}
		MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK)
				.caption(I18n.get("training.dateien.erstellt.titel"))
				.message(I18n.get("training.dateien.erstellt", dateien.size(), ordner)).show();
	}

	private boolean ueberschreibenErlaubt(long vorhandene) {
		return vorhandene == 0 || ueberschreibenFrage.erlaubt(vorhandene);
	}

	private boolean frageNachUeberschreiben(long vorhandene) {
		return MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
				.caption(I18n.get("training.dateien.ueberschreiben.titel"))
				.message(I18n.get("training.dateien.ueberschreiben", vorhandene)).show() == MessageBoxResult.YES;
	}
}
