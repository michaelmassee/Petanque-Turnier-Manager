/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VereinsNameTest {

	@Test
	void leerraumWirdZuEinemLeerzeichenRaenderEntfallen() {
		assertThat(VereinsName.bereinige("  BF \t Überherrn\n1990\u00a0e.V.  ")).isEqualTo("BF Überherrn 1990 e.V.");
	}

	@Test
	void erlaubteSatzzeichenBleiben() {
		assertThat(VereinsName.bereinige("Boule-Club St. Ingbert (Mixed) & Co, d'Or/Süd’s"))
				.isEqualTo("Boule-Club St. Ingbert (Mixed) & Co, d'Or/Süd’s");
	}

	@Test
	void akzenteUndAndereSchriftenBleiben() {
		assertThat(VereinsName.bereinige("Pétanque Club Ålesund")).isEqualTo("Pétanque Club Ålesund");
	}

	@Test
	void sonderzeichenUnsichtbaresUndEmojisWerdenEntfernt() {
		assertThat(VereinsName.bereinige("BC*Linden#1;:\"?! \u200bTeam\u0007 🎯")).isEqualTo("BCLinden1 Team");
	}

	@Test
	void durchEntfernenEntstehendeDoppelteLeerzeichenWerdenZusammengefasst() {
		assertThat(VereinsName.bereinige("BC # Linden")).isEqualTo("BC Linden");
	}

	@Test
	void nurUnerlaubtesErgibtLeer() {
		assertThat(VereinsName.bereinige(" ### \t ")).isEmpty();
	}

	@Test
	void zerlegteUmlauteWerdenZusammengesetzt() {
		assertThat(VereinsName.bereinige("U\u0308berherrn")).isEqualTo("Überherrn");
	}
}
