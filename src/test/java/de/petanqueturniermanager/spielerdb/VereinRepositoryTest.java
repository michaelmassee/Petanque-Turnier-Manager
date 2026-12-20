package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.VereinRepository.DuplikatException;
import de.petanqueturniermanager.spielerdb.VereinRepository.InBenutzungException;

class VereinRepositoryTest {

    private SpielerDbConnection conn;
    private VereinRepository repo;
    private SpielerRepository spielerRepo;

    @BeforeEach
    void setUp() throws Exception {
        // Jeder DriverManager.getConnection auf jdbc:sqlite::memory: liefert
        // eine eigene, isolierte In-Memory-DB.
        conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
        repo = new VereinRepository(conn);
        spielerRepo = new SpielerRepository(conn);
    }

    @AfterEach
    void tearDown() throws Exception {
        conn.close();
    }

    @Test
    void insertUndFindByName_caseInsensitiv() throws Exception {
        VereinDatensatz angelegt = repo.insert("BC Linden");
        assertThat(angelegt.nr()).isNotNull();
        assertThat(angelegt.name()).isEqualTo("BC Linden");

        assertThat(repo.findByName("bc linden")).isPresent()
                .get().extracting(VereinDatensatz::nr).isEqualTo(angelegt.nr());
        assertThat(repo.findByName("  BC LINDEN  ")).isPresent();
    }

    @Test
    void findByName_gespeicherterWortlautHatVorrangVorBereinigterForm() throws Exception {
        VereinDatensatz ohneDoppelpunkt = repo.insert("Boule-Club West");
        int mitDoppelpunkt = fuegeUnbereinigtEin("Boule-Club: West");

        assertThat(repo.findByName("Boule-Club: West")).map(VereinDatensatz::nr).hasValue(mitDoppelpunkt);
        assertThat(repo.findByName(" boule-club: west ")).map(VereinDatensatz::nr).hasValue(mitDoppelpunkt);
        assertThat(repo.findByName("Boule-Club West")).map(VereinDatensatz::nr).hasValue(ohneDoppelpunkt.nr());
        assertThat(MeinVerein.finde(repo, "Boule-Club: West")).map(VereinDatensatz::nr).hasValue(mitDoppelpunkt);
    }

    @Test
    void lizenzAendern_behaeltVereinUndMannschaftBeiAehnlichemNamen() throws Exception {
        repo.insert("Boule-Club West");
        int verein = fuegeUnbereinigtEin("Boule-Club: West");
        int mannschaft = new VereinsmannschaftRepository(conn).insert(verein, "West 1").nr();
        SpielerDatensatz spieler = spielerRepo.insert(
                SpielerDatensatz.neu("Volker", "Test", verein, List.of(), null).mitMannschaft(mannschaft));

        // wie der Erfassen-Dialog: Verein über den angezeigten Namen auflösen, Mannschaft nur bei passendem Verein
        int aufgeloest = repo.findByName("Boule-Club: West").orElseThrow().nr();
        spielerRepo.update(new SpielerDatensatz(spieler.nr(), "Volker", "Test", aufgeloest, List.of(),
                "L-123", aufgeloest == verein ? mannschaft : null));

        SpielerMitVerein gelesen = spielerRepo.findAll().getFirst();
        assertThat(gelesen.vereinNr()).isEqualTo(verein);
        assertThat(gelesen.mannschaftNr()).isEqualTo(mannschaft);
    }

    @Test
    void waehle_bereinigterWortlautHatVorrangVorBereinigtemAltnamen() throws Exception {
        int altname = fuegeUnbereinigtEin("Boule  Club");
        VereinDatensatz bereinigt = repo.insert("Boule Club");
        List<VereinDatensatz> liste = repo.findAll();

        // wie die Optionsseite „Mein Verein“ (Liste) und der Speicherpfad (DB): beide denselben Verein
        assertThat(VereinRepository.waehle(liste, "Boule Club!")).map(VereinDatensatz::nr).hasValue(bereinigt.nr());
        assertThat(repo.findByName("Boule Club!")).map(VereinDatensatz::nr).hasValue(bereinigt.nr());
        assertThat(VereinRepository.waehle(liste, "Boule  Club")).map(VereinDatensatz::nr).hasValue(altname);
        assertThat(repo.findByName("Boule  Club")).map(VereinDatensatz::nr).hasValue(altname);
    }

