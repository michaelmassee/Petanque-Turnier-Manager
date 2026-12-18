/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/** Ohne im Dokument gemerkte Auswahl belegt der Training-Start den Dialog mit „Mein Verein“ und seiner Vorgabe. */
class TrainingVorgabeMeinVereinTest {

	private SpielerDbConnection conn;

	@BeforeEach
	void setUp() throws Exception {
		conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
	}

	@AfterEach
	void tearDown() throws Exception {
		GlobalProperties.setMeinVereinFuerTest(null);
		conn.close();
	}

	@Test
	void meinVereinMitVorauswahl() throws Exception {
		int verein = new VereinRepository(conn).insert("BF Überherrn").nr();
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(conn);
		int zweite = mannschaften.insert(verein, "Überherrn 2").nr();
		mannschaften.insert(verein, "Überherrn 1");
		mannschaften.setzeVorauswahl(verein, Set.of(zweite));
		GlobalProperties.setMeinVereinFuerTest("bf überherrn");

		assertThat(TrainingBefehle.vorgabeVonMeinVerein(conn))
				.isEqualTo(new TrainingBefehle.Vorgabe(verein, Set.of(zweite)));
	}

	@Test
	void meinVereinOhneVorauswahl_alleMannschaften() throws Exception {
		int verein = new VereinRepository(conn).insert("BF Überherrn").nr();
		GlobalProperties.setMeinVereinFuerTest("BF Überherrn");

		assertThat(TrainingBefehle.vorgabeVonMeinVerein(conn)).isEqualTo(new TrainingBefehle.Vorgabe(verein, Set.of()));
	}

	@Test
	void ohneMeinVerein_keineVorbelegung() {
		GlobalProperties.setMeinVereinFuerTest("");

		assertThat(TrainingBefehle.vorgabeVonMeinVerein(conn)).isEqualTo(new TrainingBefehle.Vorgabe(null, Set.of()));
	}
}
