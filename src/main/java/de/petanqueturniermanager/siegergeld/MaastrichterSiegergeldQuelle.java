/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.siegergeld;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.CellContentType;
import com.sun.star.table.XCell;

import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteUuidIndex;
import de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerNamenLeser;
import de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerNamenLeser.TeilnehmerNamen;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.position.Position;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.basesheet.spielrunde.AnwurfSpalte;
import de.petanqueturniermanager.ko.KoTurnierbaumLayout;
import de.petanqueturniermanager.ko.KoWeitergabeFormel;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterKonfigurationSheet;
import de.petanqueturniermanager.maastrichter.meldeliste.MaastrichterMeldeListeSheetUpdate;
import de.petanqueturniermanager.maastrichter.rangliste.MaastrichterGruppenSpalteHelper;
import de.petanqueturniermanager.maastrichter.rangliste.MaastrichterVorrundenRanglisteSheetUpdate;
import de.petanqueturniermanager.model.Team;
import de.petanqueturniermanager.model.TeamMeldungen;

final class MaastrichterSiegergeldQuelle implements SiegergeldQuelle {

	private static final int MELDELISTE_ERSTE_DATEN_ZEILE = 3;

	private final WorkingSpreadsheet workingSpreadsheet;
	private final MaastrichterKonfigurationSheet konfigurationSheet;
	private final MaastrichterMeldeListeSheetUpdate meldeliste;
	private final SheetHelper sheetHelper;

	MaastrichterSiegergeldQuelle(WorkingSpreadsheet workingSpreadsheet) {
		this.workingSpreadsheet = workingSpreadsheet;
		this.konfigurationSheet = new MaastrichterKonfigurationSheet(workingSpreadsheet);
		this.meldeliste = new MaastrichterMeldeListeSheetUpdate(workingSpreadsheet);
		this.sheetHelper = new SheetHelper(workingSpreadsheet);
	}

	@Override
	public List<SiegergeldEintrag> leseTop(int maxPlatz) throws GenerateException {
		TeamMeldungen aktiveMeldungen = meldeliste.getAktiveMeldungen();
		if (aktiveMeldungen.size() == 0) {
			return List.of();
		}

		NamenIndex namenIndex = leseNamenIndex();
		Map<String, List<Integer>> gruppen = teamsNachFinalgruppe(aktiveMeldungen);
		List<SiegergeldEintrag> result = new ArrayList<>();
		for (Map.Entry<String, List<Integer>> gruppe : gruppen.entrySet()) {
			XSpreadsheet finalSheet = findeFinalSheet(gruppe.getKey());
			if (finalSheet == null || gruppe.getValue().size() < 2) {
				continue;
			}
			boolean mitBahn = konfigurationSheet.getSpielbaumSpielbahn() != SpielrundeSpielbahn.X;
			KoTurnierbaumLayout layout = KoTurnierbaumLayout.from(gruppe.getValue().size(), mitBahn,
					konfigurationSheet.isSpielbaumBahnNurRunde1(), true,
					konfigurationSheet.isSpielbaumSpielUmPlatz3(), hatAnwurfSpalten(finalSheet, mitBahn));
			leseGruppe(finalSheet, layout, gruppe.getKey(), namenIndex, result, maxPlatz);
		}
		result.sort(Comparator.comparing(SiegergeldEintrag::gruppe).thenComparingInt(SiegergeldEintrag::platz));
		return result;
	}

	@Override
	public int teilnehmerAnzahl() throws GenerateException {
		return meldeliste.getAktiveMeldungen().size();
	}

	@Override
	public List<SiegergeldEintrag> allgemeineEintraege() throws GenerateException {
		Map<String, List<Integer>> gruppen = teamsNachFinalgruppe(meldeliste.getAktiveMeldungen());
		return SiegergeldAllgemeineEintraege.gruppen(gruppen.keySet(), gruppen.size() > 1 ? 4 : 3);
	}

	private boolean hatAnwurfSpalten(XSpreadsheet finalSheet, boolean mitBahn) {
		return AnwurfSpalte.SYMBOL.equals(
				sheetHelper.getTextFromCell(finalSheet, KoTurnierbaumLayout.anwurfKopfZelle(mitBahn, true)));
	}

