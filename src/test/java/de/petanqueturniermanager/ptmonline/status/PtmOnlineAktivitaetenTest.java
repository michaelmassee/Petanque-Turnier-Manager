/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PTM-Online-Aktivitätsstände aller Dokumente")
class PtmOnlineAktivitaetenTest {

    private final List<PtmOnlineAktivitaetsListener> registriert = new CopyOnWriteArrayList<>();

    @AfterEach
    void aufraeumen() {
        registriert.forEach(PtmOnlineAktivitaeten::removeListener);
        PtmOnlineAktivitaeten.zuruecksetzenFuerTest();
    }

    private void lausche(PtmOnlineAktivitaetsListener listener) {
        registriert.add(listener);
        PtmOnlineAktivitaeten.addListener(listener);
    }

    @Test
    @DisplayName("Stände sind je Dokument getrennt")
    void standJeDokument() {
        PtmOnlineAktivitaeten.gestoert("dok-a", "Keine Verbindung", null, 2);
        PtmOnlineAktivitaeten.uebertragen("dok-b", "Rangliste übertragen", Bedeutung.ROUTINE);

        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").stoerung()).isPresent();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-b").stoerung()).isEmpty();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-b").letzteUebertragung()).isPresent();
        assertThat(PtmOnlineAktivitaeten.ansicht("dok-c").protokoll()).as("unbekanntes Dokument").isEmpty();
    }

    @Test
    @DisplayName("Jede Änderung benachrichtigt mit der OID des Dokuments")
    void benachrichtigtMitOid() {
        List<String> gemeldet = new CopyOnWriteArrayList<>();
        lausche(gemeldet::add);

        PtmOnlineAktivitaeten.erledigt("dok-a", "3 Ergebnisse von Online übernommen", Bedeutung.NENNENSWERT);

        assertThat(gemeldet).containsExactly("dok-a");
    }

    @Test
    @DisplayName("Ein laufender Vorgang wird nach der Mindestdauer nachgemeldet")
    void nachmeldungNachMindestdauer() throws InterruptedException {
        CountDownLatch sichtbar = new CountDownLatch(1);
        lausche(oid -> {
            if (PtmOnlineAktivitaeten.ansicht(oid).aktivitaet().isPresent()) {
                sichtbar.countDown();
            }
        });

        PtmOnlineAktivitaeten.begonnen("dok-a", "Sende Rangliste …");

        assertThat(sichtbar.await(5, TimeUnit.SECONDS)).as("Nachmeldung nach 500 ms").isTrue();
    }

    @Test
    @DisplayName("Ein fehlerhafter Listener stört weder andere Listener noch den Aufrufer")
    void fehlerhafterListener() {
        List<String> gemeldet = new CopyOnWriteArrayList<>();
        lausche(oid -> {
            throw new IllegalStateException("Test");
        });
        lausche(gemeldet::add);

        PtmOnlineAktivitaeten.erreicht("dok-a");

        assertThat(gemeldet).containsExactly("dok-a");
    }

    @Test
    @DisplayName("Vergessen verwirft den Stand eines geschlossenen Dokuments")
    void vergessen() {
        PtmOnlineAktivitaeten.angehalten("dok-a", "Turnier gelöscht");

        PtmOnlineAktivitaeten.vergessen("dok-a");

        assertThat(PtmOnlineAktivitaeten.ansicht("dok-a").halt()).isEmpty();
    }
}
