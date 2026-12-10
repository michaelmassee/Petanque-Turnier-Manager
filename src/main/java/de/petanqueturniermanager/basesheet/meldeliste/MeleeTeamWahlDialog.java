/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.meldeliste;

import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;

/**
 * Auswahl für „Mêlée-Teams ändern“ (E-53): die vier Werte von {@link MeleeTeamWahl}, vorbelegt mit dem Stand des
 * Dokuments. Nur synchron aus {@code ProtocolHandler.dispatch()} aufrufen – der läuft bereits auf dem Hauptthread.
 */
public final class MeleeTeamWahlDialog extends AbstractUnoDialog {

	private static final Logger logger = LogManager.getLogger(MeleeTeamWahlDialog.class);

	private static final int BREITE = 230;
	private static final int RAND = 8;
	private static final int HINWEIS_HOEHE = 36;
	private static final int LISTE_HOEHE = 14;
	private static final int KNOPF_BREITE = 60;
	private static final int KNOPF_HOEHE = 14;
	private static final String LISTE = "lstWahl";

	private final XWindowPeer parentPeer;
	private final MeleeTeamWahl vorbelegung;
	private XPropertySet liste;
	private MeleeTeamWahl ausgewaehlt;

	private MeleeTeamWahlDialog(WorkingSpreadsheet ws, MeleeTeamWahl vorbelegung) {
		super(ws.getxContext());
		this.parentPeer = ws.getContainerWindowPeer();
		this.vorbelegung = vorbelegung;
	}

	/** @return gewählter Wert, leer bei Abbrechen */
	public static Optional<MeleeTeamWahl> zeigen(WorkingSpreadsheet ws, MeleeTeamWahl vorbelegung)
			throws GenerateException {
		try {
			var dialog = new MeleeTeamWahlDialog(ws, vorbelegung);
			dialog.erstelleUndAusfuehren();
			return Optional.ofNullable(dialog.ausgewaehlt);
		} catch (com.sun.star.uno.Exception e) {
			logger.error("Fehler im Dialog „Mêlée-Teams ändern“", e);
			throw new GenerateException(e.getMessage());
		}
	}

	@Override
	protected String getTitel() {
		return I18n.get("msg.caption.melee.teams.aendern");
	}

	@Override
	protected int getBreite() {
		return BREITE;
	}

	@Override
	protected int getHoehe() {
		return RAND + HINWEIS_HOEHE + LISTE_HOEHE + 2 * RAND + KNOPF_HOEHE + RAND;
	}

	@Override
	protected XWindowPeer holeParentPeer() {
		return parentPeer;
	}

	@Override
	protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF, XNameContainer cont,
			XToolkit xToolkit, XWindowPeer peer, XPropertySet dlgProps, XDialog xDialog)
			throws com.sun.star.uno.Exception {
		int innen = BREITE - 2 * RAND;
		label(xMSF, cont, "lblHinweis", I18n.get("melee.teams.aendern.dialog.hinweis"),
				new Rahmen(RAND, RAND, innen, HINWEIS_HOEHE), true);
		liste = Lo.qi(XPropertySet.class, xMSF.createInstance("com.sun.star.awt.UnoControlListBoxModel"));
		liste.setPropertyValue("PositionX", RAND);
		liste.setPropertyValue("PositionY", RAND + HINWEIS_HOEHE);
		liste.setPropertyValue("Width", innen);
		liste.setPropertyValue("Height", LISTE_HOEHE);
		liste.setPropertyValue("Dropdown", Boolean.TRUE);
		MeleeTeamWahl[] werte = MeleeTeamWahl.values();
		String[] eintraege = new String[werte.length];
		for (int i = 0; i < werte.length; i++) {
			eintraege[i] = werte[i].getBezeichnung();
		}
		liste.setPropertyValue("StringItemList", eintraege);
		liste.setPropertyValue("SelectedItems", new short[] { (short) vorbelegung.ordinal() });
		cont.insertByName(LISTE, liste);

		int knopfY = RAND + HINWEIS_HOEHE + LISTE_HOEHE + 2 * RAND;
		int abbrechenX = BREITE - RAND - KNOPF_BREITE;
		button(xMSF, cont, "btnOk", I18n.get("dialog.button.ok"),
				new Rahmen(abbrechenX - RAND - KNOPF_BREITE, knopfY, KNOPF_BREITE, KNOPF_HOEHE),
				(short) PushButtonType.OK_value);
		button(xMSF, cont, "btnAbbrechen", I18n.get("dialog.button.abbrechen"),
				new Rahmen(abbrechenX, knopfY, KNOPF_BREITE, KNOPF_HOEHE), (short) PushButtonType.CANCEL_value);
	}

	@Override
	protected void beiOkGeklickt() throws com.sun.star.uno.Exception {
		short[] gewaehlt = (short[]) liste.getPropertyValue("SelectedItems");
		MeleeTeamWahl[] werte = MeleeTeamWahl.values();
		ausgewaehlt = gewaehlt.length == 1 && gewaehlt[0] >= 0 && gewaehlt[0] < werte.length ? werte[gewaehlt[0]]
				: vorbelegung;
	}
}
