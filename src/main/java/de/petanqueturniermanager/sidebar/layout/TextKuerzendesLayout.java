/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.layout;

import static com.google.common.base.Preconditions.checkNotNull;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XFixedText;
import com.sun.star.awt.XLayoutConstrains;
import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.WrappedTargetException;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.sidebar.GuiFactory;

/**
 * Hüllt das Layout eines Labels ein und kürzt dessen Text bei jedem Layout auf die verfügbare Breite, mit „…“ am Ende.
 * Der vollständige Text steht immer im Tooltip.
 * <p>
 * Nötig, weil ein UNO-FixedText einen zu breiten einzeiligen Text nur abschneidet: Die VCL-Ellipse greift nur mit
 * {@code WB_NOMULTILINE}, und das ist über das UNO-Model nicht erreichbar. Gemessen wird über die bevorzugte Größe des
 * Labels, also mit seiner tatsächlichen Schrift. Nur auf dem LO-Main-Thread benutzen.
 *
 * @author Michael Massee
 */
public class TextKuerzendesLayout implements Layout {

	private static final Logger logger = LogManager.getLogger(TextKuerzendesLayout.class);

	private final Layout inneres;
	private final XFixedText label;
	private final XLayoutConstrains masse;
	private final XPropertySet model;
	private String volltext = "";
	private int breite;

	/**
	 * @param control FixedText-Control
	 * @param inneres Layout, das das Control positioniert
	 */
	public TextKuerzendesLayout(XControl control, Layout inneres) {
		this.inneres = checkNotNull(inneres);
		label = checkNotNull(Lo.qi(XFixedText.class, control));
		masse = checkNotNull(Lo.qi(XLayoutConstrains.class, control));
		model = checkNotNull(Lo.qi(XPropertySet.class, control.getModel()));
	}

	/** @return der vollständige, ungekürzte Text */
	public String getText() {
		return volltext;
	}

	/** Setzt den vollständigen Text; angezeigt wird er gekürzt auf die zuletzt bekannte Breite. */
	public void setText(String text) {
		setText(text, text);
	}

	/**
	 * Wie {@link #setText(String)}, aber mit eigenem Tooltip, z.B. einer ausführlicheren Erklärung.
	 */
	public void setText(String text, String tooltip) {
		volltext = checkNotNull(text);
		setzeTooltip(checkNotNull(tooltip));
		zeigeGekuerzt();
	}

	@Override
	public int layout(Rectangle rect) {
		int hoehe = inneres.layout(rect);
		breite = rect.Width;
		if (hoehe > 0) {
			zeigeGekuerzt();
		}
		return hoehe;
	}

	@Override
	public void addLayout(Layout layout, int weight) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int getHeight() {
		return inneres.getHeight();
	}

	private void zeigeGekuerzt() {
		label.setText(TextKuerzung.kuerze(volltext, breite, this::textBreite));
	}

	private int textBreite(String text) {
		label.setText(text);
		return masse.getPreferredSize().Width;
	}

	private void setzeTooltip(String text) {
		try {
			model.setPropertyValue(GuiFactory.HELP_TEXT, text);
		} catch (UnknownPropertyException | PropertyVetoException | IllegalArgumentException
				| WrappedTargetException e) {
			logger.warn("Tooltip für das Label nicht setzbar", e);
		}
	}
}
