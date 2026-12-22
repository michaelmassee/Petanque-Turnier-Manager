/*
 * Erstellung 08.05.2019 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties.element;

import static com.google.common.base.Preconditions.checkNotNull;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.Selection;
import com.sun.star.awt.WindowEvent;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XControlModel;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.AbstractWindowListener;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.pagestyle.HeaderFooterPlatzhalter;
import de.petanqueturniermanager.konfigdialog.dialog.element.UITextAreaProperty;

/**
 * wird im Konfigurations-Dialog von StringConfigElement verwendet um text zu editieren
 *
 * @author Michael Massee
 *
 */
public class TextAreaDialog {

	private static final Logger logger = LogManager.getLogger(TextAreaDialog.class);

	private static final int DIALOG_WIDTH = 250;
	private static final int DIALOG_WIDTH_MIT_PLATZHALTERN = 300;
	private static final int TEXT_AREA_POS_Y = 10;
	private static final int RAND = 5;
	private static final int BUTTON_ABSTAND = 2;
	private static final int BUTTON_BREITE = 50;
	private static final int BUTTON_HOEHE = 14;
	private static final String OK_BUTTON = "okBtn_FieldName";
	private static final String ABBRUCH_BUTTON = "cancelBtn_FieldName";
	private static final String PLATZHALTER_BUTTON_PREFIX = "platzhalterBtn_";
	private static final int PLATZHALTER_BUTTON_ZEILE_HOEHE = 16;

	final WorkingSpreadsheet currentSpreadsheet;
	UITextAreaProperty uITextAreaProperty;
	private boolean platzhalterButtonsAnzeigen;

	public TextAreaDialog(WorkingSpreadsheet currentSpreadsheet) {
		this.currentSpreadsheet = checkNotNull(currentSpreadsheet);
	}

	public void initTextArea(String propName, String label, String defaultVal) {
		initTextArea(propName, label, defaultVal, false);
	}

	/**
	 * @param platzhalterButtonsAnzeigen wenn {@code true}, werden zusätzlich Buttons zum Einfügen der
	 *                                    nativen Kopf-/Fußzeilen-Platzhalter (Datum, Uhrzeit, Seite, ...)
	 *                                    angezeigt (siehe {@link HeaderFooterPlatzhalter})
	 */
	public void initTextArea(String propName, String label, String defaultVal, boolean platzhalterButtonsAnzeigen) {
		this.platzhalterButtonsAnzeigen = platzhalterButtonsAnzeigen;
		uITextAreaProperty = new UITextAreaProperty(propName, label, defaultVal, 60);
		uITextAreaProperty.initDefault(currentSpreadsheet);
	}

	/**
	 * method for creating a dialog at runtime
	 *
	 * @param xContext
	 */
	public void createDialog() throws com.sun.star.uno.Exception {
		DialogAufbau aufbau = baueDialog();
		try {
			aufbau.xDialog().execute();
		} finally {
			Lo.qi(XComponent.class, aufbau.dialog()).dispose();
		}
	}

