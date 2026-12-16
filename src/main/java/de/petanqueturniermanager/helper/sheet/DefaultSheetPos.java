/*
 * Erstellung : 13.05.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.sheet;

/**
 * Beim erstellen von sheets diese Position verwenden
 */

public class DefaultSheetPos {

	private DefaultSheetPos() {

	}

	/**
	 * Mêlée-Anmeldung: Vorstufe zur Meldeliste (lose Einzelspieler) und daher – fachlich wie im
	 * Ablauf – vor der Meldeliste einsortiert. Gilt für alle Systeme mit wählbarer Formation
	 * (Schweizer, JGJ, KO, Kaskade, Poule, Formule X), die alle {@link #MELDELISTE} = 0 verwenden.
	 */
	public static final short MELEE_ANMELDUNG = 0;

	public static final short MELDELISTE = 0;
	public static final short SIEGERGELD = 1;
	public static final short PLANUNGSRECHNER = 0;
	public static final short TRAINING_MANNSCHAFTEN = 0;
	public static final short TRAINING_STAMMSPIELER = 1;
	public static final short TRAINING_AUSLOSUNG = 2;
	public static final short SUPERMELEE_TEAMS = 2;
	public static final short SUPERMELEE_ENDRANGLISTE = 3;
	public static final short SUPERMELEE_WORK = 3; // Spielrunden, Spieltag rangliste, Anmeldungen, Teilnehmer, etc

	public static final short MELEE_WORK = 3; // Spielrunden, Spieltag rangliste, Anmeldungen, Teilnehmer, etc

	public static final short LIGA_WORK = 2; // Liga Spielplan
	public static final short LIGA_ENDRANGLISTE = 3;
	public static final short LIGA_TERMINE = 4;
	public static final short LIGA_DIREKTEVERGLEICH = 5;

	public static final short JGJ_WORK = 2; // Jeder gegen Jeden Spielplan
	public static final short JGJ_ENDRANGLISTE = 3;
	public static final short JGJ_DIREKTEVERGLEICH = 4;
	public static final short JGJ_GESAMTRANGLISTE = 6;

	public static final short SCHWEIZER_WORK = 2; // Schweizer Spielrunden
	public static final short SCHWEIZER_ENDRANGLISTE = 3;
	public static final short SCHWEIZER_DIREKTEVERGLEICH = 4;

	public static final short KO_TURNIERBAUM = 2; // K.-O. Turnierbaum

	public static final short MAASTRICHTER_WORK = 2;   // Maastrichter Teilnehmer und andere Arbeitsblätter
	public static final short MAASTRICHTER_FINALE = 4; // Maastrichter A/B/C-Finale-Blätter

	public static final short POULE_WORK      = 2; // Poule Teilnehmer, etc.
	public static final short POULE_RANGLISTE = 3; // Poule Vorrunden-Rangliste
	public static final short POULE_KO        = 4; // Poule KO-Bracket-Blätter (A-Finale, B-Finale)

	public static final short KASKADE_WORK              = 2; // Kaskaden-KO Rundenplan-Sheets
	public static final short KASKADE_GRUPPENRANGLISTE  = 3; // Kaskaden-KO Gruppenrangliste
	public static final short KASKADE_GRUPPEN_UEBERSICHT = 3; // Kaskaden-KO Gruppen-Übersicht (Nr/Name/Gr)
	public static final short KASKADE_FELDER            = 4; // Kaskaden-KO KO-Feld-Sheets (A/B/C/D)

	public static final short TRIPTETE_WORK         = 2; // Trip-Tête Spielplan
	public static final short TRIPTETE_ENDRANGLISTE = 3;

}
