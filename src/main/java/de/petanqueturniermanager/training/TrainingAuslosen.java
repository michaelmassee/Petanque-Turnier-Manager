/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;

import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungErgebnis;
import de.petanqueturniermanager.algorithmen.training.TrainingAuslosungException;
import de.petanqueturniermanager.algorithmen.training.TrainingFormation;
import de.petanqueturniermanager.algorithmen.training.TrainingSpiel;
import de.petanqueturniermanager.algorithmen.training.TrainingTeilnehmer;
import de.petanqueturniermanager.algorithmen.training.TrainingsAuslosung;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.pagestyle.PageProperties;
import de.petanqueturniermanager.helper.pagestyle.PageStyleDef;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Menü „Auslosen“: lost die Anwesenden des Blatts „Teilnehmer“ aus und schreibt das Blatt
 * „Training Auslosung“. Eine vorhandene Auslosung wird nach Rückfrage überschrieben. Ein anwesender Spieler ohne
 * Spieler-Nr (nicht aus der Spieler-DB) bricht mit Angabe der Zeile ab.
 */
public class TrainingAuslosen extends AbstractTrainingSheetRunner {

	static final int SPALTE_SPIEL = 0;
	static final int SPALTE_GEGEN = 5;
	static final int LETZTE_SPALTE = 9;

	static final int ZEILE_TITEL = 0;
	static final int ZEILE_BILANZ = 1;
	static final int ZEILE_KOPF = 3;
	static final int ERSTE_SPIELZEILE = 4;

	static final String FEST_SYMBOL = "★";
	private static final String TRENNER = " · ";
	private static final String PAGE_STYLE = "PTM Training";
	private static final int TAB_FARBE = 0xFFE699;

