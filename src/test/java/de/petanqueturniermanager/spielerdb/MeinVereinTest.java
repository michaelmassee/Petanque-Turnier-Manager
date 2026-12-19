/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MeinVereinTest {

	private SpielerDbConnection conn;
	private VereinRepository repo;

	@BeforeEach
	void setUp() throws Exception {
		conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
		repo = new VereinRepository(conn);
	}

	@AfterEach
	void tearDown() throws Exception {
		conn.close();
	}

	@Test
	void vorhandenerVerein_wirdInSchreibweiseDerDbGefundenNichtAngelegt() throws Exception {
		VereinDatensatz vorhanden = repo.insert("BF Überherrn");

		var abgleich = MeinVerein.stelleSicher(repo, "  bf   überherrn ");

		assertThat(abgleich).hasValue(new MeinVerein.Abgleich(vorhanden, false));
		assertThat(repo.findAll()).hasSize(1);
	}

	@Test
	void unbereinigtGespeicherterAltname_wirdWiedererkanntNichtNeuAngelegt() throws Exception {
		int altNr = fuegeUnbereinigtEin("Boule  Club");

		var abgleich = MeinVerein.stelleSicher(repo, "Boule Club");

		assertThat(abgleich).hasValueSatisfying(a -> {
			assertThat(a.angelegt()).isFalse();
			assertThat(a.verein().nr()).isEqualTo(altNr);
		});
		assertThat(MeinVerein.finde(repo, "boule club")).map(VereinDatensatz::nr).hasValue(altNr);
		assertThat(repo.findAll()).hasSize(1);
	}

	@Test
	void fehlenderVerein_wirdBereinigtAngelegt() throws Exception {
		var abgleich = MeinVerein.stelleSicher(repo, " BF\tÜberherrn!! ");

		assertThat(abgleich).hasValueSatisfying(a -> {
			assertThat(a.angelegt()).isTrue();
			assertThat(a.verein().name()).isEqualTo("BF Überherrn");
		});
		assertThat(MeinVerein.stelleSicher(repo, "BF Überherrn")).as("beim zweiten Mal vorhanden")
				.hasValueSatisfying(a -> assertThat(a.angelegt()).isFalse());
	}

	@Test
	void leererNameNachBereinigung_ergibtNichtsUndLegtNichtsAn() throws Exception {
		assertThat(MeinVerein.stelleSicher(repo, " ?! ")).isEmpty();
		assertThat(MeinVerein.finde(repo, "")).isEmpty();
		assertThat(repo.findAll()).isEmpty();
	}

	@Test
	void finde_legtNichtsAn() throws Exception {
		assertThat(MeinVerein.finde(repo, "BC Linden")).isEmpty();
		assertThat(repo.findAll()).isEmpty();
	}

	@Test
	void bezeichnet_unterscheidetVereineMitGleicherBereinigterForm() throws Exception {
		VereinDatensatz ohneDoppelpunkt = repo.insert("Boule-Club West");
		VereinDatensatz mitDoppelpunkt = new VereinDatensatz(fuegeUnbereinigtEin("Boule-Club: West"),
				"Boule-Club: West");

		assertThat(MeinVerein.bezeichnet(repo, "Boule-Club: West", mitDoppelpunkt)).isTrue();
		assertThat(MeinVerein.bezeichnet(repo, "Boule-Club: West", ohneDoppelpunkt)).isFalse();
		assertThat(MeinVerein.bezeichnet(repo, "Boule-Club West", ohneDoppelpunkt)).isTrue();
		assertThat(MeinVerein.bezeichnet(repo, "Boule-Club West", mitDoppelpunkt)).isFalse();
		assertThat(MeinVerein.bezeichnet(repo, "", ohneDoppelpunkt)).as("kein Mein Verein eingestellt").isFalse();
	}

	/** Altbestand vor der Namensbereinigung: direkt per SQL, weil {@link VereinRepository#insert} bereinigt. */
	private int fuegeUnbereinigtEin(String name) throws Exception {
		try (PreparedStatement ps = conn.getConnection().prepareStatement("INSERT INTO VEREIN (NAME) VALUES (?)",
				Statement.RETURN_GENERATED_KEYS)) {
			ps.setString(1, name);
			ps.executeUpdate();
			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getInt(1);
			}
		}
	}
}
