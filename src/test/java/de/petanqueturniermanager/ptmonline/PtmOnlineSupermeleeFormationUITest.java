/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.supermelee.meldeliste.TestSuperMeleeMeldeListeErstellen;

/**
 * Supermêlée meldet Einzelspieler und lost jede Spielrunde neu aus: Der Modus Doublette/Triplette bleibt auch bei einem
 * verbundenen Spieltag mit zugeordneten Anmeldungen jederzeit umstellbar und gilt ab der nächsten Spielrunde.
 */
class PtmOnlineSupermeleeFormationUITest extends BaseCalcUITest {

    private static final String DOCUMENT_ID = "e9e9caec-e0b1-4fe0-8fee-a229279b9f73";
    private static final String LEASE_TOKEN = "01234567890123456789012345678901";
    private static final String LOKALE_UUID = "3b0b8a3e-6c52-4f2d-9d57-1c2c7c1d9e10";

    @Test
    void supermeleeModusIstTrotzAnmeldungenNieGesperrt() throws Exception {
        new TestSuperMeleeMeldeListeErstellen(wkingSpreadsheet, doc).initMitAlleDieSpielen(4);
        PtmOnlineRegistrationMapping spieltag = new PtmOnlineRegistrationMapping(wkingSpreadsheet,
                TurnierSystem.SUPERMELEE, 1);
        OnlineTournamentDto turnier = new OnlineTournamentDto();
        turnier.id = "t1";
        turnier.name = "Supermêlée";
        spieltag.verbinden(turnier, new SyncBindingDto(true, DOCUMENT_ID, 1), LEASE_TOKEN);
        spieltag.addMapping(LOKALE_UUID, "r1", 1, "Hans Müller", "Bestätigt");

        assertThat(PtmOnlineFormationsSperre.istGesperrt(wkingSpreadsheet, TurnierSystem.SUPERMELEE)).isFalse();
        assertThat(PtmOnlineFormationsSperre.istAenderbar(wkingSpreadsheet, TurnierSystem.SUPERMELEE)).isTrue();
        assertThatCode(() -> PtmOnlineFormationsSperre.pruefeAenderung(wkingSpreadsheet, TurnierSystem.SUPERMELEE,
                Formation.DOUBLETTE)).doesNotThrowAnyException();
    }
}
