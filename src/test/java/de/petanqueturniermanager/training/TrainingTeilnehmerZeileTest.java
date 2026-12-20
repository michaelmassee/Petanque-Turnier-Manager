/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Gast-Erkennung der Spalte „Mannschaft“: Ein in einer anderen Oberflächensprache eingetragener „Gast“ bleibt nach
 * einem Sprachwechsel ein Gast.
 */
class TrainingTeilnehmerZeileTest {

	@AfterEach
	void spracheZuruecksetzen() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void deutscherGastGiltUnterEnglischerOberflaecheAlsGast() {
		I18n.initFuerTest(Locale.ENGLISH);

		TrainingTeilnehmerZeile zeile = new TrainingTeilnehmerZeile("Gast", "Gerd", "Gastmann", true, "", 0);

		assertThat(zeile.istGast()).isTrue();
		assertThat(zeile.mannschaft()).as("auf die aktuelle Bezeichnung vereinheitlicht").isEqualTo("Guest");
		assertThat(zeile.gehoertZu("Gast")).isFalse();
		assertThat(zeile.alsTeilnehmer().gast()).isTrue();
	}

	@Test
	void englischerGastGiltUnterDeutscherOberflaecheAlsGast() {
		I18n.initFuerTest(Locale.GERMAN);

		TrainingTeilnehmerZeile zeile = new TrainingTeilnehmerZeile("guest", "Gerd", "Gastmann", true, "", 0);

		assertThat(zeile.istGast()).isTrue();
		assertThat(zeile.mannschaft()).isEqualTo("Gast");
	}

	@Test
	void vereinsmannschaftBleibtUnveraendert() {
		I18n.initFuerTest(Locale.ENGLISH);

		TrainingTeilnehmerZeile zeile = new TrainingTeilnehmerZeile("1. Mannschaft", "Anna", "Arm", false, "", 3);

		assertThat(zeile.istGast()).isFalse();
		assertThat(zeile.mannschaft()).isEqualTo("1. Mannschaft");
	}
}
