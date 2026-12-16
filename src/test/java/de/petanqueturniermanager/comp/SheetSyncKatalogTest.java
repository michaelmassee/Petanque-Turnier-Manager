/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

class SheetSyncKatalogTest {

	@Test
	void trainingGleichtMannschaftenBeimBlattwechselAb() {
		assertThat(SheetSyncKatalog.erstelle(mock(XComponentContext.class)))
				.filteredOn(eintrag -> eintrag.listener().getTurnierSystem() == TurnierSystem.TRAINING)
				.singleElement().satisfies(eintrag -> assertThat(eintrag.mitPropertyTrigger()).isFalse());
	}
}
