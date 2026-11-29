/*
 * Erstellung : 26.05.2018 / Michael Massee
 **/

package de.petanqueturniermanager.helper.msgbox;

import static com.google.common.base.Preconditions.checkNotNull;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.MessageBoxButtons;
import com.sun.star.awt.MessageBoxType;
import com.sun.star.awt.XMessageBox;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;

public class MessageBox extends AbstractMessageBox {
	private static final Logger logger = LogManager.getLogger(MessageBox.class);

	private static boolean dialogeUeberspringen = false;

	private final MessageBoxTypeEnum type;
	private boolean forceOk = false;
	private String caption = "";
	private String message = "";

	private MessageBox(XComponentContext xContext, MessageBoxTypeEnum type) {
		super(xContext);
		checkNotNull(xContext);
		this.type = checkNotNull(type);
	}

	public static final MessageBox from(XComponentContext xContext, MessageBoxTypeEnum type) {
		return new MessageBox(xContext, type);
	}

	public static final MessageBox from(WorkingSpreadsheet workingSpreadsheet, MessageBoxTypeEnum type) {
		return from(checkNotNull(workingSpreadsheet).getxContext(), type);
	}

	public final MessageBox caption(String caption) {
		this.caption = caption;
		return this;
	}

	public final MessageBox message(String message) {
		this.message = message;
		return this;
	}

	public static void setDialogeUeberspringen(boolean ueberspringen) {
		dialogeUeberspringen = ueberspringen;
	}

	/** Ob Dialoge im Test übersprungen werden; eigene modale Dialoge richten sich ebenfalls danach. */
	public static boolean istDialogeUeberspringen() {
		return dialogeUeberspringen;
	}

	/**
	 * wenn true dann kein Box sondern ja nach msgbox typ, MessageBoxResult ok return
	 *
	 * @param result
	 * @return
	 */
	public final MessageBox forceOk(boolean forceOk) {
		this.forceOk = forceOk;
		return this;
	}

	/**
	 * @return MessageBoxResults
	 */
	public final MessageBoxResult show() {

		if (forceOk || dialogeUeberspringen) {
			switch (type) {
			case QUESTION_YES_NO:
			case WARN_YES_NO:
			case WARN_YES_NO_VORAUSWAHL_NEIN:
			case WARN_YES_NO_CANCEL:
				return MessageBoxResult.YES;
			case QUESTION_OK_CANCEL:
			case WARN_OK_CANCEL:
			case WARN_OK:
			case ERROR_OK:
			case INFO_OK:
				return MessageBoxResult.OK;
			}
		}

		// Log window ausblenden, weil wenn an der gleiche Stelle, wird dieser Dialog überdeckt.
		// Vorigen Sichtbarkeitsstand merken — nur wenn die ProcessBox vorher offen war,
		// wird sie nach dem Dialog wieder eingeblendet. Sonst (z.B. Spieler-DB-Dialoge,
		// die nichts mit Tournament-Runs zu tun haben) bleibt das Log-Fenster zu.
		ProcessBox processBox = ProcessBox.from();
		boolean processBoxWarSichtbar = processBox.istSichtbar();
		processBox.hide();

		MessageBoxResult result = null;
		XMessageBox xMessageBox = null;

		switch (type) {
		case QUESTION_YES_NO:
			xMessageBox = newXMessageBox(MessageBoxType.QUERYBOX, MessageBoxButtons.BUTTONS_YES_NO);
			break;
		case QUESTION_OK_CANCEL:
			xMessageBox = newXMessageBox(MessageBoxType.QUERYBOX, MessageBoxButtons.BUTTONS_OK_CANCEL);
			break;
		case WARN_OK:
			xMessageBox = newXMessageBox(MessageBoxType.WARNINGBOX, MessageBoxButtons.BUTTONS_OK);
			break;
		case WARN_OK_CANCEL:
			xMessageBox = newXMessageBox(MessageBoxType.WARNINGBOX, MessageBoxButtons.BUTTONS_OK_CANCEL);
			break;
		case WARN_YES_NO:
			xMessageBox = newXMessageBox(MessageBoxType.WARNINGBOX, MessageBoxButtons.BUTTONS_YES_NO);
			break;
		case WARN_YES_NO_VORAUSWAHL_NEIN:
			xMessageBox = newXMessageBox(MessageBoxType.WARNINGBOX,
					MessageBoxButtons.BUTTONS_YES_NO | MessageBoxButtons.DEFAULT_BUTTON_NO);
			break;
		case WARN_YES_NO_CANCEL:
			xMessageBox = newXMessageBox(MessageBoxType.WARNINGBOX, MessageBoxButtons.BUTTONS_YES_NO_CANCEL);
			break;
		case ERROR_OK:
			xMessageBox = newXMessageBox(MessageBoxType.ERRORBOX, MessageBoxButtons.BUTTONS_OK);
			break;
		case INFO_OK:
			xMessageBox = newXMessageBox(MessageBoxType.INFOBOX, MessageBoxButtons.BUTTONS_OK);
			break;

		default:
			break;
		}

		if (xMessageBox != null) {
			short msgBoxresult = xMessageBox.execute();
			result = MessageBoxResult.findResult(msgBoxresult);
		}

		if (processBoxWarSichtbar) {
			processBox.visible();
		}

		return result;
	}

	private XMessageBox newXMessageBox(MessageBoxType type, int buttons) {
		XWindowPeer windowPeer = getWindowPeer();
		if (windowPeer != null) {
			return getXMessageBoxFactory().createMessageBox(getWindowPeer(), type, buttons, caption, message);
		}
		return null;
	}

	@Override
	protected Logger getLogger() {
		return logger;
	}

}
