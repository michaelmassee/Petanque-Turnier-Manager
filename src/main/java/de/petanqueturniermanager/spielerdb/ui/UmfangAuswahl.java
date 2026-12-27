package de.petanqueturniermanager.spielerdb.ui;

import java.util.EnumSet;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;

/**
 * Häkchen „Umfang“ im Export- und Importdialog der Spieler-DB. Vereinsdaten sind nur zusammen mit den Vereinen wählbar.
 * Die flache CSV enthält nur Spieler mit Vereinsnamen, das SQLite-Backup immer alles; die Häkchen ohne Wirkung sind dann
 * deaktiviert, damit der Anwender die Einschränkung sieht.
 */
final class UmfangAuswahl {

    private static final String CB_SPIELER = "cbSpieler";
    private static final String CB_VEREINE = "cbVereine";
    private static final String CB_VEREINSDATEN = "cbVereinsdaten";
    private static final String CB_LABELS = "cbLabels";

    private static final int ZEILENHOEHE = 14;
    private static final int BREITE = 280;
    private static final int EINZUG = 10;

    private final UnoControlsHelper controls;
    private SpielerDbDateiFormat format = SpielerDbDateiFormat.CSV;

    /** Legt die Häkchen ab der Position {@code x}/{@code y} untereinander an, alle angekreuzt. */
    UmfangAuswahl(UnoControlsHelper controls, int x, int y) throws com.sun.star.uno.Exception {
        this.controls = controls;
        haekchen(CB_SPIELER, "spieler", x, y);
        haekchen(CB_VEREINE, "vereine", x, y + ZEILENHOEHE);
        haekchen(CB_VEREINSDATEN, "vereinsdaten", x + EINZUG, y + 2 * ZEILENHOEHE);
        haekchen(CB_LABELS, "labels", x, y + 3 * ZEILENHOEHE);
        controls.registriereCheckBoxListener(CB_VEREINE, this::aktualisiereAktivierung);
    }

    private void haekchen(String name, String schluessel, int x, int y) throws com.sun.star.uno.Exception {
        controls.checkBox(name, I18n.get("spielerdb.umfang." + schluessel), x, y, BREITE, 10, true);
    }

    void wendeFormatAn(SpielerDbDateiFormat neuesFormat) {
        format = neuesFormat;
        aktualisiereAktivierung();
    }

    private void aktualisiereAktivierung() {
        boolean waehlbar = format == SpielerDbDateiFormat.JSON || format == SpielerDbDateiFormat.CALC;
        controls.enabled(CB_SPIELER, format != SpielerDbDateiFormat.SQLITE_BACKUP);
        controls.enabled(CB_VEREINE, waehlbar);
        controls.enabled(CB_VEREINSDATEN, waehlbar && controls.istAngekreuzt(CB_VEREINE));
        controls.enabled(CB_LABELS, waehlbar);
    }

    /** Gewählter Umfang; leer beim SQLite-Backup, bei CSV immer nur die Spieler. */
    EnumSet<ExportEntity> umfang() {
        return switch (format) {
            case SQLITE_BACKUP -> EnumSet.noneOf(ExportEntity.class);
            case CSV -> EnumSet.of(ExportEntity.SPIELER);
            case JSON, CALC -> angekreuzte();
        };
    }

    private EnumSet<ExportEntity> angekreuzte() {
        EnumSet<ExportEntity> umfang = EnumSet.noneOf(ExportEntity.class);
        if (controls.istAngekreuzt(CB_SPIELER)) {
            umfang.add(ExportEntity.SPIELER);
        }
        if (controls.istAngekreuzt(CB_VEREINE)) {
            umfang.add(ExportEntity.VEREINE);
            if (controls.istAngekreuzt(CB_VEREINSDATEN)) {
                umfang.add(ExportEntity.VEREINSDATEN);
            }
        }
        if (controls.istAngekreuzt(CB_LABELS)) {
            umfang.add(ExportEntity.LABELS);
        }
        return umfang;
    }
}
