/*
 * Erstellung 19.01.2020 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.gui;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.ImageAlign;
import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.beans.XMultiPropertySet;
import com.sun.star.lang.EventObject;
import com.sun.star.style.VerticalAlignment;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.StringTools;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.sidebar.layout.HorizontalLayout;
import de.petanqueturniermanager.sidebar.layout.Layout;
import de.petanqueturniermanager.sidebar.layout.VerticalLayout;

/**
 * Label mit Text + Btn für TextAreaInput
 *
 * @author Michael Massee
 *
 */
public class LabelPlusTextPlusTextareaBox extends BaseField<LabelPlusTextPlusTextareaBox> implements XActionListener {

	XFixedText label;
	XTextComponent field;
	XButton btn;
	XMultiPropertySet labelProperties;

	// https://www.flaticon.com/authors/freepikhttps://www.flaticon.com/authors/freepik
	// https://www.flaticon.com/packs/electronic-and-web-element-collection-2
	// https://www.flaticon.com/free-icon/edit_391171 = textarea-edit
	public static final String btnImage = "konfig/textarea-edit.png"; // 19x21, nativ angezeigt (kein Scaling)

	private LabelPlusTextPlusTextareaBox(GuiFactoryCreateParam guiFactoryCreateParam, boolean labelInEigenerZeile) {
		super(guiFactoryCreateParam, labelInEigenerZeile ? new VerticalLayout(0, 1) : new HorizontalLayout());
	}

	public static final LabelPlusTextPlusTextareaBox from(GuiFactoryCreateParam guiFactoryCreateParam) {
		return from(guiFactoryCreateParam, false);
	}

	/**
	 * Creates a field with its label above the input row. Use this for descriptive labels
	 * that must remain readable in narrow dialogs.
	 */
	public static final LabelPlusTextPlusTextareaBox from(GuiFactoryCreateParam guiFactoryCreateParam,
			boolean labelInEigenerZeile) {
		return new LabelPlusTextPlusTextareaBox(guiFactoryCreateParam, labelInEigenerZeile);
	}

	@Override
	protected void doCreate() {
		boolean labelInEigenerZeile = getLayout() instanceof VerticalLayout;
		Layout eingabeLayout = getLayout();
		if (labelInEigenerZeile) {
			eingabeLayout = new HorizontalLayout();
		}
		// ---------------------------------------
		{
			Map<String, Object> props = new HashMap<>();
			// props.putIfAbsent(GuiFactory.BACKGROUND_COLOR, Integer.valueOf(StringUtils.strip(StringUtils.strip("#e38029"), "#"), 16)); // 227, 128, 41 #e38029
			XControl labelControl = GuiFactory.createLabel(getGuiFactoryCreateParam(), "",
					basisRechteck(), props);
			label = Lo.qi(XFixedText.class, labelControl);
			labelProperties = Lo.qi(XMultiPropertySet.class, labelControl.getModel());
			getLayout().addControl(labelControl, 1);
		}
		if (labelInEigenerZeile) {
			getLayout().addLayout(eingabeLayout, 1);
		}
		// ---------------------------------------
		{
			Map<String, Object> props = new HashMap<>();
			props.putIfAbsent(GuiFactory.READ_ONLY, false);
			props.putIfAbsent(GuiFactory.ENABLED, true);
			props.putIfAbsent(GuiFactory.VERTICAL_ALIGN, VerticalAlignment.MIDDLE);

			XControl textfieldControl = GuiFactory.createTextfield(getGuiFactoryCreateParam(), "", null, basisRechteck(),
					props);
			field = Lo.qi(XTextComponent.class, textfieldControl);
			setProperties(Lo.qi(XMultiPropertySet.class, textfieldControl.getModel()));
			eingabeLayout.addControl(textfieldControl, 1);
		}
		// ---------------------------------------
		{
			Map<String, Object> props = new HashMap<>();
			props.putIfAbsent(GuiFactory.HELP_TEXT, I18n.get("konfig.feld.bearbeiten"));
			props.putIfAbsent(GuiFactory.VERTICAL_ALIGN, VerticalAlignment.MIDDLE);
			props.putIfAbsent("TextColor", Integer.valueOf(StringUtils.strip(StringUtils.strip("#e38029"), "#"), 16)); // 227, 128, 41 #e38029
			// specifies the horizontal alignment of the text in the control.
			props.putIfAbsent("Align", (short) 1); // 0=left, 1 = center, 2 = right
			props.putIfAbsent("ImageAlign", ImageAlign.RIGHT);
			props.putIfAbsent(GuiFactory.IMAGE_URL, getImageUrlDir() + btnImage);

			// höhe wird nicht verändert
			Rectangle btnRect = basisRechteck();
			XControl btnControl = GuiFactory.createButton(getGuiFactoryCreateParam(), null, this, btnRect, props);
			btn = Lo.qi(XButton.class, btnControl);
			eingabeLayout.addFixedWidthControl(btnControl, skaliert(STANDARD_ZEILENHOEHE)); // quadratisch wie die Zeile
		}
		// ---------------------------------------
	}

	/**
	 */
	public LabelPlusTextPlusTextareaBox color(int newColor) {
		setProperty(GuiFactory.BACKGROUND_COLOR, newColor);
		return this;
	}

	/**
	 * add listner to Button
	 */
	public LabelPlusTextPlusTextareaBox addXActionListener(XActionListener listener) {
		btn.addActionListener(listener);
		return this;
	}

	@Override
	public LabelPlusTextPlusTextareaBox helpText(String text) {
		super.helpText(text);
		return super.helpText(labelProperties, text);
	}

	/**
	 */
	public LabelPlusTextPlusTextareaBox addXTextListener(XTextListener listener) {
		field.addTextListener(listener);
		return this;
	}

	public LabelPlusTextPlusTextareaBox labelText(String text) {
		if (label != null) {
			label.setText(StringTools.appendIfMissing(text, " :"));
		}
		return this;
	}

	public LabelPlusTextPlusTextareaBox fieldText(String text) {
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

	@Override
	public void disposing(EventObject arg0) {
		super.disposing();
		labelProperties = null;
		label = null;
		field = null;
		btn = null;
	}

	@Override
	public void actionPerformed(ActionEvent arg0) {
		// Standard-Implementierung: nichts tun (Unterklassen können überschreiben)
	}

}