	private void leseGruppe(XSpreadsheet finalSheet, KoTurnierbaumLayout layout, String gruppe,
			NamenIndex namenIndex, List<SiegergeldEintrag> result, int maxPlatz) {
		TeamRef platz1 = leseSieger(finalSheet, layout.siegerSpalte(), layout.siegerNameSpalte(),
				layout.siegerZeile(), namenIndex);
		if (platz1.istLeer()) {
			return;
		}
		result.add(platz1.toEintrag(gruppe, 1));
		if (maxPlatz < 2) {
			return;
		}

		TeamRef platz2 = leseFinalVerlierer(finalSheet, layout, namenIndex);
		if (!platz2.istLeer()) {
			result.add(platz2.toEintrag(gruppe, 2));
		}

		if (maxPlatz >= 3 && layout.hatSpielUmPlatz3()) {
			TeamRef platz3 = leseSieger(finalSheet, layout.siegerSpalte(), layout.siegerNameSpalte(),
					layout.platz3SiegerZeile(), namenIndex);
			if (!platz3.istLeer()) {
				result.add(platz3.toEintrag(gruppe, 3));
			}
		}
	}

	private TeamRef leseFinalVerlierer(XSpreadsheet finalSheet, KoTurnierbaumLayout layout,
			NamenIndex namenIndex) {
		int runde = layout.numRunden();
		int scoreA = leseInt(finalSheet, layout.scoreSpalte(runde), layout.finaleTeamAZeile());
		int scoreB = leseInt(finalSheet, layout.scoreSpalte(runde), layout.finaleTeamBZeile());
		if (scoreA < 0 || scoreB < 0 || scoreA == scoreB) {
			return TeamRef.leer();
		}
		int verliererZeile = scoreA < scoreB ? layout.finaleTeamAZeile() : layout.finaleTeamBZeile();
		return leseTeam(finalSheet, layout.teamSpalte(runde), verliererZeile, namenIndex);
	}

	private TeamRef leseSieger(XSpreadsheet sheet, int siegerSpalte, int siegerNameSpalte, int zeile,
			NamenIndex namenIndex) {
		if (konfigurationSheet.getSpielbaumTeamAnzeige() == TeamAnzeige.NR) {
			int nr = leseInt(sheet, siegerSpalte, zeile);
			String name = sheetHelper.getTextFromCell(sheet, Position.from(siegerNameSpalte, zeile));
			return TeamRef.fromNr(nr, name, namenIndex);
		}
		return leseTeamImNamensModus(sheet, Position.from(siegerSpalte, zeile), namenIndex);
	}

	private TeamRef leseTeam(XSpreadsheet sheet, int spalte, int zeile, NamenIndex namenIndex) {
		if (konfigurationSheet.getSpielbaumTeamAnzeige() == TeamAnzeige.NR) {
			return TeamRef.fromNr(leseInt(sheet, spalte, zeile), "", namenIndex);
		}
		return leseTeamImNamensModus(sheet, Position.from(spalte, zeile), namenIndex);
	}

	/**
	 * Die Zelle zeigt den Namen. Eindeutig ist das Team über die UUID, der die Weitergabe-Formel bis zur Setzliste
	 * folgt; der Name zählt nur für von Hand eingetragene Zellen.
	 */
	private TeamRef leseTeamImNamensModus(XSpreadsheet sheet, Position position, NamenIndex namenIndex) {
		String name = sheetHelper.getTextFromCell(sheet, position);
		Optional<String> uuid = KoWeitergabeFormel.uuid(zellen(sheet), position);
		int nr = uuid.isPresent() ? namenIndex.uuidIndex().nr(uuid.get()).orElse(0) : 0;
		return nr > 0 ? TeamRef.fromNr(nr, name, namenIndex) : TeamRef.fromName(name, namenIndex);
	}

	private KoWeitergabeFormel.Zellen zellen(XSpreadsheet sheet) {
		return new KoWeitergabeFormel.Zellen() {
			@Override
			public String formel(Position position) {
				return sheetHelper.getFormulaFromCell(sheet, position);
			}

			@Override
			public Optional<Integer> punkte(Position position) {
				XCell zelle = sheetHelper.getCell(sheet, position);
				return zelle != null && zelle.getType() == CellContentType.VALUE
						? Optional.of((int) zelle.getValue())
						: Optional.empty();
			}
		};
	}

