package de.petanqueturniermanager.algorithmen.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ErgebnisZahlTest {

	@Test
	void leereZellenUndGanzeZahlenAbNullSindGueltig() {
		assertThat(ErgebnisZahl.sindGueltig(3.0, 0.0, 44, "", null)).isTrue();
	}

	@Test
	void textNegativeUndKommazahlenSindUngueltig() {
		assertThat(ErgebnisZahl.sindGueltig(2.0, "x")).isFalse();
		assertThat(ErgebnisZahl.sindGueltig(-2.0, 3.0)).isFalse();
		assertThat(ErgebnisZahl.sindGueltig(2.0, 32.5)).isFalse();
	}

	@Test
	void leerUndTextErgebenNull() {
		assertThat(ErgebnisZahl.alsZahl("")).isZero();
		assertThat(ErgebnisZahl.alsZahl("x")).isZero();
		assertThat(ErgebnisZahl.alsZahl(13.0)).isEqualTo(13);
	}
}
