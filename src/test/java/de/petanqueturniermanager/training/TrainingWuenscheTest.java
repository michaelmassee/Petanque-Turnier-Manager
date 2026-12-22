/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingWuenscheTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void einEintragGiltFuerDieFormation() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "", ""), zeile("Carl", "2. M", "", "", "")));

		assertThat(wuensche.nichtBeruecksichtigt()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement().satisfies(wunsch -> {
			assertThat(wunsch.von().schluessel()).isEqualTo("M|1. m|1");
			assertThat(wunsch.ziel().schluessel()).isEqualTo("M|2. m|");
		});
	}

	@Test
	void gastUndEigeneMannschaftSindErlaubt() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "Gast", ""),
				zeile("Bert", "1. M", "2", "1. M", "1")));

		assertThat(wuensche.nichtBeruecksichtigt()).isEmpty();
		assertThat(wuensche.gueltige()).extracting(wunsch -> wunsch.ziel().schluessel()).containsExactly("G||",
				"M|1. m|1");
	}

	@Test
	void ungueltigeEintraegeWerdenGenannt() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("OhneFormation", "1. M", "", "2. M", ""),
				zeile("OhneMannschaft", "1. M", "1", "", "1"), zeile("Eigene", "1. M", "2", "1. m", "2"),
				zeile("Unbekannt", "1. M", "3", "2. M", "9")));

		assertThat(wuensche.gueltige()).isEmpty();
		assertThat(wuensche.nichtBeruecksichtigt()).containsExactly("OhneFormation", "OhneMannschaft", "Eigene",
				"Unbekannt");
	}

	@Test
	void beiVerschiedenenWuenschenGiltDerOberste() {
		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", ""),
				zeile("Bert", "1. M", "1", "3. M", ""), zeile("Cora", "1. M", "1", "2. M", "")));

		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.ziel().mannschaft()).isEqualTo("2. M"));
		assertThat(wuensche.nichtBeruecksichtigt()).containsExactly("Bert");
	}

	@Test
	void abwesenderGegnerIstGueltig_abwesenderWuenschenderZaehltNicht() {
		var abwesend = zeile("Carl", "2. M", "1", "1. M", "").mitAnwesenheit(false, "1");

		var wuensche = TrainingWuensche.aus(List.of(zeile("Anna", "1. M", "1", "2. M", "1"), abwesend));

		assertThat(wuensche.nichtBeruecksichtigt()).isEmpty();
		assertThat(wuensche.gueltige()).singleElement()
				.satisfies(wunsch -> assertThat(wunsch.von().mannschaft()).isEqualTo("1. M"));
	}

	private static TrainingTeilnehmerZeile zeile(String vorname, String mannschaft, String formation, String gegner,
			String gegnerFormation) {
		return new TrainingTeilnehmerZeile(mannschaft, vorname, "", true, formation,
				new TrainingWunschEintrag(gegner, gegnerFormation), 1);
	}
}
