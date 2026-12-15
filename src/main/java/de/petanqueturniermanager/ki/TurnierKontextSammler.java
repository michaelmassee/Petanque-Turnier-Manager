/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;

/**
 * Liest den {@link TurnierKontext} aus dem Dokument. Properties mit Zugangsdaten oder internen
 * Kennungen (Token, Passwort, UUID, Signatur …) und Plugin-interne Einträge werden nicht übernommen.
 */
final class TurnierKontextSammler {

    static final int MAX_EINSTELLUNGEN = 150;
    static final int MAX_WERTLAENGE = 120;
    private static final String PROP_SPIELRUNDE = "Spielrunde";
    private static final String PROP_SPIELTAG = "Spieltag";
    private static final Pattern VERTRAULICH = Pattern.compile(
            "(?i).*(token|passwort|password|kennwort|secret|key|schluessel|schlüssel|uuid|signatur|hash|online|webhook).*");

    private TurnierKontextSammler() {
    }

    static TurnierKontext sammle(WorkingSpreadsheet ws) {
        var props = new DocumentPropertiesHelper(ws);
        Map<String, String> einstellungen = new LinkedHashMap<>();
        props.getPropertyNamenMitPraefix("").stream()
                .filter(TurnierKontextSammler::istSendbar)
                .sorted()
                .limit(MAX_EINSTELLUNGEN)
                .forEach(name -> einstellungen.put(name, gekuerzt(props.getStringProperty(name, ""))));
        return new TurnierKontext(
                props.getTurnierSystemAusDocument().getBezeichnung(),
                props.getIntProperty(PROP_SPIELRUNDE, 0),
                props.getIntProperty(PROP_SPIELTAG, 0),
                List.of(ws.getWorkingSpreadsheetDocument().getSheets().getElementNames()),
                einstellungen);
    }

    static boolean istSendbar(String propertyName) {
        return !propertyName.isBlank()
                && !propertyName.startsWith("_")
                && !VERTRAULICH.matcher(propertyName).matches();
    }

    static String gekuerzt(String wert) {
        String einzeilig = wert == null ? "" : wert.replaceAll("\\s+", " ").trim();
        return einzeilig.length() > MAX_WERTLAENGE ? einzeilig.substring(0, MAX_WERTLAENGE) + "…" : einzeilig;
    }
}
