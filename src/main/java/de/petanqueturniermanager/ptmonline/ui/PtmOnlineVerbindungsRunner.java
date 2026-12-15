/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.ui;

import java.io.IOException;
import java.util.Optional;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.ptmonline.PtmOnlineFehlerText;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveBeobachter;
import de.petanqueturniermanager.ptmonline.PtmOnlineRegistrationMapping;
import de.petanqueturniermanager.ptmonline.PtmOnlineTrennung;
import de.petanqueturniermanager.ptmonline.PtmOnlineZugriffsfehler;

/**
 * Änderungen an einer bestehenden PTM-Online-Verbindung. Pausieren/Fortsetzen kommen ohne Server-Aufruf aus und
 * funktionieren daher auch offline; Trennen löst die Bindung online (offline auf Nachfrage nur lokal) und entfernt
 * danach Sync-Zustand und Info-Blatt. Läuft als
 * {@link SheetRunner}: eigener Blattschutz-Scope (das Trennen entfernt ein Blatt), kein paralleler Lauf, und die Sidebar aktualisiert ihren Verbindungsstatus über den Runner-Zustandswechsel.
 */
final class PtmOnlineVerbindungsRunner extends SheetRunner {

    enum Aktion {
        /** Sync anhalten: kein Meldungsabgleich, kein Rundenstart-Sync. Die Verbindung bleibt bestehen. */
        PAUSIEREN,
        FORTSETZEN,
        /** Verbindung online lösen und danach Sync-Zustand und Info-Blatt „PTMOnline Sync“ entfernen. */
        TRENNEN
    }

    private final Aktion aktion;
    private final Integer spieltagNr;

    PtmOnlineVerbindungsRunner(WorkingSpreadsheet ws, TurnierSystem turnierSystem, Integer spieltagNrOderNull,
            Aktion aktion) {
        super(ws, turnierSystem, "PTM-Online");
        this.aktion = aktion;
        this.spieltagNr = spieltagNrOderNull;
    }

    @Override
    protected IKonfigurationSheet getKonfigurationSheet() {
        return null;
    }

    @Override
    protected void doRun() throws GenerateException {
        PtmOnlineRegistrationMapping mapping = new PtmOnlineRegistrationMapping(getWorkingSpreadsheet(),
                getTurnierSystem(), spieltagNr);
        switch (aktion) {
            case TRENNEN -> {
                Optional<PtmOnlineZugriffsfehler> nurLokal = onlineTrennen(mapping);
                mapping.trennen();
                zeigeInfo(nurLokal.map(PtmOnlineZugriffsfehler::nurLokalGetrennt)
                        .orElseGet(() -> I18n.get("ptmonline.erfolg.verbindung_getrennt")));
            }
            case PAUSIEREN, FORTSETZEN -> schalteSync(mapping, aktion == Aktion.PAUSIEREN);
        }
    }

    /**
     * Hebt serverseitig die Dokument-Verwaltung auf. Hält online inzwischen ein anderes Dokument das Turnier (oder
     * niemand), wird trotzdem lokal aufgeräumt. Ist PTM-Online nicht erreichbar (offline), kann auf Nachfrage nur
     * lokal getrennt werden. Verweigert PTM-Online den Zugriff, wird ohne Nachfrage nur lokal getrennt.
     *
     * @return der Zugriffsfehler, wenn deshalb nur lokal getrennt wird
     */
    private Optional<PtmOnlineZugriffsfehler> onlineTrennen(PtmOnlineRegistrationMapping mapping)
            throws GenerateException {
        try {
            return PtmOnlineTrennung.online(getWorkingSpreadsheet(), spieltagNr,
                    new LibreOfficePtmOnlineSpeicher(getxContext()).laden(), mapping);
        } catch (IOException e) {
            getLogger().warn("PTM-Online: Verbindung trennen – Server nicht erreichbar", e);
            if (!nurLokalTrennen(e)) {
                throw verarbeitungAbgebrochen();
            }
            return Optional.empty();
        } catch (InterruptedException e) {
            // Interrupt-Flag bleibt verbraucht, damit die UNO-Aufräumaufrufe nicht auf einem unterbrochenen Thread laufen.
            getLogger().debug("PTM-Online: Trennen während des Serveraufrufs abgebrochen", e);
            throw verarbeitungAbgebrochen();
        }
    }

    private boolean nurLokalTrennen(IOException netzfehler) {
        return MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
                .caption(I18n.get("ptmonline.fehler.titel"))
                .message(I18n.get("ptmonline.trennen.offline.frage", PtmOnlineFehlerText.fuer(netzfehler)))
                .show() == MessageBoxResult.YES;
    }

    private void schalteSync(PtmOnlineRegistrationMapping mapping, boolean pausieren) throws GenerateException {
        if (mapping.getTournamentId().isEmpty()) {
            MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("ptmonline.fehler.titel"))
                    .message(I18n.get("ptmonline.fehler.turnier_nicht_verbunden"))
                    .show();
            return;
        }
        if (mapping.istPausiert() == pausieren) {
            zeigeInfo(I18n.get(pausieren ? "ptmonline.hinweis.sync_bereits_pausiert"
                    : "ptmonline.hinweis.sync_bereits_aktiv"));
            return;
        }
        mapping.setPausiert(pausieren);
        if (!pausieren) {
            PtmOnlineLiveBeobachter.nachPauseUebertragen(getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                    mapping.getTournamentId().orElseThrow());
        }
        zeigeInfo(I18n.get(pausieren ? "ptmonline.erfolg.sync_pausiert" : "ptmonline.erfolg.sync_fortgesetzt"));
    }

    private void zeigeInfo(String meldung) {
        MessageBox.from(getxContext(), MessageBoxTypeEnum.INFO_OK)
                .caption(I18n.get("ptmonline.menu.toplevel"))
                .message(meldung)
                .show();
    }
}
