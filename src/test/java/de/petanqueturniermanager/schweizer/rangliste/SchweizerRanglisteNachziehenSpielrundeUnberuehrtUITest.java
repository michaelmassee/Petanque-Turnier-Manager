/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.rangliste;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.util.CellProtection;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.schweizer.blattschutz.SchweizerBlattschutzKonfiguration;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;
import de.petanqueturniermanager.toolbar.TurnierModus;

/**
 * Regression: Der Hintergrundlauf, der bei jeder Eingabe die Rangliste für Webserver und PTM-Online nachzieht,
 * entsperrte und sperrte im Turnier-Modus jedes Blatt – auch die Spielrunde, in der gerade getippt wird. LO zeichnet
 * bei jedem protect/unprotect neu, die gerade eingegebene Zelle verschwand dabei kurz. Das Nachziehen darf nur das
 * Blatt entsperren, das es schreibt.
 */
class SchweizerRanglisteNachziehenSpielrundeUnberuehrtUITest extends BaseCalcUITest {

    @AfterEach
    void turnierModusZuruecksetzen() {
        BlattschutzManager.get().entsperren(SchweizerBlattschutzKonfiguration.get(), wkingSpreadsheet);
        TurnierModus.get().setAktivForTest(false);
        BlattschutzManager.get().resetCallCounters();
    }

    @Test
    void ranglisteNachziehen_entsperrtWederSpielrundeNochMeldeliste() throws Exception {
        new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet).doRun();
        var spielrunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
        spielrunde.doRun();
        XSpreadsheet spielrundeSheet = spielrunde.getXSpreadSheet();
        var rangliste = new SchweizerRanglisteSheet(wkingSpreadsheet);
        rangliste.doRun();
        XSpreadsheet ranglisteSheet = rangliste.getXSpreadSheet();
        XSpreadsheet meldelisteSheet = SheetMetadataHelper
                .findeSheet(doc, SheetMetadataHelper.SCHLUESSEL_SCHWEIZER_MELDELISTE).orElseThrow();

        TurnierModus.get().setAktivForTest(true);
        BlattschutzManager.get().schuetzen(SchweizerBlattschutzKonfiguration.get(), wkingSpreadsheet);
        tippeErgebnis(spielrundeSheet, 13, 7);
        BlattschutzManager.get().resetCallCounters();

        try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.SCHWEIZER, wkingSpreadsheet)) {
            new SchweizerRanglisteSheetUpdate(wkingSpreadsheet).doRun();
        }

        assertThat(BlattschutzManager.get().getEntsperrtAnzahl(name(ranglisteSheet)))
                .as("Die Rangliste wird geschrieben und dafür entsperrt").isPositive();
        assertThat(BlattschutzManager.get().getEntsperrtAnzahl(name(spielrundeSheet)))
                .as("Die Spielrunde darf beim Nachziehen nicht entsperrt werden").isZero();
        assertThat(BlattschutzManager.get().getEntsperrtAnzahl(name(meldelisteSheet)))
                .as("Die Meldeliste darf beim Nachziehen nicht entsperrt werden").isZero();
        assertThat(istGeschuetzt(ranglisteSheet)).isTrue();
        assertThat(istGeschuetzt(spielrundeSheet)).isTrue();
        assertThat(istGeschuetzt(meldelisteSheet)).isTrue();
        assertThat(istGesperrt(spielrundeSheet, SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE))
                .as("Ergebniszellen bleiben editierbar").isFalse();
    }

    private void tippeErgebnis(XSpreadsheet spielrundeSheet, int punkteA, int punkteB) throws GenerateException {
        try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.SCHWEIZER, wkingSpreadsheet)) {
            RangeHelper.from(spielrundeSheet, doc, RangePosition.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE,
                    SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE,
                    SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE))
                    .setDataInRange(new RangeData(new Object[][] { { punkteA, punkteB } }));
        }
    }

    private static String name(XSpreadsheet sheet) {
        return Lo.qi(XNamed.class, sheet).getName();
    }

    private static boolean istGeschuetzt(XSpreadsheet sheet) {
        return Lo.qi(XProtectable.class, sheet).isProtected();
    }

    private static boolean istGesperrt(XSpreadsheet sheet, int spalte) throws Exception {
        XPropertySet props = Lo.qi(XPropertySet.class,
                sheet.getCellByPosition(spalte, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE));
        return ((CellProtection) props.getPropertyValue("CellProtection")).IsLocked;
    }
}
