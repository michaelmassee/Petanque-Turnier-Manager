/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

class SchweizerAnwurfSpalteEinfuegenTest {

	@Test
	void erkenntRundenblaetterAberNichtDieVorrundenRangliste() {
		String vorrunde = SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX;

		assertThat(SchweizerAnwurfSpalteEinfuegen.istRundenSchluessel(vorrunde,
				SheetMetadataHelper.schluesselMaastrichterVorrunde(3))).isTrue();
		assertThat(SchweizerAnwurfSpalteEinfuegen.istRundenSchluessel(
				SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_SPIELRUNDE_PREFIX,
				SheetMetadataHelper.schluesselSchweizerSpielrunde(12))).isTrue();
		assertThat(SchweizerAnwurfSpalteEinfuegen.istRundenSchluessel(vorrunde,
				SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDEN_RANGLISTE)).isFalse();
		assertThat(SchweizerAnwurfSpalteEinfuegen.istRundenSchluessel(vorrunde, vorrunde)).isFalse();
	}

	@Test
	void altesLayoutHatKeinenAnwurfKopf() {
		assertThat(SchweizerAnwurfSpalteEinfuegen.istAltesLayout("Spielrunde 2")).isTrue();
		assertThat(SchweizerAnwurfSpalteEinfuegen.istAltesLayout("")).isTrue();
		assertThat(SchweizerAnwurfSpalteEinfuegen.istAltesLayout(AnwurfSpalte.SYMBOL)).isFalse();
	}
}
