/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.comp.kompatibilitaet.AnwurfSpalteEinfuegen.Rundenblatt;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

class AnwurfSpalteEinfuegenTest {

	/** Je Schlüssel: das einzige Rundenblatt-Layout, das ihn als Rundenblatt erkennt, oder keines. */
	private static List<String> erkanntVon(String schluessel) {
		return AnwurfSpalteEinfuegen.RUNDENBLAETTER.stream().filter(layout -> layout.istRundenSchluessel(schluessel))
				.map(Rundenblatt::praefix).toList();
	}

	@Test
	void erkenntDieRundenblaetterJedesSystems() {
		assertThat(erkanntVon(SheetMetadataHelper.schluesselSchweizerSpielrunde(12)))
				.containsExactly(SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_SPIELRUNDE_PREFIX);
		assertThat(erkanntVon(SheetMetadataHelper.schluesselMaastrichterVorrunde(3)))
				.containsExactly(SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX);
		assertThat(erkanntVon(SheetMetadataHelper.schluesselFormuleXSpielrunde(4)))
				.containsExactly(SheetMetadataHelper.SCHLUESSEL_FORMULEX_SPIELRUNDE_PREFIX);
		assertThat(erkanntVon(SheetMetadataHelper.schluesselSupermeleeSpielrunde(2, 5)))
				.containsExactly(SheetMetadataHelper.SCHLUESSEL_SUPERMELEE_SPIELRUNDE_PREFIX);
	}

	@Test
	void andereBlaetterMitGleichemPraefixGehoerenNichtDazu() {
		assertThat(erkanntVon(SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDEN_RANGLISTE)).isEmpty();
		assertThat(erkanntVon(SheetMetadataHelper.schluesselSupermeleeSpielrundePlan(2, 5))).isEmpty();
		assertThat(erkanntVon(SheetMetadataHelper.SCHLUESSEL_MAASTRICHTER_VORRUNDE_PREFIX)).isEmpty();
	}

	@Test
	void ziehtFesteSpaltennummernRechtsDerEingefuegtenSpalteNach() {
		String alt = "AND(NOT(ISBLANK(INDIRECT(ADDRESS(ROW();5))));INDIRECT(ADDRESS(ROW();5))=INDIRECT(ADDRESS(ROW(); 6)))";

		assertThat(AnwurfSpalteEinfuegen.verschiebeSpaltenNummern(alt, 1)).isEqualTo(
				"AND(NOT(ISBLANK(INDIRECT(ADDRESS(ROW();6))));INDIRECT(ADDRESS(ROW();6))=INDIRECT(ADDRESS(ROW(); 7)))");
	}

	@Test
	void laesstSpaltenLinksDerEingefuegtenSpalteUndAndereFormelnUnveraendert() {
		assertThat(AnwurfSpalteEinfuegen.verschiebeSpaltenNummern("INDIRECT(ADDRESS(ROW();1))", 1))
				.as("Spalte A liegt links").isEqualTo("INDIRECT(ADDRESS(ROW();1))");
		assertThat(AnwurfSpalteEinfuegen.verschiebeSpaltenNummern("INDIRECT(ADDRESS(ROW();COLUMN()))", 1))
				.isEqualTo("INDIRECT(ADDRESS(ROW();COLUMN()))");
		assertThat(AnwurfSpalteEinfuegen.verschiebeSpaltenNummern("INDIRECT(ADDRESS(ROW();COLUMN($E$1)))", 1))
				.isEqualTo("INDIRECT(ADDRESS(ROW();COLUMN($E$1)))");
		assertThat(AnwurfSpalteEinfuegen.verschiebeSpaltenNummern("", 1)).isEmpty();
	}

	@Test
	void altesLayoutHatKeinenAnwurfKopf() {
		assertThat(AnwurfSpalteEinfuegen.istAltesLayout("Spielrunde 2")).isTrue();
		assertThat(AnwurfSpalteEinfuegen.istAltesLayout("")).isTrue();
		assertThat(AnwurfSpalteEinfuegen.istAltesLayout(AnwurfSpalte.SYMBOL)).isFalse();
	}
}
