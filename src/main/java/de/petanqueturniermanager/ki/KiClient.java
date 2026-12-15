/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;
import java.util.List;

public interface KiClient {

    /** Schickt die Anfrage an den Anbieter und liefert den Antworttext. */
    String erstelleAntwort(KiAnfrage anfrage) throws IOException, InterruptedException;

    /** Ruft die beim Anbieter für diesen API-Key verfügbaren Modell-IDs ab. */
    List<String> listeModelle() throws IOException, InterruptedException;
}
