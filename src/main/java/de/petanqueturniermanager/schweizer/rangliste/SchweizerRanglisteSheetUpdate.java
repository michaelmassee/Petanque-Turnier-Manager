package de.petanqueturniermanager.schweizer.rangliste;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.sheet.XSpreadsheet;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.rangliste.RanglisteUpdateHelper;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveAusloeser;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetUpdate;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;

/**
 * Aktualisiert die Schweizer Rangliste ohne das Sheet neu zu erstellen.
 * <p>
 * Im Gegensatz zu {@link SchweizerRanglisteSheet} (vollständiger Neuaufbau mit
 * {@code NewSheet.forceCreate()}) schreibt diese Klasse nur Kopf und Datenbereich neu.
 * Der Kopf wird mitgeschrieben, weil Überschriften und Spaltensichtbarkeit wie die Daten der
 * aktuellen Konfiguration folgen. Metadaten bleiben unverändert.
 * <p>
 * Wird vom {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncListener}
 * verwendet, um bei einem Tab-Wechsel zur Rangliste nur die Daten zu aktualisieren –
 * ohne das Sheet zu löschen und neu anzulegen.
 * <p>
 * Fallback: Wenn das Rangliste-Sheet noch nicht existiert, wird automatisch
 * {@link SchweizerRanglisteSheet#doRun()} ausgelöst (vollständiger Erstaufbau).
 */
public class SchweizerRanglisteSheetUpdate extends SchweizerRanglisteSheet implements PtmOnlineLiveAusloeser {

	private static final Logger logger = LogManager.getLogger(SchweizerRanglisteSheetUpdate.class);

	public SchweizerRanglisteSheetUpdate(WorkingSpreadsheet workingSpreadsheet) {
		super(workingSpreadsheet);
	}

	protected SchweizerRanglisteSheetUpdate(WorkingSpreadsheet workingSpreadsheet, TurnierSystem ts) {
		super(workingSpreadsheet, ts);
	}

	@Override
	public void doRun() throws GenerateException {

		XSpreadsheet sheet = getXSpreadSheet();
		if (sheet == null) {
			logger.debug("RanglisteUpdate: Sheet '{}' nicht vorhanden – vollständiger Erstaufbau",
					getRanglistenSheetName());
			SchweizerRanglisteSheet neuAufbau = erstelleNeuAufbauSheet();
			neuAufbau.doRun();
			// Ergebnis der delegierten Instanz übernehmen, damit Aufrufer (z.B. Maastrichter-
			// Finalrunde) unabhängig davon, ob Erst- oder Folgeaufbau lief, dieselbe API nutzen können.
			setZuletztSortierteErgebnisse(neuAufbau.getZuletztSortierteErgebnisse());
			// Schutz wird im rekursiven doRun() von SchweizerRanglisteSheet gesetzt
			return;
		}

		logger.debug("RanglisteUpdate START – Thread='{}'", Thread.currentThread().getName());
		processBoxinfo("processbox.rangliste.aktualisieren");

		SchweizerMeldeListeSheetUpdate meldeliste = erstelleMeldeListeSheet();
		// Siehe SchweizerRanglisteSheet.leseRanglistenDaten(): ausgestiegene Teams bleiben mit ihrem
		// bisherigen Ergebnis in der Rangliste stehen.
		RanglistenDaten daten = leseRanglistenDaten(meldeliste);
		if (daten.gelistet().isEmpty()) {
			processBoxinfo("processbox.abbruch");
			return;
		}

		RanglisteUpdateHelper.loescheDatenzeilen(this, sheet, daten.gelistet().size());
		// Kopf mitschreiben: Überschrift und Sichtbarkeit der Namens- und Buchholz-Spalten folgen wie die Daten
		// der aktuellen Konfiguration (Team-Anzeige, Ranking-Modus). Im Turniermodus ist die Rangliste gesperrt.
		BlattschutzManager.get().ensureUnprotectedInScope(sheet);
		insertHeader(sheet, getKonfigurationSheet().getRankingModus());
		berechnungUndSchreiben(sheet, meldeliste, daten);


		// Bewusst KEIN setActiveSheet(sheet): Im Listener-Pfad ist der User schon auf der
		// Rangliste; ein zusätzliches setActiveSheet aus dem selectionChanged-Handler heraus
		// kollidiert mit LO-internem Tab-Klick-Handling und revertiert den Tab-Wechsel.
		// Bei programmatischen Aufrufen übernimmt der aufrufende Parent-Runner die Aktivierung.
		logger.debug("RanglisteUpdate ENDE – Thread='{}'", Thread.currentThread().getName());
	}

	/**
	 * Erzeugt das Sheet-Objekt für den vollständigen Erstaufbau.
	 * Überschreibbar für Subklassen (z.B. Maastrichter).
	 */
	protected SchweizerRanglisteSheet erstelleNeuAufbauSheet() {
		return new SchweizerRanglisteSheet(getWorkingSpreadsheet());
	}

}
