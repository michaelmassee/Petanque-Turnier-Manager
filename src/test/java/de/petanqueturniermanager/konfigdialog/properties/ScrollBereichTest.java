package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ScrollBereichTest {

	@Test
	void passtDerInhaltHineinWirdNichtGescrollt() {
		ScrollBereich bereich = new ScrollBereich(300, 400);

		assertThat(bereich.istScrollenNoetig()).isFalse();
		assertThat(bereich.begrenzeVersatz(50)).isZero();
	}

	@Test
	void versatzReichtGenauBisZumUnterenInhaltsrand() {
		ScrollBereich bereich = new ScrollBereich(1000, 400);

		assertThat(bereich.istScrollenNoetig()).isTrue();
		assertThat(bereich.begrenzeVersatz(250)).isEqualTo(250);
		assertThat(bereich.begrenzeVersatz(900)).isEqualTo(600);
		assertThat(bereich.begrenzeVersatz(-10)).isZero();
	}
}
