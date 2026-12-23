package de.petanqueturniermanager.konfigdialog.properties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;

/** Teilt die vorhandenen Dokument-Properties auf thematische, vollständig sichtbare Registerseiten auf. */
final class KonfigurationsPlan {

    private KonfigurationsPlan() {
    }

    static List<Bereich> erstelle(List<KonfigurationsBereich> dialoge, List<ConfigProperty<?>> properties,
            int maximaleZeilen) {
        List<Bereich> bereiche = new ArrayList<>();
        for (KonfigurationsBereich dialog : dialoge) {
            var stream = properties.stream().filter(property -> !property.isIntern())
                    .filter(dialog.getKonfigFieldFilter());
            var comparator = dialog.getKonfigFieldComparator();
            if (comparator != null) {
                stream = stream.sorted(comparator);
            }
            List<ConfigProperty<?>> felder = stream.toList();
            if (!felder.isEmpty()) {
                bereiche.add(new Bereich(dialog.getClass(), dialog.getTitle(),
                        seiten(dialog, felder, Math.max(2, maximaleZeilen))));
            }
        }
        return List.copyOf(bereiche);
    }

    private static List<Seite> seiten(KonfigurationsBereich dialog, List<ConfigProperty<?>> felder, int maximaleZeilen) {
        Map<String, List<ConfigProperty<?>>> themen = new LinkedHashMap<>();
        for (ConfigProperty<?> property : felder) {
            String thema = thema(dialog, property);
            themen.computeIfAbsent(thema, key -> new ArrayList<>()).add(property);
        }
        List<Seite> seiten = new ArrayList<>();
        themen.forEach((titel, properties) -> {
            List<List<ConfigProperty<?>>> teile = aufteilen(properties, maximaleZeilen);
            for (int index = 0; index < teile.size(); index++) {
                String seitenTitel = teile.size() == 1 ? titel
                        : I18n.get("konfig.reiter.fortsetzung", titel, index + 1, teile.size());
                seiten.add(new Seite(seitenTitel, titel, teile.get(index)));
            }
        });
        return List.copyOf(seiten);
    }

    private static String thema(KonfigurationsBereich dialog, ConfigProperty<?> property) {
        if (dialog instanceof TurnierDialog) {
            int rang = TurnierDialog.sortierRang(property.getKey());
            return I18n.get(switch (rang / 10) {
                case 1, 2 -> "konfig.reiter.teilnehmer";
                case 3 -> "konfig.reiter.spielbetrieb";
                case 4, 5 -> "konfig.reiter.wertung";
                default -> "konfig.reiter.allgemein";
            });
        }
        if (dialog instanceof FarbenDialog) {
            String key = property.getKey().toLowerCase(Locale.ROOT);
            if (key.contains("meldeliste") || key.contains("teilnehmer") || key.contains("checkin")) {
                return I18n.get("konfig.reiter.teilnehmer");
            }
            if (key.contains("rangliste") || key.contains("wertung") || key.contains("direktvergleich")) {
                return I18n.get("konfig.reiter.wertung");
            }
            if (key.contains("spiel") || key.contains("runde") || key.contains("poule")) {
                return I18n.get("konfig.reiter.spielbetrieb");
            }
            return I18n.get("konfig.reiter.allgemein");
        }
        return dialog.getTitle();
    }

    private static List<List<ConfigProperty<?>>> aufteilen(List<ConfigProperty<?>> properties, int maximaleZeilen) {
        List<List<ConfigProperty<?>>> teile = new ArrayList<>();
        List<ConfigProperty<?>> teil = new ArrayList<>();
        int zeilen = 0;
        for (ConfigProperty<?> property : properties) {
            int feldZeilen = property.getAnzahlDialogZeilen();
            if (!teil.isEmpty() && zeilen + feldZeilen > maximaleZeilen) {
                teile.add(List.copyOf(teil));
                teil.clear();
                zeilen = 0;
            }
            teil.add(property);
            zeilen += feldZeilen;
        }
        if (!teil.isEmpty()) {
            teile.add(List.copyOf(teil));
        }
        return teile;
    }

    record Bereich(Class<? extends KonfigurationsBereich> dialogTyp, String titel, List<Seite> seiten) {
        Bereich {
            seiten = List.copyOf(seiten);
        }
    }

    /** @param thema Titel ohne den Zusatz „(1/3)“ aufgeteilter Themen */
    record Seite(String titel, String thema, List<ConfigProperty<?>> properties) {
        Seite {
            properties = List.copyOf(properties);
        }
    }
}
