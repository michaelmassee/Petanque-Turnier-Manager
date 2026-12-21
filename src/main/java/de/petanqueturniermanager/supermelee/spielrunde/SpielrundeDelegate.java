package de.petanqueturniermanager.supermelee.spielrunde;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_WEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.HORI_JUSTIFY;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.VERT_JUSTIFY;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.FontWeight;
import com.sun.star.beans.XPropertySet;
import com.sun.star.sheet.ConditionOperator;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;
import com.sun.star.table.TableBorder2;
import com.sun.star.util.CellProtection;

import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.SpielpaarungTrennlinie;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.algorithmen.supermelee.SuperMeleePaarungenV2;
import de.petanqueturniermanager.basesheet.meldeliste.MeldeListeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TeamSchluessel;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.MeldungenSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.BahnBelegung;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.exception.AlgorithmenException;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellstyle.FehlerStyle;
import de.petanqueturniermanager.helper.cellvalue.NumberCellValue;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.ColumnProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.ConditionalFormatHelper;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RundenWertungHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.model.MeleeSpielRunde;
import de.petanqueturniermanager.model.Spieler;
import de.petanqueturniermanager.model.SpielerMeldungen;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.supermelee.SpielRundeNr;
import de.petanqueturniermanager.supermelee.SpielTagNr;
import de.petanqueturniermanager.supermelee.SuperMeleeTeamRechner;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeKonfigurationSheet;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleeMode;
import de.petanqueturniermanager.supermelee.meldeliste.MeldeListeSheet_Update;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

class SpielrundeDelegate implements SpielrundeSheetKonstanten {

	private static final Logger logger = LogManager.getLogger(SpielrundeDelegate.class);

	/** Index-Rest der Teams auf der Seite Team A bzw. Team B (Teams stehen paarweise in der Runde). */
	static final int SEITE_A = 0;
	static final int SEITE_B = 1;

	private final ISpielrundeSheet sheet;
	private final SuperMeleeKonfigurationSheet konfigurationSheet;
	private final MeldeListeSheet_Update meldeListe;
	private final SpielrundeHelper spielrundeHelper;

	SpielrundeDelegate(ISpielrundeSheet sheet, SuperMeleeKonfigurationSheet konfigurationSheet,
			MeldeListeSheet_Update meldeListe) {
		this.sheet = checkNotNull(sheet);
		this.konfigurationSheet = checkNotNull(konfigurationSheet);
		this.meldeListe = checkNotNull(meldeListe);
		this.spielrundeHelper = new SpielrundeHelper(sheet,
				konfigurationSheet.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfigurationSheet.getSpielRundeHintergrundFarbeUnGeradeStyle());
	}

	SuperMeleeKonfigurationSheet getKonfigurationSheet() {
		return konfigurationSheet;
	}

	MeldeListeSheet_Update getMeldeListe() {
		meldeListe.setSpielTag(sheet.getSpielTag());
		return meldeListe;
	}

	String getSheetName(SpielTagNr spieltag, SpielRundeNr spielrunde) {
		return SpielrundeSheetKonstanten.sheetName(spieltag.getNr(), spielrunde.getNr());
	}

	boolean canStart(SpielerMeldungen meldungen) throws GenerateException {
		if (sheet.getSpielRundeNr().getNr() < 1) {
			sheet.getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
			String errorMsg = "Ungültige Spielrunde in der Meldeliste '" + sheet.getSpielRundeNr().getNr() + "'";
			MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
					.message(errorMsg).show();
			return false;
		}
		if (meldungen.size() < 6) {
			sheet.getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
			String errorMsg = "Ungültige Anzahl '" + meldungen.size() + "' von Aktive Meldungen vorhanden."
					+ "\r\nFür Spieltag " + sheet.getSpielTag().getNr() + " mindestens 6 Meldungen aktivieren.";
			MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
					.message(errorMsg).show();
			return false;
		}
		return true;
	}

	boolean neueSpielrunde(SpielerMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
			int historieAbSpielrunde, int historieBisSpielrunde) throws GenerateException {
		return neueSpielrunde(meldungen, neueSpielrundeNr, sheet.isForceOk(),
				historieAbSpielrunde, historieBisSpielrunde);
	}

	boolean neueSpielrunde(SpielerMeldungen meldungen, SpielRundeNr neueSpielrundeNr, boolean force,
			int historieAbSpielrunde, int historieBisSpielrunde)
			throws GenerateException {
		checkNotNull(meldungen);

		sheet.processBoxinfo("processbox.spielrunde.neue", neueSpielrundeNr.getNr(), sheet.getSpielTag().getNr());
		sheet.processBoxinfo("processbox.spielrunde.meldungen", meldungen.size());

		SuperMeleeMode superMeleeMode = konfigurationSheet.getSuperMeleeMode();
		SuperMeleeTeamRechner superMeleeTeamRechner = new SuperMeleeTeamRechner(meldungen.spieler().size(),
				superMeleeMode);

		if (!superMeleeTeamRechner.valideAnzahlSpieler()) {
			MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.neue.spielrunde"))
					.message(I18n.get("msg.text.ungueltige.anzahl.spieler", superMeleeTeamRechner.getAnzSpieler()))
					.show();
			return false;
		}

		sheet.setSpielRundeNr(neueSpielrundeNr);

		if (meldungen.spieler().size() < 4) {
			throw new GenerateException(I18n.get("error.spielrunde.erstellen", sheet.getSpielTag().getNr(), neueSpielrundeNr.getNr(), meldungen.spieler().size()));
		}
		if (sheet.getSheetHelper().findByName(getSheetName(sheet.getSpielTag(), sheet.getSpielRundeNr())) != null) {
			String msg = "Erstelle für Spieltag " + sheet.getSpielTag().getNr() + "\r\nSpielrunde "
					+ neueSpielrundeNr.getNr() + "\r\nneine neue Spielrunde";
			MessageBoxResult msgBoxRslt = MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.QUESTION_OK_CANCEL)
					.forceOk(force).caption(I18n.get("msg.caption.neue.spielrunde")).message(msg).show();
			if (MessageBoxResult.CANCEL == msgBoxRslt) {
				ProcessBox.from().info("Abbruch vom Benutzer, Spielrunde wurde nicht erstellt");
				return false;
			}
		}
		var neuesSheet = NewSheet
				.from(sheet, getSheetName(sheet.getSpielTag(), sheet.getSpielRundeNr()),
						SheetMetadataHelper.schluesselSupermeleeSpielrunde(sheet.getSpielTag().getNr(),
								sheet.getSpielRundeNr().getNr()))
				.pos(DefaultSheetPos.SUPERMELEE_WORK).spielTagPageStyle(sheet.getSpielTag()).setForceCreate(force)
				.setActiv().hideGrid().tabColor(konfigurationSheet.getSpielrundeTabFarbe()).create();
		if (!neuesSheet.isDidCreate()) {
			ProcessBox.from().info("Abbruch vom Benutzer, Spielrunde wurde nicht erstellt");
			return false;
		}

