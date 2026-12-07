package de.petanqueturniermanager.algorithmen.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BahnSperrlisteTest {

	@Test
	void leer_keineSperre() {
		assertThat(BahnSperrliste.parse(null)).isEmpty();
		assertThat(BahnSperrliste.parse("  ")).isEmpty();
	}

	@Test
	void einzelneBahnenUndBereiche() {
		assertThat(BahnSperrliste.parse("4, 11, 20-22")).containsExactly(4, 11, 20, 21, 22);
	}

	@Test
	void trennerUndLeerraumUmBindestrich() {
		assertThat(BahnSperrliste.parse("3;5 7 ,, 9 - 10")).containsExactly(3, 5, 7, 9, 10);
	}

	@Test
	void doppelteEintraegeWerdenZusammengefasst() {
		assertThat(BahnSperrliste.parse("2, 1-3, 2")).containsExactly(1, 2, 3);
	}

	@Test
	void ungueltigerEintrag_nenntDenEintrag() {
		assertThatThrownBy(() -> BahnSperrliste.parse("4, A3, 5"))
				.isInstanceOfSatisfying(BahnSperrlisteException.class,
						e -> assertThat(e.getUngueltigerEintrag()).isEqualTo("A3"));
	}

	@Test
	void ungueltig_nullUndUmgekehrterBereich() {
		assertThat(BahnSperrliste.istGueltig("0")).isFalse();
		assertThat(BahnSperrliste.istGueltig("5-3")).isFalse();
		assertThat(BahnSperrliste.istGueltig("-3")).isFalse();
		assertThat(BahnSperrliste.istGueltig("1-3, 8")).isTrue();
	}

	@Test
	void bahnVorrat_freieBahnenOhneGesperrteUndIgnoriertSperrenUeberAnzahl() {
		var vorrat = BahnVorrat.von(6, "2, 5, 40");

		assertThat(vorrat.freieBahnen()).containsExactly(1, 3, 4, 6);
		assertThat(vorrat.anzahlFreieBahnen()).isEqualTo(4);
	}

	@Test
	void bahnVorrat_nullOderNegativIstInaktiv() {
		assertThat(BahnVorrat.von(0, "3").istAktiv()).isFalse();
		assertThat(BahnVorrat.von(-2, "").istAktiv()).isFalse();
		assertThat(BahnVorrat.OHNE.freieBahnen()).isEmpty();
	}
}
