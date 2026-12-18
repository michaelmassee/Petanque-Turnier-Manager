/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.ValidationType;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XCell;
import com.sun.star.util.CellProtection;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Gäste aus der Spieler-DB übernehmen im echten Calc – der Lauf nach dem Such-Dialog (den Dialog selbst kann der Test
 * nicht bedienen): Position im Blatt, Formate und Schutz der neuen Zeilen, Bilanz, erneute Übernahme, Auslosung.
 */
public class TrainingGaesteUebernehmenUITest extends BaseCalcUITest {

	private static final String MANNSCHAFT_1 = "1. Mannschaft";
	private static final String MANNSCHAFT_2 = "2. Mannschaft";
	private static final List<String> VEREINSMANNSCHAFTEN = List.of(MANNSCHAFT_1, MANNSCHAFT_2);

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
	}

	@AfterEach
	public void zuruecksetzen() {
		RandomSource.reset();
	}

	@Test
	public void spielerSeinerMannschaftKommtAnsEndeDieserMannschaft() throws Exception {
		vorbereiten();

		TrainingGastPlan.Ergebnis ergebnis = uebernehme(new TrainingDbEintrag(50, "Ida", "Igel", MANNSCHAFT_1));

		List<TrainingTeilnehmerZeile> teilnehmer = teilnehmer();
		assertThat(teilnehmer.get(3)).as("nach den 3 Spielern der 1. Mannschaft")
				.isEqualTo(new TrainingTeilnehmerZeile(MANNSCHAFT_1, "Ida", "Igel", true, "", 50));
		assertThat(teilnehmer.get(4).mannschaft()).isEqualTo(MANNSCHAFT_2);
		assertThat(ergebnis.neu()).isEqualTo(1);
		assertThat(ergebnis.davonGaeste()).isZero();
	}

	@Test
	public void ohneMannschaftImBlattKommtAlsGastAnsEnde() throws Exception {
		vorbereiten();

		TrainingGastPlan.Ergebnis ergebnis = uebernehme(new TrainingDbEintrag(60, "Gerd", "Gast", ""),
				new TrainingDbEintrag(61, "Saar", "Louis", "Saarlouis 1"));

		List<TrainingTeilnehmerZeile> teilnehmer = teilnehmer();
		assertThat(teilnehmer.subList(teilnehmer.size() - 2, teilnehmer.size())).containsExactly(
				new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), "Gerd", "Gast", true, "", 60),
				new TrainingTeilnehmerZeile(TrainingTeilnehmerZeile.gastBezeichnung(), "Saar", "Louis", true, "", 61));
		assertThat(ergebnis.neu()).isEqualTo(2);
		assertThat(ergebnis.davonGaeste()).isEqualTo(2);
	}

	@Test
	public void vorhandenerSpielerWirdNurAnwesendFormationBleibt() throws Exception {
		vorbereiten();
		setzeFormation("Eins", "2", "1");

		TrainingGastPlan.Ergebnis ergebnis = uebernehme(new TrainingDbEintrag(2, "Eins", "2", MANNSCHAFT_1));

		assertThat(teilnehmer()).hasSize(6);
		assertThat(zeile("Eins 2")).isEqualTo(new TrainingTeilnehmerZeile(MANNSCHAFT_1, "Eins", "2", true, "1", 2));
		assertThat(ergebnis.neu()).isZero();
		assertThat(ergebnis.jetztAnwesend()).isEqualTo(1);
	}

	@Test
	public void erneuteUebernahmeAendertNichts() throws Exception {
		vorbereiten();
		TrainingDbEintrag gast = new TrainingDbEintrag(60, "Gerd", "Gast", "");
		uebernehme(gast);
		List<TrainingTeilnehmerZeile> nachErster = teilnehmer();

		TrainingGastPlan.Ergebnis ergebnis = uebernehme(gast);

		assertThat(teilnehmer()).isEqualTo(nachErster);
		assertThat(ergebnis.neu()).isZero();
		assertThat(ergebnis.jetztAnwesend()).isZero();
	}

	@Test
	public void neueZeileIstWieDieAnderenFormatiertUndGeschuetzt() throws Exception {
		vorbereiten();
		uebernehme(new TrainingDbEintrag(60, "Gerd", "Gast", ""));

		XSpreadsheet blatt = teilnehmerBlatt();
		int neueZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + teilnehmer().size() - 1;
		assertThat(Lo.qi(XProtectable.class, blatt).isProtected()).isTrue();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_NACHNAME, neueZeile)).isTrue();
		assertThat(gesperrt(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION, neueZeile)).isFalse();
		assertThat(gueltigkeit(blatt, TrainingTeilnehmerBlatt.SPALTE_ANWESEND, neueZeile))
				.isEqualTo(ValidationType.LIST);
		assertThat(gueltigkeit(blatt, TrainingTeilnehmerBlatt.SPALTE_FORMATION, neueZeile))
				.isEqualTo(ValidationType.LIST);
		assertThat(Lo.qi(XCell.class,
				blatt.getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_HINWEIS, neueZeile)).getFormula())
				.as("Hinweisformel auch in der neuen Zeile").contains("COUNTIFS");
	}

	@Test
	public void uebernommeneGaesteWerdenAusgelost() throws Exception {
		vorbereiten();
		uebernehme(new TrainingDbEintrag(60, "Gerd", "Gast", ""), new TrainingDbEintrag(61, "Gina", "Gast", ""),
				new TrainingDbEintrag(62, "Gustav", "Gast", ""), new TrainingDbEintrag(63, "Grete", "Gast", ""));

		new TrainingAuslosen(wkingSpreadsheet).doRun();

		assertThat(SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG))
				.isPresent();
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	/** Je 3 Spieler zweier Mannschaften, niemand anwesend. */
	private void vorbereiten() throws GenerateException {
		List<TrainingTeilnehmerZeile> zeilen = new ArrayList<>();
		for (int i = 1; i <= 3; i++) {
			zeilen.add(new TrainingTeilnehmerZeile(MANNSCHAFT_1, "Eins", String.valueOf(i), false, "", i));
		}
		for (int i = 1; i <= 3; i++) {
			zeilen.add(new TrainingTeilnehmerZeile(MANNSCHAFT_2, "Zwei", String.valueOf(i), false, "", 10 + i));
		}
		new TrainingTagVorbereiten(wkingSpreadsheet,
				new TrainingVorbereitung(5, "Boulefreunde Überherrn", List.of(11, 12), VEREINSMANNSCHAFTEN, zeilen)).doRun();
	}

	private TrainingGastPlan.Ergebnis uebernehme(TrainingDbEintrag... eintraege) throws GenerateException {
		TrainingGaesteUebernehmen lauf = new TrainingGaesteUebernehmen(wkingSpreadsheet, List.of(eintraege));
		lauf.doRun();
		return lauf.ergebnis().orElseThrow();
	}

	private void setzeFormation(String vorname, String nachname, String formation) throws GenerateException {
		List<TrainingTeilnehmerZeile> mitFormation = teilnehmer().stream()
				.map(t -> t.vorname().equals(vorname) && t.nachname().equals(nachname)
						? t.mitAnwesenheit(t.anwesend(), formation)
						: t)
				.toList();
		XSpreadsheet blatt = teilnehmerBlatt();
		TrainingBlattschutz.entsperre(blatt);
		TrainingTeilnehmerBlatt.schreibeDaten(new TrainingAuslosen(wkingSpreadsheet).blatt(blatt), mitFormation, VEREINSMANNSCHAFTEN);
		TrainingBlattschutz.schuetze(blatt);
	}

	private XSpreadsheet teilnehmerBlatt() {
		return TrainingTeilnehmerBlatt.finde(doc).orElseThrow();
	}

	private List<TrainingTeilnehmerZeile> teilnehmer() {
		return TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), doc);
	}

	private TrainingTeilnehmerZeile zeile(String name) {
		return teilnehmer().stream().filter(t -> t.name().equals(name)).findFirst().orElseThrow();
	}

	private static boolean gesperrt(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return ((CellProtection) zelle(blatt, spalte, zeile).getPropertyValue("CellProtection")).IsLocked;
	}

	private static ValidationType gueltigkeit(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return (ValidationType) Lo.qi(XPropertySet.class, zelle(blatt, spalte, zeile).getPropertyValue("Validation"))
				.getPropertyValue("Type");
	}

	private static XPropertySet zelle(XSpreadsheet blatt, int spalte, int zeile) throws Exception {
		return Lo.qi(XPropertySet.class, blatt.getCellByPosition(spalte, zeile));
	}
}
