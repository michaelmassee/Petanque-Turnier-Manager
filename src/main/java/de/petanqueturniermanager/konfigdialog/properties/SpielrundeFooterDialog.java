/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import java.util.function.Predicate;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;

/**
 * @author Michael Massee
 */
public class SpielrundeFooterDialog extends KonfigurationsBereich {

	public SpielrundeFooterDialog(WorkingSpreadsheet currentSpreadsheet) {
		super(currentSpreadsheet);
	}

	@Override
	protected Predicate<ConfigProperty<?>> getKonfigFieldFilter() {
		return konfigprop -> konfigprop.istInDialog(Dialoggruppe.SPIELRUNDE_FOOTER);
	}

	@Override
	protected String getTitle() {
		return I18n.get("dialog.title.spielrunde.footer");
	}
}
