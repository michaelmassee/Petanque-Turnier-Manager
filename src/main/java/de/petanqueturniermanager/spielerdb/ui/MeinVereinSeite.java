/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.TextEvent;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XComboBox;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XListBox;
import com.sun.star.awt.XNumericField;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.EventObject;
import com.sun.star.ui.dialogs.ExecutableDialogResults;
import com.sun.star.ui.dialogs.FolderPicker;
import com.sun.star.ui.dialogs.XFolderPicker2;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.algorithmen.common.BahnSperrliste;
import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsName;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/**
 * Inhalt der Optionsseite „Mein Verein“ (Extras → Optionen → PétTurnMngr): der eigene Verein, die beim
 * Training-Start vorausgewählten Mannschaften, der Startordner der Spielführer-Dateien und die Bahnen des Platzes;
 * Knöpfe öffnen „Vereinsmannschaften verwalten“ und „Vereinsdaten“. Wählt man einen anderen Verein aus der Liste,
 * zeigt die Seite sofort dessen Angaben. Alles läuft auf dem LO-Main-Thread der Optionsseite.
 */
public final class MeinVereinSeite {

	private static final Logger logger = LogManager.getLogger(MeinVereinSeite.class);

	private static final String CTL_VEREIN = "MeinVerein";
	private static final String CTL_MANNSCHAFTEN = "Mannschaften";
	private static final String CTL_MANNSCHAFTEN_VERWALTEN = "MannschaftenVerwalten";
	private static final String CTL_ORDNER = "Ordner";
	private static final String CTL_ORDNER_WAEHLEN = "OrdnerWaehlen";
	private static final String CTL_ANZAHL_BAHNEN = "AnzahlBahnen";
	private static final String CTL_GESPERRTE_BAHNEN = "GesperrteBahnen";
	private static final String CTL_VEREINSDATEN = "Vereinsdaten";

	private final XComponentContext xContext;

	private List<VereinDatensatz> vereine = List.of();
	private Optional<VereinDatensatz> angezeigterVerein = Optional.empty();
	private List<VereinsmannschaftDatensatz> mannschaften = List.of();
	/** Container, an dessen Controls die Listener hängen (verhindert Doppelregistrierung). */
	private @Nullable XControlContainer listenerContainer;

	public MeinVereinSeite(XComponentContext xContext) {
		this.xContext = xContext;
	}

	/** Seite öffnen oder „Zurück“: gespeicherte Werte anzeigen. */
	public void lade(XControlContainer container) {
		setzeLabels(container);
		vereine = MeinVereinEinstellung.vereine();
		XComboBox auswahl = control(container, CTL_VEREIN, XComboBox.class);
		if (auswahl != null) {
			auswahl.removeItems((short) 0, auswahl.getItemCount());
			auswahl.addItems(vereine.stream().map(VereinDatensatz::name).toArray(String[]::new), (short) 0);
		}
		String meinVerein = GlobalProperties.get().getMeinVerein();
		setzeText(container, CTL_VEREIN, meinVerein);
		setzeText(container, CTL_ORDNER, GlobalProperties.get().getSpielfuehrerOrdner());
		zeigeVerein(container, findeInListe(meinVerein));
		registriereListener(container);
	}

