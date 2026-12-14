/*
 * Erstellung 10.11.2019 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.konfiguration;

import java.util.Objects;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.comp.DocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.ptmonline.ErgebnisFreigabe;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.pagestyle.PageStyle;
import de.petanqueturniermanager.helper.pagestyle.PageStyleHelper;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * @author Michael Massee
 */
public abstract class BaseKonfigurationSheet extends SheetRunner implements IPropertiesSpalte, IKonfigurationSheet {

	/**
	 * @param workingSpreadsheet
	 */
	protected BaseKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet, TurnierSystem spielSystem) {
		super(workingSpreadsheet, spielSystem);
	}

	// Wird immer von Sheetrunner aufgerufen
	@Override
	public final void update() throws GenerateException {
		processBoxinfo("processbox.update.konfiguration");
		// validate SpielSystem
		validateSpielSystem();
		validateDocErstelltMitVersion();
		updateTurnierSystemInDocument();
		initPageStyles();
		initPageStylesTurnierSystem();
	}

	protected abstract void initPageStylesTurnierSystem();

	/**
	 * Wendet Seitenstile erneut an, ohne Validierung.
	 * Nützlich für Testdaten-Generierung, um Kopf- und Fußzeilen nach dem Setzen
	 * der Eigenschaften sofort zu übernehmen.
	 */
	public final void seitenstileAktualisieren() {
		initPageStyles();
		initPageStylesTurnierSystem();
	}

	private void initPageStyles() {
		// default page Style footer zeilen
		// sicher gehen das änderungen ankommen
		PageStyleHelper.from(this, PageStyle.PETTURNMNGR).initDefaultFooter().setFooterCenter(getFusszeileMitte())
				.setFooterLeft(getFusszeileLinks()).create();
	}

	private void updateTurnierSystemInDocument() {
		DocumentPropertiesHelper docPropHelper = new DocumentPropertiesHelper(getWorkingSpreadsheet());
		docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, getTurnierSystem().getId());
		docPropHelper.initBooleanPropertyIfAbsent(EditierbaresZelleFormatHelper.PROPERTY_KEY, true);
		// Vor jedem Lesen mit Standardwert: aus „Turnierleitung prüft“ darf nicht still „sofort“ werden (E-52).
		ErgebnisFreigabe.migriereAltenSchalter(docPropHelper);
	}

	private void validateSpielSystem() throws GenerateException {
		// Property im Document vorhanden ?
		DocumentPropertiesHelper docPropHelper = new DocumentPropertiesHelper(getWorkingSpreadsheet());
		int spielsystem = docPropHelper.getIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
				TurnierSystem.KEIN.getId());
		if (spielsystem > 0) { // 0 = Kein
			TurnierSystem turnierSystemAusDocument = TurnierSystem.findById(spielsystem);
			TurnierSystem turnierSystemAusSheet = getTurnierSystem();
			if (turnierSystemAusDocument != null && turnierSystemAusSheet.getId() != turnierSystemAusDocument.getId()) {
				de.petanqueturniermanager.helper.msgbox.ProcessBox.from()
						.fehler("Tabellenkalkulationsdokument wurde mit Turniersystem " + turnierSystemAusDocument
								+ " erstellt.");
				throw new GenerateException(I18n.get("error.turniersystem.stimmt.nicht", getTurnierSystem(), turnierSystemAusDocument));
			}
		}
	}

	/**
	 * Schreibt die Aktuelle Plugin Version im Dokument
	 * 
	 * @throws GenerateException
	 */
	public void setDocErstelltMitVersion() throws GenerateException {
		DocumentHelper.setDocErstelltMitVersion(getWorkingSpreadsheet());
	}

	private void validateDocErstelltMitVersion() throws GenerateException {
		DocumentPropertiesHelper docPropHelper = new DocumentPropertiesHelper(getWorkingSpreadsheet());

		TurnierSystem spielsystem = docPropHelper.getTurnierSystemAusDocument();

		// haben wir ein Turnier Dokument ?
		if (spielsystem != TurnierSystem.KEIN) {
			// Property im Document vorhanden ?
			String docVersion = docPropHelper.getStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION,
					"unbekannt");
			if ("unbekannt".equals(docVersion)) {
				DocumentHelper.setDocErstelltMitVersion(getWorkingSpreadsheet());
				return;
			}
			String pluginVersionNummer = ExtensionsHelper.from(getxContext()).getVersionNummer();
			boolean versionDoMatch = false;
			if (docVersion != null) {
				versionDoMatch = Objects.equals(docVersion, pluginVersionNummer);
			}

			if (!versionDoMatch) {
				getLogger().debug("Dokument Erstellt mit Version = " + docVersion);
				getLogger().debug("Plugin Version = " + pluginVersionNummer);

				String errMsg = "Dokument-Version '" + docVersion + "' stimmt nicht mit Plugin-Version '"
						+ pluginVersionNummer + "' überein";

				getLogger().warn("Das Turnier-Dokument wurde mit einer anderen PTM Plugin-Version erstellt");
				MessageBoxResult answer = MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO_CANCEL)
						.caption(errMsg)
						.message(I18n.get("msg.text.version.unterschied"))
						.show();

				if (answer == MessageBoxResult.CANCEL) {
					throw new GenerateException(errMsg);
				}
				if (answer == MessageBoxResult.YES) {
					DocumentHelper.setDocErstelltMitVersion(getWorkingSpreadsheet());
				}
			}
		}
	}

	@Override
	public final Integer getMeldeListeHintergrundFarbeGerade() {
		return getPropertiesSpalte().getMeldeListeHintergrundFarbeGerade();
	}

	@Override
	public final MeldungenHintergrundFarbeGeradeStyle getMeldeListeHintergrundFarbeGeradeStyle() {
		return getPropertiesSpalte().getMeldeListeHintergrundFarbeGeradeStyle();
	}

	@Override
	public final Integer getMeldeListeHintergrundFarbeUnGerade() {
		return getPropertiesSpalte().getMeldeListeHintergrundFarbeUnGerade();
	}

	@Override
	public final MeldungenHintergrundFarbeUnGeradeStyle getMeldeListeHintergrundFarbeUnGeradeStyle() {
		return getPropertiesSpalte().getMeldeListeHintergrundFarbeUnGeradeStyle();
	}

	@Override
	public final Integer getMeldeListeHeaderFarbe() {
		return getPropertiesSpalte().getMeldeListeHeaderFarbe();
	}

	@Override
	public final String getFusszeileLinks() {
		return getPropertiesSpalte().getFusszeileLinks();
	}

	@Override
	public final String getFusszeileMitte() {
		return getPropertiesSpalte().getFusszeileMitte();
	}

	@Override
	public final XSpreadsheet getXSpreadSheet() throws GenerateException {
		throw new GenerateException(I18n.get("error.nicht.erlaubt"));
	}

	@Override
	public final TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	@Override
	public final Integer getRanglisteHintergrundFarbeGerade() {
		return getPropertiesSpalte().getRanglisteHintergrundFarbeGerade();
	}

	@Override
	public final Integer getRanglisteHintergrundFarbeUnGerade() {
		return getPropertiesSpalte().getRanglisteHintergrundFarbeUnGerade();
	}

	@Override
	public final Integer getRanglisteHeaderFarbe() {
		return getPropertiesSpalte().getRanglisteHeaderFarbe();
	}

	@Override
	public final Integer getMaxAnzTeilnehmerInSpalte() {
		return getPropertiesSpalte().getMaxAnzTeilnehmerInSpalte();
	}

	@Override
	public final String getTurnierlogoUrl() {
		return getPropertiesSpalte().getTurnierlogoUrl();
	}

	@Override
	public final boolean isMeldelisteExportieren() {
		return getPropertiesSpalte().isMeldelisteExportieren();
	}

	@Override
	public final boolean isSpielrundenExportieren() {
		return getPropertiesSpalte().isSpielrundenExportieren();
	}

	@Override
	public final boolean isTeilnehmerlisteExportieren() {
		return getPropertiesSpalte().isTeilnehmerlisteExportieren();
	}

	@Override
	public final boolean isAbschlussSheetExportieren() {
		return getPropertiesSpalte().isAbschlussSheetExportieren();
	}

	@Override
	public final String getAbschlussSheetName() {
		return getPropertiesSpalte().getAbschlussSheetName();
	}

	@Override
	public final int getMeldelisteTabFarbe() {
		return getPropertiesSpalte().getMeldelisteTabFarbe();
	}

	@Override
	public final int getTeilnehmerTabFarbe() {
		return getPropertiesSpalte().getTeilnehmerTabFarbe();
	}

	@Override
	public final int getSpielrundeTabFarbe() {
		return getPropertiesSpalte().getSpielrundeTabFarbe();
	}

	@Override
	public final int getRanglisteTabFarbe() {
		return getPropertiesSpalte().getRanglisteTabFarbe();
	}

	@Override
	public final int getDirektvergleichTabFarbe() {
		return getPropertiesSpalte().getDirektvergleichTabFarbe();
	}

	@Override
	public final de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus getCheckinListeSortModus() {
		return getPropertiesSpalte().getCheckinListeSortModus();
	}

	@Override
	public final de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus getTeilnehmerListeSortModus() {
		return getPropertiesSpalte().getTeilnehmerListeSortModus();
	}

	@Override
	public final de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus getMeldelisteSortModus() {
		return getPropertiesSpalte().getMeldelisteSortModus();
	}

	@Override
	public final boolean isMeleeAnmeldungAktiv() {
		return getPropertiesSpalte().isMeleeAnmeldungAktiv();
	}

	@Override
	public final de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus getMeleeAnmeldungModus() {
		return getPropertiesSpalte().getMeleeAnmeldungModus();
	}

	@Override
	public final boolean isAnwurfAuslosen() {
		return getPropertiesSpalte().isAnwurfAuslosen();
	}

	@Override
	public final void setAnwurfAuslosen(boolean auslosen) {
		getPropertiesSpalte().setAnwurfAuslosen(auslosen);
	}

	/**
	 * @return the propertiesSpalte
	 */
	public abstract IPropertiesSpalte getPropertiesSpalte();

}
