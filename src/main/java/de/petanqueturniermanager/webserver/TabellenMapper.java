package de.petanqueturniermanager.webserver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.io.FilenameUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.FontSlant;
import com.sun.star.awt.FontWeight;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameAccess;
import com.sun.star.sheet.XCellRangeAddressable;
import com.sun.star.sheet.XHeaderFooterContent;
import com.sun.star.sheet.XPrintAreas;
import com.sun.star.sheet.XSheetCellCursor;
import com.sun.star.sheet.XSheetCellRange;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XUsedAreaCursor;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.table.CellContentType;
import com.sun.star.table.CellHoriJustify;
import com.sun.star.table.CellRangeAddress;
import com.sun.star.table.XCell;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.table.XTableColumns;
import com.sun.star.table.XTableRows;
import com.sun.star.text.XText;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.pagestyle.HeaderFooterTokenResolver;
import de.petanqueturniermanager.helper.pagestyle.PageProperties;

/**
 * Mappt ein {@link XSpreadsheet} auf ein {@link TabelleModel}.
 * <p>
 * Verwendet den definierten Druckbereich des Sheets; Fallback: Used-Area.
 * <p>
 * Merge-Logik: Master-Zellen erhalten colspan/rowspan via {@code createCursorByRange} +
 * {@code collapseToMergedArea}. Slave-Positionen werden im Gitter als {@code null} markiert.
 * Merge-Ergebnisse werden gecacht, um wiederholte UNO-Aufrufe zu vermeiden.
 * <p>
 * <strong>Muss im SheetRunner-Thread oder UNO-Event-Thread aufgerufen werden.</strong>
 */
public class TabellenMapper {

    private static final Logger logger = LogManager.getLogger(TabellenMapper.class);

    private static final String SOLID  = " solid ";
    private static final String DOUBLE = " double ";

    /**
     * Präfix interner Score-/Edit-Metadaten-Zellen (z.B. KO-Turnierbaum, Maastrichter,
     * Kaskade, Poule). Wird normalerweise durch den Druckbereich der jeweiligen Sheets
     * ausgegrenzt; dieser Filter ist eine zusätzliche Absicherung, falls ein Sheet keinen
     * oder einen falsch dimensionierten Druckbereich hat (Used-Area-Fallback).
     */
    private static final String INTERN_METADATEN_PRAEFIX = "PTM_EDIT:";

    /**
     * Property-Schlüssel der Kopfzeilen-Konfiguration. Identisch (aber jeweils privat dupliziert)
     * in allen {@code *PropertiesSpalte}-Klassen der Turniersysteme (z.B. {@code TripTetePropertiesSpalte}),
     * da alle Turniersysteme denselben PageStyle ({@code PageStyle.PETTURNMNGR}) verwenden.
     */
    private static final String KONFIG_PROP_KOPF_ZEILE_LINKS = "Kopfzeile Links";
    private static final String KONFIG_PROP_KOPF_ZEILE_MITTE = "Kopfzeile Mitte";
    private static final String KONFIG_PROP_KOPF_ZEILE_RECHTS = "Kopfzeile Rechts";

    /**
     * Mappt das übergebene Sheet vollständig in ein {@link TabelleModel}.
     * <p>
     * Liest zusätzlich Kopf- und Fußzeile aus dem PageStyle des Sheets.
     *
     * @param sheet anzuzeigendes Sheet
     * @param doc   Dokument, aus dem der PageStyle gelesen wird
     * @return TabelleModel mit Grid, Zellen, Spaltenbreiten, Zeilenhöhen und Kopf-/Fußzeile
     */
    public TabelleModel map(XSpreadsheet sheet, XSpreadsheetDocument doc) {
        try {
            var bereich = ermittleDruckbereich(sheet);
            if (bereich == null) {
                return leeresModell();
            }
            return mapBereich(sheet, doc, bereich);
        } catch (Exception e) {
            logger.error("Fehler beim Mappen des Sheets auf TabelleModel", e);
            return leeresModell();
        }
    }

