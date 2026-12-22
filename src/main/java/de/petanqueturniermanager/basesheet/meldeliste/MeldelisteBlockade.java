/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.frame.InfobarType;

import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.exception.DoppelterNameException;
import de.petanqueturniermanager.helper.DokumentInfoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Ein automatischer Lauf (z.&nbsp;B. die Übernahme der PTM-Online-Anmeldungen) konnte die Meldeliste wegen eines
 * doppelten Namens nicht aktualisieren. Statt einer Meldung aus dem Hintergrund zeigt das Dokument eine Infoleiste,
 * bis eine Prüfung der Meldeliste ohne doppelten Namen durchläuft. Ein vom Anwender gestartetes Update meldet den
 * Fehler weiterhin per Meldung.
 */
public final class MeldelisteBlockade {

	public static final String ID = "MeldelisteBlockiert";

	private static final Logger logger = LogManager.getLogger(MeldelisteBlockade.class);

	private static final DokumentInfoleiste LEISTE = new DokumentInfoleiste(ID);

	private MeldelisteBlockade() {
	}

	/** Ein automatischer Lauf ist am doppelten Namen gescheitert. */
	public static void gemeldet(WorkingSpreadsheet ws, DoppelterNameException fehler) {
		if (LEISTE.zeige(ws.getxContext(), ws.getWorkingSpreadsheetDocument(),
				inhalt(fehler.getName(), fehler.getZeile()))) {
			logger.info("Meldeliste blockiert: doppelter Name in Zeile {}", fehler.getZeile());
		}
	}

	/** Die Meldeliste wurde ohne doppelten Namen geprüft. */
	public static void aufgehoben(WorkingSpreadsheet ws) {
		if (LEISTE.entferne(ws.getxContext(), ws.getWorkingSpreadsheetDocument())) {
			logger.info("Meldeliste nicht mehr blockiert");
		}
	}

	/** Verwirft den Zustand eines geschlossenen Dokuments. */
	public static IGlobalEventListener aufraeumer() {
		return LEISTE.aufraeumer();
	}

	static Inhalt inhalt(String name, int zeile) {
		return new Inhalt(I18n.get("meldeliste.blockiert.titel"), I18n.get("meldeliste.blockiert.text", name, zeile),
				InfobarType.WARNING, List.of(new Knopf(I18n.get("meldeliste.blockiert.knopf.pruefen"),
						ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_TOOLBAR_MELDELISTE_AKTUALISIEREN)));
	}
}
