/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;

/**
 * Trägt die im Spieler-DB-Dialog vorgemerkten Spieler in die Stammspieler ein (Regeln: {@link TrainingDbUebernahmePlan})
 * und zeigt die Bilanz. Fehlen die Blätter „Mannschaften“ oder „Stammspieler“, werden sie zuerst angelegt.
 */
public class TrainingSpielerDbUebernahme extends AbstractTrainingSheetRunner {

	private final List<TrainingDbEintrag> eintraege;

	public TrainingSpielerDbUebernahme(WorkingSpreadsheet workingSpreadsheet, List<TrainingDbEintrag> eintraege) {
		super(workingSpreadsheet, "TrainingSpielerDb");
		this.eintraege = List.copyOf(eintraege);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return stammspielerBlatt();
	}

	@Override
	protected void doRun() throws GenerateException {
		processBoxinfo("training.processbox.spielerdb", eintraege.size());
		legeBlaetterAn();
		Stand stand = abgleichen();
		TrainingStammspielerBlatt.pruefeDoppelteNamen(stammspielerBlatt(), dokument());
		TrainingDbUebernahmePlan.Ergebnis plan = TrainingDbUebernahmePlan.berechne(
				stand.mannschaften().stream().map(TrainingMannschaft::name).toList(), stand.stammspieler(), eintraege);

		List<TrainingMannschaft> mannschaften = stand.mannschaften();
		if (!plan.neueMannschaften().isEmpty()) {
			mannschaften = TrainingMannschaftenBlatt.haengeAn(
					blatt(TrainingMannschaftenBlatt.findeOderFehler(dokument())), plan.neueMannschaften());
		}
		TrainingStammspielerBlatt.schreibeDaten(this, plan.stammspieler());
		zieheUmbenennungNach(mannschaften, stammspielerBlatt());
		zeigeBilanz(plan);
	}

	private void zeigeBilanz(TrainingDbUebernahmePlan.Ergebnis plan) {
		MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK).caption(I18n.get("training.spielerdb.titel"))
				.message(I18n.get("training.spielerdb.bilanz", plan.neueMannschaften().size(), plan.neueSpieler(),
						plan.davonGaeste(), plan.wechsel()))
				.show();
	}
}
