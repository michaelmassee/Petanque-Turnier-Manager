/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.MeleeAnmeldungKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungLeser;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungZeile;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;
import de.petanqueturniermanager.spielerdb.SpielerDbUebernahmeZiel.Art;

/**
 * Issue #37: Bei eingeschalteter Mêlée-Anmeldung übernimmt die Spieler-DB wahlweise in die Mêlée-Anmeldung
 * (vorbelegt) oder in die Meldeliste; der Abgleich liest wahlweise aus beiden.
 */
class SpielerDbMeleeUebernahmeUITest extends BaseCalcUITest {

	@BeforeEach
	void doubletteTurnierAnlegen() throws Exception {
		new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(Formation.DOUBLETTE, false, false);
		docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
				TurnierSystem.SCHWEIZER.getId());
	}

	@Test
	void ohneMeleeAnmeldung_nurMeldelisteAlsZiel() {
		assertThat(MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet)).extracting(SpielerDbUebernahmeZiel::art)
				.containsExactly(Art.MELDELISTE);
	}

	@Test
	void mitMeleeAnmeldung_meleeVorbelegtUndMeldelisteWaehlbar() {
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);

		List<SpielerDbUebernahmeZiel> ziele = MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet);

		assertThat(ziele).extracting(SpielerDbUebernahmeZiel::art).containsExactly(Art.MELEE_ANMELDUNG, Art.MELDELISTE);
		assertThat(ziele.getFirst().ziel().getFormation()).as("Mêlée-Anmeldung nimmt Einzelspieler auf")
				.isEqualTo(Formation.TETE);
		assertThat(ziele.get(1).ziel().getFormation()).isEqualTo(Formation.DOUBLETTE);
	}

	@Test
	void uebernahmeInMeleeAnmeldung_legtBlattAnUndLaesstMeldelisteUnberuehrt() throws Exception {
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		assertThat(MeldelisteZielFactory.meleeAnmeldungsBlatt(wkingSpreadsheet)).as("Vorbedingung: Blatt fehlt")
				.isEmpty();
		SpielerUebernahmeZiel melee = MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet).getFirst().ziel();

		MeldelisteZielFactory.stelleMeleeAnmeldungBereit(wkingSpreadsheet);
		melee.schreibeBlock(List.of(spieler("Hans", "Müller")));
		melee.schreibeBlock(List.of(spieler("Anna", "Schmidt")));
		MeldelisteZielFactory.aktualisiereMeleeAnmeldung(wkingSpreadsheet);

		assertThat(MeldelisteZielFactory.meleeAnmeldungsBlatt(wkingSpreadsheet)).isPresent();
		assertThat(meleeZeilen()).as("je Spieler eine Zeile, Daten bleiben beim Neuaufbau erhalten")
				.extracting(MeleeAnmeldungZeile::anzeigeName).containsExactly("Hans Müller", "Anna Schmidt");
		assertThat(meleeZeilen()).as("aus der Spieler-DB übernommen = vor Ort, wie Aktiv in der Meldeliste")
				.allMatch(MeleeAnmeldungZeile::eingecheckt);
		assertThat(meleeZeilen()).extracting(MeleeAnmeldungZeile::setzPosition).containsOnly(0);
		assertThat(MeldelisteZielFactory.fuerAktivesSheet(wkingSpreadsheet).orElseThrow().leseAlleSpielerRoh())
				.as("Meldeliste bleibt leer").isEmpty();
	}

	@Test
	void stelleMeleeAnmeldungBereit_laesstVorhandeneZeilenUnveraendert() throws Exception {
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		MeldelisteZielFactory.stelleMeleeAnmeldungBereit(wkingSpreadsheet);
		MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet).getFirst().ziel()
				.schreibeBlock(List.of(spieler("Hans", "Müller")));

		MeldelisteZielFactory.stelleMeleeAnmeldungBereit(wkingSpreadsheet);

		assertThat(meleeZeilen()).extracting(MeleeAnmeldungZeile::anzeigeName).containsExactly("Hans Müller");
	}

	@Test
	void doppelteWerdenNurInDerMeleeAnmeldungGefunden() throws Exception {
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		MeldelisteZielFactory.stelleMeleeAnmeldungBereit(wkingSpreadsheet);
		List<SpielerDbUebernahmeZiel> ziele = MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet);
		ziele.getFirst().ziel().schreibeBlock(List.of(spieler("Hans", "Müller")));

		assertThat(ziele.getFirst().ziel().findeZeileMitName("Hans Müller")).isPositive();
		assertThat(ziele.get(1).ziel().findeZeileMitName("Hans Müller")).as("Meldeliste kennt ihn nicht")
				.isNegative();
	}

	@Test
	void abgleichLiestDieSpielerDerMeleeAnmeldung() throws Exception {
		MeleeAnmeldungKonfiguration.einschalten(wkingSpreadsheet, MeleeAnmeldungModus.EINFACH);
		MeldelisteZielFactory.stelleMeleeAnmeldungBereit(wkingSpreadsheet);
		SpielerUebernahmeZiel melee = MeldelisteZielFactory.fuerSpielerDb(wkingSpreadsheet).getFirst().ziel();
		melee.schreibeBlock(List.of(spieler("Hans", "Müller")));

		assertThat(melee.leseAlleSpielerRoh()).extracting(MeldelisteSpielerDaten::vorname,
				MeldelisteSpielerDaten::nachname).containsExactly(Tuple.tuple("Hans", "Müller"));
	}

	private List<MeleeAnmeldungZeile> meleeZeilen() {
		return MeleeAnmeldungLeser.lesen(wkingSpreadsheet, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELEE_ANMELDUNG);
	}

	private static SpielerMitVerein spieler(String vorname, String nachname) {
		return new SpielerMitVerein(0, vorname, nachname, null, null, List.of(), List.of(), null);
	}
}
