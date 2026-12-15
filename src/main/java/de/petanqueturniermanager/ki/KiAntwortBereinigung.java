/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Macht aus einer KI-Antwort lesbaren Klartext für das Textfeld im Dialog. Die KI wird zwar um
 * reinen Text gebeten, schreibt aber erfahrungsgemäß trotzdem gelegentlich Markdown.
 */
final class KiAntwortBereinigung {

    private static final Pattern CODEBLOCK_ZEILE = Pattern.compile("(?m)^\\s*```.*$\\n?");
    private static final Pattern UEBERSCHRIFT = Pattern.compile("(?m)^\\s{0,3}#{1,6}\\s*");
    private static final Pattern FETT = Pattern.compile("(\\*\\*|__)(.+?)\\1");
    private static final Pattern KURSIV = Pattern.compile("(?<![\\w*])\\*(?!\\s)([^*\\n]+?)\\*(?![\\w*])");
    private static final Pattern CODE = Pattern.compile("`([^`\\n]+)`");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]\\n]+)\\]\\((\\S+?)\\)");
    private static final Pattern AUFZAEHLUNG = Pattern.compile("(?m)^(\\s*)[*+]\\s+");
    private static final Pattern VIELE_LEERZEILEN = Pattern.compile("\\n{3,}");

    private KiAntwortBereinigung() {
    }

    static String bereinige(String antwort) {
        String text = antwort == null ? "" : antwort.replace("\r\n", "\n");
        text = CODEBLOCK_ZEILE.matcher(text).replaceAll("");
        text = UEBERSCHRIFT.matcher(text).replaceAll("");
        text = LINK.matcher(text).replaceAll(treffer -> {
            String beschriftung = treffer.group(1);
            String ziel = treffer.group(2);
            return Matcher.quoteReplacement(
                    beschriftung.equals(ziel) ? ziel : beschriftung + " (" + ziel + ")");
        });
        text = FETT.matcher(text).replaceAll("$2");
        text = KURSIV.matcher(text).replaceAll("$1");
        text = CODE.matcher(text).replaceAll("$1");
        text = AUFZAEHLUNG.matcher(text).replaceAll("$1- ");
        text = VIELE_LEERZEILEN.matcher(text).replaceAll("\n\n");
        return text.strip();
    }
}
