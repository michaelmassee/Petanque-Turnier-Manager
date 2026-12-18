/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VereinDatenRepositoryTest {

	private SpielerDbConnection conn;
	private VereinDatenRepository repo;
	private int verein;

	@BeforeEach
	void setUp() throws Exception {
		conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
		repo = new VereinDatenRepository(conn);
		verein = new VereinRepository(conn).insert("BF Überherrn").nr();
	}

	@AfterEach
	void tearDown() throws Exception {
		conn.close();
	}

	@Test
	void ohneEintrag_leereDatenKeineBahnenKeinLogo() throws Exception {
		assertThat(repo.findDaten(verein)).isEqualTo(VereinDaten.LEER);
		assertThat(repo.findBahnen(verein)).isEqualTo(VereinBahnen.KEINE);
		assertThat(repo.findLogo(verein)).isEmpty();
	}

	@Test
	void datenUndBahnenWerdenUnabhaengigGespeichert() throws Exception {
		VereinDaten daten = new VereinDaten("BFÜ", 0x336699, "Anna Arm", "info@bf.de", "0681 1", "bf.de",
				"Weg 1", "66802", "Überherrn");
		repo.speichereBahnen(verein, new VereinBahnen(24, "3, 7-8"));
		repo.speichereDaten(verein, daten);

		assertThat(repo.findDaten(verein)).isEqualTo(daten);
		assertThat(repo.findBahnen(verein)).as("Daten speichern lässt die Bahnen stehen")
				.isEqualTo(new VereinBahnen(24, "3, 7-8"));

		repo.speichereBahnen(verein, new VereinBahnen(10, ""));
		assertThat(repo.findDaten(verein)).as("Bahnen speichern lässt die Daten stehen").isEqualTo(daten);
		assertThat(repo.findAlle()).containsExactly(
				new VereinDatenRepository.Eintrag(verein, daten, new VereinBahnen(10, "")));
	}

	@Test
	void ohneFarbe_bleibtNull() throws Exception {
		repo.speichereDaten(verein, new VereinDaten("", null, "", "", "", "", "", "", ""));
		assertThat(repo.findDaten(verein).farbe()).isNull();
	}

	@Test
	void logoSpeichernErsetzenLoeschen() throws Exception {
		VereinLogo erstes = new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1, 2, 3 });
		VereinLogo zweites = new VereinLogo(VereinLogo.MIME_JPEG, new byte[] { 4, 5 });
		repo.speichereLogo(verein, erstes);
		repo.speichereLogo(verein, zweites);

		assertThat(repo.findLogo(verein)).contains(zweites);
		assertThat(repo.findAlleLogos()).containsExactly(new VereinDatenRepository.LogoEintrag(verein, zweites));

		repo.loescheLogo(verein);
		assertThat(repo.findLogo(verein)).isEmpty();
	}

	@Test
	void vereinLoeschen_entferntDatenUndLogo() throws Exception {
		repo.speichereDaten(verein, new VereinDaten("BF", null, "", "", "", "", "", "", ""));
		repo.speichereLogo(verein, new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1 }));

		new VereinRepository(conn).delete(verein);

		assertThat(repo.findAlle()).isEmpty();
		assertThat(repo.findAlleLogos()).isEmpty();
	}
}
