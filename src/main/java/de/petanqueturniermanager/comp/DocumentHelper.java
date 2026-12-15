package de.petanqueturniermanager.comp;

import static com.google.common.base.Preconditions.checkNotNull;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.frame.XController;
import com.sun.star.frame.XDesktop;
import com.sun.star.frame.XFrame;
import com.sun.star.frame.XFramesSupplier;
import com.sun.star.frame.XModel;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.sheet.XSpreadsheetView;
import com.sun.star.text.XTextDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.comp.kompatibilitaet.DokumentKompatibilitaet;
import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

// https://api.libreoffice.org/examples/examples.html#Java_examples
// https://wiki.openoffice.org/wiki/Documentation/DevGuide/OpenOffice.org_Developers_Guide
// Addon Guide
// https://wiki.openoffice.org/wiki/Documentation/DevGuide/WritingUNO/AddOns/Add-Ons

public class DocumentHelper {
	private static final Logger logger = LogManager.getLogger(DocumentHelper.class);

	/** Returns the current XDesktop */
	public static XDesktop getCurrentDesktop(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");
		XMultiComponentFactory xMCF = Lo.qi(XMultiComponentFactory.class, xContext.getServiceManager());
		Object desktop = null;
		try {
			desktop = xMCF.createInstanceWithContext("com.sun.star.frame.Desktop", xContext);
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
			return null;
		}
		return Lo.qi(com.sun.star.frame.XDesktop.class, desktop);
	}

	/** Returns the current XComponent */
	static XComponent getCurrentComponent(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");
		return getCurrentDesktop(xContext).getCurrentComponent();
	}

	/** Returns the current frame can be null */
	public static XFrame getCurrentFrame(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");
		XModel xModel = getXModel(xContext);
		if (xModel != null) {
			XController currentController = getXModel(xContext).getCurrentController();
			if (currentController != null) {
				return currentController.getFrame();
			}
		}
		return null;
	}

	/** Returns the current text document (if any) */
	static XTextDocument getCurrentTextDocument(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");
		return Lo.qi(XTextDocument.class, getCurrentComponent(xContext));
	}

	/**
	 * Returns the current Spreadsheet document (if any) <br>
	 *
	 * <p>
	 * <b>Achtung, fokus-basiert:</b> liefert das UI-fokussierte Dokument. Bei mehreren gleichzeitig
	 * offenen Turnier-Dokumenten NICHT für funktionale Entscheidungen (Properties, Status, …)
	 * verwenden, wenn eigentlich ein bestimmtes Dokument gemeint ist — sonst Leak zwischen
	 * Dokumenten wie in den Fixes {@code 286754dc} und {@code e828766b}. Stattdessen
	 * {@link DokumentKontext} (Hintergrund-Code) bzw. eine frame-gebundene Auflösung (Listener,
	 * siehe {@code ProtocolHandler.ermittleDokumentAusFrame()}) verwenden. Siehe CLAUDE.md,
	 * Abschnitt „Mehrere offene Turnier-Dokumente".
	 */
	public static XSpreadsheetDocument getCurrentSpreadsheetDocument(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");

		// Normalfall: aktive Komponente (funktioniert mit UI-Fokus)
		XSpreadsheetDocument doc = Lo.qi(XSpreadsheetDocument.class, getCurrentComponent(xContext));
		if (doc != null) {
			return doc;
		}

		// Fallback für Headless-Modus: alle offenen Frames durchsuchen
		try {
			XDesktop desktop = getCurrentDesktop(xContext);
			XFramesSupplier framesSupplier = Lo.qi(XFramesSupplier.class, desktop);
			if (framesSupplier == null) return null;

			com.sun.star.frame.XFrames frames = framesSupplier.getFrames();
			if (frames == null) return null;

			for (int i = 0; i < frames.getCount(); i++) {
				Object frameObj = frames.getByIndex(i);
				XFrame frame = Lo.qi(XFrame.class, frameObj);
				if (frame == null) continue;
				XController controller = frame.getController();
				if (controller == null) continue;
				XModel model = controller.getModel();
				XSpreadsheetDocument spreadsheet = Lo.qi(XSpreadsheetDocument.class, model);
				if (spreadsheet != null) return spreadsheet;
			}
		} catch (Exception e) {
			logger.error("Fehler beim Durchsuchen der Frames", e);
		}
		return null;
	}