    /**
     * Mappt das übergebene Sheet auf den explizit vorgegebenen Bereich statt auf den
     * automatisch ermittelten Druckbereich (z.B. für den WhatsApp-Export der aktuellen
     * Zellauswahl).
     *
     * @param sheet             anzuzeigendes Sheet
     * @param doc                Dokument, aus dem der PageStyle gelesen wird
     * @param expliziterBereich zu rendernder Zellbereich
     * @return TabelleModel mit Grid, Zellen, Spaltenbreiten, Zeilenhöhen und Kopf-/Fußzeile
     */
    public TabelleModel map(XSpreadsheet sheet, XSpreadsheetDocument doc, CellRangeAddress expliziterBereich) {
        try {
            if (expliziterBereich == null) {
                return leeresModell();
            }
            return mapBereich(sheet, doc, expliziterBereich);
        } catch (Exception e) {
            logger.error("Fehler beim Mappen des Sheets mit explizitem Bereich", e);
            return leeresModell();
        }
    }

    /**
     * Klemmt einen (z.B. vom Nutzer selektierten) Bereich auf die Used-Area des Sheets.
     * <p>
     * Ohne dieses Klemmen könnte eine ganze Spalten-/Zeilen-/Blatt-Selektion bis zu
     * 1.048.576 Zeilen umfassen und {@link #mapBereich} beim zellweisen Iterieren einfrieren
     * lassen. Der reguläre Vollblatt-Export ({@link #map(XSpreadsheet, XSpreadsheetDocument)})
     * hat dieses Problem nicht, weil {@link #ermittleDruckbereich} bereits auf die Used-Area
     * zurückfällt — dieselbe Absicherung wird hier für explizit übergebene Bereiche nachgebildet.
     *
     * @param sheet   Sheet, dessen Used-Area als Grenze dient
     * @param bereich zu klemmender Bereich
     * @return Schnittmenge aus {@code bereich} und Used-Area, oder {@code null} falls keine Überlappung
     *         besteht bzw. die Used-Area nicht ermittelbar ist
     */
    public CellRangeAddress clipAufUsedArea(XSpreadsheet sheet, CellRangeAddress bereich) {
        CellRangeAddress usedArea = ermittleUsedArea(sheet);
        if (usedArea == null) {
            return null;
        }
        return schneide(bereich, usedArea);
    }

    /**
     * Berechnet die Schnittmenge zweier Zellbereiche (reine Arithmetik, kein UNO-Zugriff).
     *
     * @param a erster Bereich
     * @param b zweiter Bereich
     * @return Schnittbereich, oder {@code null} falls sich {@code a} und {@code b} nicht überlappen
     */
    static CellRangeAddress schneide(CellRangeAddress a, CellRangeAddress b) {
        int startRow = Math.max(a.StartRow, b.StartRow);
        int endRow = Math.min(a.EndRow, b.EndRow);
        int startColumn = Math.max(a.StartColumn, b.StartColumn);
        int endColumn = Math.min(a.EndColumn, b.EndColumn);
        if (startRow > endRow || startColumn > endColumn) {
            return null;
        }
        var schnitt = new CellRangeAddress();
        schnitt.Sheet = a.Sheet;
        schnitt.StartRow = startRow;
        schnitt.EndRow = endRow;
        schnitt.StartColumn = startColumn;
        schnitt.EndColumn = endColumn;
        return schnitt;
    }