		konfigurationSheet.setAktiveSpielRunde(sheet.getSpielRundeNr());

		boolean doubletteRunde = false;
		boolean tripletteRunde = false;
		boolean isKannNurDoublette = false;
		if (konfigurationSheet.getGleichePaarungenAktiv()) {
			isKannNurDoublette = superMeleeTeamRechner.isNurDoubletteMoeglich();
		}
		if (superMeleeMode == SuperMeleeMode.Triplette && isKannNurDoublette) {
			MessageBox msgbox = MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.QUESTION_YES_NO).forceOk(force)
					.caption(I18n.get("msg.caption.spielrunde.doublette"));
			msgbox.message(I18n.get("msg.text.spielrunde.doublette",
					sheet.getSpielTag().getNr(), neueSpielrundeNr.getNr()));
			if (MessageBoxResult.YES == msgbox.show()) {
				doubletteRunde = true;
			}
		} else if (superMeleeMode == SuperMeleeMode.Doublette && isKannNurDoublette) {
			doubletteRunde = true;
		}

		if (force && isKannNurDoublette) {
			doubletteRunde = true;
		}

		SuperMeleePaarungenV2 paarungen = new SuperMeleePaarungenV2();
		paarungen.setSpieltagNrFuerLog(sheet.getSpielTag().getNr());
		// Den konfigurierten Wert auf die tatsächlich vorhandenen vergangenen Spieltage deckeln:
		// mehr zu berücksichtigen ist wirkungslos (gespieltenRundenEinlesenMitLimit floored ohnehin),
		// erzeugt aber im Lockerungs-Loop zahlreiche identische, erneut scheiternde Auslosungsversuche.
		// Wichtig: Der Write-Back unten vergleicht gegen diesen gedeckelten Startwert, nicht gegen den
		// rohen Config-Wert – sonst würde an frühen Spieltagen bereits der erfolgreiche Erstversuch
		// einen (zu kleinen) Wert in die Konfiguration zurückschreiben.
		int anzVergangeneSpieltage = Math.max(0, sheet.getSpielTag().getNr() - 1);
		int startMaxSpieltage = Math.min(sheet.getMaxAnzGespielteSpieltage(), anzVergangeneSpieltage);
		int effMaxSpieltage = startMaxSpieltage;
		MeleeSpielRunde meleeSpielRunde = null;
		AlgorithmenException lastEx = null;

		while (meleeSpielRunde == null) {
			try {
				if (superMeleeMode == SuperMeleeMode.Triplette) {
					meleeSpielRunde = paarungen.neueSpielrundeTripletteMode(neueSpielrundeNr.getNr(), meldungen,
							doubletteRunde);
				} else {
					meleeSpielRunde = paarungen.neueSpielrundeDoubletteMode(neueSpielrundeNr.getNr(), meldungen,
							tripletteRunde);
				}
			} catch (AlgorithmenException e) {
				lastEx = e;
				if (effMaxSpieltage <= 0) {
					break;
				}
				effMaxSpieltage--;
				logger.info(
						"Auslosung fehlgeschlagen ({}). Lockerung: berücksichtige nur noch {} vergangene Spieltage.",
						e.getMessage(), effMaxSpieltage);
				sheet.processBoxinfo("processbox.spielrunde.lockerung", effMaxSpieltage);
				try {
					meldungen.resetTeam();
				} catch (AlgorithmenException resetEx) {
					logger.error(resetEx.getMessage(), resetEx);
					throw new GenerateException(I18n.get("error.spielrunde.einlesen"));
				}
				meldungen.resetAllHistorie();
				gespieltenRundenEinlesenMitLimit(meldungen, effMaxSpieltage,
						historieAbSpielrunde, historieBisSpielrunde);
			}
		}

		boolean randomFallbackAktiv = false;
		if (meleeSpielRunde == null) {
			logger.warn("Auslosung mit Lockerung gescheitert — erzeuge Zufalls-Spielplan. Ursache: {}",
					lastEx.getMessage());
			try {
				meldungen.resetTeam();
			} catch (AlgorithmenException resetEx) {
				logger.error(resetEx.getMessage(), resetEx);
				throw new GenerateException(I18n.get("error.spielrunde.einlesen"));
			}
			meldungen.resetAllHistorie();
			try {
				meleeSpielRunde = paarungen.erzeugeZufallsRunde(neueSpielrundeNr.getNr(), meldungen, doubletteRunde);
			} catch (AlgorithmenException randomEx) {
				logger.error(randomEx.getMessage(), randomEx);
				sheet.getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
				sheet.getSheetHelper().removeSheet(getSheetName(sheet.getSpielTag(), sheet.getSpielRundeNr()));
				konfigurationSheet.setAktiveSpielRunde(SpielRundeNr.from(sheet.getSpielRundeNr().getNr() - 1));
				MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
						.caption(I18n.get("msg.caption.fehler.auslosen"))
						.message(randomEx.getMessage()).show();
				throw new RuntimeException(randomEx);
			}
			randomFallbackAktiv = true;
		}

		if (!randomFallbackAktiv && effMaxSpieltage < startMaxSpieltage) {
			logger.info("Auslosung erfolgreich nach Lockerung: maxAnzGespielteSpieltage {} → {}",
					startMaxSpieltage, effMaxSpieltage);
			sheet.processBoxinfo("processbox.spielrunde.lockerung.uebernommen",
					startMaxSpieltage, effMaxSpieltage);
			konfigurationSheet.setMaxAnzGespielteSpieltage(effMaxSpieltage);
		}

		try {
			meleeSpielRunde.validateSpielerTeam(null);
		} catch (AlgorithmenException e) {
			logger.error(e.getMessage(), e);
			throw new GenerateException(e.getMessage());
		}
		headerPaarungen(sheet.getXSpreadSheet(), meleeSpielRunde);
		headerSpielerNr(sheet.getXSpreadSheet());
		spielerNummerEinfuegen(meleeSpielRunde);
		anwurfEinfuegen(meleeSpielRunde);
		vertikaleErgbnisseFormulaEinfuegen(meleeSpielRunde);
		datenErsteSpalte();
		datenformatieren(sheet.getXSpreadSheet());
		dritteSpalteOhneTripletteAusblenden(sheet.getXSpreadSheet(), meleeSpielRunde);
		printBereichDefinieren(sheet.getXSpreadSheet());
		if (konfigurationSheet.getSpielrundePlan()) {
			new SpielrundePlan(sheet.getWorkingSpreadsheet()).generate();
		}

		if (randomFallbackAktiv) {
			MessageBox.from(sheet.getxContext(), MessageBoxTypeEnum.WARN_OK)
					.forceOk(force)
					.caption(I18n.get("msg.caption.zufalls.spielplan"))
					.message(I18n.get("msg.text.zufalls.spielplan",
							sheet.getSpielTag().getNr(), neueSpielrundeNr.getNr()))
					.show();
		}
		return true;
	}

	void gespieltenRundenEinlesen(SpielerMeldungen aktiveMeldungen, int abSpielrunde, int bisSpielrunde)
			throws GenerateException {
		gespieltenRundenEinlesenMitLimit(aktiveMeldungen, sheet.getMaxAnzGespielteSpieltage(),
				abSpielrunde, bisSpielrunde);
	}

	/**
	 * Liest die Paarungs-Historie aus den vergangenen Spieltagen + aktuellem Spieltag
	 * in {@code aktiveMeldungen} ein. Im Gegensatz zu {@link #gespieltenRundenEinlesen}
	 * wird das Spieltag-Limit hier explizit übergeben — dadurch kann der Retry-Pfad
	 * der Auslosung mit schrittweise reduziertem Historienfenster reloaden.
	 */
	void gespieltenRundenEinlesenMitLimit(SpielerMeldungen aktiveMeldungen, int maxAnzGespielteSpieltage,
			int abSpielrunde, int bisSpielrunde) throws GenerateException {
		SpielTagNr aktuelleSpielTag = sheet.getSpielTag();

		int bisVergangeneSpieltag = aktuelleSpielTag.getNr() - 1 - maxAnzGespielteSpieltage;
		if (bisVergangeneSpieltag < 0) {
			bisVergangeneSpieltag = 0;
		}

		for (int vergangeneSpieltag = aktuelleSpielTag.getNr()
				- 1; vergangeneSpieltag > bisVergangeneSpieltag; vergangeneSpieltag--) {
			gespieltenRundenEinlesen(aktiveMeldungen, SpielTagNr.from(vergangeneSpieltag), 1, 999);
		}
		gespieltenRundenEinlesen(aktiveMeldungen, aktuelleSpielTag, abSpielrunde, bisSpielrunde);
	}

	private void gespieltenRundenEinlesen(SpielerMeldungen aktiveMeldungen, SpielTagNr spielTagNr, int abSpielrunde,
			int bisSpielrunde) throws GenerateException {
		int spielrunde = 1;

		if (bisSpielrunde < abSpielrunde || bisSpielrunde < 1) {
			return;
		}
		if (abSpielrunde > 1) {
			spielrunde = abSpielrunde;
		}

		sheet.processBoxinfo("processbox.meldungen.gespielter.runden.einlesen", spielTagNr.getNr());
		var xDoc = sheet.getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
		int defaultTeamGroesse = konfigurationSheet.getSuperMeleeMode() == SuperMeleeMode.Doublette ? 2 : 3;

		for (; spielrunde <= bisSpielrunde; spielrunde++) {
			SheetRunner.testDoCancelTask();
			// Iterations-Lookup: Metadaten-first (überlebt Umbenennung), Fallback auf Namen
			String rundenSchluessel = SheetMetadataHelper.schluesselSupermeleeSpielrunde(spielTagNr.getNr(),
					spielrunde);
			XSpreadsheet xsheet = SheetMetadataHelper.findeSheetUndHeile(xDoc, rundenSchluessel,
					getSheetName(spielTagNr, SpielRundeNr.from(spielrunde)));

			if (xsheet == null || RundenWertungHelper.istNichtGewertet(xDoc, xsheet, rundenSchluessel)) {
				// nicht gewertete Runden zählen nicht zur Paarungshistorie
				continue;
			}
			Position pospielerNr = Position.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE);

			boolean zeileIstLeer = false;
			int maxcntr = 999;
			while (!zeileIstLeer && maxcntr > 0) {
				maxcntr--;
				Team team1 = Team.from(1);
				Team team2 = Team.from(2);
				// Gespielte Teamgröße inkl. inzwischen inaktiver Spieler: Nur aktive Spieler kommen ins Team (sie werden
				// gelost), die Ausnahme-Team-Zählung muss aber die tatsächlich gespielte Größe sehen – sonst zählte ein
				// Triplette mit einem inzwischen abwesenden Spieler für die übrigen als Doublette und umgekehrt.
				int[] gespielteTeamGroesse = new int[2];
				for (int teamCntr = 1; teamCntr <= 2; teamCntr++) {
					Team team = (teamCntr == 1) ? team1 : team2;
					for (int spielerCntr = 1; spielerCntr <= 3; spielerCntr++) {
						pospielerNr.spalte(ERSTE_SPIELERNR_SPALTE + ((teamCntr - 1) * 3) + spielerCntr - 1);
						int spielerNr = sheet.getSheetHelper().getIntFromCell(xsheet, pospielerNr);
						if (spielerNr > 0) {
							gespielteTeamGroesse[teamCntr - 1]++;
							Spieler spieler = aktiveMeldungen.findSpielerByNr(spielerNr);
							if (spieler != null) {
								try {
									team.addSpielerWennNichtVorhanden(spieler);
								} catch (AlgorithmenException e) {
									logger.error(e.getMessage(), e);
									throw new GenerateException(I18n.get("error.spielrunde.einlesen"));
								}
							}
						}
					}
				}
				// Gegner-Historie auf Spieler-Ebene gegenseitig eintragen — Pendant zu
				// SuperMeleePaarungenV2.optimiereGegnerPaarung. Ohne diesen Schritt blieb
				// nach Session-Neustart die Gegner-Historie leer und der Greedy-Optimizer
				// konnte Gegner-Wiederholungen nicht mehr vermeiden.
				for (Spieler sA : team1.spieler()) {
					for (Spieler sB : team2.spieler()) {
						sA.addGegner(sB);
					}
				}
				// Pendant zur Ausnahme-Team-Buchhaltung im Algorithmus: Spieler in einem Team
				// mit von der Default-Modus-Größe abweichender Größe zählen (Triplette-Modus:
				// kleineres Doublette; Doublette-Modus: größeres Triplette), damit der nächste
				// Paarungslauf die Ausnahme-Slots fair über die Runden verteilen kann.
				Team[] teams = { team1, team2 };
				for (int teamIdx = 0; teamIdx < teams.length; teamIdx++) {
					if (gespielteTeamGroesse[teamIdx] > 0 && gespielteTeamGroesse[teamIdx] != defaultTeamGroesse) {
						for (Spieler s : teams[teamIdx].spieler()) {
							s.incAnzMalAusnahmeTeam();
						}
					}
				}
				pospielerNr.zeilePlusEins().spalte(PAARUNG_CNTR_SPALTE);
				if (sheet.getSheetHelper().getIntFromCell(xsheet, pospielerNr) == -1) {
					zeileIstLeer = true;
				}
			}
		}
	}

	Position letztePositionRechtsUnten() throws GenerateException {
		Position spielerNrPos = Position.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE);

		if (sheet.getSheetHelper().getIntFromCell(sheet, spielerNrPos) == -1) {
			return null;
		}

		RangePosition erstSpielrNrRange = RangePosition.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE,
				ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE + 999);

		RangeData nrDaten = RangeHelper.from(sheet, erstSpielrNrRange).getDataFromRange();
		int index = IntStream.range(0, nrDaten.size())
				.filter(nrDatenIdx -> nrDaten.get(nrDatenIdx).get(0).getIntVal(-1) == -1).findFirst().orElse(-1);
		if (index > 0) {
			spielerNrPos.zeilePlus(index - 1);
		}

		return spielerNrPos.spalte(ERSTE_SPALTE_ERGEBNISSE + 1);
	}

	Integer getMaxAnzGespielteSpieltage() throws GenerateException {
		return konfigurationSheet.getMaxAnzGespielteSpieltage();
	}

	void clearSheet() throws GenerateException {
		Position letzteZeile = letztePositionRechtsUnten();
		if (letzteZeile == null) {
			return;
		}
		RangePosition rangPos = RangePosition.from(NUMMER_SPALTE_RUNDESPIELPLAN, ERSTE_DATEN_ZEILE, LETZTE_SPALTE,
				letzteZeile.getZeile());
		RangeHelper.from(sheet, rangPos).clearRange();
	}

	// -------------------------------------------------------------------------
	// Private Hilfsmethoden (nur intern in neueSpielrunde aufgerufen)
	// -------------------------------------------------------------------------

	private void vertikaleErgbnisseFormulaEinfuegen(MeleeSpielRunde spielRunde) throws GenerateException {
		sheet.processBoxinfo("processbox.spielrunde.ergebnisse");
		checkArgument(spielRunde.getNr() == sheet.getSpielRundeNr().getNr());

		XSpreadsheet xsheet = sheet.getXSpreadSheet();
		Position posSpielrNr = Position.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE);
		Position posSpielrNrFormula = Position.from(ERSTE_SPALTE_VERTIKALE_ERGEBNISSE, ERSTE_DATEN_ZEILE);
		StringCellValue spielrNrFormula = StringCellValue.from(xsheet, posSpielrNrFormula);
		Position ergebnisPosA = Position.from(ERSTE_SPALTE_ERGEBNISSE, ERSTE_DATEN_ZEILE);
		Position ergebnisPosB = Position.from(ERSTE_SPALTE_ERGEBNISSE + 1, ERSTE_DATEN_ZEILE);

		List<Team> teams = spielRunde.teams();

		for (int teamCntr = 0; teamCntr < teams.size(); teamCntr++) {
			if ((teamCntr & 1) == 0) {
				for (int spielrNr = 1; spielrNr <= 3; spielrNr++) {
					vertikaleErgbnisseEinezeileEinfuegen(posSpielrNr, spielrNrFormula);
				}
			} else {
				for (int spielrNr = 1; spielrNr <= 3; spielrNr++) {
					vertikaleErgbnisseEinezeileEinfuegen(posSpielrNr, spielrNrFormula);
				}
				posSpielrNr.zeilePlusEins().spalte(ERSTE_SPIELERNR_SPALTE);
				ergebnisPosA.zeilePlusEins();
				ergebnisPosB.zeilePlusEins();
			}
		}

		int letzteZeile = (ERSTE_DATEN_ZEILE + (teams.size() * 3)) - 1;
		//@formatter:off
		StringCellValue plusSpalteFormula = StringCellValue.from(sheet.getXSpreadSheet())
				.zeile(ERSTE_DATEN_ZEILE)
				.spalte(SPALTE_VERTIKALE_ERGEBNISSE_PLUS)
				.setValue(VertikaleErgebnisFormeln.pluspunkte())
				.setFillAutoDown(letzteZeile);
		//@formatter:on
		sheet.getSheetHelper().setFormulaInCell(plusSpalteFormula);

		//@formatter:off
		StringCellValue minusSpalteFormula = StringCellValue.from(sheet.getXSpreadSheet())
				.zeile(ERSTE_DATEN_ZEILE)
				.spalte(SPALTE_VERTIKALE_ERGEBNISSE_MINUS)
				.setValue(VertikaleErgebnisFormeln.minuspunkte())
				.setFillAutoDown(letzteZeile);
		//@formatter:on
		sheet.getSheetHelper().setFormulaInCell(minusSpalteFormula);

		//@formatter:off
		StringCellValue teamSpalteFormula = StringCellValue.from(sheet.getXSpreadSheet())
				.zeile(ERSTE_DATEN_ZEILE)
				.spalte(SPALTE_VERTIKALE_ERGEBNISSE_AB)
				.setValue("IF(ISODD(ROUNDDOWN((ROW())/3)+2);\"A\";\"B\")")
				.setFillAutoDown(letzteZeile);
		//@formatter:on
		sheet.getSheetHelper().setFormulaInCell(teamSpalteFormula);

		//@formatter:off
		StringCellValue bahnSpalteFormula = StringCellValue.from(sheet.getXSpreadSheet())
				.zeile(ERSTE_DATEN_ZEILE)
				.spalte(SPALTE_VERTIKALE_ERGEBNISSE_BA_NR)
				.setValue("INDIRECT( ADDRESS(ROUNDDOWN((ROW( )+3) /6)+2;" + (NUMMER_SPALTE_RUNDESPIELPLAN + 1) + ";4;1))")
				.setFillAutoDown(letzteZeile);
		//@formatter:on
		sheet.getSheetHelper().setFormulaInCell(bahnSpalteFormula);

		Position ersteHeaderZeile = Position.from(ERSTE_SPALTE_VERTIKALE_ERGEBNISSE, ZWEITE_HEADER_ZEILE);
		ColumnProperties columnProperties = ColumnProperties.from()
				.setWidth(MeldungenSpalte.DEFAULT_SPALTE_NUMBER_WIDTH).setHoriJustify(CellHoriJustify.CENTER)
				.setVertJustify(CellVertJustify2.CENTER).isVisible(false);
		StringCellValue headerText = StringCellValue.from(xsheet, ersteHeaderZeile)
				.addColumnProperties(columnProperties);
		sheet.getSheetHelper().setStringValueInCell(headerText.setValue(I18n.get("column.header.nr")));
		sheet.getSheetHelper().setStringValueInCell(
				headerText.setValue("+").spalte(SPALTE_VERTIKALE_ERGEBNISSE_PLUS).setComment(I18n.get("supermelee.spielrunde.comment.punkte.plus")));
		sheet.getSheetHelper().setStringValueInCell(
				headerText.setValue("-").spalte(SPALTE_VERTIKALE_ERGEBNISSE_MINUS).setComment(I18n.get("supermelee.spielrunde.comment.punkte.minus")));
		sheet.getSheetHelper().setStringValueInCell(
				headerText.setValue(I18n.get("column.header.team.kurz")).spalte(SPALTE_VERTIKALE_ERGEBNISSE_AB)
						.setComment(I18n.get("supermelee.spielrunde.comment.mannschaft")));
		sheet.getSheetHelper().setStringValueInCell(
				headerText.setValue(I18n.get("column.header.bahn.kurz")).spalte(SPALTE_VERTIKALE_ERGEBNISSE_BA_NR)
						.setComment(I18n.get("supermelee.spielrunde.comment.spielbahn.nr")));
	}

	private void vertikaleErgbnisseEinezeileEinfuegen(Position posSpielrNr, StringCellValue spielrNrFormula)
			throws GenerateException {
		sheet.getSheetHelper().setFormulaInCell(spielrNrFormula.setValue(posSpielrNr.getAddressWith$()));
		posSpielrNr.spaltePlusEins();
		spielrNrFormula.zeilePlusEins();
	}

	private void datenErsteSpalte() throws GenerateException {
		Integer headerColor = konfigurationSheet.getSpielRundeHeaderFarbe();
		Integer letzteZeile = letztePositionRechtsUnten().getZeile();
		SpielrundeSpielbahn spielrundeSpielbahn = konfigurationSheet.getSpielrundeSpielbahn();

		spielrundeHelper.datenErsteSpalte(spielrundeSpielbahn, ERSTE_DATEN_ZEILE, letzteZeile,
				NUMMER_SPALTE_RUNDESPIELPLAN, ERSTE_HEADER_ZEILE, headerColor,
				BahnBelegung.ganzeRunde(konfigurationSheet.getBahnVorrat(), Set.of()));
	}

	private void spielerNummerEinfuegen(MeleeSpielRunde spielRunde) throws GenerateException {
		sheet.processBoxinfo("processbox.spielrunde.einfuegen");
		checkArgument(spielRunde.getNr() == sheet.getSpielRundeNr().getNr());

		HashSet<Integer> spielrNr = new HashSet<>();
		XSpreadsheet xsheet = sheet.getXSpreadSheet();
		Position posErsteSpielrNr = Position.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE - 1);

		NumberCellValue spielerNrZelle = NumberCellValue
				.from(xsheet, posErsteSpielrNr, MeldungenSpalte.MAX_ANZ_MELDUNGEN)
				.addCellProperty(VERT_JUSTIFY, CellVertJustify2.CENTER);

		StringCellValue validateCellVal = StringCellValue.from(spielerNrZelle).spalte(EINGABE_VALIDIERUNG_SPALTE)
				.setCharColor(ColorHelper.CHAR_COLOR_RED).setCharWeight(FontWeight.BOLD).setCharHeight(14)
				.setHoriJustify(CellHoriJustify.CENTER);

		// Spielernummern und Namen tragen dieselbe UUID. Die Nummer dient Ranglisten und Lesern als aktuelle
		// Anzeige; die Namensformel findet den Spieler direkt über seine unveränderliche Identität.
		MeldelisteUuidIndex uuidIndex = MeldelisteUuidIndex.lese(sheet.getWorkingSpreadsheet());
		String nrBereich = MeldeListeHelper.nrBereichMeldeliste();

		List<Team> teams = spielRunde.teams();
		for (int teamCntr = 0; teamCntr < teams.size(); teamCntr++) {
			if ((teamCntr & 1) == 0) {
				spielerNrZelle.zeilePlusEins();
				spielerNrZelle.getPos().spalte(ERSTE_SPIELERNR_SPALTE);

				StringCellValue formulaCellValue = StringCellValue.from(spielerNrZelle).spalte(PAARUNG_CNTR_SPALTE)
						.setValue("=ROW()-" + ERSTE_DATEN_ZEILE);
				sheet.getSheetHelper().setFormulaInCell(formulaCellValue);

				String ergA = Position.from(spielerNrZelle.getPos()).spalte(ERSTE_SPALTE_ERGEBNISSE).getAddress();
				String ergB = Position.from(spielerNrZelle.getPos()).spalte(ERSTE_SPALTE_ERGEBNISSE + 1).getAddress();
				// @formatter:off
			    String valFormula = "IF(" +
			    		"OR(" +
						"AND(" +
			    		"ISBLANK(" + ergA + ");" +
			    		"ISBLANK(" + ergB + ")" +
						")" +
						";" +
						"AND(" +
						ergA + "< 14;" +
						ergB + "< 14;" +
						ergA + ">-1;" +
						ergB + ">-1;" +
						ergA + "<>"+ ergB +
						")" +
						")" +
						";\"\";\"FEHLER\")";
				// @formatter:on
				validateCellVal.setValue(valFormula).zeile(spielerNrZelle.getPos().getZeile());
				sheet.getSheetHelper().setFormulaInCell(validateCellVal);
			} else {
				spielerNrZelle.getPos().spalte(ERSTE_SPIELERNR_SPALTE + 3);
			}
			for (Spieler spieler : teams.get(teamCntr).spieler()) {
				if (spielrNr.contains(spieler.getNr())) {
					logger.error("Doppelte Spieler in Runde ");
					logger.error("Spieler:" + spieler);
					logger.error("Runde:" + spielRunde);
					throw new RuntimeException("Doppelte Spieler in Runde " + spielRunde + " Spieler " + spieler);
				}
				TeamSchluessel spielerSchluessel = uuidIndex.uuidSchluessel(spieler.getNr());
				sheet.getSheetHelper().setFormulaInCell(StringCellValue.from(spielerNrZelle)
						.setValue(spielerSchluessel.nrAnzeige(nrBereich)));
				verweisAufSpielerNamenEinfuegen(spielerNrZelle.getPos(),
						MeldeListeHelper.spielerNamenFormel(spielerSchluessel, false, Formation.MELEE, false));
				spielerNrZelle.spaltePlusEins();
				spielrNr.add(spieler.getNr());
			}
			if (teams.get(teamCntr).spieler().size() == 2) {
				verweisAufSpielerNamenEinfuegen(spielerNrZelle.getPos(), "\"\"");
			}
		}

		FehlerStyle fehlerStyle = new FehlerStyle();
		RangePosition datenRange = RangePosition.from(Position.from(ERSTE_SPIELERNR_SPALTE, ERSTE_DATEN_ZEILE),
				Position.from(ERSTE_SPIELERNR_SPALTE + 5, spielerNrZelle.getPos().getZeile()));
		Position posSpalteSpielrNr = Position.from(ERSTE_SPALTE_VERTIKALE_ERGEBNISSE, ERSTE_DATEN_ZEILE);
		String conditionfindDoppelt = "COUNTIF(" + posSpalteSpielrNr.getSpalteAddressWith$() + ";"
				+ ConditionalFormatHelper.FORMULA_CURRENT_CELL + ")>1";
		String conditionNotEmpty = ConditionalFormatHelper.FORMULA_CURRENT_CELL + "<>\"\"";
		String formulaFindDoppelteSpielrNr = "AND(" + conditionfindDoppelt + ";" + conditionNotEmpty + ")";
		ConditionalFormatHelper.from(sheet, datenRange).clear().formula1(formulaFindDoppelteSpielrNr)
				.operator(ConditionOperator.FORMULA).style(fehlerStyle).applyAndDoReset();
	}

	/** Anwurf je Begegnung als Block; ohne „Anwurf auslosen“ leer (es wird dann nicht gewürfelt). */
	private void anwurfEinfuegen(MeleeSpielRunde spielRunde) throws GenerateException {
		int anzahlBegegnungen = spielRunde.teams().size() / 2;
		if (anzahlBegegnungen == 0) {
			return;
		}
		RangeData anwurf = new RangeData();
		AnwurfSpalte.wuerfle(anzahlBegegnungen, konfigurationSheet.isAnwurfAuslosen())
				.forEach(kennung -> anwurf.addNewRow().add(new CellData(kennung)));
		RangeHelper.from(sheet, anwurf.getRangePosition(Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE)))
				.setDataInRange(anwurf);
	}

	private void verweisAufSpielerNamenEinfuegen(Position spielerNrPos, String formulaVerweis) throws GenerateException {
		int anzSpaltenDiv = ERSTE_SPIELERNR_SPALTE - ERSTE_SPALTE_RUNDESPIELPLAN;

		StringCellValue val = StringCellValue
				.from(sheet.getXSpreadSheet(), Position.from(spielerNrPos).spaltePlus(-anzSpaltenDiv), formulaVerweis)
				.setVertJustify(CellVertJustify2.CENTER).setShrinkToFit(true).setCharHeight(12);
		sheet.getSheetHelper().setFormulaInCell(val);
	}

	private void headerPaarungen(XSpreadsheet xsheet, MeleeSpielRunde spielRunde) throws GenerateException {
		sheet.processBoxinfo("processbox.spielrunde.paarungen");
		checkArgument(spielRunde.getNr() == sheet.getSpielRundeNr().getNr());

		SpielTagNr spieltag = sheet.getSpielTag();
		Position ersteHeaderZeile = Position.from(ERSTE_SPALTE_RUNDESPIELPLAN, ERSTE_HEADER_ZEILE);
		Position ersteHeaderZeileMerge = Position.from(ersteHeaderZeile).spalte(ERSTE_SPALTE_ERGEBNISSE - 1);

		Integer headerFarbe = konfigurationSheet.getSpielRundeHeaderFarbe();

		String ersteHeader = I18n.get("supermelee.spielrunde.header.spielrunde", spielRunde.getNr());
		if (konfigurationSheet.getSpielrunde1Header()) {
			ersteHeader = I18n.get("supermelee.spielrunde.header.spieltag.spielrunde", spieltag.getNr(), spielRunde.getNr());
		}

		StringCellValue headerVal = StringCellValue.from(xsheet, ersteHeaderZeile, ersteHeader)
				.addCellProperty(CHAR_WEIGHT, FontWeight.BOLD).setEndPosMerge(ersteHeaderZeileMerge)
				.addCellProperty(HORI_JUSTIFY, CellHoriJustify.CENTER)
				.addCellProperty(TABLE_BORDER2, BorderFactory.from().allThin().toBorder()).setCharHeight(13)
				.setVertJustify(CellVertJustify2.CENTER).setCellBackColor(headerFarbe).setShrinkToFit(true);
		sheet.getSheetHelper().setStringValueInCell(headerVal);

		Position posSpielerNamen = Position.from(ERSTE_SPALTE_RUNDESPIELPLAN, ZWEITE_HEADER_ZEILE);
		Position posSpielerNamenMerge = Position.from(posSpielerNamen).spaltePlus(2);

		headerVal.setValue(I18n.get("column.header.mannschaft.a")).setPos(posSpielerNamen).setEndPosMerge(posSpielerNamenMerge)
				.addCellProperty(TABLE_BORDER2, BorderFactory.from().allThin().doubleLn().forRight().toBorder());
		sheet.getSheetHelper().setStringValueInCell(headerVal);
		headerVal.setValue(I18n.get("column.header.mannschaft.b")).setPos(posSpielerNamen.spaltePlus(3))
				.setEndPosMerge(posSpielerNamenMerge.spaltePlus(3))
				.addCellProperty(TABLE_BORDER2, BorderFactory.from().allThin().toBorder());
		sheet.getSheetHelper().setStringValueInCell(headerVal);

		Position posSpielerSpalte = Position.from(ERSTE_SPALTE_RUNDESPIELPLAN, ERSTE_DATEN_ZEILE - 1);
		for (int i = 1; i <= 6; i++) {
			sheet.getSheetHelper().setColumnWidth(xsheet, posSpielerSpalte, 4000);
			sheet.getSheetHelper().setColumnCellHoriJustify(xsheet, posSpielerSpalte, CellHoriJustify.CENTER);
			posSpielerSpalte.spaltePlusEins();
		}

		Position ergebnis = Position.from(ERSTE_SPALTE_ERGEBNISSE, ERSTE_DATEN_ZEILE - 1);
		headerVal.setValue(I18n.get("column.header.ergebnis")).setPos(ergebnis).setEndPosMerge(Position.from(ergebnis).spaltePlusEins());
		sheet.getSheetHelper().setStringValueInCell(headerVal);

		AnwurfSpalte.kopfUndBreite(sheet.getSheetHelper(), xsheet, ANWURF_SPALTE, ERSTE_HEADER_ZEILE, headerFarbe,
				konfigurationSheet.isAnwurfAuslosen());

		for (int i = 1; i <= 2; i++) {
			XPropertySet xpropSet = sheet.getSheetHelper().setColumnWidth(xsheet, ergebnis, 1800);
			sheet.getSheetHelper().setProperty(xpropSet, HORI_JUSTIFY, CellHoriJustify.CENTER);
			sheet.getSheetHelper().setProperty(xpropSet, VERT_JUSTIFY, CellVertJustify2.CENTER);
			sheet.getSheetHelper().setProperty(xpropSet, CHAR_WEIGHT, FontWeight.BOLD);
			ergebnis.spaltePlusEins();
		}
	}

	private void headerSpielerNr(XSpreadsheet xsheet) throws GenerateException {
		sheet.processBoxinfo("processbox.formatiere.header");
		Position pos = Position.from(ERSTE_SPIELERNR_SPALTE - 1, ERSTE_DATEN_ZEILE - 1);
		ColumnProperties columnProperties = ColumnProperties.from().setWidth(800).setHoriJustify(CellHoriJustify.CENTER)
				.isVisible(false);
		StringCellValue headerCelVal = StringCellValue.from(xsheet, Position.from(pos), "#")
				.addColumnProperties(columnProperties).setShrinkToFit(true);
		sheet.getSheetHelper().setStringValueInCell(headerCelVal);
		headerCelVal.spaltePlusEins();

		for (int a = 1; a <= 3; a++) {
			sheet.getSheetHelper().setStringValueInCell(headerCelVal.setValue("A" + a));
			headerCelVal.spaltePlusEins();
		}
		for (int b = 1; b <= 3; b++) {
			sheet.getSheetHelper().setStringValueInCell(headerCelVal.setValue("B" + b));
			headerCelVal.spaltePlusEins();
		}
	}

	private void printBereichDefinieren(XSpreadsheet xsheet) throws GenerateException {
		sheet.processBoxinfo("processbox.print.bereich");
		Position letzteZeile = letztePositionRechtsUnten();
		PrintArea.from(xsheet, sheet.getWorkingSpreadsheet())
				.setPrintArea(RangePosition.from(NUMMER_SPALTE_RUNDESPIELPLAN, ERSTE_HEADER_ZEILE, letzteZeile));
		SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(sheet, xsheet, sheet.getWorkingSpreadsheet());
	}

	/**
	 * Blendet je Seite (Team A / Team B) die Spalte des dritten Spielers aus, wenn auf dieser Seite kein Team einen
	 * dritten Spieler hat. Beide Seiten getrennt: Bei Doublette gegen Triplette steht die Triplette nur auf einer.
	 * Maßgeblich ist die Runde selbst, nicht die Doublette-Rückfrage: Auch ohne „Gleiche Paarungen“ ergibt etwa der
	 * Doublette-Modus mit einer durch 4 teilbaren Spielerzahl nur Doubletten.
	 */
	private void dritteSpalteOhneTripletteAusblenden(XSpreadsheet xsheet, MeleeSpielRunde spielRunde)
			throws GenerateException {
		boolean dritteSpalteA = hatTripletteAufSeite(spielRunde, SEITE_A);
		boolean dritteSpalteB = hatTripletteAufSeite(spielRunde, SEITE_B);
		if (dritteSpalteA && dritteSpalteB) {
			return;
		}
		sheet.processBoxinfo("processbox.meldungen.ausblenden");
		if (!dritteSpalteA) {
			sheet.getSheetHelper().setColumnVisible(xsheet, ERSTE_SPALTE_RUNDESPIELPLAN + 2, false);
		}
		if (!dritteSpalteB) {
			sheet.getSheetHelper().setColumnVisible(xsheet, ERSTE_SPALTE_RUNDESPIELPLAN + 5, false);
		}
	}

	/**
	 * Ob auf einer Seite ein Team einen dritten Spieler hat. Die Teams der Runde stehen paarweise hintereinander:
	 * gerader Index = Team A, ungerader Index = Team B.
	 *
	 * @param seite {@link #SEITE_A} oder {@link #SEITE_B}
	 */
	static boolean hatTripletteAufSeite(MeleeSpielRunde spielRunde, int seite) {
		List<Team> teams = spielRunde.teams();
		return IntStream.range(0, teams.size()).filter(index -> index % 2 == seite)
				.anyMatch(index -> teams.get(index).size() > 2);
	}

	private void datenformatieren(XSpreadsheet xsheet) throws GenerateException {
		sheet.processBoxinfo("processbox.formatiere.daten");

		Position datenStartOhneNrSpalte = Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE);
		Position datenEnd = letztePositionRechtsUnten();

		RangePosition datenRangeErsteHaelfteOhneNummer = RangePosition.from(datenStartOhneNrSpalte,
				Position.from(ERSTE_SPALTE_RUNDESPIELPLAN + 2, datenEnd.getZeile()));
		TableBorder2 border = BorderFactory.from().allThin().boldLn().forTop().toBorder();
		sheet.getSheetHelper().setPropertyInRange(xsheet, datenRangeErsteHaelfteOhneNummer, TABLE_BORDER2, border);

		RangePosition datenRangeZweiteHaelfte = RangePosition
				.from(Position.from(ERSTE_SPALTE_RUNDESPIELPLAN + 3, ERSTE_DATEN_ZEILE), datenEnd);
		border = BorderFactory.from().allThin().boldLn().forTop().doubleLn().forLeft().toBorder();
		sheet.getSheetHelper().setPropertyInRange(xsheet, datenRangeZweiteHaelfte, TABLE_BORDER2, border);
		SpielpaarungTrennlinie.setzen(sheet.getSheetHelper(), xsheet, NUMMER_SPALTE_RUNDESPIELPLAN,
				ERSTE_SPALTE_RUNDESPIELPLAN, ERSTE_HEADER_ZEILE, datenEnd.getZeile());

		for (int zeileCntr = ERSTE_HEADER_ZEILE; zeileCntr <= datenEnd.getZeile(); zeileCntr++) {
			sheet.getSheetHelper().setRowProperty(xsheet, zeileCntr, HEIGHT, 800);
		}

		// Zebra-Farbe: Anwurf und Spieler A/B
		RangePosition datenRangeSpielpaarungen = RangePosition.from(
				Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE),
				datenEnd.spalte(ERSTE_SPALTE_ERGEBNISSE - 1));
		spielrundeHelper.formatiereGeradeUngradeSpielpaarungen(sheet, datenRangeSpielpaarungen,
				konfigurationSheet.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfigurationSheet.getSpielRundeHintergrundFarbeUnGeradeStyle());
		RangePosition anwurfRange = RangePosition.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE, ANWURF_SPALTE,
				datenEnd.getZeile());
		sheet.getSheetHelper().setPropertyInRange(xsheet, anwurfRange, HORI_JUSTIFY, CellHoriJustify.CENTER);
		sheet.getSheetHelper().setPropertyInRange(xsheet, anwurfRange, VERT_JUSTIFY, CellVertJustify2.CENTER);
		AnwurfSpalte.datenFormatieren(sheet.getSheetHelper(), xsheet, anwurfRange);

		datenEnd = letztePositionRechtsUnten();
		RangePosition ergbenissRange = RangePosition.from(Position.from(ERSTE_SPALTE_ERGEBNISSE, ERSTE_DATEN_ZEILE),
				Position.from(datenEnd));
		sheet.getSheetHelper().setPropertyInRange(xsheet, ergbenissRange, CHAR_HEIGHT, 16);
		sheet.getSheetHelper().setPropertyInRange(xsheet, ergbenissRange, CHAR_WEIGHT, FontWeight.BOLD);

		spielrundeHelper.formatiereErgebnissRange(sheet, ergbenissRange, ERSTE_SPALTE_ERGEBNISSE);
		// Editierbare Felder (Ergebnis A + B) farblich hervorheben
		EditierbaresZelleFormatHelper.anwenden(sheet, ergbenissRange);

		// Editierbare Zellen: IsLocked=false setzen damit Sheet-Schutz sie nicht sperrt
		var editierbar = new CellProtection();
		editierbar.IsLocked = false;
		sheet.getSheetHelper().setPropertiesInRange(xsheet, ergbenissRange,
				CellProperties.from().setCellProtection(editierbar));

	}
}
