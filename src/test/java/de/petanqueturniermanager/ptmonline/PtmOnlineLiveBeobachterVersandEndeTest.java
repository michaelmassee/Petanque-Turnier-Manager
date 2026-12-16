/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.awt.XRequestCallback;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.PtmOnlineAktivierung;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsArt;
import de.petanqueturniermanager.ptmonline.auftrag.AuftragsBestand;
import de.petanqueturniermanager.ptmonline.auftrag.SyncAuftrag;
import de.petanqueturniermanager.ptmonline.auftrag.versand.AuftragsSender;
import de.petanqueturniermanager.ptmonline.auftrag.versand.SyncAntwort;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;

@DisplayName("PTM-Online-Hintergrund: endet die Beobachtung, geht kein weiterer Auftrag hinaus")
class PtmOnlineLiveBeobachterVersandEndeTest {

    private static final int HTTP_OK = 200;

    private PtmOnlineLiveBeobachter beobachter;
    private boolean warAktiv;

    @BeforeEach
    void beobachterAnlegen() throws Exception {
        XComponentContext kontext = mock(XComponentContext.class);
        XMultiComponentFactory serviceManager = mock(XMultiComponentFactory.class);
        when(kontext.getServiceManager()).thenReturn(serviceManager);
        when(serviceManager.createInstanceWithContext(anyString(), any())).thenReturn(mock(XRequestCallback.class));
        beobachter = PtmOnlineLiveBeobachter.init(kontext);
        warAktiv = PtmOnlineAktivierung.istAktiv();
        setzeAktiv(true);
    }

    @AfterEach
    void aufraeumen() throws ReflectiveOperationException {
        setzeAktiv(warAktiv);
        PtmOnlineLiveBeobachter.zuruecksetzenFuerTest();
        PtmOnlineAktivitaeten.allesVergessen();
    }

    @Test
    @DisplayName("Schreibgeschützt während des Versands: der zweite Auftrag bleibt offen")
    void schreibschutzWaehrendDesVersandsStopptDenRest() {
        PtmOnlineLiveBeobachter.Beobachtung beobachtung = beobachter.new Beobachtung("dok-a",
                mock(XSpreadsheetDocument.class));
        AuftragsBestand bestand = AuftragsBestand.leer();
        SyncAuftrag erster = bestand.erzeuge(AuftragsArt.TEILNAHME, "POST", "/api/x", "{}", "{}");
        SyncAuftrag zweiter = bestand.erzeuge(AuftragsArt.RUNDE, "POST", "/api/y", "{}", "{}");
        List<SyncAuftrag> gesendet = new ArrayList<>();
        AuftragsSender sender = auftrag -> {
            gesendet.add(auftrag);
            // Wie onModeChanged bei einem schreibgeschützt gewordenen Dokument.
            beobachtung.beenden();
            return new SyncAntwort(HTTP_OK, "{}", false);
        };

        assertThatThrownBy(() -> beobachtung.sende(bestand, sender, false)).isInstanceOf(InterruptedException.class);

        assertThat(gesendet).containsExactly(erster);
        assertThat(bestand.zuSenden(false)).containsExactly(zweiter);
        assertThat(bestand.nieGesendete()).as("abgebrochener Auftrag bleibt zurücknehmbar").containsExactly(zweiter);
    }

    private static void setzeAktiv(boolean aktiv) throws ReflectiveOperationException {
        var feld = PtmOnlineAktivierung.class.getDeclaredField("aktiv");
        feld.setAccessible(true);
        feld.setBoolean(null, aktiv);
    }
}