    private TabelleModel mapBereich(XSpreadsheet sheet, XSpreadsheetDocument doc, CellRangeAddress bereich) {
        int numZeilen = bereich.EndRow - bereich.StartRow + 1;
        int numSpalten = bereich.EndColumn - bereich.StartColumn + 1;

        // Gitter: null = Merge-Slave (kein <td>), "" = noch nicht verarbeitet
        var gitterRaw = new String[numZeilen][numSpalten];
        for (var zeile : gitterRaw) {
            Arrays.fill(zeile, "");
        }

        Map<Integer, Integer> spaltenBreiten = ermittleSpaltenBreiten(sheet, bereich, numSpalten);
        Map<String, ZelleModel> zellenMap = new LinkedHashMap<>();
        Map<Long, CellRangeAddress> mergeCache = new HashMap<>();
        for (int r = 0; r < numZeilen; r++) {
            for (int c = 0; c < numSpalten; c++) {
                if (gitterRaw[r][c] == null) {
                    continue; // Merge-Slave – von einer Master-Zelle bereits markiert
                }

                int absRow = bereich.StartRow + r;
                int absCol = bereich.StartColumn + c;
                long mergeKey = toMergeKey(absRow, absCol);

                try {
                    XCell cell = sheet.getCellByPosition(absCol, absRow);
                    XPropertySet props = Lo.qi(XPropertySet.class, cell);

                    int colspan = 1;
                    int sichtbarerColspan = 1;
                    int rowspan = 1;

                    // Merge-Erkennung via Cursor: zuverlässiger als IsMerged-Property
                    // Ergebnis wird gecacht, um wiederholte UNO-Aufrufe zu vermeiden
                    CellRangeAddress mergeAdresse = mergeCache.get(mergeKey);
                    if (mergeAdresse == null) {
                        var einzelZelle = Lo.qi(XSheetCellRange.class,
                                sheet.getCellRangeByPosition(absCol, absRow, absCol, absRow));
                        var mergeKursor = sheet.createCursorByRange(einzelZelle);
                        mergeKursor.collapseToMergedArea();
                        mergeAdresse = Lo.qi(XCellRangeAddressable.class, mergeKursor).getRangeAddress();
                        for (int mr = mergeAdresse.StartRow; mr <= mergeAdresse.EndRow; mr++) {
                            for (int mc = mergeAdresse.StartColumn; mc <= mergeAdresse.EndColumn; mc++) {
                                mergeCache.put(toMergeKey(mr, mc), mergeAdresse);
                            }
                        }
                    }

                    boolean istMaster = mergeAdresse.StartRow == absRow
                            && mergeAdresse.StartColumn == absCol
                            && (mergeAdresse.EndRow > absRow || mergeAdresse.EndColumn > absCol);
                    if (istMaster) {
                        colspan = mergeAdresse.EndColumn - absCol + 1;
                        rowspan = mergeAdresse.EndRow - absRow + 1;
                        markiereSlaves(gitterRaw, r, c, rowspan, colspan, numZeilen, numSpalten);
                        sichtbarerColspan = sichtbareSpalten(spaltenBreiten, c, colspan);
                    }

                    String id = TabelleModel.zelleId(r, c);
                    gitterRaw[r][c] = id;

                    String wert = extrahiereZellwert(cell);

                    zellenMap.put(id, new ZelleModel(id, wert, extrahiereStil(props, sichtbarerColspan, rowspan)));

                } catch (Exception e) {
                    logger.debug("Fehler beim Mappen von Zelle [{},{}]", r, c, e);
                    gitterRaw[r][c] = TabelleModel.zelleId(r, c);
                }
            }
        }

        var kopfFuss = ermittleKopfUndFusszeile(sheet, doc);
        return new TabelleModel(
                numZeilen, numSpalten,
                rohGitterZuListe(gitterRaw, numZeilen),
                zellenMap,
                spaltenBreiten,
                ermittleZeilenHoehen(sheet, bereich, numZeilen),
                bereich.StartRow,
                bereich.StartColumn,
                ermittleKopfZeilenAnzahl(sheet, bereich),
                kopfFuss[0], kopfFuss[1], kopfFuss[2],
                kopfFuss[3], kopfFuss[4], kopfFuss[5]);
    }

    /**
     * Zählt die sichtbaren Spalten einer Verbundzelle. Ausgeblendete Spalten (Breite 0) lassen alle
     * Renderer weg; ein {@code colspan} über sie hinweg würde die Zelle sonst über zu viele sichtbare
     * Spalten strecken (z.B. ausgeblendete dritte Spielerspalte bei Doublette: „Mannschaft A“ ragte in
     * Mannschaft B hinein).
     *
     * @param spaltenBreiten Breiten je Spalte relativ zum Bereich, 0 = ausgeblendet
     * @param ersteSpalte    erste Spalte der Verbundzelle relativ zum Bereich
     * @param colspan        Anzahl Spalten der Verbundzelle inklusive ausgeblendeter
     * @return mindestens 1
     */
    static int sichtbareSpalten(Map<Integer, Integer> spaltenBreiten, int ersteSpalte, int colspan) {
        int sichtbar = 0;
        for (int c = ersteSpalte; c < ersteSpalte + colspan; c++) {
            Integer breite = spaltenBreiten.get(c);
            if (breite == null || breite != 0) {
                sichtbar++;
            }
        }
        return Math.max(1, sichtbar);
    }