	/**
	 * Baut den Dialog samt aller Controls auf, ohne ihn auszuführen (kein blockierender
	 * {@code execute()}-Aufruf). Trennung von Aufbau und Ausführung, damit die reale
	 * Control-Geometrie in Tests überprüfbar ist (siehe {@code TextAreaDialogLayoutUITest}).
	 */
	DialogAufbau baueDialog() throws com.sun.star.uno.Exception {

		// get the service manager from the component context
		XMultiComponentFactory xMultiComponentFactory = currentSpreadsheet.getxContext().getServiceManager();

		// create the dialog model and set the properties
		Object dialogModel = xMultiComponentFactory.createInstanceWithContext("com.sun.star.awt.UnoControlDialogModel",
				currentSpreadsheet.getxContext());
		XPropertySet xPSetDialog = Lo.qi(XPropertySet.class, dialogModel);

		// get the service manager from the dialog model
		XMultiServiceFactory xMultiServiceFactory = Lo.qi(XMultiServiceFactory.class, dialogModel);
		XNameContainer xNameCont = Lo.qi(XNameContainer.class, dialogModel);

		// create the dialog control and set the model
		Object dialog = xMultiComponentFactory.createInstanceWithContext("com.sun.star.awt.UnoControlDialog",
				currentSpreadsheet.getxContext());
		XControl xControl = Lo.qi(XControl.class, dialog);
		XControlModel xControlModel = Lo.qi(XControlModel.class, dialogModel);
		xControl.setModel(xControlModel);

		XControlContainer xControlCont = Lo.qi(XControlContainer.class, dialog);
		XDialog xDialog = Lo.qi(XDialog.class, dialog);

		int startBreite = platzhalterButtonsAnzeigen ? DIALOG_WIDTH_MIT_PLATZHALTERN : DIALOG_WIDTH;
		int startHoehe = TEXT_AREA_POS_Y + uITextAreaProperty.getHeight() + hoeheUnterTextfeld();

		// http://www.openoffice.org/api/docs/common/ref/com/sun/star/awt/UnoControlDialogModel.html
		xPSetDialog.setPropertyValue("PositionX", Integer.valueOf(50));
		xPSetDialog.setPropertyValue("PositionY", Integer.valueOf(50));
		xPSetDialog.setPropertyValue("Width", Integer.valueOf(startBreite));
		xPSetDialog.setPropertyValue("Height", Integer.valueOf(startHoehe));
		xPSetDialog.setPropertyValue("Moveable", Boolean.TRUE);
		xPSetDialog.setPropertyValue("Sizeable", Boolean.TRUE);
		xPSetDialog.setPropertyValue("Title", I18n.get("konfig.text.titel"));

		uITextAreaProperty.doInsert(dialogModel, xControlCont, TEXT_AREA_POS_Y, startBreite);
		if (platzhalterButtonsAnzeigen) {
			erstellePlatzhalterButtons(xMultiServiceFactory, xNameCont, xControlCont);
		}
		erstelleButton(xMultiServiceFactory, xNameCont, xControlCont, OK_BUTTON, I18n.get("konfig.text.speichern"), 2,
				new ActionListenerOkBtn(xDialog));
		erstelleButton(xMultiServiceFactory, xNameCont, xControlCont, ABBRUCH_BUTTON, I18n.get("dialog.abbrechen"), 3,
				new ActionListenerAbbruchBtn(xDialog)).setPropertyValue("DefaultButton", Boolean.TRUE);

		DialogLayout layout = new DialogLayout(xPSetDialog, xControlCont, startBreite, startHoehe);
		layout.anordnen(startBreite, startHoehe);

		// create a peer
		Object toolkit = xMultiComponentFactory.createInstanceWithContext("com.sun.star.awt.Toolkit",
				currentSpreadsheet.getxContext());
		XToolkit xToolkit = Lo.qi(XToolkit.class, toolkit);
		XWindow xWindow = Lo.qi(XWindow.class, xControl);
		xWindow.setVisible(false);
		xControl.createPeer(xToolkit, null);
		xWindow.addWindowListener(layout);

		return new DialogAufbau(dialog, xDialog, xControlCont);
	}

	/**
	 * Fertig aufgebauter, aber noch nicht ausgeführter Dialog.
	 */
	record DialogAufbau(Object dialog, XDialog xDialog, XControlContainer xControlCont) {
	}

	/** Platz unterhalb des Textfelds: Platzhalter-Zeile (falls vorhanden) und Aktions-Buttons samt Abständen. */
	private int hoeheUnterTextfeld() {
		int platzhalterHoehe = platzhalterButtonsAnzeigen ? PLATZHALTER_BUTTON_ZEILE_HOEHE : 0;
		return platzhalterHoehe + RAND + BUTTON_HOEHE + RAND;
	}

