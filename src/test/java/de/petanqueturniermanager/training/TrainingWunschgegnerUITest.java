/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.XColumnRowRange;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.sheet.FehlerregelAuswertung;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Wunschgegner im echten Calc: Rotmarkierung mit Grund, Auslosung mit Vermerk im Rundenblatt und Nachrüsten der
 * Spalten in einem Blatt „Teilnehmer“ einer älteren Plugin-Version.
 */
public class TrainingWunschgegnerUITest extends BaseCalcUITest {

	private static final String M1 = "1. Mannschaft";
	private static final String M2 = "2. Mannschaft";
	private static final List<String> VEREINSMANNSCHAFTEN = List.of(M1, M2);

	private int naechsteNr = 1;

	@BeforeEach
	@Override
	public void beforeTest() {
		super.beforeTest();
		RandomSource.setSeed(42L);
	}

	@AfterEach
	public void resetRandom() {
		RandomSource.reset();
	}

	@Test
	public void hinweiseMitFarbeUndRotenZellen() throws Exception {
		String gast = TrainingTeilnehmerZeile.gastBezeichnung();
		TrainingTeilnehmerZeile vonHand = new TrainingTeilnehmerZeile(M1, "Von", "Hand", true, "", 0);
		vorbereiten(List.of(
				zeile(M1, "1", M2, "1"), zeile(M1, "1", "", ""), // gültig, Gegner noch nicht da
				zeile(M1, "", M2, ""), // ohne Formation
				zeile(M1, "2", "", "1"), // ohne Mannschaft
				zeile(M1, "3", M1, "3"), // eigene Formation
				zeile(M1, "4", M2, "3"), // gibt es nicht
				zeile(M1, "5", M2, ""), zeile(M1, "5", gast, ""), // gültig, der zweite widerspricht
				zeile(M1, "6", M2, ""), // Partner fehlt
				zeile(M1, "6", "", "").mitAnwesenheit(false, "6").mitWunsch(new TrainingWunschEintrag(M1, "6")),
				zeile(M1, "7", "", ""), // Formation mit nur einem Anwesenden, ohne Wunsch
				vonHand, // ohne Spieler-Nr
				zeile(M1, "8", "3. Mannschaft", ""), // Mannschaft nicht im Blatt
				zeile(M2, "1", "", "").mitAnwesenheit(false, "1")));
		recalcAll();

		pruefeHinweise(info("gegner.niemand", M2 + "/1"), TrainingHinweis.KEINER, wunschFehler("ohne.formation"),
				wunschFehler("ohne.mannschaft"), wunschFehler("eigene.formation"), wunschFehler("formation.unbekannt"),
				info("gegner.niemand", M2), wunschFehler("verschieden"), wunschFehler("unvollstaendig", "6"),
				TrainingHinweis.KEINER, info("formation.einer", "7"),
				new TrainingHinweis(TrainingHinweis.Art.FEHLER_SPIELER, I18n.get("training.hinweis.spieler.ohne.nr")),
				wunschFehler("mannschaft.fehlt", "3. Mannschaft"), TrainingHinweis.KEINER);
	}

	private static TrainingHinweis info(String schluessel, Object... angaben) {
		return new TrainingHinweis(TrainingHinweis.Art.INFO, I18n.get("training.hinweis.info." + schluessel, angaben));
	}

	private static TrainingHinweis wunschFehler(String schluessel, Object... angaben) {
		return new TrainingHinweis(TrainingHinweis.Art.FEHLER_WUNSCH,
				I18n.get("training.hinweis.wunsch." + schluessel, angaben));
	}

