/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training.konfiguration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;

class TrainingPropertiesSpalteTest {

	private static final List<String> NUR_TURNIER = List.of(BasePropertiesSpalte.KONFIG_PROP_ANZ_TEILNEHMER_IN_SPALTE,
			BasePropertiesSpalte.KONFIG_PROP_MELDELISTE_SORT_MODUS);

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void trainingZeigtKeineEinstellungenFuerMeldelisteUndMehrspaltigeTeilnehmerliste() {
		assertThat(schluessel(TrainingPropertiesSpalte.KONFIG_PROPERTIES)).doesNotContainAnyElementsOf(NUR_TURNIER)
				.contains(TrainingPropertiesSpalte.KONFIG_PROP_SPIELRUNDE_SPIELBAHN).doesNotContain("Training Anzahl Spiele");
	}

	@Test
	void turniereBehaltenDieEinstellungen() {
		assertThat(schluessel(SchweizerPropertiesSpalte.KONFIG_PROPERTIES)).containsAll(NUR_TURNIER);
	}

	private static List<String> schluessel(List<ConfigProperty<?>> properties) {
		return properties.stream().map(ConfigProperty::getKey).toList();
	}
}
