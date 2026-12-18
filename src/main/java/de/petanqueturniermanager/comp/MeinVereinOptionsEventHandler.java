/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import java.util.Arrays;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.XComboBox;
import com.sun.star.awt.XContainerWindowEventHandler;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XServiceInfo;
import com.sun.star.lang.XSingleComponentFactory;
import com.sun.star.lib.uno.helper.Factory;
import com.sun.star.lib.uno.helper.WeakBase;
import com.sun.star.registry.XRegistryKey;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.spielerdb.ui.MeinVereinEinstellung;

/**
 * Event-Handler der Seite „Mein Verein“ unter Extras → Optionen → PétTurnMngr: Auswahl des eigenen Vereins aus der
 * Spieler-DB (freie Eingabe möglich). Abgleich und Speichern übernimmt {@link MeinVereinEinstellung}.
 */
public final class MeinVereinOptionsEventHandler extends WeakBase
		implements XServiceInfo, XContainerWindowEventHandler {

	private static final Logger logger = LogManager.getLogger(MeinVereinOptionsEventHandler.class);

	private static final String IMPLEMENTATION_NAME = MeinVereinOptionsEventHandler.class.getName();
	private static final String SERVICE_NAME = "de.petanqueturniermanager.MeinVereinOptionsEventHandler";
	private static final String[] SERVICE_NAMES = { SERVICE_NAME };

	private static final String METHOD_EXTERNAL_EVENT = "external_event";
	private static final String EVENT_INITIALIZE = "initialize";
	private static final String EVENT_BACK = "back";
	private static final String EVENT_OK = "ok";

	private static final String CTL_MEIN_VEREIN = "MeinVerein";
	private static final String CTL_MEIN_VEREIN_LABEL = "MeinVereinLabel";
	private static final String CTL_MEIN_VEREIN_HINWEIS = "MeinVereinHinweis";

	private final XComponentContext context;

	public MeinVereinOptionsEventHandler(XComponentContext context) {
		this.context = context;
		GlobalProperties.setLibreOfficeContext(context);
	}

	@Override
	public boolean callHandlerMethod(XWindow window, Object eventObject, String method)
			throws WrappedTargetException {
		if (!METHOD_EXTERNAL_EVENT.equals(method)) {
			return true;
		}
		try {
			String event = AnyConverter.toString(eventObject);
			if (EVENT_INITIALIZE.equals(event) || EVENT_BACK.equals(event)) {
				ladeInOberflaeche(container(window));
			} else if (EVENT_OK.equals(event)) {
				MeinVereinEinstellung.speichere(context, text(container(window)));
			}
			return true;
		} catch (Exception e) {
			throw new WrappedTargetException(e, method, this, e);
		}
	}

	@Override
	public String[] getSupportedMethodNames() {
		return new String[] { METHOD_EXTERNAL_EVENT };
	}

	private static void ladeInOberflaeche(XControlContainer container) {
		setLabel(container, CTL_MEIN_VEREIN_LABEL, I18n.get("konfig.mein.verein"));
		setLabel(container, CTL_MEIN_VEREIN_HINWEIS, I18n.get("konfig.mein.verein.hinweis"));
		XComboBox auswahl = control(container, CTL_MEIN_VEREIN, XComboBox.class);
		if (auswahl != null) {
			auswahl.removeItems((short) 0, auswahl.getItemCount());
			auswahl.addItems(MeinVereinEinstellung.vereinsnamen().toArray(String[]::new), (short) 0);
		}
		XTextComponent text = control(container, CTL_MEIN_VEREIN, XTextComponent.class);
		if (text != null) {
			text.setText(GlobalProperties.get().getMeinVerein());
		}
	}

	private static XControlContainer container(XWindow window) {
		XControlContainer container = UnoRuntime.queryInterface(XControlContainer.class, window);
		if (container == null) {
			throw new IllegalStateException("Optionsseite hat kein XControlContainer");
		}
		return container;
	}

	private static String text(XControlContainer container) {
		XTextComponent text = control(container, CTL_MEIN_VEREIN, XTextComponent.class);
		return text == null ? "" : text.getText();
	}

	private static void setLabel(XControlContainer container, String name, String label) {
		XControl control = container.getControl(name);
		if (control == null) {
			return;
		}
		XPropertySet props = UnoRuntime.queryInterface(XPropertySet.class, control.getModel());
		if (props == null) {
			return;
		}
		try {
			props.setPropertyValue("Label", label);
		} catch (Exception e) {
			logger.debug("Label fuer Control {} konnte nicht gesetzt werden", name, e);
		}
	}

	private static <T> T control(XControlContainer container, String name, Class<T> type) {
		XControl control = container.getControl(name);
		return control == null ? null : UnoRuntime.queryInterface(type, control);
	}

	@Override
	public String getImplementationName() {
		return IMPLEMENTATION_NAME;
	}

	@Override
	public boolean supportsService(String name) {
		return Arrays.asList(SERVICE_NAMES).contains(name);
	}

	@Override
	public String[] getSupportedServiceNames() {
		return SERVICE_NAMES;
	}

	public static boolean __writeRegistryServiceInfo(XRegistryKey registryKey) {
		return Factory.writeRegistryServiceInfo(IMPLEMENTATION_NAME, SERVICE_NAMES, registryKey);
	}

	public static XSingleComponentFactory __getComponentFactory(String implementationName) {
		if (IMPLEMENTATION_NAME.equals(implementationName)) {
			return Factory.createComponentFactory(MeinVereinOptionsEventHandler.class, SERVICE_NAMES);
		}
		return null;
	}
}
