/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko;

import com.sun.star.sheet.XCalculatable;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeKonstanten;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.NewTestDatenValidator;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.ko.konfiguration.KoKonfigurationSheet;
import de.petanqueturniermanager.ko.meldeliste.KoMeldeListeSheetTestDaten;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Erstellt ein vollständiges K.-O.-Testturnier ohne Dialoge:<br>
 * Konfiguration + Meldeliste (mit Testdaten) + Turnierbaum (mit Bahnnummern).<br>
 * <br>
 * Varianten:
 * <ul>
 *   <li>8 Teams – Viertelfinale → Halbfinale → Finale</li>
 *   <li>16 Teams – Achtelfinale → … → Finale</li>
 *   <li>10 Teams – Cadrage (Teams 7–10) → Achtelfinale → … → Finale</li>
 * </ul>
 */
public class KoTurnierTestDaten extends SheetRunner implements ISheet, MeldeListeKonstanten {

	private final int anzTeams;
	private final boolean anwurfAuslosen;
	private final KoMeldeListeSheetTestDaten meldeListeTestDaten;
	private final KoTurnierbaumSheet turnierbaumSheet;

	public KoTurnierTestDaten(WorkingSpreadsheet workingSpreadsheet, int anzTeams) {
		this(workingSpreadsheet, anzTeams, false);
	}

	/**
	 * @param anwurfAuslosen „Anwurf auslosen“ vor dem Erzeugen des Turnierbaums einschalten
	 */
	public KoTurnierTestDaten(WorkingSpreadsheet workingSpreadsheet, int anzTeams, boolean anwurfAuslosen) {
		super(workingSpreadsheet, TurnierSystem.KO, "KO-Turnier-Testdaten");
		this.anzTeams = anzTeams;
		this.anwurfAuslosen = anwurfAuslosen;
		meldeListeTestDaten = new KoMeldeListeSheetTestDaten(workingSpreadsheet, anzTeams);
		turnierbaumSheet = new KoTurnierbaumSheet(workingSpreadsheet);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return getSheetHelper().findByName(SheetNamen.meldeliste());
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	@Override
	protected KoKonfigurationSheet getKonfigurationSheet() {
		return new KoKonfigurationSheet(getWorkingSpreadsheet());
	}

	/**
	 * Öffentlicher Einstiegspunkt für Tests: generiert das vollständige K.-O.-Turnier
	 * ohne Dialoge direkt auf dem aktuellen Dokument.
	 */
	public void generate() throws GenerateException {
		doRun();
	}

	@Override
	protected void doRun() throws GenerateException {
		if (!NewTestDatenValidator.from(getWorkingSpreadsheet(), getSheetHelper(), TurnierSystem.KO)
				.prefix(getLogPrefix()).validateFuerTestdaten()) {
			return;
		}

		// 1. Konfiguration
		var konfig = getKonfigurationSheet();
		konfig.setMeldeListeTeamnameAnzeigen(true);
		konfig.setSpielbaumSpielbahn(SpielrundeSpielbahn.N);
		if (anwurfAuslosen) {
			konfig.setAnwurfAuslosen(true);
		}
		// Bei 16 Teams: 2 Gruppen à 8 erstellen (demonstriert Gruppen-Feature)
		if (anzTeams == 16) {
			konfig.setGruppenGroesse(8);
		}

		// 2. Meldeliste mit Testdaten füllen
		meldeListeTestDaten.erstelleMeldelisteWithTestdaten();

		// 3. Turnierbaum ohne Dialog erstellen
		turnierbaumSheet.erstelleTurnierbaumOhneDialog();

		// 4. Runde-1 + Cadrage-Ergebnisse in jeden Gruppen-Turnierbaum eintragen.
		//    Folgerunden lösen sich danach automatisch via WENN-Sieger-Formeln auf.
		ergebnisseInAlleTurnierbaeumeEintragen();

		// 5. Kopfzeile und Werbefußzeile setzen
		konfig.setKopfZeileMitte(getTurnierSystem().getBezeichnung());
		konfig.seitenstileAktualisieren();
	}

	/**
	 * Iteriert alle erzeugten Turnierbaum-Sheets (Einzel- oder Gruppen-Variante) und füllt
	 * Runde-1- und Cadrage-Scores. Anschließend wird global neu gerechnet, damit die
	 * Sieger-Formeln in den Folgerunden propagieren.
	 */
	private void ergebnisseInAlleTurnierbaeumeEintragen() throws GenerateException {
		var xDoc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
		String praefix = SheetNamen.koTurnierbaumEinzel();
		for (String sheetName : xDoc.getSheets().getElementNames()) {
			if (sheetName.startsWith(praefix)) {
				turnierbaumSheet.schreibeRunde1TestErgebnisse(sheetName);
			}
		}
		XCalculatable xCal = Lo.qi(XCalculatable.class, xDoc);
		if (xCal != null) {
			xCal.calculateAll();
		}
		// Nach Propagation der Runde-1-Sieger in die Folgerunden zusätzlich Scores für
		// Halbfinale, Finale etc. eintragen, damit der Bracket vollständig "gespielt" wird.
		for (String sheetName : xDoc.getSheets().getElementNames()) {
			if (sheetName.startsWith(praefix)) {
				turnierbaumSheet.schreibeFolgerundenTestErgebnisse(sheetName);
			}
		}
		if (xCal != null) {
			xCal.calculateAll();
		}
	}

}
