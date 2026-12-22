/*
* Erstellung : 03.04.2018 / Michael Massee
**/

package de.petanqueturniermanager.konfigdialog;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import java.util.function.Consumer;
import java.util.function.Predicate;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;

public class ConfigProperty<V> {

	/** Standardbreite des kompakten Textfeldes in Pixel (reicht für HH:MM). */
	public static final int STANDARD_KOMPAKTE_TEXTFELD_BREITE = 50;

	/** Ab dieser Länge passt die Beschriftung eines Kontrollkästchens nicht mehr sicher in eine Zeile. */
	private static final int MAX_ZEICHEN_EINZEILIGES_KAESTCHEN = 80;

	private final ConfigPropertyType type;
	private final String key;
	private V defaultVal;
	private String description;
	private String shortDescription;
	private Object[] descriptionArgs;
	private boolean intern;      // interner Zustand – nicht in Dialogen anzeigen
	private Dialoggruppe dialoggruppe; // Dialog, in dem die Property angezeigt wird
	private int kompaktesTextfeldBreite; // STRING: > 0 = einzeiliges Textfeld ohne Textarea-Edit-Button mit dieser Breite
	private Predicate<String> validator; // STRING: optionale Format-Validierung (z.B. HH:MM)
	private Predicate<WorkingSpreadsheet> aktivWenn; // optionale Bedingung für die Bedienbarkeit im Dialog
	private Consumer<WorkingSpreadsheet> nachSpeichernAktion;

	protected ConfigProperty(ConfigPropertyType type, String key) {
		this.type = checkNotNull(type);
		this.key = checkNotNull(key);
		intern = false;
		dialoggruppe = Dialoggruppe.TURNIER;
	}

	@SuppressWarnings("unchecked")
	public static <V> ConfigProperty<V> from(ConfigPropertyType type, String key) {
		return (ConfigProperty<V>) new ConfigProperty<>(type, key);
	}

	public String getKey() {
		return this.key;
	}

	public V getDefaultVal() {
		return this.defaultVal;
	}

	public ConfigProperty<V> setDefaultVal(V defaultVal) {
		this.defaultVal = defaultVal;
		return this;
	}

	public String getDescription() {
		if (this.description == null) return null;
		return descriptionArgs == null ? I18n.get(this.description) : I18n.get(this.description, descriptionArgs);
	}

	public ConfigProperty<V> setDescription(String description) {
		this.description = description;
		return this;
	}

	public ConfigProperty<V> setDescription(String description, Object... args) {
		this.description = description;
		this.descriptionArgs = args;
		return this;
	}

	/** Kurze, sichtbare Beschriftung für Konfigurationsdialoge. */
	public ConfigProperty<V> setShortDescription(String shortDescription) {
		this.shortDescription = shortDescription;
		return this;
	}

	/**
	 * Sichtbare, möglichst kurze Beschriftung. Ohne Kurzbeschreibung die erste Zeile der vollständigen Beschreibung:
	 * Die weiteren Zeilen erläutern nur die Auswahlwerte (z.B. „X=Keine Spalte“) und gehören in den Tooltip.
	 */
	public String getLabelText() {
		if (shortDescription != null) {
			return I18n.get(shortDescription);
		}
		String hilfeText = getHelpText();
		int zeilenEnde = hilfeText.indexOf('\n');
		return zeilenEnde < 0 ? hilfeText : hilfeText.substring(0, zeilenEnde).strip().replaceFirst("\\.$", "");
	}

	/** Vollständige Beschreibung für den Tooltip. */
	public String getHelpText() {
		String fullDescription = getDescription();
		return fullDescription != null ? fullDescription : key;
	}

	public ConfigPropertyType getType() {
		return this.type;
	}

	/**
	 * Ob das Label über dem Eingabefeld steht statt daneben. Das Feld belegt im Dialog dann zwei Zeilen; Layout
	 * ({@code StringConfigElement}) und Seitenaufteilung ({@code KonfigurationsPlan}) fragen beide hier nach.
	 */
	public boolean istLabelInEigenerZeile() {
		return false;
	}

	/** Ob die Beschriftung eines Kontrollkästchens so lang ist, dass sie auf zwei Zeilen umgebrochen wird. */
	public final boolean istKaestchenLabelZweizeilig() {
		return type == ConfigPropertyType.BOOLEAN && getLabelText().length() > MAX_ZEICHEN_EINZEILIGES_KAESTCHEN;
	}

