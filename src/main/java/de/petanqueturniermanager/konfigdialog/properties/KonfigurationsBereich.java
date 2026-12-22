package de.petanqueturniermanager.konfigdialog.properties;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Comparator;
import java.util.function.Predicate;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;

/**
 * Ein Bereich im gemeinsamen Konfigurationsfenster ({@link KonfigurationsDialog}): legt fest, welche Properties dazu
 * gehören und in welcher Reihenfolge sie stehen. Jeder Menü-Einstieg öffnet das Fenster mit seinem Bereich vorausgewählt.
 */
abstract class KonfigurationsBereich {

    final WorkingSpreadsheet currentSpreadsheet;

    KonfigurationsBereich(WorkingSpreadsheet currentSpreadsheet) {
        this.currentSpreadsheet = checkNotNull(currentSpreadsheet);
    }

    /** Öffnet das Konfigurationsfenster mit diesem Bereich vorausgewählt; ohne Turnier nur ein Hinweis. */
    public final void oeffneDialog() throws com.sun.star.uno.Exception {
        if (new DocumentPropertiesHelper(currentSpreadsheet).getTurnierSystemAusDocument() == TurnierSystem.KEIN) {
            MessageBox.from(currentSpreadsheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
                    .caption(I18n.get("msg.caption.kein.turnier"))
                    .message(I18n.get("msg.text.kein.turnier")).show();
            return;
        }
        ProcessBox.from().hide();
        new KonfigurationsDialog(currentSpreadsheet, getClass()).zeige();
    }

    protected abstract String getTitle();

    protected abstract Predicate<ConfigProperty<?>> getKonfigFieldFilter();

    protected Comparator<ConfigProperty<?>> getKonfigFieldComparator() {
        return null;
    }
}
