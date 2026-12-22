/*
 * Erstellung 22.01.2020 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.gui;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.XMultiPropertySet;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.newrelease.ExtensionsHelper;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.sidebar.layout.HorizontalLayout;
import de.petanqueturniermanager.sidebar.layout.Layout;

/**
 * @author Michael Massee
 *
 */
public abstract class BaseField<T> {

	static final Logger logger = LogManager.getLogger(BaseField.class);

	// Sidebar-Field-Lifecycle: Param wird im Konstruktor gesetzt und in disposing()/setGuiFactoryCreateParam(null) explizit freigegeben.
	private GuiFactoryCreateParam guiFactoryCreateParam;
	private Layout layout;
	private XMultiPropertySet properties;
	private final String imageUrlDir;

	/** Zeilenhöhe in Pixeln bei Skalierung 1,0; die Breite berechnet das Layout bei jedem Resize neu. */
	public static final int STANDARD_ZEILENHOEHE = 29;
	private static final int ANFANGS_BREITE = 10;

	protected BaseField(GuiFactoryCreateParam guiFactoryCreateParam) {
		this(guiFactoryCreateParam, new HorizontalLayout());
	}

	protected BaseField(GuiFactoryCreateParam guiFactoryCreateParam, Layout layout) {
		this.guiFactoryCreateParam = guiFactoryCreateParam;
		this.layout = layout;
		imageUrlDir = ExtensionsHelper.from(guiFactoryCreateParam.getContext()).getImageUrlDir();
		doCreate();
	}

	protected final void setProperties(XMultiPropertySet properties) {
		this.properties = properties;
	}

	protected abstract void doCreate();

	protected final XMultiComponentFactory getxMCF() {
		return guiFactoryCreateParam.getxMCF();
	}

	protected final XComponentContext getxContext() {
		return guiFactoryCreateParam.getContext();
	}

	protected final XToolkit getToolkit() {
		return guiFactoryCreateParam.getToolkit();
	}

	protected final XWindowPeer getWindowPeer() {
		return guiFactoryCreateParam.getWindowPeer();
	}

	/**
	 * @return the hLayout
	 */
	public final Layout getLayout() {
		return layout;
	}

	protected final void setGuiFactoryCreateParam(GuiFactoryCreateParam guiFactoryCreateParam) {
		this.guiFactoryCreateParam = guiFactoryCreateParam;
	}

	protected final GuiFactoryCreateParam getGuiFactoryCreateParam() {
		return guiFactoryCreateParam;
	}

	/** Rechnet ein festes Pixelmaß mit der Skalierung aus {@link GuiFactoryCreateParam#getSkalierung()} um. */
	protected final int skaliert(int pixel) {
		return (int) Math.round(pixel * guiFactoryCreateParam.getSkalierung());
	}

	/** Anfangsrechteck eines Controls: skalierte Zeilenhöhe, Breite vom Layout. */
	protected final Rectangle basisRechteck() {
		return new Rectangle(0, 0, ANFANGS_BREITE, skaliert(STANDARD_ZEILENHOEHE));
	}

	@SuppressWarnings("unchecked")
	public T helpText(String text) {
		setProperty(GuiFactory.HELP_TEXT, text);
		return (T) this;
	}

	@SuppressWarnings("unchecked")
	public T readOnly(boolean readOnly) {
		if (readOnly) {
			setProperty(GuiFactory.READ_ONLY, true);
			setProperty(GuiFactory.ENABLED, false);
		} else {
			setProperty(GuiFactory.READ_ONLY, false);
			setProperty(GuiFactory.ENABLED, true);
		}
		return (T) this;
	}

	/**
	 * Schaltet das Control bedienbar bzw. ausgegraut. Anders als {@link #readOnly(boolean)} wird
	 * ausschließlich {@code Enabled} gesetzt – für Control-Modelle ohne {@code ReadOnly}-Property
	 * (z.B. {@code UnoControlListBoxModel}).
	 */
	@SuppressWarnings("unchecked")
	public T enabled(boolean enabled) {
		setProperty(GuiFactory.ENABLED, enabled);
		return (T) this;
	}

	@SuppressWarnings("unchecked")
	public T helpText(XMultiPropertySet xMultiPropertySet, String text) {
		if (ObjectUtils.allNotNull(xMultiPropertySet, text)) {
			setProperty(xMultiPropertySet, GuiFactory.HELP_TEXT, text);
		}
		return (T) this;
	}

	public final T setProperty(String key, Object newVal) {
		return setProperty(properties, key, newVal);
	}

	/**
	 * Liest den aktuellen Wert einer Control-Property (z.B. um vor einer temporären Änderung,
	 * etwa einer Validierungs-Hintergrundfarbe, den Ausgangswert zu sichern und später
	 * zurückzusetzen).
	 */
	protected final Object getProperty(String key) {
		if (properties == null || key == null) {
			return null;
		}
		return properties.getPropertyValues(new String[] { key })[0];
	}

	@SuppressWarnings("unchecked")
	public final T setProperty(XMultiPropertySet xMultiPropertySet, String key, Object newVal) {
		if (ObjectUtils.allNotNull(properties, key, newVal)) {
			String[] name = new String[] { key };
			Object[] val = new Object[] { newVal };
			try {
				xMultiPropertySet.setPropertyValues(name, val);
			} catch (IllegalArgumentException | PropertyVetoException | WrappedTargetException e) {
				logger.error(e.getMessage(), e);
			}
		}
		return (T) this;
	}

	protected void disposing() {
		layout = new HorizontalLayout();
		properties = null;
	}

	protected final String getImageUrlDir() {
		return imageUrlDir;
	}

}
