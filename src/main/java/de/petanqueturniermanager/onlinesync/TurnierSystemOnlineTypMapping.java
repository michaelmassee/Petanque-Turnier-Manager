/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.onlinesync;

import java.util.Arrays;
import java.util.Optional;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;

/**
 * Ordnet das lokale {@link TurnierSystem} den passenden {@code type}-/{@code registrationType}-
 * Werten der PTM-Online-API zu (Tabelle {@code tournaments}). Grundlage der Verbinden-Auswahl
 * ({@link OnlineVerbindbarkeit}).
 * <p>
 * Supermelee ist serverseitig <b>kein eigener {@code type}-Wert mehr</b> (Migration
 * {@code 0031_registration_type_supermelee.sql}): dort gilt {@code type="rangliste"} <b>und</b>
 * {@code registrationType="supermelee"}. Für alle anderen Turniersysteme unterscheidet
 * {@code registrationType} Einzel-Anmeldung ({@code "melee"}, lokal die Mêlée-Anmeldeliste) von
 * Team-Anmeldung ({@code "forme"}, lokal die Meldeliste).
 */
public final class TurnierSystemOnlineTypMapping {

	private TurnierSystemOnlineTypMapping() {}

	/** {@code type}-Wert der PTM-Online-API für das gegebene {@link TurnierSystem}, falls unterstützt. */
	public static Optional<String> onlineTyp(TurnierSystem ts) {
		String typ = switch (ts) {
			case SUPERMELEE -> "rangliste";
			case LIGA -> "liga";
			case MAASTRICHTER -> "maastrichter";
			case SCHWEIZER -> "schweizer";
			case JGJ -> "jeder_gegen_jeden";
			case KO -> "ko";
			case POULE -> "poule_ab";
			case KASKADE -> "kaskaden";
			case FORMULEX -> "formule_x";
			case TRIPTETE -> "trip_tete";
			case KEIN, TRAINING -> null;
		};
		return Optional.ofNullable(typ);
	}

	/**
	 * {@code registrationType}-Wert, der zusätzlich zum {@code type} passen muss: Supermêlée immer
	 * {@code supermelee}; sonst entscheidet die Anmeldeart des Dokuments – eine Mêlée-Anmeldeliste passt nur
	 * zu {@code melee}, eine Team-Meldeliste nur zu {@code forme}.
	 */
	public static String onlineRegistrationTyp(TurnierSystem ts, boolean meleeAnmeldung) {
		if (ts == TurnierSystem.SUPERMELEE) {
			return "supermelee";
		}
		return meleeAnmeldung ? "melee" : "forme";
	}

	/**
	 * Umkehrung von {@link #onlineTyp} für ein Dokument ohne Turniersystem: {@code rangliste} ist nur zusammen mit
	 * {@code registrationType="supermelee"} ein Supermêlée, und Supermêlée gibt es nur mit {@code rangliste}.
	 */
	public static Optional<TurnierSystem> turnierSystem(String onlineTyp, String registrationTyp) {
		boolean supermeleeAnmeldung = "supermelee".equals(registrationTyp);
		return Arrays.stream(TurnierSystem.values())
				.filter(ts -> onlineTyp(ts).filter(typ -> typ.equals(onlineTyp)).isPresent())
				.filter(ts -> (ts == TurnierSystem.SUPERMELEE) == supermeleeAnmeldung).findFirst();
	}
}
