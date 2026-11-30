/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Collection;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;

/**
 * Gemeinsame Prüfung aller Turniersysteme, bevor die nächste Runde bzw. Phase erstellt wird: Fehlen
 * Ergebnisse oder stehen Gleichstände, bricht der Lauf ab (harte Sperre). Die Meldung nennt die offenen
 * Paarungen.
 */
public final class RundenErgebnisPruefung {

	private static final Logger logger = LogManager.getLogger(RundenErgebnisPruefung.class);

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
	 * Prüft die Paarungen. Sind Ergebnisse offen, erscheint eine Fehlermeldung mit den offenen Paarungen.
	 *
	 * @return {@code true}, wenn alle Ergebnisse vorliegen; sonst {@code false} – der Aufrufer bricht ab
	 */
	public static boolean sindVollstaendig(WorkingSpreadsheet workingSpreadsheet,
			Collection<ErgebnisPaarung> paarungen) {
		checkNotNull(workingSpreadsheet);
		OffeneErgebnisse offene = OffeneErgebnisse.pruefe(paarungen);
		if (offene.sindVollstaendig()) {
			return true;
		}
		logger.info("{} Paarung(en) ohne gültiges Ergebnis vor dem Rundenstart", offene.eintraege().size());
		MessageBox.from(workingSpreadsheet, MessageBoxTypeEnum.ERROR_OK).caption(I18n.get("ergebnis.pruefung.caption"))
				.message(offene.meldungstext()).show();
		ProcessBox.from().info(I18n.get("ergebnis.pruefung.abbruch"));
		return false;
	}
}
