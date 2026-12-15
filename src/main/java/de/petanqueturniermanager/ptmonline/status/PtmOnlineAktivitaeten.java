/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.UnoRuntime;

import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;

/**
 * Aktivitätsstand von PTM-Online je Dokument (Schlüssel: OID), nur im Speicher. Jede Änderung benachrichtigt die
 * {@link PtmOnlineAktivitaetsListener}; zeitabhängige Änderungen (laufender Vorgang wird sichtbar, Störung erreicht die
 * Schwelle der Infoleiste) meldet ein eigener Thread „PTM-Online-Status“ nach.
 * <p>
 * Protokolliert wird auf {@code debug}; auf {@code info} nur Beginn und Ende einer Störungsphase. Einen endgültigen
 * Halt protokolliert sein Auslöser mit den Einzelheiten.
 */
public final class PtmOnlineAktivitaeten {

    private static final Logger logger = LogManager.getLogger(PtmOnlineAktivitaeten.class);

    private static final Map<String, PtmOnlineDokumentAktivitaet> STAENDE = new ConcurrentHashMap<>();
    private static final Map<String, ScheduledFuture<?>> NACHMELDUNGEN = new ConcurrentHashMap<>();
    private static final List<PtmOnlineAktivitaetsListener> LISTENER = new CopyOnWriteArrayList<>();
    private static final ScheduledExecutorService ZEITGEBER = zeitgeber();
    private static final Ansicht LEER = new PtmOnlineDokumentAktivitaet(Clock.systemUTC()).ansicht();

    private PtmOnlineAktivitaeten() {
    }

