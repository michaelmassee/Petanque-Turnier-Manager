/*
 * Erstellung : 26.03.2018 / Michael Massee
 **/
package de.petanqueturniermanager.supermelee.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;


import com.google.common.annotations.VisibleForTesting;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.rangliste.IRanglistenAktualisierer;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.model.SpielerMeldungen;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveAusloeser;
import de.petanqueturniermanager.ptmonline.PtmOnlineSpielrundeSync;
import de.petanqueturniermanager.ptmonline.PtmOnlineTurnierstart;
import de.petanqueturniermanager.ptmonline.Rundenstart;
import de.petanqueturniermanager.supermelee.SpielRundeNr;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.supermelee.endrangliste.EndranglisteSheetUpdate;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeKonfigurationSheet;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_Update;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.supermelee.spieltagrangliste.SpieltagRanglisteSheet;
import de.petanqueturniermanager.supermelee.spieltagrangliste.SpieltagRanglisteSheetUpdate;

public class SpielrundeSheet_Naechste extends SheetRunner
		implements ISheet, ISpielrundeSheet, SpielrundeSheetKonstanten, PtmOnlineLiveAusloeser {

	private final SpielrundeDelegate delegate;

	private SpielTagNr spielTag = null;
	private SpielRundeNr spielRundeNr = null;
	private volatile boolean forceOk = false;

	public SpielrundeSheet_Naechste(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet, TurnierSystem.SUPERMELEE, "Spielrunde");
		delegate = new SpielrundeDelegate(this, newSuperMeleeKonfigurationSheet(workingSpreadsheet),
				newMeldeListeSheet(workingSpreadsheet));
	}

	@VisibleForTesting
	protected SuperMeleeKonfigurationSheet newSuperMeleeKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new SuperMeleeKonfigurationSheet(workingSpreadsheet);
	}

	@VisibleForTesting
	protected MeldeListeSheet_Update newMeldeListeSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new MeldeListeSheet_Update(workingSpreadsheet);
	}

	@Override
	public SuperMeleeKonfigurationSheet getKonfigurationSheet() {
		return delegate.getKonfigurationSheet();
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		return SheetMetadataHelper.findeSheetUndHeile(
				getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
				SheetMetadataHelper.schluesselSupermeleeSpielrunde(getSpielTag().getNr(), getSpielRundeNr().getNr()),
				getSheetName(getSpielTag(), getSpielRundeNr()));
	}

	@Override
	public final TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	@Override
	public SpielTagNr getSpielTag() {
		checkNotNull(spielTag);
		return spielTag;
	}

	public void setSpielTag(SpielTagNr spielTag) {
		checkNotNull(spielTag);
		this.spielTag = spielTag;
	}

	@Override
	public SpielRundeNr getSpielRundeNr() {
		checkNotNull(spielRundeNr);
		return spielRundeNr;
	}

	@Override
	public void setSpielRundeNr(SpielRundeNr spielRundeNr) {
		checkNotNull(spielRundeNr);
		this.spielRundeNr = spielRundeNr;
	}

	@Override
	public boolean isForceOk() {
		return forceOk;
	}

	public void setForceOk(boolean forceOk) {
		this.forceOk = forceOk;
	}

	@Override
	public Integer getMaxAnzGespielteSpieltage() throws GenerateException {
		return delegate.getMaxAnzGespielteSpieltage();
	}

	public MeldeListeSheet_Update getMeldeListe() {
		return delegate.getMeldeListe();
	}

	public String getSheetName(SpielTagNr spieltag, SpielRundeNr spielrunde) {
		return delegate.getSheetName(spieltag, spielrunde);
	}

	public Position letztePositionRechtsUnten() throws GenerateException {
		return delegate.letztePositionRechtsUnten();
	}

	protected boolean canStart(SpielerMeldungen meldungen) throws GenerateException {
		return delegate.canStart(meldungen);
	}

	protected boolean neueSpielrunde(SpielerMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
			int historieAbSpielrunde, int historieBisSpielrunde) throws GenerateException {
		return delegate.neueSpielrunde(meldungen, neueSpielrundeNr, historieAbSpielrunde, historieBisSpielrunde);
	}

	void gespieltenRundenEinlesen(SpielerMeldungen aktiveMeldungen, int abSpielrunde, int bisSpielrunde)
			throws GenerateException {
		delegate.gespieltenRundenEinlesen(aktiveMeldungen, abSpielrunde, bisSpielrunde);
	}

	@Override
	protected void doRun() throws GenerateException {
		setSpielTag(getKonfigurationSheet().getAktiveSpieltag());
		if (naechsteSpielrundeEinfuegen()) {
			new SpielrundeSheet_Validator(getWorkingSpreadsheet()).validateSpieltag(getSpielTag());

			// Vollaufbau statt Update: jede neue Runde braucht eine eigene Spalte in der Tagesrangliste.
			// Fehlt die Tagesrangliste noch, wird sie hier angelegt.
			new SpieltagRanglisteSheet(getWorkingSpreadsheet()).generate(getSpielTag());

			getSheetHelper().setActiveSheet(getXSpreadSheet());
		}
	}

	public boolean naechsteSpielrundeEinfuegen() throws GenerateException {
		SpielRundeNr aktuelleSpielrunde = getKonfigurationSheet().getAktiveSpielRunde();
		setSpielRundeNr(aktuelleSpielrunde);
		boolean istErsteRunde = getSheetHelper().findByName(getSheetName(getSpielTag(), getSpielRundeNr())) == null
				&& aktuelleSpielrunde.getNr() == 1;

		getMeldeListe().upDateSheet();
		// Die Spieltag-Spalte wird als PTM-Online-Teilnahme gemeldet: leer (NEIN) = inaktiv,
		// 1 = aktiv, 2 (AUSGESETZT) = ausgesetzt. Der online verwaltete Anmeldestatus bleibt
		// unveraendert - eine automatische Stornierung wuerde serverseitig eine Stornierungs-Mail
		// sowie Freigabe von Warteliste-/Kapazitaetsplaetzen ausloesen.
		PtmOnlineTurnierstart turnierstart = PtmOnlineSpielrundeSync.abgleichen(getWorkingSpreadsheet(),
				getTurnierSystem(), Rundenstart.neueRunde(istErsteRunde),
				PtmOnlineSpielrundeSync.nummern(getMeldeListe().getAlleMeldungen()),
				PtmOnlineSpielrundeSync.nummern(getMeldeListe().getAktiveMeldungen()),
				PtmOnlineSpielrundeSync.nummern(getMeldeListe().getAusgesetztMeldungen()));

		getMeldeListe().upDateSheet();
		SpielerMeldungen aktiveMeldungen = getMeldeListe().getAktiveMeldungen();

		if (aktiveMeldungen.size() == 0) {
			SpielerMeldungen alleMeldungen = getMeldeListe().getAlleMeldungen();
			if (alleMeldungen.size() > 0) {
				MessageBoxResult result = MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
						.caption(I18n.get("msg.caption.keine.aktiven.meldungen"))
						.message(I18n.get("msg.text.keine.aktiven.spieler.aktivieren", alleMeldungen.size()))
						.show();
				if (result == MessageBoxResult.YES) {
					getMeldeListe().alleSpielAktivieren();
					aktiveMeldungen = getMeldeListe().getAktiveMeldungen();
				}
			}
		}

		// PTM-Online: gesperrte Meldungen (Konto doppelt angemeldet, Team unvollständig) nicht auslosen.
		aktiveMeldungen = PtmOnlineSpielrundeSync.ohneGesperrte(getWorkingSpreadsheet(), getTurnierSystem(), aktiveMeldungen);

		if (!canStart(aktiveMeldungen)) {
			return false;
		}

		int neueSpielrunde = aktuelleSpielrunde.getNr();
		XSpreadsheet aktuellesSheet = getSheetHelper().findByName(getSheetName(getSpielTag(), getSpielRundeNr()));
		if (aktuellesSheet != null) {
			// Aktuelle Runde vorhanden → offene Ergebnisse nur nach Rückfrage übergehen
			if (!RundenErgebnisPruefung.darfFortfahren(getWorkingSpreadsheet(), SupermeleeRundenErgebnisse
					.runde(getWorkingSpreadsheet(), getSpielTag(), aktuelleSpielrunde.getNr()))) {
				getSheetHelper().setActiveSheet(aktuellesSheet);
				return false;
			}
			neueSpielrunde++;
		}

		int historieAb = getKonfigurationSheet().getSpielRundeNeuAuslosenAb();
		int historieBis = neueSpielrunde - 1;
		gespieltenRundenEinlesen(aktiveMeldungen, historieAb, historieBis);

		if (neueSpielrunde >= 2) {
			vorNaechsterRunde();
		}

		boolean erstellt = neueSpielrunde(aktiveMeldungen, SpielRundeNr.from(neueSpielrunde), historieAb, historieBis);
		if (erstellt) {
			turnierstart.bestaetigen();
		}
		return erstellt;
	}

	/**
	 * Hook vor dem Anlegen der nächsten Spielrunde – delegiert an den
	 * {@link IRanglistenAktualisierer}. Aufruf nur, wenn schon mindestens eine
	 * Spielrunde gespielt wurde (siehe Aufrufkontext).
	 */
	protected final void vorNaechsterRunde() throws GenerateException {
		getRanglistenAktualisierer().aktualisiereRanglisten();
	}

	/**
	 * Liefert die für Supermelee zuständige Update-Strategie: aktualisiert die
	 * Tagesrangliste des aktuellen Spieltags und – ab mindestens zwei Spieltagen –
	 * auch die Endrangliste.
	 * <p>
	 * Existenzprüfung pro Rangliste: ein nicht angelegtes Sheet wird hier
	 * absichtlich <em>nicht</em> erstellt – der Hook spiegelt nur den bisherigen
	 * Stand wider. Die Tagesrangliste legt {@link #doRun()} nach dem Einfügen der
	 * Runde an.
	 */
	protected IRanglistenAktualisierer getRanglistenAktualisierer() {
		return () -> {
			SpieltagRanglisteSheet probe = new SpieltagRanglisteSheet(getWorkingSpreadsheet());
			String tagName = probe.getSheetName(getSpielTag());
			if (getSheetHelper().findByName(tagName) != null) {
				new SpieltagRanglisteSheetUpdate(getWorkingSpreadsheet(), getSpielTag()).doRun();
			}
			EndranglisteSheetUpdate endUpdate = new EndranglisteSheetUpdate(getWorkingSpreadsheet());
			if (endUpdate.getXSpreadSheet() != null && endUpdate.getAnzahlSpieltage() >= 2) {
				endUpdate.doRun();
			}
		};
	}
}
