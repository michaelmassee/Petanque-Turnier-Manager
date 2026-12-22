/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.frame.InfobarType;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.helper.DokumentInfoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Infoleiste eines verbundenen Dokuments, solange Meldungen wegen unvollständiger Namen nicht an PTM-Online gehen
 * ({@link NamensPruefung}). Sie verschwindet, sobald alle Namen vollständig sind, der Sync pausiert oder das Dokument
 * getrennt wird.
 */
public final class PtmOnlineNamensHinweis {

    public static final String ID = "PtmOnlineNamen";

    private static final Logger logger = LogManager.getLogger(PtmOnlineNamensHinweis.class);
    private static final int HOECHSTENS_IN_LEISTE = 3;
    private static final DokumentInfoleiste LEISTE = new DokumentInfoleiste(ID);

    private PtmOnlineNamensHinweis() {
    }

    /** Zeigt die Befunde an; ohne Befund verschwindet die Leiste. Aus beliebigen Threads. */
    static void aktualisiere(XComponentContext xContext, XSpreadsheetDocument xDoc,
            List<NamensPruefung.Befund> befunde) {
        if (befunde.isEmpty()) {
            entferne(xContext, xDoc);
        } else if (LEISTE.zeige(xContext, xDoc, inhalt(befunde))) {
            logger.info("PTM-Online: {} Spieler mit unvollständigem Namen, Meldungen werden nicht übertragen",
                    befunde.size());
        }
    }

    static void entferne(XComponentContext xContext, XSpreadsheetDocument xDoc) {
        if (LEISTE.entferne(xContext, xDoc)) {
            logger.info("PTM-Online: Hinweis auf unvollständige Namen entfernt");
        }
    }

    /** Verwirft den Zustand eines geschlossenen Dokuments. */
    public static IGlobalEventListener aufraeumer() {
        return LEISTE.aufraeumer();
    }

    static Inhalt inhalt(List<NamensPruefung.Befund> befunde) {
        return new Inhalt(I18n.get("ptmonline.menu.toplevel"), I18n.get("ptmonline.namen.infoleiste",
                NamensPruefung.liste(befunde, HOECHSTENS_IN_LEISTE, "; ")), InfobarType.WARNING);
    }
}
