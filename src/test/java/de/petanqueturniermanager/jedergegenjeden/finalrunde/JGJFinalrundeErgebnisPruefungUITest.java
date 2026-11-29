/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.jedergegenjeden.finalrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisEntfernen;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.jedergegenjeden.konfiguration.JGJKonfigurationSheet;
import de.petanqueturniermanager.jedergegenjeden.rangliste.JGJGesamtranglisteSheet;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJSpielPlanSheet;
import de.petanqueturniermanager.jedergegenjeden.spielplan.JGJTurnierTestDaten;

/**
 * Die Finalrunde prüft den Spielplan auf fehlende Ergebnisse.
 */
public class JGJFinalrundeErgebnisPruefungUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 8;
	private static final int GRUPPEN_GROESSE = 4;

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void spielplanUnvollstaendig_finalrundeErstNachVollstaendigenErgebnissen() throws GenerateException {
		new ZweiGruppenOhneFinalrunde().generate();
		new JGJGesamtranglisteSheet(wkingSpreadsheet).upDateSheet();
		new JGJKonfigurationSheet(wkingSpreadsheet).setGruppenGroesse(GRUPPEN_GROESSE);
		var entfernt = ErgebnisEntfernen.ausErsterPaarung(wkingSpreadsheet,
				SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_JGJ_SPIELPLAN).orElse(null),
				JGJSpielPlanSheet.ERGEBNIS_LAYOUT);

		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new JGJFinalrundeSheet(wkingSpreadsheet).run();
		assertThat(finaleAVorhanden()).as("ohne Bestätigung keine Finalrunde").isFalse();

		entfernt.wiederherstellen();
		new JGJFinalrundeSheet(wkingSpreadsheet).run();
		assertThat(finaleAVorhanden()).as("vollständige Ergebnisse brauchen keine Rückfrage").isTrue();
	}

	private boolean finaleAVorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselJgjFinalrunde("A")).isPresent();
	}

	/** Zwei Vierergruppen mit Ergebnissen, aber ohne die Finalrunde der Beispiel-Testdaten. */
	private final class ZweiGruppenOhneFinalrunde extends JGJTurnierTestDaten {

		ZweiGruppenOhneFinalrunde() {
			super(wkingSpreadsheet);
		}

		@Override
		protected Formation getFormation() {
			return Formation.TRIPLETTE;
		}

		@Override
		protected int getAnzTeams() {
			return ANZ_TEAMS;
		}

		@Override
		protected int getGruppengroesse() {
			return GRUPPEN_GROESSE;
		}
	}
}
