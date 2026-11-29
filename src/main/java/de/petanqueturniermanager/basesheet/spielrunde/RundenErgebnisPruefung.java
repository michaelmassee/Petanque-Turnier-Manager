/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Collection;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.common.annotations.VisibleForTesting;
import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;

/**
 * Gemeinsame Prüfung aller Turniersysteme, bevor die nächste Runde bzw. Phase erstellt wird: Fehlen
 * Ergebnisse oder stehen Gleichstände, fragt der Anwender, ob trotzdem fortgefahren werden soll. „Nein“ ist
 * vorausgewählt.
 */
public final class RundenErgebnisPruefung {

	private static final Logger logger = LogManager.getLogger(RundenErgebnisPruefung.class);

	private static volatile boolean abbrechenFuerTest = false;

	private RundenErgebnisPruefung() {
	}

	/**
	 * Liest die Paarungen eines Blatts blockweise ein.
	 *
	 * @param sheet Blatt; {@code null} (Blatt fehlt) liefert keine Paarungen
	 */
	public static List<ErgebnisPaarung> leseBlatt(WorkingSpreadsheet workingSpreadsheet, XSpreadsheet sheet,
			ErgebnisBlattLayout layout) {
		checkNotNull(workingSpreadsheet);
		checkNotNull(layout);
		if (sheet == null) {
			return List.of();
		}
		int letzteZeile = SheetHelper.letzteBelegteZeile(sheet);
		if (letzteZeile < layout.ersteDatenZeile()) {
			return List.of();
		}
		RangeData daten = RangeHelper
				.from(sheet, workingSpreadsheet.getWorkingSpreadsheetDocument(), layout.leseBereich(letzteZeile))
				.getDataFromRange();
		return layout.paarungen(Lo.qi(XNamed.class, sheet).getName(), daten);
	}

	/**
	 * Prüft die Paarungen und fragt bei offenen Ergebnissen nach.
	 *
	 * @return {@code true}, wenn alle Ergebnisse vorliegen oder der Anwender trotzdem fortfahren will
	 */
	public static boolean darfFortfahren(WorkingSpreadsheet workingSpreadsheet, Collection<ErgebnisPaarung> paarungen) {
		checkNotNull(workingSpreadsheet);
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(paarungen);
		if (offene.sindVollstaendig()) {
			return true;
		}
		logger.info("{} Paarung(en) ohne gültiges Ergebnis vor dem Rundenstart", offene.eintraege().size());
		boolean fortfahren = !abbrechenFuerTest && MessageBox
				.from(workingSpreadsheet, MessageBoxTypeEnum.WARN_YES_NO_VORAUSWAHL_NEIN)
				.caption(I18n.get("ergebnis.pruefung.caption")).message(offene.meldungstext())
				.show() == MessageBoxResult.YES;
		if (!fortfahren) {
			ProcessBox.from().info(I18n.get("ergebnis.pruefung.abbruch"));
		}
		return fortfahren;
	}

	/**
	 * Im Test übersprungene Dialoge antworten mit „Ja“. Damit der Abbruchpfad prüfbar bleibt, beantwortet
	 * diese Schalterstellung die Rückfrage stattdessen mit „Nein“.
	 */
	@VisibleForTesting
	public static void setAbbrechenFuerTest(boolean abbrechen) {
		abbrechenFuerTest = abbrechen;
	}
}
