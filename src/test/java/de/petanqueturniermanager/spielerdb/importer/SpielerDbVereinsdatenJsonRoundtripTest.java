/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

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
 * Vereinsdaten (Darstellung, Kontakt, Bahnen, Logo) und die Vorauswahl der Mannschaften überstehen JSON-Export und
 * -Import; der Import bereinigt Vereinsnamen wie jeder andere Schreibpfad.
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
	void exportUndImport_uebernehmenVereinsdatenLogoUndVorauswahl() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(quelle);
		int erste = mannschaften.insert(verein, "Überherrn 1").nr();
		mannschaften.insert(verein, "Überherrn 2");
		mannschaften.setzeVorauswahl(verein, Set.of(erste));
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
		VereinsmannschaftRepository zielMannschaften = new VereinsmannschaftRepository(ziel);
		int ersteImZiel = zielMannschaften.findByVerein(importiert.nr()).stream()
				.filter(m -> m.name().equals("Überherrn 1")).findFirst().orElseThrow().nr();
		assertThat(zielMannschaften.findVorauswahl(importiert.nr())).containsExactly(ersteImZiel);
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
