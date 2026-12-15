/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Was die KI über das geöffnete Turnier erfährt. Bewusst ohne Spielernamen und Ergebnisse:
 * nur Struktur und Einstellungen des Dokuments.
 *
 * @param turnierSystem Bezeichnung des Turniersystems
 * @param runde         aktuelle Spielrunde
 * @param spieltag      aktueller Spieltag
 * @param blaetter      Namen der Tabellenblätter
 * @param einstellungen Konfigurations-Properties des Dokuments (Name → Wert)
 */
public record TurnierKontext(String turnierSystem, int runde, int spieltag, List<String> blaetter,
        Map<String, String> einstellungen) {

    public TurnierKontext {
        turnierSystem = turnierSystem == null ? "" : turnierSystem;
        blaetter = List.copyOf(blaetter);
        einstellungen = Map.copyOf(einstellungen);
    }

    /** Kontext als Text für den Prompt, Einstellungen alphabetisch. */
    String alsText() {
        StringBuilder out = new StringBuilder()
                .append("Turniersystem: ").append(turnierSystem).append('\n')
                .append("Aktuelle Spielrunde: ").append(runde).append('\n')
                .append("Aktueller Spieltag: ").append(spieltag).append('\n')
                .append("Tabellenblaetter: ").append(String.join(", ", blaetter)).append('\n')
                .append("Einstellungen:\n");
        new TreeMap<>(einstellungen).forEach((name, wert) -> out.append("- ").append(name).append(": ")
                .append(wert).append('\n'));
        return out.toString();
    }
}
