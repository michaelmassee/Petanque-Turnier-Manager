/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.model.TeamPaarung;

class AnwurfSpalteTest {

	private static final List<TeamPaarung> PAARUNGEN = List.of(new TeamPaarung(1, 2), new TeamPaarung(3, 4),
			new TeamPaarung(5));

	@AfterEach
	void resetRandom() {
		RandomSource.reset();
	}

	@Test
	void ohneAuslosungBleibtJedeBegegnungLeer() {
		assertThat(AnwurfSpalte.wuerfle(PAARUNGEN, false)).containsExactly("", "", "");
	}

	@Test
	void ohneAuslosungWirdNichtGewuerfelt() {
		RandomSource.setSeed(42L);
		AnwurfSpalte.wuerfle(PAARUNGEN, false);
		int naechsteZahl = RandomSource.nextInt(1000);

		RandomSource.setSeed(42L);
		assertThat(RandomSource.nextInt(1000)).as("Zufallsfolge der Auslosung unverändert").isEqualTo(naechsteZahl);
	}

	@Test
	void jedeBegegnungBekommtAOderBDasFreilosKeinen() {
		List<String> anwurf = AnwurfSpalte.wuerfle(PAARUNGEN, true);

		assertThat(anwurf.subList(0, 2)).allMatch(kennung -> kennung.equals("A") || kennung.equals("B"));
		assertThat(anwurf.get(2)).as("Freilos").isEmpty();
	}

	@Test
	void gleicherSeedGleicherAnwurf() {
		RandomSource.setSeed(7L);
		List<String> erster = AnwurfSpalte.wuerfle(PAARUNGEN, true);
		RandomSource.setSeed(7L);

		assertThat(AnwurfSpalte.wuerfle(PAARUNGEN, true)).isEqualTo(erster);
	}

	@Test
	void beideSeitenKommenEtwaGleichOftVor() {
		RandomSource.setSeed(1L);
		List<TeamPaarung> viele = IntStream.range(0, 1000).mapToObj(nr -> new TeamPaarung(2 * nr + 1, 2 * nr + 2))
				.toList();

		long anzahlA = AnwurfSpalte.wuerfle(viele, true).stream().filter("A"::equals).count();

		assertThat(anzahlA).isBetween(400L, 600L);
	}
}
