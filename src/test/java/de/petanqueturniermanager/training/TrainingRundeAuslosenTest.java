/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungErgebnis;
import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingFormationsBezug;
import de.petanqueturniermanager.algorithmen.training.TrainingRunde;
import de.petanqueturniermanager.algorithmen.training.TrainingSpiel;
import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.algorithmen.training.TrainingVerlauf;
import de.petanqueturniermanager.algorithmen.training.TrainingWunsch;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

class TrainingRundeAuslosenTest {

	@BeforeAll
	static void initI18n() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void teilnehmerEditierbarSindMannschaftAnwesendFormationUndWunschgegner() {
		int erste = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		assertThat(adressen(TrainingBlattschutzKonfiguration.teilnehmerBereiche(3))).containsExactly(
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, erste,
						TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, erste + 2).getAddress(),
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, erste,
						TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION, erste + 2).getAddress());
		assertThat(TrainingBlattschutzKonfiguration.teilnehmerBereiche(0)).isEmpty();
	}

	@Test
	void spielerNrStehtAusgeblendetRechtsNebenDenSpielern() {
		assertThat(TrainingRundeAuslosen.ERSTE_SPALTE_NR).isEqualTo(TrainingRundeAuslosen.LETZTE_SPALTE + 1);
		assertThat(TrainingRunden.verlaufBereich().getAddress()).startsWith("I3:P");
	}

	@Test
	void verlaufLiestBegegnungenBisZurErstenLeerenZeile() {
		RangeData daten = new RangeData();
		daten.add(zeile(1, 2, "", 3, 4, 5, "", "M|a|"));
		daten.add(zeile(6, 7, "", "", "", ""));
		daten.add(zeile("", "", "", "", "", ""));
		daten.add(zeile(8, 9, "", 10, 11, ""));
		TrainingVerlauf verlauf = TrainingVerlauf.leer();

		TrainingRunden.trageEin(daten, verlauf);

		assertThat(verlauf.istLeer()).isFalse();
		assertThat(verlauf.mitspieler(1, 2)).isOne();
		assertThat(verlauf.mitspieler(4, 5)).isOne();
		assertThat(verlauf.gegner(2, 5)).isOne();
		assertThat(verlauf.mitspieler(6, 7)).isOne();
		assertThat(verlauf.spielfrei(6)).isOne();
		assertThat(verlauf.spielfrei(1)).isZero();
		assertThat(verlauf.mitspieler(8, 9)).as("nach der Leerzeile endet die Runde").isZero();
	}

	@Test
	void bilanzNenntErfuellteOffeneUndUngueltigeWunschgegner() {
		TrainingFormation a = formation("A", 1, 2);
		TrainingFormation b = formation("B", 3, 4);
		TrainingRunde runde = new TrainingRunde(1, List.of(new TrainingSpiel(1, a, b)), 0, 0);
		TrainingAuslosungErgebnis ergebnis = new TrainingAuslosungErgebnis(runde, 4, List.of(), List.of(),
				List.of(wunsch("A", "1", "B")), List.of(wunsch("B", "2", "C")));

		assertThat(TrainingRundeAuslosen.wunschBilanz(ergebnis, List.of("Anna Arm"))).isEqualTo(
				"Wunschgegner erfüllt: A/1 · Wunschgegner offen: B/2 · "
						+ "Wunschgegner nicht berücksichtigt (siehe Hinweis im Blatt „Teilnehmer“): Anna Arm");
	}

	@Test
	void ohneWunschgegnerKeineWunschBilanz() {
		TrainingRunde runde = new TrainingRunde(1,
				List.of(new TrainingSpiel(1, formation("A", 1, 2), formation("B", 3, 4))), 0, 0);

		assertThat(TrainingRundeAuslosen.wunschBilanz(new TrainingAuslosungErgebnis(runde, 4, List.of(), List.of(),
				List.of(), List.of()), List.of())).isEmpty();
	}

	private static TrainingWunsch wunsch(String mannschaft, String formation, String ziel) {
		return new TrainingWunsch(new TrainingFormationsBezug(mannschaft, false, formation),
				new TrainingFormationsBezug(ziel, false, ""));
	}

	@Test
	void erfuellteWuenscheJeSpielerNennenRundeSpielUndZiel() {
		RangeData daten = new RangeData();
		daten.add(zeile(1, 2, "", 3, 4, 5, "", "M|a|"));
		daten.add(zeile(6, 7, "", 8, 9, "", "M|b|1", ""));
		daten.add(zeile("", "", "", "", "", "", "M|x|", ""));
		Map<Integer, List<String>> jeSpieler = new HashMap<>();

		TrainingRunden.sammleErfuellteWuensche(2, daten, jeSpieler);

		assertThat(jeSpieler).containsOnlyKeys(3, 4, 5, 6, 7).containsEntry(3, List.of("2.0B:M|a|"))
				.containsEntry(7, List.of("2.1A:M|b|1"));
		assertThat(TrainingRunden.erfuellteAusZelle(TrainingRunden.alsZelle(List.of("1.0:M|a|", "2.1:M|b|1"))))
				.containsExactly("1.0:M|a|", "2.1:M|b|1");
		assertThat(TrainingRunden.erfuellteAusZelle("")).isEmpty();
	}

	/** Beide Seiten wünschten dieselbe (eigene) Mannschaft: Nur wer zusammen spielte, hat den Eintrag gemeinsam. */
	@Test
	void erfuellteWuenscheUnterscheidenDieSeiten() {
		RangeData daten = new RangeData();
		daten.add(zeile(1, 2, "", 3, 4, "", "M|a|", "M|a|"));
		Map<Integer, List<String>> jeSpieler = new HashMap<>();

		TrainingRunden.sammleErfuellteWuensche(1, daten, jeSpieler);

		assertThat(jeSpieler.get(1)).isEqualTo(jeSpieler.get(2)).isNotEqualTo(jeSpieler.get(3));
		assertThat(jeSpieler.get(3)).isEqualTo(jeSpieler.get(4));

		// Partnerwechsel: 1+3 und 2+4 hatten den Wunsch noch nie gemeinsam erfüllt, 1+2 schon
		assertThat(hinweise(jeSpieler, "1", "2", "1", "2")).extracting(TrainingHinweis::art)
				.containsOnly(TrainingHinweis.Art.KEINER);
		assertThat(hinweise(jeSpieler, "1", "1", "2", "2")).extracting(TrainingHinweis::art)
				.containsOnly(TrainingHinweis.Art.INFO);
	}

	/** Spieler 1 bis 4 der Mannschaft A mit diesen Formationen; alle wünschen die eigene Mannschaft. */
	private static List<TrainingHinweis> hinweise(Map<Integer, List<String>> jeSpieler, String... formationen) {
		List<TrainingTeilnehmerZeile> zeilen = IntStream.rangeClosed(1, formationen.length)
				.mapToObj(nr -> new TrainingTeilnehmerZeile("A", "Spieler", String.valueOf(nr), true,
						formationen[nr - 1], new TrainingWunschEintrag("A", ""), nr))
				.toList();
		return TrainingHinweise.aus(zeilen,
				zeilen.stream().map(zeile -> jeSpieler.getOrDefault(zeile.spielerNr(), List.of())).toList());
	}

	@Test
	void rundenNrAusDemMetadatenSchluessel() {
		assertThat(TrainingRunden.rundeNrAusSchluessel(SheetMetadataHelper.schluesselTrainingRunde(12))).isEqualTo(12);
		assertThat(TrainingRunden.rundeNrAusSchluessel(SheetMetadataHelper.SCHLUESSEL_TRAINING_RUNDE_PREFIX + "x__"))
				.isZero();
	}

	@Test
	void bilanzNenntWiederholungenUndSpielfrei() {
		TrainingFormation a = formation("A", 1, 2);
		TrainingFormation b = formation("B", 3, 4);
		TrainingFormation frei = formation("A", 5, 6);
		TrainingRunde runde = new TrainingRunde(2,
				List.of(new TrainingSpiel(1, a, b), new TrainingSpiel(2, frei, null)), 3, 1);

		String bilanz = TrainingRundeAuslosen.bilanz(new TrainingAuslosungErgebnis(runde, 6, List.of(), List.of(), List.of(),
				List.of()));

		assertThat(bilanz).isEqualTo("6 Spieler · 3 Doubletten · 0 Tripletten · 1 Mitspieler-Paare wie in einer "
				+ "früheren Runde · 3 Gegner-Paare wie in einer früheren Runde · Es geht nicht auf: eine Formation hat "
				+ "spielfrei");
	}

	@Test
	void bilanzOhneAuffaelligkeitenNurMitKennzahlen() {
		TrainingRunde runde = new TrainingRunde(1,
				List.of(new TrainingSpiel(1, formation("A", 1, 2), formation("B", 3, 4))), 0, 0);

		assertThat(TrainingRundeAuslosen.bilanz(new TrainingAuslosungErgebnis(runde, 4, List.of(), List.of(), List.of(),
				List.of())))
				.isEqualTo("4 Spieler · 2 Doubletten · 0 Tripletten");
	}

	private static TrainingFormation formation(String mannschaft, int... nummern) {
		return new TrainingFormation(mannschaft, Arrays.stream(nummern)
				.mapToObj(nr -> TrainingTeilnehmer.stammspieler(nr, "S" + nr, mannschaft, "")).toList(), false, false);
	}

	private static List<String> adressen(List<RangePosition> bereiche) {
		return bereiche.stream().map(RangePosition::getAddress).toList();
	}

	private static RowData zeile(Object... werte) {
		return new RowData(werte);
	}

	@Test
	void dritteSpalteJeMannschaftsseiteNachTriplette() {
		// Mannschaft A nur Doubletten, eine Triplette steht bei Mannschaft B
		List<TrainingSpiel> spiele = List.of(new TrainingSpiel(1, formation("A", 1, 2), formation("B", 3, 4)),
				new TrainingSpiel(2, formation("A", 5, 6), formation("B", 7, 8, 9)));

		assertThat(TrainingRundeAuslosen.hatTripletteInMannschaftA(spiele)).isFalse();
		assertThat(TrainingRundeAuslosen.hatTripletteInMannschaftB(spiele)).isTrue();
	}

	@Test
	void spielfreieTripletteZaehltBeiMannschaftA() {
		List<TrainingSpiel> spiele = List.of(new TrainingSpiel(1, formation("A", 1, 2, 3), null));

		assertThat(TrainingRundeAuslosen.hatTripletteInMannschaftA(spiele)).isTrue();
		assertThat(TrainingRundeAuslosen.hatTripletteInMannschaftB(spiele)).isFalse();
	}
}
