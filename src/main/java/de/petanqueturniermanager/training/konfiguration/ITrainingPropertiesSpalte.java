/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training.konfiguration;

import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.basesheet.konfiguration.IPropertiesSpalte;
import de.petanqueturniermanager.basesheet.spielrunde.SpielrundeSpielbahn;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.SpielrundeHintergrundFarbeUnGeradeStyle;

/**
 * Einstellungen des Trainings: Aussehen der Auslosung wie eine Supermêlée-Spielrunde (Farben, Bahnspalte, Anwurf),
 * Kopfzeilen der Seitenvorlage. Das Blatt „Teilnehmer“ nutzt die Farben der Meldeliste.
 */
public interface ITrainingPropertiesSpalte extends IPropertiesSpalte, IBahnVorratKonfiguration {

	Integer getSpielRundeHintergrundFarbeGerade();

	Integer getSpielRundeHintergrundFarbeUnGerade();

	Integer getSpielRundeHeaderFarbe();

	SpielrundeHintergrundFarbeGeradeStyle getSpielRundeHintergrundFarbeGeradeStyle();

	SpielrundeHintergrundFarbeUnGeradeStyle getSpielRundeHintergrundFarbeUnGeradeStyle();

	SpielrundeSpielbahn getSpielrundeSpielbahn();

	/** Spiele des Trainingstags mit denselben Formationen (1 bis 3). */
	int getAnzahlSpiele();

	String getKopfZeileLinks();

	String getKopfZeileMitte();

	String getKopfZeileRechts();
}
