package de.petanqueturniermanager.spielerdb.export;

import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.awt.FontWeight;
import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.frame.XComponentLoader;
import com.sun.star.frame.XStorable;
import com.sun.star.io.IOException;
import com.sun.star.lang.Locale;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSpreadsheets;
import com.sun.star.table.XCellRange;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.NumberFormat;
import com.sun.star.util.XNumberFormatTypes;
import com.sun.star.util.XNumberFormatsSupplier;

import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.spielerdb.LabelDatensatz;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat.Blatt;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;

/**
 * Schreibt einen Calc-Export in eine ODS-Datei. Erstellt ein verstecktes
 * Calc-Dokument, schreibt die Blätter aus {@link SpielerDbCalcFormat} als Block
 * (via {@link RangeHelper}; Vereinslogos fehlen, sie passen nicht in Zellen), formatiert die Header-Zeile fett und speichert das
 * Ergebnis. Es wird kein Frame/Window sichtbar — der Export verändert den
 * UI-Fokus nicht.
 */
public final class SpielerDbCalcExporter implements SpielerDbExporter {

    private static final Logger logger = LogManager.getLogger(SpielerDbCalcExporter.class);

    /** ODS-Filtername für {@code XStorable.storeToURL}. */
    private static final String FILTER_ODS = "calc8";

    private final XComponentContext xContext;

    public SpielerDbCalcExporter(XComponentContext xContext) {
        this.xContext = xContext;
    }

    @Override
    public void export(SpielerDbExportData data, ExportRequest request) throws SpielerDbException {
        XSpreadsheetDocument doc = erstelleVerstecktesCalc();
        if (doc == null) {
            throw new SpielerDbException("Verstecktes Calc-Dokument konnte nicht erstellt werden");
        }
        try {
            schreibeAlleSheets(doc, data, request);
            speichereAls(doc, request.target().toAbsolutePath().toString());
        } finally {
            OfficeDocumentHelper.closeDoc(doc);
        }
    }

    @Nullable
    private XSpreadsheetDocument erstelleVerstecktesCalc() {
        try {
            Object desktop = xContext.getServiceManager().createInstanceWithContext(
                    "com.sun.star.frame.Desktop", xContext);
            XComponentLoader loader = Lo.qi(XComponentLoader.class, desktop);
            // OfficeDocumentHelper.createCalc() setzt intern Hidden=true.
            return OfficeDocumentHelper.from(loader).createCalc();
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Calc-Dokument-Erzeugung fehlgeschlagen", e);
            return null;
        }
    }

    private void schreibeAlleSheets(XSpreadsheetDocument doc, SpielerDbExportData data,
            ExportRequest request) throws SpielerDbException {
        XSpreadsheets sheets = doc.getSheets();
        List<String> geschriebeneSheetNamen = new ArrayList<>();

        EnumSet<ExportEntity> umfang = request.entities();
        boolean mitSpielern = umfang.contains(ExportEntity.SPIELER);
        boolean mitVereinen = umfang.contains(ExportEntity.VEREINE);
        boolean mitLabels = umfang.contains(ExportEntity.LABELS);

        if (mitSpielern) {
            geschriebeneSheetNamen.add(schreibeSpieler(doc, sheets, data, mitVereinen));
        }
        if (mitVereinen) {
            Map<Integer, String> vereinNamen = vereinNamen(data);
            geschriebeneSheetNamen.add(schreibeVereine(doc, sheets, data));
            geschriebeneSheetNamen.add(schreibeMannschaften(doc, sheets, data, vereinNamen));
            if (ExportEntity.mitVereinsdaten(umfang)) {
                geschriebeneSheetNamen.add(schreibeVereinsdaten(doc, sheets, data, vereinNamen));
            }
        }
        if (mitLabels) {
            geschriebeneSheetNamen.add(schreibeLabels(doc, sheets, data));
        }
        if (mitSpielern && mitLabels) {
            geschriebeneSheetNamen.add(schreibeSpielerLabels(doc, sheets, data));
        }

        if (geschriebeneSheetNamen.isEmpty()) {
            throw new SpielerDbException("Keine Entities im Scope — Export würde leeres Dokument erzeugen");
        }
        entferneStandardSheet(sheets, geschriebeneSheetNamen);
    }

    private static String schreibeSpieler(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data, boolean mitMannschaft) throws SpielerDbException {
        RangeData zeilen = new RangeData();
        for (SpielerMitVerein s : data.spieler()) {
            RowData zeile = zeilen.addNewRow();
            zeile.newInt(s.nr());
            zeile.newString(s.vorname());
            zeile.newString(s.nachname());
            zahlOderLeer(zeile, s.vereinNr());
            zeile.newString(textOderLeer(s.vereinName()));
            zeile.newString(textOderLeer(s.lizenznr()));
            if (mitMannschaft) {
                zahlOderLeer(zeile, s.mannschaftNr());
                zeile.newString(textOderLeer(s.mannschaftName()));
            }
        }
        return schreibeBlatt(doc, sheets,
                mitMannschaft ? SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT : SpielerDbCalcFormat.SPIELER, zeilen);
    }

