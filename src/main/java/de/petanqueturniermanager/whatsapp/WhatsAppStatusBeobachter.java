/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.whatsapp;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.comp.GlobalProperties;

/**
 * Beobachtet den Zustand der WhatsApp-Bridge für die Sidebar.
 * <p>
 * Oberste Regel: Die Abfrage darf den Turnierbetrieb nie stören. Deshalb gilt hier (abgesichert durch
 * {@code WhatsAppStatusIsolationKonventionTest}):
 * <ul>
 * <li>genau ein Daemon-Thread für ganz LibreOffice, nur solange Empfänger angemeldet sind;</li>
 * <li>nur ein HTTP-Aufruf an {@code 127.0.0.1} mit kurzen Timeouts – kein Dokument, kein UNO, kein
 * {@code SheetRunner}, keine Neuberechnung;</li>
 * <li>die Bridge wird nie gestartet, und die Sperre des {@link WhatsAppBridgeManager} wird nie genommen;</li>
 * <li>Empfänger werden nur bei geänderter Anzeige benachrichtigt (auf diesem Thread – sie marshallen selbst auf den
 * Main-Thread);</li>
 * <li>jede Exception wird gefangen und nur auf DEBUG geloggt.</li>
 * </ul>
 * Ohne konfigurierte WhatsApp-Chats wird gar nicht abgefragt; die Anzeige ist dann leer (Zeile ausgeblendet).
 */
public final class WhatsAppStatusBeobachter {

	private static final Logger logger = LogManager.getLogger(WhatsAppStatusBeobachter.class);

	static final Duration NORMALES_INTERVALL = Duration.ofSeconds(15);
	static final Duration MAX_INTERVALL = Duration.ofSeconds(60);
	static final Duration VERBINDUNGS_TIMEOUT = Duration.ofMillis(500);
	static final Duration ANTWORT_TIMEOUT = Duration.ofSeconds(1);
	/** Nach so vielen erfolglosen Abfragen in Folge verdoppelt sich das Intervall (bis {@link #MAX_INTERVALL}). */
	static final int FEHLVERSUCHE_JE_STUFE = 3;

	/** Erzeugt die gemeinsame Instanz erst beim ersten Zugriff. */
	private static final class Halter {
		private static final WhatsAppStatusBeobachter INSTANZ = new WhatsAppStatusBeobachter(
				new WhatsAppBridgeClient(
						HttpClient.newBuilder().connectTimeout(VERBINDUNGS_TIMEOUT).build(),
						URI.create("http://127.0.0.1:" + WhatsAppBridgeManager.port()),
						ANTWORT_TIMEOUT),
				() -> GlobalProperties.get().hatWhatsAppChats(),
				WhatsAppBridgeSetup::istEinrichtungAktiv,
				NORMALES_INTERVALL);

		private Halter() {
		}
	}

	private final WhatsAppBridgeClient client;
	private final BooleanSupplier chatsKonfiguriert;
	private final BooleanSupplier einrichtungAktiv;
	private final Duration normalesIntervall;

	private final List<Consumer<Optional<WhatsAppStatusAnzeige>>> empfaenger = new CopyOnWriteArrayList<>();
	private final Object sperre = new Object();
	/** Nur unter {@link #sperre} lesen/schreiben. */
	private ScheduledExecutorService ausfuehrer;
	/** Nur unter {@link #sperre} lesen/schreiben. */
	private ScheduledFuture<?> naechsteAbfrage;

	private volatile Optional<WhatsAppStatusAnzeige> aktuell = Optional.empty();
	/** Auf dem Abfrage-Thread verändert, von {@link #intervall()} gelesen. */
	private final AtomicInteger fehlversucheInFolge = new AtomicInteger();
	/** Von {@link #anstossen()} gesetzt, auf dem Abfrage-Thread zurückgesetzt. */
	private volatile boolean fehlversucheZuruecksetzen;

	WhatsAppStatusBeobachter(WhatsAppBridgeClient client, BooleanSupplier chatsKonfiguriert,
			BooleanSupplier einrichtungAktiv, Duration normalesIntervall) {
		this.client = client;
		this.chatsKonfiguriert = chatsKonfiguriert;
		this.einrichtungAktiv = einrichtungAktiv;
		this.normalesIntervall = normalesIntervall;
	}

	public static WhatsAppStatusBeobachter get() {
		return Halter.INSTANZ;
	}

	/** @return zuletzt ermittelte Anzeige; leer, wenn keine Chats konfiguriert sind oder noch nicht abgefragt wurde */
	public Optional<WhatsAppStatusAnzeige> aktuelleAnzeige() {
		return aktuell;
	}

	/**
	 * Meldet einen Empfänger an; startet bei Bedarf die Abfrage und fragt sofort ab. Der Empfänger wird auf dem
	 * Abfrage-Thread aufgerufen, nur wenn sich die Anzeige ändert.
	 */
	public void anmelden(Consumer<Optional<WhatsAppStatusAnzeige>> neuerEmpfaenger) {
		empfaengerHinzufuegen(neuerEmpfaenger);
		synchronized (sperre) {
			if (ausfuehrer == null) {
				ausfuehrer = Executors.newSingleThreadScheduledExecutor(WhatsAppStatusBeobachter::daemonThread);
			}
			planeAbfrage(Duration.ZERO);
		}
	}

