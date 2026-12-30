/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat.Blatt;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;

/** Auswertung der Calc-Blätter ohne LibreOffice, jeweils bis zum Ergebnis in der Datenbank. */
class CalcRohdatenLeserTest {

	private static final EnumSet<ExportEntity> UMFANG = EnumSet.of(ExportEntity.SPIELER, ExportEntity.VEREINE,
			ExportEntity.VEREINSDATEN);
	private static final VereinLogo LOGO = new VereinLogo(VereinLogo.MIME_PNG, new byte[] { 1, 2, 3 });
	private static final String VEREIN = "BF Überherrn";

	private final TestQuelle quelle = new TestQuelle();
	private SpielerDbConnection ziel;

	@BeforeEach
	void setUp() throws Exception {
		I18n.initFuerTest(Locale.GERMAN);
		ziel = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
	}

	@AfterEach
	void tearDown() throws Exception {
		ziel.close();
	}

	@Test
	void nummern_ordnenMannschaftUndLieblingsbahnenZu() throws Exception {
		quelle.blatt(SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT, "1|Volker|Test|10|egal|L1|7|egal",
				"2|Gast|Bouler|10|egal|||");
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.MANNSCHAFTEN, "7|Überherrn 1|10|egal|1-3", "8|Überherrn 2|10|egal|");

		ImportErgebnis ergebnis = importiere();

