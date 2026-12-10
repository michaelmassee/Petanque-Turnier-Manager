/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.text.XText;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.MeleeAnmeldungKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungLeser;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungZeile;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeleeAnmeldungSheet;

/**
 * Ein Mêlée-Anmeldung-Blatt im Layout vor 5.40.53 (Überschriften in der ersten Zeile) bekommt oben die beiden
 * Statuszeilen eingefügt; Anmeldungen bleiben erhalten, ein zweiter Lauf ändert nichts.
 */
class MeleeAnmeldungStatusZeilenEinfuegenUITest extends BaseCalcUITest implements MeleeAnmeldungKonstanten {

	private final MeleeAnmeldungStatusZeilenEinfuegen schritt = new MeleeAnmeldungStatusZeilenEinfuegen();

	/** Baut ein aktuelles Blatt mit einer Anmeldung und entfernt die Statuszeilen – das Layout vor 5.40.53. */
	private XSpreadsheet altesMeleeBlatt() throws Exception {
		new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(Formation.DOUBLETTE, false,
				false);
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		SchweizerMeleeAnmeldungSheet melee = new SchweizerMeleeAnmeldungSheet(wkingSpreadsheet);
		melee.generate();
		XSpreadsheet sheet = melee.getXSpreadSheet();
		RangeData data = new RangeData();
		RowData zeile = data.addNewRow();
		zeile.newEmpty();
		zeile.newString("Anna");
		zeile.newString("Alt");
		zeile.newEmpty();
		zeile.newString(MARKIERUNG);
		RangeHelper.from(sheet, doc, data.getRangePosition(Position.from(SPALTE_NR, ERSTE_DATEN_ZEILE)))
				.setDataInRange(data);
		Lo.qi(XColumnRowRange.class, sheet).getRows().removeByIndex(STATUS_ZEILE, ANZ_STATUS_ZEILEN);
		// Der Metadaten-Bereich zeigt auf $A$1 und wird durch das Löschen ungültig – neu verankern wie im Altdokument.
		SheetMetadataHelper.schreibeSheetMetadaten(doc, sheet, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELEE_ANMELDUNG);
		return sheet;
	}

	private static String text(XSpreadsheet sheet, int zeile) throws Exception {
		return Lo.qi(XText.class, sheet.getCellByPosition(SPALTE_NR, zeile)).getString();
	}

	@Test
	void fuegtStatuszeilenEinUndBehaeltDieAnmeldungen() throws Exception {
		XSpreadsheet sheet = altesMeleeBlatt();
		assertThat(text(sheet, 0)).as("altes Layout: Überschrift oben").isEqualTo(I18n.get("column.header.nr"));
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isTrue();

		schritt.migriere(wkingSpreadsheet);

		assertThat(text(sheet, KOPF_ZEILE)).isEqualTo(I18n.get("column.header.nr"));
		assertThat(MeleeAnmeldungLeser.lesen(wkingSpreadsheet, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELEE_ANMELDUNG))
				.extracting(MeleeAnmeldungZeile::zeile, MeleeAnmeldungZeile::nachname,
						MeleeAnmeldungZeile::eingecheckt)
				.containsExactly(tuple(ERSTE_DATEN_ZEILE, "Alt", true));
		assertThat(SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELEE_ANMELDUNG))
				.as("Metadaten-Anker rückt mit, das Blatt bleibt auffindbar").isPresent();
		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).as("umgestellt").isFalse();
	}

	@Test
	void zweiterLaufAendertNichts() throws Exception {
		XSpreadsheet sheet = altesMeleeBlatt();
		schritt.migriere(wkingSpreadsheet);

		schritt.migriere(wkingSpreadsheet);

		assertThat(text(sheet, KOPF_ZEILE)).isEqualTo(I18n.get("column.header.nr"));
	}

	@Test
	void aktuellesBlattBrauchtKeineMigration() throws Exception {
		new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(Formation.DOUBLETTE, false,
				false);
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		new SchweizerMeleeAnmeldungSheet(wkingSpreadsheet).generate();

		assertThat(schritt.istNoetigOhneVersion(wkingSpreadsheet)).isFalse();
	}
}
