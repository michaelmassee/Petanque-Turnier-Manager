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
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

class TrainingAuslosenTest {

	private static final String SPIELFREI = "spielfrei";

	private static final RangePosition SPIELER_SPIEL1 = RangePosition.from(TrainingAuslosen.ERSTE_SPALTE_A,
			TrainingAuslosen.ERSTE_SPIELZEILE, TrainingAuslosen.LETZTE_SPALTE, TrainingAuslosen.ERSTE_SPIELZEILE + 3);

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void editierbarSindSpiel1OhneSpielfreiUndBeiLeererBahnspalteAlleBahnen() {
		RangeData daten = new RangeData();
		daten.add(zeile("", "", "Training · Spiel 1"));
		daten.add(zeile("", "", "Mannschaft A", "", "", "Mannschaft B"));
		daten.add(zeile("1", "", "Eins 1", "Eins 2", "", "Zwei 1", "Zwei 2"));
		daten.add(zeile("", "", "Eins 3", "Eins 4", "", SPIELFREI));
		daten.add(zeile());
		daten.add(zeile("", "", "Training · Spiel 2"));
		daten.add(zeile("", "", "Mannschaft A", "", "", "Mannschaft B"));
		daten.add(zeile("1", "", "Eins 1", "Eins 2", "", "Eins 3", "Eins 4"));
		daten.add(zeile("", "", "Zwei 1", "Zwei 2", "", SPIELFREI));
		daten.add(zeile());
		daten.add(zeile("12 Spieler"));

		assertThat(adressen(TrainingAuslosen.editierbareBereiche(daten, SPIELFREI, false))).as("Spieler A, Spieler B ohne spielfrei")
				.containsExactly("C3:E4", "F3:H3");
		assertThat(adressen(TrainingAuslosen.editierbareBereiche(daten, SPIELFREI, true)))
				.containsExactly("C3:E4", "F3:H3", "A3:A4", "A8:A9");
	}

	@Test
	void teilnehmerEditierbarSindMannschaftAnwesendUndFormation() {
		int erste = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		assertThat(adressen(TrainingBlattschutzKonfiguration.teilnehmerBereiche(3))).containsExactly(
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, erste,
						TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, erste + 2).getAddress(),
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, erste,
						TrainingTeilnehmerBlatt.SPALTE_FORMATION, erste + 2).getAddress());
		assertThat(TrainingBlattschutzKonfiguration.teilnehmerBereiche(0)).isEmpty();
	}

	private static List<String> adressen(List<RangePosition> bereiche) {
		return bereiche.stream().map(RangePosition::getAddress).toList();
	}

	private static RowData zeile(Object... werte) {
		return new RowData(werte);
	}

	@Test
	void doppeltEingeteiltZaehltDenNamenInAllenSpielerzellenVonSpiel1() {
		String zelle = ConditionalFormatHelper.FORMULA_CURRENT_CELL;
		assertThat(TrainingAuslosen.doppeltEingeteiltBedingung(SPIELER_SPIEL1))
				.isEqualTo("AND(" + zelle + "<>\"\";COUNTIF($C$3:$H$6;" + zelle + ")>1)");
	}

	@Test
	void nichtEingeteiltSuchtAnwesendeDesTeilnehmerblattsInSpiel1() {
		String formel = TrainingAuslosen.nichtEingeteiltFormel(SPIELER_SPIEL1, "Teilnehmer");

		assertThat(formel).startsWith("IF(SUM(($'Teilnehmer'.$D$3:$D$2002<>\"\")*(COUNTIF($C$3:$H$6;TRIM(")
				.contains("\"Nicht eingeteilt: \"&TEXTJOIN(\", \";1;")
				.contains("TRIM($'Teilnehmer'.$B$3:$B$2002&\" \"&$'Teilnehmer'.$C$3:$C$2002)");
	}

	@Test
	void nichtEingeteiltVerweistAufDasUmbenannteTeilnehmerblatt() {
		String formel = TrainingAuslosen.nichtEingeteiltFormel(SPIELER_SPIEL1, "Heute's Liste");

		assertThat(formel).contains("$'Heute''s Liste'.$D$3:$D$2002").doesNotContain("$'Teilnehmer'.");
	}
}
