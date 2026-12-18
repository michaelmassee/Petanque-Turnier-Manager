/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training.konfiguration;

import de.petanqueturniermanager.basesheet.konfiguration.BaseKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.konfiguration.IPropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.training.TrainingLogo;

/**
 * Konfiguration des Trainings. Wie bei den Turnieren stehen die Werte in den Dokument-Properties und werden über die
 * Konfigurationsdialoge gepflegt; jeder Training-Befehl aktualisiert vor dem Lauf Turniersystem und Seitenvorlagen.
 */
public class TrainingKonfigurationSheet extends BaseKonfigurationSheet implements ITrainingPropertiesSpalte {

	private final TrainingPropertiesSpalte propertiesSpalte;

	public TrainingKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, TurnierSystem.TRAINING);
		propertiesSpalte = new TrainingPropertiesSpalte(this);
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return this;
	}

	/** Wird nur über {@link #update()} genutzt, nie als eigener Befehl gestartet. */
	@Override
	protected void doRun() {
		// bewusst leer: Training hat keinen Befehl, der die Konfiguration selbst ausführt
	}

	@Override
	public IPropertiesSpalte getPropertiesSpalte() {
		return propertiesSpalte;
	}

	@Override
	protected void initPageStylesTurnierSystem() {
		PageStyleHelper.from(this, PageStyle.PETTURNMNGR).initDefaultFooter()
				.setHeaderLeft(getKopfZeileLinks())
				.setHeaderCenter(getKopfZeileMitte())
				.setHeaderRight(getKopfZeileRechts())
				.setKopfzeilenLogo(TrainingLogo.vonMeinVerein())
				.create();
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeGerade() {
		return propertiesSpalte.getSpielRundeHintergrundFarbeGerade();
	}

	@Override
	public Integer getSpielRundeHintergrundFarbeUnGerade() {
		return propertiesSpalte.getSpielRundeHintergrundFarbeUnGerade();
	}

	@Override
	public Integer getSpielRundeHeaderFarbe() {
		return propertiesSpalte.getSpielRundeHeaderFarbe();
	}

	@Override
	public SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle() {
		return propertiesSpalte.getSpielRundeHintergrundFarbeGeradeStyle();
	}

	@Override
	public SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle() {
		return propertiesSpalte.getSpielRundeHintergrundFarbeUnGeradeStyle();
	}

	@Override
	public SpielrundeSpielbahn getSpielrundeSpielbahn() {
		return propertiesSpalte.getSpielrundeSpielbahn();
	}

	@Override
	public int getAnzahlSpiele() {
		return propertiesSpalte.getAnzahlSpiele();
	}

	/** Anzahl der Spiele des Tages (1 bis 3), z.&nbsp;B. für Tests. */
	public void setAnzahlSpiele(int anzahl) {
		propertiesSpalte.setAnzahlSpiele(anzahl);
	}

	@Override
	public int getAnzahlBahnen() {
		return propertiesSpalte.getAnzahlBahnen();
	}

	@Override
	public String getGesperrteBahnen() {
		return propertiesSpalte.getGesperrteBahnen();
	}

	@Override
	public String getKopfZeileLinks() {
		return propertiesSpalte.getKopfZeileLinks();
	}

	@Override
	public String getKopfZeileMitte() {
		return propertiesSpalte.getKopfZeileMitte();
	}

	@Override
	public String getKopfZeileRechts() {
		return propertiesSpalte.getKopfZeileRechts();
	}
}