	/** Nimmt einen Empfänger auf, ohne die Abfrage zu starten. */
	void empfaengerHinzufuegen(Consumer<Optional<WhatsAppStatusAnzeige>> neuerEmpfaenger) {
		empfaenger.add(neuerEmpfaenger);
	}

	/** Meldet einen Empfänger ab; ohne Empfänger endet der Abfrage-Thread. */
	public void abmelden(Consumer<Optional<WhatsAppStatusAnzeige>> alterEmpfaenger) {
		empfaenger.remove(alterEmpfaenger);
		synchronized (sperre) {
			if (empfaenger.isEmpty() && ausfuehrer != null) {
				ausfuehrer.shutdownNow();
				ausfuehrer = null;
				naechsteAbfrage = null;
			}
		}
	}

	/**
	 * Fragt sofort ab, z.B. nach einem Login, Post oder einer Installation. Ohne angemeldete Empfänger wirkungslos;
	 * blockiert nie.
	 */
	public void anstossen() {
		synchronized (sperre) {
			if (ausfuehrer != null) {
				fehlversucheZuruecksetzen = true;
				planeAbfrage(Duration.ZERO);
			}
		}
	}

	/** Nur unter {@link #sperre} aufrufen. */
	private void planeAbfrage(Duration verzoegerung) {
		if (ausfuehrer == null || ausfuehrer.isShutdown()) {
			return;
		}
		if (naechsteAbfrage != null) {
			naechsteAbfrage.cancel(false);
		}
		naechsteAbfrage = ausfuehrer.schedule(this::abfragenUndNeuPlanen, verzoegerung.toMillis(),
				TimeUnit.MILLISECONDS);
	}

	private void abfragenUndNeuPlanen() {
		try {
			abfragen();
		} catch (RuntimeException e) {
			logger.debug("WhatsApp-Statusabfrage fehlgeschlagen", e);
		} finally {
			synchronized (sperre) {
				planeAbfrage(intervall());
			}
		}
	}

	/** Fragt einmal ab und benachrichtigt die Empfänger bei geänderter Anzeige. */
	void abfragen() {
		if (fehlversucheZuruecksetzen) {
			fehlversucheZuruecksetzen = false;
			fehlversucheInFolge.set(0);
		}
		Optional<WhatsAppStatusAnzeige> neu = ermittle();
		if (neu.equals(aktuell)) {
			return;
		}
		aktuell = neu;
		for (var e : empfaenger) {
			try {
				e.accept(neu);
			} catch (RuntimeException fehler) {
				logger.debug("Empfänger der WhatsApp-Statusanzeige fehlgeschlagen", fehler);
			}
		}
	}

	private Optional<WhatsAppStatusAnzeige> ermittle() {
		if (!chatsKonfiguriert.getAsBoolean()) {
			fehlversucheInFolge.set(0);
			return Optional.empty();
		}
		if (einrichtungAktiv.getAsBoolean()) {
			return Optional.of(WhatsAppStatusAnzeige.von(WhatsAppStatusAnzeige.Zustand.WIRD_EINGERICHTET));
		}
		try {
			WhatsAppBridgeStatus status = client.status();
			fehlversucheInFolge.set(0);
			return Optional.of(WhatsAppStatusAnzeige.aus(status));
		} catch (WhatsAppBridgeException e) {
			fehlversucheInFolge.incrementAndGet();
			logger.debug("WhatsApp-Bridge für die Statusanzeige nicht abfragbar", e);
			return Optional.of(WhatsAppStatusAnzeige.von(istNichtGestartet(e)
					? WhatsAppStatusAnzeige.Zustand.NICHT_GESTARTET
					: WhatsAppStatusAnzeige.Zustand.REAGIERT_NICHT));
		}
	}

	/** Verbindung abgelehnt = es lauscht niemand auf dem Port; ein Timeout oder eine kaputte Antwort heißt „reagiert nicht“. */
	static boolean istNichtGestartet(Throwable fehler) {
		for (Throwable t = fehler; t != null; t = t.getCause()) {
			if (t instanceof HttpTimeoutException) {
				return false;
			}
			if (t instanceof ConnectException) {
				return true;
			}
		}
		return false;
	}

	/** Normales Intervall, nach je {@link #FEHLVERSUCHE_JE_STUFE} Fehlversuchen verdoppelt, höchstens {@link #MAX_INTERVALL}. */
	Duration intervall() {
		int stufe = fehlversucheInFolge.get() / FEHLVERSUCHE_JE_STUFE;
		Duration intervall = normalesIntervall;
		for (int i = 0; i < stufe && intervall.compareTo(MAX_INTERVALL) < 0; i++) {
			intervall = intervall.multipliedBy(2);
		}
		return intervall.compareTo(MAX_INTERVALL) > 0 ? MAX_INTERVALL : intervall;
	}

	boolean laeuft() {
		synchronized (sperre) {
			return ausfuehrer != null;
		}
	}

	private static Thread daemonThread(Runnable aufgabe) {
		Thread thread = new Thread(aufgabe, "PTM-WhatsApp-Status");
		thread.setDaemon(true);
		return thread;
	}
}
