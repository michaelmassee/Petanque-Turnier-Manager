/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;

class TrainingAuslosenTest {

	private static final RangePosition SPIELER_SPIEL1 = RangePosition.from(TrainingAuslosen.ERSTE_SPALTE_A,
			TrainingAuslosen.ERSTE_SPIELZEILE, TrainingAuslosen.LETZTE_SPALTE, TrainingAuslosen.ERSTE_SPIELZEILE + 3);

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void doppeltEingeteiltZaehltDenNamenInAllenSpielerzellenVonSpiel1() {
		String zelle = ConditionalFormatHelper.FORMULA_CURRENT_CELL;
		assertThat(TrainingAuslosen.doppeltEingeteiltBedingung(SPIELER_SPIEL1))
				.isEqualTo("AND(" + zelle + "<>\"\";COUNTIF($C$3:$H$6;" + zelle + ")>1)");
	}

	@Test
	void nichtEingeteiltSuchtAnwesendeDesTeilnehmerblattsInSpiel1() {
		String formel = TrainingAuslosen.nichtEingeteiltFormel(SPIELER_SPIEL1);

		assertThat(formel).startsWith("IF(SUM(($'Teilnehmer'.$D$3:$D$2002<>\"\")*(COUNTIF($C$3:$H$6;TRIM(")
				.contains("\"Nicht eingeteilt: \"&TEXTJOIN(\", \";1;")
				.contains("TRIM($'Teilnehmer'.$B$3:$B$2002&\" \"&$'Teilnehmer'.$C$3:$C$2002)");
	}
}