    /**
     * Ermittelt die Anzahl der Kopfzeilen im gerenderten Bereich aus den Wiederholungszeilen
     * des LibreOffice-Druckbereichs ({@code XPrintAreas.getPrintTitleRows()}).
     * <p>
     * Kopfzeilen sind die Zeilen, die beim Drucken auf jeder Seite oben wiederholt werden.
     * Sie beginnen üblicherweise am Anfang des Druckbereichs.
     *
     * @param sheet   das Sheet, aus dem die Wiederholungszeilen gelesen werden
     * @param bereich der Druckbereich, dessen Startzeile als Referenz dient
     * @return Anzahl der Kopfzeilen (0 wenn nicht definiert oder nicht am Bereichsanfang)
     */
    private int ermittleKopfZeilenAnzahl(XSpreadsheet sheet, CellRangeAddress bereich) {
        try {
            XPrintAreas printAreas = Lo.qi(XPrintAreas.class, sheet);
            if (printAreas == null || !printAreas.getPrintTitleRows()) {
                return 0;
            }
            CellRangeAddress titelZeilen = printAreas.getTitleRows();
            if (titelZeilen == null || titelZeilen.StartRow < 0 || titelZeilen.EndRow < titelZeilen.StartRow) {
                return 0;
            }
            // Nur Zeilen, die am Anfang des Druckbereichs liegen, sind Kopfzeilen
            if (titelZeilen.StartRow > bereich.StartRow) {
                return 0;
            }
            int anzahl = titelZeilen.EndRow - bereich.StartRow + 1;
            return Math.max(0, Math.min(anzahl, bereich.EndRow - bereich.StartRow + 1));
        } catch (Exception e) {
            logger.debug("Kopfzeilen-Anzahl nicht ermittelbar", e);
            return 0;
        }
    }

    /**
     * Liest Kopf- und Fußzeile (je links/mitte/rechts) aus dem PageStyle des Sheets.
     * <p>
     * Gibt ein Array der Länge 6 zurück:
     * [kopfLinks, kopfMitte, kopfRechts, fussLinks, fussMitte, fussRechts].
     * Nicht aktivierte oder leere Bereiche werden als leerer String zurückgegeben.
     * Wichtig: niemals {@code null}, damit das Frontend beim Löschen einer Zeile
     * den geleerten Wert übernimmt statt am alten Wert hängen zu bleiben
     * (Gson serialisiert {@code null}-Felder nicht, das Frontend würde den fehlenden Schlüssel
     * als „unverändert" interpretieren).
     * <p>
     * Kopfzeile und Fußzeile links/mitte werden aus der rohen Konfigurations-Property
     * (dem {@code {TOKEN}}-Text, wie ihn {@code HeaderFooterConfigProperty} speichert) gelesen
     * und über {@link HeaderFooterTokenResolver} mit echten Live-Werten aufgelöst –
     * <strong>nicht</strong> über {@code XHeaderFooterContent.getString()}: Dieser liefert bei
     * enthaltenen UNO-Textfeldern (Datum, Seite, Tabellenname, ...) nur LO-interne Dummy-Werte
     * ("???"/"1"/"99"), solange kein echter Druckvorgang läuft (siehe
     * {@code ScHeaderFooterTextObj::FillDummyFieldData}). Fußzeile rechts ist kein
     * Konfigurations-Wert (fest codierter PTM-Branding-Text ohne Platzhalter) und wird daher
     * weiterhin direkt aus dem PageStyle gelesen.
     */
    private String[] ermittleKopfUndFusszeile(XSpreadsheet sheet, XSpreadsheetDocument doc) {
        var ergebnis = new String[6];
        Arrays.fill(ergebnis, "");
        try {
            var sheetProps = Lo.qi(XPropertySet.class, sheet);
            if (sheetProps == null || doc == null) {
                return ergebnis;
            }
            var styleNameObj = sheetProps.getPropertyValue("PageStyle");
            if (!(styleNameObj instanceof String styleName) || styleName.isBlank()) {
                return ergebnis;
            }
            var familienSupplier = Lo.qi(XStyleFamiliesSupplier.class, doc);
            if (familienSupplier == null) {
                return ergebnis;
            }
            XNameAccess familienNA = familienSupplier.getStyleFamilies();
            var pageStylesObj = familienNA.getByName("PageStyles");
            var pageStylesNA = Lo.qi(XNameAccess.class, pageStylesObj);
            if (pageStylesNA == null || !pageStylesNA.hasByName(styleName)) {
                return ergebnis;
            }
            var styleProps = Lo.qi(XPropertySet.class, pageStylesNA.getByName(styleName));
            if (styleProps == null) {
                return ergebnis;
            }

            String tabellenName = ermittleTabellenName(sheet);
            String dateiname = ermittleDateiname(doc);
            DocumentPropertiesHelper docPropHelper = new DocumentPropertiesHelper(doc);

            var headerIsOnObj = styleProps.getPropertyValue(PageProperties.HEADER_IS_ON);
            if (Boolean.TRUE.equals(headerIsOnObj)) {
                ergebnis[0] = leseUndAufloesen(docPropHelper, KONFIG_PROP_KOPF_ZEILE_LINKS, tabellenName, dateiname);
                ergebnis[1] = leseUndAufloesen(docPropHelper, KONFIG_PROP_KOPF_ZEILE_MITTE, tabellenName, dateiname);
                ergebnis[2] = leseUndAufloesen(docPropHelper, KONFIG_PROP_KOPF_ZEILE_RECHTS, tabellenName, dateiname);
            }
            var footerIsOnObj = styleProps.getPropertyValue(PageProperties.FOOTER_IS_ON);
            if (Boolean.TRUE.equals(footerIsOnObj)) {
                ergebnis[3] = leseUndAufloesen(docPropHelper, BasePropertiesSpalte.KONFIG_PROP_FUSSZEILE_LINKS, tabellenName, dateiname);
                ergebnis[4] = leseUndAufloesen(docPropHelper, BasePropertiesSpalte.KONFIG_PROP_FUSSZEILE_MITTE, tabellenName, dateiname);

                var footerProp = styleProps.getPropertyValue(PageProperties.RIGHTPAGE_FOOTER_CONTENT);
                var footerContent = Lo.qi(XHeaderFooterContent.class, footerProp);
                if (footerContent != null) {
                    ergebnis[5] = leseText(footerContent.getRightText());
                }
            }
        } catch (Exception e) {
            logger.debug("Kopf-/Fußzeile nicht ermittelbar", e);
        }
        return ergebnis;
    }

