/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;

/**
 * Gemeinsame Basis der Training-Befehle. Training hat bewusst weder Konfigurationsblatt noch
 * Blattschutz; das Blatt, auf dem ein Befehl arbeitet, liefert {@link #getXSpreadSheet()}.
 */
abstract class AbstractTrainingSheetRunner extends SheetRunner implements ISheet {

	private static final int TAB_FARBE = 0xD9EAF7;
	/** Spaltenbreiten in 1/100 mm. */
	private static final int BREITE_MANNSCHAFT = 4500;
	private static final int BREITE_NAME = 6000;
	private static final int BREITE_KURZ = 2800;

	protected AbstractTrainingSheetRunner(WorkingSpreadsheet workingSpreadsheet, String logPrefix) {
		super(workingSpreadsheet, TurnierSystem.TRAINING, logPrefix);
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return null;
	}

	@Override
	protected boolean isUpdateKonfigurationSheetBeforeDoRun() {
		return false;
	}

	@Override
	public TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	protected XSpreadsheetDocument dokument() {
		return getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
	}

	protected XSpreadsheet stammspielerBlatt() throws GenerateException {
		return TrainingStammspielerBlatt.findeOderFehler(dokument());
	}

	/** Das Blatt im Namen dieses Befehls, für Helfer, die ein {@link ISheet} erwarten. */
	protected ISheet blatt(XSpreadsheet sheet) {
		return new TrainingBlatt(this, sheet);
	}

	/**
	 * Markiert das Dokument als Training und legt die Blätter „Mannschaften“ und „Stammspieler“ an; „Stammspieler“
	 * wird aktiv. Vorhandene Blätter werden nie überschrieben; fehlende Teile (Gast-Zeile, Nummern, Auswahllisten,
	 * Formate) werden ergänzt.
	 */
	protected void legeBlaetterAn() throws GenerateException {
		new DocumentPropertiesHelper(getWorkingSpreadsheet())
				.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, TurnierSystem.TRAINING.getId());

		NewSheet mannschaften = NewSheet.from(this, SheetNamen.trainingMannschaften(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_MANNSCHAFTEN).pos(DefaultSheetPos.TRAINING_MANNSCHAFTEN)
				.tabColor(TAB_FARBE).showGrid().useIfExist().setDocVersionWhenNew().create();
		if (mannschaften.isDidCreate()) {
			TrainingMannschaftenBlatt.schreibeKopf(blatt(mannschaften.getSheet()));
		}
		NewSheet stammspieler = NewSheet.from(this, SheetNamen.trainingStammspieler(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_STAMMSPIELER).pos(DefaultSheetPos.TRAINING_STAMMSPIELER)
				.tabColor(TAB_FARBE).showGrid().useIfExist().setActiv().create();
		ISheet stammspielerBlatt = blatt(stammspieler.getSheet());
		if (stammspieler.isDidCreate()) {
			schreibeStammspielerKopf(stammspielerBlatt);
		}
		TrainingMannschaftenBlatt.formatiereSpalten(blatt(mannschaften.getSheet()));
		abgleichen();
		TrainingStammspielerBlatt.setzeAuswahllisten(stammspielerBlatt);
		TrainingStammspielerBlatt.formatiereSpalten(stammspielerBlatt);
	}

	private static void schreibeStammspielerKopf(ISheet blatt) throws GenerateException {
		TrainingStammspielerBlatt.schreibeKopf(blatt);
		SheetHelper helper = blatt.getSheetHelper();
		XSpreadsheet sheet = blatt.getXSpreadSheet();
		helper.setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_MANNSCHAFT, BREITE_MANNSCHAFT);
		helper.setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_NAME, BREITE_NAME);
		helper.setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_ANWESEND, BREITE_KURZ);
		helper.setColumnWidth(sheet, TrainingStammspielerBlatt.SPALTE_FORMATION, BREITE_KURZ);
	}

	/**
	 * Stand von Mannschaften und Stammspielern zu Beginn eines Training-Befehls.
	 *
	 * @param mannschaften Mannschaften ohne Gast
	 * @param stammspieler alle Stammspieler, umbenannte Mannschaften bereits nachgezogen
	 */
	protected record Stand(List<TrainingMannschaft> mannschaften, List<TrainingStammspieler> stammspieler) {
	}

	/**
	 * Gleicht das Blatt „Mannschaften“ ab (Gast-Zeile, Nummern, UUIDs) und zieht umbenannte Mannschaften in den
	 * Spielerzeilen nach. Läuft zu Beginn jedes Training-Befehls.
	 */
	protected Stand abgleichen() throws GenerateException {
		List<TrainingMannschaft> mannschaften = TrainingMannschaftenBlatt
				.abgleichen(blatt(TrainingMannschaftenBlatt.findeOderFehler(dokument())));
		return new Stand(mannschaften, zieheUmbenennungNach(mannschaften, stammspielerBlatt()));
	}

	/**
	 * Stellt Spieler umbenannter Mannschaften auf den neuen Namen um und merkt sich die aktuellen Namen.
	 *
	 * @return alle Stammspieler nach der Umstellung
	 */
	protected List<TrainingStammspieler> zieheUmbenennungNach(List<TrainingMannschaft> mannschaften,
			XSpreadsheet stammspielerBlatt) throws GenerateException {
		List<TrainingStammspieler> stammspieler = TrainingStammspielerBlatt.lese(stammspielerBlatt, dokument());

		DocumentPropertiesHelper eigenschaften = new DocumentPropertiesHelper(getWorkingSpreadsheet());
		String bisher = eigenschaften.getStringProperty(TrainingUmbenennung.PROPERTY, "");
		TrainingUmbenennung.Ergebnis umbenannt = TrainingUmbenennung.wendeAn(stammspieler,
				TrainingUmbenennung.leseNamen(bisher), mannschaften);
		if (umbenannt.umgestellt() > 0) {
			TrainingStammspielerBlatt.schreibeDaten(blatt(stammspielerBlatt), umbenannt.stammspieler());
		}
		String aktuell = TrainingUmbenennung.alsJson(mannschaften);
		if (!aktuell.equals(bisher)) {
			eigenschaften.setStringProperty(TrainingUmbenennung.PROPERTY, aktuell);
		}
		return umbenannt.stammspieler();
	}
}
