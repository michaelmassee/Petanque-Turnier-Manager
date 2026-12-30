package de.petanqueturniermanager.addin;

import com.sun.star.beans.XPropertySet;
import com.sun.star.lib.uno.typeinfo.MethodTypeInfo;
import com.sun.star.lib.uno.typeinfo.ParameterTypeInfo;
import com.sun.star.lib.uno.typeinfo.TypeInfo;
import com.sun.star.table.XCellRange;
import com.sun.star.uno.XInterface;

/**
 * UNO Interface for GlobalAddIn service providing Petanque Tournament Manager Calc functions.
 * Based on IDL: idl/de/petanqueturniermanager/AddInGlobal.idl
 *
 * UNOTYPEINFO is required so the UNO bridge can resolve method signatures
 * without a compiled .rdb type library.
 * <p>
 * Dokumentbezogene Funktionen erhalten als ersten Parameter {@code dokument}: Calc übergibt dort verdeckt das Modell
 * des Dokuments, zu dem die Formelzelle gehört (Caller-Parameter, in der Formel nicht sichtbar). Ohne Dokument (z.&nbsp;B.
 * Berechnung ohne DocShell) ist es ein Optionsobjekt, das kein {@code XSpreadsheetDocument} liefert.
 */
public interface XGlobal extends XInterface {

    // UNO Type Info - method indices must match IDL order
    TypeInfo[] UNOTYPEINFO = {
        new MethodTypeInfo("ptmstringproperty", 0, 0),
        new MethodTypeInfo("ptmintproperty", 1, 0),
        new MethodTypeInfo("ptmturniersystem", 2, 0),
        new MethodTypeInfo("ptmdirektvergleich", 3, 0),
        new MethodTypeInfo("ptmaktuellerunde", 4, 0),
        new MethodTypeInfo("ptmaktuellerspieltag", 5, 0),
        new MethodTypeInfo("ptmoperationaktiv", 6, 0),
        new MethodTypeInfo("ptmsmtriplanzdoublette",  7, 0),
        new MethodTypeInfo("ptmsmtriplanztriplette",  8, 0),
        new MethodTypeInfo("ptmsmnurdoublette",       9, 0),
        new MethodTypeInfo("ptmsmdouplanzdoublette", 10, 0),
        new MethodTypeInfo("ptgsmdouplanztriplette", 11, 0),
        new MethodTypeInfo("ptgsmnurtriplette",                 12, 0),
        new MethodTypeInfo("ptmsmtriplanzpaarungen",            13, 0),
        new MethodTypeInfo("ptmsmtriplanzbahnen",               14, 0),
        new MethodTypeInfo("ptmsmdouplanzpaarungen",            15, 0),
        new MethodTypeInfo("ptmsmdoupanzbahnen",                16, 0),
        new MethodTypeInfo("ptmsmvalide",                       17, 0),
        new MethodTypeInfo("ptmsmanztriplwennnurtriplette",     18, 0),
        new MethodTypeInfo("ptmsmanzdoublwennnurdoublette",     19, 0),
        new MethodTypeInfo("ptmcadrageanzteams",                20, 0),
        new MethodTypeInfo("ptmcadragezielanz",                 21, 0),
        new MethodTypeInfo("ptmcadrageanzohnecadrage",          22, 0),
        new MethodTypeInfo("ptmpouleanzgruppen",                23, 0),
        new MethodTypeInfo("ptmpouleanzvierergruppen",          24, 0),
        new MethodTypeInfo("ptmpouleanzdreiergruppen",          25, 0),
        new MethodTypeInfo("ptmbooleanproperty",                26, 0),
        new MethodTypeInfo("ptmdbspieleranzahl",                27, 0),
        new MethodTypeInfo("ptmdbspielersuche",                 28, 0),
        new MethodTypeInfo("ptmteamanzeige",                    29, 0),
        new MethodTypeInfo("ptmplanungdurchgaengeprorunde",     30, 0),
        new MethodTypeInfo("ptmplanungzeitlimit",               31, 0),
        new MethodTypeInfo("ptmplanungturnierende",             32, 0),
        new MethodTypeInfo("ptmplanungzeitplan",                33, 0),
        new MethodTypeInfo("ptmtnruuid",                        34, 0),
        new MethodTypeInfo("ptmuuidzeile",                      35, TypeInfo.ANY),
        new MethodTypeInfo("ptmsplruuid",                       36, 0),
        new MethodTypeInfo("ptmuuidteamnr",                     37, TypeInfo.ANY),
        new MethodTypeInfo("ptmuuidteamanzeige",                38, TypeInfo.ANY),
        new ParameterTypeInfo("spielerSpaltenVersatz", "ptmuuidteamanzeige", 5, TypeInfo.ANY),
        new ParameterTypeInfo("maxSpielpunkte", "ptmdirektvergleich", 5, TypeInfo.ANY),
        new ParameterTypeInfo("onlineId", "ptmtnruuid",         2, TypeInfo.ANY),
        new ParameterTypeInfo("onlineId", "ptmsplruuid",        2, TypeInfo.ANY),
    };

