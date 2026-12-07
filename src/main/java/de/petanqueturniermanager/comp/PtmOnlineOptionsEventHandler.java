/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import java.time.Clock;
import java.util.Arrays;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.ActionEvent;
import com.sun.star.awt.ItemEvent;
import com.sun.star.awt.XActionListener;
import com.sun.star.awt.XButton;
import com.sun.star.awt.XCheckBox;
import com.sun.star.awt.XContainerWindowEventHandler;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XItemListener;
import com.sun.star.awt.TextEvent;
import com.sun.star.awt.XTextComponent;
import com.sun.star.awt.XTextListener;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.DisposedException;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XServiceInfo;
import com.sun.star.lang.XSingleComponentFactory;
import com.sun.star.lib.uno.helper.Factory;
import com.sun.star.lib.uno.helper.WeakBase;
import com.sun.star.registry.XRegistryKey;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoAnzeige;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoErgebnis;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoNachweis;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoPruefung;

/**
 * Event-Handler fuer die "PTM Online"-Seite unter Extras -&gt; Optionen.
 * <p>
 * Verwaltet API-Key und Basis-URL der PTM-Online-Anbindung (siehe {@link LibreOfficePtmOnlineSpeicher}) sowie
 * "Verbindung testen" und "Verbindung trennen". Zeigt, mit welchem Konto und welchem Schlüssel der Rechner verbunden
 * ist; die Angaben werden zwischengespeichert, sofort angezeigt und beim Öffnen der Seite im Hintergrund aktualisiert.
 */
public final class PtmOnlineOptionsEventHandler extends WeakBase implements XServiceInfo, XContainerWindowEventHandler {

	private static final Logger logger = LogManager.getLogger(PtmOnlineOptionsEventHandler.class);

	private static final String IMPLEMENTATION_NAME = PtmOnlineOptionsEventHandler.class.getName();
	private static final String SERVICE_NAME = "de.petanqueturniermanager.PtmOnlineOptionsEventHandler";
	private static final String[] SERVICE_NAMES = { SERVICE_NAME };

	private static final String METHOD_EXTERNAL_EVENT = "external_event";
	private static final String EVENT_INITIALIZE = "initialize";
	private static final String EVENT_BACK = "back";
	private static final String EVENT_OK = "ok";

	private static final String CTL_LABEL = "PtmOnlineLabel";
	private static final String CTL_API_KEY_LABEL = "PtmOnlineApiKeyLabel";
	private static final String CTL_API_KEY_FELD = "PtmOnlineApiKeyFeld";
	private static final String CTL_BASE_URL_LABEL = "PtmOnlineBaseUrlLabel";
	private static final String CTL_BASE_URL_FELD = "PtmOnlineBaseUrlFeld";
	private static final String CTL_VERBINDUNG_TESTEN = "PtmOnlineVerbindungTesten";
	private static final String CTL_TRENNEN = "PtmOnlineTrennen";
	private static final String CTL_STATUS = "PtmOnlineStatus";
	private static final String CTL_AKTIV = "PtmOnlineVerbindungAktiv";
	private static final String CTL_KONTO_LABEL = "PtmOnlineKontoLabel";
	private static final String CTL_KONTO_WERT = "PtmOnlineKontoWert";
	private static final String CTL_SCHLUESSEL_LABEL = "PtmOnlineSchluesselLabel";
	private static final String CTL_SCHLUESSEL_WERT = "PtmOnlineSchluesselWert";

	private final XComponentContext context;

	/** Container, an dessen Controls bereits Listener haengen (verhindert Doppelregistrierung). */
	private XControlContainer listenerContainer;

	/**
	 * Von PTM-Online bestätigte Angaben zu einem eingetippten, noch nicht mit OK gespeicherten Schlüssel. Nur auf dem
	 * LO-Main-Thread gelesen und geschrieben.
	 */
	private PtmOnlineKontoNachweis ausstehenderNachweis;

	public PtmOnlineOptionsEventHandler(XComponentContext context) {
		this.context = context;
	}

	@Override
	public boolean callHandlerMethod(XWindow window, Object eventObject, String method) throws WrappedTargetException {
		if (!METHOD_EXTERNAL_EVENT.equals(method)) {
			return true;
		}
		try {
			String event = AnyConverter.toString(eventObject);
			if (EVENT_INITIALIZE.equals(event) || EVENT_BACK.equals(event)) {
				ladeInOberflaeche(window);
			} else if (EVENT_OK.equals(event)) {
				speichereAusOberflaeche(window);
			}
			return true;
		} catch (Exception e) {
			throw new WrappedTargetException(e, method, this, e);
		}
	}

	@Override
	public String[] getSupportedMethodNames() {
		return new String[] { METHOD_EXTERNAL_EVENT };
	}

