package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;

class TurnierDialogTest {

	@Test
	void sortiertDieSchweizerKonfigurationNachDemTurnierablauf() {
		List<ConfigProperty<?>> properties = new ArrayList<>(List.of(
				property("Freispiel Punkte -"),
				property("Rangliste Team Anzeige"),
				property("Spielziel"),
				property("Checkin-Liste Sortierung"),
				property("Editierbare Felder hervorheben"),
				property("Melee Anmeldung Modus"),
				property("Melee Anmeldung"),
				property("Spielrunde"),
				property("Unbekannte Systemoption"),
				property("Freispiel Punkte +")));

		properties.sort(TurnierDialog.turnierKonfigComparator());

		assertThat(properties).extracting(ConfigProperty::getKey).containsExactly(
				"Editierbare Felder hervorheben",
				"Melee Anmeldung",
				"Melee Anmeldung Modus",
				"Checkin-Liste Sortierung",
				"Spielziel",
				"Spielrunde",
				"Rangliste Team Anzeige",
				"Freispiel Punkte +",
				"Freispiel Punkte -",
				"Unbekannte Systemoption");
	}

	@Test
	void bahnPropertiesStehenNichtImTurnierDialog() {
		assertThat(TurnierDialog.gehoertInTurnierDialog(property("Spielziel"))).isTrue();
		assertThat(TurnierDialog.gehoertInTurnierDialog(property("Spielrunde Spielbahn").inDialog(Dialoggruppe.BAHNEN)))
				.isFalse();
	}

	private static ConfigProperty<String> property(String key) {
		return ConfigProperty.from(ConfigPropertyType.STRING, key);
	}
}
