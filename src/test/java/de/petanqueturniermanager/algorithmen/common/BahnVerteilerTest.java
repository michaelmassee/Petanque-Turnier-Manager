package de.petanqueturniermanager.algorithmen.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.random.RandomSource;

class BahnVerteilerTest {

	@AfterEach
	void zufallZuruecksetzen() {
		RandomSource.reset();
	}

	@Test
	void ohneVorrat_fortlaufendAbEins() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.OHNE, 4);

		assertThat(vergabe.bahnen()).containsExactly(1, 2, 3, 4);
		assertThat(vergabe.hatUeberlauf()).isFalse();
	}

	@Test
	void ohneVorrat_ueberspringtGesperrteBahnen() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(0, "1,3"), 8);

		assertThat(vergabe.bahnen()).containsExactly(2, 4, 5, 6, 7, 8, 9, 10);
		assertThat(vergabe.hatUeberlauf()).isFalse();
	}

	@Test
	void zufaellig_ohneVorrat_belegtKeineGesperrteBahn() {
		RandomSource.setSeed(42L);
		var vergabe = BahnVerteiler.zufaellig(BahnVorrat.von(0, "1,3"), 8);

		assertThat(vergabe.bahnen()).containsExactlyInAnyOrder(2, 4, 5, 6, 7, 8, 9, 10);
	}

	@Test
	void issueBeispiel_sechsPartienAufZehnBahnen() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(10, ""), 6);

		assertThat(vergabe.bahnen()).containsExactly(1, 3, 5, 6, 8, 10);
	}

	/** Rückfrage aus Issue #46: 3 Partien auf Bahn 1–10, Bahn 3 gesperrt. */
	@Test
	void dreiPartienAufZehnBahnen_bahnDreiGesperrt_ergibtEinsFuenfZehn() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(10, "3"), 3);

		assertThat(vergabe.bahnen()).containsExactly(1, 5, 10);
	}

	/** Rückfrage aus Issue #46: Erst eine gesperrte Bahn 1 verschiebt die erste Partie auf Bahn 2. */
	@Test
	void dreiPartienAufZehnBahnen_bahnEinsGesperrt_ergibtZweiFuenfZehn() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(10, "1"), 3);

		assertThat(vergabe.bahnen()).containsExactly(2, 5, 10);
	}

	/** Rückfrage aus Issue #46: Im Zufallsmodus nutzt jede Runde dieselben Bahnen, nur anders verteilt. */
	@Test
	void zufaellig_dreiPartienAufZehnBahnen_jedeRundeDieselbenBahnen() {
		RandomSource.setSeed(42L);
		var vorrat = BahnVorrat.von(10, "3");

		for (int runde = 1; runde <= 3; runde++) {
			assertThat(BahnVerteiler.zufaellig(vorrat, 3).bahnen()).containsExactlyInAnyOrder(1, 5, 10);
		}
	}

	@Test
	void spreizung_umgehtGesperrteBahnen() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(10, "3, 8"), 6);

		assertThat(vergabe.bahnen()).hasSize(6).doesNotContain(3, 8).isSorted().doesNotHaveDuplicates();
		assertThat(vergabe.bahnen()).first().isEqualTo(1);
		assertThat(vergabe.bahnen()).last().isEqualTo(10);
	}

	@Test
	void spreizung_einePartie_belegtErsteFreieBahn() {
		assertThat(BahnVerteiler.aufsteigend(BahnVorrat.von(10, "1-2"), 1).bahnen()).containsExactly(3);
	}

	@Test
	void genauSovielePartienWieFreieBahnen_alleFreienBelegt() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(6, "2"), 5);

		assertThat(vergabe.bahnen()).containsExactly(1, 3, 4, 5, 6);
		assertThat(vergabe.hatUeberlauf()).isFalse();
	}

	@Test
	void ueberlauf_nummeriertHinterDerHoechstenBahnWeiter() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(5, "2"), 6);

		assertThat(vergabe.bahnen()).containsExactly(1, 3, 4, 5, 6, 7);
		assertThat(vergabe.anzahlUeberlauf()).isEqualTo(2);
	}

	@Test
	void alleBahnenGesperrt_nurUeberlauf() {
		var vergabe = BahnVerteiler.aufsteigend(BahnVorrat.von(2, "1-2"), 2);

		assertThat(vergabe.bahnen()).containsExactly(3, 4);
		assertThat(vergabe.anzahlUeberlauf()).isEqualTo(2);
	}

	@Test
	void keinePartien_keineBahnen() {
		assertThat(BahnVerteiler.aufsteigend(BahnVorrat.von(10, ""), 0).bahnen()).isEmpty();
	}

	@Test
	void zufaellig_nutztDieselbenBahnenWieAufsteigend() {
		RandomSource.setSeed(42L);
		var vorrat = BahnVorrat.von(15, "4, 11");

		var zufaellig = BahnVerteiler.zufaellig(vorrat, 7);

		assertThat(zufaellig.bahnen()).containsExactlyInAnyOrderElementsOf(
				BahnVerteiler.aufsteigend(vorrat, 7).bahnen());
	}

	@Test
	void zufaellig_ohneVorrat_gleicheZufallsfolgeWieBisherigeVergabe() {
		RandomSource.setSeed(42L);
		var vergabe = BahnVerteiler.zufaellig(BahnVorrat.OHNE, 9);

		RandomSource.setSeed(42L);
		List<Integer> bisher = IntStream.rangeClosed(1, 9).boxed().collect(ArrayList::new, List::add, List::addAll);
		Collections.shuffle(bisher, RandomSource.asJavaRandom());

		assertThat(vergabe.bahnen()).containsExactlyElementsOf(bisher);
	}

	@Test
	void spreizung_istBeiVielenKombinationenEindeutigUndInnerhalbDesVorrats() {
		for (int anzahlBahnen = 1; anzahlBahnen <= 20; anzahlBahnen++) {
			var vorrat = BahnVorrat.von(anzahlBahnen, "2, 7-8");
			for (int partien = 0; partien < vorrat.anzahlFreieBahnen(); partien++) {
				var bahnen = BahnVerteiler.aufsteigend(vorrat, partien).bahnen();
				assertThat(bahnen).hasSize(partien).doesNotHaveDuplicates().isSorted()
						.allMatch(bahn -> vorrat.freieBahnen().contains(bahn));
			}
		}
	}
}
