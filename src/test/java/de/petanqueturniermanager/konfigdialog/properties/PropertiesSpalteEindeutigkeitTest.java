/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import de.petanqueturniermanager.formulex.konfiguration.FormuleXPropertiesSpalte;
import de.petanqueturniermanager.jedergegenjeden.konfiguration.JGJPropertiesSpalte;
import de.petanqueturniermanager.kaskade.konfiguration.KaskadePropertiesSpalte;
import de.petanqueturniermanager.ko.konfiguration.KoPropertiesSpalte;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.liga.konfiguration.LigaPropertiesSpalte;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterPropertiesSpalte;
import de.petanqueturniermanager.poule.konfiguration.PoulePropertiesSpalte;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleePropertiesSpalte;
import de.petanqueturniermanager.triptete.konfiguration.TripTetePropertiesSpalte;

/**
 * Jede Property darf je Turniersystem nur einmal registriert sein – sonst zeigen die Konfigurationsdialoge zwei
 * Auswahlfelder für dieselbe Einstellung, die nach einer Änderung unterschiedliche Werte anzeigen können.
 */
class PropertiesSpalteEindeutigkeitTest {

	static Stream<Arguments> turniersysteme() {
		return Stream.of(
				Arguments.of("FormuleX", FormuleXPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("JGJ", JGJPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Kaskade", KaskadePropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("KO", KoPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Liga", LigaPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Maastrichter", MaastrichterPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Poule", PoulePropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Schweizer", SchweizerPropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("Supermelee", SuperMeleePropertiesSpalte.KONFIG_PROPERTIES),
				Arguments.of("TripTete", TripTetePropertiesSpalte.KONFIG_PROPERTIES));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("turniersysteme")
	void jedePropertyNurEinmalRegistriert(String system, List<ConfigProperty<?>> properties) {
		List<String> mehrfach = properties.stream()
				.collect(Collectors.groupingBy(ConfigProperty::getKey, Collectors.counting())).entrySet().stream()
				.filter(eintrag -> eintrag.getValue() > 1).map(Map.Entry::getKey).sorted().toList();

		assertThat(mehrfach).as("mehrfach registrierte Properties in %s", system).isEmpty();
	}
}
