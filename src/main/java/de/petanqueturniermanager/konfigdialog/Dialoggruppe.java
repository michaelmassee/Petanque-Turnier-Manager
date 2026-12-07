/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.konfigdialog;

/**
 * Konfigurationsdialog, in dem eine {@link ConfigProperty} angezeigt wird. Jeder Dialog filtert auf genau eine Gruppe;
 * Properties ohne ausdrückliche Gruppe gehören zum allgemeinen Turnier-Dialog.
 * <p>
 * Farben ({@link ConfigPropertyType#COLOR}) und interne Zustandswerte ({@link ConfigProperty#isIntern()}) werden
 * unabhängig von der Gruppe gefiltert.
 */
public enum Dialoggruppe {

	/** Allgemeiner Turnier-Dialog (Default). */
	TURNIER,

	/** Kopf- und Fußzeilen der Seitenvorlagen. */
	KOPF_FUSSZEILE,

	/** Mehrzeiliger Footer unter den Spielrunden. */
	SPIELRUNDE_FOOTER,

	/** Rundenzeitplanung: Startzeit, Zeitlimit, Pausen, Durchgang-Aufteilung. */
	ZEITPLAN,

	/** Alles rund um die Bahnen: Spalte/Modus, Bahnvorrat und gesperrte Bahnen. */
	BAHNEN,

	/** Export und Upload. */
	EXPORT_UPLOAD,

	/** Live-Ansicht und Ergebnismeldung in PTM-Online. */
	PTM_ONLINE
}
