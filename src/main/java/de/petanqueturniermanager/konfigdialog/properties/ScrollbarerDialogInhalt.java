/*
 * Erstellung 21.12.2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import java.util.Map;

import com.sun.star.awt.AdjustmentEvent;
import com.sun.star.awt.PosSize;
import com.sun.star.awt.Rectangle;
import com.sun.star.awt.ScrollBarOrientation;
import com.sun.star.awt.XAdjustmentListener;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XScrollBar;
import com.sun.star.awt.XWindow;
import com.sun.star.lang.EventObject;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;
import de.petanqueturniermanager.sidebar.layout.Layout;

/**
 * Vertikales Scrollen für einen Dialog, dessen Steuerelemente ein {@link Layout} in Pixeln anordnet.
 * <p>
 * Die eingebaute Scrollleiste von {@code UnoControlDialog} lässt sich über die API nicht nutzen: LibreOffice
 * ({@code toolkit/source/awt/scrollabledialog.cxx}) zeigt sie nur mit dem Fensterstil {@code WB_AUTOVSCROLL},
 * den nur die Eigenschaft {@code AutoVScroll} setzt – und die kennt das Dialog-Modell nicht. Deshalb legt
 * diese Klasse rechts eine eigene Scrollleiste an und ordnet das Layout mit dem Scroll-Versatz neu an.
 * <p>
 * Alle Aufrufe kommen aus VCL-Ereignissen (Größenänderung, Scrollleiste) und laufen damit auf dem
 * LO-Main-Thread.
 */
final class ScrollbarerDialogInhalt {

	private static final int ZEILEN_SCHRITT = 30;

	private final Layout layout;
	private final int rand;
	private final int scrollBarBreite;
	private final XScrollBar scrollBar;
	private final XWindow scrollBarFenster;

	private int fensterBreite;
	private int fensterHoehe;

	private ScrollbarerDialogInhalt(Layout layout, int rand, int scrollBarBreite, XControl scrollBarControl) {
		this.layout = layout;
		this.rand = rand;
		this.scrollBarBreite = scrollBarBreite;
		this.scrollBar = Lo.qi(XScrollBar.class, scrollBarControl);
		this.scrollBarFenster = Lo.qi(XWindow.class, scrollBarControl);
		scrollBar.setLineIncrement(ZEILEN_SCHRITT);
		scrollBar.addAdjustmentListener(new ScrollListener());
		scrollBarFenster.setVisible(false);
	}

	/**
	 * Legt die Scrollleiste im Dialog an.
	 *
	 * @param scrollBarBreite Breite der Scrollleiste in Pixeln
	 * @return {@code null}, wenn LibreOffice die Scrollleiste nicht anlegen konnte (der Dialog bleibt dann
	 *         ohne Scrollen benutzbar)
	 */
	static ScrollbarerDialogInhalt erstelle(GuiFactoryCreateParam param, Layout layout, int rand,
			int scrollBarBreite) {
		XControl scrollBarControl = GuiFactory.createControl(param, "com.sun.star.awt.UnoControlScrollBar",
				Map.of("Orientation", ScrollBarOrientation.VERTICAL, "LiveScroll", Boolean.TRUE), null);
		if (scrollBarControl == null) {
			return null;
		}
		return new ScrollbarerDialogInhalt(layout, rand, scrollBarBreite, scrollBarControl);
	}

	/** Neue Innengröße des Dialogs in Pixeln: Scrollleiste anpassen und Layout neu anordnen. */
	void groesseGeaendert(int breite, int hoehe) {
		fensterBreite = breite;
		fensterHoehe = hoehe;
		anordnen();
	}

	private void anordnen() {
		int sichtbareHoehe = fensterHoehe - (rand * 2);
		ScrollBereich bereich = new ScrollBereich(layout.getHeight(), sichtbareHoehe);
		int layoutBreite = fensterBreite - (rand * 2);
		int versatz = 0;

		if (bereich.istScrollenNoetig()) {
			layoutBreite -= scrollBarBreite;
			versatz = bereich.begrenzeVersatz(scrollBar.getValue());
			scrollBar.setValues(versatz, sichtbareHoehe, bereich.inhaltHoehe());
			scrollBar.setBlockIncrement(Math.max(ZEILEN_SCHRITT, sichtbareHoehe - ZEILEN_SCHRITT));
			scrollBarFenster.setPosSize(fensterBreite - scrollBarBreite, 0, scrollBarBreite, fensterHoehe,
					PosSize.POSSIZE);
		}
		scrollBarFenster.setVisible(bereich.istScrollenNoetig());
		layout.layout(new Rectangle(rand, rand - versatz, layoutBreite, sichtbareHoehe));
	}

	private final class ScrollListener implements XAdjustmentListener {
		@Override
		public void adjustmentValueChanged(AdjustmentEvent event) {
			anordnen();
		}

		@Override
		public void disposing(EventObject event) {
			// Scrollleiste wird mit dem Dialog verworfen, nichts freizugeben
		}
	}
}
