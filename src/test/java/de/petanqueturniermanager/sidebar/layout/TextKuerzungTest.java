/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.layout;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

class TextKuerzungTest {

	/** Jedes Zeichen ist eine Einheit breit. */
	private static final ToIntFunction<String> ZEICHENZAHL = String::length;

	@Test
	void passenderTextBleibtUnveraendert() {
		assertThat(TextKuerzung.kuerze("Zuletzt: 21:48", 14, ZEICHENZAHL)).isEqualTo("Zuletzt: 21:48");
	}

	@Test
	void zuLangerTextWirdMitEllipseAufDieBreiteGekuerzt() {
		String gekuerzt = TextKuerzung.kuerze("Zuletzt: 1 Ergebnisse von Online übernommen", 20, ZEICHENZAHL);

		assertThat(gekuerzt).isEqualTo("Zuletzt: 1 Ergebnis…").hasSize(20);
	}

	@Test
	void keineLeerzeichenVorDerEllipse() {
		assertThat(TextKuerzung.kuerze("Zuletzt: 1 Ergebnisse", 12, ZEICHENZAHL)).isEqualTo("Zuletzt: 1…");
	}

	@Test
	void unbekannteBreiteKuerztNicht() {
		assertThat(TextKuerzung.kuerze("Zuletzt: 1 Ergebnisse", 0, ZEICHENZAHL)).isEqualTo("Zuletzt: 1 Ergebnisse");
	}

	@Test
	void zuSchmalFuerJedesZeichenErgibtNurDieEllipse() {
		assertThat(TextKuerzung.kuerze("Zuletzt", 1, ZEICHENZAHL)).isEqualTo(TextKuerzung.ELLIPSE);
	}

	@Test
	void trenntKeinSurrogatpaar() {
		String text = "ab🏆cdef";

		assertThat(TextKuerzung.kuerze(text, 4, ZEICHENZAHL)).isEqualTo("ab…");
	}
}