	/** OK: Verein abgleichen (notfalls anlegen), dann Vorauswahl, Bahnen und Ordner speichern. */
	public void speichere(XControlContainer container) {
		GlobalProperties.get().setSpielfuehrerOrdner(text(container, CTL_ORDNER));
		Optional<VereinDatensatz> verein = MeinVereinEinstellung.speichere(xContext, text(container, CTL_VEREIN));
		Integer vereinNr = verein.map(VereinDatensatz::nr).orElse(null);
		if (vereinNr == null) {
			return;
		}
		try {
			SpielerDbConnection conn = SpielerDbConnection.getInstance();
			if (angezeigterVerein.map(VereinDatensatz::nr).filter(vereinNr::equals).isPresent()) {
				new VereinsmannschaftRepository(conn).setzeVorauswahl(vereinNr, gewaehlteMannschaften(container));
			}
			speichereBahnen(container, new VereinDatenRepository(conn), vereinNr);
		} catch (SpielerDbException e) {
			logger.error("Angaben zu Mein Verein konnten nicht gespeichert werden", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
		}
	}

	private void speichereBahnen(XControlContainer container, VereinDatenRepository repo, int vereinNr)
			throws SpielerDbException {
		String gesperrte = text(container, CTL_GESPERRTE_BAHNEN);
		if (!BahnSperrliste.istGueltig(gesperrte)) {
			zeigeMeldung(MessageBoxTypeEnum.WARN_OK, I18n.get("konfig.mein.verein.bahnen.ungueltig", gesperrte));
			return;
		}
		XNumericField anzahl = control(container, CTL_ANZAHL_BAHNEN, XNumericField.class);
		int bahnen = anzahl == null ? 0 : (int) Math.round(anzahl.getValue());
		repo.speichereBahnen(vereinNr, new VereinBahnen(bahnen, gesperrte));
	}

	/**
	 * Die angehakten Mannschaften. Alle angehakt (oder keine) heißt „keine Vorgabe“: Dann sind beim Start alle
	 * angehakt, auch später angelegte Mannschaften.
	 */
	private Set<Integer> gewaehlteMannschaften(XControlContainer container) {
		XListBox liste = control(container, CTL_MANNSCHAFTEN, XListBox.class);
		if (liste == null) {
			return Set.of();
		}
		Set<Integer> nummern = new HashSet<>();
		for (short index : liste.getSelectedItemsPos()) {
			if (index >= 0 && index < mannschaften.size() && mannschaften.get(index).nr() != null) {
				nummern.add(mannschaften.get(index).nr());
			}
		}
		return nummern.size() == mannschaften.size() ? Set.of() : nummern;
	}

	private void zeigeVerein(XControlContainer container, Optional<VereinDatensatz> verein) {
		angezeigterVerein = verein;
		mannschaften = List.of();
		Set<Integer> vorauswahl = Set.of();
		VereinBahnen bahnen = VereinBahnen.KEINE;
		Integer vereinNr = verein.map(VereinDatensatz::nr).orElse(null);
		if (vereinNr != null) {
			try {
				SpielerDbConnection conn = SpielerDbConnection.getInstance();
				VereinsmannschaftRepository mannschaftRepo = new VereinsmannschaftRepository(conn);
				mannschaften = mannschaftRepo.findByVerein(vereinNr);
				vorauswahl = mannschaftRepo.findVorauswahl(vereinNr);
				bahnen = new VereinDatenRepository(conn).findBahnen(vereinNr);
			} catch (SpielerDbException e) {
				logger.warn("Angaben zu Verein {} nicht lesbar", vereinNr, e);
			}
		}
		XListBox liste = control(container, CTL_MANNSCHAFTEN, XListBox.class);
		if (liste != null) {
			liste.removeItems((short) 0, liste.getItemCount());
			liste.addItems(mannschaften.stream().map(VereinsmannschaftDatensatz::name).toArray(String[]::new),
					(short) 0);
			List<Short> angehakt = new ArrayList<>();
			for (short index = 0; index < mannschaften.size(); index++) {
				if (vorauswahl.isEmpty() || vorauswahl.contains(mannschaften.get(index).nr())) {
					angehakt.add(index);
				}
			}
			short[] indizes = new short[angehakt.size()];
			for (int i = 0; i < indizes.length; i++) {
				indizes[i] = angehakt.get(i);
			}
			liste.selectItemsPos(indizes, true);
		}
		XNumericField anzahl = control(container, CTL_ANZAHL_BAHNEN, XNumericField.class);
		if (anzahl != null) {
			anzahl.setValue(bahnen.anzahl());
		}
		setzeText(container, CTL_GESPERRTE_BAHNEN, bahnen.gesperrte());
		boolean inDb = vereinNr != null;
		aktiviere(container, CTL_MANNSCHAFTEN, inDb);
		aktiviere(container, CTL_MANNSCHAFTEN_VERWALTEN, inDb);
		aktiviere(container, CTL_VEREINSDATEN, inDb);
	}

	/** Eingabe geändert: Steht jetzt ein anderer Verein der DB im Feld, dessen Angaben zeigen. */
	private void beiVereinGeaendert(XControlContainer container) {
		Optional<VereinDatensatz> verein = findeInListe(text(container, CTL_VEREIN));
		if (!verein.map(VereinDatensatz::nr).equals(angezeigterVerein.map(VereinDatensatz::nr))) {
			zeigeVerein(container, verein);
		}
	}

	private Optional<VereinDatensatz> findeInListe(String name) {
		String bereinigt = VereinsName.bereinige(name);
		return vereine.stream().filter(v -> VereinsName.bereinige(v.name()).equalsIgnoreCase(bereinigt)).findFirst();
	}

	private void beimMannschaftenVerwalten(XControlContainer container) {
		try {
			SpielerDbConnection conn = SpielerDbConnection.getInstance();
			new VereinsmannschaftVerwaltenDialog(xContext, new VereinRepository(conn),
					new VereinsmannschaftRepository(conn), angezeigterVerein).zeigen();
			zeigeVerein(container, angezeigterVerein);
		} catch (SpielerDbException | com.sun.star.uno.Exception e) {
			logger.error("Vereinsmannschaften verwalten fehlgeschlagen", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
		}
	}

	private void beiVereinsdaten() {
		Integer vereinNr = angezeigterVerein.map(VereinDatensatz::nr).orElse(null);
		if (vereinNr == null) {
			return;
		}
		try {
			new VereinsdatenDialog(xContext, new VereinDatenRepository(SpielerDbConnection.getInstance()), vereinNr,
					angezeigterVerein.get().name()).zeigen();
		} catch (SpielerDbException | com.sun.star.uno.Exception e) {
			logger.error("Vereinsdaten-Dialog fehlgeschlagen", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
		}
	}

	private void beimOrdnerWaehlen(XControlContainer container) {
		XFolderPicker2 auswahl = FolderPicker.create(xContext);
		auswahl.setTitle(I18n.get("training.dateien.ordner.titel"));
		if (auswahl.execute() == ExecutableDialogResults.OK) {
			setzeText(container, CTL_ORDNER, Path.of(URI.create(auswahl.getDirectory())).toString());
		}
	}

	private void registriereListener(XControlContainer container) {
		if (listenerContainer != null && UnoRuntime.areSame(listenerContainer, container)) {
			return;
		}
		XTextComponent verein = control(container, CTL_VEREIN, XTextComponent.class);
		if (verein != null) {
			verein.addTextListener(new XTextListener() {
				@Override
				public void textChanged(TextEvent event) {
					beiVereinGeaendert(container);
				}

				@Override
				public void disposing(EventObject event) {
					// nichts zu tun
				}
			});
		}
		registriereKnopf(container, CTL_MANNSCHAFTEN_VERWALTEN, () -> beimMannschaftenVerwalten(container));
		registriereKnopf(container, CTL_VEREINSDATEN, this::beiVereinsdaten);
		registriereKnopf(container, CTL_ORDNER_WAEHLEN, () -> beimOrdnerWaehlen(container));
		listenerContainer = container;
	}

	private static void registriereKnopf(XControlContainer container, String name, Runnable aktion) {
		XButton knopf = control(container, name, XButton.class);
		if (knopf == null) {
			return;
		}
		knopf.addActionListener(new XActionListener() {
			@Override
			public void actionPerformed(ActionEvent event) {
				aktion.run();
			}

			@Override
			public void disposing(EventObject event) {
				// nichts zu tun
			}
		});
	}

	private static void setzeLabels(XControlContainer container) {
		setzeLabel(container, "MeinVereinLabel", I18n.get("konfig.mein.verein"));
		setzeLabel(container, "MeinVereinHinweis", I18n.get("konfig.mein.verein.hinweis"));
		setzeLabel(container, "MannschaftenLabel", I18n.get("konfig.mein.verein.mannschaften"));
		setzeLabel(container, CTL_MANNSCHAFTEN_VERWALTEN, I18n.get("konfig.mein.verein.mannschaften.verwalten"));
		setzeLabel(container, "OrdnerLabel", I18n.get("konfig.mein.verein.ordner"));
		setzeLabel(container, "BahnenLabel", I18n.get("konfig.mein.verein.bahnen"));
		setzeLabel(container, "GesperrteBahnenLabel", I18n.get("konfig.mein.verein.bahnen.gesperrt"));
		setzeLabel(container, CTL_VEREINSDATEN, I18n.get("konfig.mein.verein.vereinsdaten"));
	}

	private static void setzeLabel(XControlContainer container, String name, String label) {
		XControl control = container.getControl(name);
		if (control == null) {
			return;
		}
		try {
			UnoRuntime.queryInterface(XPropertySet.class, control.getModel()).setPropertyValue("Label", label);
		} catch (com.sun.star.uno.Exception | RuntimeException e) {
			logger.debug("Label für Control {} konnte nicht gesetzt werden", name, e);
		}
	}

	private static String text(XControlContainer container, String name) {
		XTextComponent feld = control(container, name, XTextComponent.class);
		return feld == null ? "" : feld.getText();
	}

	private static void setzeText(XControlContainer container, String name, String wert) {
		XTextComponent feld = control(container, name, XTextComponent.class);
		if (feld != null) {
			feld.setText(wert);
		}
	}

	private static void aktiviere(XControlContainer container, String name, boolean aktiv) {
		XWindow fenster = control(container, name, XWindow.class);
		if (fenster != null) {
			fenster.setEnable(aktiv);
		}
	}

	private static <T> @Nullable T control(XControlContainer container, String name, Class<T> typ) {
		XControl control = container.getControl(name);
		return control == null ? null : UnoRuntime.queryInterface(typ, control);
	}

	private void zeigeMeldung(MessageBoxTypeEnum typ, String text) {
		MessageBox.from(xContext, typ).caption(I18n.get("konfig.mein.verein.titel")).message(text).show();
	}
}
