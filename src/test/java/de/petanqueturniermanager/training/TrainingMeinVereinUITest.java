/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameAccess;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.style.GraphicLocation;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.uno.AnyConverter;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Vorgaben von „Mein Verein“ im Training: Bahnen des Platzes als Vorbelegung neuer Dokumente und das Logo in der
 * Druckkopfzeile. Die Spieler-DB ist eine In-Memory-DB, die des Entwicklers bleibt unberührt.
 */
public class TrainingMeinVereinUITest extends BaseCalcUITest {

	private static final String MEIN_VEREIN = "BF Testverein";

	private SpielerDbConnection conn;
	private VereinDatenRepository vereinDaten;
	private int vereinNr;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		try {
			conn = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
			SpielerDbConnection.setzeInstanzFuerTest(conn);
			vereinNr = new VereinRepository(conn).insert(MEIN_VEREIN).nr();
			vereinDaten = new VereinDatenRepository(conn);
			vereinDaten.speichereBahnen(vereinNr, new VereinBahnen(12, "3, 5"));
			vereinDaten.speichereLogo(vereinNr, new VereinLogo(VereinLogo.MIME_PNG, testbild()));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		GlobalProperties.setMeinVereinFuerTest(MEIN_VEREIN);
	}

	@AfterEach
	public void meinVereinZuruecksetzen() throws Exception {
		GlobalProperties.setMeinVereinFuerTest("");
		SpielerDbConnection.setzeInstanzFuerTest(null);
		conn.close();
	}

	@Test
	public void neuesDokument_uebernimmtBahnenVonMeinVerein() throws Exception {
		vorbereiten();

		assertThat(new TrainingKonfigurationSheet(wkingSpreadsheet).getAnzahlBahnen()).isEqualTo(12);
		assertThat(new DocumentPropertiesHelper(wkingSpreadsheet)
				.getStringProperty(IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN, "")).isEqualTo("3, 5");
	}

	@Test
	public void vorhandenerBahnvorrat_bleibt() throws Exception {
		new DocumentPropertiesHelper(wkingSpreadsheet).setIntProperty(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN,
				4);

		vorbereiten();

		assertThat(new TrainingKonfigurationSheet(wkingSpreadsheet).getAnzahlBahnen()).isEqualTo(4);
	}

	@Test
	public void logo_inDerKopfzeileUndOhneLogoWiederEntfernt() throws Exception {
		vorbereiten();

		assertThat(logoPosition(TrainingTeilnehmerBlatt.SEITENVORLAGE)).isEqualTo(GraphicLocation.LEFT_MIDDLE);
		assertThat(seitenvorlage(TrainingTeilnehmerBlatt.SEITENVORLAGE).getPropertyValue("HeaderBackGraphic"))
				.isNotNull();

		vereinDaten.loescheLogo(vereinNr);
		vorbereiten();

		assertThat(logoPosition(TrainingTeilnehmerBlatt.SEITENVORLAGE)).isEqualTo(GraphicLocation.NONE);
	}

	@Test
	public void auslosen_vergibtDieLieblingsbahnenAusDerSpielerDb() throws Exception {
		VereinsmannschaftRepository mannschaften = new VereinsmannschaftRepository(conn);
		mannschaften.speichereLieblingsbahnen(mannschaften.insert(vereinNr, "Testverein 1").nr(), "10-12");
		mannschaften.insert(vereinNr, "Testverein 2");
		List<TrainingTeilnehmerZeile> anwesende = new ArrayList<>();
		for (int i = 1; i <= 4; i++) {
			anwesende.add(new TrainingTeilnehmerZeile("Testverein 1", "Eins", String.valueOf(i), true, "", i));
			anwesende.add(new TrainingTeilnehmerZeile("Testverein 2", "Zwei", String.valueOf(i), true, "", 10 + i));
		}
		new TrainingTagVorbereiten(wkingSpreadsheet, new TrainingVorbereitung(vereinNr, MEIN_VEREIN, List.of(),
				List.of("Testverein 1", "Testverein 2"), anwesende)).doRun();
		new TrainingKonfigurationSheet(wkingSpreadsheet).setAnzahlSpiele(1);

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		XSpreadsheet blatt = SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG)
				.orElseThrow();
		RangeData bahnen = RangeHelper.from(blatt, doc, RangePosition.from(TrainingAuslosen.SPALTE_BAHN,
				TrainingAuslosen.ERSTE_SPIELZEILE, TrainingAuslosen.SPALTE_BAHN, TrainingAuslosen.ERSTE_SPIELZEILE + 1))
				.getDataFromRange();
		assertThat(bahnen).as("jede Begegnung hat Testverein 1 dabei").extracting(zeile -> zeile.get(0).getIntVal(0))
				.allMatch(bahn -> bahn >= 10 && bahn <= 12).doesNotHaveDuplicates();
	}

	private void vorbereiten() throws Exception {
		new TrainingTagVorbereiten(wkingSpreadsheet, new TrainingVorbereitung(vereinNr, MEIN_VEREIN, List.of(),
				List.of("Testverein 1"),
				List.of(new TrainingTeilnehmerZeile("Testverein 1", "Anna", "Arm", false, "", 1)))).doRun();
	}

	private GraphicLocation logoPosition(String name) throws Exception {
		return (GraphicLocation) AnyConverter.toObject(GraphicLocation.class,
				seitenvorlage(name).getPropertyValue("HeaderBackGraphicLocation"));
	}

	private XPropertySet seitenvorlage(String name) throws Exception {
		XNameAccess familien = Lo.qi(XStyleFamiliesSupplier.class, doc).getStyleFamilies();
		XNameAccess seitenvorlagen = Lo.qi(XNameAccess.class, familien.getByName("PageStyles"));
		return Lo.qi(XPropertySet.class, seitenvorlagen.getByName(name));
	}

	/** Ein kleines PNG im Querformat, erzeugt im Test-Prozess (nicht im LibreOffice-Prozess). */
	private static byte[] testbild() throws Exception {
		BufferedImage bild = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream ausgabe = new ByteArrayOutputStream();
		ImageIO.write(bild, "png", ausgabe);
		return ausgabe.toByteArray();
	}
}
