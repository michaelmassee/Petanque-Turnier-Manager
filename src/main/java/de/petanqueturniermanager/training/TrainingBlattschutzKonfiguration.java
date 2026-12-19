/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.cellstyle.CellStyleHelper;
import de.petanqueturniermanager.helper.cellstyle.EditierbareZelleHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.EditierbareZelleHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.IBlattschutzKonfiguration;
import de.petanqueturniermanager.helper.sheet.blattschutz.SheetSchutzInfo;
import de.petanqueturniermanager.training.konfiguration.TrainingKonfigurationSheet;

/**
 * Blattschutz des Trainings im Turniermodus, wie bei den Turnieren nur bei eingeschaltetem Turniermodus.
 * <ul>
 * <li><b>Teilnehmer:</b> Mannschaft (umsetzen), Anwesend und Formation</li>
 * <li><b>Training Auslosung:</b> Spielerzellen von Spiel 1 ohne die Zellen neben „spielfrei“; im Bahnmodus „Leere
 * Spalte“ zusätzlich die Bahnspalte aller Spiele</li>
 * </ul>
 */
public final class TrainingBlattschutzKonfiguration implements IBlattschutzKonfiguration {

	private static final TrainingBlattschutzKonfiguration INSTANCE = new TrainingBlattschutzKonfiguration();
	/** Mehr Zeilen hat das Auslosungsblatt nicht: drei Spiele mit Kopf und je höchstens einigen Dutzend Spielen. */
	private static final int MAX_ZEILEN_AUSLOSUNG = 1000;

	private TrainingBlattschutzKonfiguration() {
	}

	public static TrainingBlattschutzKonfiguration get() {
		return INSTANCE;
	}

	/** Die Blätter des Trainings: „Teilnehmer“ und „Training Auslosung“, soweit vorhanden. */
	static List<XSpreadsheet> blaetter(XSpreadsheetDocument dokument) {
		List<XSpreadsheet> blaetter = new ArrayList<>();
		TrainingTeilnehmerBlatt.finde(dokument).ifPresent(blaetter::add);
		auslosungsBlatt(dokument).ifPresent(blaetter::add);
		return blaetter;
	}

	@Override
	public void zelleStylesAktualisieren(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		CellStyleHelper.from(dokument, new EditierbareZelleHintergrundFarbeGeradeStyle(
				EditierbaresZelleFormatHelper.EDITIERBAR_GERADE_FARBE)).apply();
		CellStyleHelper.from(dokument, new EditierbareZelleHintergrundFarbeUnGeradeStyle(
				EditierbaresZelleFormatHelper.EDITIERBAR_UNGERADE_FARBE)).apply();
	}

	@Override
	public List<SheetSchutzInfo> berechneSchutzInfos(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		List<SheetSchutzInfo> infos = new ArrayList<>();
		TrainingTeilnehmerBlatt.finde(dokument).ifPresent(blatt -> infos.add(SheetSchutzInfo
				.mitEditierbarenBereichen(blatt, teilnehmerBereiche(TrainingTeilnehmerBlatt.lese(blatt, dokument).size()))));
		auslosungsBlatt(dokument).ifPresent(blatt -> {
			boolean bahnEditierbar = new TrainingKonfigurationSheet(ws).getSpielrundeSpielbahn() == SpielrundeSpielbahn.L;
			var daten = RangeHelper.from(blatt, dokument, RangePosition.from(TrainingAuslosen.SPALTE_BAHN,
					TrainingAuslosen.ZEILE_TITEL, TrainingAuslosen.LETZTE_SPALTE, MAX_ZEILEN_AUSLOSUNG)).getDataFromRange();
			infos.add(SheetSchutzInfo.mitEditierbarenBereichen(blatt, TrainingAuslosen.editierbareBereiche(daten,
					I18n.get("training.auslosung.spielfrei"), bahnEditierbar)));
		});
		return infos;
	}

	static List<RangePosition> teilnehmerBereiche(int anzahlZeilen) {
		if (anzahlZeilen == 0) {
			return List.of();
		}
		int ersteZeile = TrainingTeilnehmerBlatt.ERSTE_DATENZEILE;
		int letzteZeile = ersteZeile + anzahlZeilen - 1;
		return List.of(
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, ersteZeile,
						TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, letzteZeile),
				RangePosition.from(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, ersteZeile,
						TrainingTeilnehmerBlatt.SPALTE_FORMATION, letzteZeile));
	}

	private static Optional<XSpreadsheet> auslosungsBlatt(XSpreadsheetDocument dokument) {
		return SheetMetadataHelper.findeSheet(dokument, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG);
	}
}
