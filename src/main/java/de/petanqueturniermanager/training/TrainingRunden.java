/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingVerlauf;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Die Rundenblätter eines Trainingstags („Training n. Runde“): finden, zählen und als {@link TrainingVerlauf} lesen.
 * Jedes Rundenblatt führt neben den Namen ausgeblendet die Spieler-Nr je Spielerzelle; nur sie identifiziert einen
 * Spieler über die Runden.
 */
public final class TrainingRunden {

	/** Mehr Begegnungen hat eine Runde nicht. */
	private static final int MAX_SPIELE = 500;

	private TrainingRunden() {
	}

	public static String schluessel(int rundeNr) {
		return SheetMetadataHelper.schluesselTrainingRunde(rundeNr);
	}

	public static Optional<XSpreadsheet> finde(XSpreadsheetDocument dokument, int rundeNr) {
		return SheetMetadataHelper.findeSheet(dokument, schluessel(rundeNr));
	}

	/** Nummer der höchsten vorhandenen Runde; 0, wenn es noch keine gibt. */
	public static int letzteRundeNr(XSpreadsheetDocument dokument) {
		return Arrays.stream(SheetMetadataHelper.getSchluesselMitPrefix(dokument,
				SheetMetadataHelper.SCHLUESSEL_TRAINING_RUNDE_PREFIX)).mapToInt(TrainingRunden::rundeNrAusSchluessel)
				.filter(nr -> nr > 0 && finde(dokument, nr).isPresent()).max().orElse(0);
	}

	/** Alle vorhandenen Rundenblätter in Rundenfolge. */
	public static List<XSpreadsheet> alle(XSpreadsheetDocument dokument) {
		List<XSpreadsheet> blaetter = new ArrayList<>();
		for (int nr = 1; nr <= letzteRundeNr(dokument); nr++) {
			finde(dokument, nr).ifPresent(blaetter::add);
		}
		return blaetter;
	}

	/** Die Runden 1 bis {@code bisRundeNr} - 1 als Verlauf für die Auslosung der Runde {@code bisRundeNr}. */
	public static TrainingVerlauf leseVerlauf(XSpreadsheetDocument dokument, int bisRundeNr) {
		TrainingVerlauf verlauf = TrainingVerlauf.leer();
		for (int nr = 1; nr < bisRundeNr; nr++) {
			finde(dokument, nr).ifPresent(blatt -> trageEin(RangeHelper.from(blatt, dokument, verlaufBereich())
					.getDataFromRange(), verlauf));
		}
		return verlauf;
	}

	/** Bereich der ausgeblendeten Spalten (Spieler-Nr, erfüllte Wunschgegner) aller möglichen Spielzeilen. */
	static RangePosition verlaufBereich() {
		return RangePosition.from(TrainingRundeAuslosen.ERSTE_SPALTE_NR, TrainingRundeAuslosen.ERSTE_SPIELZEILE,
				TrainingRundeAuslosen.SPALTE_WUNSCH_B, TrainingRundeAuslosen.ERSTE_SPIELZEILE + MAX_SPIELE - 1);
	}

	/**
	 * Trägt die Begegnungen eines Rundenblatts ein: je Zeile die Spieler-Nr von Formation A, dann von Formation B,
	 * danach der erfüllte Wunschgegner von A und von B (leer ohne Wunsch und in Runden älterer Plugin-Versionen). Die erste Zeile ohne Spieler in A beendet die Runde; ohne Spieler in B hatte A spielfrei.
	 */
	static void trageEin(RangeData daten, TrainingVerlauf verlauf) {
		for (RowData zeile : daten) {
			List<Integer> seiteA = nummern(zeile, 0);
			if (seiteA.isEmpty()) {
				return;
			}
			List<Integer> seiteB = nummern(zeile, TrainingFormation.TRIPLETTE);
			verlauf.trageSpielEin(seiteA, seiteB);
			trageWunschEin(zeile, TrainingRundeAuslosen.SPALTE_WUNSCH_A, seiteA, verlauf);
			trageWunschEin(zeile, TrainingRundeAuslosen.SPALTE_WUNSCH_B, seiteB, verlauf);
		}
	}

	private static void trageWunschEin(RowData zeile, int blattSpalte, List<Integer> formation,
			TrainingVerlauf verlauf) {
		int spalte = blattSpalte - TrainingRundeAuslosen.ERSTE_SPALTE_NR;
		String ziel = spalte < zeile.size() ? zeile.get(spalte).getStringVal() : null;
		if (ziel != null && !ziel.isBlank()) {
			verlauf.trageErfuelltenWunschEin(formation, ziel);
		}
	}

	private static List<Integer> nummern(RowData zeile, int ersteSpalte) {
		List<Integer> nummern = new ArrayList<>();
		for (int spalte = ersteSpalte; spalte < ersteSpalte + TrainingFormation.TRIPLETTE
				&& spalte < zeile.size(); spalte++) {
			int nr = zeile.get(spalte).getIntVal(0);
			if (nr > 0) {
				nummern.add(nr);
			}
		}
		return nummern;
	}

	static int rundeNrAusSchluessel(String schluessel) {
		String rest = schluessel.substring(SheetMetadataHelper.SCHLUESSEL_TRAINING_RUNDE_PREFIX.length());
		if (rest.endsWith(SheetMetadataHelper.SCHLUESSEL_SUFFIX)) {
			rest = rest.substring(0, rest.length() - SheetMetadataHelper.SCHLUESSEL_SUFFIX.length());
		}
		return rest.matches("\\d+") ? Integer.parseInt(rest) : 0;
	}
}
