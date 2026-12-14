/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.position.Position;

class KoTurnierbaumLayoutTest {

	@Test
	void berechnetFinaleUndPlatz3MitGruppenHeader() {
		KoTurnierbaumLayout layout = KoTurnierbaumLayout.from(16, false, true, true, true);

		assertEquals(4, layout.numRunden());
		assertEquals(3, layout.teamAZeile(1, 0));
		assertEquals(4, layout.teamBZeile(1, 0));
		assertEquals(24, layout.teamAZeile(1, 7));
		assertEquals(25, layout.teamBZeile(1, 7));
		assertEquals(10, layout.finaleTeamAZeile());
		assertEquals(18, layout.finaleTeamBZeile());
		assertEquals(14, layout.siegerZeile());
		assertTrue(layout.hatSpielUmPlatz3());
		assertEquals(29, layout.platz3TeamAZeile());
		assertEquals(30, layout.platz3TeamBZeile());
		assertEquals(29, layout.platz3SiegerZeile());
	}

	@Test
	void beruecksichtigtBahnspaltenOhneCadrageNurInRunde1() {
		KoTurnierbaumLayout layout = KoTurnierbaumLayout.from(8, true, true, true, false);

		assertEquals(1, layout.teamSpalte(1));
		assertEquals(4, layout.teamSpalte(2));
		assertEquals(7, layout.teamSpalte(3));
		assertEquals(10, layout.siegerSpalte());
	}

	@Test
	void anwurfSpalteStehtJeRundeVorDerTeamSpalte() {
		KoTurnierbaumLayout layout = KoTurnierbaumLayout.from(8, true, true, true, false, true);

		// Runde 1: Bahn | Anwurf | Team | Pkt | Verbinder, danach je Runde Anwurf | Team | Pkt | Verbinder
		assertEquals(2, layout.teamSpalte(1));
		assertEquals(3, layout.scoreSpalte(1));
		assertEquals(6, layout.teamSpalte(2));
		assertEquals(10, layout.teamSpalte(3));
		assertEquals(13, layout.siegerSpalte());
	}

	@Test
	void anwurfKopfZelleIstDieErsteSpalteNachDerBahn() {
		assertEquals(Position.from(1, 2), KoTurnierbaumLayout.anwurfKopfZelle(true, true));
		assertEquals(Position.from(0, 1), KoTurnierbaumLayout.anwurfKopfZelle(false, false));
	}
}
