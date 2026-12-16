/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.meldeliste.NrZellFormel;
import de.petanqueturniermanager.training.TrainingMannschaftenPlan.Zeile;

class TrainingMannschaftenPlanTest {

	private static final String GAST = "Gast";
	private static final String UUID_A = "aaaaaaaa-0000-0000-0000-000000000001";
	private static final String UUID_B = "bbbbbbbb-0000-0000-0000-000000000002";
	private static final String ERSTE_NEUE_UUID = "00000000-0000-0000-0000-000000000001";
	private static final Zeile GAST_ZEILE = new Zeile("", 0, GAST);

	@Test
	void leeresBlattBekommtGastZeile() {
		var ergebnis = berechne(List.of());

		assertThat(ergebnis.zeilen()).containsExactly(GAST_ZEILE);
		assertThat(ergebnis.geaendert()).isTrue();
		assertThat(ergebnis.mannschaften()).isEmpty();
	}

	@Test
	void neueMannschaftBekommtNaechsteNummerUndUuid() {
		var ergebnis = berechne(List.of(GAST_ZEILE, zeile(UUID_A, 3, "1. Mannschaft"), new Zeile("", 0, "Neu")));

		assertThat(ergebnis.mannschaften()).extracting(TrainingMannschaft::nr, TrainingMannschaft::name)
				.containsExactly(tuple(3, "1. Mannschaft"),
						tuple(4, "Neu"));
		assertThat(ergebnis.mannschaften().get(0).uuid()).isEqualTo(UUID_A);
		assertThat(ergebnis.mannschaften().get(1).uuid()).isEqualTo(ERSTE_NEUE_UUID);
		assertThat(ergebnis.geaendert()).isTrue();
	}

	@Test
	void unveraenderteListeWirdNichtGeschrieben() {
		var ergebnis = berechne(List.of(GAST_ZEILE, zeile(UUID_A, 1, "1. Mannschaft")));

		assertThat(ergebnis.geaendert()).isFalse();
	}

	@Test
	void mannschaftInDerGastZeileRuecktMitUuidAnsEnde() {
		var ergebnis = berechne(List.of(zeile(UUID_A, 1, "1. Mannschaft"), zeile(UUID_B, 2, "2. Mannschaft"),
				new Zeile("", 0, "")));

		assertThat(ergebnis.zeilen()).first().isEqualTo(GAST_ZEILE);
		assertThat(ergebnis.mannschaften()).extracting(TrainingMannschaft::uuid).containsExactly(UUID_B, UUID_A);
	}

	@Test
	void kopierteUuidWirdNeuVergeben() {
		var ergebnis = berechne(List.of(GAST_ZEILE, zeile(UUID_A, 1, "A"), zeile(UUID_A, 1, "B")));

		assertThat(ergebnis.mannschaften()).extracting(TrainingMannschaft::uuid).containsExactly(UUID_A, ERSTE_NEUE_UUID);
	}

	@Test
	void nrOhneNamenWirdGeleert() {
		var ergebnis = berechne(List.of(GAST_ZEILE, zeile(UUID_A, 1, "")));

		assertThat(ergebnis.zeilen().get(1)).isEqualTo(new Zeile("", 0, ""));
		assertThat(ergebnis.mannschaften()).isEmpty();
	}

	@Test
	void doppelterNameWirdGemeldetUndNichtsGeaendert() {
		List<Zeile> gelesen = List.of(GAST_ZEILE, zeile(UUID_A, 1, "Herren"), new Zeile("", 0, " herren "));

		var ergebnis = berechne(gelesen);

		assertThat(ergebnis.doppelterName()).contains("herren");
		assertThat(ergebnis.geaendert()).isFalse();
	}

	@Test
	void gastInWeitererZeileIstDoppelt() {
		var ergebnis = berechne(List.of(GAST_ZEILE, new Zeile("", 0, "gast")));

		assertThat(ergebnis.doppelterName()).contains("gast");
	}

	private static TrainingMannschaftenPlan.Ergebnis berechne(List<Zeile> gelesen) {
		return TrainingMannschaftenPlan.berechne(gelesen, GAST, zaehlendeUuids());
	}

	private static Zeile zeile(String uuid, int nr, String name) {
		return new Zeile("=" + NrZellFormel.team(uuid).formel(nr), nr, name);
	}

	private static Supplier<String> zaehlendeUuids() {
		List<String> vergeben = new ArrayList<>();
		return () -> {
			vergeben.add("00000000-0000-0000-0000-%012d".formatted(vergeben.size() + 1));
			return vergeben.get(vergeben.size() - 1);
		};
	}
}
