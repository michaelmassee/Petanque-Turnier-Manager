/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.export.AllExportFilter;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;
import de.petanqueturniermanager.spielerdb.export.ExportRequest;
import de.petanqueturniermanager.spielerdb.export.SpielerDbExportLoader;
import de.petanqueturniermanager.spielerdb.export.SpielerDbJsonExporter;

/**
 * Vereinsdaten (Darstellung, Kontakt, Bahnen, Logo) überstehen JSON-Export und -Import; der Import bereinigt Vereinsnamen wie jeder andere Schreibpfad.
 */
class SpielerDbVereinsdatenJsonRoundtripTest {

	private static final EnumSet<ExportEntity> ALLES = EnumSet.of(ExportEntity.SPIELER, ExportEntity.VEREINE,
			ExportEntity.LABELS);
	private static final VereinDaten DATEN = new VereinDaten("BFÜ", 0x336699, "Anna Arm", "info@bf.de", "0681 1",
			"bf.de", "Weg 1", "66802", "Überherrn");
	private static final VereinLogo LOGO = new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1, 2, 3, 4 });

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
	void exportUndImport_uebernehmenVereinsdatenUndLogo() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		VereinDatenRepository daten = new VereinDatenRepository(quelle);
		daten.speichereDaten(verein, DATEN);
		daten.speichereBahnen(verein, new VereinBahnen(24, "3, 7-8"));
		daten.speichereLogo(verein, LOGO);

		importiere(exportiere());

		VereinDatensatz importiert = new VereinRepository(ziel).findByName("BF Überherrn").orElseThrow();
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		assertThat(zielDaten.findDaten(importiert.nr())).isEqualTo(DATEN);
		assertThat(zielDaten.findBahnen(importiert.nr())).isEqualTo(new VereinBahnen(24, "3, 7-8"));
		assertThat(zielDaten.findLogo(importiert.nr())).contains(LOGO);
	}

	@Test
	void exportUndImport_uebernehmenLieblingsbahnenDerMannschaften() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(quelle);
		mannschaften.speichereLieblingsbahnen(mannschaften.insert(verein, "Überherrn 1").nr(), "1-3");
		mannschaften.insert(verein, "Überherrn 2");

		importiere(exportiere());

		int imZiel = new VereinRepository(ziel).findByName("BF Überherrn").orElseThrow().nr();
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel))
				.containsExactly(Map.entry("Überherrn 1", "1-3"));
	}

	@Test
	void aktualisieren_entferntInDerQuelleGeloeschteVereinsdaten() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		VereinDatenRepository daten = new VereinDatenRepository(quelle);
		daten.speichereDaten(verein, DATEN);
		daten.speichereBahnen(verein, new VereinBahnen(24, "3"));
		daten.speichereLogo(verein, LOGO);
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(quelle);
		int mannschaft = mannschaften.insert(verein, "Überherrn 1").nr();
		mannschaften.speichereLieblingsbahnen(mannschaft, "1-3");
		importiere(exportiere());

		daten.speichereDaten(verein, VereinDaten.LEER);
		daten.speichereBahnen(verein, VereinBahnen.KEINE);
		daten.loescheLogo(verein);
		mannschaften.speichereLieblingsbahnen(mannschaft, "");
		importiere(exportiere());

		int imZiel = new VereinRepository(ziel).findByName("BF Überherrn").orElseThrow().nr();
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		assertThat(zielDaten.findDaten(imZiel)).isEqualTo(VereinDaten.LEER);
		assertThat(zielDaten.findBahnen(imZiel)).isEqualTo(VereinBahnen.KEINE);
		assertThat(zielDaten.findLogo(imZiel)).isEmpty();
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel)).isEmpty();
	}

	@Test
	void nurNeueUndAlteDatei_lassenVorhandeneVereinsdatenStehen() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 1");
		Path ohneDaten = exportiere();
		int imZiel = new VereinRepository(ziel).insert("BF Überherrn").nr();
		new VereinDatenRepository(ziel).speichereLogo(imZiel, LOGO);
		VereinsmannschaftRepository zielMannschaften = new VereinsmannschaftRepository(ziel);
		zielMannschaften.speichereLieblingsbahnen(zielMannschaften.insert(imZiel, "Überherrn 1").nr(), "1-3");

		importiere(ohneDaten, ImportModus.NUR_NEUE);
		Path alteDatei = tmp.resolve("alt.json");
		Files.writeString(alteDatei, """
				{
				  "meta": {"version": 1, "exportedAt": "2026-12-17T10:00:00Z"},
				  "spieler": [],
				  "vereine": [{"nr": 10, "name": "BF Überherrn"}],
				  "vereinsmannschaften": [{"nr": 1, "vereinNr": 10, "name": "Überherrn 1"}],
				  "labels": [],
				  "spielerLabels": []
				}
				""", StandardCharsets.UTF_8);
		importiere(alteDatei);

		assertThat(new VereinDatenRepository(ziel).findLogo(imZiel)).contains(LOGO);
		assertThat(zielMannschaften.findLieblingsbahnenDesVereins(imZiel))
				.containsExactly(Map.entry("Überherrn 1", "1-3"));
	}

	@Test
	void import_uebergehtNichtLesbareLieblingsbahnen() throws Exception {
		Path datei = tmp.resolve("import.json");
		Files.writeString(datei, """
				{
				  "meta": {"version": 1, "exportedAt": "2026-12-18T10:00:00Z"},
				  "spieler": [],
				  "vereine": [{"nr": 10, "name": "BF Überherrn"}],
				  "vereinsmannschaften": [
				    {"nr": 1, "vereinNr": 10, "name": "Erste", "lieblingsbahnen": "1-3"},
				    {"nr": 2, "vereinNr": 10, "name": "Zweite", "lieblingsbahnen": "a-b"}
				  ],
				  "labels": [],
				  "spielerLabels": []
				}
				""", StandardCharsets.UTF_8);

		importiere(datei);

		int imZiel = new VereinRepository(ziel).findByName("BF Überherrn").orElseThrow().nr();
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel))
				.containsExactly(Map.entry("Erste", "1-3"));
	}

	@Test
	void nurNeue_ueberschreibtVorhandeneVereinsdatenNicht() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		new VereinDatenRepository(quelle).speichereDaten(verein, DATEN);
		Path datei = exportiere();
		int imZiel = new VereinRepository(ziel).insert("BF Überherrn").nr();
		VereinDaten eigene = new VereinDaten("EIG", null, "Eigener", "", "", "", "", "", "");
		new VereinDatenRepository(ziel).speichereDaten(imZiel, eigene);

		importiere(datei, ImportModus.NUR_NEUE);

		assertThat(new VereinDatenRepository(ziel).findDaten(imZiel)).isEqualTo(eigene);
	}

	@Test
	void import_bereinigtVereinsnamen() throws Exception {
		Path datei = tmp.resolve("import.json");
		Files.writeString(datei, """
				{
				  "meta": {"version": 1, "exportedAt": "2026-12-18T10:00:00Z"},
				  "spieler": [],
				  "vereine": [{"nr": 10, "name": "  BF  Überherrn!! "}],
				  "labels": [],
				  "spielerLabels": []
				}
				""", StandardCharsets.UTF_8);

		importiere(datei);

		assertThat(new VereinRepository(ziel).findAll()).extracting(VereinDatensatz::name)
				.containsExactly("BF Überherrn");
	}

	private Path exportiere() throws Exception {
		Path datei = tmp.resolve("export.json");
		new SpielerDbJsonExporter().export(new SpielerDbExportLoader(new SpielerRepository(quelle),
				new VereinRepository(quelle), new LabelRepository(quelle), new VereinsmannschaftRepository(quelle),
				new VereinDatenRepository(quelle)).lade(ALLES, null),
				new ExportRequest(SpielerDbDateiFormat.JSON, ALLES, new AllExportFilter(), datei));
		return datei;
	}

	private void importiere(Path datei) throws Exception {
		importiere(datei, ImportModus.AKTUALISIEREN);
	}

	private void importiere(Path datei, ImportModus modus) throws Exception {
		ImportRequest request = new ImportRequest(SpielerDbDateiFormat.JSON, ALLES, datei, modus, false);
		ValidierteDaten daten = new SpielerDbImportValidator().validiere(new SpielerDbJsonImportReader().read(request));
		new SpielerDbImporter(ziel).importiere(daten, request);
	}
}