    private String leseUndAufloesen(DocumentPropertiesHelper docPropHelper, String propName, String tabellenName, String dateiname) {
        String rohtext = docPropHelper.getStringProperty(propName, "");
        String aufgeloest = HeaderFooterTokenResolver.resolve(rohtext, tabellenName, dateiname);
        return (aufgeloest == null || aufgeloest.isBlank()) ? "" : aufgeloest;
    }

    private String ermittleTabellenName(XSpreadsheet sheet) {
        var named = Lo.qi(com.sun.star.container.XNamed.class, sheet);
        return named != null ? named.getName() : "";
    }

    private String ermittleDateiname(XSpreadsheetDocument doc) {
        var model = Lo.qi(com.sun.star.frame.XModel.class, doc);
        String url = model != null ? model.getURL() : null;
        return (url == null || url.isBlank()) ? "" : FilenameUtils.getName(url);
    }

    private String leseText(com.sun.star.text.XText text) {
        if (text == null) {
            return "";
        }
        var inhalt = text.getString();
        return (inhalt == null || inhalt.isBlank()) ? "" : inhalt;
    }

    /**
     * Extrahiert den anzuzeigenden Wert einer Zelle.
     * <p>
     * Textinhalt wird direkt übernommen. Für VALUE- und FORMULA-Zellen liefert
     * {@code getString()} den formatierten Anzeigewert universell (Datum, Uhrzeit,
     * Prozent, Währung, Text-Formelergebnis); nur als Rückfall wird die rohe Zahl übernommen.
     */
    private String extrahiereZellwert(XCell cell) {
        try {
            CellContentType type = cell.getType();

            if (CellContentType.TEXT.equals(type)) {
                XText txt = Lo.qi(XText.class, cell);
                String text = (txt != null) ? txt.getString() : "";
                if (text.startsWith(INTERN_METADATEN_PRAEFIX)) {
                    return null;
                }
                return text;
            }

            if (CellContentType.VALUE.equals(type)) {
                // getString() liefert den formatierten Anzeigewert für alle Formate:
                // Datum, Uhrzeit, Prozent, Währung, benutzerdefiniert.
                XText txt = Lo.qi(XText.class, cell);
                String anzeige = (txt != null) ? txt.getString() : "";
                if (!anzeige.isEmpty()) {
                    return anzeige;
                }
                double wert = cell.getValue();
                if (Double.isNaN(wert) || Double.isInfinite(wert)) {
                    return null;
                }
                if (Double.compare(wert, Math.rint(wert)) == 0) {
                    return String.valueOf((long) wert);
                }
                return String.valueOf(wert);
            }

            if (CellContentType.FORMULA.equals(type)) {
                // getString() liefert den formatierten Anzeigewert universell:
                // "" bei leerem Text-Ergebnis, "0" bei numerischer Null,
                // formatierten Text für Datum/Uhrzeit und sonstige Zahlenformate,
                // den eigentlichen Text für String-Ergebnisse (z.B. Spielernamen).
                XText txt = Lo.qi(XText.class, cell);
                String anzeige = (txt != null) ? txt.getString() : "";
                if (!anzeige.isEmpty()) {
                    return anzeige;
                }
                // getString() = "": leeres Text-Formelergebnis oder numerisch 0 ohne Anzeige
                double wert = cell.getValue();
                if (Double.isNaN(wert) || Double.isInfinite(wert)) {
                    return null;
                }
                if (Double.compare(Math.abs(wert), 0.0d) == 0) {
                    return null;
                }
                if (Double.compare(wert, Math.rint(wert)) == 0) {
                    return String.valueOf((long) wert);
                }
                return String.valueOf(wert);
            }

            return null;

        } catch (Exception e) {
            logger.debug("Zellwert Fehler", e);
            return null;
        }
    }

