/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.sheet.SheetMetadataHelper;

/**
 * Blattschutz ohne Passwort für Training-Blätter, unabhängig vom Turniermodus: Er soll nur versehentliches
 * Überschreiben verhindern. Welche Zellen editierbar bleiben, steuert der Zellschutz ({@code IsLocked}).
 *
 * <p>Calc lehnt Änderungen an Zellvorlagen ab, solange irgendein Blatt geschützt ist
 * ({@code CellStyleHelper}); jeder Training-Befehl hebt den Schutz deshalb zu Beginn auf und setzt ihn am Ende
 * wieder ({@link AbstractTrainingSheetRunner}).
 */
final class TrainingBlattschutz {

	private static final Logger logger = LogManager.getLogger(TrainingBlattschutz.class);
	private static final String OHNE_PASSWORT = "";

	private TrainingBlattschutz() {
	}

	/** Die geschützten Blätter des Training-Dokuments: „Teilnehmer“ und „Training Auslosung“, soweit vorhanden. */
	static List<XSpreadsheet> blaetter(XSpreadsheetDocument dokument) {
		List<XSpreadsheet> blaetter = new ArrayList<>();
		TrainingTeilnehmerBlatt.finde(dokument).ifPresent(blaetter::add);
		SheetMetadataHelper.findeSheet(dokument, SheetMetadataHelper.SCHLUESSEL_TRAINING_AUSLOSUNG)
				.ifPresent(blaetter::add);
		return blaetter;
	}

	/** Hebt den Schutz aller Training-Blätter auf, z.&nbsp;B. vor Änderungen an Zellvorlagen. */
	static void entsperreAlle(XSpreadsheetDocument dokument) throws GenerateException {
		for (XSpreadsheet blatt : blaetter(dokument)) {
			entsperre(blatt);
		}
	}

	/** Schützt alle Training-Blätter; erneut gesucht, weil ein Befehl Blätter angelegt haben kann. */
	static void schuetzeAlle(XSpreadsheetDocument dokument) {
		blaetter(dokument).forEach(TrainingBlattschutz::schuetze);
	}

	static void schuetze(XSpreadsheet blatt) {
		XProtectable schutz = Lo.qi(XProtectable.class, blatt);
		if (!schutz.isProtected()) {
			schutz.protect(OHNE_PASSWORT);
		}
	}

	static void entsperre(XSpreadsheet blatt) throws GenerateException {
		XProtectable schutz = Lo.qi(XProtectable.class, blatt);
		if (!schutz.isProtected()) {
			return;
		}
		try {
			schutz.unprotect(OHNE_PASSWORT);
		} catch (com.sun.star.lang.IllegalArgumentException e) {
			// Jemand hat den Schutz von Hand mit Passwort gesetzt
			logger.warn("Blattschutz mit Passwort", e);
			throw new GenerateException(
					I18n.get("training.fehler.blattschutz.passwort", Lo.qi(XNamed.class, blatt).getName()), true);
		}
	}
}
