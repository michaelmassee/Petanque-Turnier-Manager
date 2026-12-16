/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import de.petanqueturniermanager.basesheet.konfiguration.KonfigurationSingleton;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.SheetAuswahlConfigProperty;

/**
 * Liest den {@link TurnierKontext} aus dem Dokument.
 * <p>
 * Gesendet werden nur Einstellungen aus einer <b>Positivliste</b>: die im Konfigurationsdialog des
 * Turniersystems definierten Properties mit festem Wertebereich (Schalter, Zahlen, Auswahllisten,
 * kurze geprüfte Felder wie Uhrzeit oder gesperrte Bahnen). Alle übrigen Dokumenteigenschaften –
 * WhatsApp-Chats, Kontaktangaben, Zugangsdaten, Kopf-/Fußzeilentexte, interne Kennungen – erreichen
 * die KI nie, auch wenn sie später unter neuem Namen hinzukommen.
 */
final class TurnierKontextSammler {

    static final int MAX_EINSTELLUNGEN = 150;
    static final int MAX_WERTLAENGE = 120;
    private static final String PROP_SPIELRUNDE = "Spielrunde";
    private static final String PROP_SPIELTAG = "Spieltag";

    private TurnierKontextSammler() {
    }

    static TurnierKontext sammle(WorkingSpreadsheet ws) {
        var props = new DocumentPropertiesHelper(ws);
        List<ConfigProperty<?>> definiert = KonfigurationSingleton.getKonfigProperties(ws);
        Map<String, String> einstellungen = waehleEinstellungen(definiert == null ? List.of() : definiert,
                name -> props.getStringProperty(name, ""));
        return new TurnierKontext(
                props.getTurnierSystemAusDocument().getBezeichnung(),
                props.getIntProperty(PROP_SPIELRUNDE, 0),
                props.getIntProperty(PROP_SPIELTAG, 0),
                List.of(ws.getWorkingSpreadsheetDocument().getSheets().getElementNames()),
                einstellungen);
    }

    /** Werte der sendbaren Einstellungen, nach Namen sortiert und gekürzt; nur Namen aus {@code definiert}. */
    static Map<String, String> waehleEinstellungen(List<ConfigProperty<?>> definiert, UnaryOperator<String> wertLeser) {
        Map<String, String> einstellungen = new LinkedHashMap<>();
        definiert.stream()
                .filter(TurnierKontextSammler::istSendbar)
                .map(ConfigProperty::getKey)
                .distinct()
                .sorted()
                .limit(MAX_EINSTELLUNGEN)
                .forEach(name -> einstellungen.put(name, gekuerzt(wertLeser.apply(name))));
        return einstellungen;
    }

    /** Positivliste: sichtbare Einstellung mit festem Wertebereich – kein Freitext, keine Farbe, kein interner Zustand. */
    static boolean istSendbar(ConfigProperty<?> property) {
        if (property.isIntern() || property.isTabFarbe()) {
            return false;
        }
        return switch (property.getType()) {
            case BOOLEAN, INTEGER -> true;
            case STRING -> property instanceof AuswahlConfigProperty
                    || property instanceof SheetAuswahlConfigProperty
                    || property.isKompaktesTextfeld();
            case COLOR -> false;
        };
    }

    static String gekuerzt(String wert) {
        String einzeilig = wert == null ? "" : wert.replaceAll("\\s+", " ").trim();
        return einzeilig.length() > MAX_WERTLAENGE ? einzeilig.substring(0, MAX_WERTLAENGE) + "…" : einzeilig;
    }
}