    private static String schreibeVereine(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data) throws SpielerDbException {
        RangeData zeilen = new RangeData();
        for (VereinDatensatz v : data.vereine()) {
            RowData zeile = zeilen.addNewRow();
            zahlOderLeer(zeile, v.nr());
            zeile.newString(v.name());
        }
        return schreibeBlatt(doc, sheets, SpielerDbCalcFormat.VEREINE, zeilen);
    }

    private static String schreibeMannschaften(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data, Map<Integer, String> vereinNamen) throws SpielerDbException {
        Map<Integer, String> bahnen = new HashMap<>();
        data.vereinsdaten().mannschaftsBahnen().forEach(b -> bahnen.put(b.mannschaftNr(), b.bahnen()));
        RangeData zeilen = new RangeData();
        for (VereinsmannschaftDatensatz m : data.mannschaften()) {
            RowData zeile = zeilen.addNewRow();
            zahlOderLeer(zeile, m.nr());
            zeile.newString(m.name());
            zeile.newInt(m.vereinNr());
            zeile.newString(textOderLeer(vereinNamen.get(m.vereinNr())));
            zeile.newString(textOderLeer(bahnen.get(m.nr())));
        }
        String name = schreibeBlatt(doc, sheets, SpielerDbCalcFormat.MANNSCHAFTEN, zeilen);
        formatiereAlsText(doc, sheets, SpielerDbCalcFormat.MANNSCHAFTEN, "lieblingsbahnen");
        return name;
    }

    private static String schreibeVereinsdaten(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data, Map<Integer, String> vereinNamen) throws SpielerDbException {
        RangeData zeilen = new RangeData();
        for (VereinDatenRepository.Eintrag eintrag : data.vereinsdaten().daten()) {
            VereinDaten d = eintrag.daten();
            RowData zeile = zeilen.addNewRow();
            zeile.newInt(eintrag.vereinNr());
            zeile.newString(textOderLeer(vereinNamen.get(eintrag.vereinNr())));
            zeile.newString(d.kuerzel());
            zeile.newString(d.farbe() == null ? "" : "#%06X".formatted(d.farbe() & 0xFFFFFF));
            zeile.newString(d.ansprechpartner());
            zeile.newString(d.email());
            zeile.newString(d.telefon());
            zeile.newString(d.webseite());
            zeile.newString(d.strasse());
            zeile.newString(d.plz());
            zeile.newString(d.ort());
            zahlOderLeer(zeile, eintrag.bahnen().istAngegeben() ? eintrag.bahnen().anzahl() : null);
            zeile.newString(eintrag.bahnen().gesperrte());
        }
        String name = schreibeBlatt(doc, sheets, SpielerDbCalcFormat.VEREINSDATEN, zeilen);
        formatiereAlsText(doc, sheets, SpielerDbCalcFormat.VEREINSDATEN, "telefon", "plz", "gesperrteBahnen");
        return name;
    }

    private static String schreibeLabels(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data) throws SpielerDbException {
        RangeData zeilen = new RangeData();
        for (LabelDatensatz l : data.labels()) {
            RowData zeile = zeilen.addNewRow();
            zahlOderLeer(zeile, l.nr());
            zeile.newString(l.name());
        }
        return schreibeBlatt(doc, sheets, SpielerDbCalcFormat.LABELS, zeilen);
    }

    private static String schreibeSpielerLabels(XSpreadsheetDocument doc, XSpreadsheets sheets,
            SpielerDbExportData data) throws SpielerDbException {
        RangeData zeilen = new RangeData();
        for (SpielerLabelZuordnung z : data.spielerLabels()) {
            RowData zeile = zeilen.addNewRow();
            zeile.newInt(z.spielerNr());
            zeile.newInt(z.labelNr());
        }
        return schreibeBlatt(doc, sheets, SpielerDbCalcFormat.SPIELER_LABELS, zeilen);
    }

    private static Map<Integer, String> vereinNamen(SpielerDbExportData data) {
        Map<Integer, String> namen = new HashMap<>();
        data.vereine().forEach(v -> namen.put(v.nr(), v.name()));
        return namen;
    }

    private static void zahlOderLeer(RowData zeile, @Nullable Integer zahl) {
        if (zahl == null) {
            zeile.newEmpty();
        } else {
            zeile.newInt(zahl);
        }
    }

    private static String textOderLeer(@Nullable String text) {
        return text == null ? "" : text;
    }

    /** Legt das Blatt mit Kopfzeile und Datenzeilen an und liefert seinen Namen. */
    private static String schreibeBlatt(XSpreadsheetDocument doc, XSpreadsheets sheets, Blatt blatt,
            RangeData datenZeilen) throws SpielerDbException {
        XSpreadsheet sheet = sheetAnlegen(sheets, blatt.name());
        RangeData block = new RangeData();
        block.add(new RowData(blatt.spalten().toArray()));
        block.addAll(datenZeilen);
        schreibeBlock(doc, sheet, block, blatt.spalten().size());
        return blatt.name();
    }

