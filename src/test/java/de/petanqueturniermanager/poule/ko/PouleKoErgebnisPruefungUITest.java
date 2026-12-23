/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.poule.ko;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.poule.PouleTurnierTestDaten;
import de.petanqueturniermanager.poule.vorrunde.AbstractPouleVorrundeSheet;

/**
 * Die KO-Runde prüft die Vorrunde auf fehlende Ergebnisse und beschriftet A- und B-Turnier mit ihrer Gruppe.
 */
public class PouleKoErgebnisPruefungUITest extends BaseCalcUITest {

	@Test
	public void vorrundeUnvollstaendig_koErstNachVollstaendigenErgebnissen() throws GenerateException {
		new PouleTurnierTestDaten(wkingSpreadsheet).generate();
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet,
				SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_POULE_VORRUNDE).orElse(null),
				AbstractPouleVorrundeSheet.ERGEBNIS_LAYOUT);

		new PouleKoSheet(wkingSpreadsheet).doRun();
		assertThat(koAVorhanden()).as("fehlendes Ergebnis sperrt: keine KO-Runde").isFalse();

		entfernt.wiederherstellen();
		new PouleKoSheet(wkingSpreadsheet).doRun();
		assertThat(koAVorhanden()).as("mit vollständigen Ergebnissen geht es weiter").isTrue();
	}

	@Test
	public void koBlaetterTragenGruppenUeberschrift() throws GenerateException {
		new PouleTurnierTestDaten(wkingSpreadsheet).generate();
		new PouleKoSheet(wkingSpreadsheet).doRun();

		assertThat(gruppenBanner("A")).isEqualTo(I18n.get("ko.turnierbaum.gruppe.header", "A"));
		assertThat(gruppenBanner("B")).isEqualTo(I18n.get("ko.turnierbaum.gruppe.header", "B"));
	}

	private boolean koAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselPouleKo("A")).isPresent();
	}

	private String gruppenBanner(String buchstabe) {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselPouleKo(buchstabe))
				.map(blatt -> sheetHlp.getTextFromCell(blatt, Position.from(0, 0))).orElse(null);
	}
}