	/** Anzahl Feldzeilen, die diese Property im Dialog belegt. */
	public final int getAnzahlDialogZeilen() {
		return istLabelInEigenerZeile() || istKaestchenLabelZweizeilig() ? 2 : 1;
	}

	/**
	 * Markiert diese Property als internen Zustandswert, der nicht in
	 * Konfigurationsdialogen angezeigt werden soll.
	 */
	public ConfigProperty<V> intern() {
		this.intern = true;
		return this;
	}

	public final boolean isIntern() {
		return intern;
	}

	/** Ordnet die Property dem Konfigurationsdialog {@code gruppe} zu (Default {@link Dialoggruppe#TURNIER}). */
	public ConfigProperty<V> inDialog(Dialoggruppe gruppe) {
		this.dialoggruppe = checkNotNull(gruppe);
		return this;
	}

	public final Dialoggruppe getDialoggruppe() {
		return dialoggruppe;
	}

	public final boolean istInDialog(Dialoggruppe gruppe) {
		return dialoggruppe == gruppe;
	}

	/**
	 * Markiert eine {@link ConfigPropertyType#STRING}-Property für die Darstellung als schmales
	 * einzeiliges Textfeld ohne Textarea-Edit-Button (statt der Standard-Darstellung mit Button),
	 * passend für kurze Werte wie eine Uhrzeit.
	 */
	public ConfigProperty<V> kompaktesTextfeld() {
		return kompaktesTextfeld(STANDARD_KOMPAKTE_TEXTFELD_BREITE);
	}

	/**
	 * Wie {@link #kompaktesTextfeld()}, aber mit eigener Feldbreite – für einzeilige Werte, die
	 * mehr Platz brauchen als eine Uhrzeit (z.&nbsp;B. eine Liste gesperrter Bahnen).
	 *
	 * @param breite Feldbreite in Pixel, muss größer 0 sein
	 */
	public ConfigProperty<V> kompaktesTextfeld(int breite) {
		checkArgument(breite > 0, "Feldbreite muss größer 0 sein: %s", breite);
		this.kompaktesTextfeldBreite = breite;
		return this;
	}

	public final boolean isKompaktesTextfeld() {
		return kompaktesTextfeldBreite > 0;
	}

	/** @return Feldbreite des kompakten Textfeldes in Pixel, 0 = kein kompaktes Textfeld */
	public final int getKompaktesTextfeldBreite() {
		return kompaktesTextfeldBreite;
	}

	/**
	 * Registriert eine Format-Validierung für {@link ConfigPropertyType#STRING}-Properties
	 * (z.B. {@code HH:MM}-Uhrzeitformat). Ungültige Eingaben werden vom Dialog beim Tippen
	 * stillschweigend verworfen (nicht persistiert) statt gemeldet — siehe
	 * {@code SimpleTextConfigElement} für die Begründung (kein Fokus-Listener/MessageBox wegen
	 * Freeze-Risiko bei synchronen modalen Dialogen aus UNO-Event-Callbacks).
	 */
	public ConfigProperty<V> validierung(Predicate<String> validator) {
		this.validator = checkNotNull(validator);
		return this;
	}

	public final Predicate<String> getValidator() {
		return validator;
	}

	/**
	 * Registriert eine Bedingung, ob diese Property im Konfigurationsdialog bedienbar ist. Ist die
	 * Bedingung nicht erfüllt, wird das Eingabeelement <b>ausgegraut</b> dargestellt (nicht
	 * ausgeblendet) – der Anwender sieht die Option damit weiterhin, kann sie aber nicht verstellen.
	 * Ohne registrierte Bedingung ist die Property immer bedienbar.
	 */
	public ConfigProperty<V> aktivWenn(Predicate<WorkingSpreadsheet> bedingung) {
		this.aktivWenn = checkNotNull(bedingung);
		return this;
	}

	/**
	 * @param currentSpreadsheet aktuelles Dokument
	 * @return {@code true} wenn das Eingabeelement bedienbar ist
	 */
	public final boolean istAktiv(WorkingSpreadsheet currentSpreadsheet) {
		return aktivWenn == null || aktivWenn.test(currentSpreadsheet);
	}

	public ConfigProperty<V> mitNachSpeichernAktion(Consumer<WorkingSpreadsheet> aktion) {
		this.nachSpeichernAktion = aktion;
		return this;
	}

	public void invokeNachSpeichernAktion(WorkingSpreadsheet ws) {
		if (nachSpeichernAktion != null) {
			nachSpeichernAktion.accept(ws);
		}
	}

}
