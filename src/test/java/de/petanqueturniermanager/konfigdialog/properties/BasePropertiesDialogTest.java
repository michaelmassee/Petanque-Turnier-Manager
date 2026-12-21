package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BasePropertiesDialogTest {

	@Test
	void ergaenztUnterDerLetztenKonfigurationszeileEineReserve() {
		assertThat(BasePropertiesDialog.berechneDialogHoehe(200))
				.as("Die letzte Konfigurationszeile braucht eine Sicherheitsreserve am unteren Rand")
				.isGreaterThan(200);
	}

	@Test
	void begrenztAufMindestUndHoechstHoehe() {
		assertThat(BasePropertiesDialog.berechneDialogHoehe(0)).isEqualTo(30);
		assertThat(BasePropertiesDialog.berechneDialogHoehe(5000)).isEqualTo(600);
	}
}
