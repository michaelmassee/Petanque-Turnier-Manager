/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.layout;

import java.util.List;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XWindow;

import de.petanqueturniermanager.helper.Lo;

/**
 * Blendet ein ganzes inneres Layout aus, z.B. eine Zeile aus Symbol und Text: Ausgeblendet belegt es keine Höhe und
 * alle beteiligten Controls sind unsichtbar. Für ein einzelnes Control genügt {@link AusblendbaresControlLayout}.
 * Nach {@link #setSichtbar} muss der Aufrufer das Layout neu anfordern, wenn sich die Sichtbarkeit geändert hat.
 *
 * @author Michael Massee
 */
public class AusblendbaresLayout implements Layout {

	private final Layout inneres;
	private final List<XWindow> fenster;
	private volatile boolean sichtbar;

	/**
	 * @param inneres  Layout, das die Controls positioniert
	 * @param controls alle Controls des inneren Layouts, deren Sichtbarkeit umgeschaltet wird
	 * @param sichtbar anfängliche Sichtbarkeit
	 */
	public AusblendbaresLayout(Layout inneres, List<XControl> controls, boolean sichtbar) {
		this.inneres = inneres;
		this.fenster = controls.stream().map(c -> Lo.qi(XWindow.class, c)).toList();
		this.sichtbar = sichtbar;
	}

	/**
	 * Merkt die gewünschte Sichtbarkeit vor; wirksam beim nächsten {@link #layout}.
	 *
	 * @return ob sich die Sichtbarkeit geändert hat (dann Layout neu anfordern)
	 */
	public boolean setSichtbar(boolean neu) {
		boolean geaendert = sichtbar != neu;
		sichtbar = neu;
		return geaendert;
	}

	@Override
	public int layout(Rectangle rect) {
		fenster.forEach(f -> f.setVisible(sichtbar));
		return sichtbar ? inneres.layout(rect) : 0;
	}

	/**
	 * Diese Operation ist nicht erlaubt.
	 */
	@Override
	public void addLayout(Layout layout, int weight) {
		throw new UnsupportedOperationException();
	}

	@Override
	public int getHeight() {
		return sichtbar ? inneres.getHeight() : 0;
	}
}
