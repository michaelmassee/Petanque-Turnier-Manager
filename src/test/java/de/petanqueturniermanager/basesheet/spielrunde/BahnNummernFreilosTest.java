/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.algorithmen.common.BahnVorrat;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamPaarung;

/**
 * Bahnspalte einer Spielrunde: Freilos-Paarungen belegen keine Bahn (ihre Zelle bleibt leer), Durchgänge belegen die
 * Bahnen neu, und der Bahnvorrat spreizt die Partien über das Gelände.
 */
class BahnNummernFreilosTest {

	@AfterEach
	void resetRandom() {
		RandomSource.reset();
	}

	@Test
	void freilosIndizesFindetPaarungenOhneTeamB() {
		List<TeamPaarung> paarungen = List.of(new TeamPaarung(Team.from(1), Team.from(2)),
				new TeamPaarung(Team.from(3), Team.from(4)), new TeamPaarung(Team.from(5)));

		assertThat(SpielrundeHelper.freilosIndizes(paarungen)).containsExactly(2);
	}

	@Test
	void fortlaufendeNummernUeberspringenFreilos() {
		assertThat(werte(SpielrundeSpielbahn.N, 4, ganzeRunde(BahnVorrat.OHNE, Set.of(3)))).containsExactly(1, 2, 3, "");
	}

	@Test
	void fortlaufendeNummernOhneFreilosUnveraendert() {
		assertThat(werte(SpielrundeSpielbahn.N, 3, ganzeRunde(BahnVorrat.OHNE, Set.of()))).containsExactly(1, 2, 3);
	}

	@Test
	void zufaelligeNummernUeberspringenFreilos() {
		RandomSource.setSeed(42L);

		List<Object> werte = werte(SpielrundeSpielbahn.R, 5, ganzeRunde(BahnVorrat.OHNE, Set.of(4)));

		assertThat(werte).hasSize(5).endsWith("");
		assertThat(werte.subList(0, 4)).containsExactlyInAnyOrder(1, 2, 3, 4);
	}

	@Test
	void laufendeNummerBeginntJeDurchgangNeuUndUeberspringtFreilos() {
		var belegung = new BahnBelegung(BahnVorrat.OHNE, List.of(3, 3), Set.of(5));

		assertThat(werte(SpielrundeSpielbahn.X, 6, belegung)).containsExactly(1, 2, 3, 1, 2, "");
	}

	@Test
	void leereSpalteBleibtLeer() {
		assertThat(werte(SpielrundeSpielbahn.L, 3, ganzeRunde(BahnVorrat.von(10, ""), Set.of())))
				.containsExactly("", "", "");
	}

	@Test
	void bahnvorratSpreiztUndUmgehtGesperrteBahnen() {
		var spalte = BahnSpaltenRechner.berechne(SpielrundeSpielbahn.N, 3,
				ganzeRunde(BahnVorrat.von(9, "5"), Set.of()));

		assertThat(werte(spalte.daten())).containsExactly(1, 4, 9);
		assertThat(spalte.anzahlUeberlauf()).isZero();
		assertThat(spalte.groessteNummer()).isEqualTo(9);
	}

	@Test
	void bahnvorratJeDurchgangNeuBelegtUndLetzterDurchgangGespreizt() {
		var belegung = new BahnBelegung(BahnVorrat.von(4, ""), List.of(4, 2), Set.of());

		assertThat(werte(SpielrundeSpielbahn.N, 6, belegung)).containsExactly(1, 2, 3, 4, 1, 4);
	}

	@Test
	void zuWenigeBahnenMeldenUeberlauf() {
		var spalte = BahnSpaltenRechner.berechne(SpielrundeSpielbahn.N, 4,
				ganzeRunde(BahnVorrat.von(3, "2"), Set.of()));

		assertThat(werte(spalte.daten())).containsExactly(1, 3, 4, 5);
		assertThat(spalte.anzahlUeberlauf()).isEqualTo(2);
	}

	private static BahnBelegung ganzeRunde(BahnVorrat vorrat, Set<Integer> freilos) {
		return BahnBelegung.ganzeRunde(vorrat, freilos);
	}

	private static List<Object> werte(SpielrundeSpielbahn modus, int anzPaarungen, BahnBelegung belegung) {
		return werte(BahnSpaltenRechner.berechne(modus, anzPaarungen, belegung).daten());
	}

	private static List<Object> werte(RangeData daten) {
		return daten.stream().map(row -> row.get(0).getData()).toList();
	}
}
