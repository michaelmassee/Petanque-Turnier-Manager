/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.util.List;
import java.util.Optional;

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
import com.sun.star.awt.XNumericField;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.EventObject;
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
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/**
 * Inhalt der Optionsseite „Mein Verein“ (Extras → Optionen → PétTurnMngr): der eigene Verein und die Bahnen des
 * Platzes; Knöpfe öffnen „Vereinsmannschaften verwalten“ und „Vereinsdaten“. Wählt man einen anderen Verein aus der Liste,
 * zeigt die Seite sofort dessen Angaben. Alles läuft auf dem LO-Main-Thread der Optionsseite.
 */
public final class MeinVereinSeite {

	private static final Logger logger = LogManager.getLogger(MeinVereinSeite.class);

	private static final String CTL_VEREIN = "MeinVerein";
	private static final String CTL_MANNSCHAFTEN_VERWALTEN = "MannschaftenVerwalten";
	private static final String CTL_ANZAHL_BAHNEN = "AnzahlBahnen";
	private static final String CTL_GESPERRTE_BAHNEN = "GesperrteBahnen";
	private static final String CTL_VEREINSDATEN = "Vereinsdaten";

	private final XComponentContext xContext;

	private List<VereinDatensatz> vereine = List.of();
	private Optional<VereinDatensatz> angezeigterVerein = Optional.empty();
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
		zeigeVerein(container, findeInListe(meinVerein));
		registriereListener(container);
	}

	/** OK: Verein abgleichen (notfalls anlegen), dann seine Bahnen speichern. */
	public void speichere(XControlContainer container) {
		Optional<VereinDatensatz> verein = MeinVereinEinstellung.speichere(xContext, text(container, CTL_VEREIN));
		Integer vereinNr = verein.map(VereinDatensatz::nr).orElse(null);
		if (vereinNr == null) {
			return;
		}
		if (!zeigtBahnenVon(vereinNr)) {
			logger.warn("Bahnen nicht gespeichert: angezeigt Verein {}, gespeichert Verein {}",
					angezeigterVerein.map(VereinDatensatz::nr).orElse(null), vereinNr);
			zeigeMeldung(MessageBoxTypeEnum.WARN_OK,
					I18n.get("konfig.mein.verein.bahnen.nicht.gespeichert", verein.get().name()));
			return;
		}
		try {
			speichereBahnen(container, new VereinDatenRepository(SpielerDbConnection.getInstance()), vereinNr);
		} catch (SpielerDbException e) {
			logger.error("Angaben zu Mein Verein konnten nicht gespeichert werden", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
		}
	}

	/**
	 * Stehen in den Feldern die Bahnen dieses Vereins? Sonst würden die Bahnen eines anderen Vereins über seine
	 * geschrieben. Ohne angezeigten Verein gilt das nur für einen gerade neu angelegten – ein schon vorhandener, den die
	 * beim Öffnen geladene Liste nicht kannte, hätte sonst seine Bahnen mit leeren Feldern überschrieben.
	 */
	private boolean zeigtBahnenVon(int vereinNr) {
		return angezeigterVerein.map(VereinDatensatz::nr)
				.map(angezeigt -> angezeigt == vereinNr)
				.orElseGet(() -> vereine.stream().noneMatch(v -> Integer.valueOf(vereinNr).equals(v.nr())));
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

	private void zeigeVerein(XControlContainer container, Optional<VereinDatensatz> verein) {
		angezeigterVerein = verein;
		VereinBahnen bahnen = VereinBahnen.KEINE;
		Integer vereinNr = verein.map(VereinDatensatz::nr).orElse(null);
		if (vereinNr != null) {
			try {
				bahnen = new VereinDatenRepository(SpielerDbConnection.getInstance()).findBahnen(vereinNr);
			} catch (SpielerDbException e) {
				logger.warn("Bahnen von Verein {} nicht lesbar", vereinNr, e);
			}
		}
		XNumericField anzahl = control(container, CTL_ANZAHL_BAHNEN, XNumericField.class);
		if (anzahl != null) {
			anzahl.setValue(bahnen.anzahl());
		}
		setzeText(container, CTL_GESPERRTE_BAHNEN, bahnen.gesperrte());
		boolean inDb = vereinNr != null;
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

	/** Dieselbe Auflösung wie beim Speichern ({@link VereinRepository#waehle}), damit beide denselben Verein treffen. */
	private Optional<VereinDatensatz> findeInListe(String name) {
		return VereinRepository.waehle(vereine, name);
	}

	private void beimMannschaftenVerwalten() {
		try {
			SpielerDbConnection conn = SpielerDbConnection.getInstance();
			new VereinsmannschaftVerwaltenDialog(xContext, new VereinRepository(conn),
					new VereinsmannschaftRepository(conn), angezeigterVerein).zeigen();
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
		registriereKnopf(container, CTL_MANNSCHAFTEN_VERWALTEN, this::beimMannschaftenVerwalten);
		registriereKnopf(container, CTL_VEREINSDATEN, this::beiVereinsdaten);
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
		setzeLabel(container, CTL_MANNSCHAFTEN_VERWALTEN, I18n.get("konfig.mein.verein.mannschaften.verwalten"));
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