	/**
	 * Legt für jeden {@link HeaderFooterPlatzhalter} einen kleinen Button an, der beim Klick
	 * das zugehörige Token an der Cursorposition ins Textfeld einfügt (analog zum nativen
	 * LO-Dialog "Seitenvorlage bearbeiten &gt; Kopf-/Fußzeile").
	 */
	private void erstellePlatzhalterButtons(XMultiServiceFactory xMultiServiceFactory, XNameContainer xNameCont,
			XControlContainer xControlCont) throws com.sun.star.uno.Exception {
		int tabIndex = 10;
		for (HeaderFooterPlatzhalter platzhalter : HeaderFooterPlatzhalter.values()) {
			erstelleButton(xMultiServiceFactory, xNameCont, xControlCont,
					PLATZHALTER_BUTTON_PREFIX + platzhalter.name(), I18n.get(platzhalter.getButtonLabelKey()),
					tabIndex++, new ActionListenerPlatzhalterBtn(platzhalter));
		}
	}

	/** Fügt einen Button ohne Position ein; Position und Größe setzt {@link DialogLayout}. */
	private static XPropertySet erstelleButton(XMultiServiceFactory xMultiServiceFactory, XNameContainer xNameCont,
			XControlContainer xControlCont, String name, String beschriftung, int tabIndex, XActionListener listener)
			throws com.sun.star.uno.Exception {
		Object buttonModel = xMultiServiceFactory.createInstance("com.sun.star.awt.UnoControlButtonModel");
		XPropertySet props = Lo.qi(XPropertySet.class, buttonModel);
		props.setPropertyValue("Name", name);
		props.setPropertyValue("TabIndex", Short.valueOf((short) tabIndex));
		props.setPropertyValue("PushButtonType", Short.valueOf((short) PushButtonType.STANDARD.getValue()));
		props.setPropertyValue("Label", beschriftung);
		xNameCont.insertByName(name, buttonModel);
		Lo.qi(XButton.class, xControlCont.getControl(name)).addActionListener(listener);
		return props;
	}

	/**
	 * Ordnet die Controls passend zur Dialoggröße an, alles in Dialogeinheiten: Das Textfeld nimmt den zusätzlichen
	 * Platz auf, die Platzhalter-Buttons verteilen sich auf die Breite, die Aktions-Buttons bleiben unten rechts.
	 * LibreOffice schreibt die neue Fenstergröße selbst ins Dialogmodell.
	 */
	private final class DialogLayout extends AbstractWindowListener {

		private final XPropertySet dialogModell;
		private final XControlContainer controls;
		private final int minBreite;
		private final int minHoehe;
		private boolean vorgemerkt;
		private boolean geschlossen;

		private DialogLayout(XPropertySet dialogModell, XControlContainer controls, int minBreite, int minHoehe) {
			this.dialogModell = dialogModell;
			this.controls = controls;
			this.minBreite = minBreite;
			this.minHoehe = minHoehe;
		}

		@Override
		public void windowResized(WindowEvent event) {
			// Erst nach dem Ereignis anordnen: Dann steht die neue Größe sicher im Dialogmodell.
			if (!geschlossen && !vorgemerkt) {
				vorgemerkt = true;
				LoMainThread.post(currentSpreadsheet.getxContext(), this::anGroesseAnpassen);
			}
		}

		@Override
		public void disposing(EventObject event) {
			geschlossen = true;
		}

		private void anGroesseAnpassen() {
			vorgemerkt = false;
			if (geschlossen) {
				return;
			}
			try {
				anordnen(mindestens("Width", minBreite), mindestens("Height", minHoehe));
			} catch (com.sun.star.uno.Exception e) {
				logger.error("Dialog konnte nicht an die neue Größe angepasst werden", e);
			}
		}

		/** Aktuelles Dialogmaß; ein zu kleiner Dialog wird auf das Mindestmaß zurückgesetzt. */
		private int mindestens(String mass, int minimum) throws com.sun.star.uno.Exception {
			int aktuell = ((Number) dialogModell.getPropertyValue(mass)).intValue();
			// Eine Einheit Toleranz: Die Umrechnung aus Pixeln rundet.
			if (aktuell < minimum - 1) {
				dialogModell.setPropertyValue(mass, Integer.valueOf(minimum));
			}
			return Math.max(aktuell, minimum);
		}

