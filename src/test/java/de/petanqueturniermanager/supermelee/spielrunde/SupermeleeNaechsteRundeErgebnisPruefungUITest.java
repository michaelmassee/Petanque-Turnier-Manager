/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_NeuerSpieltag;
import de.petanqueturniermanager.supermelee.meldeliste.TestSuperMeleeMeldeListeErstellen;

/**
 * Supermêlée: Nächste Spielrunde und neuer Spieltag fragen bei fehlenden Ergebnissen nach.
 */
public class SupermeleeNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@BeforeEach
	public void meldelisteMitErsterRunde() throws GenerateException {
		new TestSuperMeleeMeldeListeErstellen(wkingSpreadsheet, doc).initMitAlleDieSpielen(24);
		new SpielrundeSheet_Naechste(wkingSpreadsheet).run();
	}

	@AfterEach
	public void pruefungZuruecksetzen() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
	}

	@Test
	public void naechsteSpielrunde_neinBrichtAb_jaErstelltRunde() {
		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new SpielrundeSheet_Naechste(wkingSpreadsheet).run();
		assertThat(runde2Vorhanden()).as("ohne Bestätigung keine zweite Runde").isFalse();

		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
		new SpielrundeSheet_Naechste(wkingSpreadsheet).run();
		assertThat(runde2Vorhanden()).as("nach Bestätigung entsteht die zweite Runde").isTrue();
	}

	@Test
	public void neuerSpieltag_neinBrichtAb_jaLegtSpieltagAn() throws GenerateException {
		RundenErgebnisPruefung.setAbbrechenFuerTest(true);
		new MeldeListeSheet_NeuerSpieltag(wkingSpreadsheet).run();
		assertThat(anzahlSpieltage()).as("ohne Bestätigung kein neuer Spieltag").isEqualTo(1);

		RundenErgebnisPruefung.setAbbrechenFuerTest(false);
		new MeldeListeSheet_NeuerSpieltag(wkingSpreadsheet).run();
		assertThat(anzahlSpieltage()).as("nach Bestätigung entsteht Spieltag 2").isEqualTo(2);
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselSupermeleeSpielrunde(1, 2))
				.isPresent();
	}

	private int anzahlSpieltage() throws GenerateException {
		return new MeldeListeSheet_NeuerSpieltag(wkingSpreadsheet).countAnzSpieltageInMeldeliste();
	}
}
