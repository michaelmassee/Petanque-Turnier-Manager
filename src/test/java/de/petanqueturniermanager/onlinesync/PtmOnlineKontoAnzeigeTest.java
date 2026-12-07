/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;

class PtmOnlineKontoAnzeigeTest {

	private static final String SCHLUESSEL = "ptm_schluessel";
	private static final String SERVER = "https://ptm.example.test";
	private static final PtmOnlineZugang ZUGANG = new PtmOnlineZugang(SCHLUESSEL, SERVER);
	private static final PtmOnlineKonto KONTO = new PtmOnlineKonto("Laptop Turnierleitung", "Anna Adler",
			"anna@example.test");
	private static final PtmOnlineKontoNachweis NACHWEIS = PtmOnlineKontoNachweis.von(ZUGANG, KONTO,
			Instant.parse("2026-12-01T18:30:00Z"));

	@BeforeEach
	void setup() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void ohneSchluesselGetrennt() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(new PtmOnlineZugang(" ", SERVER), true, NACHWEIS);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.status.getrennt")));
	}

	@Test
	void ausgefuellterSchluesselOhneBestaetigungGiltAlsNichtGeprueft() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(ZUGANG, true, null);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.status.nicht_geprueft")));
	}

	@Test
	void bestaetigteAngabenEinesAnderenSchluesselsWerdenNichtAngezeigt() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(new PtmOnlineZugang("ptm_neuer_schluessel", SERVER), true,
				NACHWEIS);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.status.nicht_geprueft")));
	}

	@Test
	void gespeicherteAngabenZumSchluesselMitBestaetigungszeitpunkt() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(ZUGANG, true, NACHWEIS);

		assertThat(anzeige).isEqualTo(mitKonto(I18n.get("ptmonline.optionen.status.bestaetigt", zeitpunkt())));
		assertThat(anzeige.konto()).isEqualTo("Anna Adler (anna@example.test)");
		assertThat(anzeige.schluessel()).isEqualTo("„Laptop Turnierleitung“");
	}

	@Test
	void ohneHakenVerbindungAktivNichtAktivMitGespeichertenAngaben() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(ZUGANG, false, NACHWEIS);

		assertThat(anzeige).isEqualTo(mitKonto(I18n.get("ptmonline.optionen.status.nicht_aktiv", zeitpunkt())));
	}

	@Test
	void bestaetigteAbfrageZeigtNeueAngaben() {
		var anzeige = PtmOnlineKontoAnzeige.nachAbfrage(new PtmOnlineKontoErgebnis.Bestaetigt(NACHWEIS), true, null);

		assertThat(anzeige).isEqualTo(mitKonto(I18n.get("ptmonline.optionen.status.bestaetigt", zeitpunkt())));
	}

	/** Haken während der laufenden Abfrage abgewählt: die verspätete Antwort darf nicht „verbunden“ melden. */
	@Test
	void bestaetigteAbfrageOhneHakenVerbindungAktivZeigtNichtAktiv() {
		var anzeige = PtmOnlineKontoAnzeige.nachAbfrage(new PtmOnlineKontoErgebnis.Bestaetigt(NACHWEIS), false, null);

		assertThat(anzeige).isEqualTo(mitKonto(I18n.get("ptmonline.optionen.status.nicht_aktiv", zeitpunkt())));
	}

	@Test
	void abgelehnterSchluesselVerwirftBisherigeAngaben() {
		var anzeige = PtmOnlineKontoAnzeige.nachAbfrage(new PtmOnlineKontoErgebnis.SchluesselUngueltig("abgelehnt"), true,
				NACHWEIS);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.status.ungueltig")));
	}

	@Test
	void nichtErreichbarBehaeltBisherigeAngabenMitDatum() {
		var anzeige = PtmOnlineKontoAnzeige.nachAbfrage(new PtmOnlineKontoErgebnis.NichtErreichbar("Timeout"), true,
				NACHWEIS);

		assertThat(anzeige).isEqualTo(mitKonto(I18n.get("ptmonline.optionen.status.nicht_erreichbar", zeitpunkt())));
	}

	@Test
	void nichtErreichbarOhneBisherigeAngabenZeigtFehler() {
		var anzeige = PtmOnlineKontoAnzeige.nachAbfrage(new PtmOnlineKontoErgebnis.NichtErreichbar("Timeout"), true, null);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.test.fehler", "Timeout")));
	}

	@Test
	void ohneNamenNurEmailOhneBezeichnungKeineSchluesselzeile() {
		var nachweis = PtmOnlineKontoNachweis.von(ZUGANG, new PtmOnlineKonto(null, " ", "anna@example.test"),
				Instant.EPOCH);

		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(ZUGANG, true, nachweis);

		assertThat(anzeige.konto()).isEqualTo("anna@example.test");
		assertThat(anzeige.schluessel()).isEmpty();
	}

	@Test
	void bestaetigteAngabenEinesAnderenServersWerdenNichtAngezeigt() {
		var anzeige = PtmOnlineKontoAnzeige.gespeicherterStand(
				new PtmOnlineZugang(SCHLUESSEL, "https://anderer.example.test"), true, NACHWEIS);

		assertThat(anzeige).isEqualTo(ohneKonto(I18n.get("ptmonline.optionen.status.nicht_geprueft")));
	}

	@Test
	void fingerabdruckIgnoriertUmgebendeLeerzeichenUndAbschliessendenSchraegstrich() {
		assertThat(NACHWEIS.gehoertZu(new PtmOnlineZugang("  " + SCHLUESSEL + " ", " " + SERVER + "/ "))).isTrue();
		assertThat(NACHWEIS.zugangFingerabdruck()).doesNotContain(SCHLUESSEL).hasSize(64);
	}

	private static String zeitpunkt() {
		return PtmOnlineKontoAnzeige.zeitpunkt(NACHWEIS);
	}

	private static PtmOnlineKontoAnzeige mitKonto(String status) {
		return new PtmOnlineKontoAnzeige("Anna Adler (anna@example.test)", "„Laptop Turnierleitung“", status);
	}

	private static PtmOnlineKontoAnzeige ohneKonto(String status) {
		return new PtmOnlineKontoAnzeige("", "", status);
	}
}
