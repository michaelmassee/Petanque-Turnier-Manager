/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.Optional;

import com.sun.star.frame.InfobarType;
import com.sun.star.frame.XStorable;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Infoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Ein schreibgeschützt geöffnetes Turnierdokument nimmt nicht am Abgleich mit PTM-Online teil. Meist ist die Datei dann
 * an anderer Stelle bearbeitbar geöffnet (zweites LibreOffice, anderer Rechner). Beide Exemplare tragen dieselbe
 * Dokumentbindung; sendeten beide, überschrieben sie sich online gegenseitig ({@code document_forked}), und was das
 * schreibgeschützte Exemplar übernimmt, ließe sich nicht speichern.
 * <p>
 * Durchgesetzt an zwei Stellen: Der {@link PtmOnlineLiveBeobachter} beobachtet ein solches Dokument nicht und zeigt
 * stattdessen eine Infoleiste. Jeder schreibende Aufruf braucht den Lease-Token der Bindung
 * ({@link PtmOnlineRegistrationMapping#getLeaseToken()}), den ein schreibgeschütztes Dokument nicht herausgibt.
 */
public final class PtmOnlineSchreibschutz {

    static final String INFOLEISTE_ID = "PtmOnlineSchreibschutz";

    private PtmOnlineSchreibschutz() {
    }

    /** Ob das Dokument schreibgeschützt geöffnet ist. */
    public static boolean istSchreibgeschuetzt(XSpreadsheetDocument xDoc) {
        XStorable storable = Lo.qi(XStorable.class, xDoc);
        return storable != null && storable.isReadonly();
    }

    /**
     * @throws GenerateException mit einer Erklärung für die Turnierleitung, wenn das Dokument schreibgeschützt ist
     */
    public static void pruefe(XSpreadsheetDocument xDoc) throws GenerateException {
        if (istSchreibgeschuetzt(xDoc)) {
            throw new GenerateException(I18n.get("ptmonline.fehler.dokument_schreibgeschuetzt"));
        }
    }

    /** Was die Infoleiste zeigt; leer, wenn der Abgleich nicht wegen des Schreibschutzes ruht. */
    static Optional<Inhalt> infoleiste(boolean abgleichRuht) {
        if (!abgleichRuht) {
            return Optional.empty();
        }
        return Optional.of(new Inhalt(I18n.get("ptmonline.menu.toplevel"),
                I18n.get("ptmonline.infoleiste.schreibgeschuetzt"), InfobarType.WARNING));
    }

    /**
     * Zeigt oder entfernt die Infoleiste eines Dokuments.
     *
     * @param abgleichRuht ob der Abgleich wegen des Schreibschutzes ruht
     */
    record Hinweis(XSpreadsheetDocument xDoc, boolean abgleichRuht) {

        /** Nur auf dem Main-Thread. */
        void aktualisiere() {
            Infoleiste.aktualisiere(xDoc, INFOLEISTE_ID, infoleiste(abgleichRuht), null);
        }
    }
}
