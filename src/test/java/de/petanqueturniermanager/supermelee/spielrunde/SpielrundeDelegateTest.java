/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.supermelee.spielrunde;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.exception.AlgorithmenException;
import de.petanqueturniermanager.model.MeleeSpielRunde;
import de.petanqueturniermanager.model.Spieler;

class SpielrundeDelegateTest {

    @Test
    void rundeNurAusDoublettenIstDoubletteRunde() throws AlgorithmenException {
        var runde = rundeMitTeamgroessen(2, 2, 2, 2);

        assertThat(SpielrundeDelegate.istNurDoubletteRunde(runde)).isTrue();
    }

    @Test
    void rundeMitEinemTripletteIstKeineDoubletteRunde() throws AlgorithmenException {
        var runde = rundeMitTeamgroessen(2, 2, 3, 3);

        assertThat(SpielrundeDelegate.istNurDoubletteRunde(runde)).isFalse();
    }

    private static MeleeSpielRunde rundeMitTeamgroessen(int... groessen) throws AlgorithmenException {
        var runde = new MeleeSpielRunde(1);
        int naechsteNr = 1;
        for (int groesse : groessen) {
            var spieler = new ArrayList<Spieler>();
            for (int i = 0; i < groesse; i++) {
                spieler.add(Spieler.from(naechsteNr++));
            }
            runde.newTeam().addSpielerWennNichtVorhanden(List.copyOf(spieler));
        }
        return runde;
    }
}
