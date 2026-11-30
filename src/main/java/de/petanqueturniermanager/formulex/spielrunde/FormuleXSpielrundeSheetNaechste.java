/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.formulex.spielrunde;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.basesheet.spielrunde.ErgebnisPaarung;
import de.petanqueturniermanager.basesheet.spielrunde.RundenErgebnisPruefung;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.rangliste.FormuleXRanglisteSheetUpdate;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.rangliste.IRanglistenAktualisierer;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.model.TeamMeldungen;
import de.petanqueturniermanager.ptmonline.PtmOnlineSpielrundeSync;
import de.petanqueturniermanager.ptmonline.PtmOnlineTurnierstart;
import de.petanqueturniermanager.ptmonline.Rundenstart;
import de.petanqueturniermanager.supermelee.SpielRundeNr;

/**
 * Erstellt die nächste Spielrunde nach dem Formule X System.
 * <p>
 * Runde 1 wird frei ausgelost, ab Runde 2 wird nach akkumulierter Wertung gepaart (1vs2, 3vs4 ...).
 * Die Anzahl Runden ist durch die Konfiguration begrenzt.
 */
public class FormuleXSpielrundeSheetNaechste extends FormuleXAbstractSpielrundeSheet {

    public FormuleXSpielrundeSheetNaechste(WorkingSpreadsheet workingSpreadsheet) {
        super(workingSpreadsheet);
    }

    @Override
    protected void doRun() throws GenerateException {
        getxCalculatable().enableAutomaticCalculation(false);
        processBoxinfo("processbox.naechste.spielrunde", getSpielRundeNr().getNr());
        if (naechsteSpielrundeEinfuegen()) {
            ranglisteNachErsterRundeAnlegen();
        }
    }

    /**
     * Nach der ersten Runde gibt es noch keinen Hook vor der Runde, der die Rangliste anlegt.
     * Der {@link IRanglistenAktualisierer} baut eine fehlende Rangliste vollständig auf.
     * Die neue Spielrunde bleibt das aktive Blatt.
     */
    private void ranglisteNachErsterRundeAnlegen() throws GenerateException {
        if (getKonfigurationSheet().getAktiveSpielRunde().getNr() != 1) {
            return;
        }
        getRanglistenAktualisierer().aktualisiereRanglisten();
        getSheetHelper().setActiveSheet(getXSpreadSheet());
    }

    public boolean naechsteSpielrundeEinfuegen() throws GenerateException {
        SpielRundeNr aktuelleSpielrunde = getKonfigurationSheet().getAktiveSpielRunde();
        setSpielRundeNrInSheet(aktuelleSpielrunde);
        boolean istErsteRunde = getXSpreadSheet() == null && aktuelleSpielrunde.getNr() == 1;

        leereAktivZellenAlsAusgestiegenEintragen(aktuelleSpielrunde.getNr());
        getMeldeListe().vollstaendigAktualisieren();
        TeamMeldungen aktivUndAusgesetztVorSync = getMeldeListe().getAktiveUndAusgesetztMeldungen();
        Set<Integer> aktiveNrVorSync = PtmOnlineSpielrundeSync.nummern(getMeldeListe().getAktiveMeldungen());
        Set<Integer> ausgestiegeneNr = new HashSet<>(PtmOnlineSpielrundeSync.nummern(aktivUndAusgesetztVorSync));
        ausgestiegeneNr.removeAll(aktiveNrVorSync);
        PtmOnlineTurnierstart turnierstart = PtmOnlineSpielrundeSync.abgleichen(getWorkingSpreadsheet(),
                getTurnierSystem(), Rundenstart.neueRunde(istErsteRunde),
                PtmOnlineSpielrundeSync.nummern(getMeldeListe().getAlleMeldungen()), aktiveNrVorSync, ausgestiegeneNr);

        getMeldeListe().vollstaendigAktualisieren();
        TeamMeldungen aktiveMeldungen = getMeldeListe().getAktiveMeldungen();

        if (aktiveMeldungen.size() == 0) {
            TeamMeldungen alleMeldungen = getMeldeListe().getAlleMeldungen();
            if (alleMeldungen.size() > 0) {
                MessageBoxResult result = MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_YES_NO)
                        .caption(I18n.get("msg.caption.keine.aktiven.meldungen"))
                        .message(I18n.get("msg.text.keine.aktiven.teams.aktivieren", alleMeldungen.size()))
                        .show();
                if (result == MessageBoxResult.YES) {
                    getMeldeListe().alleTeamsAktivieren();
                    aktiveMeldungen = getMeldeListe().getAktiveMeldungen();
                }
            }
        }

        // PTM-Online: gesperrte Meldungen (Konto doppelt angemeldet, Team unvollständig) nicht auslosen.
        aktiveMeldungen = PtmOnlineSpielrundeSync.ohneGesperrte(getWorkingSpreadsheet(), getTurnierSystem(), aktiveMeldungen);

        if (!canStart(aktiveMeldungen)) {
            return false;
        }

        int neueSpielrundeNr = aktuelleSpielrunde.getNr();
        if (getXSpreadSheet() != null) {
            if (!RundenErgebnisPruefung.sindVollstaendig(getWorkingSpreadsheet(), ergebnisPaarungen(aktuelleSpielrunde))) {
                getSheetHelper().setActiveSheet(getXSpreadSheet());
                return false;
            }
            neueSpielrundeNr++;
        }

        // Bestehende Rangliste aktualisieren, damit die Sortierung der Paarungen
        // auf dem aktuellen Stand basiert. Nur ab Runde >= 2 sinnvoll, nach Runde 1
        // legt doRun() die Rangliste an.
        if (neueSpielrundeNr >= 2) {
            vorNaechsterRunde();
        }

        getKonfigurationSheet().setAktiveSpielRunde(SpielRundeNr.from(neueSpielrundeNr));

        SpielrundenAkkumulation akkumulierung = gespieltenRundenEinlesen(aktiveMeldungen, 1, neueSpielrundeNr - 1);

        boolean erstellt = neueSpielrunde(aktiveMeldungen, SpielRundeNr.from(neueSpielrundeNr), akkumulierung);
        if (erstellt) {
            turnierstart.bestaetigen();
        }
        return erstellt;
    }

    /**
     * Hook: aktualisiert vor dem Anlegen der nächsten Runde die Rangliste über
     * den {@link IRanglistenAktualisierer}. Wird nur ab neuer Rundennummer >= 2
     * aufgerufen.
     */
    protected final void vorNaechsterRunde() throws GenerateException {
        getRanglistenAktualisierer().aktualisiereRanglisten();
    }

    /**
     * Liefert die für FormuleX zuständige Rangliste-Update-Strategie.
     */
    protected IRanglistenAktualisierer getRanglistenAktualisierer() {
        return () -> new FormuleXRanglisteSheetUpdate(getWorkingSpreadsheet()).doRun();
    }

    private List<ErgebnisPaarung> ergebnisPaarungen(SpielRundeNr spielRundeNr) {
        XSpreadsheet sheet = SheetMetadataHelper.findeSheetUndHeile(
                getWorkingSpreadsheet().getWorkingSpreadsheetDocument(),
                getSpielrundeSchluessel(spielRundeNr.getNr()), getSheetName(spielRundeNr));
        return RundenErgebnisPruefung.leseBlatt(getWorkingSpreadsheet(), sheet, ERGEBNIS_LAYOUT);
    }
}
