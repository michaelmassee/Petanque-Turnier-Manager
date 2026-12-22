/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper.cellstyle;

import com.sun.star.awt.FontWeight;

import de.petanqueturniermanager.helper.ColorHelper;
import de.petanqueturniermanager.helper.cellvalue.properties.CellProperties;

/** Hinweistext, der einen Fehler nennt: rote fette Schrift, Hintergrund unverändert. */
public class HinweisFehlerStyle extends AbstractCellStyleDef {

	public HinweisFehlerStyle() {
		super(CellStyleDefName.HinweisFehler,
				CellProperties.from().setCharColor(ColorHelper.CHAR_COLOR_RED).setCharWeight(FontWeight.BOLD));
	}
}
