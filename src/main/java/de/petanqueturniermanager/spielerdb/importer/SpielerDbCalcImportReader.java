package de.petanqueturniermanager.spielerdb.importer;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyValue;
import com.sun.star.frame.XComponentLoader;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSpreadsheets;
import com.sun.star.text.XText;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.spielerdb.SpielerDbException;

/**
 * Liest eine ODS-Datei mit den Blättern aus {@code SpielerDbCalcFormat}. <b>Strikt</b>:
 * Blattnamen und Kopfzeile müssen exakt mit dem Export-Schema übereinstimmen —
 * abweichende Strukturen führen zum Abbruch. Die Auswertung der Zeilen übernimmt
 * {@link CalcRohdatenLeser}.
 *
 * <p>Calc-Import ist als experimentell markiert; ODS ist kein robustes
 * Datenaustauschformat (User können Spalten verschieben, Filter setzen,
 * Leerzeilen einfügen). Strikte Validierung schützt vor stillem Datenverlust.
 */
public final class SpielerDbCalcImportReader implements SpielerDbImportReader {

    private static final Logger logger = LogManager.getLogger(SpielerDbCalcImportReader.class);

    /** Maximale Zeilenzahl, die eingelesen wird (Schutz gegen Endlosschleife). */
    private static final int MAX_ZEILEN = 100_000;

    private final XComponentContext xContext;

    public SpielerDbCalcImportReader(XComponentContext xContext) {
        this.xContext = xContext;
    }

    @Override
    public ImportRohdaten read(ImportRequest request) throws SpielerDbException {
        Path datei = request.source();
        if (!Files.isRegularFile(datei)) {
            throw ImportLesefehler.von("ods_fehlt", datei);
        }
        XSpreadsheetDocument doc = oeffneVersteckt(datei);
        try {
            return new CalcRohdatenLeser(new DokumentQuelle(doc.getSheets()), request.entities()).lese();
        } finally {
            OfficeDocumentHelper.closeDoc(doc);
        }
    }

    private XSpreadsheetDocument oeffneVersteckt(Path datei) throws SpielerDbException {
        try {
            Object desktop = xContext.getServiceManager().createInstanceWithContext(
                    "com.sun.star.frame.Desktop", xContext);
            XComponentLoader loader = Lo.qi(XComponentLoader.class, desktop);
            String url = datei.toAbsolutePath().toUri().toURL().toExternalForm();
            PropertyValue hidden = new PropertyValue();
            hidden.Name = "Hidden";
            hidden.Value = Boolean.TRUE;
            PropertyValue readonly = new PropertyValue();
            readonly.Name = "ReadOnly";
            readonly.Value = Boolean.TRUE;
            XComponent comp = loader.loadComponentFromURL(url, "_blank", 0,
                    new PropertyValue[] { hidden, readonly });
            XSpreadsheetDocument doc = Lo.qi(XSpreadsheetDocument.class, comp);
            if (doc == null) {
                throw ImportLesefehler.von("ods_kein_calc", datei);
            }
            return doc;
        } catch (com.sun.star.uno.Exception | MalformedURLException e) {
            throw ImportLesefehler.mitUrsache(e, "ods_oeffnen", datei);
        }
    }

    /** Liest die angezeigten Zelltexte der Blätter eines geöffneten Dokuments. */
    private record DokumentQuelle(XSpreadsheets blaetter) implements CalcBlattQuelle {

        @Override
        public boolean hatBlatt(String name) {
            return blaetter.hasByName(name);
        }

        @Override
        public List<List<String>> leseZeilen(String name, int spalten) throws SpielerDbException {
            XSpreadsheet blatt = holeBlatt(name);
            List<List<String>> zeilen = new ArrayList<>();
            for (int zeile = 0; zeile < MAX_ZEILEN; zeile++) {
                List<String> zellen = new ArrayList<>(spalten);
                for (int spalte = 0; spalte < spalten; spalte++) {
                    zellen.add(leseText(blatt, spalte, zeile));
                }
                if (zeile > 0 && zellen.stream().allMatch(String::isBlank)) {
                    break;
                }
                zeilen.add(zellen);
            }
            return zeilen;
        }

        private XSpreadsheet holeBlatt(String name) throws SpielerDbException {
            try {
                XSpreadsheet blatt = Lo.qi(XSpreadsheet.class, blaetter.getByName(name));
                if (blatt == null) {
                    throw ImportLesefehler.von("ods_blatt_unlesbar", name);
                }
                return blatt;
            } catch (com.sun.star.uno.Exception e) {
                throw ImportLesefehler.mitUrsache(e, "ods_blatt_unlesbar", name);
            }
        }

        private static String leseText(XSpreadsheet blatt, int spalte, int zeile) {
            try {
                XText text = Lo.qi(XText.class, blatt.getCellByPosition(spalte, zeile));
                return text == null ? "" : text.getString();
            } catch (com.sun.star.lang.IndexOutOfBoundsException e) {
                logger.debug("Zelle ({}, {}) nicht zugreifbar: {}", spalte, zeile, e.getMessage());
                return "";
            }
        }
    }
}
