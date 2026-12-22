/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class MaximalePaarungTest {

	@Test
	void ohneTeilnehmerOderErwuenschtePaareLeer() {
		assertThat(MaximalePaarung.paare(0, (a, b) -> true)).isEmpty();
		assertThat(MaximalePaarung.paare(1, (a, b) -> true)).isEmpty();
		assertThat(MaximalePaarung.paare(4, (a, b) -> false)).isEmpty();
	}

	@Test
	void ungeradeAnzahlEinerBleibtUebrig() {
		assertThat(MaximalePaarung.paare(3, (a, b) -> true)).containsExactly(new int[] { 0, 1 });
	}

	/** Verglichen mit dem Durchprobieren aller Möglichkeiten. */
	@Test
	void groesstmoeglicheZahlErwuenschterPaare() {
		Random random = new Random(42);
		for (int fall = 0; fall < 500; fall++) {
			int anzahl = random.nextInt(10);
			boolean[][] erwuenscht = new boolean[anzahl][anzahl];
			for (int a = 0; a < anzahl; a++) {
				for (int b = a + 1; b < anzahl; b++) {
					erwuenscht[a][b] = random.nextInt(3) == 0;
					erwuenscht[b][a] = erwuenscht[a][b];
				}
			}

			List<int[]> paare = MaximalePaarung.paare(anzahl, (a, b) -> erwuenscht[a][b]);

			Set<Integer> vergeben = new HashSet<>();
			assertThat(paare).allSatisfy(paar -> {
				assertThat(erwuenscht[paar[0]][paar[1]]).isTrue();
				assertThat(vergeben.add(paar[0]) && vergeben.add(paar[1])).as("jeder höchstens einmal").isTrue();
			});
			assertThat(paare).as("Fall %d", fall).hasSize(maximum(erwuenscht, 0));
		}
	}

	private static int maximum(boolean[][] erwuenscht, int vergeben) {
		int frei = 0;
		while (frei < erwuenscht.length && (vergeben & 1 << frei) != 0) {
			frei++;
		}
		if (frei == erwuenscht.length) {
			return 0;
		}
		int bestes = maximum(erwuenscht, vergeben | 1 << frei);
		for (int b = frei + 1; b < erwuenscht.length; b++) {
			if ((vergeben & 1 << b) == 0 && erwuenscht[frei][b]) {
				bestes = Math.max(bestes, 1 + maximum(erwuenscht, vergeben | 1 << frei | 1 << b));
			}
		}
		return bestes;
	}
}
