/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.spielerdb.SpielerRepository.MannschaftFremderVereinException;
import de.petanqueturniermanager.spielerdb.VereinRepository.InBenutzungException;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository.DuplikatException;

/** Vereinsmannschaften und ihre Spieler-Zuordnung (1:n, nur eigener Verein) auf einer In-Memory-DB. */
class VereinsmannschaftRepositoryTest {

    private SpielerDbConnection conn;
    private VereinsmannschaftRepository repo;
    private VereinRepository vereinRepo;
    private SpielerRepository spielerRepo;
    private int ueberherrn;
    private int saarlouis;

    @BeforeEach
    void setUp() throws Exception {
        conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
        repo = new VereinsmannschaftRepository(conn);
        vereinRepo = new VereinRepository(conn);
        spielerRepo = new SpielerRepository(conn);
        ueberherrn = vereinRepo.insert("Boulefreunde Überherrn").nr();
        saarlouis = vereinRepo.insert("BC Saarlouis").nr();
    }

    @AfterEach
    void tearDown() throws Exception {
        conn.close();
    }

    @Test
    void insertUndFindByVerein_sortiertNachName() throws Exception {
        repo.insert(ueberherrn, "  Überherrn 2 ");
        repo.insert(ueberherrn, "Überherrn 1");
        repo.insert(saarlouis, "Saarlouis 1");

        assertThat(repo.findByVerein(ueberherrn)).extracting(VereinsmannschaftDatensatz::name)
                .containsExactly("Überherrn 1", "Überherrn 2");
        assertThat(repo.findAll()).extracting(VereinsmannschaftDatensatz::name)
                .as("sortiert nach Verein, dann Mannschaft")
                .containsExactly("Saarlouis 1", "Überherrn 1", "Überherrn 2");
    }

    @Test
    void gleicherNameImSelbenVerein_istDuplikat_inAnderemVereinErlaubt() throws Exception {
        repo.insert(ueberherrn, "Erste");

        assertThatThrownBy(() -> repo.insert(ueberherrn, "ERSTE")).isInstanceOf(DuplikatException.class);
        assertThat(repo.insert(saarlouis, "Erste").nr()).isNotNull();
    }

    @Test
    void umbenennen_aufVorhandenenNamen_istDuplikat() throws Exception {
        repo.insert(ueberherrn, "Erste");
        int zweite = repo.insert(ueberherrn, "Zweite").nr();

        assertThatThrownBy(() -> repo.update(zweite, "erste")).isInstanceOf(DuplikatException.class);
        repo.update(zweite, "Dritte");
        assertThat(repo.findById(zweite)).get().extracting(VereinsmannschaftDatensatz::name).isEqualTo("Dritte");
    }

    @Test
    void lieblingsbahnen_speichernAendernLoeschenUndMitDerMannschaftWeg() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int zweite = repo.insert(ueberherrn, "Überherrn 2").nr();
        int fremde = repo.insert(saarlouis, "Saarlouis 1").nr();
        assertThat(repo.findLieblingsbahnen(erste)).isEmpty();

        repo.speichereLieblingsbahnen(erste, " 1-3 ");
        repo.speichereLieblingsbahnen(zweite, "4, 5");
        repo.speichereLieblingsbahnen(fremde, "9");
        repo.speichereLieblingsbahnen(zweite, "6");

        assertThat(repo.findLieblingsbahnen(erste)).isEqualTo("1-3");
        assertThat(repo.findLieblingsbahnenDesVereins(ueberherrn))
                .containsExactly(Map.entry("Überherrn 1", "1-3"), Map.entry("Überherrn 2", "6"));
        assertThat(repo.findAlleLieblingsbahnen()).hasSize(3);

