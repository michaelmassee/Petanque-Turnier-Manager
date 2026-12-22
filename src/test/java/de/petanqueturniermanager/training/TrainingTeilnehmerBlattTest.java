/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class TrainingTeilnehmerBlattTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void formationsNummern_haelfteDerSpielerAbgerundet() {
		assertThat(TrainingTeilnehmerBlatt.formationsNummern(7)).containsExactly(1, 2, 3);
		assertThat(TrainingTeilnehmerBlatt.formationsNummern(8)).containsExactly(1, 2, 3, 4);
	}

	@Test
	void formationsNummern_mindestensEineNummer() {
		assertThat(TrainingTeilnehmerBlatt.formationsNummern(0)).containsExactly(1);
		assertThat(TrainingTeilnehmerBlatt.formationsNummern(1)).containsExactly(1);
	}

	@Test
	void formationAusZiffernWirdZahl() {
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("1")).hasValue(1);
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("12")).hasValue(12);
	}

	@Test
	void andereFormationBleibtText() {
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("")).isEmpty();
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("A")).isEmpty();
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("1.5")).isEmpty();
		assertThat(TrainingTeilnehmerBlatt.formationAlsZahl("99999999999")).as("zu groß für int").isEmpty();
	}

	@Test
	void formationZuGrossZaehltAnwesendeDerselbenMannschaftUndFormation() {
		assertThat(TrainingTeilnehmerBlatt.formationZuGrossBedingung(14)).isEqualTo(
				"AND($D3<>\"\";$E3<>\"\";COUNTIFS($A$3:$A$15;$A3;$E$3:$E$15;$E3;$D$3:$D$15;\"<>\")>3)");
	}

	@Test
	void hinweisNenntFormationUndAnzahlSonstDenGrundBeimWunschgegner() {
		String anzahl = "COUNTIFS($A$3:$A$15;$A3;$E$3:$E$15;$E3;$D$3:$D$15;\"<>\")";
		assertThat(TrainingTeilnehmerBlatt.hinweisFormel(14)).isEqualTo("IF("
				+ TrainingTeilnehmerBlatt.formationZuGrossBedingung(14) + ";\"Formation \"&$E3&\": \"&" + anzahl
				+ "&\" Anwesende, höchstens 3\";"
				+ TrainingWunschFormeln.hinweisAusdruck(14) + ")");
	}
}
