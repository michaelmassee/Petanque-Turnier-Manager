/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.schweizer.blattschutz;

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
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetTestDaten;
import de.petanqueturniermanager.schweizer.rangliste.SchweizerRanglisteSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerAbstractSpielrundeSheet;
import de.petanqueturniermanager.schweizer.spielrunde.SchweizerSpielrundeSheetNaechste;
import de.petanqueturniermanager.toolbar.TurnierModus;

/**
 * Seit dem Entsperren pro Blatt werden am Scope-Ende nur noch berührte und ungeschützte Blätter neu geschützt.
 * Dieser Test sichert ab, dass nach Läufen im Turnier-Modus – einer Strukturänderung (neue Spielrunde) und einem
 * Vollaufbau (Rangliste) – trotzdem jedes Blatt der Konfiguration gesperrt ist und die Ergebniszellen editierbar
 * bleiben.
 */
class SchweizerTurnierModusAlleBlaetterGesperrtUITest extends BaseCalcUITest {

    private static final int MAX_PAARUNGEN = 100;

    @AfterEach
    void turnierModusZuruecksetzen() {
        BlattschutzManager.get().entsperren(SchweizerBlattschutzKonfiguration.get(), wkingSpreadsheet);
        TurnierModus.get().setAktivForTest(false);
    }

    @Test
    void nachSpielrundeUndRanglisteImTurnierModus_sindAlleBlaetterGesperrt() throws Exception {
        new SchweizerMeldeListeSheetTestDaten(wkingSpreadsheet).doRun();
        var ersteRunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
        ersteRunde.doRun();
        trageErgebnisseEin(ersteRunde.getXSpreadSheet());

        TurnierModus.get().setAktivForTest(true);
        BlattschutzManager.get().schuetzen(SchweizerBlattschutzKonfiguration.get(), wkingSpreadsheet);

        var zweiteRunde = new SchweizerSpielrundeSheetNaechste(wkingSpreadsheet);
        try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.SCHWEIZER, wkingSpreadsheet)) {
            zweiteRunde.doRun();
        }
        try (var _ = BlattschutzManager.get().scopeFuer(TurnierSystem.SCHWEIZER, wkingSpreadsheet)) {
            new SchweizerRanglisteSheet(wkingSpreadsheet).doRun();
        }

        var schutzInfos = SchweizerBlattschutzKonfiguration.get().berechneSchutzInfos(wkingSpreadsheet);
        assertThat(schutzInfos).as("Meldeliste, zwei Spielrunden und Rangliste").hasSizeGreaterThanOrEqualTo(4);
        for (var info : schutzInfos) {
            assertThat(istGeschuetzt(info.sheet())).as("Blatt '%s' ist gesperrt", name(info.sheet())).isTrue();
        }
        assertThat(istZelleGesperrt(zweiteRunde.getXSpreadSheet(), SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE))
                .as("Ergebniszellen der neuen Spielrunde bleiben editierbar").isFalse();
    }

    /** Trägt für jede Paarung 13:7 ein; Freilos-Zeilen (Team B leer) behalten ihren Inhalt. */
    private void trageErgebnisseEin(XSpreadsheet sheet) throws GenerateException {
        var gelesen = RangeHelper.from(sheet, doc, RangePosition.from(SchweizerAbstractSpielrundeSheet.TEAM_A_SPALTE,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + MAX_PAARUNGEN - 1)).getDataFromRange();
        var ergebnisse = new RangeData();
        for (var zeile : gelesen) {
            if (zeile.get(0).getStringVal().isEmpty()) {
                break;
            }
            boolean freilos = zeile.get(1).getStringVal().isEmpty();
            ergebnisse.add(freilos ? new RowData(new Object[] { zeile.get(2).getData(), zeile.get(3).getData() })
                    : new RowData(13, 7));
        }
        assertThat(ergebnisse).as("Runde 1 hat Paarungen").isNotEmpty();
        RangeHelper.from(sheet, doc, RangePosition.from(SchweizerAbstractSpielrundeSheet.ERG_TEAM_A_SPALTE,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE, SchweizerAbstractSpielrundeSheet.ERG_TEAM_B_SPALTE,
                SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE + ergebnisse.size() - 1))
                .setDataInRange(ergebnisse);
    }

    private static String name(XSpreadsheet sheet) {
        return Lo.qi(XNamed.class, sheet).getName();
    }

    private static boolean istGeschuetzt(XSpreadsheet sheet) {
        return Lo.qi(XProtectable.class, sheet).isProtected();
    }

    private static boolean istZelleGesperrt(XSpreadsheet sheet, int spalte) throws Exception {
        XPropertySet props = Lo.qi(XPropertySet.class,
                sheet.getCellByPosition(spalte, SchweizerAbstractSpielrundeSheet.ERSTE_DATEN_ZEILE));
        return ((CellProtection) props.getPropertyValue("CellProtection")).IsLocked;
    }
}
