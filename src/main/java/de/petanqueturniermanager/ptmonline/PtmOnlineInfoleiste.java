/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.beans.StringPair;
import com.sun.star.container.NoSuchElementException;
import com.sun.star.frame.InfobarType;
import com.sun.star.frame.XController;
import com.sun.star.frame.XInfobarProvider;
import com.sun.star.frame.XModel;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Stoerung;

/**
 * Infoleiste über dem Tabellenblatt eines Dokuments, solange PTM-Online länger gestört oder der Versand endgültig
 * angehalten ist ({@link Ansicht#infoleiste()}). Verschwindet, sobald das Problem behoben ist. Hat die Turnierleitung
 * sie geschlossen, erscheint sie erst bei einem anderen Problem wieder.
 * <p>
 * <b>Nur auf dem LibreOffice-Main-Thread</b> aufrufen.
 */
final class PtmOnlineInfoleiste {

    private static final Logger logger = LogManager.getLogger(PtmOnlineInfoleiste.class);
    static final String ID = "PtmOnlineStatus";

    /** Inhalt der Infoleiste. */
    record Inhalt(String text, int typ) {
    }

    private PtmOnlineInfoleiste() {
    }

    /** Was die Infoleiste zeigen soll; leer, wenn sie nicht (mehr) nötig ist. */
    static Optional<Inhalt> inhalt(Ansicht ansicht) {
        if (!ansicht.infoleiste()) {
            return Optional.empty();
        }
        if (ansicht.halt().isPresent()) {
            return Optional.of(new Inhalt(ansicht.halt().get(), InfobarType.DANGER));
        }
        return ansicht.stoerung().map(Stoerung::grund).map(grund -> new Inhalt(grund, InfobarType.WARNING));
    }

    /**
     * Gleicht die Infoleiste des Dokuments an die Ansicht an.
     *
     * @param bisher zuletzt gezeigter Text, {@code null} wenn keine gezeigt wurde
     * @return nun gezeigter Text, {@code null} wenn keine gezeigt wird
     */
    static @Nullable String aktualisiere(XSpreadsheetDocument xDoc, Ansicht ansicht, @Nullable String bisher) {
        try {
            XModel model = Lo.qi(XModel.class, xDoc);
            XController controller = model == null ? null : model.getCurrentController();
            XInfobarProvider leisten = controller == null ? null : Lo.qi(XInfobarProvider.class, controller);
            if (leisten == null) {
                return bisher;
            }
            Optional<Inhalt> soll = inhalt(ansicht);
            if (soll.isEmpty()) {
                if (leisten.hasInfobar(ID)) {
                    leisten.removeInfobar(ID);
                }
                return null;
            }
            Inhalt inhalt = soll.get();
            if (inhalt.text().equals(bisher)) {
                // Unverändert; von der Turnierleitung geschlossen bleibt sie zu.
                return bisher;
            }
            String titel = I18n.get("ptmonline.menu.toplevel");
            if (leisten.hasInfobar(ID)) {
                leisten.updateInfobar(ID, titel, inhalt.text(), inhalt.typ());
            } else {
                leisten.appendInfobar(ID, titel, inhalt.text(), inhalt.typ(), new StringPair[0], true);
            }
            return inhalt.text();
        } catch (DisposedException e) {
            logger.debug("PTM-Online: Dokument geschlossen, Infoleiste entfällt", e);
            return null;
        } catch (IllegalArgumentException | NoSuchElementException e) {
            // Zwischen hasInfobar und dem Aufruf geschlossen – beim nächsten Ereignis erneut.
            logger.debug("PTM-Online: Infoleiste nicht aktualisierbar", e);
            return bisher;
        }
    }
}
