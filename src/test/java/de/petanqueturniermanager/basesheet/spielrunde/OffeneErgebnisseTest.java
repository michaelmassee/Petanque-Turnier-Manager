/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.spielrunde.OffeneErgebnisse.Mangel;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;

/** Bewertung der Paarungen vor der nächsten Runde und Text der Fehlermeldung. */
class OffeneErgebnisseTest {

	private static final CellData LEER = new CellData("");

	@BeforeEach
	void deutscheTexte() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void alleErgebnisseGueltig_istVollstaendig() {
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(List.of(paarung("Nr. 1", zahl(13), zahl(7)),
				paarung("Nr. 2", zahl(0), zahl(13))));

		assertThat(offene.sindVollstaendig()).isTrue();
		assertThat(offene.eintraege()).isEmpty();
	}

	@Test
	void fehlendeSeite_nullNull_undText_fehlen() {
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(List.of(paarung("Nr. 1", zahl(13), LEER),
				paarung("Nr. 2", zahl(0), zahl(0)), paarung("Nr. 3", new CellData("x"), zahl(13))));

		assertThat(offene.eintraege()).extracting(OffeneErgebnisse.Eintrag::mangel)
				.containsExactly(Mangel.FEHLT, Mangel.FEHLT, Mangel.FEHLT);
	}

	@Test
	void gleichstand_istOffen() {
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(List.of(paarung("Nr. 1", zahl(7), zahl(7))));

		assertThat(offene.eintraege()).extracting(OffeneErgebnisse.Eintrag::mangel)
				.containsExactly(Mangel.GLEICHSTAND);
	}

	@Test
	void meldungstext_nenntAnzahlBlattBezeichnungTeamsUndGrund() {
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(
				List.of(paarung("Nr. 4", zahl(13), LEER), paarung("", zahl(9), zahl(9))));

		String text = offene.meldungstext();

		assertThat(text).startsWith("Für 2 Spiel(e) liegt noch kein gültiges Ergebnis vor:")
				.contains("Spielrunde 1, Nr. 4: Team A – Team B (fehlt)")
				.contains("Spielrunde 1: Team A – Team B (Gleichstand)")
				.endsWith("Bitte zuerst alle Ergebnisse eintragen.");
	}

	@Test
	void meldungstext_fuehrtHoechstensZehnAufUndNenntRest() {
		List<ErgebnisPaarung> paarungen = IntStream.rangeClosed(1, 13)
				.mapToObj(nr -> paarung("Nr. " + nr, LEER, LEER)).toList();

		String text = OffeneErgebnisse.pruefe(paarungen).meldungstext();

		assertThat(text).startsWith("Für 13 Spiel(e)").contains("Nr. 10:").doesNotContain("Nr. 11:")
				.contains("… und 3 weitere");
	}

	private static ErgebnisPaarung paarung(String bezeichnung, CellData ergebnisA, CellData ergebnisB) {
		return new ErgebnisPaarung("Spielrunde 1", bezeichnung, "Team A", "Team B", ergebnisA, ergebnisB);
	}

	private static CellData zahl(double wert) {
		return new CellData(wert);
	}
}