	private void ladeInOberflaeche(XWindow window) {
		XControlContainer container = container(window);
		setLabel(container, CTL_LABEL, I18n.get("ptmonline.optionen.bereich"));
		setLabel(container, CTL_AKTIV, I18n.get("ptmonline.optionen.verbindung_aktiv"));
		setLabel(container, CTL_API_KEY_LABEL, I18n.get("ptmonline.optionen.label.apikey"));
		setLabel(container, CTL_BASE_URL_LABEL, I18n.get("ptmonline.optionen.label.baseurl"));
		setLabel(container, CTL_KONTO_LABEL, I18n.get("ptmonline.optionen.label.konto"));
		setLabel(container, CTL_SCHLUESSEL_LABEL, I18n.get("ptmonline.optionen.label.schluessel"));
		setLabel(container, CTL_VERBINDUNG_TESTEN, I18n.get("ptmonline.optionen.btn.testen"));
		setLabel(container, CTL_TRENNEN, I18n.get("ptmonline.optionen.btn.trennen"));

		var zugangsdaten = speicher().laden();
		ausstehenderNachweis = null;
		XCheckBox aktiv = control(container, CTL_AKTIV, XCheckBox.class);
		if (aktiv != null) aktiv.setState((short) (zugangsdaten.verbindungAktiv() ? 1 : 0));
		setText(container, CTL_API_KEY_FELD, zugangsdaten.apiKey());
		setText(container, CTL_BASE_URL_FELD, zugangsdaten.baseUrl());
		zeigeStandOhneAbfrage(container);
		registriereListener(container);

		if (zugangsdaten.isConfigured()) {
			starteKontoAbfrage(container, new KontoAbfrage(zugangsdaten.apiKey(), zugangsdaten.baseUrl(), false));
		}
	}

	/** OK: Zugangsdaten speichern; für den gespeicherten Schlüssel bestätigte Kontoangaben gleich mit. */
	private void speichereAusOberflaeche(XWindow window) {
		XControlContainer container = container(window);
		String apiKey = getText(container, CTL_API_KEY_FELD);
		var speicher = speicher();
		speicher.speichern(apiKey, getText(container, CTL_BASE_URL_FELD), istAktiv(container));
		if (ausstehenderNachweis != null && ausstehenderNachweis.gehoertZu(apiKey)) {
			speicher.speichereKontoNachweis(ausstehenderNachweis);
		}
		ausstehenderNachweis = null;
	}

	private void registriereListener(XControlContainer container) {
		if (listenerContainer != null && UnoRuntime.areSame(listenerContainer, container)) {
			return;
		}
		registriereActionListener(container, CTL_VERBINDUNG_TESTEN, () -> verbindungTesten(container));
		registriereActionListener(container, CTL_TRENNEN, () -> verbindungTrennen(container));
		registriereAenderungsListener(container, () -> zeigeStandOhneAbfrage(container));
		listenerContainer = container;
	}

