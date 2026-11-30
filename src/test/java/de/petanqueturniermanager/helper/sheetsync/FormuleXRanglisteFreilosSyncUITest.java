/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper.sheetsync;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXPropertiesSpalte;
import de.petanqueturniermanager.formulex.rangliste.FormuleXRanglisteSheet;
import de.petanqueturniermanager.formulex.rangliste.FormuleXRanglisteSheetUpdate;
import de.petanqueturniermanager.formulex.spielrunde.FormuleXTurnierTestDaten;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.random.RandomSource;
import de.petanqueturniermanager.helper.rangliste.SignaturQuellen;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Regression: Die Formule-X-Rangliste rechnet die Freilos-Wertung mit den konfigurierten Freilos-Punkten. Ändern sich
 * diese, muss der automatische Abgleich die Rangliste neu aufbauen – vorher fehlten sie in der Signatur, und die
 * Rangliste blieb bei der alten Wertung stehen.
 */
class FormuleXRanglisteFreilosSyncUITest extends BaseCalcUITest {

    private SheetSyncNachzieher nachzieher;
    private XSpreadsheetDocument xDoc;

    @BeforeEach
    @Override
    public void beforeTest() {
        super.beforeTest();
        RandomSource.setSeed(42L);
        xDoc = wkingSpreadsheet.getWorkingSpreadsheetDocument();
        nachzieher = SheetSyncNachzieher.eigeneRegistry();
        nachzieher.registriere(SheetSyncListener.fuerSchluessel(wkingSpreadsheet.getxContext(),
                SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE, TurnierSystem.FORMULEX,
                SignaturQuellen.formuleXRanglisteSignatur(),
                (ws, ignored) -> new FormuleXRanglisteSheetUpdate(ws)));
    }

    @AfterEach
    public void resetRandom() {
        RandomSource.reset();
    }

    @Test
    void geaenderteFreilosPunkte_ranglisteWirdNeuBerechnet() throws Exception {
        new FormuleXTurnierTestDaten(wkingSpreadsheet).generate();
        docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
                TurnierSystem.FORMULEX.getId());
        // Ausgangslage: Hash passend zum generierten Stand.
        zieheNach();
        assertThat(nachzieher.istVeraltet(xDoc)).as("Nach dem Nachziehen ist nichts veraltet").isFalse();
        int wertungVorher = summeWertung();

        // Freilos 13:0 → 13:7, wie im gemeldeten Fall.
        docPropHelper.setIntProperty(FormuleXPropertiesSpalte.KONFIG_PROP_FREISPIEL_PUNKTE_MINUS, 7);

        assertThat(nachzieher.istVeraltet(xDoc)).as("Geänderte Freilos-Punkte → Rangliste veraltet").isTrue();
        assertThat(zieheNach()).as("Rangliste muss neu aufgebaut werden").isTrue();
        // Freilos-Wertung = Siegaufschlag + Plus + (Plus − Minus): je Freilos 7 weniger, ein Freilos je Runde.
        assertThat(summeWertung()).as("Wertung der Freilos-Teams sinkt um 7 je Freilos")
                .isEqualTo(wertungVorher - 7 * FormuleXTurnierTestDaten.ANZ_RUNDEN);
        assertThat(zieheNach()).as("Zweiter Lauf ohne Änderung baut nichts neu").isFalse();
    }

    // -------------------------------------------------------------------------

    private boolean zieheNach() throws Exception {
        AtomicBoolean nachgezogen = new AtomicBoolean();
        wieImSheetRunner(() -> nachgezogen.set(nachzieher.zieheNach(wkingSpreadsheet, NachziehModus.NUR_VORHANDENE)));
        return nachgezogen.get();
    }

    private int summeWertung() throws GenerateException {
        XSpreadsheet rangliste = SheetMetadataHelper.findeSheet(xDoc, SheetMetadataHelper.SCHLUESSEL_FORMULEX_RANGLISTE)
                .orElseThrow(() -> new AssertionError("Rangliste muss existieren"));
        RangePosition bereich = RangePosition.from(FormuleXRanglisteSheet.TEAM_NR_SPALTE,
                FormuleXRanglisteSheet.ERSTE_DATEN_ZEILE, FormuleXRanglisteSheet.WERTUNG_SPALTE,
                FormuleXRanglisteSheet.ERSTE_DATEN_ZEILE + FormuleXTurnierTestDaten.ANZ_TEAMS - 1);
        int summe = 0;
        for (RowData zeile : RangeHelper.from(rangliste, xDoc, bereich).getDataFromRange()) {
            summe += zeile.get(FormuleXRanglisteSheet.WERTUNG_SPALTE).getIntVal(0);
        }
        return summe;
    }
}