	/**
	 * Extrahiert das {@link XSpreadsheetDocument} aus dem {@code source}-Objekt eines
	 * UNO-Events (z.B. {@code onUnload}).
	 * <p>
	 * Das Event-Source-Objekt ist typischerweise direkt das schließende Dokument oder
	 * ein {@link XModel}-Interface darauf.
	 * <p>
	 * Anders als {@link #getCurrentSpreadsheetDocument(XComponentContext)} nicht fokus-basiert,
	 * sondern aus dem Event-{@code source}-Objekt selbst abgeleitet — daher hier unbedenklich.
	 *
	 * @param source Event-Source aus {@code GlobalEventListener.notifyEvent}
	 * @return das Spreadsheet-Dokument, oder {@code null} wenn keins erkennbar
	 */
	public static XSpreadsheetDocument getCurrentSpreadsheetDocumentFrom(Object source) {
		if (source == null) {
			return null;
		}
		var doc = Lo.qi(XSpreadsheetDocument.class, source);
		if (doc != null) {
			return doc;
		}
		var model = Lo.qi(XModel.class, source);
		return model != null ? Lo.qi(XSpreadsheetDocument.class, model) : null;
	}

	/**
	 * Returns the current SpreadsheetView <br>
	 * mit absicht nicht public, weil mehrere Fenster gleichzeitig offen
	 */
	static XSpreadsheetView getCurrentSpreadsheetView(XComponentContext xContext) {
		checkNotNull(xContext, "xContext = null");
		XModel xModel = getXModel(xContext);
		if (xModel == null) {
			return null;
		}
		return Lo.qi(XSpreadsheetView.class, xModel.getCurrentController());
	}

	static XModel getXModel(XComponentContext xContext) {
		return Lo.qi(XModel.class, getCurrentComponent(xContext));
	}

	/**
	 * Global fuer alle Calc Documenten
	 *
	 * @param showGrid
	 */

	static void showGrid(XComponentContext xContext, boolean showGrid) {
		// Funktioniert, Aber das ist Global für alle Calc Dokumenten
		XController xController = getXModel(xContext).getCurrentController();
		XPropertySet xProp = Lo.qi(XPropertySet.class, xController);
		try {
			xProp.setPropertyValue("ShowGrid", showGrid);
		} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			// ignore weil nicht wichtig wenn nicht funktioniert
			// e.printStackTrace();
		}
	}

	/**
	 * Speichert die Plugin-Version im Turnier-Dokument. Nicht bei einem Dokument, das nicht mehr aktualisiert wird,
	 * nie über eine neuere Version hinweg und nie vor einer offenen Migration
	 * ({@link DokumentKompatibilitaet#darfVersionSchreiben}). Steht die Version bereits im Dokument, wird nichts
	 * geschrieben – sonst gälte das Dokument nach jedem Lauf als geändert.
	 */
	public static void setDocErstelltMitVersion(WorkingSpreadsheet workingSpreadsheet) throws GenerateException {
		if (istTurnierDokument(workingSpreadsheet) && DokumentKompatibilitaet.darfVersionSchreiben(workingSpreadsheet)) {
			schreibePluginVersion(workingSpreadsheet);
		}
	}

	/**
	 * Speichert die Plugin-Version, nachdem {@link DokumentKompatibilitaet#stelleAktualisierbarSicher} alle offenen
	 * Migrationsschritte ausgeführt hat. Nur von dort aufrufen: Die gespeicherte Version gilt danach als migriert.
	 */
	public static void setDocErstelltMitVersionNachMigration(WorkingSpreadsheet workingSpreadsheet)
			throws GenerateException {
		if (istTurnierDokument(workingSpreadsheet)) {
			schreibePluginVersion(workingSpreadsheet);
		}
	}

	private static boolean istTurnierDokument(WorkingSpreadsheet workingSpreadsheet) {
		return new DocumentPropertiesHelper(workingSpreadsheet).getTurnierSystemAusDocument() != TurnierSystem.KEIN;
	}

	private static void schreibePluginVersion(WorkingSpreadsheet workingSpreadsheet) throws GenerateException {
		DocumentPropertiesHelper docPropHelper = new DocumentPropertiesHelper(workingSpreadsheet);
		String pluginVersionNummer = ExtensionsHelper.from(workingSpreadsheet.getxContext())
				.versionNummerOptional().orElse(I18n.get("version.unbekannt"));
		String dokumentVersion = docPropHelper.getStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION,
				"");
		if (pluginVersionNummer.equals(dokumentVersion)) {
			return;
		}
		docPropHelper.setStringProperty(BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION, pluginVersionNummer);
		ProcessBox.from().info(I18n.get("processbox.plugin.version.speichern", pluginVersionNummer));
	}

}
