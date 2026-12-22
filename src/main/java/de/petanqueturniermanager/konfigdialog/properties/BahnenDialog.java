/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog.properties;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import de.petanqueturniermanager.basesheet.konfiguration.IBahnVorratKonfiguration;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.Dialoggruppe;

/**
 * Alles rund um die Bahnen an einer Stelle: Bahnspalte bzw. Vergabemodus, Bahnvorrat (Anzahl Bahnen) und gesperrte
 * Bahnen. Zeigt nur die Bahn-Properties, die das aktuelle Turniersystem hat.
 */
public class BahnenDialog extends KonfigurationsBereich {

	/** Systeme mit mindestens einer Bahn-Property. */
	private static final Set<TurnierSystem> SYSTEME_MIT_BAHNEN = EnumSet.of(TurnierSystem.SUPERMELEE,
			TurnierSystem.MAASTRICHTER, TurnierSystem.SCHWEIZER, TurnierSystem.JGJ, TurnierSystem.KO,
			TurnierSystem.POULE, TurnierSystem.FORMULEX, TurnierSystem.TRAINING);

	/** Vorrat nach den Spalten-/Modus-Einstellungen, in dieser Reihenfolge. */
	private static final List<String> VORRAT_REIHENFOLGE = List.of(IBahnVorratKonfiguration.KONFIG_PROP_ANZAHL_BAHNEN,
			IBahnVorratKonfiguration.KONFIG_PROP_GESPERRTE_BAHNEN);

	public BahnenDialog(WorkingSpreadsheet currentSpreadsheet) {
		super(currentSpreadsheet);
	}

	/** @return {@code true}, wenn das Turniersystem Bahn-Einstellungen hat */
	public static boolean istVerfuegbar(TurnierSystem turnierSystem) {
		return SYSTEME_MIT_BAHNEN.contains(turnierSystem);
	}

	@Override
	protected Predicate<ConfigProperty<?>> getKonfigFieldFilter() {
		return konfigprop -> konfigprop.istInDialog(Dialoggruppe.BAHNEN);
	}

	@Override
	protected Comparator<ConfigProperty<?>> getKonfigFieldComparator() {
		return bahnenReihenfolge();
	}

	/** Spalten-/Modus-Einstellungen zuerst (in Registrierungsreihenfolge), danach Anzahl und gesperrte Bahnen. */
	static Comparator<ConfigProperty<?>> bahnenReihenfolge() {
		return Comparator.comparingInt(property -> VORRAT_REIHENFOLGE.indexOf(property.getKey()));
	}

	@Override
	protected String getTitle() {
		return I18n.get("dialog.title.bahnen");
	}
}