	public TrainingAuslosen(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, "TrainingAuslosen");
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return SheetMetadataHelper.findeSheet(dokument(), SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG)
				.orElse(null);
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		List<TrainingTeilnehmerZeile> teilnehmer = TrainingTeilnehmerBlatt.lese(teilnehmerBlatt(), dokument());
		pruefeHerkunftAusDb(teilnehmer);
		List<TrainingTeilnehmer> anwesende = teilnehmer.stream().filter(TrainingTeilnehmerZeile::anwesend)
				.map(TrainingTeilnehmerZeile::alsTeilnehmer).toList();
		TrainingAuslosungErgebnis ergebnis = auslosen(anwesende);

		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingAuslosung());
		NewSheet blatt = NewSheet.from(this, SheetNamen.trainingAuslosung(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG).pos(DefaultSheetPos.TRAINING_AUSLOSUNG)
				.tabColor(TAB_FARBE).hideGrid().setActiv().create();
		if (!blatt.isDidCreate()) {
			return;
		}
		schreibeKopfbereich(ergebnis);
		schreibeSpiele(ergebnis.spiele());
		formatiereSeite();
	}

	/**
	 * Spieler kommen nur aus der Spieler-DB. Die Zeilen werden lückenlos gelesen, der Index entspricht also der
	 * Datenzeile.
	 */
	private static void pruefeHerkunftAusDb(List<TrainingTeilnehmerZeile> teilnehmer) throws GenerateException {
		for (int index = 0; index < teilnehmer.size(); index++) {
			TrainingTeilnehmerZeile zeile = teilnehmer.get(index);
			if (zeile.anwesend() && !zeile.hatSpielerNr()) {
				throw new GenerateException(I18n.get("training.fehler.nicht.aus.db", zeile.name(),
						SheetNamen.trainingTeilnehmer(), TrainingTeilnehmerBlatt.zeileFuerMeldung(index)), true);
			}
		}
	}

	private static TrainingAuslosungErgebnis auslosen(List<TrainingTeilnehmer> anwesende) throws GenerateException {
		try {
			return new TrainingsAuslosung().auslosen(anwesende);
		} catch (TrainingAuslosungException e) {
			String meldung = switch (e.grund()) {
				case ZU_WENIGE_ANWESENDE -> I18n.get("training.fehler.zu.wenige", anwesende.size(),
						TrainingsAuslosung.MINDEST_ANWESENDE);
				case FORMATION_ZU_GROSS -> I18n.get("training.fehler.formation.zu.gross", e.mannschaft(),
						e.formation());
			};
			throw new GenerateException(meldung, true);
		}
	}

	// ── Kopfbereich ─────────────────────────────────────────────────────────────────────────

	private void schreibeKopfbereich(TrainingAuslosungErgebnis ergebnis) throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		String datum = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
		getSheetHelper().setStringValueInCell(StringCellValue
				.from(sheet, Position.from(SPALTE_SPIEL, ZEILE_TITEL), I18n.get("training.auslosung.titel", datum))
				.setEndPosMergeSpalte(LETZTE_SPALTE)
				.setCellProperties(CellProperties.from().setCharWeight(FontWeight.BOLD).setCharHeight(16)));
		getSheetHelper().setStringValueInCell(StringCellValue
				.from(sheet, Position.from(SPALTE_SPIEL, ZEILE_BILANZ), bilanz(ergebnis))
				.setEndPosMergeSpalte(LETZTE_SPALTE));

		RowData kopf = new RowData();
		kopf.newString(I18n.get("training.auslosung.spalte.spiel"));
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		for (int nr = 1; nr <= TrainingFormation.TRIPLETTE; nr++) {
			kopf.newString(I18n.get("training.auslosung.spalte.spieler", nr));
		}
		kopf.newString("");
		kopf.newString(I18n.get("training.spalte.mannschaft"));
		for (int nr = 1; nr <= TrainingFormation.TRIPLETTE; nr++) {
			kopf.newString(I18n.get("training.auslosung.spalte.spieler", nr));
		}
		RangeData daten = new RangeData();
		daten.add(kopf);
		RangeHelper.from(this, RangePosition.from(SPALTE_SPIEL, ZEILE_KOPF, LETZTE_SPALTE, ZEILE_KOPF))
				.setDataInRange(daten).setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD)
						.setCellBackColor(TrainingFormat.KOPF_FARBE).setAllThinBorder());
	}

	static String bilanz(TrainingAuslosungErgebnis ergebnis) {
		List<String> teile = new ArrayList<>();
		teile.add(I18n.get("training.bilanz.basis", ergebnis.anzahlSpieler(), ergebnis.anzahlDoubletten(),
				ergebnis.anzahlTripletten()));
		if (ergebnis.anzahlDoubletteGegenTriplette() > 0) {
			teile.add(I18n.get("training.bilanz.dgegent", ergebnis.anzahlDoubletteGegenTriplette()));
		}
		if (ergebnis.anzahlInnerhalbEinerMannschaft() > 0) {
			teile.add(I18n.get("training.bilanz.innerhalb", ergebnis.anzahlInnerhalbEinerMannschaft()));
		}
		if (ergebnis.hatSpielfrei()) {
			teile.add(I18n.get("training.bilanz.spielfrei"));
		}
		if (!ergebnis.ohneVollstaendigeFormation().isEmpty()) {
			teile.add(I18n.get("training.bilanz.unvollstaendig", String.join(", ", ergebnis.ohneVollstaendigeFormation())));
		}
		if (ergebnis.spiele().stream().anyMatch(s -> s.a().fest() || s.b().map(TrainingFormation::fest).orElse(false))) {
			teile.add(I18n.get("training.bilanz.fest", FEST_SYMBOL));
		}
		return String.join(TRENNER, teile);
	}

	// ── Spiele ──────────────────────────────────────────────────────────────────────────────

	private void schreibeSpiele(List<TrainingSpiel> spiele) throws GenerateException {
		RangeData daten = new RangeData();
		for (TrainingSpiel spiel : spiele) {
			RowData zeile = daten.addNewRow();
			zeile.newInt(spiel.nr());
			schreibeFormation(zeile, spiel.a());
			zeile.newString(I18n.get("training.auslosung.gegen"));
			if (spiel.istSpielfrei()) {
				zeile.newString(I18n.get("training.auslosung.spielfrei"));
				for (int i = 0; i < TrainingFormation.TRIPLETTE; i++) {
					zeile.newEmpty();
				}
			} else {
				schreibeFormation(zeile, spiel.b().orElseThrow());
			}
		}
		RangePosition bereich = RangePosition.from(SPALTE_SPIEL, ERSTE_SPIELZEILE, LETZTE_SPALTE,
				ERSTE_SPIELZEILE + spiele.size() - 1);
		RangeHelper.from(this, bereich).setDataInRange(daten).setRangeProperties(RangeProperties.from().setAllThinBorder());
		RangeHelper.from(this, RangePosition.from(SPALTE_GEGEN, ERSTE_SPIELZEILE, SPALTE_GEGEN, bereich.getEndeZeile()))
				.setRangeProperties(RangeProperties.from().centerJustify());
		SheetHelper.faerbeZeilenAbwechselnd(this, bereich, TrainingFormat.ZEBRA_GERADE,
				TrainingFormat.ZEBRA_UNGERADE);
	}

	private static void schreibeFormation(RowData zeile, TrainingFormation formation) {
		zeile.newString(formation.fest() ? FEST_SYMBOL + " " + formation.mannschaft() : formation.mannschaft());
		for (int i = 0; i < TrainingFormation.TRIPLETTE; i++) {
			if (i < formation.spieler().size()) {
				zeile.newString(formation.spieler().get(i));
			} else {
				zeile.newEmpty();
			}
		}
	}

	private void formatiereSeite() throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		for (int spalte = SPALTE_SPIEL; spalte <= LETZTE_SPALTE; spalte++) {
			getSheetHelper().setOptimaleBreitePlusMarge(sheet, spalte, SheetHelper.OPTIMALE_BREITE_MARGE);
		}
		PageStyleHelper.from(this, new PageStyleDef(PAGE_STYLE, new PageProperties().querformatA4()))
				.initDefaultFooter().create().applytoSheet();
	}
}
