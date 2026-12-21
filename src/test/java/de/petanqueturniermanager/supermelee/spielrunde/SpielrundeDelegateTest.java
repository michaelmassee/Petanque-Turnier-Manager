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
    void rundeNurAusDoublettenHatAufKeinerSeiteTriplette() throws AlgorithmenException {
        var runde = rundeMitTeamgroessen(2, 2, 2, 2);

        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_A)).isFalse();
        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_B)).isFalse();
    }

    @Test
    void doubletteGegenTripletteNurAufSeiteB() throws AlgorithmenException {
        // Spiel 1: 2 gegen 2, Spiel 2: 2 gegen 3 – Team A bleibt reine Doublette
        var runde = rundeMitTeamgroessen(2, 2, 2, 3);

        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_A)).isFalse();
        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_B)).isTrue();
    }

    @Test
    void triplettenAufBeidenSeiten() throws AlgorithmenException {
        var runde = rundeMitTeamgroessen(3, 3, 2, 2);

        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_A)).isTrue();
        assertThat(SpielrundeDelegate.hatTripletteAufSeite(runde, SpielrundeDelegate.SEITE_B)).isTrue();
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
