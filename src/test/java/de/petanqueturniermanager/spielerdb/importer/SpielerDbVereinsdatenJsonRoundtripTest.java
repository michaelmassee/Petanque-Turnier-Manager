/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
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
			ExportEntity.VEREINSDATEN, ExportEntity.LABELS);
	private static final EnumSet<ExportEntity> OHNE_VEREINSDATEN = EnumSet.of(ExportEntity.SPIELER,
			ExportEntity.VEREINE, ExportEntity.LABELS);
	private static final VereinDaten DATEN = new VereinDaten("BFÜ", 0x336699, "Anna Arm", "info@bf.de", "0681 1",
			"bf.de", "Weg 1", "66802", "Überherrn");
	private static final VereinDaten EIGENE = new VereinDaten("EIG", null, "Eigener", "", "", "", "", "", "");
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
	void exportOhneVereinsdaten_laesstSieImZielStehenUndGleichtLieblingsbahnenAb() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		new VereinDatenRepository(quelle).speichereDaten(verein, DATEN);
		new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 1");
		int imZiel = zielMitEigenenVereinsdaten();

		importiere(exportiere(OHNE_VEREINSDATEN));

		pruefeEigeneVereinsdatenUnveraendert(imZiel);
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel))
				.as("in der Quelle leer").isEmpty();
	}

	@Test
	void importOhneVereinsdaten_laesstSieImZielStehenUndGleichtLieblingsbahnenAb() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		new VereinDatenRepository(quelle).speichereDaten(verein, DATEN);
		new VereinsmannschaftRepository(quelle).insert(verein, "Überherrn 1");
		int imZiel = zielMitEigenenVereinsdaten();

		importiere(exportiere(), ImportModus.AKTUALISIEREN, OHNE_VEREINSDATEN);

		pruefeEigeneVereinsdatenUnveraendert(imZiel);
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel)).isEmpty();
	}

	private int zielMitEigenenVereinsdaten() throws Exception {
		int imZiel = new VereinRepository(ziel).insert("BF Überherrn").nr();
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		zielDaten.speichereDaten(imZiel, EIGENE);
		zielDaten.speichereLogo(imZiel, LOGO);
		VereinsmannschaftRepository zielMannschaften = new VereinsmannschaftRepository(ziel);
		zielMannschaften.speichereLieblingsbahnen(zielMannschaften.insert(imZiel, "Überherrn 1").nr(), "1-3");
		return imZiel;
	}

	private void pruefeEigeneVereinsdatenUnveraendert(int imZiel) throws Exception {
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		assertThat(zielDaten.findDaten(imZiel)).isEqualTo(EIGENE);
		assertThat(zielDaten.findLogo(imZiel)).contains(LOGO);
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
	void aktualisieren_laesstBeiUngueltigemLogoUndUnlesbarenBahnenDenBestandStehen() throws Exception {
		VereinRepository zielVereine = new VereinRepository(ziel);
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		VereinsmannschaftRepository zielMannschaften = new VereinsmannschaftRepository(ziel);
		int falschesFormat = zielVereine.insert("BF Überherrn").nr();
		int kaputtesBase64 = zielVereine.insert("BC Linden").nr();
		zielDaten.speichereLogo(falschesFormat, LOGO);
		zielDaten.speichereLogo(kaputtesBase64, LOGO);
		zielMannschaften.speichereLieblingsbahnen(zielMannschaften.insert(falschesFormat, "Überherrn 1").nr(), "1-3");
		Path datei = tmp.resolve("import.json");
		Files.writeString(datei, """
				{
				  "meta": {"version": 1, "exportedAt": "2026-12-19T10:00:00Z"},
				  "spieler": [],
				  "vereine": [{"nr": 10, "name": "BF Überherrn"}, {"nr": 11, "name": "BC Linden"}],
				  "vereinsmannschaften": [{"nr": 1, "vereinNr": 10, "name": "Überherrn 1", "lieblingsbahnen": "a-b"}],
				  "vereinsdaten": [
				    {"vereinNr": 10, "logo": {"mimeTyp": "image/gif", "daten": "AQIDBA=="}},
				    {"vereinNr": 11, "logo": {"mimeTyp": "image/png", "daten": "kein Base64!"}}
				  ],
				  "labels": [],
				  "spielerLabels": []
				}
				""", StandardCharsets.UTF_8);

		importiere(datei);

		assertThat(zielDaten.findLogo(falschesFormat)).as("ungültiges Format übersprungen").contains(LOGO);
		assertThat(zielDaten.findLogo(kaputtesBase64)).as("unlesbares Logo übersprungen").contains(LOGO);
		assertThat(zielMannschaften.findLieblingsbahnenDesVereins(falschesFormat))
				.containsExactly(Map.entry("Überherrn 1", "1-3"));
	}

	@Test
	void aktualisieren_benenntNichtAufDenNamenEinesAnderenVereinsUm() throws Exception {
		VereinRepository zielVereine = new VereinRepository(ziel);
		int ohneDoppelpunkt = zielVereine.insert("Boule-Club West").nr();
		int mitDoppelpunkt = fuegeUnbereinigtEin("Boule-Club: West");
		Path datei = tmp.resolve("import.json");
		Files.writeString(datei, """
				{
				  "meta": {"version": 1, "exportedAt": "2026-12-19T10:00:00Z"},
				  "spieler": [{"nr": 1, "vorname": "Anna", "nachname": "Arm", "vereinNr": 10}],
				  "vereine": [{"nr": 10, "name": "Boule-Club: West"}],
				  "labels": [],
				  "spielerLabels": []
				}
				""", StandardCharsets.UTF_8);

		importiere(datei);

		assertThat(zielVereine.findById(mitDoppelpunkt)).map(VereinDatensatz::name).hasValue("Boule-Club: West");
		assertThat(zielVereine.findById(ohneDoppelpunkt)).map(VereinDatensatz::name).hasValue("Boule-Club West");
		assertThat(zielVereine.countSpieler(mitDoppelpunkt)).as("Spieler beim gemeinten Verein").isEqualTo(1);
	}

	@Test
	void nurNeue_ueberschreibtVorhandeneVereinsdatenNicht() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		new VereinDatenRepository(quelle).speichereDaten(verein, DATEN);
		Path datei = exportiere();
		int imZiel = new VereinRepository(ziel).insert("BF Überherrn").nr();
		new VereinDatenRepository(ziel).speichereDaten(imZiel, EIGENE);

		importiere(datei, ImportModus.NUR_NEUE);

		assertThat(new VereinDatenRepository(ziel).findDaten(imZiel)).isEqualTo(EIGENE);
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

	/** Altbestand vor der Namensbereinigung: direkt per SQL, weil {@link VereinRepository#insert} bereinigt. */
	private int fuegeUnbereinigtEin(String name) throws Exception {
		try (PreparedStatement ps = ziel.getConnection().prepareStatement("INSERT INTO VEREIN (NAME) VALUES (?)",
				Statement.RETURN_GENERATED_KEYS)) {
			ps.setString(1, name);
			ps.executeUpdate();
			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getInt(1);
			}
		}
	}

	private Path exportiere() throws Exception {
		return exportiere(ALLES);
	}

	private Path exportiere(EnumSet<ExportEntity> umfang) throws Exception {
		Path datei = tmp.resolve("export.json");
		new SpielerDbJsonExporter().export(new SpielerDbExportLoader(new SpielerRepository(quelle),
				new VereinRepository(quelle), new LabelRepository(quelle), new VereinsmannschaftRepository(quelle),
				new VereinDatenRepository(quelle)).lade(umfang, null),
				new ExportRequest(SpielerDbDateiFormat.JSON, umfang, new AllExportFilter(), datei));
		return datei;
	}

	private void importiere(Path datei) throws Exception {
		importiere(datei, ImportModus.AKTUALISIEREN);
	}

	private void importiere(Path datei, ImportModus modus) throws Exception {
		importiere(datei, modus, ALLES);
	}

	private void importiere(Path datei, ImportModus modus, EnumSet<ExportEntity> umfang) throws Exception {
		ImportRequest request = new ImportRequest(SpielerDbDateiFormat.JSON, umfang, datei, modus, false);
		ValidierteDaten daten = new SpielerDbImportValidator().validiere(new SpielerDbJsonImportReader().read(request));
		new SpielerDbImporter(ziel).importiere(daten, request);
	}
}
