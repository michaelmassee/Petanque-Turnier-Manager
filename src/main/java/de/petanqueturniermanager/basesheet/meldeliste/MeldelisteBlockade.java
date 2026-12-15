/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.frame.InfobarType;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.UnoRuntime;

import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.exception.DoppelterNameException;
import de.petanqueturniermanager.helper.Infoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Ein automatischer Lauf (z.&nbsp;B. die Übernahme der PTM-Online-Anmeldungen) konnte die Meldeliste wegen eines
 * doppelten Namens nicht aktualisieren. Statt einer Meldung aus dem Hintergrund zeigt das Dokument eine Infoleiste,
 * bis eine Prüfung der Meldeliste ohne doppelten Namen durchläuft. Ein vom Anwender gestartetes Update meldet den
 * Fehler weiterhin per Meldung.
 * <p>
 * Der Zustand liegt nur im Speicher, je Dokument (Schlüssel: OID), und wird beim Schließen verworfen.
 */
public final class MeldelisteBlockade {

	public static final String ID = "MeldelisteBlockiert";

	private static final Logger logger = LogManager.getLogger(MeldelisteBlockade.class);

	/** Was die Infoleiste je Dokument zeigen soll; aus beliebigen Threads geschrieben. */
	private static final Map<String, Inhalt> SOLL = new ConcurrentHashMap<>();
	/** Was die Infoleiste je Dokument zeigt; nur auf dem Main-Thread geschrieben. */
	private static final Map<String, Inhalt> GEZEIGT = new ConcurrentHashMap<>();

	private MeldelisteBlockade() {
	}

	/** Ein automatischer Lauf ist am doppelten Namen gescheitert. */
	public static void gemeldet(WorkingSpreadsheet ws, DoppelterNameException fehler) {
		XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
		String oid = UnoRuntime.generateOid(xDoc);
		Inhalt inhalt = inhalt(fehler.getName(), fehler.getZeile());
		if (!inhalt.equals(SOLL.put(oid, inhalt))) {
			logger.info("Meldeliste blockiert: doppelter Name in Zeile {}", fehler.getZeile());
			LoMainThread.post(ws.getxContext(), new Abgleich(xDoc, oid)::ausfuehren);
		}
	}

	/** Die Meldeliste wurde ohne doppelten Namen geprüft. */
	public static void aufgehoben(WorkingSpreadsheet ws) {
		XSpreadsheetDocument xDoc = ws.getWorkingSpreadsheetDocument();
		String oid = UnoRuntime.generateOid(xDoc);
		if (SOLL.remove(oid) != null) {
			logger.info("Meldeliste nicht mehr blockiert");
			LoMainThread.post(ws.getxContext(), new Abgleich(xDoc, oid)::ausfuehren);
		}
	}

	/** Verwirft den Zustand eines geschlossenen Dokuments. */
	public static IGlobalEventListener aufraeumer() {
		return new IGlobalEventListener() {
			@Override
			public void onUnload(Object source) {
				XSpreadsheetDocument xDoc = Lo.qi(XSpreadsheetDocument.class, source);
				if (xDoc != null) {
					String oid = UnoRuntime.generateOid(xDoc);
					SOLL.remove(oid);
					GEZEIGT.remove(oid);
				}
			}
		};
	}

	static Inhalt inhalt(String name, int zeile) {
		return new Inhalt(I18n.get("meldeliste.blockiert.titel"), I18n.get("meldeliste.blockiert.text", name, zeile),
				InfobarType.WARNING, List.of(new Knopf(I18n.get("meldeliste.blockiert.knopf.pruefen"),
						ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_TOOLBAR_MELDELISTE_AKTUALISIEREN)));
	}

	/** Gleicht die Infoleiste eines Dokuments an den Soll-Zustand an; nur auf dem Main-Thread. */
	private record Abgleich(XSpreadsheetDocument xDoc, String oid) {
		void ausfuehren() {
			Inhalt gezeigt = Infoleiste.aktualisiere(xDoc, ID, Optional.ofNullable(SOLL.get(oid)), GEZEIGT.get(oid));
			if (gezeigt == null) {
				GEZEIGT.remove(oid);
			} else {
				GEZEIGT.put(oid, gezeigt);
			}
		}
	}
}
