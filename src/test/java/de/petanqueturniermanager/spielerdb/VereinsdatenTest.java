/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VereinsdatenTest {

	@Test
	void kuerzelWirdBereinigtUndGekuerzt() {
		assertThat(new VereinDaten("  B#F  Ü ", null, "", "", "", "", "", "", "").kuerzel()).isEqualTo("BF Ü");
		assertThat(new VereinDaten("Boulefreunde", null, "", "", "", "", "", "", "").kuerzel())
				.hasSize(VereinDaten.MAX_KUERZEL).isEqualTo("Boulefreun");
	}

	@Test
	void texteWerdenGetrimmt() {
		VereinDaten daten = new VereinDaten("", null, " Anna ", " a@b.de ", " 1 ", " b.de ", " Weg ", " 1 ", " Ort ");
		assertThat(daten).isEqualTo(new VereinDaten("", null, "Anna", "a@b.de", "1", "b.de", "Weg", "1", "Ort"));
	}

	@Test
	void bahnen_negativeAnzahlIstKeine() {
		assertThat(new VereinBahnen(-3, " 4 ")).isEqualTo(new VereinBahnen(0, "4"));
		assertThat(new VereinBahnen(0, "").istAngegeben()).isFalse();
		assertThat(new VereinBahnen(12, "").istAngegeben()).isTrue();
	}

	@Test
	void logo_mimeTypNachDateiendung() {
		assertThat(VereinLogo.mimeTypZuDatei("Logo.PNG")).contains(VereinLogo.MIME_PNG);
		assertThat(VereinLogo.mimeTypZuDatei("logo.jpeg")).contains(VereinLogo.MIME_JPEG);
		assertThat(VereinLogo.mimeTypZuDatei("logo.JPG")).contains(VereinLogo.MIME_JPEG);
		assertThat(VereinLogo.mimeTypZuDatei("logo.gif")).isEmpty();
	}

	@Test
	void logo_gleichheitNachInhalt() {
		byte[] daten = { 1, 2 };
		VereinLogo logo = new VereinLogo(VereinLogo.MIME_PNG, daten);
		daten[0] = 9;
		assertThat(logo).isEqualTo(new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1, 2 }))
				.hasSameHashCodeAs(new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1, 2 }));
	}

	@Test
	void emailUndWebseite_einfacheFormatpruefung() {
		assertThat(VereinsdatenPruefung.istEmailPlausibel("info@bf-ueberherrn.de")).isTrue();
		assertThat(VereinsdatenPruefung.istEmailPlausibel("")).isTrue();
		assertThat(VereinsdatenPruefung.istEmailPlausibel("info@bf")).isFalse();
		assertThat(VereinsdatenPruefung.istEmailPlausibel("info bf@x.de")).isFalse();
		assertThat(VereinsdatenPruefung.istWebseitePlausibel("https://www.bf-ueberherrn.de/training")).isTrue();
		assertThat(VereinsdatenPruefung.istWebseitePlausibel("bf-ueberherrn.de")).isTrue();
		assertThat(VereinsdatenPruefung.istWebseitePlausibel("")).isTrue();
		assertThat(VereinsdatenPruefung.istWebseitePlausibel("keine webseite")).isFalse();
	}
}