    private static ScheduledExecutorService zeitgeber() {
        var executor = new ScheduledThreadPoolExecutor(1, r -> {
            Thread thread = new Thread(r, "PTM-Online-Status");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    public static String oid(XSpreadsheetDocument xDoc) {
        return UnoRuntime.generateOid(xDoc);
    }

    public static void addListener(PtmOnlineAktivitaetsListener listener) {
        LISTENER.add(listener);
    }

    public static void removeListener(PtmOnlineAktivitaetsListener listener) {
        LISTENER.remove(listener);
    }

    /** Aktueller Stand für die Anzeige; ohne bisherige Aktivität ein leerer Stand. */
    public static Ansicht ansicht(String oid) {
        PtmOnlineDokumentAktivitaet stand = STAENDE.get(oid);
        return stand == null ? LEER : stand.ansicht();
    }

    public static void begonnen(String oid, String vorgang) {
        logger.debug("PTM-Online-Status {}: begonnen – {}", oid, vorgang);
        aendere(oid, stand -> stand.begonnen(vorgang));
    }

    public static void beendet(String oid) {
        aendere(oid, PtmOnlineDokumentAktivitaet::beendet);
    }

    /** PTM-Online hat über diesen Kanal geantwortet (auch bei Routine ohne Protokolleintrag). */
    public static void erreicht(String oid, Kanal kanal) {
        aendere(oid, stand -> erreicht(stand, kanal));
    }

    /** Ein Versand wurde vollständig angenommen: erreicht und erledigt in einem Schritt. */
    public static void uebertragen(String oid, String text, Bedeutung bedeutung) {
        logger.debug("PTM-Online-Status {}: übertragen – {}", oid, text);
        aendere(oid, stand -> {
            erreicht(stand, Kanal.VERSAND);
            stand.erledigt(text, bedeutung);
        });
    }

    private static void erreicht(PtmOnlineDokumentAktivitaet stand, Kanal kanal) {
        if (stand.erreicht(kanal)) {
            logger.info("PTM-Online: wieder erreichbar, Störung beendet");
        }
    }

    /** Ein Vorgang im Dokument ist erledigt, ohne dass dabei übertragen wurde (z.&nbsp;B. Ergebnisse übernommen). */
    public static void erledigt(String oid, String text, Bedeutung bedeutung) {
        logger.debug("PTM-Online-Status {}: erledigt – {}", oid, text);
        aendere(oid, stand -> stand.erledigt(text, bedeutung));
    }

    public static void fehlgeschlagen(String oid, String text) {
        logger.debug("PTM-Online-Status {}: fehlgeschlagen – {}", oid, text);
        aendere(oid, stand -> stand.fehlgeschlagen(text));
    }

    public static void gestoert(String oid, Kanal kanal, String grund, @Nullable Instant naechsterVersuch,
            int wartend) {
        aendere(oid, stand -> {
            if (stand.gestoert(kanal, grund, naechsterVersuch, wartend)) {
                logger.info("PTM-Online: Störung – {}", grund);
            } else {
                logger.debug("PTM-Online-Status {}: weiter gestört – {}, {} wartend, nächster Versuch {}", oid, grund,
                        wartend, naechsterVersuch);
            }
        });
    }

    public static void angehalten(String oid, Halt halt) {
        aendere(oid, stand -> {
            if (stand.angehalten(halt)) {
                // Den Grund protokolliert der Auslöser mit seinen Einzelheiten.
                logger.debug("PTM-Online: Versand angehalten – {}", halt.grund());
            }
        });
    }

    public static void haltAufgehoben(String oid) {
        aendere(oid, PtmOnlineDokumentAktivitaet::haltAufgehoben);
    }

    /**
     * Dokument geschlossen oder Verbindung getrennt: Stand und geplante Nachmeldung verwerfen. Die Listener werden
     * benachrichtigt, damit Sidebar und Infoleiste einen alten Halt oder eine alte Störung nicht weiter zeigen.
     */
    public static void vergessen(String oid) {
        ScheduledFuture<?> geplant = NACHMELDUNGEN.remove(oid);
        if (geplant != null) {
            geplant.cancel(false);
        }
        if (STAENDE.remove(oid) != null) {
            logger.debug("PTM-Online-Status {}: verworfen", oid);
            benachrichtige(oid);
        }
    }

    private static PtmOnlineDokumentAktivitaet stand(String oid) {
        return STAENDE.computeIfAbsent(oid, schluessel -> new PtmOnlineDokumentAktivitaet(Clock.systemUTC()));
    }

    private static void aendere(String oid, Consumer<PtmOnlineDokumentAktivitaet> aenderung) {
        aenderung.accept(stand(oid));
        melde(oid);
    }

    private static void melde(String oid) {
        benachrichtige(oid);
        planeNachmeldung(oid);
    }

    private static void benachrichtige(String oid) {
        for (PtmOnlineAktivitaetsListener listener : LISTENER) {
            try {
                listener.aktivitaetGeaendert(oid);
            } catch (RuntimeException e) {
                // Die Anzeige darf den Versand nie stören.
                logger.error("PTM-Online-Status: Listener fehlgeschlagen", e);
            }
        }
    }

    private static void planeNachmeldung(String oid) {
        PtmOnlineDokumentAktivitaet stand = STAENDE.get(oid);
        if (stand == null) {
            return;
        }
        Optional<Duration> bis = stand.naechsteAenderung();
        ScheduledFuture<?> bisher = bis.isPresent()
                ? NACHMELDUNGEN.put(oid, ZEITGEBER.schedule(() -> nachmelden(oid), bis.get().toMillis() + 1,
                        TimeUnit.MILLISECONDS))
                : NACHMELDUNGEN.remove(oid);
        if (bisher != null) {
            bisher.cancel(false);
        }
    }

    private static void nachmelden(String oid) {
        NACHMELDUNGEN.remove(oid);
        if (STAENDE.containsKey(oid)) {
            melde(oid);
        }
    }

    /** PTM-Online beendet (deaktiviert, Plugin-Ende): alle Stände verwerfen und die Anzeigen abräumen lassen. */
    public static void allesVergessen() {
        List.copyOf(STAENDE.keySet()).forEach(PtmOnlineAktivitaeten::vergessen);
    }

    /** Nur für Tests: ob für das Dokument ein Stand geführt wird. */
    static boolean hatStand(String oid) {
        return STAENDE.containsKey(oid);
    }
}
