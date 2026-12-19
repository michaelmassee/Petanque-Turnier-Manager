/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.SpielerDatensatz;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.export.AllExportFilter;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;
import de.petanqueturniermanager.spielerdb.export.ExportRequest;
import de.petanqueturniermanager.spielerdb.export.SpielerDbExportLoader;
import de.petanqueturniermanager.spielerdb.export.SpielerDbJsonExporter;

/** Vereinsmannschaften überstehen JSON-Export und -Import; ältere Dateien ohne Mannschaften bleiben lesbar. */
class SpielerDbMannschaftenJsonRoundtripTest {

    private static final EnumSet<ExportEntity> ALLES =
            EnumSet.of(ExportEntity.SPIELER, ExportEntity.VEREINE, ExportEntity.LABELS);

    @TempDir
    Path tmp;

    private SpielerDbConnection quelle;
    private SpielerDbConnection ziel;

    @BeforeEach
    void setUp() throws Exception {
        quelle = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
        ziel = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
    }

    @AfterEach
    void tearDown() throws Exception {
        quelle.close();
        ziel.close();
    }

    @Test
    void exportUndImport_uebernehmenMannschaftenUndZuordnung() throws Exception {
        int verein = new VereinRepository(quelle).insert("Boulefreunde Überherrn").nr();
        int erste = new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 1").nr();
        new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 2");
        SpielerRepository spieler = new SpielerRepository(quelle);
        spieler.insert(SpielerDatensatz.neu("Volker", "Test", verein, List.of(), null).mitMannschaft(erste));
        spieler.insert(SpielerDatensatz.neu("Gast", "Bouler", verein, List.of(), null));

        Path datei = tmp.resolve("export.json");
        new SpielerDbJsonExporter().export(new SpielerDbExportLoader(spieler, new VereinRepository(quelle),
                new LabelRepository(quelle), new VereinsmannschaftRepository(quelle),
                new VereinDatenRepository(quelle)).lade(ALLES, null),
                new ExportRequest(SpielerDbDateiFormat.JSON, ALLES, new AllExportFilter(), datei));

        ImportErgebnis ergebnis = importiere(datei);

        assertThat(ergebnis.mannschaftenEingefuegt()).isEqualTo(2);
        assertThat(ergebnis.mannschaftZuordnungen()).isEqualTo(1);
        assertThat(new VereinsmannschaftRepository(ziel).findAll()).extracting(VereinsmannschaftDatensatz::name)
                .containsExactly("Überherrn 1", "Überherrn 2");
        assertThat(new SpielerRepository(ziel).findAll())
                .extracting(SpielerMitVerein::vorname, SpielerMitVerein::mannschaftName)
                .containsExactlyInAnyOrder(tuple("Volker", "Überherrn 1"),
                        tuple("Gast", null));
    }

    @Test
    void aktualisieren_uebernimmtEntfernteZuordnung() throws Exception {
        int verein = new VereinRepository(quelle).insert("Boulefreunde Überherrn").nr();
        int mannschaft = new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 1").nr();
        SpielerRepository spieler = new SpielerRepository(quelle);
        SpielerDatensatz volker = spieler.insert(
                SpielerDatensatz.neu("Volker", "Test", verein, List.of(), null).mitMannschaft(mannschaft));
        importiere(exportiereQuelle());
        assertThat(new SpielerRepository(ziel).findAll()).extracting(SpielerMitVerein::mannschaftName)
                .containsExactly("Überherrn 1");

        spieler.update(volker.mitMannschaft(null));
        importiere(exportiereQuelle());

        assertThat(new SpielerRepository(ziel).findAll()).extracting(SpielerMitVerein::mannschaftName)
                .containsOnlyNulls();
    }

    @Test
    void alteDateiOhneMannschaften_laesstBestehendeZuordnungStehen() throws Exception {
        importiere(schreibe(dateiMitMannschaftNr("7")));

        importiere(schreibe("""
                {
                  "meta": {"version": 1, "exportedAt": "2026-05-07T10:00:00Z"},
                  "spieler": [{"nr": 1, "vorname": "Volker", "nachname": "Test", "vereinNr": 10}],
                  "vereine": [{"nr": 10, "name": "Boulefreunde Überherrn"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """));

        assertThat(new SpielerRepository(ziel).findAll()).extracting(SpielerMitVerein::mannschaftName)
                .containsExactly("Überherrn 1");
    }

    @Test
    void nurNeue_laesstBestehendeZuordnungStehen() throws Exception {
        Path mit = schreibe(dateiMitMannschaftNr("7"));
        importiere(mit);

        Path ohne = schreibe(dateiMitMannschaftNr("null"));
        ImportRequest request = new ImportRequest(SpielerDbDateiFormat.JSON, ALLES, ohne, ImportModus.NUR_NEUE, false);
        new SpielerDbImporter(ziel).importiere(
                new SpielerDbImportValidator().validiere(new SpielerDbJsonImportReader().read(request)), request);

        assertThat(new SpielerRepository(ziel).findAll()).extracting(SpielerMitVerein::mannschaftName)
                .containsExactly("Überherrn 1");
    }