    /**
     * Textformat für ganze Spalten, damit Calc von Hand ergänzte Angaben wie „1-3“, „4,5“ oder „06621“ nicht als Datum
     * oder Zahl deutet.
     */
    private static void formatiereAlsText(XSpreadsheetDocument doc, XSpreadsheets sheets, Blatt blatt,
            String... spalten) {
        try {
            XNumberFormatTypes formate = Lo.qi(XNumberFormatTypes.class,
                    Lo.qi(XNumberFormatsSupplier.class, doc).getNumberFormats());
            int textFormat = formate.getStandardFormat(NumberFormat.TEXT, new Locale());
            XColumnRowRange bereich = Lo.qi(XColumnRowRange.class, sheets.getByName(blatt.name()));
            for (String spalte : spalten) {
                Object spaltenBereich = bereich.getColumns().getByIndex(blatt.spalte(spalte));
                Lo.qi(XPropertySet.class, spaltenBereich).setPropertyValue("NumberFormat", textFormat);
            }
        } catch (com.sun.star.uno.Exception e) {
            // Formatierung ist Polish — Export bleibt nutzbar, also nur loggen.
            logger.warn("Textformat im Blatt {} konnte nicht gesetzt werden", blatt.name(), e);
        }
    }

    private static XSpreadsheet sheetAnlegen(XSpreadsheets sheets, String name)
            throws SpielerDbException {
        try {
            short pos = (short) Lo.qi(XIndexAccess.class, sheets).getCount();
            sheets.insertNewByName(name, pos);
            return Lo.qi(XSpreadsheet.class, sheets.getByName(name));
        } catch (com.sun.star.uno.Exception e) {
            throw new SpielerDbException("Sheet '" + name + "' konnte nicht angelegt werden", e);
        }
    }

    private static void schreibeBlock(XSpreadsheetDocument doc, XSpreadsheet sheet,
            RangeData rd, int spalten) throws SpielerDbException {
        if (rd.isEmpty()) {
            return;
        }
        int letzteZeile = rd.size() - 1;
        RangePosition pos = RangePosition.from(0, 0, spalten - 1, letzteZeile);
        try {
            RangeHelper.from(sheet, doc, pos).setDataInRange(rd);
        } catch (GenerateException e) {
            throw new SpielerDbException("Block-Schreibvorgang fehlgeschlagen", e);
        }
        macheKopfZeileFett(sheet, spalten);
    }

    private static void macheKopfZeileFett(XSpreadsheet sheet, int spalten) {
        try {
            XCellRange header = sheet.getCellRangeByPosition(0, 0, spalten - 1, 0);
            XPropertySet props = Lo.qi(XPropertySet.class, header);
            props.setPropertyValue("CharWeight", FontWeight.BOLD);
        } catch (com.sun.star.uno.Exception e) {
            // Formatierung ist Polish — Export bleibt nutzbar, also nur loggen.
            logger.warn("Header-Formatierung fehlgeschlagen: {}", e.getMessage());
        }
    }

    /**
     * Entfernt das von Calc beim {@code createCalc()} angelegte Default-Sheet
     * (Locale-abhängig „Sheet1"/„Tabelle1"/…), wenn es nicht zu den selbst
     * geschriebenen Sheets gehört.
     */
    private static void entferneStandardSheet(XSpreadsheets sheets,
            List<String> geschriebene) {
        try {
            XIndexAccess idx = Lo.qi(XIndexAccess.class, sheets);
            int anz = idx.getCount();
            for (int i = 0; i < anz; i++) {
                XSpreadsheet sh = Lo.qi(XSpreadsheet.class, idx.getByIndex(i));
                if (sh == null) {
                    continue;
                }
                String name = Lo.qi(com.sun.star.container.XNamed.class, sh).getName();
                if (!geschriebene.contains(name)) {
                    sheets.removeByName(name);
                    return;
                }
            }
        } catch (com.sun.star.uno.Exception e) {
            // Default-Sheet bleibt drin — Export funktioniert trotzdem.
            logger.warn("Default-Sheet konnte nicht entfernt werden: {}", e.getMessage());
        }
    }

    private static void speichereAls(XSpreadsheetDocument doc, String absoluterPfad)
            throws SpielerDbException {
        XStorable storable = Lo.qi(XStorable.class, doc);
        if (storable == null) {
            throw new SpielerDbException("XStorable nicht verfügbar");
        }
        PropertyValue[] props = {
                propertyValue("FilterName", FILTER_ODS),
                propertyValue("Overwrite", Boolean.TRUE)
        };
        try {
            String url = pfadAlsUrl(absoluterPfad);
            storable.storeToURL(url, props);
        } catch (IOException | MalformedURLException e) {
            throw new SpielerDbException("Calc-Export-Speichern fehlgeschlagen: " + absoluterPfad, e);
        }
    }

    private static String pfadAlsUrl(String absoluterPfad) throws MalformedURLException {
        return java.nio.file.Paths.get(absoluterPfad).toUri().toURL().toExternalForm();
    }

    private static PropertyValue propertyValue(String name, Object value) {
        PropertyValue pv = new PropertyValue();
        pv.Name = name;
        pv.Value = value;
        return pv;
    }
}
