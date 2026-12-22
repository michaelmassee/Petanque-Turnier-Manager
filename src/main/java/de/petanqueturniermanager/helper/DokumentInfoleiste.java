/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;

/**
 * Eine {@link Infoleiste} je Dokument, deren Soll-Zustand aus beliebigen Threads gesetzt werden darf; angezeigt wird
 * auf dem LibreOffice-Main-Thread.
 * <p>
 * Der Zustand liegt nur im Speicher, je Dokument (Schlüssel: OID), und wird beim Schließen verworfen
 * ({@link #aufraeumer()}).
 */
public final class DokumentInfoleiste {

	private final String id;
	/** Was die Infoleiste je Dokument zeigen soll; aus beliebigen Threads geschrieben. */
	private final Map<String, Inhalt> soll = new ConcurrentHashMap<>();
	/** Was die Infoleiste je Dokument zeigt; nur auf dem Main-Thread geschrieben. */
	private final Map<String, Inhalt> gezeigt = new ConcurrentHashMap<>();

	/** @param id eigene ID des Anlasses, siehe {@link Infoleiste} */
	public DokumentInfoleiste(String id) {
		this.id = id;
	}

	/** @return ob sich der Soll-Inhalt des Dokuments geändert hat */
	public boolean zeige(XComponentContext xContext, XSpreadsheetDocument xDoc, Inhalt inhalt) {
		String oid = UnoRuntime.generateOid(xDoc);
		if (inhalt.equals(soll.put(oid, inhalt))) {
			return false;
		}
		LoMainThread.post(xContext, new Abgleich(xDoc, oid)::ausfuehren);
		return true;
	}

	/** @return ob für das Dokument eine Infoleiste gesetzt war */
	public boolean entferne(XComponentContext xContext, XSpreadsheetDocument xDoc) {
		String oid = UnoRuntime.generateOid(xDoc);
		if (soll.remove(oid) == null) {
			return false;
		}
		LoMainThread.post(xContext, new Abgleich(xDoc, oid)::ausfuehren);
		return true;
	}

	/** Verwirft den Zustand eines geschlossenen Dokuments. */
	public IGlobalEventListener aufraeumer() {
		return new IGlobalEventListener() {
			@Override
			public void onUnload(Object source) {
				XSpreadsheetDocument xDoc = Lo.qi(XSpreadsheetDocument.class, source);
				if (xDoc != null) {
					String oid = UnoRuntime.generateOid(xDoc);
					soll.remove(oid);
					gezeigt.remove(oid);
				}
			}
		};
	}

	/** Gleicht die Infoleiste eines Dokuments an den Soll-Zustand an; nur auf dem Main-Thread. */
	private final class Abgleich {

		private final XSpreadsheetDocument xDoc;
		private final String oid;

		private Abgleich(XSpreadsheetDocument xDoc, String oid) {
			this.xDoc = xDoc;
			this.oid = oid;
		}

		private void ausfuehren() {
			Inhalt neu = Infoleiste.aktualisiere(xDoc, id, Optional.ofNullable(soll.get(oid)), gezeigt.get(oid));
			if (neu == null) {
				gezeigt.remove(oid);
			} else {
				gezeigt.put(oid, neu);
			}
		}
	}
}
