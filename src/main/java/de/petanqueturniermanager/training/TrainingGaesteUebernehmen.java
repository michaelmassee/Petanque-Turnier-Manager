/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;

/**
 * Trägt die im Spieler-DB-Dialog vorgemerkten Spieler als anwesend ins Blatt „Teilnehmer“ ein (Regeln:
 * {@link TrainingGastPlan}) und zeigt die Bilanz.
 */
public class TrainingGaesteUebernehmen extends AbstractTrainingSheetRunner {

	private final List<TrainingDbEintrag> eintraege;
	/** Ergebnis des letzten Laufs, Grundlage der Bilanz; {@code null} vor dem ersten Lauf. */
	private TrainingGastPlan.Ergebnis ergebnis;

	public TrainingGaesteUebernehmen(WorkingSpreadsheet workingSpreadsheet, List<TrainingDbEintrag> eintraege) {
		super(workingSpreadsheet, "TrainingGaeste");
		this.eintraege = List.copyOf(eintraege);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return teilnehmerBlatt();
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		processBoxinfo("training.processbox.spielerdb", eintraege.size());
		List<String> vereinsmannschaften = vereinsmannschaften();
		ergebnis = TrainingGastPlan.berechne(TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument()), eintraege,
				vereinsmannschaften);
		TrainingTeilnehmerBlatt.schreibeDaten(this, ergebnis.teilnehmer(), vereinsmannschaften);
		MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK).caption(I18n.get("training.spielerdb.titel"))
				.message(I18n.get("training.spielerdb.bilanz", ergebnis.neu(), ergebnis.davonGaeste(),
						ergebnis.jetztAnwesend()))
				.show();
	}

	/** Ergebnis des letzten Laufs, wie es die Bilanz zeigt. */
	Optional<TrainingGastPlan.Ergebnis> ergebnis() {
		return Optional.ofNullable(ergebnis);
	}
}
