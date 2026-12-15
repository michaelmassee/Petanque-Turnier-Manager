/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wählt per Stichwortsuche die Handbuchseiten aus, die zur Frage passen – das ganze Wiki pro Frage
 * mitzuschicken wäre teuer und langsam. Treffer im Seitentitel zählen deutlich mehr als Treffer im
 * Text. {@link #IMMER_DABEI} liefert den Überblick und wird stets mitgeschickt.
 */
final class WikiSeitenAuswahl {

    static final int BUDGET_ZEICHEN = 40_000;
    static final List<String> IMMER_DABEI = List.of("Home", "Systemvergleich");
    private static final int GEWICHT_TITEL = 10;
    private static final int MAX_TEXTTREFFER_JE_WORT = 5;
    private static final int MIN_RESTBUDGET = 2_000;
    private static final int MIN_WORTLAENGE = 3;
    private static final Pattern WORT = Pattern.compile("[a-z0-9]+");
    private static final Pattern DIAKRITIKA = Pattern.compile("\\p{M}+");
    private static final Set<String> FUELLWOERTER = Set.of(
            "der", "die", "das", "den", "dem", "des", "und", "oder", "ich", "wie", "was", "wer", "wo", "wann",
            "warum", "kann", "muss", "wird", "werden", "ein", "eine", "einen", "einer", "mit", "von",
            "fur", "bei", "auf", "ist", "sind", "nicht", "auch", "man", "mein", "meine", "bitte", "gibt", "habe",
            "the", "and", "how", "what", "can", "with", "for", "does", "why", "les", "une", "est",
            "pour", "comment", "het", "een", "hoe", "wat", "van", "los", "las", "una", "como", "que", "por");

    private WikiSeitenAuswahl() {
    }

    /**
     * @param seiten    alle verfügbaren Handbuchseiten
     * @param suchtext  Frage(n) des Nutzers, ergänzt um Stichwörter aus dem Turnierkontext
     * @param budget    maximale Gesamtlänge der ausgewählten Seiten in Zeichen
     */
    static List<WikiSeite> waehle(List<WikiSeite> seiten, String suchtext, int budget) {
        Set<String> woerter = stichwoerter(suchtext);
        List<WikiSeite> reihenfolge = new ArrayList<>();
        IMMER_DABEI.forEach(slug -> seiten.stream().filter(s -> s.slug().equals(slug)).findFirst()
                .ifPresent(reihenfolge::add));
        seiten.stream()
                .filter(s -> !IMMER_DABEI.contains(s.slug()))
                .map(s -> new Bewertung(s, punkte(s, woerter)))
                .filter(b -> b.punkte() > 0)
                .sorted(Comparator.comparingInt(Bewertung::punkte).reversed())
                .forEach(b -> reihenfolge.add(b.seite()));
        return imBudget(reihenfolge, budget);
    }

    private static List<WikiSeite> imBudget(List<WikiSeite> reihenfolge, int budget) {
        List<WikiSeite> auswahl = new ArrayList<>();
        int rest = budget;
        for (WikiSeite seite : reihenfolge) {
            if (rest < MIN_RESTBUDGET) {
                break;
            }
            String text = seite.text().length() > rest ? seite.text().substring(0, rest) : seite.text();
            auswahl.add(new WikiSeite(seite.slug(), seite.titel(), text));
            rest -= text.length();
        }
        return List.copyOf(auswahl);
    }

    private static int punkte(WikiSeite seite, Set<String> woerter) {
        String titel = normalisiere(seite.titel() + " " + seite.slug().replace('-', ' '));
        String text = normalisiere(seite.text());
        int punkte = 0;
        for (String wort : woerter) {
            if (titel.contains(wort)) {
                punkte += GEWICHT_TITEL;
            }
            punkte += Math.min(zaehle(text, wort), MAX_TEXTTREFFER_JE_WORT);
        }
        return punkte;
    }

    private static int zaehle(String text, String wort) {
        int anzahl = 0;
        int pos = text.indexOf(wort);
        while (pos >= 0 && anzahl < MAX_TEXTTREFFER_JE_WORT) {
            anzahl++;
            pos = text.indexOf(wort, pos + wort.length());
        }
        return anzahl;
    }

    static Set<String> stichwoerter(String suchtext) {
        Set<String> woerter = new LinkedHashSet<>();
        Matcher treffer = WORT.matcher(normalisiere(suchtext));
        while (treffer.find()) {
            String wort = treffer.group();
            if (wort.length() >= MIN_WORTLAENGE && !FUELLWOERTER.contains(wort)) {
                woerter.add(wort);
            }
        }
        return woerter;
    }

    /** Kleinbuchstaben ohne Akzente, damit „Mêlée“ und „Melee“ zusammenfinden. */
    static String normalisiere(String text) {
        String ohneAkzente = DIAKRITIKA.matcher(Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD))
                .replaceAll("");
        return ohneAkzente.toLowerCase(Locale.ROOT).replace("ß", "ss");
    }

    private record Bewertung(WikiSeite seite, int punkte) {
    }
}
