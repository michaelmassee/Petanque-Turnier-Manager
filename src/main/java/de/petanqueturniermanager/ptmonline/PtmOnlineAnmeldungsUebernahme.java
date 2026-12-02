/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;

/**
 * Übernimmt online geänderte Anmeldungen ohne manuellen Abgleich ins Dokument (E-40): stiller Hintergrundlauf des
 * {@link PtmOnlineLiveBeobachter}, ausgelöst durch das Sofort-Signal von PTM-Online und beim Öffnen des Dokuments.
 * <p>
 * Nur vor dem Turnierstart: Danach führt das Dokument die Meldeliste allein, und PTM-Online nimmt keine Änderungen mehr
 * an. Bei pausiertem Sync läuft nichts. Der Abgleich selbst ist derselbe wie der manuelle, nur ohne Dialoge
 * ({@link PtmOnlineAbgleichSheetRunner#automatisch}).
 */
public final class PtmOnlineAnmeldungsUebernahme extends SheetRunner implements PtmOnlineLiveAusloeser {

    /** Online-Status ab dem Turnierstart; dann übernimmt der Hintergrund nichts mehr. */
    private static final Set<String> ONLINE_STATUS_GESTARTET = Set.of("running", "finished");

    private volatile boolean abrufGescheitert;

    public PtmOnlineAnmeldungsUebernahme(WorkingSpreadsheet ws, TurnierSystem turnierSystem) {
        super(ws, turnierSystem, "PTM-Online");
    }

    @Override
    protected IKonfigurationSheet getKonfigurationSheet() {
        return null;
    }

    @Override
    protected void doRun() throws GenerateException {
        Optional<PtmOnlineVerbindung> verbindung = PtmOnlineVerbindung.ermitteln(getWorkingSpreadsheet(),
                getTurnierSystem());
        if (verbindung.isEmpty()) {
            return;
        }
        PtmOnlineRegistrationMapping mapping = verbindung.get().mapping();
        if (mapping.istPausiert() || istGestartet(mapping.getOnlineStatus(), mapping.getRunningAusstehendSeit())) {
            getLogger().debug("PTM-Online: Turnier gestartet oder Sync pausiert, keine automatische Übernahme");
            return;
        }
        PtmOnlineAbgleichSheetRunner abgleich = PtmOnlineAbgleichSheetRunner.automatisch(getWorkingSpreadsheet(),
                verbindung.get(), getTurnierSystem());
        abgleich.fuehreInLaufendemRunnerAus();
        abrufGescheitert = abgleich.isAbrufGescheitert();
    }

    /**
     * Das Turnier gilt als gestartet, sobald das Dokument die erste Runde erzeugt hat (der Start steht dann noch aus)
     * oder PTM-Online es als laufend oder abgeschlossen kennt. Ein online zurückgesetzter Start (E-23) gibt die
     * Übernahme wieder frei.
     */
    static boolean istGestartet(Optional<String> onlineStatus, Optional<Instant> startAusstehendSeit) {
        return startAusstehendSeit.isPresent() || onlineStatus.filter(ONLINE_STATUS_GESTARTET::contains).isPresent();
    }

    /** Ob PTM-Online beim letzten Lauf nicht erreichbar war; der Hintergrund versucht es dann später erneut. */
    boolean isAbrufGescheitert() {
        return abrufGescheitert;
    }
}
