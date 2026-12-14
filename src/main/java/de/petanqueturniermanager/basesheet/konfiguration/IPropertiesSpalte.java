/*
 * Erstellung 10.11.2019 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.konfiguration;

import de.petanqueturniermanager.basesheet.SheetTabFarben;
import de.petanqueturniermanager.basesheet.meldeliste.MeleeAnmeldungModus;
import de.petanqueturniermanager.basesheet.meldeliste.TeilnehmerListeSortModus;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeGeradeStyle;
import de.petanqueturniermanager.helper.cellstyle.MeldungenHintergrundFarbeUnGeradeStyle;

/**
 * @author Michael Massee
 *
 */
public interface IPropertiesSpalte {

	// ---------------------------------------------------------------
	// Tab-Farben (konfigurierbar, Defaults aus SheetTabFarben)
	// ---------------------------------------------------------------

	default int getMeldelisteTabFarbe() {
		return SheetTabFarben.MELDELISTE;
	}

	default int getTeilnehmerTabFarbe() {
		return SheetTabFarben.TEILNEHMER;
	}

	default int getSpielrundeTabFarbe() {
		return SheetTabFarben.SPIELRUNDE;
	}

	default int getRanglisteTabFarbe() {
		return SheetTabFarben.RANGLISTE;
	}

	default int getDirektvergleichTabFarbe() {
		return SheetTabFarben.DIREKTVERGLEICH;
	}

	// ---------------------------------------------------------------
	// Zellhintergrundfarben
	// ---------------------------------------------------------------

	Integer getMeldeListeHintergrundFarbeGerade();

	MeldungenHintergrundFarbeGeradeStyle getMeldeListeHintergrundFarbeGeradeStyle();

	Integer getMeldeListeHintergrundFarbeUnGerade();

	MeldungenHintergrundFarbeUnGeradeStyle getMeldeListeHintergrundFarbeUnGeradeStyle();

	Integer getMeldeListeHeaderFarbe();

	Integer getRanglisteHintergrundFarbeGerade();

	Integer getRanglisteHintergrundFarbeUnGerade();

	Integer getRanglisteHeaderFarbe();

	String getFusszeileLinks();

	String getFusszeileMitte();

	Integer getMaxAnzTeilnehmerInSpalte();

	String getTurnierlogoUrl();

	default boolean isEditierbareFelder() {
		return true;
	}

	default boolean isMeldelisteExportieren() {
		return false;
	}

	default boolean isSpielrundenExportieren() {
		return false;
	}

	default boolean isTeilnehmerlisteExportieren() {
		return false;
	}

	default boolean isAbschlussSheetExportieren() {
		return false;
	}

	default String getAbschlussSheetName() {
		return "";
	}

	/**
	 * Sortierreihenfolge der Checkin-Liste. Default {@link TeilnehmerListeSortModus#NAME}.
	 * Verwendet dieselbe Modi-Enum wie die Teilnehmerliste.
	 */
	default TeilnehmerListeSortModus getCheckinListeSortModus() {
		return TeilnehmerListeSortModus.NAME;
	}

	/**
	 * Sortierreihenfolge der Teilnehmerliste. Default {@link TeilnehmerListeSortModus#NAME}.
	 */
	default TeilnehmerListeSortModus getTeilnehmerListeSortModus() {
		return TeilnehmerListeSortModus.NAME;
	}

	/**
	 * Sortierreihenfolge der Meldeliste. Default {@link TeilnehmerListeSortModus#NUMMER} – vor
	 * Einführung dieser Option wurde die Meldeliste beim Aktualisieren stets nach Name sortiert,
	 * der Default NUMMER ist somit eine bewusste Verhaltensänderung.
	 */
	default TeilnehmerListeSortModus getMeldelisteSortModus() {
		return TeilnehmerListeSortModus.NUMMER;
	}

	/**
	 * Ob die Mêlée-Anmeldung (Vorab-Liste loser Einzelspieler) eingeschaltet ist. Default
	 * {@code false}. Nur Turniersysteme mit konfigurierbarer Meldeliste-Formation registrieren die
	 * zugehörige Property, siehe
	 * {@code BasePropertiesSpalte#addMeleeAnmeldungProp(java.util.List)}.
	 */
	default boolean isMeleeAnmeldungAktiv() {
		return false;
	}

	/**
	 * Art der Team-Bildung beim Übernehmen der Mêlée-Anmeldung. Default
	 * {@link MeleeAnmeldungModus#EINFACH}.
	 */
	default MeleeAnmeldungModus getMeleeAnmeldungModus() {
		return MeleeAnmeldungModus.EINFACH;
	}

	/**
	 * Ob beim Erzeugen einer Spielrunde der Anwurf je Begegnung ausgewürfelt wird. Default {@code false}; Systeme mit
	 * Anwurf-Spalte registrieren die Property, siehe
	 * {@code BasePropertiesSpalte#addAnwurfAuslosenProp(java.util.List)}.
	 */
	default boolean isAnwurfAuslosen() {
		return false;
	}

	/**
	 * Schaltet „Anwurf auslosen“ ein oder aus.
	 *
	 * @throws UnsupportedOperationException bei Systemen ohne Anwurf-Spalte
	 */
	default void setAnwurfAuslosen(boolean auslosen) {
		throw new UnsupportedOperationException("Turniersystem ohne Anwurf-Spalte");
	}

}
