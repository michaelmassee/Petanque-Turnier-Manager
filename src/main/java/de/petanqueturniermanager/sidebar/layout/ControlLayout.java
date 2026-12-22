package de.petanqueturniermanager.sidebar.layout;

import com.sun.star.awt.PosSize;
import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XWindow;

import de.petanqueturniermanager.helper.Lo;

/**
 * Ein Layout, dass nur ein Control enthalten kann.
 *
 * Als Höhe gilt die Anfangshöhe des XControl, sofern sie nicht mit {@link #setHeight(int)} neu gesetzt wird.
 *
 * @author daniel.sikeler
 */
public class ControlLayout implements Layout {
	private XWindow control;

	private int height;
	private int fixWidth; // wenn 0 dann von Manager

	private ControlLayout(XWindow control, int fixWidth) {
		this.control = control;
		height = control.getPosSize().Height;
		this.fixWidth = fixWidth;
	}

	public ControlLayout(XControl control) {
		this(Lo.qi(XWindow.class, control), 0);
	}

	public ControlLayout(XControl control, int fixWidth) {
		this(Lo.qi(XWindow.class, control), fixWidth);
	}

	@Override
	public int layout(Rectangle rect) {
		control.setPosSize(rect.X, rect.Y, (fixWidth > 0) ? fixWidth : rect.Width, height, PosSize.POSSIZE);
		return height;
	}

	/**
	 * Diese Operation ist nicht erlaubt.
	 */
	@Override
	public void addLayout(Layout layout, int space) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int getHeight() {
		return height;
	}

	/** Setzt die Höhe in Pixel neu; wirkt beim nächsten {@link #layout(Rectangle)}. */
	public final void setHeight(int height) {
		this.height = height;
	}

	public final int getFixWidth() {
		return fixWidth;
	}

	/**
	 * Setzt die feste Breite neu; wirkt beim nächsten {@link #layout(Rectangle)}.
	 *
	 * @param fixWidth feste Breite in Pixel, 0 = Breite vom umgebenden Layout
	 */
	public final void setFixWidth(int fixWidth) {
		this.fixWidth = fixWidth;
	}

}
