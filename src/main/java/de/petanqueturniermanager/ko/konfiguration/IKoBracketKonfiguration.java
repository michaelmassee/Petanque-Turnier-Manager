/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ko.konfiguration;

import de.petanqueturniermanager.basesheet.meldeliste.TeamAnzeige;
import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;

/**
 * Konfiguration für den KO-Turnierbaum.
 * Wird von KoKonfigurationSheet und MaastrichterKonfigurationSheet implementiert,
 * damit KoTurnierbaumSheet keine direkte Abhängigkeit auf einen konkreten Sheet-Typ hat.
 */
public interface IKoBracketKonfiguration extends IBahnVorratKonfiguration {
	int getGruppenGroesse();
	default int getMinLetzteGruppeGroesse() { return KoPropertiesSpalte.DEFAULT_MIN_LETZTE_GRUPPE_GROESSE; }
	TeamAnzeige getSpielbaumTeamAnzeige();
	SpielrundeSpielbahn getSpielbaumSpielbahn();
	boolean isSpielbaumSpielUmPlatz3();
	default boolean isSpielbaumBahnNurRunde1() { return true; }

	/** Anwurf je Partie beim Erzeugen des Baums auslosen; Systeme ohne die Einstellung würfeln nicht. */
	default boolean isAnwurfAuslosen() { return false; }

	// Meldeliste-Struktur (für VLOOKUP-Formeln in den Bracket-Zellen)
	boolean isMeldeListeTeamnameAnzeigen();
	boolean isMeldeListeVereinsnameAnzeigen();
	Formation getMeldeListeFormation();

	// Tab-Farbe KO-Turnierbaum (konfigurierbar, Default aus SheetTabFarben)
	default int getKoTurnierbaumTabFarbe() {
		return SheetTabFarben.KO_TURNIERBAUM;
	}

	// Zellfarben: Default-Werte entsprechen KoPropertiesSpalte-Defaults
	default int getTurnierbaumHeaderFarbe()      { return 0x2544DD; }
	default int getTurnierbaumTeamAFarbe()       { return 0xDCEEFA; }
	default int getTurnierbaumTeamBFarbe()       { return 0xF0F7FF; }
	default int getTurnierbaumSiegerFarbe()      { return 0xFFD700; }
	default int getTurnierbaumBahnFarbe()        { return 0xEEEEEE; }
	default int getTurnierbaumDrittePlatzFarbe() { return 0xCD7F32; }
}
