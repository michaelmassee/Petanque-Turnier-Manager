package de.petanqueturniermanager.schweizer.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_HEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.CHAR_WEIGHT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.HORI_JUSTIFY;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.SHRINK_TO_FIT;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;
import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.VERT_JUSTIFY;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.awt.FontWeight;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellVertJustify2;
import com.sun.star.table.TableBorder2;

import de.petanqueturniermanager.basesheet.meldeliste.TeamSpaltenBreite;
import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.algorithmen.schweizer.FreilosBuchholz;
import de.petanqueturniermanager.algorithmen.schweizer.HerunterlosChronik;
import de.petanqueturniermanager.algorithmen.schweizer.SchweizerAuswertung;
import de.petanqueturniermanager.basesheet.meldeliste.WertungsTeilnehmer;
import de.petanqueturniermanager.algorithmen.schweizer.SchweizerSystem;
import de.petanqueturniermanager.algorithmen.schweizer.SchweizerTeamErgebnis;
import de.petanqueturniermanager.algorithmen.schweizer.SchweizerTeamNrAufloeser;
import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeigeHelper;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.BahnBelegung;
import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisBlattLayout;
import de.petanqueturniermanager.basesheet.spielrunde.IZeitplanSpielrundeSheet;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeFooterHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeHelper;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.border.BorderFactory;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;
import de.petanqueturniermanager.helper.cellvalue.StringCellValue;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.print.PrintArea;
import de.petanqueturniermanager.helper.sheet.DefaultSheetPos;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.NewSheet;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.RundenWertungHelper;
import de.petanqueturniermanager.helper.sheet.SheetFreeze;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.TurnierSheet;
import de.petanqueturniermanager.helper.sheet.rangedata.CellData;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveAusloeser;
import de.petanqueturniermanager.model.TeamPaarung;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerKonfigurationSheet;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerRankingModus;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetUpdate;
import de.petanqueturniermanager.supermelee.SpielRundeNr;

/**
 * Erstellung 27.03.2024 / Michael Massee
 */

public abstract class SchweizerAbstractSpielrundeSheet extends SheetRunner implements IZeitplanSpielrundeSheet, PtmOnlineLiveAusloeser {

	private static final Logger LOGGER = LogManager.getLogger(SchweizerAbstractSpielrundeSheet.class);

	public static final int SHEET_COLOR = SheetTabFarben.SPIELRUNDE;
	public static final String SHEET_NAMEN = "Spielrunde";

	public static final int ERSTE_HEADER_ZEILE = 0;
	public static final int ZWEITE_HEADER_ZEILE = ERSTE_HEADER_ZEILE + 1;
	public static final int ERSTE_DATEN_ZEILE = ZWEITE_HEADER_ZEILE + 1;

	public static final int NR_CHARHEIGHT = 18;
	public static final int BAHN_NR_SPALTE = 0;
	/**
	 * Anwurf „A“/„B“ je Begegnung ({@link AnwurfSpalte}). Gehört seit 5.40.56 fest zum Layout, bei ausgeschaltetem
	 * „Anwurf auslosen“ leer und ausgeblendet; ältere Blätter stellt {@code SchweizerAnwurfSpalteEinfuegen} um.
	 */
	public static final int ANWURF_SPALTE = BAHN_NR_SPALTE + 1;
	public static final int TEAM_A_SPALTE = ANWURF_SPALTE + 1;
	/** Breite der Mannschaftsspalten im Namens-Modus: 6 cm (Spielernamen siehe {@link TeamSpaltenBreite}). */
	private static final int TEAM_SPALTE_NAME_BREITE = 6000;
	public static final int TEAM_B_SPALTE = TEAM_A_SPALTE + 1;
	public static final int ERG_TEAM_A_SPALTE = TEAM_B_SPALTE + 1;
	public static final int ERG_TEAM_B_SPALTE = ERG_TEAM_A_SPALTE + 1;
	/**
	 * Nur befuellt bei aktiver Rundenzeitplanung (isDurchgangAufteilungWirksam), sonst leer.
	 * Zeigt die Startzeit eines Durchgangs in dessen erster Datenzeile und die Endzeit in dessen
	 * letzter Datenzeile (bei einzeiligen Durchgaengen ueberschreibt die Endzeit die Startzeit in
	 * derselben Zelle — die Endzeit ist die fuer die Weiterverkettung massgebliche Zelle, siehe
	 * {@link #durchgangInfoSpaltenSchreiben}). Durchgaenge werden NICHT per Text-Label markiert,
	 * sondern durch eine doppelte horizontale Linie am oberen Rand der ersten Zeile getrennt,
	 * siehe {@link #durchgangTrennlinienSetzen}.
	 */
	public static final int ZEIT_SPALTE = ERG_TEAM_B_SPALTE + 1;
	public static final int FEHLER_SPALTE = ZEIT_SPALTE + 1;

	/** Lage der Paarungen und Ergebnisse für die Prüfung vor der nächsten Runde. */
	public static final ErgebnisBlattLayout ERGEBNIS_LAYOUT = ErgebnisBlattLayout.einspaltig(ERSTE_DATEN_ZEILE,
			BAHN_NR_SPALTE, ErgebnisBlattLayout.KEY_NR, TEAM_A_SPALTE, TEAM_B_SPALTE, ERG_TEAM_A_SPALTE,
			ERG_TEAM_B_SPALTE);

	private final SchweizerKonfigurationSheet konfigurationSheet;
	private final SchweizerMeldeListeSheetUpdate meldeListe;
	private final SpielrundeHelper spielrundeHelper;
	private final String sheetBaseName;
	private SpielRundeNr spielRundeNrInSheet = null;
	private volatile boolean forceOk = false; // wird fuer Test verwendet

	//	private SpielRundeNr sheetSpielRundeNr = null; // muss nicht der Aktive sein

	protected SchweizerAbstractSpielrundeSheet(WorkingSpreadsheet workingSpreadsheet) {
		this(workingSpreadsheet, TurnierSystem.SCHWEIZER, SHEET_NAMEN);
	}