    @Test
    void aktualisieren_erkenntUnbereinigtGespeichertenVerein() throws Exception {
        try (var ps = ziel.getConnection().prepareStatement("INSERT INTO VEREIN (NAME) VALUES ('Boule  Club')")) {
            ps.executeUpdate();
        }
        Path datei = schreibe("""
                {
                  "meta": {"version": 1, "exportedAt": "2026-12-17T10:00:00Z"},
                  "spieler": [],
                  "vereine": [{"nr": 10, "name": "Boule Club"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """);

        ImportErgebnis ergebnis = importiere(datei);

        assertThat(ergebnis.vereineEingefuegt()).isZero();
        assertThat(new VereinRepository(ziel).findAll()).extracting(v -> v.name()).containsExactly("Boule Club");
    }

    @Test
    void erneuterImport_legtNichtsDoppeltAn() throws Exception {
        Path datei = schreibe("""
                {
                  "meta": {"version": 1, "exportedAt": "2026-12-17T10:00:00Z"},
                  "spieler": [{"nr": 1, "vorname": "Volker", "nachname": "Test", "vereinNr": 10, "mannschaftNr": 7}],
                  "vereine": [{"nr": 10, "name": "Boulefreunde Überherrn"}],
                  "vereinsmannschaften": [{"nr": 7, "vereinNr": 10, "name": "Überherrn 1"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """);

        importiere(datei);
        ImportErgebnis zweiter = importiere(datei);

        assertThat(zweiter.mannschaftenEingefuegt()).isZero();
        assertThat(new VereinsmannschaftRepository(ziel).findAll()).hasSize(1);
    }

    @Test
    void alteDateiOhneMannschaften_wirdImportiert() throws Exception {
        Path datei = schreibe("""
                {
                  "meta": {"version": 1, "exportedAt": "2026-05-07T10:00:00Z"},
                  "spieler": [{"nr": 1, "vorname": "Hans", "nachname": "Müller", "vereinNr": 10}],
                  "vereine": [{"nr": 10, "name": "BC Linden"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """);

        ImportErgebnis ergebnis = importiere(datei);

        assertThat(ergebnis.spielerEingefuegt()).isEqualTo(1);
        assertThat(ergebnis.mannschaftenEingefuegt()).isZero();
        assertThat(ergebnis.warnungen()).isEmpty();
    }

    @Test
    void mannschaftMitUnbekanntemVerein_wirdMitWarnungUebersprungen() throws Exception {
        Path datei = schreibe("""
                {
                  "meta": {"version": 1, "exportedAt": "2026-12-17T10:00:00Z"},
                  "spieler": [{"nr": 1, "vorname": "Volker", "nachname": "Test", "vereinNr": 10, "mannschaftNr": 7}],
                  "vereine": [{"nr": 10, "name": "Boulefreunde Überherrn"}],
                  "vereinsmannschaften": [{"nr": 7, "vereinNr": 99, "name": "Irgendwo 1"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """);

        ImportErgebnis ergebnis = importiere(datei);

        assertThat(ergebnis.mannschaftenEingefuegt()).isZero();
        assertThat(ergebnis.spielerEingefuegt()).isEqualTo(1);
        assertThat(ergebnis.warnungen()).hasSize(2);
    }

    private Path exportiereQuelle() throws Exception {
        Path datei = tmp.resolve("export.json");
        new SpielerDbJsonExporter().export(new SpielerDbExportLoader(new SpielerRepository(quelle),
                new VereinRepository(quelle), new LabelRepository(quelle), new VereinsmannschaftRepository(quelle),
                new VereinDatenRepository(quelle)).lade(ALLES, null),
                new ExportRequest(SpielerDbDateiFormat.JSON, ALLES, new AllExportFilter(), datei));
        return datei;
    }

    private static String dateiMitMannschaftNr(String mannschaftNr) {
        return """
                {
                  "meta": {"version": 1, "exportedAt": "2026-12-17T10:00:00Z"},
                  "spieler": [{"nr": 1, "vorname": "Volker", "nachname": "Test", "vereinNr": 10, "mannschaftNr": %s}],
                  "vereine": [{"nr": 10, "name": "Boulefreunde Überherrn"}],
                  "vereinsmannschaften": [{"nr": 7, "vereinNr": 10, "name": "Überherrn 1"}],
                  "labels": [],
                  "spielerLabels": []
                }
                """.formatted(mannschaftNr);
    }

    private Path schreibe(String json) throws Exception {
        Path datei = tmp.resolve("import.json");
        Files.writeString(datei, json, StandardCharsets.UTF_8);
        return datei;
    }

    private ImportErgebnis importiere(Path datei) throws Exception {
        ImportRequest request = new ImportRequest(SpielerDbDateiFormat.JSON, ALLES, datei,
                ImportModus.AKTUALISIEREN, false);
        ValidierteDaten daten = new SpielerDbImportValidator().validiere(new SpielerDbJsonImportReader().read(request));
        return new SpielerDbImporter(ziel).importiere(daten, request);
    }
}
