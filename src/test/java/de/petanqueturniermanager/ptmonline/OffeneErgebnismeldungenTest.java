/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungDto;
import de.petanqueturniermanager.ptmonline.dto.ErgebnismeldungenDto;

/** Rückfrage vor der nächsten Spielrunde (E-52): gezählt werden gelieferte und auf den Gegner wartende Meldungen. */
class OffeneErgebnismeldungenTest {

    private static ErgebnismeldungDto meldung(String id, String state) {
        return new ErgebnismeldungDto(id, 1, List.of("a"), List.of("b"), 13, 7, "Team a", "", state);
    }

    @Test
    void zaehltStrittigeUndAufDenGegnerWartende() {
        var offen = PtmOnlineSpielrundeSync.OffeneErgebnismeldungen.aus(new ErgebnismeldungenDto(true, "running",
                List.of(meldung("m1", "disputed"), meldung("m2", "director")), 2));

        assertThat(offen).isEqualTo(new PtmOnlineSpielrundeSync.OffeneErgebnismeldungen(4, 1, 2));
        assertThat(offen.keine()).isFalse();
    }

    @Test
    void ohneMeldungenOderAbgeschaltetKeineRueckfrage() {
        assertThat(PtmOnlineSpielrundeSync.OffeneErgebnismeldungen
                .aus(new ErgebnismeldungenDto(true, "running", List.of())).keine()).isTrue();
        assertThat(PtmOnlineSpielrundeSync.OffeneErgebnismeldungen
                .aus(new ErgebnismeldungenDto(false, "running", List.of(meldung("m1", null)), 3)).keine()).isTrue();
    }
}
