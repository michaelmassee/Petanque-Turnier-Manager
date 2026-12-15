/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.rangliste;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXKonfigurationSheet;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXTurnierTestDaten;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/** Regression: Im Modus NR muss die Namensspalte ausgeblendet werden (Breite 0 ist in LO wirkungslos). */
class FormuleXRanglisteTeamAnzeigeUITest extends BaseCalcUITest {

	@Test
	void namensspalteFolgtDerRanglistenTeamAnzeige() throws GenerateException {
		new FormuleXTurnierTestDaten(wkingSpreadsheet).generate(1, false);
		var konfig = new FormuleXKonfigurationSheet(wkingSpreadsheet);

		konfig.setRanglisteTeamAnzeige(TeamAnzeige.NR);
		new FormuleXRanglisteSheet(wkingSpreadsheet).run();
		assertThat(istSpalteSichtbar(rangliste(), FormuleXRanglisteSheet.TEAM_NAME_SPALTE)).isFalse();

		konfig.setRanglisteTeamAnzeige(TeamAnzeige.SPIELERNAMEN);
		new FormuleXRanglisteSheet(wkingSpreadsheet).run();
		assertThat(istSpalteSichtbar(rangliste(), FormuleXRanglisteSheet.TEAM_NAME_SPALTE)).isTrue();
		assertThat(sheetHlp.getTextFromCell(rangliste(),
				Position.from(FormuleXRanglisteSheet.TEAM_NAME_SPALTE, FormuleXRanglisteSheet.HEADER_ZEILE)))
				.isEqualTo(I18n.get("column.header.spieler"));
	}

	/**
	 * Regression Issue #48: Das Update schrieb die Namen im neuen Modus, ließ aber die alte Überschrift stehen
	 * („Teamname“ über Spielernamen). Läuft unter Blattschutz, weil die Rangliste im Turniermodus gesperrt ist.
	 */
	@Test
	void updatePfadSchreibtKopfPassendZurTeamAnzeige() throws GenerateException {
		new FormuleXTurnierTestDaten(wkingSpreadsheet).generate(1, false);
		var konfig = new FormuleXKonfigurationSheet(wkingSpreadsheet);
		konfig.setRanglisteTeamAnzeige(TeamAnzeige.NAME);
		new FormuleXRanglisteSheet(wkingSpreadsheet).run();

		konfig.setRanglisteTeamAnzeige(TeamAnzeige.SPIELERNAMEN);
		mitKioskModus(TurnierSystem.FORMULEX, () -> new FormuleXRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(kopfDerNamensspalte()).isEqualTo(I18n.get("column.header.spieler"));
		assertThat(sheetHlp.getTextFromCell(rangliste(),
				Position.from(FormuleXRanglisteSheet.TEAM_NAME_SPALTE, FormuleXRanglisteSheet.ERSTE_DATEN_ZEILE)))
				.as("Update muss die Spielernamen schreiben").isNotBlank();

		konfig.setRanglisteTeamAnzeige(TeamAnzeige.NR);
		mitKioskModus(TurnierSystem.FORMULEX, () -> new FormuleXRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(istSpalteSichtbar(rangliste(), FormuleXRanglisteSheet.TEAM_NAME_SPALTE)).isFalse();

		konfig.setRanglisteTeamAnzeige(TeamAnzeige.NAME);
		mitKioskModus(TurnierSystem.FORMULEX, () -> new FormuleXRanglisteSheetUpdate(wkingSpreadsheet).doRun());
		assertThat(istSpalteSichtbar(rangliste(), FormuleXRanglisteSheet.TEAM_NAME_SPALTE)).isTrue();
		assertThat(kopfDerNamensspalte()).isEqualTo(I18n.get("column.header.teamname"));
	}

	private String kopfDerNamensspalte() {
		return sheetHlp.getTextFromCell(rangliste(),
				Position.from(FormuleXRanglisteSheet.TEAM_NAME_SPALTE, FormuleXRanglisteSheet.HEADER_ZEILE));
	}

	private XSpreadsheet rangliste() {
		return SheetMetadataHelper.findeSheetUndHeile(wkingSpreadsheet.getWorkingSpreadsheetDocument(),
				SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE, null);
	}
}
