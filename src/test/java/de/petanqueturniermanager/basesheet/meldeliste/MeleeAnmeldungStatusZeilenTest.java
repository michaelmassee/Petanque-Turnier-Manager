/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class MeleeAnmeldungStatusZeilenTest {

	@BeforeEach
	void setUp() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void statusTextNenntTurniersystemUndMeleeTeamWahl() {
		String text = MeleeAnmeldungStatusZeilen.statusText(TurnierSystem.SCHWEIZER,
				MeleeTeamWahl.OHNE_FREILOS_DOUBLETTEN);

		assertThat(text).isEqualTo("Turniersystem: Schweizer   |   Mêlée-Teams: Ohne Freilos, Doubletten bevorzugt");
	}

	@Test
	void zaehlerFormelZaehltVierWerteUeberDenGanzenDatenbereich() {
		String formel = MeleeAnmeldungStatusZeilen.zaehlerFormel();

		assertThat(formel).startsWith("=\"Angemeldet \"&SUMPRODUCT(");
		assertThat(formel.split("SUMPRODUCT\\(", -1)).hasSize(5);
		assertThat(formel).contains(I18n.get("melee.anmeldung.zaehler.eingecheckt"),
				I18n.get("melee.anmeldung.zaehler.uebernommen"), I18n.get("melee.anmeldung.zaehler.offen"));
		// Daten ab Zeile 4 (ERSTE_DATEN_ZEILE = 3, 0-basiert) über MAX_ANZ_ANMELDUNGEN Zeilen
		assertThat(formel).contains("$B$4:$B$1002", "$C$4:$C$1002", "$E$4:$E$1002", "$F$4:$F$1002");
	}

	@Test
	void offenHeisstEingechecktUndNichtUebernommen() {
		String formel = MeleeAnmeldungStatusZeilen.zaehlerFormel();
		String offen = formel.substring(formel.lastIndexOf("SUMPRODUCT("));

		assertThat(offen).contains("(LEN(TRIM($E$4:$E$1002))>0)").contains("(LEN(TRIM($F$4:$F$1002))=0)");
	}
}