	private static void registriereActionListener(XControlContainer container, String name, Runnable aktion) {
		XButton button = control(container, name, XButton.class);
		if (button == null) {
			return;
		}
		button.addActionListener(new XActionListener() {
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

	/** Eingetippter Schlüssel oder Haken „Verbindung aktiv“ geändert: Anzeige passend zum neuen Stand. */
	private static void registriereAenderungsListener(XControlContainer container, Runnable aktion) {
		XTextComponent apiKeyFeld = control(container, CTL_API_KEY_FELD, XTextComponent.class);
		if (apiKeyFeld != null) {
			apiKeyFeld.addTextListener(new XTextListener() {
				@Override
				public void textChanged(TextEvent event) {
					aktion.run();
				}

				@Override
				public void disposing(EventObject event) {
					// nichts zu tun
				}
			});
		}
		XCheckBox aktiv = control(container, CTL_AKTIV, XCheckBox.class);
		if (aktiv != null) {
			aktiv.addItemListener(new XItemListener() {
				@Override
				public void itemStateChanged(ItemEvent event) {
					aktion.run();
				}

				@Override
				public void disposing(EventObject event) {
					// nichts zu tun
				}
			});
		}
	}

	/** Prüft die eingetragenen Zugangsdaten, auch wenn „Verbindung aktiv“ nicht angehakt ist (dann mit Hinweis). */
	private void verbindungTesten(XControlContainer container) {
		String apiKey = getText(container, CTL_API_KEY_FELD);
		if (apiKey.isBlank()) {
			zeigeStandOhneAbfrage(container);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("ptmonline.optionen.test.kein_apikey"));
			return;
		}
		starteKontoAbfrage(container,
				new KontoAbfrage(apiKey, getText(container, CTL_BASE_URL_FELD), true));
	}

	/**
	 * Eine Kontoabfrage. Der Haken „Verbindung aktiv“ gehört bewusst nicht dazu: Er kann während der Abfrage
	 * umgeschaltet werden, Anzeige und Meldung richten sich nach dem Stand beim Eintreffen der Antwort.
	 *
	 * @param mitMeldung Ergebnis zusätzlich als Meldungsfenster (Knopf „Verbindung testen“), nicht beim Öffnen der Seite
	 */
	private record KontoAbfrage(String apiKey, String baseUrl, boolean mitMeldung) {
	}

	/**
	 * Fragt das Konto zum Schlüssel ab. Netzwerk-I/O darf den LO-Main-Thread nicht blockieren, daher off-thread; das
	 * Ergebnis wird per {@link LoMainThread#post} zurück auf den Main-Thread marshalliert, bevor UI-Controls angefasst
	 * werden.
	 */
	private void starteKontoAbfrage(XControlContainer container, KontoAbfrage abfrage) {
		zeige(container, standOhneAbfrage(container).mitStatus(I18n.get("ptmonline.optionen.test.laeuft")));
		Thread worker = new Thread(() -> {
			PtmOnlineKontoErgebnis ergebnis = PtmOnlineKontoPruefung.pruefe(abfrage.apiKey(), abfrage.baseUrl(),
					Clock.systemUTC());
			LoMainThread.post(context, () -> verarbeiteErgebnis(container, abfrage, ergebnis));
		}, "PTM-Online-Kontoabfrage");
		worker.start();
	}

	private void verarbeiteErgebnis(XControlContainer container, KontoAbfrage abfrage, PtmOnlineKontoErgebnis ergebnis) {
		PtmOnlineKontoNachweis bisher = nachweisFuer(abfrage.apiKey());
		uebernimm(abfrage.apiKey(), ergebnis);
		boolean aktiv = zeigeErgebnisAufSeite(container, abfrage, ergebnis, bisher);
		if (abfrage.mitMeldung()) {
			zeigeMeldung(ergebnis, aktiv);
		}
	}

	/**
	 * @return Haken „Verbindung aktiv“ jetzt; ist die Seite inzwischen geschlossen, der gespeicherte Stand (nach OK
	 *         der übernommene, nach Abbrechen der bisherige)
	 */
	private boolean zeigeErgebnisAufSeite(XControlContainer container, KontoAbfrage abfrage,
			PtmOnlineKontoErgebnis ergebnis, PtmOnlineKontoNachweis bisher) {
		try {
			boolean aktiv = istAktiv(container);
			if (abfrage.apiKey().equals(getText(container, CTL_API_KEY_FELD))) {
				zeige(container, PtmOnlineKontoAnzeige.nachAbfrage(ergebnis, aktiv, bisher));
			}
			return aktiv;
		} catch (DisposedException e) {
			logger.debug("Optionsseite PTM Online wurde vor dem Ende der Kontoabfrage geschlossen", e);
			return speicher().laden().verbindungAktiv();
		}
	}

	/**
	 * Merkt sich das Ergebnis. Für den gespeicherten Schlüssel sofort im Speicher; für einen nur eingetippten Schlüssel
	 * bis OK, damit Kontoangaben nie an einem anderen Schlüssel hängen.
	 */
	private void uebernimm(String apiKey, PtmOnlineKontoErgebnis ergebnis) {
		var speicher = speicher();
		boolean gespeicherterSchluessel = apiKey.equals(speicher.laden().apiKey());
		switch (ergebnis) {
		case PtmOnlineKontoErgebnis.Bestaetigt bestaetigt -> {
			if (gespeicherterSchluessel) {
				speicher.speichereKontoNachweis(bestaetigt.nachweis());
			} else {
				ausstehenderNachweis = bestaetigt.nachweis();
			}
		}
		case PtmOnlineKontoErgebnis.SchluesselUngueltig ungueltig -> {
			if (gespeicherterSchluessel) {
				speicher.speichereKontoNachweis(null);
			}
			if (ausstehenderNachweis != null && ausstehenderNachweis.gehoertZu(apiKey)) {
				ausstehenderNachweis = null;
			}
		}
		case PtmOnlineKontoErgebnis.NichtErreichbar nichtErreichbar -> {
			// Bisherige Angaben bleiben gültig, bis PTM-Online etwas anderes sagt.
		}
		}
	}

	private void zeigeMeldung(PtmOnlineKontoErgebnis ergebnis, boolean aktiv) {
		switch (ergebnis) {
		case PtmOnlineKontoErgebnis.Bestaetigt bestaetigt -> {
			String meldung = I18n.get("ptmonline.optionen.test.erfolg.meldung");
			if (!aktiv) {
				meldung += "\n\n" + I18n.get("ptmonline.optionen.test.nicht_aktiv");
			}
			zeigeMeldung(MessageBoxTypeEnum.INFO_OK, meldung);
		}
		case PtmOnlineKontoErgebnis.SchluesselUngueltig ungueltig -> zeigeMeldung(MessageBoxTypeEnum.ERROR_OK,
				I18n.get("ptmonline.optionen.test.ungueltig.meldung"));
		case PtmOnlineKontoErgebnis.NichtErreichbar nichtErreichbar -> zeigeMeldung(MessageBoxTypeEnum.ERROR_OK,
				I18n.get("ptmonline.optionen.test.fehler", nichtErreichbar.meldung()));
		}
	}

	private void zeigeMeldung(MessageBoxTypeEnum typ, String meldung) {
		MessageBox.from(context, typ).caption(I18n.get("ptmonline.optionen.btn.testen")).message(meldung).show();
	}

	private void verbindungTrennen(XControlContainer container) {
		setText(container, CTL_API_KEY_FELD, "");
		setText(container, CTL_BASE_URL_FELD, "");
		ausstehenderNachweis = null;
		speicher().speichern("", "", istAktiv(container));
		zeigeStandOhneAbfrage(container);
	}

	private void zeigeStandOhneAbfrage(XControlContainer container) {
		zeige(container, standOhneAbfrage(container));
	}

	private PtmOnlineKontoAnzeige standOhneAbfrage(XControlContainer container) {
		String apiKey = getText(container, CTL_API_KEY_FELD);
		return PtmOnlineKontoAnzeige.gespeicherterStand(apiKey, istAktiv(container), nachweisFuer(apiKey));
	}

	/** Bestätigte Angaben zum Schlüssel: noch nicht gespeicherte zuerst, sonst die gespeicherten; sonst {@code null}. */
	private PtmOnlineKontoNachweis nachweisFuer(String apiKey) {
		if (ausstehenderNachweis != null && ausstehenderNachweis.gehoertZu(apiKey)) {
			return ausstehenderNachweis;
		}
		return speicher().ladeKontoNachweis().filter(nachweis -> nachweis.gehoertZu(apiKey)).orElse(null);
	}

	private static void zeige(XControlContainer container, PtmOnlineKontoAnzeige anzeige) {
		setLabel(container, CTL_KONTO_WERT, anzeige.konto());
		setLabel(container, CTL_SCHLUESSEL_WERT, anzeige.schluessel());
		setLabel(container, CTL_STATUS, anzeige.status());
	}

	private static boolean istAktiv(XControlContainer container) {
		XCheckBox aktiv = control(container, CTL_AKTIV, XCheckBox.class);
		return aktiv == null || aktiv.getState() == 1;
	}

	private LibreOfficePtmOnlineSpeicher speicher() {
		return new LibreOfficePtmOnlineSpeicher(context);
	}

	// ---- UNO-Control-Hilfsmethoden ----

	private static XControlContainer container(XWindow window) {
		XControlContainer container = UnoRuntime.queryInterface(XControlContainer.class, window);
		if (container == null) {
			throw new IllegalStateException("Optionsseite hat kein XControlContainer");
		}
		return container;
	}

	private static void setLabel(XControlContainer container, String name, String label) {
		XControl control = container.getControl(name);
		if (control == null) {
			return;
		}
		XPropertySet props = UnoRuntime.queryInterface(XPropertySet.class, control.getModel());
		if (props == null) {
			return;
		}
		try {
			props.setPropertyValue("Label", label);
		} catch (Exception e) {
			logger.debug("Label fuer Control {} konnte nicht gesetzt werden", name, e);
		}
	}

	private static void setText(XControlContainer container, String name, String text) {
		XTextComponent textComponent = control(container, name, XTextComponent.class);
		if (textComponent != null) {
			textComponent.setText(text == null ? "" : text);
		}
	}

	private static String getText(XControlContainer container, String name) {
		XTextComponent textComponent = control(container, name, XTextComponent.class);
		return textComponent == null ? "" : textComponent.getText().trim();
	}

	private static <T> T control(XControlContainer container, String name, Class<T> type) {
		XControl control = container.getControl(name);
		return control == null ? null : UnoRuntime.queryInterface(type, control);
	}

	@Override
	public String getImplementationName() {
		return IMPLEMENTATION_NAME;
	}

	@Override
	public boolean supportsService(String name) {
		return Arrays.asList(SERVICE_NAMES).contains(name);
	}

	@Override
	public String[] getSupportedServiceNames() {
		return SERVICE_NAMES;
	}

	public static boolean __writeRegistryServiceInfo(XRegistryKey registryKey) {
		return Factory.writeRegistryServiceInfo(IMPLEMENTATION_NAME, SERVICE_NAMES, registryKey);
	}

	public static XSingleComponentFactory __getComponentFactory(String implementationName) {
		if (IMPLEMENTATION_NAME.equals(implementationName)) {
			return Factory.createComponentFactory(PtmOnlineOptionsEventHandler.class, SERVICE_NAMES);
		}
		return null;
	}
}
