/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.stream.Collectors;

import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Menü „Start (neuer Trainingstag)“: markiert das Dokument als Training (erst nach einer eventuellen
 * Überschreib-Rückfrage), merkt sich Verein, gewählte Mannschaften
 * und die Namen aller Vereinsmannschaften (Auswahl der Spalte „Mannschaft“) und baut
 * das Blatt „Teilnehmer“ aus der Spieler-DB neu auf – Anwesend und Formation leer, ohne Gäste. Eine vorhandene
 * Auslosung wird gelöscht.
 */
public class TrainingTagVorbereiten extends AbstractTrainingSheetRunner {

	/** Dokument-Property: Nr des Vereins in der Spieler-DB. */
	public static final String PROPERTY_VEREIN = "PTM Training Verein";
	/** Dokument-Property: Nummern der gewählten Vereinsmannschaften, durch Komma getrennt. */
	public static final String PROPERTY_MANNSCHAFTEN = "PTM Training Mannschaften";
	/** Dokument-Property: Namen aller Mannschaften des Vereins, Auswahl der Spalte „Mannschaft“. */
	public static final String PROPERTY_VEREINSMANNSCHAFTEN = "PTM Training Vereinsmannschaften";

	private final TrainingVorbereitung vorbereitung;

	public TrainingTagVorbereiten(WorkingSpreadsheet workingSpreadsheet, TrainingVorbereitung vorbereitung) {
		super(workingSpreadsheet, "TrainingVorbereiten");
		this.vorbereitung = vorbereitung;
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return teilnehmerBlatt();
	}

	/**
	 * Die Konfiguration (Turniersystem „Training“, Seitenvorlagen) wird erst nach der Überschreib-Rückfrage
	 * aktualisiert: Lehnt der Anwender das Ersetzen eines fremden Blatts „Teilnehmer“ ab, bleibt das Dokument
	 * unverändert und wird nicht zum Trainingsdokument.
	 */
	@Override
	protected boolean isUpdateKonfigurationSheetBeforeDoRun() {
		return false;
	}

	@Override
	protected void fuehreAus() throws GenerateException {
		processBoxinfo("processbox.erstelle.sheet", SheetNamen.trainingTeilnehmer());
		NewSheet teilnehmer = erstelleTeilnehmerBlatt();
		if (!istEigenesTeilnehmerBlatt(teilnehmer.getSheet())) {
			// fremdes Blatt gleichen Namens, Überschreiben abgelehnt: nichts verändern
			return;
		}
		getKonfigurationSheet().update();
		merkeAuswahl();
		loescheAuslosung();
		String datum = LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
		TrainingTeilnehmerBlatt.schreibeKopf(blatt(teilnehmer.getSheet()),
				I18n.get("training.teilnehmer.titel", vorbereitung.vereinName(), datum));
		TrainingTeilnehmerBlatt.schreibeDaten(blatt(teilnehmer.getSheet()), vorbereitung.zeilen(),
				vorbereitung.vereinsmannschaften());
	}

	/**
	 * Das eigene Teilnehmer-Blatt wird ohne Rückfrage weiterverwendet und neu befüllt. Ein fremdes Blatt gleichen
	 * Namens (ohne Training-Metadaten) wird nur nach der üblichen Überschreib-Rückfrage ersetzt.
	 */
	private NewSheet erstelleTeilnehmerBlatt() throws GenerateException {
		// nurLesend: vor der Rückfrage darf das Lesen der Tab-Farbe keine fehlende Property im Dokument anlegen
		int tabFarbe = DocumentPropertiesHelper.nurLesend(() -> getKonfigurationSheet().getMeldelisteTabFarbe());
		NewSheet neu = NewSheet.from(this, SheetNamen.trainingTeilnehmer(),
				SheetMetadataHelper.SCHLUESSEL_TRAINING_TEILNEHMER).pos(DefaultSheetPos.TRAINING_TEILNEHMER)
				.tabColor(tabFarbe).hideGrid().setDocVersionWhenNew()
				.setActiv();
		if (!hatFremdesBlattGleichenNamens()) {
			neu.useIfExist();
		}
		return neu.create();
	}

	private boolean hatFremdesBlattGleichenNamens() throws GenerateException {
		XSpreadsheet gleichnamig = getSheetHelper().findByName(SheetNamen.trainingTeilnehmer());
		return gleichnamig != null && !istEigenesTeilnehmerBlatt(gleichnamig);
	}

	private boolean istEigenesTeilnehmerBlatt(XSpreadsheet sheet) {
		return sheet != null && SheetMetadataHelper.istRegistriertesSheet(dokument(), sheet,
				SheetMetadataHelper.SCHLUESSEL_TRAINING_TEILNEHMER);
	}

	private void loescheAuslosung() throws GenerateException {
		var auslosung = SheetMetadataHelper.findeSheet(dokument(), SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG);
		if (auslosung.isPresent()) {
			getSheetHelper().removeSheet(Lo.qi(XNamed.class, auslosung.get()).getName());
		}
	}

	private void merkeAuswahl() {
		DocumentPropertiesHelper eigenschaften = new DocumentPropertiesHelper(getWorkingSpreadsheet());
		eigenschaften.setIntProperty(PROPERTY_VEREIN, vorbereitung.vereinNr());
		eigenschaften.setStringProperty(PROPERTY_MANNSCHAFTEN,
				vorbereitung.mannschaftNrs().stream().map(String::valueOf).collect(Collectors.joining(",")));
		eigenschaften.setStringProperty(PROPERTY_VEREINSMANNSCHAFTEN,
				TrainingMannschaften.alsProperty(vorbereitung.vereinsmannschaften()));
	}
}
