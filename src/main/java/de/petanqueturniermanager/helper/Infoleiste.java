/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper;

import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.beans.StringPair;
import com.sun.star.container.NoSuchElementException;
import com.sun.star.frame.XController;
import com.sun.star.frame.XInfobarProvider;
import com.sun.star.frame.XModel;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.sheet.XSpreadsheetDocument;

/**
 * Infoleiste über dem Tabellenblatt eines Dokuments für einen Zustand, der zum Dokument gehört, anhält und keine
 * sofortige Antwort verlangt. Sie verschwindet, sobald der Zustand behoben ist. Antworten auf eine Aktion der
 * Turnierleitung gehören dagegen in eine MessageBox, reiner Status in die Sidebar.
 * <p>
 * Jeder Anlass hat eine eigene ID, damit sich die Leisten nicht gegenseitig ersetzen. Hat die Turnierleitung eine Leiste
 * geschlossen, erscheint sie erst wieder, wenn sich ihr {@link Inhalt} ändert; gespeichert wird das nicht.
 * <p>
 * Ein {@link Knopf} führt ein Kommando aus ({@code comphelper::dispatchCommand} im aktiven Frame, siehe
 * {@code sfx2/source/dialog/infobar.cxx}); LibreOffice graut ihn aus, solange das Kommando gesperrt ist.
 * <p>
 * <b>Nur auf dem LibreOffice-Main-Thread</b> aufrufen.
 */
public final class Infoleiste {

    private static final Logger logger = LogManager.getLogger(Infoleiste.class);

    /**
     * Schaltfläche der Infoleiste.
     *
     * @param beschriftung fertig übersetzte Beschriftung
     * @param kommando     Kommando-URL, z.&nbsp;B. {@code ptm:ptmonline_verbindung_trennen}
     */
    public record Knopf(String beschriftung, String kommando) {
    }

    /**
     * Was die Infoleiste zeigt.
     *
     * @param titel   fett vorangestellter Titel
     * @param text    Meldung
     * @param typ     {@link com.sun.star.frame.InfobarType}
     * @param knoepfe Schaltflächen, ggf. leer
     */
    public record Inhalt(String titel, String text, int typ, List<Knopf> knoepfe) {

        public Inhalt {
            knoepfe = List.copyOf(knoepfe);
        }

        public Inhalt(String titel, String text, int typ) {
            this(titel, text, typ, List.of());
        }
    }

    private Infoleiste() {
    }

    /**
     * Gleicht die Infoleiste mit der ID an den Soll-Inhalt an.
     *
     * @param soll   was die Leiste zeigen soll; leer entfernt sie
     * @param bisher zuletzt gezeigter Inhalt, {@code null} wenn keine gezeigt wurde
     * @return nun gezeigter Inhalt, {@code null} wenn keine gezeigt wird
     */
    public static @Nullable Inhalt aktualisiere(XSpreadsheetDocument xDoc, String id, Optional<Inhalt> soll,
            @Nullable Inhalt bisher) {
        try {
            XInfobarProvider leisten = leistenVon(xDoc);
            if (leisten == null) {
                return bisher;
            }
            if (soll.isEmpty()) {
                if (leisten.hasInfobar(id)) {
                    leisten.removeInfobar(id);
                }
                return null;
            }
            Inhalt inhalt = soll.get();
            if (inhalt.equals(bisher)) {
                // Unverändert; von der Turnierleitung geschlossen bleibt sie zu.
                return bisher;
            }
            // Schaltflächen lassen sich nicht ändern, nur mit der ganzen Leiste ersetzen.
            if (leisten.hasInfobar(id)) {
                leisten.removeInfobar(id);
            }
            leisten.appendInfobar(id, inhalt.titel(), inhalt.text(), inhalt.typ(), alsPaare(inhalt.knoepfe()), true);
            return inhalt;
        } catch (DisposedException e) {
            logger.debug("Infoleiste {}: Dokument geschlossen", id, e);
            return null;
        } catch (IllegalArgumentException | NoSuchElementException e) {
            // Zwischen hasInfobar und dem Aufruf geschlossen – beim nächsten Anlass erneut.
            logger.debug("Infoleiste {} nicht aktualisierbar", id, e);
            return bisher;
        }
    }

    private static @Nullable XInfobarProvider leistenVon(XSpreadsheetDocument xDoc) {
        XModel model = Lo.qi(XModel.class, xDoc);
        XController controller = model == null ? null : model.getCurrentController();
        return controller == null ? null : Lo.qi(XInfobarProvider.class, controller);
    }

    private static StringPair[] alsPaare(List<Knopf> knoepfe) {
        return knoepfe.stream().map(knopf -> new StringPair(knopf.beschriftung(), knopf.kommando()))
                .toArray(StringPair[]::new);
    }
}
