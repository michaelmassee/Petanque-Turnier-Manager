/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.UnoRuntime;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.XChangesBatch;

import de.petanqueturniermanager.onlinesync.PtmOnlineKonto;
import de.petanqueturniermanager.onlinesync.PtmOnlineKontoNachweis;
import de.petanqueturniermanager.onlinesync.PtmOnlineZugang;

/**
 * Speichert die PTM-Online-Zugangsdaten (API-Key, Basis-URL) und die zuletzt bestätigten Kontoangaben im
 * LibreOffice-Konfigurationssystem. Muster: {@link LibreOfficeKiOptionenSpeicher}.
 */
public final class LibreOfficePtmOnlineSpeicher {

	private static final Logger logger = LogManager.getLogger(LibreOfficePtmOnlineSpeicher.class);

	private static final String NODE_PATH = "/org.openoffice.Office.Custom.PetanqueTurnierManager/PtmOnline";
	private static final String PROP_API_KEY = "ApiKey";
	private static final String PROP_BASE_URL = "BaseUrl";
	private static final String PROP_VERBINDUNG_AKTIV = "VerbindungAktiv";
	private static final String DEFAULT_BASE_URL = "https://ptmonline.org";
	private static final String PROP_KONTO_SCHLUESSEL = "KontoSchluessel";
	private static final String PROP_KONTO_BEZEICHNUNG = "KontoBezeichnung";
	private static final String PROP_KONTO_NAME = "KontoName";
	private static final String PROP_KONTO_EMAIL = "KontoEmail";
	private static final String PROP_KONTO_BESTAETIGT_AM = "KontoBestaetigtAm";

	public record Zugangsdaten(String apiKey, String baseUrl, boolean verbindungAktiv) {
		public Zugangsdaten(String apiKey, String baseUrl) {
			this(apiKey, baseUrl, true);
		}
		public boolean isConfigured() {
			return verbindungAktiv && !apiKey.isBlank() && !baseUrl.isBlank();
		}
	}

	/** Nur für Tests: ersetzt die gespeicherten Zugangsdaten, ohne das LibreOffice-Benutzerprofil zu verändern. */
	private static volatile Zugangsdaten testZugangsdaten;

	private final XComponentContext context;

	public LibreOfficePtmOnlineSpeicher(XComponentContext context) {
		this.context = context;
	}

	/** Nur für Tests: {@code null} hebt die Ersetzung wieder auf. */
	public static void setZugangsdatenForTest(Zugangsdaten zugangsdaten) {
		testZugangsdaten = zugangsdaten;
		PtmOnlineAktivierung.setzenFuerTest(zugangsdaten);
	}

	public Zugangsdaten laden() {
		Zugangsdaten ersetzt = testZugangsdaten;
		if (ersetzt != null) {
			return ersetzt;
		}
		XPropertySet props = null;
		try {
			props = konfiguration(false);
			String baseUrl = stringWert(props, PROP_BASE_URL);
			boolean aktiv = true;
			try {
				aktiv = AnyConverter.toBoolean(props.getPropertyValue(PROP_VERBINDUNG_AKTIV));
			} catch (Exception e) {
				// Ältere Konfigurationen ohne diese Option bleiben standardmäßig aktiv.
				logger.debug("Property {} fehlt, Verbindung bleibt aktiv", PROP_VERBINDUNG_AKTIV, e);
			}
			return new Zugangsdaten(stringWert(props, PROP_API_KEY), wirksameBaseUrl(baseUrl), aktiv);
		} catch (Exception e) {
			throw new IllegalStateException("PTM-Online-Zugangsdaten konnten nicht gelesen werden", e);
		} finally {
			dispose(props);
		}
	}

	public void speichern(String apiKey, String baseUrl) {
		speichern(apiKey, baseUrl, true);
	}

	/** Bestätigte Kontoangaben eines anderen Zugangs (Schlüssel oder Server) werden dabei verworfen. */
	public void speichern(String apiKey, String baseUrl, boolean verbindungAktiv) {
		XPropertySet props = null;
		try {
			props = konfiguration(true);
			String neuerSchluessel = apiKey == null ? "" : apiKey;
			props.setPropertyValue(PROP_API_KEY, neuerSchluessel);
			props.setPropertyValue(PROP_BASE_URL, baseUrl == null ? "" : baseUrl);
			props.setPropertyValue(PROP_VERBINDUNG_AKTIV, verbindungAktiv);
			String neuerZugang = new PtmOnlineZugang(neuerSchluessel, wirksameBaseUrl(baseUrl)).fingerabdruck();
			if (!stringWert(props, PROP_KONTO_SCHLUESSEL).equals(neuerZugang)) {
				schreibeKontoNachweis(props, null);
			}
			commit(props);
		} catch (Exception e) {
			throw new IllegalStateException("PTM-Online-Zugangsdaten konnten nicht gespeichert werden", e);
		} finally {
			dispose(props);
		}
		PtmOnlineAktivierung.aktualisieren(context,
				new Zugangsdaten(apiKey == null ? "" : apiKey, wirksameBaseUrl(baseUrl), verbindungAktiv));
	}

