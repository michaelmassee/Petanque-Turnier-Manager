/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;

/**
 * Menü „Spielführer-Dateien einlesen“: übernimmt Anwesenheit und Formation aus den gewählten Dateien
 * in das Blatt „Stammspieler“ (siehe {@link TrainingAbgleich}). Die Mannschaft wird zuerst über die UUID
 * erkannt, sonst über den Namen. Dateien ohne erkennbare oder mit unbekannter Mannschaft und Dateien mit
 * doppelten Namen werden übersprungen und in der Bilanz genannt.
 */
public class TrainingSpielfuehrerDateienEinlesen extends AbstractTrainingSheetRunner {

	private final List<Path> dateien;

	public TrainingSpielfuehrerDateienEinlesen(WorkingSpreadsheet workingSpreadsheet, List<Path> dateien) {
		super(workingSpreadsheet, "TrainingDateienEinlesen");
		this.dateien = List.copyOf(dateien);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return stammspielerBlatt();
	}

	@Override
	protected void doRun() throws GenerateException {
		Stand stand = abgleichen();
		List<TrainingStammspieler> stammspieler = stand.stammspieler();
		TrainingStammspielerBlatt.pruefeDoppelteNamen(stammspielerBlatt(), dokument());
		TrainingMannschaften mannschaften = new TrainingMannschaften(stand.mannschaften(), stammspieler);

		List<String> uebersprungen = new ArrayList<>();
		int eingelesen = 0;
		int neueSpieler = 0;
		for (Path datei : dateien) {
			processBoxinfo("training.processbox.datei", datei.getFileName());
			Optional<TrainingSpielfuehrerDatei.Inhalt> inhalt = TrainingSpielfuehrerDatei.lese(getxContext(), datei);
			Optional<String> grund = inhalt.isEmpty() ? Optional.of(I18n.get("training.einlesen.uebersprungen.fehler",
					datei.getFileName())) : pruefe(datei, inhalt.get(), mannschaften);
			if (grund.isPresent()) {
				uebersprungen.add(grund.get());
				continue;
			}
			TrainingMannschaft mannschaft = mannschaften.finde(inhalt.get().uuid(), inhalt.get().mannschaft())
					.orElseThrow();
			TrainingAbgleich.Ergebnis ergebnis = TrainingAbgleich.uebernehme(stammspieler, mannschaft.name(),
					inhalt.get().zeilen());
			stammspieler = ergebnis.stammspieler();
			neueSpieler += ergebnis.neueSpieler();
			eingelesen++;
		}
		if (eingelesen > 0) {
			TrainingStammspielerBlatt.schreibeDaten(this, stammspieler);
		}
		zeigeBilanz(eingelesen, stammspieler.stream().filter(TrainingStammspieler::anwesend).count(), neueSpieler,
				uebersprungen);
	}

	private static Optional<String> pruefe(Path datei, TrainingSpielfuehrerDatei.Inhalt inhalt,
			TrainingMannschaften mannschaften) {
		Object dateiname = datei.getFileName();
		if (inhalt.mannschaft().isEmpty() && inhalt.uuid().isEmpty()) {
			return Optional.of(I18n.get("training.einlesen.uebersprungen.keine.mannschaft", dateiname));
		}
		if (mannschaften.finde(inhalt.uuid(), inhalt.mannschaft()).isEmpty()) {
			return Optional.of(I18n.get("training.einlesen.uebersprungen.unbekannt", dateiname, inhalt.mannschaft()));
		}
		return TrainingNamenspruefung.ersterDoppelterName(inhalt.zeilen().stream().map(TrainingDateiZeile::name).toList())
				.map(name -> I18n.get("training.einlesen.uebersprungen.doppelt", dateiname, name));
	}

	private void zeigeBilanz(int eingelesen, long anwesend, int neueSpieler, List<String> uebersprungen) {
		StringBuilder text = new StringBuilder(I18n.get("training.einlesen.bilanz", eingelesen, anwesend, neueSpieler));
		uebersprungen.forEach(grund -> text.append('\n').append(grund));
		MessageBox.from(getxContext(), uebersprungen.isEmpty() ? MessageBoxTypeEnum.INFO_OK : MessageBoxTypeEnum.WARN_OK)
				.caption(I18n.get("training.einlesen.titel")).message(text.toString()).show();
	}
}
