/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.ko.konfiguration.KoKonfigurationSheet;
import de.petanqueturniermanager.ko.meldeliste.KoMeldeListeSheetTestDaten;

/**
 * Issue #40: Der K.-o.-Baum verteilt die Matches von Runde 1 über den Bahnvorrat und lässt gesperrte Bahnen aus.
 */
class KoTurnierbaumBahnvorratUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 8;
	private static final int MATCHES_RUNDE_1 = ANZ_TEAMS / 2;

	private KoTurnierbaumSheet turnierbaum;
	private XSpreadsheet sheet;

	@AfterEach
	void zufallZuruecksetzen() {
		RandomSource.reset();
	}

	@Test
	void durchnummeriertSpreiztUeberDenVorratOhneGesperrteBahnen() throws GenerateException {
		erstelleTurnierbaum(SpielrundeSpielbahn.N, 12, "1");

		// Ideale Positionen 1 / 4,67 / 8,33 / 12; Bahn 1 ist gesperrt → nächste freie Bahn 2
		assertThat(bahnenRunde1()).containsExactly(2, 5, 8, 12);
	}

	@Test
	void zufaelligNutztDieselbenBahnen() throws GenerateException {
		RandomSource.setSeed(42L);
		erstelleTurnierbaum(SpielrundeSpielbahn.R, 12, "1");

		assertThat(bahnenRunde1()).containsExactlyInAnyOrder(2, 5, 8, 12);
	}

	@Test
	void ohneVorratLueckenlosAbEins() throws GenerateException {
		erstelleTurnierbaum(SpielrundeSpielbahn.N, 0, "");

		assertThat(bahnenRunde1()).containsExactly(1, 2, 3, 4);
	}

	private void erstelleTurnierbaum(SpielrundeSpielbahn modus, int anzahlBahnen, String gesperrt)
			throws GenerateException {
		new KoMeldeListeSheetTestDaten(wkingSpreadsheet, ANZ_TEAMS).erstelleMeldelisteWithTestdaten();
		KoKonfigurationSheet konfig = new KoKonfigurationSheet(wkingSpreadsheet);
		konfig.setSpielbaumSpielbahn(modus);
		konfig.setAnzahlBahnen(anzahlBahnen);
		konfig.setGesperrteBahnen(gesperrt);
		turnierbaum = new KoTurnierbaumSheet(wkingSpreadsheet);
		turnierbaum.erstelleTurnierbaumOhneDialog();
		String praefix = SheetNamen.koTurnierbaumEinzel();
		String sheetName = Arrays.stream(doc.getSheets().getElementNames()).filter(n -> n.startsWith(praefix))
				.findFirst().orElseThrow();
		sheet = sheetHlp.findByName(sheetName);
	}

	private List<Integer> bahnenRunde1() {
		int spalte = turnierbaum.bahnSpalte(1);
		return IntStream.range(0, MATCHES_RUNDE_1)
				.mapToObj(match -> sheetHlp.getIntFromCell(sheet, Position.from(spalte, turnierbaum.teamAZeile(1, match))))
				.toList();
	}
}