	/** Ohne eingetragene Basis-URL gilt der Standard-Server – wie beim Laden. */
	private static String wirksameBaseUrl(String baseUrl) {
		return baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl;
	}

	/** Zuletzt von PTM-Online bestätigte Kontoangaben; leer, wenn nie bestätigt oder ungültig geworden. */
	public Optional<PtmOnlineKontoNachweis> ladeKontoNachweis() {
		if (testZugangsdaten != null) {
			return Optional.empty();
		}
		XPropertySet props = null;
		try {
			props = konfiguration(false);
			String fingerabdruck = stringWert(props, PROP_KONTO_SCHLUESSEL);
			if (fingerabdruck.isEmpty()) {
				return Optional.empty();
			}
			var konto = new PtmOnlineKonto(stringWert(props, PROP_KONTO_BEZEICHNUNG), stringWert(props, PROP_KONTO_NAME),
					stringWert(props, PROP_KONTO_EMAIL));
			return Optional.of(new PtmOnlineKontoNachweis(konto,
					Instant.parse(stringWert(props, PROP_KONTO_BESTAETIGT_AM)), fingerabdruck));
		} catch (DateTimeParseException e) {
			logger.warn("Gespeicherter PTM-Online-Kontonachweis ist unlesbar und wird ignoriert", e);
			return Optional.empty();
		} catch (Exception e) {
			throw new IllegalStateException("PTM-Online-Kontoangaben konnten nicht gelesen werden", e);
		} finally {
			dispose(props);
		}
	}

	/**
	 * Speichert die bestätigten Kontoangaben, unabhängig von den Zugangsdaten.
	 *
	 * @param nachweis {@code null} löscht die gespeicherten Angaben
	 */
	public void speichereKontoNachweis(PtmOnlineKontoNachweis nachweis) {
		if (testZugangsdaten != null) {
			return;
		}
		XPropertySet props = null;
		try {
			props = konfiguration(true);
			schreibeKontoNachweis(props, nachweis);
			commit(props);
		} catch (Exception e) {
			throw new IllegalStateException("PTM-Online-Kontoangaben konnten nicht gespeichert werden", e);
		} finally {
			dispose(props);
		}
	}

	private static void schreibeKontoNachweis(XPropertySet props, PtmOnlineKontoNachweis nachweis)
			throws com.sun.star.uno.Exception {
		boolean vorhanden = nachweis != null;
		props.setPropertyValue(PROP_KONTO_SCHLUESSEL, vorhanden ? nachweis.zugangFingerabdruck() : "");
		props.setPropertyValue(PROP_KONTO_BEZEICHNUNG, vorhanden ? nachweis.konto().schluesselBezeichnung() : "");
		props.setPropertyValue(PROP_KONTO_NAME, vorhanden ? nachweis.konto().name() : "");
		props.setPropertyValue(PROP_KONTO_EMAIL, vorhanden ? nachweis.konto().email() : "");
		props.setPropertyValue(PROP_KONTO_BESTAETIGT_AM, vorhanden ? nachweis.bestaetigtAm().toString() : "");
	}

	private XPropertySet konfiguration(boolean schreiben) throws com.sun.star.uno.Exception {
		if (context == null) {
			throw new com.sun.star.uno.Exception("Kein LibreOffice-Kontext vorhanden", this);
		}
		XMultiComponentFactory factory = context.getServiceManager();
		Object provider = factory.createInstanceWithContext("com.sun.star.configuration.ConfigurationProvider", context);
		XMultiServiceFactory serviceFactory = UnoRuntime.queryInterface(XMultiServiceFactory.class, provider);
		PropertyValue nodePath = new PropertyValue();
		nodePath.Name = "nodepath";
		nodePath.Value = NODE_PATH;
		String service = schreiben
				? "com.sun.star.configuration.ConfigurationUpdateAccess"
				: "com.sun.star.configuration.ConfigurationAccess";
		Object config = serviceFactory.createInstanceWithArguments(service, new Object[] { nodePath });
		XPropertySet props = UnoRuntime.queryInterface(XPropertySet.class, config);
		if (props == null) {
			throw new com.sun.star.uno.Exception("Konfiguration hat kein XPropertySet", this);
		}
		return props;
	}

	private static void commit(XPropertySet props) throws com.sun.star.uno.Exception {
		XChangesBatch batch = UnoRuntime.queryInterface(XChangesBatch.class, props);
		if (batch == null) {
			throw new com.sun.star.uno.Exception("Konfiguration hat kein XChangesBatch", props);
		}
		batch.commitChanges();
	}

	private static void dispose(XPropertySet props) {
		if (props == null) {
			return;
		}
		XComponent component = UnoRuntime.queryInterface(XComponent.class, props);
		if (component != null) {
			component.dispose();
		}
	}

	private static String stringWert(XPropertySet props, String name) {
		try {
			return AnyConverter.toString(props.getPropertyValue(name)).trim();
		} catch (Exception e) {
			logger.debug("String-Property {} nicht lesbar, verwende leeren Wert", name, e);
			return "";
		}
	}
}
