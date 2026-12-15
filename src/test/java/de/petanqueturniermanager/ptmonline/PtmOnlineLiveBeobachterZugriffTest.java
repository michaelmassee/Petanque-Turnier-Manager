/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.awt.XRequestCallback;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.ptmonline.auftrag.versand.VersandStopp;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;

@DisplayName("PTM-Online-Hintergrund: verweigerter Zugriff hält an statt zu wiederholen")
class PtmOnlineLiveBeobachterZugriffTest {

    private static final String TURNIER = "turnier-1";

    /** Nimmt die Meldungen an die Turnierleitung entgegen, die sonst auf dem Main-Thread erschienen. */
    private final XRequestCallback mainThread = mock(XRequestCallback.class);
    private PtmOnlineLiveBeobachter beobachter;

    @BeforeEach
    void beobachterAnlegen() throws Exception {
        XComponentContext kontext = mock(XComponentContext.class);
        XMultiComponentFactory serviceManager = mock(XMultiComponentFactory.class);
        when(kontext.getServiceManager()).thenReturn(serviceManager);
        when(serviceManager.createInstanceWithContext(anyString(), any())).thenReturn(mainThread);
        beobachter = PtmOnlineLiveBeobachter.init(kontext);
    }

    @AfterEach
    void aufraeumen() {
        PtmOnlineLiveBeobachter.zuruecksetzenFuerTest();
        PtmOnlineAktivitaeten.allesVergessen();
    }

    @Test
    @DisplayName("Versand mit 403: angehalten, kein neuer Versuch, Grund in der Sidebar")
    void versandOhneTurnierzugriffHaeltAn() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");

        beobachtung.reagiere(VersandStopp.KEIN_TURNIERZUGRIFF, null, null, verbindung(), null);

        assertThat(offen(beobachtung)).as("kein neuer Durchlauf vorgemerkt").isFalse();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt())
                .contains(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF.haltText());
        verify(mainThread, times(1)).addCallback(any(), any());
    }

    @Test
    @DisplayName("Ein Netzfehler wird dagegen weiter wiederholt")
    void netzfehlerWirdWiederholt() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");

        beobachtung.reagiere(VersandStopp.NETZ, null, null, verbindung(), null);

        assertThat(offen(beobachtung)).isTrue();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt()).isEmpty();
    }

    @Test
    @DisplayName("Die Turnierleitung wird pro Halt nur einmal informiert")
    void meldetNurEinmal() {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");

        beobachtung.halteWegenZugriff(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG, TURNIER, "Versand");
        beobachtung.halteWegenZugriff(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG, TURNIER, "Abruf");
        beobachtung.halteWegenZugriff(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF, TURNIER, "Abruf");

        verify(mainThread, times(1)).addCallback(any(), any());
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt())
                .contains(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG.haltText());
    }

    @Test
    @DisplayName("Angehalten werden auch keine Ergebnismeldungen mehr abgerufen")
    void keinAbrufNachHalt() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");
        TournamentSyncClient client = mock(TournamentSyncClient.class);
        setzeFeld(beobachtung, "letzterClient", client);
        setzeFeld(beobachtung, "letzteTurnierId", TURNIER);

        beobachtung.halteWegenZugriff(PtmOnlineZugriffsfehler.KEIN_TURNIERZUGRIFF, TURNIER, "Versand");
        beobachtung.holeErgebnismeldungen();

        verify(client, never()).fetchErgebnismeldungen(anyString());
    }

    @Test
    @DisplayName("Geänderte Zugangsdaten heben den Halt auf")
    void zugangsdatenHebenHaltAuf() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");
        beobachtung.halteWegenZugriff(PtmOnlineZugriffsfehler.SCHLUESSEL_UNGUELTIG, TURNIER, "Versand");

        beobachtung.zugriffsHaltAufheben();

        assertThat(angehalten(beobachtung)).isFalse();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt()).isEmpty();
    }

    @Test
    @DisplayName("Ein Halt aus anderem Grund bleibt bei geänderten Zugangsdaten bestehen")
    void andererHaltBleibt() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachtung("dok-a");
        beobachtung.reagiere(VersandStopp.BINDUNG_ABGELOEST, null, null, verbindung(), null);

        beobachtung.zugriffsHaltAufheben();

        assertThat(angehalten(beobachtung)).isTrue();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt()).isPresent();
    }

    @Test
    @DisplayName("Mehrere Dokumente: nur das abgewiesene Dokument hält an")
    void nurDasAbgewieseneDokumentHaeltAn() throws Exception {
        PtmOnlineLiveBeobachter.Beobachtung fremd = beobachtung("dok-fremd");
        PtmOnlineLiveBeobachter.Beobachtung eigen = beobachtung("dok-eigen");
        PtmOnlineAktivitaeten.erreicht("dok-eigen", Kanal.VERSAND);

        fremd.reagiere(VersandStopp.KEIN_TURNIERZUGRIFF, null, null, verbindung(), null);
        eigen.reagiere(VersandStopp.FERTIG, null, null, verbindung(), null);

        assertThat(angehalten(fremd)).isTrue();
        assertThat(angehalten(eigen)).isFalse();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-fremd").halt()).isPresent();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-eigen").halt()).isEmpty();
    }

    private PtmOnlineLiveBeobachter.Beobachtung beobachtung(String oid) {
        return beobachter.new Beobachtung(oid, mock(XSpreadsheetDocument.class));
    }

    private static PtmOnlineVerbindung verbindung() {
        return new PtmOnlineVerbindung(null, null, null, null, TURNIER, null);
    }

    private static boolean offen(PtmOnlineLiveBeobachter.Beobachtung beobachtung) throws ReflectiveOperationException {
        return ((AtomicBoolean) feld(beobachtung, "offen")).get();
    }

    private static boolean angehalten(PtmOnlineLiveBeobachter.Beobachtung beobachtung)
            throws ReflectiveOperationException {
        return ((AtomicBoolean) feld(beobachtung, "angehalten")).get();
    }

    private static Object feld(Object objekt, String name) throws ReflectiveOperationException {
        var feld = objekt.getClass().getDeclaredField(name);
        feld.setAccessible(true);
        return feld.get(objekt);
    }

    private static void setzeFeld(Object objekt, String name, Object wert) throws ReflectiveOperationException {
        var feld = objekt.getClass().getDeclaredField(name);
        feld.setAccessible(true);
        feld.set(objekt, wert);
    }
}
