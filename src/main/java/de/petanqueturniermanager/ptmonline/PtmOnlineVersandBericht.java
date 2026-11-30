/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsArt;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandErgebnis;
import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.status.Bedeutung;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;

/**
 * Meldet einen Versandlauf an den Aktivitätsstand des Dokuments ({@link PtmOnlineAktivitaeten}): Beginn mit den
 * Auftragsarten, je angenommener Art einen Protokolleintrag und am Ende eine Störung, falls später erneut gesendet
 * wird. Nur ein vollständig durchgelaufener Versand beendet eine Störung – ein teilweise angenommener Lauf mit
 * wartenden Aufträgen setzt die Schwelle der Infoleiste nicht zurück. Ein Lauf ohne Aufträge meldet nichts. Nicht
 * thread-sicher – gehört zu genau einem Versandlauf.
 */
final class PtmOnlineVersandBericht {

    private static final Logger logger = LogManager.getLogger(PtmOnlineVersandBericht.class);

    private final String oid;
    private final int anzahl;
    private final Map<AuftragsArt, Integer> angenommen = new EnumMap<>(AuftragsArt.class);
    private int verarbeitet;

    private PtmOnlineVersandBericht(String oid, int anzahl) {
        this.oid = oid;
        this.anzahl = anzahl;
    }

    /** Beginnt den Bericht; mit Aufträgen erscheint „Sende …“ als laufender Vorgang. */
    static PtmOnlineVersandBericht beginne(String oid, List<SyncAuftrag> auftraege) {
        if (!auftraege.isEmpty()) {
            String arten = auftraege.stream().map(SyncAuftrag::art).distinct().map(AuftragsArt::anzeige)
                    .collect(Collectors.joining(", "));
            PtmOnlineAktivitaeten.begonnen(oid, I18n.get("sidebar.ptmonline.aktivitaet.sende", arten));
        }
        return new PtmOnlineVersandBericht(oid, auftraege.size());
    }

    /** Je Auftrag mit endgültigem Ausgang (angenommen oder fachlich abgelehnt). */
    void gesendet(VersandErgebnis ergebnis) {
        verarbeitet++;
        if (ergebnis.angenommen()) {
            angenommen.merge(ergebnis.auftrag().art(), 1, Integer::sum);
        }
    }

    /**
     * @param stopp              Grund des Versandendes
     * @param naechsterVersuchMs Abstand des nächsten Versuchs, falls {@link VersandStopp#spaeterErneut()}
     */
    void abgeschlossen(VersandStopp stopp, long naechsterVersuchMs) {
        if (anzahl == 0) {
            return;
        }
        PtmOnlineAktivitaeten.beendet(oid);
        angenommen.forEach(this::meldeAngenommen);
        if (stopp.spaeterErneut()) {
            PtmOnlineAktivitaeten.gestoert(oid, Kanal.VERSAND, grund(stopp),
                    Instant.now().plusMillis(naechsterVersuchMs), anzahl - verarbeitet);
        } else if (verarbeitet > 0) {
            PtmOnlineAktivitaeten.erreicht(oid, Kanal.VERSAND);
        }
    }

    private void meldeAngenommen(AuftragsArt art, int zahl) {
        switch (art) {
            // Routine ohne eigenen Protokolleintrag.
            case TIMER -> logger.debug("PTM-Online: {} Timer-Aufträge angenommen", zahl);
            case ANMELDUNG_ANLEGEN -> {
                logger.info("PTM-Online: {} Meldungen online angelegt", zahl);
                PtmOnlineAktivitaeten.erledigt(oid, I18n.get("sidebar.ptmonline.meldungen_angelegt", zahl),
                        Bedeutung.NENNENSWERT);
            }
            default -> PtmOnlineAktivitaeten.erledigt(oid, I18n.get("sidebar.ptmonline.uebertragen", art.anzeige()),
                    Bedeutung.ROUTINE);
        }
    }

    /** Anzeigetext einer vorübergehenden Störung. */
    static String grund(VersandStopp stopp) {
        return I18n.get("sidebar.ptmonline.stoerung." + stopp.name().toLowerCase(Locale.ROOT));
    }
}
