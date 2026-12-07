/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;

class BahnenDialogTest {

	@Test
	void modusZuerstDanachAnzahlUndGesperrteBahnen() {
		List<ConfigProperty<?>> properties = new ArrayList<>(List.of(
				property(IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN),
				property(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN),
				property("Spielrunde Spielbahn")));

		properties.sort(BahnenDialog.bahnenReihenfolge());

		assertThat(properties).extracting(ConfigProperty::getKey).containsExactly("Spielrunde Spielbahn",
				IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN, IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN);
	}

	@Test
	void schweizerZeigtAlleBahnPropertiesImBahnenDialog() {
		assertThat(SchweizerPropertiesSpalte.KONFIG_PROPERTIES).filteredOn(p -> p.istInDialog(Dialoggruppe.BAHNEN))
				.extracting(ConfigProperty::getKey)
				.containsExactlyInAnyOrder("Spielrunde Spielbahn", IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN,
						IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN);
	}

	@Test
	void nurSystemeMitBahnenHabenDenDialog() {
		assertThat(BahnenDialog.istVerfuegbar(TurnierSystem.SCHWEIZER)).isTrue();
		assertThat(BahnenDialog.istVerfuegbar(TurnierSystem.KO)).isTrue();
		assertThat(BahnenDialog.istVerfuegbar(TurnierSystem.KASKADE)).isFalse();
		assertThat(BahnenDialog.istVerfuegbar(TurnierSystem.LIGA)).isFalse();
		assertThat(BahnenDialog.istVerfuegbar(TurnierSystem.KEIN)).isFalse();
	}

	private static ConfigProperty<String> property(String key) {
		return ConfigProperty.from(ConfigPropertyType.STRING, key);
	}
}
