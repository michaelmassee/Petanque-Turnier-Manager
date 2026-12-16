package de.petanqueturniermanager.sidebar.sheets;

import java.util.List;
import java.util.Optional;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Ordnet PTM-Metadaten-Schlüssel einer Sidebar-Gruppe zu und definiert die Anzeigereihenfolge
 * der Blätter innerhalb der Gruppe.
 */
public enum SheetGruppe {

    SUPERMELEE("enum.turniersystem.supermelee", List.of(
            "__PTM_SUPERMELEE_MELDELISTE__",
            "__PTM_SUPERMELEE_TEAMS__",
            "__PTM_SUPERMELEE_ANMELDUNGEN_",
            "__PTM_ONLINE_SYNC_SPIELTAG_",
            "__PTM_SUPERMELEE_TEILNEHMER_",
            "__PTM_SUPERMELEE_SPIELRUNDE_PLAN_",
            "__PTM_SUPERMELEE_SPIELRUNDE_",
            "__PTM_SPIELTAG_",
            "__PTM_SUPERMELEE_ENDRANGLISTE__"
    )),

    SCHWEIZER("enum.turniersystem.schweizer", List.of(
            "__PTM_SCHWEIZER_MELEE_ANMELDUNG__",
            "__PTM_SCHWEIZER_MELDELISTE__",
            "__PTM_SCHWEIZER_CHECKIN_LISTE__",
            "__PTM_SCHWEIZER_SPIELRUNDE_",
            "__PTM_SCHWEIZER_RANGLISTE__"
    )),

    JGJ("enum.turniersystem.jgj", List.of(
            "__PTM_JGJ_MELEE_ANMELDUNG__",
            "__PTM_JGJ_MELDELISTE__",
            "__PTM_JGJ_CHECKIN_LISTE__",
            "__PTM_JGJ_SPIELPLAN__",
            "__PTM_JGJ_GRUPPE_SPIELPLAN_",
            "__PTM_JGJ_RANGLISTE__",
            "__PTM_JGJ_GESAMTRANGLISTE__",
            "__PTM_JGJ_DIREKTVERGLEICH__",
            "__PTM_JGJ_FINALRUNDE_"
    )),

    LIGA("enum.turniersystem.liga", List.of(
            "__PTM_LIGA_MELDELISTE__",
            "__PTM_LIGA_SPIELPLAN__",
            "__PTM_LIGA_TERMINE_PRO_TEILNEHMER_",
            "__PTM_LIGA_DIREKTVERGLEICH__",
            "__PTM_LIGA_RANGLISTE__"
    )),

    KO("enum.turniersystem.ko", List.of(
            "__PTM_KO_MELEE_ANMELDUNG__",
            "__PTM_KO_MELDELISTE__",
            "__PTM_KO_CHECKIN_LISTE__",
            "__PTM_KO_TURNIERBAUM_"
    )),

    KASKADE("enum.turniersystem.kaskade", List.of(
            "__PTM_KASKADE_MELEE_ANMELDUNG__",
            "__PTM_KASKADE_MELDELISTE__",
            "__PTM_KASKADE_CHECKIN_LISTE__",
            "__PTM_KASKADE_RUNDE_",
            "__PTM_KASKADE_FELD_",
            "__PTM_KASKADE_GRUPPENRANGLISTE__",
            "__PTM_KASKADE_GRUPPEN_UEBERSICHT__"
    )),

    FORMULEX("enum.turniersystem.formulex", List.of(
            "__PTM_FORMULEX_MELEE_ANMELDUNG__",
            "__PTM_FORMULEX_MELDELISTE__",
            "__PTM_FORMULEX_CHECKIN_LISTE__",
            "__PTM_FORMULEX_SPIELRUNDE_",
            "__PTM_FORMULEX_RANGLISTE__"
    )),

    TRIPTETE("enum.turniersystem.triptete", List.of(
            "__PTM_TRIPTETE_MELDELISTE__",
            "__PTM_TRIPTETE_CHECKIN_LISTE__",
            "__PTM_TRIPTETE_SPIELPLAN__",
            "__PTM_TRIPTETE_RANGLISTE__"
    )),

    MAASTRICHTER("enum.turniersystem.maastrichter", List.of(
            "__PTM_MAASTRICHTER_MELEE_ANMELDUNG__",
            "__PTM_MAASTRICHTER_MELDELISTE__",
            "__PTM_MAASTRICHTER_CHECKIN_LISTE__",
            "__PTM_MAASTRICHTER_VORRUNDE_",
            "__PTM_MAASTRICHTER_VORRUNDEN_RANGLISTE__",
            "__PTM_MAASTRICHTER_FINALRUNDE_",
            "__PTM_MAASTRICHTER_GRUPPEN_UEBERSICHT__"
    )),

    POULE("enum.turniersystem.poule", List.of(
            "__PTM_POULE_MELEE_ANMELDUNG__",
            "__PTM_POULE_MELDELISTE__",
            "__PTM_POULE_CHECKIN_LISTE__",
            "__PTM_POULE_VORRUNDE__",
            "__PTM_POULE_SPIELPLAN_",
            "__PTM_POULE_VORRUNDEN_RANGLISTE__",
            "__PTM_POULE_KO_"
    )),

    FORME("enum.turniersystem.forme", List.of(
            "__PTM_FORME_VORRUNDEN__",
            "__PTM_FORME_CADRAGE__",
            "__PTM_FORME_KO_GRUPPE__"
    )),

    TRAINING("enum.turniersystem.training", List.of(
            "__PTM_TRAINING_MANNSCHAFTEN__",
            "__PTM_TRAINING_STAMMSPIELER__",
            "__PTM_TRAINING_AUSLOSUNG__"
    )),

    ALLGEMEIN("sidebar.sheets.gruppe.allgemein", List.of(
            "__PTM_TEILNEHMER__"
    ));

    private final String i18nKey;
    private final List<String> praefixa;

    SheetGruppe(String i18nKey, List<String> praefixa) {
        this.i18nKey = i18nKey;
        this.praefixa = praefixa;
    }

    /** Präfixe der Gruppe in Anzeigereihenfolge (unveränderlich). */
    List<String> praefixa() {
        return praefixa;
    }

    /** Gibt die übersetzte Gruppenbezeichnung zurück. */
    public String getAnzeigeBezeichnung() {
        return I18n.get(i18nKey);
    }

    /**
     * Ermittelt die Gruppe für einen Metadaten-Schlüssel.
     * Prüft alle Gruppen in Enum-Reihenfolge; gibt die erste Übereinstimmung zurück.
     */
    public static Optional<SheetGruppe> fuerSchluessel(String schluessel) {
        for (var gruppe : values()) {
            for (var praefix : gruppe.praefixa) {
                if (schluessel.startsWith(praefix)) {
                    return Optional.of(gruppe);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Liefert die Sortierposition eines Schlüssels innerhalb dieser Gruppe.
     * Basiert auf dem Index des passenden Präfixes (kleiner = weiter vorne).
     */
    public int reihenfolgeDesSchluessels(String schluessel) {
        for (int i = 0; i < praefixa.size(); i++) {
            if (schluessel.startsWith(praefixa.get(i))) {
                return i;
            }
        }
        return praefixa.size();
    }
}
