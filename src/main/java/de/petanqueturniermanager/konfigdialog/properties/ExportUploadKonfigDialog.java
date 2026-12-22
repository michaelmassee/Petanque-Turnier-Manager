package de.petanqueturniermanager.konfigdialog.properties;

import java.util.function.Predicate;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;

/**
 * Dialog für Export- und Upload-Einstellungen (Ordner, FTP, SFTP).
 */
public class ExportUploadKonfigDialog extends KonfigurationsBereich {

	public ExportUploadKonfigDialog(WorkingSpreadsheet currentSpreadsheet) {
		super(currentSpreadsheet);
	}

	@Override
	protected Predicate<ConfigProperty<?>> getKonfigFieldFilter() {
		return konfigprop -> konfigprop.istInDialog(Dialoggruppe.EXPORT_UPLOAD);
	}

	@Override
	protected String getTitle() {
		return I18n.get("dialog.title.export.upload.konfiguration");
	}
}
