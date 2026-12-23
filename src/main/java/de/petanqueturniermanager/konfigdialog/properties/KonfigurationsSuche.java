package de.petanqueturniermanager.konfigdialog.properties;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ComboBoxItem;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;

/**
 * Suche über die Seiten eines {@link KonfigurationsPlan}s, ohne UNO-Abhängigkeit.
 * <p>
 * Durchsucht werden die sichtbaren Texte in der aktuellen Sprache: Beschriftung, Tooltip und Auswahlwerte der Felder
 * sowie Bereichs- und Seitentitel. Groß-/Kleinschreibung, Akzente und Umlaute spielen keine Rolle. Alle Suchwörter
 * müssen vorkommen, dürfen sich aber auf Titel und Feld verteilen („farben rangliste“).
 */
final class KonfigurationsSuche {

    private static final Pattern AKZENTE = Pattern.compile("\\p{M}+");
    private static final Pattern LEERRAUM = Pattern.compile("\\s+");
    private static final Pattern UMLAUT = Pattern.compile("([aou])\\u0308");

    private final List<SeitenIndex> seiten;

    /** @param plan Bereiche, deren Seiten in dieser Reihenfolge ab 0 durchnummeriert werden */
    KonfigurationsSuche(List<KonfigurationsPlan.Bereich> plan) {
        seiten = plan.stream().flatMap(bereich -> bereich.seiten().stream()
                .map(seite -> SeitenIndex.von(bereich, seite))).toList();
    }

    /**
     * @param suchtext Eingabe des Anwenders; ohne Suchwort sind alle Seiten enthalten, jeweils ohne Trefferfelder
     * @return Seitennummer → Trefferfelder. Die Liste ist leer, wenn nur Bereichs- oder Seitentitel passen; Seiten ohne
     *         Treffer fehlen.
     */
    SortedMap<Integer, List<ConfigProperty<?>>> suche(String suchtext) {
        List<String> woerter = woerter(suchtext);
        SortedMap<Integer, List<ConfigProperty<?>>> treffer = new TreeMap<>();
        for (int nummer = 0; nummer < seiten.size(); nummer++) {
            SeitenIndex seite = seiten.get(nummer);
            List<ConfigProperty<?>> felder = seite.trefferFelder(woerter);
            if (!felder.isEmpty() || seite.titel().enthaeltAlle(woerter)) {
                treffer.put(nummer, felder);
            }
        }
        return Collections.unmodifiableSortedMap(treffer);
    }

    private static List<String> woerter(String suchtext) {
        return LEERRAUM.splitAsStream(ohneAkzente(suchtext)).filter(wort -> !wort.isEmpty()).toList();
    }

    private static String ohneAkzente(String text) {
        return AKZENTE.matcher(zerlegt(text)).replaceAll("");
    }

    private static String mitUmschriebenenUmlauten(String text) {
        return AKZENTE.matcher(UMLAUT.matcher(zerlegt(text)).replaceAll("$1e")).replaceAll("");
    }

    private static String zerlegt(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).replace("ß", "ss");
    }

    /** Vergleichstext in beiden üblichen Schreibweisen: „für“ wird als „fur“ und als „fuer“ gefunden. */
    private record Suchbegriffe(String ohneAkzente, String umschrieben) {

        static Suchbegriffe von(List<String> texte) {
            String text = String.join("\n", texte);
            return new Suchbegriffe(KonfigurationsSuche.ohneAkzente(text), mitUmschriebenenUmlauten(text));
        }

        boolean enthaelt(String wort) {
            return ohneAkzente.contains(wort) || umschrieben.contains(wort);
        }

        boolean enthaeltAlle(List<String> woerter) {
            return woerter.stream().allMatch(this::enthaelt);
        }
    }

    private record FeldIndex(ConfigProperty<?> property, Suchbegriffe begriffe) {

        static FeldIndex von(ConfigProperty<?> property) {
            List<String> texte = new ArrayList<>(List.of(property.getLabelText(), property.getHelpText()));
            if (property instanceof AuswahlConfigProperty auswahl) {
                auswahl.getAuswahl().stream().map(ComboBoxItem::getText).forEach(texte::add);
            }
            return new FeldIndex(property, Suchbegriffe.von(texte));
        }
    }

    private record SeitenIndex(Suchbegriffe titel, List<FeldIndex> felder) {

        static SeitenIndex von(KonfigurationsPlan.Bereich bereich, KonfigurationsPlan.Seite seite) {
            return new SeitenIndex(Suchbegriffe.von(List.of(bereich.titel(), seite.thema())),
                    seite.properties().stream().<FeldIndex>map(FeldIndex::von).toList());
        }

        /** Felder, die mindestens ein Suchwort selbst enthalten; die übrigen Wörter dürfen im Titel stehen. */
        List<ConfigProperty<?>> trefferFelder(List<String> woerter) {
            List<ConfigProperty<?>> treffer = new ArrayList<>();
            for (FeldIndex feld : felder) {
                Suchbegriffe begriffe = feld.begriffe();
                if (woerter.stream().anyMatch(begriffe::enthaelt)
                        && woerter.stream().allMatch(wort -> begriffe.enthaelt(wort) || titel.enthaelt(wort))) {
                    treffer.add(feld.property());
                }
            }
            return List.copyOf(treffer);
        }
    }
}
