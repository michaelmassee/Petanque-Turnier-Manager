/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;

/** Welche Zeilen eines Ergebnisblatts als Paarung zählen. */
class ErgebnisBlattLayoutTest {

	private static final String BLATT = "Spielrunde 2";
	private static final String LEER = "";

	/** Spalten: 0 = Nr., 1 = Team A, 2 = Team B, 3/4 = Ergebnis – wie Schweizer und FormuleX. */
	private static final ErgebnisBlattLayout EINSPALTIG = ErgebnisBlattLayout.einspaltig(2, 0,
			ErgebnisBlattLayout.KEY_NR, 1, 2, 3, 4);

	@BeforeEach
	void deutscheTexte() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void vollstaendigeZeile_wirdPaarungMitBezeichnung() {
		List<ErgebnisPaarung> paarungen = EINSPALTIG.paarungen(BLATT,
				daten(new Object[] { 3.0, "Les Boulistes", "Carreau", 13.0, 7.0 }));

		assertThat(paarungen).singleElement().satisfies(paarung -> {
			assertThat(paarung.blatt()).isEqualTo(BLATT);
			assertThat(paarung.bezeichnung()).isEqualTo("Nr. 3");
			assertThat(paarung.teamA()).isEqualTo("Les Boulistes");
			assertThat(paarung.teamB()).isEqualTo("Carreau");
			assertThat(paarung.ergebnisA().getIntVal()).isEqualTo(13);
			assertThat(paarung.ergebnisB().getIntVal()).isEqualTo(7);
		});
	}

	@Test
	void freilosUndLeerzeilen_werdenUebersprungen_auchMittenImBlatt() {
		List<ErgebnisPaarung> paarungen = EINSPALTIG.paarungen(BLATT, daten(
				new Object[] { 1.0, "A", "B", LEER, LEER },
				new Object[] { 2.0, "C", LEER, 13.0, 7.0 }, // Freilos
				new Object[] { LEER, LEER, LEER, LEER, LEER }, // Leerzeile zwischen Blöcken
				new Object[] { "Gruppe B", LEER, LEER, LEER, LEER }, // Überschrift
				new Object[] { 3.0, "D", "E", LEER, LEER }));

		assertThat(paarungen).extracting(ErgebnisPaarung::teamA).containsExactly("A", "D");
	}

	@Test
	void ohneBezeichnungsspalte_bleibtBezeichnungLeer() {
		ErgebnisBlattLayout layout = ErgebnisBlattLayout.einspaltig(0, ErgebnisBlattLayout.KEINE_SPALTE,
				ErgebnisBlattLayout.KEY_NR, 0, 1, 2, 3);

		assertThat(layout.paarungen(BLATT, daten(new Object[] { "A", "B", LEER, LEER })))
				.extracting(ErgebnisPaarung::bezeichnung).containsExactly(LEER);
		assertThat(layout.leseBereich(5).getAddress()).isEqualTo(RangePosition.from(0, 0, 3, 5).getAddress());
	}

	@Test
	void ohnePraefix_zeigtNurZellwert() {
		ErgebnisBlattLayout layout = ErgebnisBlattLayout.einspaltig(0, 0, ErgebnisBlattLayout.OHNE_PRAEFIX, 1, 2, 3,
				4);

		assertThat(layout.paarungen(BLATT, daten(new Object[] { "Barrage", "A", "B", LEER, LEER })))
				.extracting(ErgebnisPaarung::bezeichnung).containsExactly("Barrage");
	}

	@Test
	void mehrspaltigeTeams_werdenZusammengesetzt_leereSpielerFehlen() {
		// Supermêlée: drei Spielernamen je Team, bei Doublette bleibt der dritte leer
		ErgebnisBlattLayout layout = new ErgebnisBlattLayout(0, 0, ErgebnisBlattLayout.KEY_NR, List.of(1, 2, 3),
				List.of(4, 5, 6), 7, 8);

		List<ErgebnisPaarung> paarungen = layout.paarungen(BLATT,
				daten(new Object[] { 1.0, "Anna", "Ben", LEER, "Cleo", "Dirk", LEER, LEER, LEER }));

		assertThat(paarungen).singleElement().satisfies(paarung -> {
			assertThat(paarung.teamA()).isEqualTo("Anna / Ben");
			assertThat(paarung.teamB()).isEqualTo("Cleo / Dirk");
		});
		assertThat(layout.leseBereich(9).getAddress()).isEqualTo(RangePosition.from(0, 0, 8, 9).getAddress());
	}

	private static RangeData daten(Object[]... zeilen) {
		return new RangeData(zeilen);
	}
}