    /**
     * Markiert alle Slave-Positionen einer Merge-Gruppe als {@code null} im Gitter.
     * Die Master-Position selbst wird nicht berührt.
     */
    private void markiereSlaves(String[][] gitter, int masterR, int masterC,
            int rowspan, int colspan, int numZeilen, int numSpalten) {
        for (int mr = masterR; mr < masterR + rowspan && mr < numZeilen; mr++) {
            for (int mc = masterC; mc < masterC + colspan && mc < numSpalten; mc++) {
                if (mr != masterR || mc != masterC) {
                    gitter[mr][mc] = null; // Slave
                }
            }
        }
    }

    private StyleModel extrahiereStil(XPropertySet props, int colspan, int rowspan) {
        boolean fett = false;
        boolean kursiv = false;
        String hintergrundfarbe = null;
        String schriftfarbe = null;
        String ausrichtung = "left";
        String vertikaleAusrichtung = "top";
        int rotationGrad = 0;
        boolean zeilenumbruch = false;
        String schriftart = null;
        float schriftgroesse = 0f;
        String linienOben = null;
        String linienUnten = null;
        String linienLinks = null;
        String linienRechts = null;

        // Jede Eigenschaftsgruppe wird separat abgefangen, damit ein Fehler in einer Gruppe
        // die anderen nicht abbricht und der Browser maximal viele Stilinfos erhält.

        try {
            // Schrifteigenschaften
            Object fontWeightObj = props.getPropertyValue("CharWeight");
            fett = fontWeightObj instanceof Float fw && fw >= FontWeight.BOLD;

            Object fontSlantObj = props.getPropertyValue("CharPosture");
            kursiv = fontSlantObj instanceof FontSlant slant && slant == FontSlant.ITALIC;

            Object fontNameObj = props.getPropertyValue("CharFontName");
            if (fontNameObj instanceof String fn && !fn.isBlank()) {
                schriftart = fn;
            }

            Object heightObj = props.getPropertyValue("CharHeight");
            if (heightObj instanceof Number n) {
                schriftgroesse = n.floatValue();
            }
        } catch (Exception e) {
            logger.debug("Schrifteigenschaften nicht ermittelbar", e);
        }

        try {
            // Farben (-1 = automatisch/transparent)
            Object bgObj = props.getPropertyValue("CellBackColor");
            if (bgObj instanceof Integer bg && bg != -1) {
                hintergrundfarbe = String.format("#%06X", 0xFFFFFF & bg);
            }

            Object ccObj = props.getPropertyValue("CharColor");
            if (ccObj instanceof Integer cc && cc != -1) {
                schriftfarbe = String.format("#%06X", 0xFFFFFF & cc);
            }
        } catch (Exception e) {
            logger.debug("Farb-Eigenschaften nicht ermittelbar", e);
        }

        try {
            // Ausrichtung und Layout
            // CellHoriJustify ist kein Java-Enum → equals-Vergleich
            Object hJustObj = props.getPropertyValue("HoriJustify");
            if (hJustObj instanceof CellHoriJustify hJust) {
                if (CellHoriJustify.CENTER.equals(hJust)) {
                    ausrichtung = "center";
                } else if (CellHoriJustify.RIGHT.equals(hJust)) {
                    ausrichtung = "right";
                } else if (CellHoriJustify.BLOCK.equals(hJust)) {
                    ausrichtung = "justify";
                } else {
                    ausrichtung = "left";
                }
            }

            // CellVertJustify2-Konstante als int
            Object vJustObj = props.getPropertyValue("VertJustify");
            if (vJustObj instanceof Integer vJust) {
                vertikaleAusrichtung = switch (vJust) {
                    case 2 -> "middle"; // CENTER
                    case 3, 4 -> "bottom"; // BOTTOM, BLOCK
                    default -> "top";
                };
            }

            // Textrotation (1/100 Grad → Grad)
            Object rotObj = props.getPropertyValue("RotateAngle");
            if (rotObj instanceof Integer winkel) {
                rotationGrad = winkel / 100;
            }

            Object wrapObj = props.getPropertyValue(ICommonProperties.IS_TEXT_WRAPPED);
            zeilenumbruch = Boolean.TRUE.equals(wrapObj);
        } catch (Exception e) {
            logger.debug("Ausrichtungs-Eigenschaften nicht ermittelbar", e);
        }

        try {
            // Rahmenlinien (TableBorder2)
            Object borderObj = props.getPropertyValue("TableBorder2");
            if (borderObj instanceof com.sun.star.table.TableBorder2 tb) {
                linienOben   = linienZuCss(tb.TopLine,    tb.IsTopLineValid);
                linienUnten  = linienZuCss(tb.BottomLine, tb.IsBottomLineValid);
                linienLinks  = linienZuCss(tb.LeftLine,   tb.IsLeftLineValid);
                linienRechts = linienZuCss(tb.RightLine,  tb.IsRightLineValid);
            }
        } catch (Exception e) {
            logger.debug("Rahmen-Eigenschaften nicht ermittelbar", e);
        }

        return new StyleModel(fett, kursiv, hintergrundfarbe, schriftfarbe,
                ausrichtung, vertikaleAusrichtung, colspan, rowspan,
                rotationGrad, zeilenumbruch, schriftart, schriftgroesse,
                linienOben, linienUnten, linienLinks, linienRechts);
    }

