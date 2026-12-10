/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.meldeliste;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.text.XText;
import com.sun.star.util.XMergeable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.MeleeAnmeldungKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungKonstanten;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeTeamWahl;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;

/**
 * Status- und Zählerzeile über den Spaltenüberschriften der Mêlée-Anmeldung: Turniersystem mit gewählter
 * Mêlée-Team-Bildung, darunter Angemeldet, Eingecheckt, Übernommen und Offen.
 */
class SchweizerMeleeAnmeldungStatusZeilenUITest extends BaseCalcUITest implements MeleeAnmeldungKonstanten {

	private SchweizerMeleeAnmeldungSheet melee;

	private void meldelisteMitMelee(int anmeldungen, int eingecheckt) throws Exception {
		meldelisteMitMelee(Formation.DOUBLETTE, anmeldungen, eingecheckt);
	}

	private void meldelisteMitMelee(Formation formation, int anmeldungen, int eingecheckt) throws Exception {
		new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(formation, false, false);
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		melee = new SchweizerMeleeAnmeldungSheet(wkingSpreadsheet);
		melee.generate();
		if (anmeldungen == 0) {
			return;
		}
		RangeData data = new RangeData();
		for (int i = 0; i < anmeldungen; i++) {
			RowData zeile = data.addNewRow();
			zeile.newEmpty();
			zeile.newString("Vorname " + i);
			zeile.newString("Nachname" + i);
			zeile.newEmpty();
			zeile.newString(i < eingecheckt ? MARKIERUNG : "");
		}
		RangeHelper.from(melee.getXSpreadSheet(), doc,
				data.getRangePosition(Position.from(SPALTE_NR, ERSTE_DATEN_ZEILE))).setDataInRange(data);
	}

	/** Angezeigter Text der ersten Zelle einer Zeile (bei Formeln das Ergebnis). */
	private String zelle(int zeile) throws Exception {
		return Lo.qi(XText.class, melee.getXSpreadSheet().getCellByPosition(SPALTE_NR, zeile)).getString();
	}

	private static String zaehler(int angemeldet, int eingecheckt, int uebernommen, int offen) {
		return I18n.get("melee.anmeldung.zaehler.angemeldet") + " " + angemeldet + "  ·  "
				+ I18n.get("melee.anmeldung.zaehler.eingecheckt") + " " + eingecheckt + "  ·  "
				+ I18n.get("melee.anmeldung.zaehler.uebernommen") + " " + uebernommen + "  ·  "
				+ I18n.get("melee.anmeldung.zaehler.offen") + " " + offen;
	}

	private static String status(MeleeTeamWahl wahl) {
		return I18n.get("melee.anmeldung.status.text", TurnierSystem.SCHWEIZER.getBezeichnung(),
				wahl.getBezeichnung());
	}

	@Test
	void zeigtSystemUndMeleeTeamWahlUeberDerKopfzeile() throws Exception {
		meldelisteMitMelee(0, 0);
		XSpreadsheet sheet = melee.getXSpreadSheet();

		assertThat(zelle(STATUS_ZEILE)).isEqualTo(status(MeleeTeamWahl.DOUBLETTE));
		assertThat(zelle(KOPF_ZEILE)).isEqualTo(I18n.get("column.header.nr"));
		assertThat(Lo.qi(XMergeable.class, sheet.getCellRangeByPosition(SPALTE_NR, STATUS_ZEILE, LETZTE_SPALTE,
				STATUS_ZEILE)).getIsMerged()).as("Statuszeile über alle Spalten").isTrue();
		assertThat(Lo.qi(XMergeable.class, sheet.getCellRangeByPosition(SPALTE_NR, ZAEHLER_ZEILE, LETZTE_SPALTE,
				ZAEHLER_ZEILE)).getIsMerged()).as("Zählerzeile über alle Spalten").isTrue();
		assertThat(zelle(ZAEHLER_ZEILE)).isEqualTo(zaehler(0, 0, 0, 0));
	}

	@Test
	void zaehlerRechnenBeiEingabeUndUebernahmeMit() throws Exception {
		meldelisteMitMelee(5, 4);
		assertThat(zelle(ZAEHLER_ZEILE)).isEqualTo(zaehler(5, 4, 0, 4));

		new SchweizerMeleeAnmeldungUebernehmenSheet(wkingSpreadsheet).uebernehmen();

		assertThat(zelle(ZAEHLER_ZEILE)).as("zwei Doubletten übernommen").isEqualTo(zaehler(5, 4, 4, 0));
	}

	@Test
	void meleeTeamsAendernAktualisiertDieStatuszeile() throws Exception {
		meldelisteMitMelee(0, 0);

		assertThat(new SchweizerMeleeAnmeldungUebernehmenSheet(wkingSpreadsheet)
				.aendern(MeleeTeamWahl.OHNE_FREILOS_TRIPLETTES)).isTrue();

		assertThat(zelle(STATUS_ZEILE)).isEqualTo(status(MeleeTeamWahl.OHNE_FREILOS_TRIPLETTES));
	}

	@Test
	void modusAenderungImKonfigurationsdialogAktualisiertDieStatuszeile() throws Exception {
		meldelisteMitMelee(Formation.TRIPLETTE, 0, 0);
		assertThat(zelle(STATUS_ZEILE)).isEqualTo(status(MeleeTeamWahl.TRIPLETTE));

		DocumentPropertiesHelper properties = new DocumentPropertiesHelper(wkingSpreadsheet);
		// wie in jedem angelegten Turnierdokument – darüber findet die Aktion das Mêlée-Blatt des Systems
		properties.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, TurnierSystem.SCHWEIZER.getId());
		properties.setStringProperty(BasePropertiesSpalte.KONFIG_PROP_MELEE_ANMELDUNG_MODUS,
				MeleeAnmeldungModus.DOUBLETTE_OHNE_FREILOS.getKey());
		// wie AuswahlConfigElement nach dem Speichern
		SchweizerPropertiesSpalte.KONFIG_PROPERTIES.stream()
				.filter(property -> BasePropertiesSpalte.KONFIG_PROP_MELEE_ANMELDUNG_MODUS.equals(property.getKey()))
				.findFirst().orElseThrow().invokeNachSpeichernAktion(wkingSpreadsheet);

		assertThat(zelle(STATUS_ZEILE)).isEqualTo(status(MeleeTeamWahl.OHNE_FREILOS_DOUBLETTEN));
	}
}
