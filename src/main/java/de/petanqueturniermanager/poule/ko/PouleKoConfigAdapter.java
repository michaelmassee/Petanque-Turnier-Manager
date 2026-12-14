/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.poule.ko;

import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.ko.konfiguration.IKoBracketKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.poule.konfiguration.PouleKonfigurationSheet;

/**
 * Adapter zwischen {@link PouleKonfigurationSheet} und {@link IKoBracketKonfiguration}.
 * <p>
 * Ermöglicht die Nutzung des Poule-Konfigurationssheets als Konfigurationsquelle
 * für {@code KoTurnierbaumSheet}, ohne dass das Poule-System ein eigenes
 * KO-Konfigurationsblatt benötigt.
 * <p>
 * Alle Methoden, für die das Poule-System keine eigene Konfiguration enthält,
 * liefern die in {@link IKoBracketKonfiguration} definierten Standardwerte.
 */
public class PouleKoConfigAdapter implements IKoBracketKonfiguration {

    private final PouleKonfigurationSheet konfigurationSheet;

    public PouleKoConfigAdapter(PouleKonfigurationSheet konfigurationSheet) {
        this.konfigurationSheet = konfigurationSheet;
    }

    @Override
    public int getGruppenGroesse() {
        // Maximale Größe: KO-Bracket wird nicht weiter aufgeteilt
        return 64;
    }

    @Override
    public TeamAnzeige getSpielbaumTeamAnzeige() {
        return konfigurationSheet.getSpielbaumTeamAnzeige();
    }

    @Override
    public SpielrundeSpielbahn getSpielbaumSpielbahn() {
        return SpielrundeSpielbahn.X;
    }

    @Override
    public boolean isSpielbaumSpielUmPlatz3() {
        return false;
    }

    @Override public boolean isAnwurfAuslosen()                { return konfigurationSheet.isAnwurfAuslosen(); }
    @Override public boolean isMeldeListeTeamnameAnzeigen()    { return konfigurationSheet.isMeldeListeTeamnameAnzeigen(); }
    @Override public boolean isMeldeListeVereinsnameAnzeigen() { return konfigurationSheet.isMeldeListeVereinsnameAnzeigen(); }
    @Override public Formation getMeldeListeFormation()        { return konfigurationSheet.getMeldeListeFormation(); }

    @Override public int getKoTurnierbaumTabFarbe()       { return konfigurationSheet.getKoTurnierbaumTabFarbe(); }
    @Override public int getTurnierbaumHeaderFarbe()      { return konfigurationSheet.getTurnierbaumHeaderFarbe(); }
    @Override public int getTurnierbaumTeamAFarbe()       { return konfigurationSheet.getTurnierbaumTeamAFarbe(); }
    @Override public int getTurnierbaumTeamBFarbe()       { return konfigurationSheet.getTurnierbaumTeamBFarbe(); }
    @Override public int getTurnierbaumSiegerFarbe()      { return konfigurationSheet.getTurnierbaumSiegerFarbe(); }
    @Override public int getTurnierbaumBahnFarbe()        { return konfigurationSheet.getTurnierbaumBahnFarbe(); }
    @Override public int getTurnierbaumDrittePlatzFarbe() { return konfigurationSheet.getTurnierbaumDrittePlatzFarbe(); }
}