		assertThat(ergebnis.warnungen()).isEmpty();
		assertThat(ergebnis.mannschaftenEingefuegt()).isEqualTo(2);
		assertThat(mannschaftJeSpieler()).containsExactlyInAnyOrder(tuple("Volker", "Überherrn 1"),
				tuple("Gast", null));
		assertThat(lieblingsbahnen()).containsExactly(Map.entry("Überherrn 1", "1-3"));
	}

	@Test
	void zeilenOhneNummern_werdenUeberDieNamenZugeordnet() throws Exception {
		quelle.blatt(SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT, "1|Volker|Test|10|" + VEREIN + "||7|Überherrn 1",
				"|Neu|Spieler||bf überherrn|||überherrn 2", "|Anna|Linden||BC Linden|||Erste");
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN, "|BC Linden");
		quelle.blatt(SpielerDbCalcFormat.MANNSCHAFTEN, "7|Überherrn 1|10||", "|Überherrn 2||" + VEREIN + "|4, 5",
				"|Erste||BC Linden|", "|Erste||" + VEREIN + "|");

		ImportErgebnis ergebnis = importiere();

		assertThat(ergebnis.warnungen()).isEmpty();
		assertThat(ergebnis.vereineEingefuegt()).isEqualTo(2);
		assertThat(ergebnis.mannschaftenEingefuegt()).isEqualTo(4);
		assertThat(new SpielerRepository(ziel).findAll())
				.extracting(SpielerMitVerein::vorname, SpielerMitVerein::vereinName, SpielerMitVerein::mannschaftName)
				.containsExactlyInAnyOrder(tuple("Volker", VEREIN, "Überherrn 1"),
						tuple("Neu", VEREIN, "Überherrn 2"), tuple("Anna", "BC Linden", "Erste"));
		assertThat(lieblingsbahnen()).containsExactly(Map.entry("Überherrn 2", "4, 5"));
	}

	@Test
	void unbekannteMannschaft_warntUndLaesstDieZuordnungStehen() throws Exception {
		importiereVolkerInUeberherrn1();
		quelle.blatt(SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT, "1|Volker|Test|10||||Überhern 1");

		ImportErgebnis ergebnis = importiere();

		assertThat(ergebnis.warnungen()).extracting(ImportWarnung::text).singleElement().asString()
				.contains("Volker Test", "Überhern 1");
		assertThat(mannschaftJeSpieler()).containsExactly(tuple("Volker", "Überherrn 1"));
		assertThat(new VereinsmannschaftRepository(ziel).findAll()).as("Tippfehler legt keine Mannschaft an")
				.hasSize(1);
	}

	@Test
	void leereAngaben_loeschenNurBeimAktualisieren() throws Exception {
		importiereVolkerInUeberherrn1();
		quelle.blatt(SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT, "1|Volker|Test|10||||");
		quelle.blatt(SpielerDbCalcFormat.MANNSCHAFTEN, "7|Überherrn 1|10||");

		importiere(UMFANG, ImportModus.NUR_NEUE);
		assertThat(mannschaftJeSpieler()).containsExactly(tuple("Volker", "Überherrn 1"));
		assertThat(lieblingsbahnen()).isNotEmpty();

		importiere();
		assertThat(mannschaftJeSpieler()).containsExactly(tuple("Volker", null));
		assertThat(lieblingsbahnen()).isEmpty();
	}

	@Test
	void aeltereDatei_laesstMannschaftenUndVereinsdatenUnveraendert() throws Exception {
		importiereVolkerInUeberherrn1();
		VereinDaten daten = new VereinDaten("BFÜ", null, "", "", "", "", "", "", "");
		new VereinDatenRepository(ziel).speichereDaten(vereinNr(), daten);
		quelle.leeren();
		quelle.blatt(SpielerDbCalcFormat.SPIELER, "1|Volker|Test|10|" + VEREIN + "|");
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);

		ImportErgebnis ergebnis = importiere();

		assertThat(ergebnis.warnungen()).isEmpty();
		assertThat(mannschaftJeSpieler()).containsExactly(tuple("Volker", "Überherrn 1"));
		assertThat(lieblingsbahnen()).containsExactly(Map.entry("Überherrn 1", "1-3"));
		assertThat(new VereinDatenRepository(ziel).findDaten(vereinNr())).isEqualTo(daten);
	}

	@Test
	void vereinsdaten_werdenUebernommenUndDasLogoBleibt() throws Exception {
		int verein = new VereinRepository(ziel).insert(VEREIN).nr();
		new VereinDatenRepository(ziel).speichereLogo(verein, LOGO);
		quelle.blatt(SpielerDbCalcFormat.SPIELER);
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.VEREINSDATEN,
				"|" + VEREIN + "|BFÜ|#0a6699|Anna Arm|info@bf.de|0681 1|bf.de|Weg 1|06802|Ort|24|3, 7-8");

		importiere();

		VereinDatenRepository daten = new VereinDatenRepository(ziel);
		assertThat(daten.findDaten(verein)).isEqualTo(new VereinDaten("BFÜ", 0x0A6699, "Anna Arm", "info@bf.de",
				"0681 1", "bf.de", "Weg 1", "06802", "Ort"));
		assertThat(daten.findBahnen(verein)).isEqualTo(new VereinBahnen(24, "3, 7-8"));
		assertThat(daten.findLogo(verein)).contains(LOGO);
	}

	@Test
	void fehlendeVereinsdatenZeile_leertDieAngabenAberNieDasLogo() throws Exception {
		int verein = vereinMitDatenUndLogo();
		quelle.blatt(SpielerDbCalcFormat.SPIELER);
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.VEREINSDATEN);

		importiere(EnumSet.of(ExportEntity.SPIELER, ExportEntity.VEREINE), ImportModus.AKTUALISIEREN);
		assertThat(new VereinDatenRepository(ziel).findDaten(verein).kuerzel()).as("ohne Häkchen").isEqualTo("BFÜ");

		importiere();
		assertThat(new VereinDatenRepository(ziel).findDaten(verein)).isEqualTo(VereinDaten.LEER);
		assertThat(new VereinDatenRepository(ziel).findLogo(verein)).contains(LOGO);
	}

	@Test
	void vereinsdatenMitTippfehlerImVerein_warnenUndLoeschenNichts() throws Exception {
		int verein = vereinMitDatenUndLogo();
		quelle.blatt(SpielerDbCalcFormat.SPIELER);
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.VEREINSDATEN, "|BF Überhern|NEU||||||||||");

		ImportErgebnis ergebnis = importiere();

		assertThat(ergebnis.warnungen()).hasSize(1);
		assertThat(new VereinDatenRepository(ziel).findDaten(verein).kuerzel()).isEqualTo("BFÜ");
	}

	@Test
	void ungueltigeFarbe_brichtMitZeilenangabeAb() {
		quelle.blatt(SpielerDbCalcFormat.SPIELER);
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.VEREINSDATEN, "10|" + VEREIN + "||blau|||||||||");

		assertThatThrownBy(this::importiere).isInstanceOf(SpielerDbException.class)
				.hasMessageContainingAll("Vereinsdaten", "2", "blau", "farbe");
	}

	@Test
	void falscheKopfzeile_brichtAb() {
		quelle.blatt(SpielerDbCalcFormat.SPIELER);
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(new Blatt("Mannschaften", List.of("nr", "verein", "name", "a", "b")));

		assertThatThrownBy(this::importiere).isInstanceOf(SpielerDbException.class)
				.hasMessageContainingAll("Mannschaften", "verein");
	}

	private void importiereVolkerInUeberherrn1() throws Exception {
		quelle.blatt(SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT, "1|Volker|Test|10|||7|");
		quelle.blatt(SpielerDbCalcFormat.VEREINE, "10|" + VEREIN);
		quelle.blatt(SpielerDbCalcFormat.MANNSCHAFTEN, "7|Überherrn 1|10||1-3");
		importiere();
		assertThat(mannschaftJeSpieler()).containsExactly(tuple("Volker", "Überherrn 1"));
	}

	private int vereinMitDatenUndLogo() throws Exception {
		int verein = new VereinRepository(ziel).insert(VEREIN).nr();
		VereinDatenRepository daten = new VereinDatenRepository(ziel);
		daten.speichereDaten(verein, new VereinDaten("BFÜ", null, "", "", "", "", "", "", ""));
		daten.speichereLogo(verein, LOGO);
		return verein;
	}

	private int vereinNr() throws SpielerDbException {
		return new VereinRepository(ziel).findByName(VEREIN).orElseThrow().nr();
	}

	private Map<String, String> lieblingsbahnen() throws SpielerDbException {
		return new VereinsmannschaftRepository(ziel).findLieblingsbahnenDesVereins(vereinNr());
	}

	private List<Tuple> mannschaftJeSpieler() throws SpielerDbException {
		return new SpielerRepository(ziel).findAll().stream().map(s -> tuple(s.vorname(), s.mannschaftName()))
				.toList();
	}

	private ImportErgebnis importiere() throws SpielerDbException {
		return importiere(UMFANG, ImportModus.AKTUALISIEREN);
	}

	private ImportErgebnis importiere(EnumSet<ExportEntity> umfang, ImportModus modus) throws SpielerDbException {
		ValidierteDaten daten = new SpielerDbImportValidator().validiere(new CalcRohdatenLeser(quelle, umfang).lese());
		return new SpielerDbImporter(ziel).importiere(daten,
				new ImportRequest(SpielerDbDateiFormat.CALC, umfang, Path.of("test.ods"), modus, false));
	}

	/** Blätter im Speicher; Zellen einer Zeile sind durch {@code |} getrennt. */
	private static final class TestQuelle implements CalcBlattQuelle {

		private final Map<String, List<List<String>>> blaetter = new LinkedHashMap<>();

		void blatt(Blatt blatt, String... zeilen) {
			List<List<String>> inhalt = new ArrayList<>();
			inhalt.add(blatt.spalten());
			Arrays.stream(zeilen).map(zeile -> List.of(zeile.split("\\|", -1))).forEach(inhalt::add);
			blaetter.put(blatt.name(), inhalt);
		}

		void leeren() {
			blaetter.clear();
		}

		@Override
		public boolean hatBlatt(String name) {
			return blaetter.containsKey(name);
		}

		@Override
		public List<List<String>> leseZeilen(String name, int spalten) {
			return blaetter.get(name).stream().map(zeile -> auffuellen(zeile, spalten)).toList();
		}

		private static List<String> auffuellen(List<String> zeile, int spalten) {
			List<String> zellen = new ArrayList<>(zeile);
			while (zellen.size() < spalten) {
				zellen.add("");
			}
			return zellen.subList(0, spalten);
		}
	}
}
