/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

/**
 * Wird benachrichtigt, wenn sich der Aktivitätsstand eines Dokuments geändert hat.
 * <p>
 * Feuert auf dem Thread, der den Stand fortschreibt (Thread „PTM-Online-Live“, SheetRunner-Worker, „PTM-Online-Status“)
 * – <b>nie</b> auf dem LibreOffice-Main-Thread. UI-Arbeit muss per {@code LoMainThread.post} weitergereicht werden.
 */
@FunctionalInterface
public interface PtmOnlineAktivitaetsListener {

    /** @param dokumentOid OID des Dokuments ({@code UnoRuntime.generateOid}) */
    void aktivitaetGeaendert(String dokumentOid);
}
