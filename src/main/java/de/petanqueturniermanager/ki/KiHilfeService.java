/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Beantwortet Fragen zu PTM: baut aus Turnierkontext und passenden Handbuchseiten den System-Text,
 * schickt ihn mit dem Gesprächsverlauf an den Anbieter und bereinigt die Antwort.
 * Die KI verändert nichts am Dokument.
 */
public final class KiHilfeService {

    /** So viele Wortwechsel (Frage + Antwort) gehen höchstens mit; ältere fallen weg. */
    static final int MAX_WORTWECHSEL = 10;

    private final KiClient client;
    private final WikiWissenQuelle wissen;

    public KiHilfeService(KiOptionen optionen) {
        this(KiClientFactory.erzeugeClient(optionen), WikiWissenQuelle.standard());
    }

    KiHilfeService(KiClient client, WikiWissenQuelle wissen) {
        this.client = client;
        this.wissen = wissen;
    }

    /** Ruft die beim konfigurierten Anbieter verfügbaren Modell-IDs ab (für die Optionsseite). */
    public static List<String> ladeVerfuegbareModelle(KiOptionen optionen) throws IOException, InterruptedException {
        return KiClientFactory.erzeugeClient(optionen).listeModelle();
    }

    /**
     * @param verlauf       bisherige Fragen und Antworten, die letzte Nachricht ist die neue Frage
     * @param pluginVersion installierte Plugin-Version
     * @param kontext       Turnierkontext oder {@code null}, wenn der Nutzer das Senden abgeschaltet hat
     */
    public KiHilfeAntwort beantworte(List<KiNachricht> verlauf, String pluginVersion, @Nullable TurnierKontext kontext)
            throws IOException, InterruptedException {
        List<KiNachricht> gekuerzt = gekuerzterVerlauf(verlauf);
        wissen.aktualisiereFallsVeraltet();
        List<WikiSeite> alleSeiten = wissen.seiten();
        List<WikiSeite> auswahl = WikiSeitenAuswahl.waehle(alleSeiten, suchtext(gekuerzt, kontext),
                WikiSeitenAuswahl.BUDGET_ZEICHEN);
        String systemText = systemText(pluginVersion, kontext, auswahl);
        String antwort = client.erstelleAntwort(new KiAnfrage(systemText, gekuerzt));
        String bereinigt = KiAntwortBereinigung.bereinige(antwort);
        if (bereinigt.isBlank()) {
            throw new KiLeereAntwortException();
        }
        return new KiHilfeAntwort(bereinigt, alleSeiten.isEmpty());
    }

    static List<KiNachricht> gekuerzterVerlauf(List<KiNachricht> verlauf) {
        int maxNachrichten = 2 * MAX_WORTWECHSEL - 1;
        List<KiNachricht> ende = verlauf.subList(Math.max(0, verlauf.size() - maxNachrichten), verlauf.size());
        int start = 0;
        while (start < ende.size() && ende.get(start).rolle() != KiNachricht.Rolle.NUTZER) {
            start++;
        }
        return List.copyOf(ende.subList(start, ende.size()));
    }

    private static String suchtext(List<KiNachricht> verlauf, @Nullable TurnierKontext kontext) {
        String fragen = verlauf.stream()
                .filter(n -> n.rolle() == KiNachricht.Rolle.NUTZER)
                .map(KiNachricht::text)
                .collect(Collectors.joining(" "));
        return kontext == null ? fragen : fragen + " " + kontext.turnierSystem();
    }

    static String systemText(String pluginVersion, @Nullable TurnierKontext kontext, List<WikiSeite> handbuch) {
        StringBuilder out = new StringBuilder()
                .append("Du bist die Hilfe des Petanque-Turnier-Managers (PTM), einer kostenlosen ")
                .append("LibreOffice-Calc-Erweiterung fuer Boule-/Petanque-Turniere. Du beantwortest Fragen ")
                .append("zur Bedienung von PTM und zum geoeffneten Turnier.\n\n")
                .append("Regeln:\n")
                .append("- Antworte auf ").append(I18n.get("ki.hilfe.antwortsprache"))
                .append(". Stellt der Nutzer seine Frage in einer anderen Sprache, antworte in der Sprache der Frage.\n")
                .append("- Antworte knapp und in reinem Text ohne Markdown: keine Ueberschriften, kein Fettdruck, ")
                .append("keine Tabellen. Aufzaehlungen mit \"- \" sind erlaubt.\n")
                .append("- Stuetze dich auf das Handbuch unten. Steht die Antwort nicht darin, sage das ")
                .append("ausdruecklich und rate nicht.\n")
                .append("- Nenne am Ende die passende Handbuchseite mit ihrer URL als Quelle.\n")
                .append("- Du kannst am Dokument nichts aendern. Beschreibe die Schritte, die der Nutzer selbst ")
                .append("ausfuehrt, z. B. ueber das Menue PétTurnMngr.\n")
                .append("- Installierte Plugin-Version: ").append(pluginVersion).append(". Das Handbuch beschreibt ")
                .append("den neuesten Stand. Erklaerst du eine Funktion, die es in dieser Version vielleicht ")
                .append("noch nicht gibt, weise einmal auf ein moegliches Update hin.\n\n")
                .append("Geoeffnetes Turnier (ohne Spielernamen und Ergebnisse):\n")
                .append(kontext == null ? "Der Nutzer hat das Senden von Turnierdaten abgeschaltet.\n" : kontext.alsText())
                .append("\nHandbuch:\n");
        if (handbuch.isEmpty()) {
            out.append("Das Handbuch ist nicht erreichbar. Antworte mit Allgemeinwissen und weise darauf hin, ")
                    .append("dass die Antwort ohne PTM-Dokumentation entstanden ist.\n");
        }
        for (WikiSeite seite : handbuch) {
            out.append("\n=== ").append(seite.titel()).append(" (").append(seite.link()).append(") ===\n")
                    .append(seite.text()).append('\n');
        }
        return out.toString();
    }
}
