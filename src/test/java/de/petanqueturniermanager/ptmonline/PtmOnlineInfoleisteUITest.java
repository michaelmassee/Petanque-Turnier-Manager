/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.frame.XInfobarProvider;
import com.sun.star.frame.XModel;
import com.sun.star.sheet.XSpreadsheetDocument;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineDokumentAktivitaet.Ansicht;

/**
 * Infoleiste für einen angehaltenen Versand: erscheint, verschwindet nach dem Aufheben und kommt nach dem Schließen
 * durch die Turnierleitung für dasselbe Problem nicht wieder. Läuft auf dem Testthread, der wie der Main-Thread
 * synchron per UNO-Bridge aufruft.
 * <p>
 * Voraussetzung: Extension muss via {@code ./gradlew reinstallExtension} installiert sein.
 */
@DisplayName("PTM-Online-Infoleiste")
class PtmOnlineInfoleisteUITest extends BaseCalcUITest {

    private XSpreadsheetDocument sichtbar;

    @AfterEach
    void aufraeumen() {
        if (sichtbar != null) {
            OfficeDocumentHelper.closeDoc(sichtbar);
            sichtbar = null;
        }
    }

    @Test
    @DisplayName("Halt zeigt die Infoleiste, Aufheben entfernt sie, geschlossen bleibt sie zu")
    void haltZeigtUndEntferntInfoleiste() throws Exception {
        sichtbar = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
        XInfobarProvider leisten = Lo.qi(XInfobarProvider.class,
                Lo.qi(XModel.class, sichtbar).getCurrentController());
        assertThat(leisten).as("Controller bietet Infoleisten").isNotNull();
        PtmOnlineDokumentAktivitaet aktivitaet = new PtmOnlineDokumentAktivitaet(Clock.systemUTC());

        Inhalt gezeigt = PtmOnlineInfoleiste.aktualisiere(sichtbar, aktivitaet.ansicht(), null);
        assertThat(gezeigt).as("ohne Problem keine Infoleiste").isNull();
        assertThat(leisten.hasInfobar(PtmOnlineInfoleiste.ID)).isFalse();

        aktivitaet.angehalten(new Halt("Turnier gelöscht"));
        Ansicht angehalten = aktivitaet.ansicht();
        gezeigt = PtmOnlineInfoleiste.aktualisiere(sichtbar, angehalten, gezeigt);
        assertThat(gezeigt).extracting(Inhalt::text).isEqualTo("Turnier gelöscht");
        assertThat(leisten.hasInfobar(PtmOnlineInfoleiste.ID)).isTrue();

        leisten.removeInfobar(PtmOnlineInfoleiste.ID);
        gezeigt = PtmOnlineInfoleiste.aktualisiere(sichtbar, angehalten, gezeigt);
        assertThat(leisten.hasInfobar(PtmOnlineInfoleiste.ID)).as("von Hand geschlossen bleibt zu").isFalse();

        aktivitaet.haltAufgehoben();
        gezeigt = PtmOnlineInfoleiste.aktualisiere(sichtbar, aktivitaet.ansicht(), gezeigt);
        assertThat(gezeigt).isNull();

        aktivitaet.angehalten(new Halt("Anderes Dokument hat übernommen"));
        gezeigt = PtmOnlineInfoleiste.aktualisiere(sichtbar, aktivitaet.ansicht(), gezeigt);
        assertThat(leisten.hasInfobar(PtmOnlineInfoleiste.ID)).as("neues Problem zeigt sie wieder").isTrue();

        aktivitaet.haltAufgehoben();
        PtmOnlineInfoleiste.aktualisiere(sichtbar, aktivitaet.ansicht(), gezeigt);
        assertThat(leisten.hasInfobar(PtmOnlineInfoleiste.ID)).as("behoben").isFalse();
    }
}