	protected SchweizerAbstractSpielrundeSheet(WorkingSpreadsheet workingSpreadsheet, TurnierSystem ts,
			String sheetBaseName) {
		super(workingSpreadsheet, ts, sheetBaseName);
		this.sheetBaseName = sheetBaseName;
		konfigurationSheet = initKonfigurationSheet(workingSpreadsheet);
		meldeListe = initMeldeListeSheet(workingSpreadsheet);
		spielrundeHelper = new SpielrundeHelper(this, NR_CHARHEIGHT, NR_CHARHEIGHT, true,
				konfigurationSheet.getSpielRundeHintergrundFarbeGeradeStyle(),
				konfigurationSheet.getSpielRundeHintergrundFarbeUnGeradeStyle());
	}

	protected SchweizerKonfigurationSheet initKonfigurationSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new SchweizerKonfigurationSheet(workingSpreadsheet);
	}

	@Override
	public SchweizerKonfigurationSheet getKonfigurationSheet() {
		return konfigurationSheet;
	}

	protected final boolean canStart(TeamMeldungen meldungen) throws GenerateException {
		if (getSpielRundeNr().getNr() < 1) {
			getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
			MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
					.message(I18n.get("schweizer.spielrunde.fehler.ungueltige.spielrunde", getSpielRundeNr().getNr()))
					.show();
			return false;
		}

		if (meldungen.size() < 6) {
			getSheetHelper().setActiveSheet(getMeldeListe().getXSpreadSheet());
			MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.aktuelle.spielrunde.fehler"))
					.message(I18n.get("schweizer.spielrunde.fehler.zu.wenige.meldungen", meldungen.size()))
					.show();
			return false;
		}
		return true;
	}

	@VisibleForTesting
	protected SchweizerMeldeListeSheetUpdate initMeldeListeSheet(WorkingSpreadsheet workingSpreadsheet) {
		return new SchweizerMeldeListeSheetUpdate(workingSpreadsheet);
	}

	/**
	 * Liefert den Metadaten-Schlüssel für die Spielrunde mit der angegebenen Nummer.
	 * Subklassen (z.B. Maastrichter) können dies überschreiben um einen anderen Schlüssel zu verwenden.
	 */
	@Override
	public String getSpielrundeSchluessel(int rundeNr) {
		return SheetMetadataHelper.schluesselSchweizerSpielrunde(rundeNr);
	}

	@Override
	public XSpreadsheet getXSpreadSheet() throws GenerateException {
		var rundeNr = getSpielRundeNr();
		return SheetMetadataHelper.findeSheetUndHeile(
				getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
				getSpielrundeSchluessel(rundeNr.getNr()), getLegacySheetName(rundeNr));
	}

	/**
	 * Gibt den lokalisierten Tabellennamen für eine Spielrunde zurück (für die Sheet-Erstellung).
	 * Kann von Subklassen überschrieben werden (z.B. für Maastrichter Vorrunden).
	 */
	@Override
	public String getSheetName(SpielRundeNr nr) {
		return SheetNamen.spielrunde(nr.getNr());
	}

	/**
	 * Gibt den unveränderlichen deutschen Legacy-Namen zurück (für {@code findeSheetUndHeile}-Fallback
	 * bei älteren Dokumenten ohne Metadaten).
	 */
	protected final String getLegacySheetName(SpielRundeNr nr) {
		return nr.getNr() + ". " + sheetBaseName;
	}

	@Override
	public final TurnierSheet getTurnierSheet() throws GenerateException {
		return TurnierSheet.from(getXSpreadSheet(), getWorkingSpreadsheet());
	}

	@Override
	public final SpielRundeNr getSpielRundeNr() throws GenerateException {
		return getKonfigurationSheet().getAktiveSpielRunde();
	}

	@Override
	public int getErsteHeaderZeile() {
		return ERSTE_HEADER_ZEILE;
	}

	@Override
	public int getZweiteHeaderZeile() {
		return ZWEITE_HEADER_ZEILE;
	}

	@Override
	public int getErsteDatenZeile() {
		return ERSTE_DATEN_ZEILE;
	}

	@Override
	public int getBahnNrSpalte() {
		return BAHN_NR_SPALTE;
	}

	@Override
	public int getZeitSpalte() {
		return ZEIT_SPALTE;
	}

	@Override
	public int getNrCharHeight() {
		return NR_CHARHEIGHT;
	}

	public SpielRundeNr getSpielRundeNrInSheet() {
		return spielRundeNrInSheet;
	}

	public void setSpielRundeNrInSheet(SpielRundeNr spielRundeNrInSheet) {
		this.spielRundeNrInSheet = spielRundeNrInSheet;
	}

	public SchweizerMeldeListeSheetUpdate getMeldeListe() {
		return meldeListe;
	}

	/**
	 * Liest alle gespielten Runden ein und befüllt:
	 * <ul>
	 *   <li>Team-Gegner-Beziehungen (für Auslosung der nächsten Runde)</li>
	 *   <li>Freilos-Flags</li>
	 * </ul>
	 * Freilose zählen für den Freilos-Buchholz nur in Runden mit mindestens einem eingetragenen Ergebnis
	 * (gleiche Regel wie {@link de.petanqueturniermanager.algorithmen.schweizer.SchweizerRundenLeser}).
	 * <p>
	 * Die Historie umfasst alle Meldungen, unabhängig vom Aktiv-Wert: Eine bereits gespielte Begegnung zählt für den
	 * weiterhin aktiven Gegner unverändert (Siege, Punkte, Buchholz), auch wenn das andere Team ausgestiegen ist oder
	 * seine Aktiv-Zelle geleert wurde (siehe {@link WertungsTeilnehmer}). Sonst wiche die Auslosung von der Rangliste
	 * ab. Nur die Gegner-/Freilos-Markierungen für die Paarung werden ausschließlich an den aktiven Teams gesetzt.
	 * Runden, die ein Team während eines Ausstiegs verpasst, zählen nicht (keine Default-Wertung).
	 *
	 * @param aktiveMeldungen aktive Teams (Teilnehmer der neuen Runde)
	 * @param abSpielrunde    erste einzulesende Runde (inkl.)
	 * @param bisSpielrunde   letzte einzulesende Runde (inkl.)
	 * @return Auswertungsdaten je Meldung, Anzahl gewerteter Runden und Teams mit Partie
	 */
	protected SchweizerAuswertung gespieltenRundenEinlesen(TeamMeldungen aktiveMeldungen, int abSpielrunde,
			int bisSpielrunde) throws GenerateException {

		Set<Integer> historischeTeamNrn = historischeTeamNrn(aktiveMeldungen);
		Map<Integer, int[]> statsMap = new HashMap<>(); // teamNr → [0]=siege, [1]=punktediff, [2]=punkte+
		Map<Integer, List<Integer>> gegnerMap = new HashMap<>();
		for (int teamNr : historischeTeamNrn) {
			statsMap.put(teamNr, new int[3]);
			gegnerMap.put(teamNr, new ArrayList<>());
		}
		var chronik = new HerunterlosChronik();
		Map<Integer, Integer> freiloseJeTeam = new HashMap<>();
		Set<Integer> teamsMitPartie = new HashSet<>();
		int anzGewerteteRunden = 0;

		if (bisSpielrunde >= abSpielrunde && bisSpielrunde >= 1) {
			int spielrunde = (abSpielrunde > 1) ? abSpielrunde : 1;
			processBoxinfo("processbox.gespielte.runden.einlesen", spielrunde, bisSpielrunde);
			var xDoc = getWorkingSpreadsheet().getWorkingSpreadsheetDocument();
			var teamNrAufloeser = new SchweizerTeamNrAufloeser(getMeldeListe()::erstelleTeamAnzeigeIndex,
					() -> MeldelisteUuidIndex.lese(getWorkingSpreadsheet()));

			for (; spielrunde <= bisSpielrunde; spielrunde++) {
				SheetRunner.testDoCancelTask();
				// Iterations-Lookup: Metadaten-first (überlebt Umbenennung), Fallback auf Namen
				String rundenSchluessel = getSpielrundeSchluessel(spielrunde);
				XSpreadsheet sheet = SheetMetadataHelper.findeSheetUndHeile(xDoc,
						rundenSchluessel, getSheetName(SpielRundeNr.from(spielrunde)));
				if (sheet == null || RundenWertungHelper.istNichtGewertet(xDoc, sheet, rundenSchluessel)) {
					// nicht gewertete Runden zählen auch nicht zur Paarungshistorie
					continue;
				}
				Map<Integer, Integer> siegeVorRunde = siegeJeTeam(statsMap);
				List<HerunterlosChronik.Begegnung> begegnungen = new ArrayList<>();
				List<Integer> freilosTeams = new ArrayList<>();
				boolean hatErgebnis = leseRundeEin(sheet, teamNrAufloeser, aktiveMeldungen, historischeTeamNrn,
						statsMap, gegnerMap, begegnungen, freilosTeams);
				chronik.vermerkeRunde(spielrunde, begegnungen, freilosTeams, siegeVorRunde);
				begegnungen.forEach(begegnung -> {
					teamsMitPartie.add(begegnung.nrA());
					teamsMitPartie.add(begegnung.nrB());
				});
				teamsMitPartie.addAll(freilosTeams);
				if (hatErgebnis) {
					anzGewerteteRunden++;
					freilosTeams.forEach(teamNr -> freiloseJeTeam.merge(teamNr, 1, Integer::sum));
				}
			}
		}

		List<SchweizerTeamErgebnis> ergebnisse = new ArrayList<>();
		for (int teamNr : historischeTeamNrn) {
			int[] stats = statsMap.get(teamNr);
			ergebnisse.add(new SchweizerTeamErgebnis(teamNr, stats[0], stats[1], stats[2], gegnerMap.get(teamNr),
					chronik.rundenFuer(teamNr), freiloseJeTeam.getOrDefault(teamNr, 0)));
		}
		return new SchweizerAuswertung(ergebnisse, anzGewerteteRunden, teamsMitPartie);
	}

	/**
	 * Teams, deren bisherige Begegnungen in die Auswertung eingehen: alle Meldungen, unabhängig vom Aktiv-Wert, und
	 * zusätzlich die übergebenen aktiven Teams. Gelöschte Meldungen fehlen.
	 */
	private Set<Integer> historischeTeamNrn(TeamMeldungen aktiveMeldungen) throws GenerateException {
		Set<Integer> teamNrn = new LinkedHashSet<>();
		aktiveMeldungen.teams().forEach(team -> teamNrn.add(team.getNr()));
		getMeldeListe().getAlleMeldungen().teams().forEach(team -> teamNrn.add(team.getNr()));
		return teamNrn;
	}

	/**
	 * Trägt für Teams, die bereits gespielt haben, deren Aktiv-Zelle aber leer ist, „ausgestiegen“ ein (Wert 2). Die
	 * Wertung behandelt sie ohnehin so; der Eintrag macht es in der Meldeliste und bei PTM-Online sichtbar.
	 */
	protected void leereAktivZellenAlsAusgestiegenEintragen(SchweizerAuswertung auswertung)
			throws GenerateException {
		SchweizerMeldeListeSheetUpdate meldeliste = getMeldeListe();
		WertungsTeilnehmer.alsAusgestiegenEintragen(meldeliste, meldeliste.getAktivSpalte(),
				SchweizerMeldeListeSheetUpdate.AKTIV_WERT_AUSGESTIEGEN, WertungsTeilnehmer.ohneAktivWertMitPartie(
						meldeliste.getAktiveUndAusgesetztMeldungen(), auswertung.teamsMitPartie()));
	}

	private static Map<Integer, Integer> siegeJeTeam(Map<Integer, int[]> statsMap) {
		Map<Integer, Integer> siege = new HashMap<>();
		statsMap.forEach((teamNr, stats) -> siege.put(teamNr, stats[0]));
		return siege;
	}

	/**
	 * @return {@code true}, wenn die Runde mindestens ein eingetragenes Ergebnis hat
	 */
	private boolean leseRundeEin(XSpreadsheet sheet, SchweizerTeamNrAufloeser teamNrAufloeser,
			TeamMeldungen aktiveMeldungen, Set<Integer> historischeTeamNrn, Map<Integer, int[]> statsMap,
			Map<Integer, List<Integer>> gegnerMap, List<HerunterlosChronik.Begegnung> begegnungen,
			List<Integer> freilosTeams) throws GenerateException {
		RangePosition readRange = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, ERG_TEAM_B_SPALTE,
				ERSTE_DATEN_ZEILE + 999);
		RangeData rowsData = RangeHelper
				.from(sheet, getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), readRange).getDataFromRange();
		String[][] teamFormeln = getSheetHelper().getFormulaArrayFromRange(sheet, RangePosition.from(TEAM_A_SPALTE,
				ERSTE_DATEN_ZEILE, TEAM_B_SPALTE, ERSTE_DATEN_ZEILE + 999));

		boolean hatErgebnis = false;
		for (int i = 0; i < rowsData.size(); i++) {
			RowData row = rowsData.get(i);
			if (row.size() < 2) {
				break;
			}
			int nrA = teamNrAufloeser.teamA(row, teamFormeln[i][0]);
			if (nrA == SchweizerTeamNrAufloeser.KEIN_TEAM) {
				break; // Ende der Daten
			}
			if (!historischeTeamNrn.contains(nrA)) {
				continue; // Meldung gelöscht, überspringen
			}
			Team aktivesTeamA = aktiveMeldungen.getTeam(nrA);

			int nrB = teamNrAufloeser.teamB(row, teamFormeln[i][1]);
			if (nrB == SchweizerTeamNrAufloeser.KEIN_TEAM) {
				// Freilos für Team A – Sieg zählen und die konfigurierten Freispiel-Punkte
				// verbuchen (in der Zeile bereits als ERG-Werte vorbelegt, siehe
				// teamPaarungenEinfuegen()). Ohne das wich die Punktedifferenz hier von der
				// Rangliste (SchweizerRanglisteSheet/SchweizerRundenLeser) ab und sortierte die
				// Setzliste für die nächste Runde bei Freilos-Teams falsch ein.
				if (aktivesTeamA != null) {
					aktivesTeamA.setHatteFreilos(true);
				}
				int[] statsA = statsMap.computeIfAbsent(nrA, k -> new int[3]);
				int freispielPlus = getKonfigurationSheet().getFreispielPunktePlus();
				int freispielMinus = getKonfigurationSheet().getFreispielPunkteMinus();
				freilosTeams.add(nrA); // Freilos = Runde ohne gleich starken Gegner, zählt als Herunterlosung
				statsA[0]++; // siege
				statsA[1] += freispielPlus - freispielMinus; // punktediff
				statsA[2] += freispielPlus; // punkte+
				continue;
			}
			if (!historischeTeamNrn.contains(nrB)) {
				continue; // Meldung gelöscht, überspringen
			}
			Team aktivesTeamB = aktiveMeldungen.getTeam(nrB);
			if (aktivesTeamA != null && aktivesTeamB != null) {
				// Wiederholungsschutz nur unter Teilnehmern der neuen Runde; registriert gegenseitig
				aktivesTeamA.addGegner(aktivesTeamB);
			}
			begegnungen.add(new HerunterlosChronik.Begegnung(nrA, nrB));

			gegnerMap.computeIfAbsent(nrA, k -> new ArrayList<>()).add(nrB);
			gegnerMap.computeIfAbsent(nrB, k -> new ArrayList<>()).add(nrA);

			int ergA = (row.size() > 2) ? row.get(2).getIntVal(0) : 0; // ERG_TEAM_A_SPALTE (relativ: 2)
			int ergB = (row.size() > 3) ? row.get(3).getIntVal(0) : 0; // ERG_TEAM_B_SPALTE (relativ: 3)

			hatErgebnis |= ergA > 0 || ergB > 0;

			int[] statsA = statsMap.computeIfAbsent(nrA, k -> new int[3]);
			int[] statsB = statsMap.computeIfAbsent(nrB, k -> new int[3]);
			statsA[2] += ergA; // punkte+
			statsB[2] += ergB; // punkte+
			statsA[1] += ergA - ergB; // punktediff
			statsB[1] += ergB - ergA; // punktediff
			if (ergA > ergB) {
				statsA[0]++; // siege
			} else if (ergB > ergA) {
				statsB[0]++; // siege
			}
		}
		return hatErgebnis;
	}

	/**
	 * Sortiert die aktiven Teams nach Ranglisten-Kriterien (Schweizer System)
	 * und gibt eine neue TeamMeldungen-Liste in dieser Reihenfolge zurück.
	 */
	protected TeamMeldungen sortierteTeamMeldungen(TeamMeldungen aktiveMeldungen, SchweizerAuswertung auswertung)
			throws GenerateException {
		SchweizerRankingModus modus = getKonfigurationSheet().getRankingModus();
		var freilosBuchholz = new FreilosBuchholz(getKonfigurationSheet().getFreilosBuchholzModus(),
				auswertung.anzGewerteteRunden());
		List<SchweizerTeamErgebnis> sortiert = new SchweizerSystem()
				.sortiereNachAuswertungskriterien(auswertung.ergebnisse(), modus, freilosBuchholz);

		TeamMeldungen sortierteMeldungen = new TeamMeldungen();
		for (SchweizerTeamErgebnis erg : sortiert) {
			Team team = aktiveMeldungen.getTeam(erg.teamNr());
			if (team != null) {
				sortierteMeldungen.addTeamWennNichtVorhanden(team);
			}
		}
		return sortierteMeldungen;
	}

	/**
	 * enweder einfach ein laufende nummer, oder jenachdem was in der konfig steht die Spielbahnnummer<br>
	 * property getSpielrundeSpielbahn<br>
	 * X = nur ein laufende paarungen nummer<br>
	 * L = Spielbahn -> leere Spalte<br>
	 * N = Spielbahn -> durchnumeriert<br>
	 * R = Spielbahn -> random<br>
	 *
	 * @throws GenerateException
	 */
	private void datenErsteSpalte(List<TeamPaarung> paarungen) throws GenerateException {
		Position letztePos = letztePositionRechtsUnten();
		if (letztePos == null) {
			throw new GenerateException(I18n.get("schweizer.spielrunde.fehler.keine.paarungen"));
		}
		Integer headerColor = getKonfigurationSheet().getSpielRundeHeaderFarbe();
		Integer letzteZeile = letztePos.getZeile();
		SpielrundeSpielbahn spielrundeSpielbahn = getKonfigurationSheet().getSpielrundeSpielbahn();

		BahnBelegung belegung = bahnBelegung(paarungen);
		spielrundeHelper.datenErsteSpalte(spielrundeSpielbahn, ERSTE_DATEN_ZEILE, letzteZeile, BAHN_NR_SPALTE,
				ERSTE_HEADER_ZEILE, headerColor, belegung);
		bahnNrDuplikatPruefungFallsDurchgaenge(belegung);
	}

	private void header() throws GenerateException {
		processBoxinfo("processbox.formatiere.header");
		Integer headerColor = getKonfigurationSheet().getSpielRundeHeaderFarbe();
		boolean nameMode = getKonfigurationSheet().getSpielplanTeamAnzeige() != TeamAnzeige.NR;

		Position headerStart = Position.from(TEAM_A_SPALTE, ERSTE_HEADER_ZEILE);

		StringCellValue headerValue = StringCellValue.from(getXSpreadSheet(), headerStart)
				.setVertJustify(CellVertJustify2.CENTER).setHoriJustify(CellHoriJustify.CENTER)
				.setBorder(BorderFactory.from().allThin().toBorder()).setCellBackColor(headerColor)
				.setCharHeight(NR_CHARHEIGHT).setShrinkToFit(true).setEndPosMergeSpaltePlus(3)
				.setValue(I18n.get("schweizer.spielrunde.header.spielrunde", getSpielRundeNr().getNr()));
		getSheetHelper().setStringValueInCell(headerValue);

		int zeile2CharHeight = nameMode ? 12 : NR_CHARHEIGHT;
		String labelA = nameMode ? I18n.get("schweizer.spielrunde.spalte.mannschaft.a") : "A";
		String labelB = nameMode ? I18n.get("schweizer.spielrunde.spalte.mannschaft.b") : "B";

		StringCellValue headerValueZeile2 = StringCellValue
				.from(getXSpreadSheet(), headerStart.zeile(ZWEITE_HEADER_ZEILE)).setVertJustify(CellVertJustify2.CENTER)
				.setHoriJustify(CellHoriJustify.CENTER)
				.setBorder(BorderFactory.from().allThin().boldLn().forBottom().toBorder()).setCellBackColor(headerColor)
				.setCharHeight(zeile2CharHeight).setShrinkToFit(true);

		headerValueZeile2.setValue(labelA);
		getSheetHelper().setStringValueInCell(headerValueZeile2);

		headerValueZeile2.setValue(labelB).spaltePlus(1);
		getSheetHelper().setStringValueInCell(headerValueZeile2);

		headerValueZeile2.setValue(I18n.get("schweizer.spielrunde.spalte.ergebnis")).spaltePlus(1).setEndPosMergeSpaltePlus(1);
		getSheetHelper().setStringValueInCell(headerValueZeile2);

		AnwurfSpalte.kopfUndBreite(getSheetHelper(), getXSpreadSheet(), ANWURF_SPALTE, ERSTE_HEADER_ZEILE, headerColor,
				getKonfigurationSheet().isAnwurfAuslosen());

		rundenStartzeitFeld();
	}

	private int teamSpaltenBreite() throws GenerateException {
		return TeamSpaltenBreite.fuer(getKonfigurationSheet().getSpielplanTeamAnzeige(),
				getKonfigurationSheet().isMeldeListeTeamnameAnzeigen(), getKonfigurationSheet().getMeldeListeFormation(),
				TEAM_SPALTE_NAME_BREITE);
	}

	/**
	 * spalten Teampaarungen + Ergebnis
	 * 
	 * @throws GenerateException
	 */

	private void datenformatieren() throws GenerateException {
		processBoxinfo("processbox.formatiere.daten");

		XSpreadsheet sheet = getXSpreadSheet();
		Position datenStart = Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE);
		Position datenEnd = letztePositionRechtsUnten();

		// komplett mit normal gitter (Anwurf, A, B, Erg)
		RangePosition datenRangeInclErg = RangePosition.from(datenStart, datenEnd);
		TableBorder2 border = BorderFactory.from().allThin().toBorder();
		getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, TABLE_BORDER2, border);

		SpielrundeHintergrundFarbeGeradeStyle geradeColor = getKonfigurationSheet()
				.getSpielRundeHintergrundFarbeGeradeStyle();
		SpielrundeHintergrundFarbeUnGeradeStyle unGeradeColor = getKonfigurationSheet()
				.getSpielRundeHintergrundFarbeUnGeradeStyle();

		// Zebra-Farbe: Team-A- und Team-B-Spalten
		RangePosition datenRangeSpielpaarungen = RangePosition.from(datenRangeInclErg).startSpalte(TEAM_A_SPALTE)
				.endeSpalte(TEAM_B_SPALTE);
		spielrundeHelper.formatiereGeradeUngradeSpielpaarungen(this, datenRangeSpielpaarungen, geradeColor,
				unGeradeColor);

		// Alle Spalten (Anwurf, A, B, Erg) zentrieren
		getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, HORI_JUSTIFY, CellHoriJustify.CENTER);
		getSheetHelper().setPropertyInRange(sheet, datenRangeInclErg, VERT_JUSTIFY, CellVertJustify2.CENTER);

		AnwurfSpalte.datenFormatieren(getSheetHelper(), sheet,
				RangePosition.from(datenRangeInclErg).endeSpalte(ANWURF_SPALTE));

		RangePosition abSpalten = RangePosition.from(datenRangeInclErg).startSpalte(TEAM_A_SPALTE)
				.endeSpalte(TEAM_B_SPALTE);
		if (getKonfigurationSheet().getSpielplanTeamAnzeige() != TeamAnzeige.NR) {
			// Namens-Modus: Font 12, an Zellgröße anpassen
			getSheetHelper().setPropertyInRange(sheet, abSpalten, CHAR_HEIGHT, 12);
			getSheetHelper().setPropertyInRange(sheet, abSpalten, SHRINK_TO_FIT, Boolean.TRUE);
			int breite = teamSpaltenBreite();
			getSheetHelper().setColumnWidth(sheet, TEAM_A_SPALTE, breite);
			getSheetHelper().setColumnWidth(sheet, TEAM_B_SPALTE, breite);
		} else {
			// Teamnummer-Modus: große Schrift für A/B-Spalten
			getSheetHelper().setPropertyInRange(sheet, abSpalten, CHAR_HEIGHT, 32);
			getSheetHelper().setPropertyInRange(sheet, abSpalten, CHAR_WEIGHT, FontWeight.BOLD);
		}

		// Ergebnis-Spalten: Zebra + Validierung 0–13 (wie Supermelee)
		datenEnd = letztePositionRechtsUnten(); // neu einlesen
		RangePosition ergebnisRange = RangePosition.from(
				Position.from(ERG_TEAM_A_SPALTE, ERSTE_DATEN_ZEILE), Position.from(datenEnd));

		getSheetHelper().setPropertyInRange(sheet, ergebnisRange, CHAR_HEIGHT, 32);
		getSheetHelper().setPropertyInRange(sheet, ergebnisRange, CHAR_WEIGHT, FontWeight.BOLD);

		spielrundeHelper.formatiereErgebnissRange(this, ergebnisRange, ERG_TEAM_A_SPALTE);

		// Editierbare Felder hervorheben: Ergebnis-Spalten A und B ohne Freilos-Zeilen –
		// deren Ergebnis ist per Freispiel-Property vorbelegt und bleibt gesperrt
		// (siehe SchweizerBlattschutzKonfiguration).
		if (datenEnd != null) {
			for (RangePosition bereich : ermittleEditierbareErgebnisBereiche(sheet,
					getWorkingSpreadsheet().getWorkingSpreadsheetDocument(), datenEnd.getZeile())) {
				EditierbaresZelleFormatHelper.anwenden(this, bereich);
			}
		}
	}

	/**
	 * Liefert die editierbaren Ergebnis-Bereiche einer Spielrunde. Freilos-Zeilen (Team B leer) werden ausgespart,
	 * sodass deren Ergebniszellen weder die Editierfarbe noch eine Freigabe im Blattschutz erhalten.
	 *
	 * @param letzteZeile letzte Datenzeile (inklusive)
	 */
	public static List<RangePosition> ermittleEditierbareErgebnisBereiche(XSpreadsheet sheet,
			XSpreadsheetDocument xDoc, int letzteZeile) throws GenerateException {
		return SpielrundeHelper.ergebnisBereicheOhneFreilos(sheet, xDoc, TEAM_B_SPALTE, ERG_TEAM_A_SPALTE,
				ERG_TEAM_B_SPALTE, ERSTE_DATEN_ZEILE, letzteZeile);
	}

	/**
	 * Setzt den Druckbereich über die gesamte Tabelle
	 * (von BAHN_NR_SPALTE/ERSTE_HEADER_ZEILE bis ERG_TEAM_B_SPALTE/letzte Datenzeile, ohne Fehler-Spalte).
	 */
	private void druckBereichSetzen() throws GenerateException {
		processBoxinfo("processbox.print.bereich");
		Position letztePos = letztePositionRechtsUnten();
		if (letztePos == null) {
			return;
		}
		// Bei aktiver Zeitplanung wird der Druckbereich bis ZEIT_SPALTE erweitert (ohne FEHLER_SPALTE).
		int letzteDruckSpalte = getKonfigurationSheet().isZeitplanAktiv() ? ZEIT_SPALTE : ERG_TEAM_B_SPALTE;
		RangePosition druckBereich = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE,
				Position.from(letzteDruckSpalte, letztePos.getZeile()));
		PrintArea.from(getXSpreadSheet(), getWorkingSpreadsheet()).setPrintArea(druckBereich);
		SpielrundeFooterHelper.schreibeFooterUndErweitereDruckbereich(this, getXSpreadSheet(), getWorkingSpreadsheet());
	}

	/**
	 * Setzt Trennlinien:
	 * <ul>
	 *   <li>Doppelte Linie rechts von BAHN_NR_SPALTE (erste Spalte)</li>
	 *   <li>Doppelte Linie rechts von TEAM_B_SPALTE (Trennlinie B/Ergebnis)</li>
	 * </ul>
	 * Muss nach allen anderen Formatierungen aufgerufen werden.
	 */
	private void trennlinienSetzen() throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		Position letztePos = letztePositionRechtsUnten();
		if (letztePos == null) {
			return;
		}
		int letzteZeile = letztePos.getZeile();

		// Doppelte Linie rechts von BAHN_NR_SPALTE
		RangePosition bahnNrRange = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE,
				BAHN_NR_SPALTE, letzteZeile);
		getSheetHelper().setPropertyInRange(sheet, bahnNrRange, TABLE_BORDER2,
				BorderFactory.from().allThin().doubleLn().forRight().toBorder());

		// Doppelte Trennlinie rechts von TEAM_B_SPALTE (zwischen B und Ergebnis)
		RangePosition teamBRange = RangePosition.from(TEAM_B_SPALTE, ERSTE_HEADER_ZEILE,
				TEAM_B_SPALTE, letzteZeile);
		getSheetHelper().setPropertyInRange(sheet, teamBRange, TABLE_BORDER2,
				BorderFactory.from().allThin().doubleLn().forRight().toBorder());

		// Dicke untere Linie für die gesamte zweite Header-Zeile (ohne Fehler-Spalte)
		// Nur BottomLine setzen (IsBottomLineValid=true), andere Borders bleiben erhalten
		RangePosition headerUntenRange = RangePosition.from(BAHN_NR_SPALTE, ZWEITE_HEADER_ZEILE,
				ERG_TEAM_B_SPALTE, ZWEITE_HEADER_ZEILE);
		getSheetHelper().setPropertyInRange(sheet, headerUntenRange, TABLE_BORDER2,
				BorderFactory.from().boldLn().forBottom().toBorder());

		// BAHN_NR_SPALTE und ANWURF_SPALTE sind vertikal über ERSTE_HEADER_ZEILE+ZWEITE_HEADER_ZEILE
		// gemerged (rotierte "Bahn/Nr"-Beschriftung, siehe SpielrundeHelper.datenErsteSpalte, bzw.
		// AnwurfSpalte). Fuer gemergte Zellen wird die untere Rand-Linie beim Rendern von der
		// ANKER-Zelle (erste Zeile des Merge) bestimmt, nicht von der oben gesetzten zweiten Zeile —
		// sonst fehlt die dicke Linie unter "Nr" visuell, obwohl das Property-Objekt korrekt gesetzt ist.
		RangePosition bahnNrHeaderAnker = RangePosition.from(BAHN_NR_SPALTE, ERSTE_HEADER_ZEILE,
				ANWURF_SPALTE, ERSTE_HEADER_ZEILE);
		getSheetHelper().setPropertyInRange(sheet, bahnNrHeaderAnker, TABLE_BORDER2,
				BorderFactory.from().boldLn().forBottom().toBorder());
	}

	/**
	 * Fügt rechts neben den Ergebnisspalten eine Fehler-Spalte ein.
	 * <p>
	 * Pro Datenzeile wird eine Formel eingetragen, die „FEHLER" anzeigt, wenn:
	 * <ul>
	 *   <li>ein Ergebnis außerhalb 0–13 liegt</li>
	 *   <li>beide Ergebnisse gleich sind (Unentschieden nicht erlaubt)</li>
	 *   <li>genau eine der beiden Zellen leer ist</li>
	 * </ul>
	 */
	private void fehlerSpalteFormatieren() throws GenerateException {
		XSpreadsheet sheet = getXSpreadSheet();
		Position letztePos = letztePositionRechtsUnten();
		if (letztePos == null) {
			return;
		}
		int letzteZeile = letztePos.getZeile();

		getSheetHelper().setColumnWidth(sheet, Position.from(FEHLER_SPALTE, ERSTE_HEADER_ZEILE), 1800);

		for (int zeile = ERSTE_DATEN_ZEILE; zeile <= letzteZeile; zeile++) {
			String ergA = Position.from(ERG_TEAM_A_SPALTE, zeile).getAddress();
			String ergB = Position.from(ERG_TEAM_B_SPALTE, zeile).getAddress();

			// @formatter:off
			String formel = "IF(OR(" +
					"AND(ISBLANK(" + ergA + ");ISBLANK(" + ergB + "));" +
					"AND(" + ergA + "<14;" + ergB + "<14;" + ergA + ">-1;" + ergB + ">-1;" + ergA + "<>" + ergB + ")" +
					");\"\";\"" + I18n.get("schweizer.spielrunde.fehler.formel") + "\")";
			// @formatter:on

			StringCellValue cv = StringCellValue
					.from(sheet, Position.from(FEHLER_SPALTE, zeile), formel)
					.setCharColor(ColorHelper.CHAR_COLOR_RED)
					.setCharWeight(FontWeight.BOLD)
					.setCharHeight(14)
					.setHoriJustify(CellHoriJustify.CENTER);
			getSheetHelper().setFormulaInCell(cv);
		}
	}

	/**
	 * Spalte SpielerNR A verwenden um die letzte zeile zu ermitteln<br>
	 * Spalte ist dann ergebniss Team B
	 * 
	 * @return
	 * @throws GenerateException
	 */

	public Position letztePositionRechtsUnten() throws GenerateException {
		Position spielerNrPos = Position.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE);

		RangePosition erstSpielrNrRange = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, TEAM_A_SPALTE,
				ERSTE_DATEN_ZEILE + 999);

		// alle Daten einlesen (String oder Integer je nach Spielplan-Anzeige-Modus)
		RangeData nrDaten = RangeHelper.from(this, erstSpielrNrRange).getDataFromRange();

		// erste leere Zelle (leer = weder Int-Wert noch String-Inhalt)
		int index = IntStream.range(0, nrDaten.size()).filter(nrDatenIdx -> {
			String val = nrDaten.get(nrDatenIdx).get(0).getStringVal();
			return val == null || val.isEmpty();
		}).findFirst().orElse(-1);

		if (index == 0) {
			return null; // Keine Daten
		}
		if (index > 0) {
			spielerNrPos.zeilePlus(index - 1);
		}

		return spielerNrPos.spalte(ERG_TEAM_B_SPALTE);
	}

	protected boolean neueSpielrunde(TeamMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
			List<SchweizerTeamErgebnis> ergebnisse) throws GenerateException {
		return neueSpielrunde(meldungen, neueSpielrundeNr, ergebnisse, isForceOk());
	}

	protected boolean neueSpielrunde(TeamMeldungen meldungen, SpielRundeNr neueSpielrundeNr,
			List<SchweizerTeamErgebnis> ergebnisse, boolean force) throws GenerateException {
		checkNotNull(meldungen);

		processBoxinfo("processbox.neue.spielrunde", neueSpielrundeNr.getNr());
		processBoxinfo("processbox.anzahl.meldungen", meldungen.size());

		// wenn hier dann neu erstellen
		if (!NewSheet.from(this, getSheetName(neueSpielrundeNr), getSpielrundeSchluessel(neueSpielrundeNr.getNr()))
				.pos(DefaultSheetPos.SCHWEIZER_WORK).setForceCreate(force).setActiv().hideGrid()
				.tabColor(getKonfigurationSheet().getSpielrundeTabFarbe()).create().isDidCreate()) {
			ProcessBox.from().info(I18n.get("schweizer.spielrunde.abbruch"));
			return false;
		}

		// neue Spielrunde speichern, sheet vorhanden
		getKonfigurationSheet().setAktiveSpielRunde(neueSpielrundeNr);

		SchweizerSystem schweizerSystem = new SchweizerSystem();

		List<TeamPaarung> paarungen;

		if (neueSpielrundeNr.getNr() == 1) {
			paarungen = schweizerSystem.ersteRunde(meldungen.teams());
		} else {
			paarungen = schweizerSystem.weitereRunde(meldungen.teams(), ergebnisse, neueSpielrundeNr.getNr());
		}

		teamPaarungenEinfuegen(paarungen);
		datenErsteSpalte(paarungen); // BahnNr
		datenformatieren();
		fehlerSpalteFormatieren();
		header();
		trennlinienSetzen();
		durchgangTrennlinienSetzen(paarungen);
		druckBereichSetzen();
		SheetFreeze.from(getTurnierSheet()).anzZeilen(ERSTE_DATEN_ZEILE).doFreeze();

		return true;
	}

	/**
	 * Daten <br>
	 * kein hintergrund
	 * 
	 * @param paarungen
	 * @throws GenerateException
	 */

	private void teamPaarungenEinfuegen(List<TeamPaarung> paarungen) throws GenerateException {
		if (paarungen == null) {
			return;
		}

		int freispielPlus = getKonfigurationSheet().getFreispielPunktePlus();
		int freispielMinus = getKonfigurationSheet().getFreispielPunkteMinus();
		List<String> anwurf = AnwurfSpalte.wuerfle(paarungen, getKonfigurationSheet().isAnwurfAuslosen());
		RangeData rangeData = new RangeData();

		for (int i = 0; i < paarungen.size(); i++) {
			SheetRunner.testDoCancelTask();
			TeamPaarung teamPaarung = paarungen.get(i);
			RowData row = rangeData.addNewRow();
			row.add(new CellData(anwurf.get(i))); // Anwurf „A“/„B“, leer beim Freilos oder ohne Auslosung
			row.add(new CellData("")); // Team A folgt per Formel (teamFormelnSchreiben)
			row.add(new CellData("")); // Team B bzw. leer = Freilos
			if (!teamPaarung.hasB()) {
				// Freilos – ERG mit Freispiel-Werten vorbelegen
				row.add(new CellData(freispielPlus)); // ERG_TEAM_A
				row.add(new CellData(freispielMinus)); // ERG_TEAM_B
			}
		}

		Position startPos = Position.from(ANWURF_SPALTE, ERSTE_DATEN_ZEILE);
		RangeHelper.from(this, rangeData.getRangePosition(startPos)).setDataInRange(rangeData);
		teamFormelnSchreiben(paarungen);
		durchgangInfoSpaltenSchreiben(paarungen);
	}

	/**
	 * Schreibt jede Teamzelle als Formel mit der UUID des Teams: je nach Anzeige die aktuelle Nummer oder Team- bzw.
	 * zusammengesetzte Spielernamen aus der Meldeliste. Die UUID ist die Identität für Auswertung und Folgerunden
	 * ({@link SchweizerTeamNrAufloeser}); eine geänderte Teamnummer ändert daher nur die Anzeige.
	 */
	private void teamFormelnSchreiben(List<TeamPaarung> paarungen) throws GenerateException {
		if (paarungen.isEmpty()) {
			return;
		}
		boolean vereinsnameAnzeigen = getKonfigurationSheet().isMeldeListeVereinsnameAnzeigen();
		Formation formation = getKonfigurationSheet().getMeldeListeFormation();
		TeamAnzeige anzeige = getKonfigurationSheet().getSpielplanTeamAnzeige();
		boolean teamnameSpalteAktiv = getKonfigurationSheet().isMeldeListeTeamnameAnzeigen();
		MeldelisteUuidIndex uuidIndex = MeldelisteUuidIndex.lese(getWorkingSpreadsheet());

		String[][] formulas = new String[paarungen.size()][2];
		for (int i = 0; i < paarungen.size(); i++) {
			TeamPaarung paarung = paarungen.get(i);
			formulas[i][0] = TeamAnzeigeHelper.formel(uuidIndex.uuidSchluessel(paarung.getA().getNr()), anzeige,
					teamnameSpalteAktiv, formation, vereinsnameAnzeigen);
			formulas[i][1] = paarung.hasB()
					? TeamAnzeigeHelper.formel(uuidIndex.uuidSchluessel(paarung.getB().getNr()), anzeige,
							teamnameSpalteAktiv, formation, vereinsnameAnzeigen)
					: "";
		}

		RangePosition teamRange = RangePosition.from(TEAM_A_SPALTE, ERSTE_DATEN_ZEILE, TEAM_B_SPALTE,
				ERSTE_DATEN_ZEILE + paarungen.size() - 1);
		getSheetHelper().setFormulaArrayInRange(getXSpreadSheet(), teamRange, formulas);

		// Die Runden-Erzeugung läuft mit deaktivierter Automatikberechnung (Performance);
		// ohne expliziten Rechenlauf blieben die neuen Formelzellen bis zum nächsten
		// Nutzer-Trigger auf 0 stehen.
		getxCalculatable().calculateAll();

		// Frühzeitig erkennen, wenn eine der gerade geschriebenen Formeln (z.B. wegen einer
		// nicht auflösbaren PTM.ALG.*-Add-in-Funktion) einen Berechnungsfehler liefert –
		// sonst fällt das erst als schwer verständlicher Folgefehler an anderer Stelle auf.
		getSheetHelper().pruefeBereichAufFormelFehler(getXSpreadSheet(), teamRange);
	}

	/**
	 * fuer Test
	 * 
	 * @return
	 */
	public boolean isForceOk() {
		return forceOk;
	}

	/**
	 * fuer Test
	 * 
	 * @return
	 */
	public void setForceOk(boolean forceOk) {
		this.forceOk = forceOk;
	}

}