    private String linienZuCss(com.sun.star.table.BorderLine2 linie, boolean gueltig) {
        if (!gueltig || linie == null || linie.OuterLineWidth == 0) {
            return null;
        }
        String farbe = linie.Color <= 0
                ? "#000000"
                : String.format("#%06X", 0xFFFFFF & linie.Color);

        if (linie.InnerLineWidth > 0
                || linie.LineStyle == com.sun.star.table.BorderLineStyle.DOUBLE) {
            return "3px" + DOUBLE + farbe;
        }
        if (linie.OuterLineWidth >= 75) {
            return "3px" + SOLID + farbe;
        }
        if (linie.OuterLineWidth >= 50) {
            return "2px" + SOLID + farbe;
        }
        return "1px" + SOLID + farbe;
    }

    private Map<Integer, Integer> ermittleSpaltenBreiten(XSpreadsheet sheet,
            CellRangeAddress bereich, int numSpalten) {
        Map<Integer, Integer> breiten = new LinkedHashMap<>();
        try {
            XColumnRowRange colRowRange = Lo.qi(XColumnRowRange.class, sheet);
            XTableColumns columns = colRowRange.getColumns();
            for (int c = 0; c < numSpalten; c++) {
                int absSpalte = bereich.StartColumn + c;
                try {
                    XPropertySet colProps = Lo.qi(XPropertySet.class, columns.getByIndex(absSpalte));
                    Object visObj = colProps.getPropertyValue("IsVisible");
                    if (visObj instanceof Boolean vis && !vis) {
                        // Versteckte Spalte → Width=0, damit das Frontend sie ausblenden kann
                        breiten.put(c, 0);
                        continue;
                    }
                    Object brObj = colProps.getPropertyValue("Width");
                    if (brObj instanceof Integer br) {
                        breiten.put(c, br);
                    }
                } catch (Exception e) {
                    logger.debug("Spaltenbreite für Spalte {} (abs={}) nicht ermittelbar", c, absSpalte, e);
                }
            }
        } catch (Exception e) {
            logger.debug("Spaltenbreiten nicht ermittelbar", e);
        }
        return breiten;
    }

