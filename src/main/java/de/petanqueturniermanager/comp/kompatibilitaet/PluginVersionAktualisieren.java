/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import de.petanqueturniermanager.SheetRunner;
import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.DocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;

/**
 * Menüpunkt „Update Dokument Plugin-Version“: Läuft als {@link SheetRunner}, damit
 * {@link DokumentKompatibilitaet#stelleAktualisierbarSicher} offene Migrationsschritte zuerst ausführt. Erst danach
 * wird die Plugin-Version ins Dokument geschrieben – ein direkter Versionssprung ließe die Migration für immer aus.
 * Ein zu altes Dokument bricht wie jeder andere Lauf mit Hinweis ab.
 */
public class PluginVersionAktualisieren extends SheetRunner {

	public PluginVersionAktualisieren(WorkingSpreadsheet workingSpreadsheet, TurnierSystem turnierSystem) {
		super(workingSpreadsheet, turnierSystem, "PluginVersionAktualisieren");
	}

	@Override
	protected IKonfigurationSheet getKonfigurationSheet() {
		return null;
	}

	/** Ändert keine Blätter; die Migrationsschritte sichern den Blattschutz selbst ab. */
	@Override
	protected boolean isBlattschutzScopeBeforeDoRun() {
		return false;
	}

	@Override
	protected void doRun() throws GenerateException {
		DocumentHelper.setDocErstelltMitVersion(getWorkingSpreadsheet());
	}
}
