package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BasePropertiesDialogTest {

	private static final int GROSSE_ARBEITSFLAECHE = 2000;

	@Test
	void ergaenztUnterDerLetztenKonfigurationszeileEineReserve() {
		assertThat(BasePropertiesDialog.berechneDialogHoehe(200, GROSSE_ARBEITSFLAECHE))
				.as("Die letzte Konfigurationszeile braucht eine Sicherheitsreserve am unteren Rand")
				.isGreaterThan(200);
	}

	@Test
	void begrenztAufMindestUndHoechstHoehe() {
		assertThat(BasePropertiesDialog.berechneDialogHoehe(0, GROSSE_ARBEITSFLAECHE)).isEqualTo(30);
		assertThat(BasePropertiesDialog.berechneDialogHoehe(5000, GROSSE_ARBEITSFLAECHE)).isEqualTo(600);
	}

	@Test
	void bleibtKleinerAlsDieArbeitsflaeche() {
		int arbeitsflaeche = 400;

		assertThat(BasePropertiesDialog.berechneDialogHoehe(500, arbeitsflaeche))
				.as("Höher als der Bildschirm darf der Dialog nicht werden, der Rest wird gescrollt")
				.isLessThan(arbeitsflaeche);
	}
}