        repo.speichereLieblingsbahnen(zweite, "  ");
        repo.delete(erste);
        assertThat(repo.findLieblingsbahnenDesVereins(ueberherrn)).isEmpty();
        assertThat(repo.findAlleLieblingsbahnen()).containsExactly(new MannschaftsBahnen(fremde, "9"));
    }

    @Test
    void spielerMitMannschaft_wirdMitNamenGeladen() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int nr = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste)).nr();

        SpielerMitVerein geladen = spielerRepo.findById(nr).orElseThrow();
        assertThat(geladen.mannschaftNr()).isEqualTo(erste);
        assertThat(geladen.mannschaftName()).isEqualTo("Überherrn 1");
        assertThat(spielerRepo.findByMannschaft(erste)).extracting(SpielerMitVerein::nr).containsExactly(nr);
        assertThat(repo.countSpieler(erste)).isEqualTo(1);
    }

    @Test
    void mannschaftAusFremdemVerein_wirdAbgelehnt() throws Exception {
        int fremde = repo.insert(saarlouis, "Saarlouis 1").nr();

        assertThatThrownBy(() -> spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(fremde)))
                .isInstanceOf(MannschaftFremderVereinException.class);
        assertThatThrownBy(() -> spielerRepo.insert(spieler("Ohne", null).mitMannschaft(fremde)))
                .as("Spieler ohne Verein").isInstanceOf(MannschaftFremderVereinException.class);
        assertThat(spielerRepo.findAll()).as("nichts halb geschrieben").isEmpty();
    }

    @Test
    void vereinswechsel_loestZuordnung() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        SpielerDatensatz angelegt = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste));

        spielerRepo.update(new SpielerDatensatz(angelegt.nr(), "Volker", "Test", saarlouis, List.of(), null, null));

        assertThat(spielerRepo.findById(angelegt.nr()).orElseThrow().mannschaftNr()).isNull();
    }

    @Test
    void vereinswechsel_auchOhneRepository_loestZuordnungPerTrigger() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int nr = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste)).nr();

        try (var st = conn.getConnection().createStatement()) {
            st.executeUpdate("UPDATE SPIELER SET VEREIN_NR = " + saarlouis + " WHERE NR = " + nr);
        }

        assertThat(spielerRepo.findById(nr).orElseThrow().mannschaftNr()).isNull();
    }

    @Test
    void updateOhneVereinswechsel_behaeltOderErsetztMannschaft() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int zweite = repo.insert(ueberherrn, "Überherrn 2").nr();
        SpielerDatensatz angelegt = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste));

        spielerRepo.update(angelegt.mitMannschaft(zweite));

        assertThat(spielerRepo.findById(angelegt.nr()).orElseThrow().mannschaftName()).isEqualTo("Überherrn 2");
    }

    @Test
    void mannschaftLoeschen_entferntNurZuordnungen() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int nr = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste)).nr();

        repo.delete(erste);

        SpielerMitVerein spieler = spielerRepo.findById(nr).orElseThrow();
        assertThat(spieler.mannschaftNr()).isNull();
        assertThat(spieler.vereinNr()).isEqualTo(ueberherrn);
    }

    @Test
    void spielerLoeschen_entferntZuordnung() throws Exception {
        int erste = repo.insert(ueberherrn, "Überherrn 1").nr();
        int nr = spielerRepo.insert(spieler("Volker", ueberherrn).mitMannschaft(erste)).nr();

        spielerRepo.delete(nr);

        assertThat(repo.countSpieler(erste)).isZero();
    }

    @Test
    void vereinMitMannschaften_istNichtLoeschbar() throws Exception {
        repo.insert(saarlouis, "Saarlouis 1");

        assertThat(vereinRepo.countMannschaften(saarlouis)).isEqualTo(1);
        assertThatThrownBy(() -> vereinRepo.delete(saarlouis)).isInstanceOf(InBenutzungException.class);
    }

    private static SpielerDatensatz spieler(String vorname, Integer vereinNr) {
        return SpielerDatensatz.neu(vorname, "Test", vereinNr, List.of(), null);
    }
}
