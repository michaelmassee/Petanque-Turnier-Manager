/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.beans.PropertyValue;
import com.sun.star.frame.XInfobarProvider;
import com.sun.star.frame.XModel;
import com.sun.star.frame.XStorable;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.UnoRuntime;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;

/**
 * Dieselbe verbundene Datei zweimal offen: bearbeitbar und schreibgeschützt. Nur das bearbeitbare Exemplar gleicht mit
 * PTM-Online ab; das schreibgeschützte wird nicht beobachtet, gibt keinen Lease-Token heraus und zeigt eine
 * Infoleiste. Den Fokus hat dabei das zuletzt geöffnete, schreibgeschützte Exemplar.
 * <p>
 * Voraussetzung: Extension muss via {@code ./gradlew reinstallExtension} installiert sein.
 */
@DisplayName("PTM-Online: schreibgeschützt geöffnetes Dokument")
class PtmOnlineSchreibschutzUITest extends BaseCalcUITest {

    private static final TurnierSystem SYSTEM = TurnierSystem.SCHWEIZER;

    private XSpreadsheetDocument kopie;
    private Path datei;

    @BeforeEach
    void onlineZugangVorhanden() {
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(
                new LibreOfficePtmOnlineSpeicher.Zugangsdaten("test", "http://127.0.0.1"));
    }

    @AfterEach
    void aufraeumen() throws Exception {
        PtmOnlineLiveBeobachter.zuruecksetzenFuerTest();
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(null);
        if (kopie != null) {
            OfficeDocumentHelper.closeDoc(kopie);
            kopie = null;
        }
        if (datei != null) {
            Files.deleteIfExists(datei);
        }
    }

    @Test
    @DisplayName("Schreibgeschütztes Exemplar gleicht nicht ab, das bearbeitbare schon")
    void nurDasBearbeitbareExemplarGleichtAb() throws Exception {
        verbundenesTurnierSpeichern();
        kopie = schreibgeschuetztOeffnen();
        WorkingSpreadsheet wsKopie = new WorkingSpreadsheet(starter.getxComponentContext(), kopie);
        assertThat(PtmOnlineSchreibschutz.istSchreibgeschuetzt(kopie)).as("Kopie").isTrue();
        assertThat(PtmOnlineSchreibschutz.istSchreibgeschuetzt(doc)).as("Original").isFalse();
        assertThat(PtmOnlineVerbindung.hatVerbindung(wsKopie, SYSTEM)).as("Bindung in der Kopie").isTrue();

        PtmOnlineLiveBeobachter beobachter = PtmOnlineLiveBeobachter.init(starter.getxComponentContext());
        beobachter.onLoad(kopie);
        PtmOnlineLiveBeobachter.anstossen(kopie);
        beobachter.onModeChanged(kopie);
        beobachter.onLoad(doc);

        assertThat(beobachtungen(beobachter).keySet()).as("nur das Original wird beobachtet")
                .isEqualTo(Set.of(UnoRuntime.generateOid(doc)));
        assertThatThrownBy(() -> new PtmOnlineRegistrationMapping(wsKopie, SYSTEM, null).getLeaseToken())
                .isInstanceOf(GenerateException.class)
                .hasMessage(I18n.get("ptmonline.fehler.dokument_schreibgeschuetzt"));
        assertThatThrownBy(() -> PtmOnlineVerbindung.ermitteln(wsKopie, SYSTEM))
                .isInstanceOf(GenerateException.class);
        assertThat(new PtmOnlineRegistrationMapping(wkingSpreadsheet, SYSTEM, null).getLeaseToken())
                .as("Lease-Token des Originals").isPresent();

        beobachter.onModeChanged(doc);
        assertThat(beobachtungen(beobachter).keySet()).as("Moduswechsel ohne Schreibschutz behält die Beobachtung")
                .isEqualTo(Set.of(UnoRuntime.generateOid(doc)));
    }

    @Test
    @DisplayName("Infoleiste erscheint nur im schreibgeschützten Exemplar und verschwindet wieder")
    void infoleisteImSchreibgeschuetztenExemplar() throws Exception {
        verbundenesTurnierSpeichern();
        kopie = schreibgeschuetztOeffnen();
        XInfobarProvider leisten = Lo.qi(XInfobarProvider.class,
                Lo.qi(XModel.class, kopie).getCurrentController());
        assertThat(leisten).as("Controller bietet Infoleisten").isNotNull();

        new PtmOnlineSchreibschutz.Hinweis(kopie, true).aktualisiere();
        assertThat(leisten.hasInfobar(PtmOnlineSchreibschutz.INFOLEISTE_ID)).as("gezeigt").isTrue();

        new PtmOnlineSchreibschutz.Hinweis(kopie, false).aktualisiere();
        assertThat(leisten.hasInfobar(PtmOnlineSchreibschutz.INFOLEISTE_ID)).as("entfernt").isFalse();
    }

    private void verbundenesTurnierSpeichern() throws Exception {
        new SchweizerMeldeListeSheetNew(wkingSpreadsheet).createMeldelisteWithParams(Formation.TETE, false, false);
        docPropHelper.setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM, SYSTEM.getId());
        OnlineTournamentDto turnier = new OnlineTournamentDto();
        turnier.id = "t1";
        turnier.name = "Verbundenes Testturnier";
        new PtmOnlineRegistrationMapping(wkingSpreadsheet, SYSTEM, null).verbinden(turnier,
                new SyncBindingDto(true, "e9e9caec-e0b1-4fe0-8fee-a229279b9f73", 1),
                "01234567890123456789012345678901");
        datei = Files.createTempFile("ptm-schreibschutz-", ".ods");
        Lo.qi(XStorable.class, doc).storeAsURL(datei.toUri().toString(), new PropertyValue[0]);
    }

    /** Öffnet die gespeicherte Datei ein zweites Mal, sichtbar (für die Infoleiste) und schreibgeschützt. */
    private XSpreadsheetDocument schreibgeschuetztOeffnen() throws Exception {
        PropertyValue nurLesen = new PropertyValue();
        nurLesen.Name = "ReadOnly";
        nurLesen.Value = Boolean.TRUE;
        XSpreadsheetDocument geladen = Lo.qi(XSpreadsheetDocument.class,
                loader.loadComponentFromURL(datei.toUri().toString(), "_blank", 0, new PropertyValue[] { nurLesen }));
        assertThat(geladen).as("zweites Exemplar").isNotNull();
        assertThat(UnoRuntime.areSame(geladen, doc)).as("eigenes Dokumentmodell").isFalse();
        return geladen;
    }

    private static Map<?, ?> beobachtungen(PtmOnlineLiveBeobachter beobachter) throws Exception {
        var feld = PtmOnlineLiveBeobachter.class.getDeclaredField("beobachtungen");
        feld.setAccessible(true);
        return (Map<?, ?>) feld.get(beobachter);
    }
}
