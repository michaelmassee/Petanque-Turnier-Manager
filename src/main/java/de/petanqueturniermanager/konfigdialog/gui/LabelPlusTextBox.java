/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.gui;

import java.util.HashMap;
import java.util.Map;

import com.sun.star.awt.TextEvent;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.beans.XMultiPropertySet;
import com.sun.star.lang.EventObject;
import com.sun.star.style.VerticalAlignment;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.StringTools;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.sidebar.layout.ControlLayout;

/**
 * Label mit einzeiligem Textfeld fester Breite (ohne Textarea-Edit-Button) — für kurze Werte wie
 * eine Uhrzeit (HH:MM). Die Breite lässt sich über {@link #feldBreite(int)} anpassen.
 *
 * @author Michael Massee
 */
public class LabelPlusTextBox extends BaseField<LabelPlusTextBox> implements XTextListener {

	private XFixedText label;
	private XTextComponent field;
	private ControlLayout feldLayout;
	private XMultiPropertySet labelProperties;

	private LabelPlusTextBox(GuiFactoryCreateParam guiFactoryCreateParam) {
		super(guiFactoryCreateParam);
	}

	public static final LabelPlusTextBox from(GuiFactoryCreateParam guiFactoryCreateParam) {
		return new LabelPlusTextBox(guiFactoryCreateParam);
	}

	@Override
	protected void doCreate() {
		XControl labelControl = GuiFactory.createLabel(getxMCF(), getxContext(), getToolkit(), getWindowPeer(), "",
				BASE_RECTANGLE, null);
		label = Lo.qi(XFixedText.class, labelControl);
		labelProperties = Lo.qi(XMultiPropertySet.class, labelControl.getModel());
		getLayout().addControl(labelControl, 1);

		Map<String, Object> props = new HashMap<>();
		props.putIfAbsent(GuiFactory.READ_ONLY, false);
		props.putIfAbsent(GuiFactory.ENABLED, true);
		props.putIfAbsent(GuiFactory.VERTICAL_ALIGN, VerticalAlignment.MIDDLE);

		XControl textfieldControl = GuiFactory.createTextfield(getGuiFactoryCreateParam(), "", null, BASE_RECTANGLE, props);
		field = Lo.qi(XTextComponent.class, textfieldControl);
		setProperties(Lo.qi(XMultiPropertySet.class, textfieldControl.getModel()));
		feldLayout = new ControlLayout(textfieldControl, ConfigProperty.STANDARD_KOMPAKTE_TEXTFELD_BREITE);
		getLayout().addLayout(feldLayout, 0);
	}

	/**
	 * @param breite feste Breite des Textfeldes in Pixel
	 */
	public LabelPlusTextBox feldBreite(int breite) {
		if (feldLayout != null) {
			feldLayout.setFixWidth(breite);
		}
		return this;
	}

	@Override
	public LabelPlusTextBox helpText(String text) {
		super.helpText(text);
		return super.helpText(labelProperties, text);
	}

	public LabelPlusTextBox labelText(String text) {
		if (label != null) {
			label.setText(StringTools.appendIfMissing(text, " :"));
		}
		return this;
	}

	public LabelPlusTextBox fieldText(String text) {
		if (field != null) {
			field.setText(text);
		}
		return this;
	}

	public String getFieldText() {
		if (field != null) {
			return field.getText();
		}
		return "";
	}

	public LabelPlusTextBox addXTextListener(XTextListener xTextListener) {
		if (field != null) {
			field.addTextListener(xTextListener);
		}
		return this;
	}

	/**
	 * Aktuelle Hintergrundfarbe des Textfeldes (für Validierungs-Feedback: Ausgangswert vor einer
	 * temporären Rot-Einfärbung sichern, siehe {@code SimpleTextConfigElement}).
	 */
	public Object getFieldBackgroundColor() {
		return getProperty(GuiFactory.BACKGROUND_COLOR);
	}

	@Override
	public void disposing(EventObject arg0) {
		super.disposing();
		label = null;
		field = null;
		feldLayout = null;
		labelProperties = null;
	}

	@Override
	public void textChanged(TextEvent arg0) {
		// Standard-Implementierung: nichts tun
	}

}
