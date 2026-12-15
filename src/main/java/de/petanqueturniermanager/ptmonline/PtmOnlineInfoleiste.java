/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.sun.star.frame.InfobarType;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.helper.Infoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.status.Abhilfe;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Stoerung;

/**
 * Infoleiste eines Dokuments, solange PTM-Online länger gestört oder der Versand endgültig angehalten ist
 * ({@link Ansicht#infoleiste()}). Ein Halt bietet seine {@link Abhilfe Abhilfen} als Schaltflächen an, eine
 * vorübergehende Störung nicht – sie löst sich meist von selbst.
 * <p>
 * <b>Nur auf dem LibreOffice-Main-Thread</b> aufrufen.
 */
final class PtmOnlineInfoleiste {

    static final String ID = "PtmOnlineStatus";

    private PtmOnlineInfoleiste() {
    }

    /** Was die Infoleiste zeigen soll; leer, wenn sie nicht (mehr) nötig ist. */
    static Optional<Inhalt> inhalt(Ansicht ansicht) {
        if (!ansicht.infoleiste()) {
            return Optional.empty();
        }
        String titel = I18n.get("ptmonline.menu.toplevel");
        Optional<Inhalt> halt = ansicht.halt().map(h -> haltInhalt(titel, h));
        return halt.or(() -> ansicht.stoerung().map(Stoerung::grund)
                .map(grund -> new Inhalt(titel, grund, InfobarType.WARNING)));
    }

    /**
     * Gleicht die Infoleiste des Dokuments an die Ansicht an.
     *
     * @param bisher zuletzt gezeigter Inhalt, {@code null} wenn keiner gezeigt wurde
     * @return nun gezeigter Inhalt, {@code null} wenn keiner gezeigt wird
     */
    static @Nullable Inhalt aktualisiere(XSpreadsheetDocument xDoc, Ansicht ansicht, @Nullable Inhalt bisher) {
        return Infoleiste.aktualisiere(xDoc, ID, inhalt(ansicht), bisher);
    }

    private static Inhalt haltInhalt(String titel, Halt halt) {
        return new Inhalt(titel, halt.grund(), InfobarType.DANGER,
                halt.abhilfen().stream().map(PtmOnlineInfoleiste::knopf).toList());
    }

    private static Knopf knopf(Abhilfe abhilfe) {
        return switch (abhilfe) {
            case VERBINDUNG_TRENNEN -> new Knopf(I18n.get("ptmonline.infoleiste.knopf.trennen"),
                    ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_PTMONLINE_VERBINDUNG_TRENNEN);
            case ZUGANGSDATEN -> new Knopf(I18n.get("ptmonline.infoleiste.knopf.zugangsdaten"),
                    ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_PTMONLINE_ZUGANGSDATEN);
        };
    }
}