	private int leseInt(XSpreadsheet sheet, int spalte, int zeile) {
		return sheetHelper.getIntFromCell(sheet, Position.from(spalte, zeile));
	}

	private XSpreadsheet findeFinalSheet(String gruppe) throws GenerateException {
		return SheetMetadataHelper.findeSheetUndHeile(workingSpreadsheet.getWorkingSpreadsheetDocument(),
				SheetMetadataHelper.schluesselMaastrichterFinalrunde(gruppe), SheetNamen.koFinaleGruppe(gruppe));
	}

	private Map<String, List<Integer>> teamsNachFinalgruppe(TeamMeldungen aktiveMeldungen) throws GenerateException {
		Map<Integer, String> teamNrZuGruppe = MaastrichterGruppenSpalteHelper
				.lesePreservedGruppen(new MaastrichterVorrundenRanglisteSheetUpdate(workingSpreadsheet));
		Map<String, List<Integer>> gruppen = new LinkedHashMap<>();
		for (Team team : aktiveMeldungen.getTeamList()) {
			String gruppe = normalisiereGruppe(teamNrZuGruppe.get(team.getNr()));
			if (!gruppe.isEmpty()) {
				gruppen.computeIfAbsent(gruppe, ignored -> new ArrayList<>()).add(team.getNr());
			}
		}
		if (gruppen.isEmpty() && findeFinalSheet("A") != null) {
			List<Integer> alleTeamNrn = new ArrayList<>();
			for (Team team : aktiveMeldungen.getTeamList()) {
				alleTeamNrn.add(team.getNr());
			}
			gruppen.put("A", alleTeamNrn);
		}
		return gruppen;
	}

	private NamenIndex leseNamenIndex() throws GenerateException {
		boolean teamnameAktiv = konfigurationSheet.isMeldeListeTeamnameAnzeigen();
		TeilnehmerNamen namen = TeilnehmerNamenLeser.from(meldeliste, MELDELISTE_ERSTE_DATEN_ZEILE,
				konfigurationSheet.getMeldeListeFormation(), teamnameAktiv,
				konfigurationSheet.isMeldeListeVereinsnameAnzeigen()).lesen();
		Map<Integer, String> nrZuName = teamnameAktiv ? namen.teamnamen() : namen.spielerNamen();
		Map<String, Integer> nameZuNr = new HashMap<>();
		for (Map.Entry<Integer, String> entry : nrZuName.entrySet()) {
			String key = normalisiereName(entry.getValue());
			if (!key.isEmpty()) {
				nameZuNr.putIfAbsent(key, entry.getKey());
			}
		}
		return new NamenIndex(nrZuName, nameZuNr, MeldelisteUuidIndex.lese(workingSpreadsheet));
	}

	private static String normalisiereGruppe(String gruppe) {
		return gruppe == null ? "" : gruppe.trim().toUpperCase(Locale.ROOT);
	}

	private static String normalisiereName(String name) {
		return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
	}

	private record NamenIndex(Map<Integer, String> nrZuName, Map<String, Integer> nameZuNr,
			MeldelisteUuidIndex uuidIndex) {
	}

	private record TeamRef(int nr, String name) {

		static TeamRef leer() {
			return new TeamRef(-1, "");
		}

		static TeamRef fromNr(int nr, String name, NamenIndex namenIndex) {
			if (nr <= 0) {
				return leer();
			}
			String resolvedName = name == null || name.isBlank() ? namenIndex.nrZuName().getOrDefault(nr, "") : name;
			return new TeamRef(nr, resolvedName);
		}

		static TeamRef fromName(String name, NamenIndex namenIndex) {
			if (name == null || name.isBlank()) {
				return leer();
			}
			String trimmed = name.trim();
			return new TeamRef(namenIndex.nameZuNr().getOrDefault(normalisiereName(trimmed), -1), trimmed);
		}

		boolean istLeer() {
			return nr <= 0 && (name == null || name.isBlank());
		}

		SiegergeldEintrag toEintrag(String gruppe, int platz) {
			return new SiegergeldEintrag(gruppe, platz, nr, name);
		}
	}
}
