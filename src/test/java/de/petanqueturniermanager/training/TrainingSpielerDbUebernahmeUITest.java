/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.position.Position;

/**
 * Übernahme aus der Spieler-DB in die Stammspieler: Der Runner legt fehlende Blätter an, ganze Mannschaften im
 * Blatt „Mannschaften“ (mit Nr und UUID), einzelne Spieler ohne bekannte Mannschaft als Gast. Erneutes Übernehmen
 * ändert nichts.
 */
class TrainingSpielerDbUebernahmeUITest extends BaseCalcUITest {

	private static final String GAST = TrainingStammspieler.gastBezeichnung();
	private static final int ERSTE_MANNSCHAFT_ZEILE = TrainingMannschaftenBlatt.GAST_ZEILE + 1;

	private static final List<TrainingDbEintrag> EINTRAEGE = List.of(
			new TrainingDbEintrag("Volker Test", "Überherrn 1", true),
			new TrainingDbEintrag("Petra Klein", "Überherrn 1", true),
			new TrainingDbEintrag("Gerd Gast", "", false),
			new TrainingDbEintrag("Sara Saarlouis", "Saarlouis 1", false));

	@Test
	void leeresDokument_bekommtBlaetterMannschaftUndSpieler() throws Exception {
		uebernimm(EINTRAEGE);

		assertThat(new DocumentPropertiesHelper(wkingSpreadsheet).getTurnierSystemAusDocument())
				.isEqualTo(TurnierSystem.TRAINING);
		assertThat(mannschaftsname(ERSTE_MANNSCHAFT_ZEILE)).isEqualTo("Überherrn 1");
		assertThat(sheetHlp.getIntFromCell(mannschaftenBlatt(),
				Position.from(TrainingMannschaftenBlatt.SPALTE_NR, ERSTE_MANNSCHAFT_ZEILE)))
				.as("Nr vergeben").isEqualTo(1);
		assertThat(mannschaftsname(ERSTE_MANNSCHAFT_ZEILE + 1)).as("keine Mannschaft für Einzelne").isEmpty();
		assertThat(stammspieler()).containsExactly(
				new TrainingStammspieler("Überherrn 1", "Volker Test", false, ""),
				new TrainingStammspieler("Überherrn 1", "Petra Klein", false, ""),
				new TrainingStammspieler(GAST, "Gerd Gast", false, ""),
				new TrainingStammspieler(GAST, "Sara Saarlouis", false, ""));
	}

	@Test
	void erneuteUebernahme_aendertNichts_undBehaeltAnwesenheit() throws Exception {
		uebernimm(EINTRAEGE);
		List<TrainingStammspieler> markiert = stammspieler().stream()
				.map(s -> s.mitAnwesenheit(true, s.formation())).toList();
		TrainingStammspielerBlatt.schreibeDaten(new TrainingStammspielerAnlegen(wkingSpreadsheet), markiert);

		uebernimm(EINTRAEGE);

		assertThat(stammspieler()).isEqualTo(markiert);
		assertThat(mannschaftsname(ERSTE_MANNSCHAFT_ZEILE + 1)).isEmpty();
	}

	@Test
	void gastWirdStammspieler_sobaldSeineMannschaftUebernommenIst() throws Exception {
		uebernimm(EINTRAEGE);

		uebernimm(List.of(new TrainingDbEintrag("Sara Saarlouis", "Saarlouis 1", true)));

		assertThat(mannschaftsname(ERSTE_MANNSCHAFT_ZEILE + 1)).isEqualTo("Saarlouis 1");
		assertThat(stammspieler()).contains(new TrainingStammspieler("Saarlouis 1", "Sara Saarlouis", false, ""))
				.hasSize(EINTRAEGE.size());
	}

	private void uebernimm(List<TrainingDbEintrag> eintraege) throws Exception {
		new TrainingSpielerDbUebernahme(wkingSpreadsheet, eintraege).doRun();
	}

	private List<TrainingStammspieler> stammspieler() {
		return TrainingStammspielerBlatt.lese(TrainingStammspielerBlatt.finde(doc).orElseThrow(), doc);
	}

	private String mannschaftsname(int zeile) throws Exception {
		return sheetHlp.getTextFromCell(mannschaftenBlatt(),
				Position.from(TrainingMannschaftenBlatt.SPALTE_NAME, zeile));
	}

	private XSpreadsheet mannschaftenBlatt() {
		return TrainingMannschaftenBlatt.finde(doc).orElseThrow();
	}
}