    String ptmstringproperty(XPropertySet dokument, String propname);

    int ptmintproperty(XPropertySet dokument, String propname);

    String ptmturniersystem(XPropertySet dokument);

    int ptmdirektvergleich(int teamA, int teamB, int[][] begegnungen, Object[][] siege, Object[][] spielpunkte,
            Object maxSpielpunkte);

    int ptmaktuellerunde(XPropertySet dokument);

    int ptmaktuellerspieltag(XPropertySet dokument);

    int ptmoperationaktiv();

    int ptmsmtriplanzdoublette(int anzSpieler);

    int ptmsmtriplanztriplette(int anzSpieler);

    int ptmsmnurdoublette(int anzSpieler);

    int ptmsmdouplanzdoublette(int anzSpieler);

    int ptgsmdouplanztriplette(int anzSpieler);

    int ptgsmnurtriplette(int anzSpieler);

    int ptmsmtriplanzpaarungen(int anzSpieler);

    int ptmsmtriplanzbahnen(int anzSpieler);

    int ptmsmdouplanzpaarungen(int anzSpieler);

    int ptmsmdoupanzbahnen(int anzSpieler);

    int ptmsmvalide(int anzSpieler);

    int ptmsmanztriplwennnurtriplette(int anzSpieler);

    int ptmsmanzdoublwennnurdoublette(int anzSpieler);

    int ptmcadrageanzteams(int anzTeams);

    int ptmcadragezielanz(int anzTeams);

    int ptmcadrageanzohnecadrage(int anzTeams);

    int ptmpouleanzgruppen(int anzTeams);

    int ptmpouleanzvierergruppen(int anzTeams);

    int ptmpouleanzdreiergruppen(int anzTeams);

    int ptmbooleanproperty(XPropertySet dokument, String propname);

    int ptmdbspieleranzahl();

    String[][] ptmdbspielersuche(String suche, boolean wildcard);

    String ptmteamanzeige(int teamnameAnzeigen, int anzSpieler, int vereinsnameAnzeigen,
            String[][] meldelistenZeile);

    int ptmplanungdurchgaengeprorunde(int anzTeams, int anzBahnen);

    int ptmplanungzeitlimit(double start, double ende, int anzTeams, int anzBahnen, int anzRunden,
            int durchgangPauseMin, int rundenPauseMin);

    String ptmplanungturnierende(double start, int anzTeams, int anzBahnen, int anzRunden,
            int durchgangPauseMin, int rundenPauseMin, int zeitlimitMin);

    String[][] ptmplanungzeitplan(double start, int anzTeams, int anzBahnen, int anzRunden,
            int durchgangPauseMin, int rundenPauseMin, int zeitlimitMin);

    /** @param onlineId optionale PTM-Online-ID der Anmeldung (nur Träger, beeinflusst das Ergebnis nicht) */
    int ptmtnruuid(int nr, String uuid, Object onlineId);

    /** @return 1-basierter Zeilenindex im Bereich, {@link com.sun.star.uno.Any#VOID} (= #N/A) wenn nicht gefunden */
    Object ptmuuidzeile(String uuid, XCellRange bereich);

    /** Nr-Zelle der Mêlée-Anmeldung: zeigt die Spielernummer, trägt UUID und optional die PTM-Online-ID. */
    int ptmsplruuid(int nr, String uuid, Object onlineId);

    /** @return angezeigte Teamnummer der Zeile mit der UUID, {@link com.sun.star.uno.Any#VOID} (= #N/A) wenn nicht gefunden */
    Object ptmuuidteamnr(String uuid, XCellRange bereich);
    Object ptmuuidteamanzeige(int teamnameAnzeigen, int anzSpieler, int vereinsnameAnzeigen,
            String uuid, XCellRange bereich, Object spielerSpaltenVersatz);

    /** @return Hinweis zur Zeile (1-basiert) des Blatts „Teilnehmer“ im Training, sonst leer */
    String ptmtraininghinweis(int zeile, String[][] teilnehmer, String[][] erfuellteWuensche);

    /** @return 0 kein Hinweis, 1 Info, 2 Fehler im Wunschgegner, 3 beim Spieler, 4 in der Formation */
    int ptmtraininghinweisart(int zeile, String[][] teilnehmer, String[][] erfuellteWuensche);

}
