package de.petanqueturniermanager.comp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.NachziehenOhneBlattwechselUITest.Turnier;
import de.petanqueturniermanager.helper.sheetsync.SheetSyncListener;

/**
 * Jedes Blatt, das der {@link SheetSyncKatalog} im Hintergrund nachzieht, muss in
 * {@link NachziehenOhneBlattwechselUITest} geprüft werden. Fehlte dort ein Turniersystem, blieb ein Sprung zur
 * Rangliste mitten in der Ergebniseingabe lange unbemerkt.
 */
class NachziehenAbdeckungTest {

	@Test
	void jedesImHintergrundNachgezogeneBlattHatEinenUITestFall() {
		List<String> ohneTestfall = hintergrundEintraege()
				.filter(eintrag -> Stream.of(Turnier.values()).noneMatch(turnier -> turnier.prueft(eintrag)))
				.map(eintrag -> eintrag.getTurnierSystem() + ": " + eintrag.getSchluesselKennung()).toList();

		assertThat(ohneTestfall).as("Im Hintergrund nachgezogene Blätter ohne Fall in "
				+ "NachziehenOhneBlattwechselUITest.Turnier – dort Testdaten und Schlüssel ergänzen").isEmpty();
	}

	@Test
	void katalogEnthaeltHintergrundEintraege() {
		assertThat(hintergrundEintraege()).isNotEmpty();
	}

	private static Stream<SheetSyncListener> hintergrundEintraege() {
		return SheetSyncKatalog.erstelle(mock(XComponentContext.class)).stream()
				.map(SheetSyncKatalog.Eintrag::listener).filter(SheetSyncListener::laeuftImHintergrund);
	}
}
