package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.konfigdialog.gui.BaseField;

class KonfigurationsDialogMasseTest {

	@Test
	void ohneSkalierungBleibenDieBisherigenPixelmasse() {
		var masse = KonfigurationsDialog.Masse.mit(1.0);

		assertThat(masse.zeilenHoehe()).isEqualTo(BaseField.STANDARD_ZEILENHOEHE);
		assertThat(masse.knopfBreite()).isEqualTo(110);
		assertThat(masse.festeHoehe()).isEqualTo(8 * 5 + 29 + 37);
	}

	@Test
	void grosseSystemschriftVergroessertAlleMasse() {
		var normal = KonfigurationsDialog.Masse.mit(1.0);
		var gross = KonfigurationsDialog.Masse.mit(1.5);

		assertThat(gross.zeilenHoehe()).isEqualTo(Math.round(normal.zeilenHoehe() * 1.5f));
		assertThat(gross.titelHoehe()).isGreaterThan(normal.titelHoehe());
		assertThat(gross.knopfHoehe()).isGreaterThan(normal.knopfHoehe());
		assertThat(gross.festeHoehe()).isGreaterThan(normal.festeHoehe());
	}
}
