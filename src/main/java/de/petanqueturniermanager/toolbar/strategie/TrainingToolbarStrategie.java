/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.toolbar.strategie;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.toolbar.ITurnierSystemToolbarStrategie;
import de.petanqueturniermanager.training.TrainingBefehle;

/**
 * Toolbar-Strategie für das Training (kein Turnier).
 * <ul>
 *   <li>{@link #weiter} → nächste Runde auslosen (eigenes Blatt)</li>
 *   <li>{@link #neuAuslosen} → aktuelle (letzte) Runde nach Rückfrage neu auslosen</li>
 *   <li>{@link #checkin} → Blatt „Teilnehmer“ (die Anwesenheitsliste des Trainingstags) neu schreiben</li>
 *   <li>{@link #naechsterSpieltag} → Start (neuer Trainingstag), mit Rückfrage</li>
 * </ul>
 * Alle übrigen Aktionen gibt es im Training nicht; sie zeigen den Hinweis der
 * {@link NichtVerfuegbarToolbarStrategie}.
 */
public class TrainingToolbarStrategie implements ITurnierSystemToolbarStrategie {

    private final NichtVerfuegbarToolbarStrategie fallback = new NichtVerfuegbarToolbarStrategie();

    @Override
    public void weiter(WorkingSpreadsheet ws) throws Exception {
        TrainingBefehle.naechsteRunde(ws);
    }

    @Override
    public void neuAuslosen(WorkingSpreadsheet ws) throws Exception {
        TrainingBefehle.letzteRundeNeuAuslosen(ws);
    }

    @Override
    public boolean hatNeuAuslosen() {
        return true;
    }

    @Override
    public void vorrundenRangliste(WorkingSpreadsheet ws) throws Exception {
        fallback.vorrundenRangliste(ws);
    }

    @Override
    public void meldelisteAktualisieren(WorkingSpreadsheet ws) throws Exception {
        fallback.meldelisteAktualisieren(ws);
    }

    @Override
    public void teilnehmer(WorkingSpreadsheet ws) throws Exception {
        fallback.teilnehmer(ws);
    }

    @Override
    public void checkin(WorkingSpreadsheet ws) throws Exception {
        TrainingBefehle.teilnehmerAktualisieren(ws);
    }

    @Override
    public void abschluss(WorkingSpreadsheet ws) throws Exception {
        fallback.abschluss(ws);
    }

    @Override
    public void naechsterSpieltag(WorkingSpreadsheet ws) throws Exception {
        TrainingBefehle.trainingstagVorbereiten(ws);
    }

    @Override
    public void gesamtrangliste(WorkingSpreadsheet ws) throws Exception {
        fallback.gesamtrangliste(ws);
    }
}
