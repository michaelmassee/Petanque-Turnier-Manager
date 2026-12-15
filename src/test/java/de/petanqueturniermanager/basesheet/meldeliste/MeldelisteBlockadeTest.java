/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.frame.InfobarType;

import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.i18n.I18n;

/** Inhalt der Infoleiste „Meldeliste blockiert“, ohne LibreOffice. */
@DisplayName("Meldeliste blockiert: Inhalt der Infoleiste")
class MeldelisteBlockadeTest {

	@BeforeAll
	static void sprache() {
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	@DisplayName("Gelb, nennt Name und Zeile, bietet „Meldeliste prüfen“ an")
	void nenntNameUndZeile() {
		Inhalt inhalt = MeldelisteBlockade.inhalt("Anna Müller", 7);

		assertThat(inhalt.typ()).isEqualTo(InfobarType.WARNING);
		assertThat(inhalt.text()).contains("Anna Müller", "7").doesNotContain("{0}", "{1}");
		assertThat(inhalt.knoepfe()).extracting(Knopf::kommando)
				.containsExactly(ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_TOOLBAR_MELDELISTE_AKTUALISIEREN);
	}
}