    /** Altbestand vor der Namensbereinigung: direkt per SQL, weil {@link VereinRepository#insert} bereinigt. */
    private int fuegeUnbereinigtEin(String name) throws Exception {
        try (PreparedStatement ps = conn.getConnection().prepareStatement(
                "INSERT INTO VEREIN (NAME) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    @Test
    void insert_trimmtNamen() throws Exception {
        VereinDatensatz v = repo.insert("  BC Linden  ");
        assertThat(v.name()).isEqualTo("BC Linden");
    }

    @Test
    void insertUndUpdate_bereinigenNamen() throws Exception {
        VereinDatensatz v = repo.insert(" BC\u00a0 Linden #1 ");
        assertThat(v.name()).isEqualTo("BC Linden 1");

        repo.update(v.nr(), "BC  Linden\tSüd?");
        assertThat(repo.findById(v.nr())).get().extracting(VereinDatensatz::name).isEqualTo("BC Linden Süd");
    }

    @Test
    void findByName_findetUeberBereinigtenNamen() throws Exception {
        repo.insert("BC Linden");
        assertThat(repo.findByName("bc   LINDEN!")).isPresent();
    }

    @Test
    void insert_bereinigtDoppelt_wirftDuplikatException() throws Exception {
        repo.insert("BC Linden");
        assertThatThrownBy(() -> repo.insert("BC  Linden?")).isInstanceOf(DuplikatException.class);
    }

        @Test
    void insert_duplikatWirftDuplikatException() throws Exception {
        repo.insert("BC Linden");
        assertThatThrownBy(() -> repo.insert("BC Linden"))
                .isInstanceOf(DuplikatException.class);
    }

    @Test
    void insert_leererName_wirft() {
        assertThatThrownBy(() -> repo.insert("   "))
                .isInstanceOf(SpielerDbException.class);
    }

    @Test
    void update_aendertNamen() throws Exception {
        VereinDatensatz v = repo.insert("Alt");
        repo.update(v.nr(), "Neu");
        assertThat(repo.findById(v.nr())).get().extracting(VereinDatensatz::name).isEqualTo("Neu");
    }

    @Test
    void delete_ohneSpieler_funktioniert() throws Exception {
        VereinDatensatz v = repo.insert("Temp");
        repo.delete(v.nr());
        assertThat(repo.findById(v.nr())).isEmpty();
    }

    @Test
    void delete_mitSpielern_wirftInBenutzungException() throws Exception {
        VereinDatensatz v = repo.insert("BC Linden");
        spielerRepo.insert(SpielerDatensatz.neu("Max", "Mustermann", v.nr(), null, null));

        assertThatThrownBy(() -> repo.delete(v.nr()))
                .isInstanceOf(InBenutzungException.class);
        assertThat(repo.findById(v.nr())).isPresent();
    }

    @Test
    void countSpieler_zaehltZuordnungen() throws Exception {
        VereinDatensatz v = repo.insert("BC Linden");
        assertThat(repo.countSpieler(v.nr())).isZero();
        spielerRepo.insert(SpielerDatensatz.neu("A", "X", v.nr(), null, null));
        spielerRepo.insert(SpielerDatensatz.neu("B", "Y", v.nr(), null, null));
        assertThat(repo.countSpieler(v.nr())).isEqualTo(2);
    }

    @Test
    void findAll_alphabetisch() throws Exception {
        repo.insert("zeta");
        repo.insert("alpha");
        repo.insert("Mike");
        assertThat(repo.findAll()).extracting(VereinDatensatz::name)
                .containsExactly("alpha", "Mike", "zeta");
    }

    @Test
    void findByName_unbekannt_liefertEmpty() throws Exception {
        assertThat(repo.findByName("Unbekannt")).isEmpty();
    }

    @Test
    void findById_unbekannt_liefertEmpty() throws Exception {
        assertThat(repo.findById(999)).isEmpty();
    }

    @Test
    void update_leererName_wirft() throws Exception {
        VereinDatensatz v = repo.insert("Alt");
        assertThatThrownBy(() -> repo.update(v.nr(), "   "))
                .isInstanceOf(SpielerDbException.class);
    }

    @Test
    void update_unbekannteNr_wirft() {
        assertThatThrownBy(() -> repo.update(999, "Neu"))
                .isInstanceOf(SpielerDbException.class);
    }

    @Test
    void update_aufBereitsVorhandenenNamen_wirftDuplikatException() throws Exception {
        repo.insert("BC Linden");
        VereinDatensatz zweiter = repo.insert("SC Musterstadt");
        assertThatThrownBy(() -> repo.update(zweiter.nr(), "BC Linden"))
                .isInstanceOf(DuplikatException.class);
    }

    @Test
    void delete_unbekannteNr_wirft() {
        assertThatThrownBy(() -> repo.delete(999))
                .isInstanceOf(SpielerDbException.class);
    }
}
