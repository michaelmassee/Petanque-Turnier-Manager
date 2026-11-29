/*
 * Erstellung : 26.05.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.msgbox;

public enum MessageBoxTypeEnum {
	QUESTION_YES_NO, QUESTION_OK_CANCEL, WARN_OK, WARN_YES_NO,
	/** Warnung mit Ja/Nein, bei der „Nein“ vorausgewählt ist – Enter bricht ab. */
	WARN_YES_NO_VORAUSWAHL_NEIN, WARN_YES_NO_CANCEL, WARN_OK_CANCEL, ERROR_OK, INFO_OK
}
