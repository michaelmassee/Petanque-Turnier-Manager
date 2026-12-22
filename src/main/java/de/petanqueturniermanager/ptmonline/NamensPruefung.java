/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.MeldelisteSpielerDaten;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel;

/**
 * Vollständigkeit der Spielernamen für PTM-Online: Jeder Spieler braucht Vor- und Nachname mit je mindestens
 * {@value #MIN_ZEICHEN} Zeichen – für alle Spieler eines Teams gleich. Eine Meldung mit unvollständigem Namen geht
 * nicht online; verbinden lässt sich ein Dokument erst mit vollständigen Namen. Ohne PTM-Online gilt die Regel nicht.
 * <p>
 * „Nur Teamname“ kennt keine Spieler und ist nie betroffen. Ein Team mit weniger Spielern als die Formation ist kein
 * Namensfehler.
 */
public final class NamensPruefung {

    static final int MIN_ZEICHEN = 2;

    private NamensPruefung() {
    }

    /**
     * Ein Spieler mit unvollständigem Namen.
     *
     * @param zeile1Basiert Zeile im Blatt
     * @param name          vorhandener Teil des Namens
     * @param mangel        was fehlt, fertig übersetzt
     */
    public record Befund(int zeile1Basiert, String name, String mangel) {

        String anzeige() {
            return I18n.get("ptmonline.namen.zeile", Integer.toString(zeile1Basiert), name, mangel);
        }
    }

    /** Ob alle Spieler einer Meldung vollständige Namen haben. */
    static boolean istVollstaendig(Formation formation, List<MeldelisteSpielerDaten> spieler) {
        return formation == Formation.NUR_TEAMNAME || spieler.stream()
                .allMatch(person -> istVollstaendig(person.vorname()) && istVollstaendig(person.nachname()));
    }

    /**
     * Spieler mit unvollständigem Namen, die online übertragen würden: bei Supermêlée nur die am aktiven Spieltag
     * gemeldeten, der übrige Spielerpool bleibt ohnehin lokal.
     */
    public static List<Befund> pruefe(MeldelisteZiel ziel) {
        Optional<Set<Integer>> spieltagZeilen = ziel.zeilenDesAktivenSpieltags();
        return pruefe(ziel.getFormation(), ziel.leseAlleSpielerRoh().stream()
                .filter(person -> spieltagZeilen.map(zeilen -> zeilen.contains(person.zeile1Basiert())).orElse(true))
                .toList());
    }

    static List<Befund> pruefe(Formation formation, List<MeldelisteSpielerDaten> spieler) {
        if (formation == Formation.NUR_TEAMNAME) {
            return List.of();
        }
        return spieler.stream().filter(person -> !istVollstaendig(formation, List.of(person)))
                .map(person -> new Befund(person.zeile1Basiert(),
                        PtmOnlineMeldungsInhalt.name(person.vorname(), person.nachname()), mangel(person)))
                .toList();
    }

    /** Befunde als Text; mehr als {@code hoechstens} werden mit „…“ gekürzt. */
    public static String liste(List<Befund> befunde, int hoechstens, String trenner) {
        String text = befunde.stream().limit(hoechstens).map(Befund::anzeige).collect(Collectors.joining(trenner));
        return befunde.size() > hoechstens ? text + trenner + "…" : text;
    }

    private static boolean istVollstaendig(String namensteil) {
        return namensteil.length() >= MIN_ZEICHEN;
    }

    private static String mangel(MeldelisteSpielerDaten person) {
        if (person.nachname().isEmpty() && StringUtils.containsWhitespace(person.vorname())) {
            return I18n.get("ptmonline.namen.nachname_in_vorname");
        }
        List<String> maengel = new ArrayList<>();
        if (!istVollstaendig(person.vorname())) {
            maengel.add(I18n.get(person.vorname().isEmpty() ? "ptmonline.namen.vorname_fehlt"
                    : "ptmonline.namen.vorname_zu_kurz"));
        }
        if (!istVollstaendig(person.nachname())) {
            maengel.add(I18n.get(person.nachname().isEmpty() ? "ptmonline.namen.nachname_fehlt"
                    : "ptmonline.namen.nachname_zu_kurz"));
        }
        return String.join(", ", maengel);
    }
}
