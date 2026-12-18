/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;

/**
 * Menü „Spielführer-Dateien einlesen“: übernimmt Anwesenheit und Formation aus den gewählten Dateien in das Blatt
 * „Teilnehmer“ (siehe {@link TrainingAbgleich}). Die Mannschaft wird über ihren Namen erkannt. Dateien ohne
 * erkennbare oder mit unbekannter Mannschaft und Dateien mit doppelten Namen werden übersprungen; Namen, die nicht
 * in der Mannschaft stehen, werden nicht übernommen. Beides nennt die Bilanz.
 */
public class TrainingSpielfuehrerDateienEinlesen extends AbstractTrainingSheetRunner {

	private final List<Path> dateien;
	/** Gründe für übersprungene Dateien und nicht übernommene Namen des letzten Laufs, wie in der Bilanz. */
	private final List<String> hinweise = new ArrayList<>();

	public TrainingSpielfuehrerDateienEinlesen(WorkingSpreadsheet workingSpreadsheet, List<Path> dateien) {
		super(workingSpreadsheet, "TrainingDateienEinlesen");
		this.dateien = List.copyOf(dateien);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return teilnehmerBlatt();
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument());
		List<String> mannschaften = TrainingAbgleich.mannschaften(teilnehmer);

		hinweise.clear();
		int eingelesen = 0;
		for (Path datei : dateien) {
			processBoxinfo("training.processbox.datei", datei.getFileName());
			Optional<TrainingSpielfuehrerDatei.Inhalt> inhalt = TrainingSpielfuehrerDatei.lese(getxContext(), datei);
			if (inhalt.isEmpty()) {
				hinweise.add(I18n.get("training.einlesen.uebersprungen.fehler", datei.getFileName()));
				continue;
			}
			Optional<String> mannschaft = finde(mannschaften, inhalt.get().mannschaft());
			Optional<String> grund = pruefe(datei, inhalt.get(), mannschaft);
			if (grund.isPresent()) {
				hinweise.add(grund.get());
				continue;
			}
			TrainingAbgleich.Ergebnis ergebnis = TrainingAbgleich.uebernehme(teilnehmer, mannschaft.orElseThrow(),
					inhalt.get().zeilen());
			teilnehmer = ergebnis.teilnehmer();
			if (!ergebnis.unbekannte().isEmpty()) {
				hinweise.add(I18n.get("training.einlesen.unbekannte.namen", datei.getFileName(),
						String.join(", ", ergebnis.unbekannte())));
			}
			eingelesen++;
		}
		if (eingelesen > 0) {
			TrainingTeilnehmerBlatt.schreibeDaten(this, teilnehmer);
		}
		zeigeBilanz(eingelesen, teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend).count());
	}

	/** Hinweise des letzten Laufs, wie sie die Bilanz zeigt. */
	List<String> hinweise() {
		return List.copyOf(hinweise);
	}

	private static Optional<String> finde(List<String> mannschaften, String gesucht) {
		String schluessel = TrainingTeilnehmerZeile.namensSchluessel(gesucht);
		return mannschaften.stream().filter(m -> TrainingTeilnehmerZeile.namensSchluessel(m).equals(schluessel))
				.findFirst();
	}

	private static Optional<String> pruefe(Path datei, TrainingSpielfuehrerDatei.Inhalt inhalt,
			Optional<String> mannschaft) {
		Object dateiname = datei.getFileName();
		if (inhalt.mannschaft().isEmpty()) {
			return Optional.of(I18n.get("training.einlesen.uebersprungen.keine.mannschaft", dateiname));
		}
		if (mannschaft.isEmpty()) {
			return Optional.of(I18n.get("training.einlesen.uebersprungen.unbekannt", dateiname, inhalt.mannschaft()));
		}
		return ersterDoppelterName(inhalt.zeilen())
				.map(name -> I18n.get("training.einlesen.uebersprungen.doppelt", dateiname, name));
	}

	private static Optional<String> ersterDoppelterName(List<TrainingDateiZeile> zeilen) {
		Set<String> gesehen = new HashSet<>();
		for (TrainingDateiZeile zeile : zeilen) {
			if (!gesehen.add(TrainingTeilnehmerZeile.namensSchluessel(zeile.name()))) {
				return Optional.of(zeile.name());
			}
		}
		return Optional.empty();
	}

	private void zeigeBilanz(int eingelesen, long anwesend) {
		StringBuilder text = new StringBuilder(I18n.get("training.einlesen.bilanz", eingelesen, anwesend));
		hinweise.forEach(hinweis -> text.append('\n').append(hinweis));
		MessageBox.from(getxContext(), hinweise.isEmpty() ? MessageBoxTypeEnum.INFO_OK : MessageBoxTypeEnum.WARN_OK)
				.caption(I18n.get("training.einlesen.titel")).message(text.toString()).show();
	}
}
