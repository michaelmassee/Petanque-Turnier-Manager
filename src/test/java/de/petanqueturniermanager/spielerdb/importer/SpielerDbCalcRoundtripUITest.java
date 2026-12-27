/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.SpielerDatensatz;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.export.AllExportFilter;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;
import de.petanqueturniermanager.spielerdb.export.ExportRequest;
import de.petanqueturniermanager.spielerdb.export.SpielerDbCalcExporter;
import de.petanqueturniermanager.spielerdb.export.SpielerDbExportLoader;

/** Mannschaften, Zuordnung, Lieblingsbahnen und Vereinsdaten überstehen Export und Import als ODS-Datei. */
class SpielerDbCalcRoundtripUITest extends BaseCalcUITest {

	private static final EnumSet<ExportEntity> ALLES = EnumSet.of(ExportEntity.SPIELER, ExportEntity.VEREINE,
			ExportEntity.VEREINSDATEN, ExportEntity.LABELS);
	private static final VereinDaten DATEN = new VereinDaten("BFÜ", 0x006699, "Anna Arm", "info@bf.de", "0681123",
			"bf.de", "Weg 1", "06802", "Überherrn");

	@TempDir
	Path tmp;

	private SpielerDbConnection quelle;
	private SpielerDbConnection ziel;

	@BeforeEach
	void oeffneDatenbanken() throws Exception {
		quelle = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
		ziel = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
	}

	@AfterEach
	void schliesseDatenbanken() throws Exception {
		quelle.close();
		ziel.close();
	}

	@Test
	void exportUndImport_uebernehmenMannschaftenUndVereinsdaten() throws Exception {
		int verein = new VereinRepository(quelle).insert("BF Überherrn").nr();
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(quelle);
		int erste = mannschaften.insert(verein, "Überherrn 1").nr();
		mannschaften.speichereLieblingsbahnen(erste, "1-3");
		mannschaften.speichereLieblingsbahnen(mannschaften.insert(verein, "Überherrn 2").nr(), "4");
		VereinDatenRepository daten = new VereinDatenRepository(quelle);
		daten.speichereDaten(verein, DATEN);
		daten.speichereBahnen(verein, new VereinBahnen(24, "3, 7-8"));
		SpielerRepository spieler = new SpielerRepository(quelle);
		spieler.insert(SpielerDatensatz.neu("Volker", "Test", verein, List.of(), "0815").mitMannschaft(erste));
		spieler.insert(SpielerDatensatz.neu("Gast", "Bouler", verein, List.of(), null));

		ImportErgebnis ergebnis = importiere(exportiere(ALLES));

		assertThat(ergebnis.warnungen()).isEmpty();
		assertThat(new SpielerRepository(ziel).findAll())
				.extracting(SpielerMitVerein::vorname, SpielerMitVerein::lizenznr, SpielerMitVerein::mannschaftName)
				.containsExactlyInAnyOrder(tuple("Volker", "0815", "Überherrn 1"), tuple("Gast", null, null));
		int imZiel = new VereinRepository(ziel).findByName("BF Überherrn").orElseThrow().nr();
		assertThat(new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(imZiel))
				.containsOnly(Map.entry("Überherrn 1", "1-3"), Map.entry("Überherrn 2", "4"));
		VereinDatenRepository zielDaten = new VereinDatenRepository(ziel);
		assertThat(zielDaten.findDaten(imZiel)).isEqualTo(DATEN);
		assertThat(zielDaten.findBahnen(imZiel)).isEqualTo(new VereinBahnen(24, "3, 7-8"));
	}

	@Test
	void exportOhneVereine_istWieBisherLesbar() throws Exception {
		new SpielerRepository(quelle).insert(SpielerDatensatz.neu("Volker", "Test", null, List.of(), null));

		ImportErgebnis ergebnis = importiere(exportiere(EnumSet.of(ExportEntity.SPIELER)),
				EnumSet.of(ExportEntity.SPIELER));

		assertThat(ergebnis.spielerEingefuegt()).isEqualTo(1);
		assertThat(ergebnis.warnungen()).isEmpty();
	}

	private Path exportiere(EnumSet<ExportEntity> umfang) throws Exception {
		Path datei = tmp.resolve("export.ods");
		new SpielerDbCalcExporter(starter.getxComponentContext()).export(
				new SpielerDbExportLoader(new SpielerRepository(quelle), new VereinRepository(quelle),
						new LabelRepository(quelle), new VereinsmannschaftRepository(quelle),
						new VereinDatenRepository(quelle)).lade(umfang, null),
				new ExportRequest(SpielerDbDateiFormat.CALC, umfang, new AllExportFilter(), datei));
		return datei;
	}

	private ImportErgebnis importiere(Path datei) throws Exception {
		return importiere(datei, ALLES);
	}

	private ImportErgebnis importiere(Path datei, EnumSet<ExportEntity> umfang) throws Exception {
		ImportRequest request = new ImportRequest(SpielerDbDateiFormat.CALC, umfang, datei,
				ImportModus.AKTUALISIEREN, false);
		ValidierteDaten daten = new SpielerDbImportValidator()
				.validiere(new SpielerDbCalcImportReader(starter.getxComponentContext()).read(request));
		return new SpielerDbImporter(ziel).importiere(daten, request);
	}
}
