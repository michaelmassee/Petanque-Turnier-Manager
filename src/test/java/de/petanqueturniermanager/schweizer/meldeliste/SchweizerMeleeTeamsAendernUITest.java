/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.meldeliste;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.MeleeAnmeldungKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungLeser;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungZeile;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeTeamWahl;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerKonfigurationSheet;

/**
 * „Mêlée-Teams ändern“ (E-53): Formation und Team-Modus bis zur ersten Spielrunde umstellen. Schon übernommene
 * Mêlée-Teams werden aufgelöst, die Meldeliste bekommt die Spalten der neuen Formation.
 */
class SchweizerMeleeTeamsAendernUITest extends BaseCalcUITest implements MeleeAnmeldungKonstanten {

	private SchweizerMeldeListeSheetNew meldeliste;

	private void meldelisteMitMelee(Formation formation, MeleeAnmeldungModus modus, int anmeldungen) throws Exception {
		meldeliste = new SchweizerMeldeListeSheetNew(wkingSpreadsheet);
		meldeliste.createMeldelisteWithParams(formation, false, false);
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, modus);
		SchweizerMeleeAnmeldungSheet melee = new SchweizerMeleeAnmeldungSheet(wkingSpreadsheet);
		melee.generate();
		RangeData data = new RangeData();
		for (int i = 0; i < anmeldungen; i++) {
			RowData zeile = data.addNewRow();
			zeile.newInt(i + 1);
			zeile.newString("Vorname " + i);
			zeile.newString("Nachname" + i);
			zeile.newEmpty();
			zeile.newString(MARKIERUNG);
			zeile.newEmpty();
		}
		RangeHelper.from(melee.getXSpreadSheet(), doc, data.getRangePosition(Position.from(SPALTE_NR, ERSTE_DATEN_ZEILE)))
				.setDataInRange(data);
	}

	private boolean aendern(MeleeTeamWahl wahl) throws Exception {
		return new SchweizerMeleeAnmeldungUebernehmenSheet(wkingSpreadsheet).aendern(wahl);
	}

	private void uebernehmen() throws Exception {
		new SchweizerMeleeAnmeldungUebernehmenSheet(wkingSpreadsheet).uebernehmen();
	}

	private SchweizerKonfigurationSheet konfiguration() {
		return new SchweizerKonfigurationSheet(wkingSpreadsheet);
	}

	private List<MeleeAnmeldungZeile> meleeZeilen() throws Exception {
		return MeleeAnmeldungLeser.lesen(wkingSpreadsheet, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELEE_ANMELDUNG);
	}

	/** Spielerzahl je Team und Wert der Aktiv-Spalte – gelesen mit dem Spaltenlayout der aktuellen Formation. */
	private List<List<Integer>> teams() throws Exception {
		int spieler = konfiguration().getMeldeListeFormation().getAnzSpieler();
		int aktivSpalte = meldeliste.getAktivSpalte();
		RangeData data = RangeHelper.from(meldeliste.getXSpreadSheet(), doc, RangePosition.from(0,
				SchweizerListeDelegate.ERSTE_DATEN_ZEILE, aktivSpalte, SchweizerListeDelegate.ERSTE_DATEN_ZEILE + 30))
				.getDataFromRange();
		List<List<Integer>> teams = new ArrayList<>();
		for (RowData zeile : data) {
			int anzahl = 0;
			for (int idx = 0; idx < spieler; idx++) {
				if (StringUtils.isNotBlank(zeile.get(2 + idx * 2).getStringVal())) {
					anzahl++;
				}
			}
			if (anzahl > 0) {
				teams.add(List.of(anzahl, zeile.get(aktivSpalte).getIntVal(0)));
			}
		}
		return teams;
	}

	@Test
	void stelltOhneTeamsVonDoubletteAufTripletteUm() throws Exception {
		meldelisteMitMelee(Formation.DOUBLETTE, MeleeAnmeldungModus.EINFACH, 9);

		assertThat(aendern(MeleeTeamWahl.TRIPLETTE)).isTrue();
		assertThat(konfiguration().getMeldeListeFormation()).isEqualTo(Formation.TRIPLETTE);
		uebernehmen();

		assertThat(teams()).as("drei Triplettes, aktiv in der verschobenen Aktiv-Spalte")
				.containsExactly(List.of(3, 1), List.of(3, 1), List.of(3, 1));
	}

	@Test
	void loestUebernommeneTeamsAufUndBautDieMeldelisteFuerDoubletteUm() throws Exception {
		meldelisteMitMelee(Formation.TRIPLETTE, MeleeAnmeldungModus.EINFACH, 12);
		uebernehmen();
		assertThat(teams()).hasSize(4);

		assertThat(aendern(MeleeTeamWahl.DOUBLETTE)).isTrue();

		assertThat(teams()).as("Mêlée-Teams aufgelöst").isEmpty();
		assertThat(meleeZeilen()).as("Spieler wieder offen").allMatch(MeleeAnmeldungZeile::istOffen);
		assertThat(konfiguration().getMeldeListeFormation()).isEqualTo(Formation.DOUBLETTE);
		uebernehmen();
		assertThat(teams()).hasSize(6).allMatch(team -> team.equals(List.of(2, 1)));
	}

	@Test
	void ohneFreilosSetztTripletteUndModus() throws Exception {
		meldelisteMitMelee(Formation.DOUBLETTE, MeleeAnmeldungModus.EINFACH, 10);

		assertThat(aendern(MeleeTeamWahl.OHNE_FREILOS_DOUBLETTEN)).isTrue();

		assertThat(konfiguration().getMeldeListeFormation()).isEqualTo(Formation.TRIPLETTE);
		assertThat(konfiguration().getMeleeAnmeldungModus()).isEqualTo(MeleeAnmeldungModus.DOUBLETTE_OHNE_FREILOS);
		uebernehmen();
		assertThat(teams()).extracting(team -> team.get(0)).containsExactlyInAnyOrder(2, 2, 3, 3);
	}

	@Test
	void brichtBeiHandeingetragenemTeamAb() throws Exception {
		meldelisteMitMelee(Formation.DOUBLETTE, MeleeAnmeldungModus.EINFACH, 4);
		RangeData team = new RangeData();
		RowData zeile = team.addNewRow();
		zeile.newInt(1);
		zeile.newString("Anna");
		zeile.newString("Hand");
		zeile.newString("Bert");
		zeile.newString("Hand");
		RangeHelper.from(meldeliste.getXSpreadSheet(), doc,
				team.getRangePosition(Position.from(0, SchweizerListeDelegate.ERSTE_DATEN_ZEILE))).setDataInRange(team);

		assertThat(aendern(MeleeTeamWahl.TRIPLETTE)).isFalse();
		assertThat(konfiguration().getMeldeListeFormation()).isEqualTo(Formation.DOUBLETTE);
	}

	@Test
	void brichtNachDerErstenSpielrundeAb() throws Exception {
		meldelisteMitMelee(Formation.DOUBLETTE, MeleeAnmeldungModus.EINFACH, 8);
		uebernehmen();
		String name = "Test Spielrunde";
		doc.getSheets().insertNewByName(name, (short) doc.getSheets().getElementNames().length);
		XSpreadsheet spielrunde = Lo.qi(XSpreadsheet.class, doc.getSheets().getByName(name));
		SheetMetadataHelper.schreibeSheetMetadaten(doc, spielrunde, SheetMetadataHelper.schluesselSchweizerSpielrunde(1));

		assertThat(aendern(MeleeTeamWahl.TRIPLETTE)).isFalse();
		assertThat(konfiguration().getMeldeListeFormation()).isEqualTo(Formation.DOUBLETTE);
		assertThat(teams()).hasSize(4);
	}
}
