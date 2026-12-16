/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.util.CellProtection;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.meldeliste.TeamUuidFormel;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.EditierfarbePruefung;
import de.petanqueturniermanager.helper.sheet.FehlerregelAuswertung;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheetsync.SheetAktivierungsHandler;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncDebouncer;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncListener;

/**
 * Die Blätter „Mannschaften“ und „Stammspieler“ verhalten sich wie eine Meldeliste: Farben, Editierfarbe, Zellschutz,
 * rote Markierung doppelter Namen und der Abgleich beim Blattwechsel.
 */
class TrainingMannschaftenUITest extends BaseCalcUITest {

	private static final int ERSTE_MANNSCHAFT_ZEILE = TrainingMannschaftenBlatt.GAST_ZEILE + 1;
	private static final Duration ABGLEICH_WARTEZEIT = Duration.ofSeconds(15);
	private static final long POLL_MS = 100L;

	@Test
	void mannschaftenSehenAusWieDieMeldeliste() throws Exception {
		anlegen();
		schreibeMannschaften("Herren", "Damen");
		anlegen();

		XSpreadsheet blatt = mannschaftenBlatt();
		EditierfarbePruefung.pruefeZebraDirekt(blatt, TrainingMannschaftenBlatt.SPALTE_NR, ERSTE_MANNSCHAFT_ZEILE,
				TrainingFormat.ZEBRA_GERADE, TrainingFormat.ZEBRA_UNGERADE);
		EditierfarbePruefung.assertEditierbarHervorgehoben(blatt,
				Position.from(TrainingMannschaftenBlatt.SPALTE_NAME, ERSTE_MANNSCHAFT_ZEILE));
		EditierfarbePruefung.assertEditierbarHervorgehoben(blatt,
				Position.from(TrainingMannschaftenBlatt.SPALTE_NAME, ERSTE_MANNSCHAFT_ZEILE + 1));
		assertNichtEditierbar(blatt, Position.from(TrainingMannschaftenBlatt.SPALTE_NR, ERSTE_MANNSCHAFT_ZEILE));
		assertNichtEditierbar(blatt,
				Position.from(TrainingMannschaftenBlatt.SPALTE_NAME, TrainingMannschaftenBlatt.GAST_ZEILE));
		assertThat(gesperrt(blatt, Position.from(TrainingMannschaftenBlatt.SPALTE_NAME, ERSTE_MANNSCHAFT_ZEILE)))
				.as("Mannschaftsname ist entsperrt").isFalse();
		assertThat(hintergrund(blatt,
				Position.from(TrainingMannschaftenBlatt.SPALTE_NR, TrainingMannschaftenBlatt.GAST_ZEILE)))
				.as("Gast-Zeile grau").isEqualTo(TrainingFormat.GAST_FARBE);
	}

	@Test
	void doppelterMannschaftsnameWirdRotUndBefehlNenntDieZeile() throws Exception {
		anlegen();
		schreibeMannschaften("Herren", "Damen", "herren");

		XSpreadsheet blatt = mannschaftenBlatt();
		int spalte = TrainingMannschaftenBlatt.SPALTE_NAME;
		assertThat(FehlerregelAuswertung.greift(blatt, spalte, ERSTE_MANNSCHAFT_ZEILE)).isTrue();
		assertThat(FehlerregelAuswertung.greift(blatt, spalte, ERSTE_MANNSCHAFT_ZEILE + 1)).isFalse();
		assertThatThrownBy(() -> new TrainingAuslosen(wkingSpreadsheet).doRun())
				.isInstanceOf(GenerateException.class)
				.hasMessageContaining(" " + (ERSTE_MANNSCHAFT_ZEILE + 3) + ")");
	}