    private Map<Integer, Integer> ermittleZeilenHoehen(XSpreadsheet sheet,
            CellRangeAddress bereich, int numZeilen) {
        Map<Integer, Integer> hoehen = new LinkedHashMap<>();
        try {
            XColumnRowRange colRowRange = Lo.qi(XColumnRowRange.class, sheet);
            XTableRows rows = colRowRange.getRows();
            for (int r = 0; r < numZeilen; r++) {
                try {
                    XPropertySet rowProps = Lo.qi(XPropertySet.class,
                            rows.getByIndex(bereich.StartRow + r));
                    Object hObj = rowProps.getPropertyValue("Height");
                    if (hObj instanceof Integer h) {
                        hoehen.put(r, h);
                    }
                } catch (Exception e) {
                    logger.debug("Zeilenhöhe für Zeile {} nicht ermittelbar", r, e);
                }
            }
        } catch (Exception e) {
            logger.debug("Zeilenhöhen nicht ermittelbar", e);
        }
        return hoehen;
    }

    private CellRangeAddress ermittleDruckbereich(XSpreadsheet sheet) {
        try {
            XPrintAreas printAreas = Lo.qi(XPrintAreas.class, sheet);
            if (printAreas != null) {
                CellRangeAddress[] bereiche = printAreas.getPrintAreas();
                if (bereiche != null && bereiche.length > 0) {
                    return begrenzungsrahmen(bereiche);
                }
            }
        } catch (Exception e) {
            logger.debug("Druckbereich nicht ermittelbar, verwende Used Area", e);
        }
        return ermittleUsedArea(sheet);
    }

    private CellRangeAddress ermittleUsedArea(XSpreadsheet sheet) {
        try {
            XSheetCellCursor cursor = sheet.createCursor();
            var usedCursor = Lo.qi(XUsedAreaCursor.class, cursor);
            usedCursor.gotoStartOfUsedArea(false);
            usedCursor.gotoEndOfUsedArea(true);
            var addrAble = Lo.qi(XCellRangeAddressable.class, cursor);
            return addrAble.getRangeAddress();
        } catch (Exception e) {
            logger.error("Fehler beim Ermitteln des Used-Area", e);
            return null;
        }
    }

    /**
     * Berechnet die kleinste Bounding Box über alle Druckbereiche.
     */
    private CellRangeAddress begrenzungsrahmen(CellRangeAddress[] bereiche) {
        var box = new CellRangeAddress();
        box.Sheet = bereiche[0].Sheet;
        box.StartColumn = bereiche[0].StartColumn;
        box.StartRow = bereiche[0].StartRow;
        box.EndColumn = bereiche[0].EndColumn;
        box.EndRow = bereiche[0].EndRow;
        for (int i = 1; i < bereiche.length; i++) {
            box.StartColumn = Math.min(box.StartColumn, bereiche[i].StartColumn);
            box.StartRow = Math.min(box.StartRow, bereiche[i].StartRow);
            box.EndColumn = Math.max(box.EndColumn, bereiche[i].EndColumn);
            box.EndRow = Math.max(box.EndRow, bereiche[i].EndRow);
        }
        return box;
    }

    private List<List<String>> rohGitterZuListe(String[][] gitterRaw, int numZeilen) {
        List<List<String>> gitter = new ArrayList<>(numZeilen);
        for (String[] zeile : gitterRaw) {
            // Arrays.asList erlaubt null-Elemente (null = Merge-Slave, gewollt)
            gitter.add(Collections.unmodifiableList(Arrays.asList(zeile)));
        }
        return gitter;
    }

    private long toMergeKey(int r, int c) {
        return (((long) r) << 32) | (c & 0xffffffffL);
    }

    private static TabelleModel leeresModell() {
        return new TabelleModel(0, 0, List.of(), Map.of(), Map.of(), Map.of(), 0, 0, 0,
                null, null, null, null, null, null);
    }
}
