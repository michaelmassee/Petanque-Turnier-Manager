/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_NeuerSpieltag;
import de.petanqueturniermanager.supermelee.meldeliste.TestSuperMeleeMeldeListeErstellen;

/**
 * Supermêlée: Fehlende Ergebnisse sperren die nächste Spielrunde und den neuen Spieltag – auch übersprungene
 * Dialoge (im Test „Ja“) ändern daran nichts.
 */
public class SupermeleeNaechsteRundeErgebnisPruefungUITest extends BaseCalcUITest {

	@BeforeEach
	public void meldelisteMitErsterRunde() throws GenerateException {
		new TestSuperMeleeMeldeListeErstellen(wkingSpreadsheet, doc).initMitAlleDieSpielen(24);
		new SpielrundeSheet_Naechste(wkingSpreadsheet).run();
	}

	@Test
	public void naechsteSpielrunde_fehlendeErgebnisseSperren() {
		new SpielrundeSheet_Naechste(wkingSpreadsheet).run();
		assertThat(runde2Vorhanden()).as("fehlende Ergebnisse sperren: keine zweite Runde").isFalse();
	}

	@Test
	public void neuerSpieltag_fehlendeErgebnisseSperren() throws GenerateException {
		new MeldeListeSheet_NeuerSpieltag(wkingSpreadsheet).run();
		assertThat(anzahlSpieltage()).as("fehlende Ergebnisse sperren: kein neuer Spieltag").isEqualTo(1);
	}

	private boolean runde2Vorhanden() {
		return SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.schluesselSupermeleeSpielrunde(1, 2))
				.isPresent();
	}

	private int anzahlSpieltage() throws GenerateException {
		return new MeldeListeSheet_NeuerSpieltag(wkingSpreadsheet).countAnzSpieltageInMeldeliste();
	}
}