	@Test
	void stammspielerSindEditierbarUndDoppelteNamenRot() throws Exception {
		anlegen();
		schreibeMannschaften("Herren");
		TrainingStammspielerBlatt.schreibeDaten(new TrainingStammspielerAnlegen(wkingSpreadsheet),
				List.of(new TrainingStammspieler("Herren", "Hans", true, ""),
						new TrainingStammspieler("Herren", "Petra", false, ""),
						new TrainingStammspieler("Herren", "hans", false, "")));

		XSpreadsheet blatt = stammspielerBlatt();
		int ersteZeile = TrainingStammspielerBlatt.ERSTE_DATENZEILE;
		for (int spalte = TrainingStammspielerBlatt.SPALTE_MANNSCHAFT; spalte <= TrainingStammspielerBlatt.SPALTE_FORMATION; spalte++) {
			EditierfarbePruefung.assertEditierbarHervorgehoben(blatt, Position.from(spalte, ersteZeile));
		}
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingStammspielerBlatt.SPALTE_NAME, ersteZeile)).isTrue();
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingStammspielerBlatt.SPALTE_NAME, ersteZeile + 1)).isFalse();
		assertThatThrownBy(() -> new TrainingAuslosen(wkingSpreadsheet).doRun())
				.isInstanceOf(GenerateException.class)
				.hasMessageContaining(" " + (ersteZeile + 3) + ")");
	}

	/**
	 * Der Listener aus dem {@code SheetSyncKatalog}, hier im Test-Prozess ausgelöst: Die installierte Extension sieht
	 * Blattwechsel im versteckten Testdokument nicht.
	 */
	@Test
	void blattwechselVergibtNummerUndUuid() throws Exception {
		anlegen();
		schreibeMannschaften("Herren", "Damen");
		SheetSyncListener listener = SheetSyncListener.beimVerlassen(wkingSpreadsheet.getxContext(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_MANNSCHAFTEN, TurnierSystem.TRAINING,
				TrainingMannschaftenSheetUpdate.signatur(), (ws, ignored) -> new TrainingMannschaftenSheetUpdate(ws));

		listener.aufSheetAktiviert(doc, mannschaftenBlatt(), SheetAktivierungsHandler.TRIGGER_SELECTION, "test");
		Thread.sleep(SheetSyncDebouncer.DEBOUNCE_MS * 4);
		warteBisKeinLauf();
		assertThat(nr(ERSTE_MANNSCHAFT_ZEILE)).as("Während der Eingabe in „Mannschaften“ läuft nichts").isNotPositive();

		listener.aufSheetAktiviert(doc, stammspielerBlatt(), SheetAktivierungsHandler.TRIGGER_SELECTION, "test");

		warteBisNummeriert(ERSTE_MANNSCHAFT_ZEILE + 1);
		String[][] nrFormeln = sheetHlp.getFormulaArrayFromRange(mannschaftenBlatt(),
				RangePosition.from(TrainingMannschaftenBlatt.SPALTE_NR, ERSTE_MANNSCHAFT_ZEILE,
						TrainingMannschaftenBlatt.SPALTE_NR, ERSTE_MANNSCHAFT_ZEILE + 1));
		assertThat(Arrays.stream(nrFormeln).map(zeile -> TeamUuidFormel.findeUuid(zeile[0])))
				.allMatch(Optional::isPresent);
		assertThat(nr(ERSTE_MANNSCHAFT_ZEILE)).isEqualTo(1);
		assertThat(nr(ERSTE_MANNSCHAFT_ZEILE + 1)).isEqualTo(2);
	}

	// -------------------------------------------------------------------------

	/**
	 * „Stammspieler anlegen“ aktiviert ein Blatt; die installierte Extension gleicht dabei im LibreOffice-Prozess ab.
	 * Erst danach weiterarbeiten, sonst schreiben Test und Extension gleichzeitig.
	 */
	private void anlegen() throws GenerateException {
		new TrainingStammspielerAnlegen(wkingSpreadsheet).doRun();
		warteBisLoHintergrundFertig();
	}

	/** Der Abgleich läuft entprellt in einem eigenen Lauf; bis die Nr erscheint, wird gepollt. */
	private void warteBisNummeriert(int zeile) throws Exception {
		long ende = System.nanoTime() + ABGLEICH_WARTEZEIT.toNanos();
		while (nr(zeile) <= 0 || SheetRunner.isRunning()) {
			assertThat(System.nanoTime()).as("Abgleich beim Blattwechsel kam nicht").isLessThan(ende);
			Thread.sleep(POLL_MS);
		}
	}

	private static void warteBisKeinLauf() throws InterruptedException {
		long ende = System.nanoTime() + ABGLEICH_WARTEZEIT.toNanos();
		while (SheetRunner.isRunning()) {
			assertThat(System.nanoTime()).as("Lauf endet nicht").isLessThan(ende);
			Thread.sleep(POLL_MS);
		}
	}

	private int nr(int zeile) throws Exception {
		return sheetHlp.getIntFromCell(mannschaftenBlatt(), Position.from(TrainingMannschaftenBlatt.SPALTE_NR, zeile));
	}

	private XSpreadsheet mannschaftenBlatt() {
		return TrainingMannschaftenBlatt.finde(doc).orElseThrow();
	}

	private XSpreadsheet stammspielerBlatt() {
		return TrainingStammspielerBlatt.finde(doc).orElseThrow();
	}

	private void schreibeMannschaften(String... namen) throws Exception {
		RangeData daten = new RangeData();
		for (String name : namen) {
			daten.addNewRow().newString(name);
		}
		RangeHelper.from(mannschaftenBlatt(), doc, RangePosition.from(TrainingMannschaftenBlatt.SPALTE_NAME,
				ERSTE_MANNSCHAFT_ZEILE, TrainingMannschaftenBlatt.SPALTE_NAME, ERSTE_MANNSCHAFT_ZEILE + namen.length - 1))
				.setDataInRange(daten);
	}

	private static void assertNichtEditierbar(XSpreadsheet blatt, Position pos) throws Exception {
		assertThat(EditierfarbePruefung.cfFormeln(blatt, pos))
				.as("Zelle %s ohne Editierfarbe", pos.getAddress())
				.noneSatisfy(formel -> assertThat(formel).contains(EditierbaresZelleFormatHelper.PROPERTY_KEY));
		assertThat(gesperrt(blatt, pos)).as("Zelle %s gesperrt", pos.getAddress()).isTrue();
	}

	private static boolean gesperrt(XSpreadsheet blatt, Position pos) throws Exception {
		XPropertySet zelle = Lo.qi(XPropertySet.class, blatt.getCellByPosition(pos.getSpalte(), pos.getZeile()));
		return ((CellProtection) zelle.getPropertyValue("CellProtection")).IsLocked;
	}

	private static int hintergrund(XSpreadsheet blatt, Position pos) throws Exception {
		XPropertySet zelle = Lo.qi(XPropertySet.class, blatt.getCellByPosition(pos.getSpalte(), pos.getZeile()));
		return (Integer) zelle.getPropertyValue("CellBackColor");
	}
}