		private void anordnen(int breite, int hoehe) throws com.sun.star.uno.Exception {
			int zuwachs = hoehe - minHoehe;
			uITextAreaProperty.anordnen(controls, breite, uITextAreaProperty.getTextHeight() + zuwachs);
			if (platzhalterButtonsAnzeigen) {
				ordnePlatzhalterButtonsAn(breite, TEXT_AREA_POS_Y + uITextAreaProperty.getHeight() + zuwachs);
			}
			int posY = hoehe - BUTTON_HOEHE - RAND;
			positioniere(OK_BUTTON, breite - BUTTON_BREITE - RAND, posY, BUTTON_BREITE, BUTTON_HOEHE);
			positioniere(ABBRUCH_BUTTON, breite - (2 * BUTTON_BREITE) - (2 * RAND), posY, BUTTON_BREITE, BUTTON_HOEHE);
		}

		private void ordnePlatzhalterButtonsAn(int breite, int posY) throws com.sun.star.uno.Exception {
			HeaderFooterPlatzhalter[] platzhalter = HeaderFooterPlatzhalter.values();
			int buttonBreite = (breite - (2 * RAND) - ((platzhalter.length - 1) * BUTTON_ABSTAND)) / platzhalter.length;
			int posX = RAND;
			for (HeaderFooterPlatzhalter einPlatzhalter : platzhalter) {
				positioniere(PLATZHALTER_BUTTON_PREFIX + einPlatzhalter.name(), posX, posY, buttonBreite,
						PLATZHALTER_BUTTON_ZEILE_HOEHE);
				posX += buttonBreite + BUTTON_ABSTAND;
			}
		}

		private void positioniere(String name, int posX, int posY, int breite, int hoehe)
				throws com.sun.star.uno.Exception {
			XPropertySet props = Lo.qi(XPropertySet.class, controls.getControl(name).getModel());
			props.setPropertyValue("PositionX", Integer.valueOf(posX));
			props.setPropertyValue("PositionY", Integer.valueOf(posY));
			props.setPropertyValue("Width", Integer.valueOf(breite));
			props.setPropertyValue("Height", Integer.valueOf(hoehe));
		}
	}

	/**
	 * action listener
	 */
	public class ActionListenerAbbruchBtn implements XActionListener {
		private XDialog xDialog;

		public ActionListenerAbbruchBtn(XDialog xDialog) {
			this.xDialog = xDialog;
		}

		@Override
		public void disposing(EventObject eventObject) {
			xDialog = null;
		}

		@Override
		public void actionPerformed(ActionEvent actionEvent) {
			// Close Dialog
			xDialog.endExecute();
		}

	}

	/**
	 * action listener
	 */
	public class ActionListenerOkBtn implements XActionListener {

		private XDialog xDialog;

		public ActionListenerOkBtn(XDialog xDialog) {
			this.xDialog = xDialog;
		}

		@Override
		public void disposing(EventObject eventObject) {
			xDialog = null;
		}

		@Override
		public void actionPerformed(ActionEvent actionEvent) {
			// save properties
			if (uITextAreaProperty != null) {
				uITextAreaProperty.save();
			}
			// Close Dialog
			xDialog.endExecute();
		}
	}

	/**
	 * Fügt beim Klick das Token des Platzhalters an der aktuellen Cursorposition
	 * im Textfeld ein (ersetzt eine eventuelle Selektion).
	 */
	public class ActionListenerPlatzhalterBtn implements XActionListener {

		private HeaderFooterPlatzhalter platzhalter;

		public ActionListenerPlatzhalterBtn(HeaderFooterPlatzhalter platzhalter) {
			this.platzhalter = platzhalter;
		}

		@Override
		public void disposing(EventObject eventObject) {
			platzhalter = null;
		}

		@Override
		public void actionPerformed(ActionEvent actionEvent) {
			if (uITextAreaProperty == null || platzhalter == null) {
				return;
			}
			XTextComponent textComponent = uITextAreaProperty.getTextComponent();
			if (textComponent == null) {
				return;
			}
			Selection selection = textComponent.getSelection();
			textComponent.insertText(selection, platzhalter.getToken());
		}
	}

}