	@Test
	public void vergebenerWunschgegnerRotUndNachDemLoeschenFrei() throws Exception {
		vorbereiten(List.of(zeile(M1, "1", M2, "1"), zeile(M1, "1", M2, "1"), zeile(M1, "2", M2, "1"),
				zeile(M1, "2", M2, "1"), zeile(M2, "1", "", ""), zeile(M2, "1", "", ""), zeile(M2, "2", "", ""),
				zeile(M2, "2", "", "")));
		XSpreadsheet blatt = teilnehmerBlatt();
		int erste = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		String vergeben = I18n.get("training.hinweis.wunsch.vergeben", M2 + "/1", M1 + "/1");

		assertThat(hinweise(4)).containsExactly("", "", vergeben, vergeben);
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER, erste)).isFalse();
		assertThat(FehlerregelAuswertung.greift(blatt, TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER, erste + 2)).isTrue();

		naechsteRunde();
		assertThat(gegnerNr(1, 1)).as("die oberste Formation bekommt ihn").containsExactly(5, 6);
		assertThat(wunschBilanz(1)).contains(I18n.get("training.bilanz.wunsch.ungueltig", "Spieler 3, Spieler 4"));

		// ohne Neuaufbau des Blatts: Formation 1 löscht ihren Eintrag, Calc rechnet nur wegen der Zelländerung neu
		for (int zeile = erste; zeile <= erste + 1; zeile++) {
			blatt.getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER, zeile).setFormula("");
			blatt.getCellByPosition(TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION, zeile).setFormula("");
		}
		assertThat(hinweise(4)).containsExactly("", "", "", "");
	}

	/** Zweite Mannschaft mit nur einer Formation: Sie ist auch ohne Formationsnummer vergeben. */
	@Test
	public void mannschaftOhneFreieFormationRot() throws Exception {
		vorbereiten(List.of(zeile(M1, "1", M2, "1"), zeile(M1, "1", "", ""), zeile(M1, "2", M2, ""),
				zeile(M1, "2", "", ""), zeile(M2, "1", "", ""), zeile(M2, "1", "", "")));

		assertThat(hinweise(3)).containsExactly("", "",
				I18n.get("training.hinweis.wunsch.keine.freie.formation", M2, M1 + "/1"));
		assertThat(FehlerregelAuswertung.greift(teilnehmerBlatt(), TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER,
				TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + 2)).isTrue();
	}

	private List<String> hinweise(int anzahl) {
		return IntStream.range(0, anzahl).mapToObj(index -> sheetHlp.getTextFromCell(teilnehmerBlatt(), Position.from(
				TrainingTeilnehmerBlatt.SPALTE_HINWEIS, TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + index))).toList();
	}

	@Test
	public void wunschWirdAusgelostVermerktUndGiltEinmalAmTag() throws Exception {
		vorbereiten(List.of(zeile(M1, "1", M2, "2"), zeile(M1, "1", "", ""), zeile(M1, "2", "", ""),
				zeile(M1, "2", "", ""), zeile(M2, "1", "", ""), zeile(M2, "1", "", ""), zeile(M2, "2", "", ""),
				zeile(M2, "2", "", "")));

		naechsteRunde();

		assertThat(gegnerNr(1, 1)).as("Spieler 7 und 8 sind M2/2").containsExactly(7, 8);
		assertThat(vermerke(1)).containsExactlyInAnyOrder("M|2. mannschaft|2");
		assertThat(wunschBilanz(1)).isEqualTo(I18n.get("training.bilanz.wunsch.erfuellt", M1 + "/1"));
		for (int spalte : new int[] { TrainingRundeAuslosen.SPALTE_WUNSCH_A, TrainingRundeAuslosen.SPALTE_WUNSCH_B }) {
			assertThat(spalteSichtbar(TrainingRunden.finde(doc, 1).orElseThrow(), spalte)).isFalse();
		}

		new TrainingRundeAuslosen(wkingSpreadsheet, TrainingRundeAuslosen.Modus.LETZTE_RUNDE_NEU).doRun();
		assertThat(gegnerNr(1, 1)).as("neu ausgelost: Wunsch gilt wieder").containsExactly(7, 8);

		naechsteRunde();
		assertThat(gegnerNr(2, 1)).as("Runde 2 normal, ohne Wiederholung").doesNotContain(7, 8);
		assertThat(vermerke(2)).isEmpty();
		assertThat(wunschBilanz(2)).isEmpty();
		assertThat(hinweise(1)).containsExactly(I18n.get("training.hinweis.info.gegner.gespielt", M2 + "/2"));
		assertThat(spalteSichtbar(teilnehmerBlatt(), TrainingTeilnehmerBlatt.SPALTE_ERFUELLTE_WUENSCHE)).isFalse();
	}

	/** Wird die Runde neu ausgelost, ohne dass der Wunsch noch gilt, verschwindet auch der Vermerk im Blatt. */
	@Test
	public void gespieltHinweisFolgtDenRunden() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile(M1, "1", M2, "1"), zeile(M1, "1", "", ""),
				zeile(M2, "1", "", ""), zeile(M2, "1", "", ""));
		vorbereiten(zeilen);
		assertThat(hinweise(1)).containsExactly("");
		naechsteRunde();
		String gespielt = I18n.get("training.hinweis.info.gegner.gespielt", M2 + "/1");
		assertThat(hinweise(1)).as("direkt nach dem Auslosen").containsExactly(gespielt);

		new TrainingTeilnehmerAktualisieren(wkingSpreadsheet).doRun();
		assertThat(hinweise(1)).as("nach dem Neuschreiben des Blatts").containsExactly(gespielt);

		vorbereiten(zeilen);
		assertThat(hinweise(1)).as("neuer Trainingstag").containsExactly("");
	}

	@Test
	public void alleGaesteZaehlenFuerDieFormationsgroesseZusammen() throws Exception {
		String gast = TrainingTeilnehmerZeile.gastBezeichnung();
		vorbereiten(List.of(zeile(gast, "1", "", ""), zeile(gast, "1", "", ""), zeile("", "1", "", ""),
				zeile("", "1", "", "")));

		String zuGross = I18n.get("training.hinweis.formation.zu.gross", "1", 4,
				TrainingTeilnehmerBlatt.MAX_SPIELER_JE_FORMATION);
		assertThat(hinweise(4)).containsOnly(zuGross);
		for (int zeile = 0; zeile < 4; zeile++) {
			assertThat(FehlerregelAuswertung.greift(teilnehmerBlatt(), TrainingTeilnehmerBlatt.SPALTE_FORMATION,
					TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + zeile)).isTrue();
		}
		assertThatThrownBy(this::naechsteRunde).isInstanceOf(GenerateException.class);
	}

	@Test
	public void mehrfachAnwesenderSpielerRotUndAuslosenBrichtAb() throws Exception {
		TrainingTeilnehmerZeile spieler = zeile(M1, "", "", "");
		vorbereiten(List.of(spieler, zeile(M1, "", "", ""), zeile(M1, "", "", ""), zeile(M1, "", "", ""), spieler));

		String mehrfach = I18n.get("training.hinweis.spieler.mehrfach", "3, 7");
		assertThat(hinweise(5)).containsExactly(mehrfach, "", "", "", mehrfach);
		assertThatThrownBy(this::naechsteRunde).isInstanceOf(GenerateException.class)
				.hasMessageContaining(spieler.name()).hasMessageContaining("3, 7");
	}

	@Test
	public void altesBlattBekommtDieSpaltenUndBehaeltDieEintraege() throws Exception {
		List<TrainingTeilnehmerZeile> zeilen = List.of(zeile(M1, "1", "", ""), zeile(M1, "1", "", ""),
				zeile(M2, "", "", "").mitAnwesenheit(false, ""), zeile(M2, "2", "", ""));
		vorbereiten(zeilen);
		XSpreadsheet blatt = teilnehmerBlatt();
		assertThat(TrainingWunschgegnerSpalten.blattOhneSpalten(wkingSpreadsheet)).isEmpty();
		// Layout vor 5.50.20
		Lo.qi(XColumnRowRange.class, blatt).getColumns().removeByIndex(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER, 2);
		assertThat(TrainingWunschgegnerSpalten.blattOhneSpalten(wkingSpreadsheet)).isPresent();

		TrainingWunschgegnerSpalten.fuegeEin(wkingSpreadsheet, blatt);

		assertThat(TrainingWunschgegnerSpalten.blattOhneSpalten(wkingSpreadsheet)).as("umgestellt").isEmpty();
		assertThat(TrainingTeilnehmerBlatt.lese(blatt, doc)).isEqualTo(zeilen);
		assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER,
				TrainingTeilnehmerBlatt.ERSTE_KOPFZEILE))).isEqualTo(I18n.get("training.spalte.wunschgegner"));
		assertThat(spalteSichtbar(blatt, TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER)).isTrue();
		assertThat(spalteSichtbar(blatt, TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION)).isTrue();
		assertThat(spalteSichtbar(blatt, TrainingTeilnehmerBlatt.SPALTE_SPIELER_NR)).isFalse();
		assertThat(SheetMetadataHelper.findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_TRAINING_TEILNEHMER)).isPresent();
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	/** Je Datenzeile Text, Schriftfarbe und rot markierte Zellen. */
	private void pruefeHinweise(TrainingHinweis... erwartet) throws Exception {
		XSpreadsheet blatt = teilnehmerBlatt();
		for (int index = 0; index < erwartet.length; index++) {
			int zeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE + index;
			TrainingHinweis.Art art = erwartet[index].art();
			assertThat(sheetHlp.getTextFromCell(blatt, Position.from(TrainingTeilnehmerBlatt.SPALTE_HINWEIS, zeile)))
					.as("Hinweis in Zeile %d", index).isEqualTo(erwartet[index].text());
			assertThat(FehlerregelAuswertung.greift(blatt, TrainingTeilnehmerBlatt.SPALTE_HINWEIS, zeile))
					.as("rote Schrift in Zeile %d", index).isEqualTo(art == TrainingHinweis.Art.FEHLER_WUNSCH
							|| art == TrainingHinweis.Art.FEHLER_SPIELER);
			for (int spalte : new int[] { TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER,
					TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION }) {
				assertThat(FehlerregelAuswertung.greift(blatt, spalte, zeile)).as("Wunschgegner rot in Zeile %d", index)
						.isEqualTo(art == TrainingHinweis.Art.FEHLER_WUNSCH);
			}
		}
	}

	/** Anwesender Spieler mit fortlaufender Spieler-Nr. */
	private TrainingTeilnehmerZeile zeile(String mannschaft, String formation, String gegner, String gegnerFormation) {
		int nr = naechsteNr++;
		return new TrainingTeilnehmerZeile(mannschaft, "Spieler", String.valueOf(nr), true, formation,
				new TrainingWunschEintrag(gegner, gegnerFormation), nr);
	}

	private void vorbereiten(List<TrainingTeilnehmerZeile> zeilen) throws GenerateException {
		new TrainingTagVorbereiten(wkingSpreadsheet,
				new TrainingVorbereitung(5, "Boulefreunde", List.of(11, 12), VEREINSMANNSCHAFTEN, zeilen)).doRun();
	}

	private void naechsteRunde() throws GenerateException {
		new TrainingRundeAuslosen(wkingSpreadsheet, TrainingRundeAuslosen.Modus.NAECHSTE_RUNDE).doRun();
	}

	private XSpreadsheet teilnehmerBlatt() {
		return TrainingTeilnehmerBlatt.finde(doc).orElseThrow();
	}

	private List<RowData> verlaufZeilen(int runde) {
		return RangeHelper.from(TrainingRunden.finde(doc, runde).orElseThrow(), doc,
				RangePosition.from(TrainingRundeAuslosen.ERSTE_SPALTE_NR, TrainingRundeAuslosen.ERSTE_SPIELZEILE,
						TrainingRundeAuslosen.SPALTE_WUNSCH_B, TrainingRundeAuslosen.ERSTE_SPIELZEILE + 1))
				.getDataFromRange();
	}

	/** Spieler-Nr der Formation, die gegen den Spieler {@code nr} spielt. */
	private List<Integer> gegnerNr(int runde, int nr) {
		for (RowData zeile : verlaufZeilen(runde)) {
			List<Integer> a = nummern(zeile, 0);
			List<Integer> b = nummern(zeile, 3);
			if (a.contains(nr)) {
				return b;
			}
			if (b.contains(nr)) {
				return a;
			}
		}
		return List.of();
	}

	private static List<Integer> nummern(RowData zeile, int ersteSpalte) {
		List<Integer> nummern = new ArrayList<>();
		for (int spalte = ersteSpalte; spalte < ersteSpalte + 3; spalte++) {
			if (zeile.get(spalte).getIntVal(0) > 0) {
				nummern.add(zeile.get(spalte).getIntVal(0));
			}
		}
		return nummern;
	}

	private List<String> vermerke(int runde) {
		List<String> vermerke = new ArrayList<>();
		for (RowData zeile : verlaufZeilen(runde)) {
			for (int spalte = 6; spalte <= 7; spalte++) {
				String text = zeile.get(spalte).getStringVal();
				if (text != null && !text.isEmpty()) {
					vermerke.add(text);
				}
			}
		}
		return vermerke;
	}

	/** Zweite Zeile der Bilanz; die Runde hat zwei Spiele. */
	private String wunschBilanz(int runde) {
		return sheetHlp.getTextFromCell(TrainingRunden.finde(doc, runde).orElseThrow(),
				Position.from(TrainingRundeAuslosen.SPALTE_BAHN, TrainingRundeAuslosen.ERSTE_SPIELZEILE + 4));
	}

	private static boolean spalteSichtbar(XSpreadsheet blatt, int spalte) throws Exception {
		XIndexAccess spalten = Lo.qi(XIndexAccess.class, Lo.qi(XColumnRowRange.class, blatt).getColumns());
		return (Boolean) Lo.qi(XPropertySet.class, spalten.getByIndex(spalte)).getPropertyValue("IsVisible");
	}
}
