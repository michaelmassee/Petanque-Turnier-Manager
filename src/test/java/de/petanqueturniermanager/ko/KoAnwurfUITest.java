/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.ptmonline.live.LivePartie;
import de.petanqueturniermanager.ptmonline.live.LiveRunde;
import de.petanqueturniermanager.ptmonline.live.LiveStandQuellen;

/**
 * Mit „Anwurf auslosen“ bekommt jede Runde des Turnierbaums (auch die Cadrage) eine Anwurf-Spalte vor der
 * Team-Spalte; jede Partie hat genau ein „●“ beim beginnenden Team. Der Live-Sync liest daraus „A“ (obere Zeile) bzw.
 * „B“ (untere Zeile) und die Bahn weiterhin richtig.
 */
class KoAnwurfUITest extends BaseCalcUITest {

	private static final int ANZ_TEAMS = 10;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
	}

	@AfterEach
	void resetRandom() {
		RandomSource.reset();
	}

	@Test
	void jedePartieDesBaumsHatEinenAnwurf() throws Exception {
		new KoTurnierTestDaten(wkingSpreadsheet, ANZ_TEAMS, true).generate();
		XSpreadsheet baum = sheetHlp.findByName(SheetNamen.koTurnierbaumEinzel());

		assertThat(sheetHlp.getTextFromCell(baum, KoTurnierbaumLayout.anwurfKopfZelle(true, false)))
				.isEqualTo(AnwurfSpalte.SYMBOL);

		List<LiveRunde> runden = LiveStandQuellen.fuer(wkingSpreadsheet, TurnierSystem.KO, null).orElseThrow().lese()
				.runden();
		assertThat(runden).extracting(runde -> runde.partien().size()).containsExactly(2, 4, 2, 1);
		List<LivePartie> partien = runden.stream().flatMap(runde -> runde.partien().stream()).toList();
		assertThat(partien).extracting(LivePartie::anwurf).as("Anwurf jeder Partie").allMatch(
				anwurf -> "A".equals(anwurf) || "B".equals(anwurf));
		assertThat(partien).extracting(LivePartie::anwurf).as("gewürfelt, nicht fest").contains("A", "B");
		assertThat(runden.get(0).partien()).allSatisfy(
				partie -> assertThat(partie.bahn()).as("Bahn der Cadrage").matches("\\d+"));
	}

	@Test
	void anwurfZellenMarkierenGenauEinTeamJePartie() throws Exception {
		new KoTurnierTestDaten(wkingSpreadsheet, 8, true).generate();
		XSpreadsheet baum = sheetHlp.findByName(SheetNamen.koTurnierbaumEinzel());
		KoTurnierbaumLayout layout = KoTurnierbaumLayout.from(8, true, true, false, false, true);

		for (int runde = 1; runde <= layout.numRunden(); runde++) {
			int anwurfSpalte = layout.teamSpalte(runde) - 1;
			for (int match = 0; match < 8 >> runde; match++) {
				String oben = sheetHlp.getTextFromCell(baum,
						Position.from(anwurfSpalte, layout.teamAZeile(runde, match)));
				String unten = sheetHlp.getTextFromCell(baum,
						Position.from(anwurfSpalte, layout.teamBZeile(runde, match)));
				assertThat(List.of(oben, unten)).as("Runde %d, Partie %d", runde, match)
						.containsExactlyInAnyOrder(AnwurfSpalte.SYMBOL, "");
			}
		}
	}
}
