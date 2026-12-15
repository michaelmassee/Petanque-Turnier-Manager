/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.star.awt.XTopWindow;
import com.sun.star.awt.XWindow;
import com.sun.star.frame.XFrame;
import com.sun.star.frame.XModel;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.ui.XSidebar;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.basesheet.meldeliste.Formation;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.LibreOfficePtmOnlineSpeicher;
import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.onlinesync.OnlineTournamentDto;
import de.petanqueturniermanager.ptmonline.PtmOnlineRegistrationMapping;
import de.petanqueturniermanager.ptmonline.dto.SyncBindingDto;
import de.petanqueturniermanager.ptmonline.status.Bedeutung;
import de.petanqueturniermanager.ptmonline.status.Halt;
import de.petanqueturniermanager.ptmonline.status.Kanal;
import de.petanqueturniermanager.ptmonline.status.PtmOnlineAktivitaeten;
import de.petanqueturniermanager.schweizer.meldeliste.SchweizerMeldeListeSheetNew;
import de.petanqueturniermanager.sidebar.PetanqueTurnierManagerPanelFactory;
import de.petanqueturniermanager.sidebar.ptmonline.PtmOnlineSidebarContent.Zeilen;

/**
 * Der PTM-Online-Aktivitätsstand ist dokumentbezogen: Bei zwei gleichzeitig offenen, verbundenen Turnieren zeigt jede
 * Sidebar Störung, „Zuletzt“ und Halt ihres eigenen Dokuments – auch wenn gerade das andere den Fokus hält.
 * <p>
 * Voraussetzung: Extension muss via {@code ./gradlew reinstallExtension} installiert sein.
 */
@DisplayName("Sidebar PTM-Online mit zwei Dokumenten")
class PtmOnlineSidebarMehrDokumenteUITest extends BaseCalcUITest {

    private static final class MinimalXSidebar implements XSidebar {
        @Override
        public void requestLayout() {
            // bewusst leer
        }
    }

    private XSpreadsheetDocument zweitesDokument;
    private final List<PtmOnlineSidebarPanel> panels = new ArrayList<>();

    @AfterEach
    void aufraeumen() {
        panels.forEach(panel -> Lo.qi(XComponent.class, panel).dispose());
        panels.clear();
        if (zweitesDokument != null) {
            OfficeDocumentHelper.closeDoc(zweitesDokument);
            zweitesDokument = null;
        }
        PtmOnlineAktivitaeten.allesVergessen();
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(null);
    }

    @Test
    @DisplayName("Jede Sidebar zeigt den Aktivitätsstand ihres Dokuments, unabhängig vom Fokus")
    void aktivitaetGehoertZumEigenenDokument() throws Exception {
        LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest(
                new LibreOfficePtmOnlineSpeicher.Zugangsdaten("test", "http://127.0.0.1", true));
        WorkingSpreadsheet erstesWs = wkingSpreadsheet;
        verbinde(erstesWs, "t1", "e9e9caec-e0b1-4fe0-8fee-a229279b9f73");
        zweitesDokument = OfficeDocumentHelper.from(loader).createSichtbaresCalc();
        assertThat(zweitesDokument).as("zweites Dokument konnte nicht erstellt werden").isNotNull();
        WorkingSpreadsheet zweitesWs = new WorkingSpreadsheet(starter.getxComponentContext(), zweitesDokument);
        verbinde(zweitesWs, "t2", "5b0f3c1e-7d2a-4c8e-9f61-0a3e2d4b6c71");

        String erstesOid = PtmOnlineAktivitaeten.oid(doc);
        String zweitesOid = PtmOnlineAktivitaeten.oid(zweitesDokument);
        PtmOnlineAktivitaeten.gestoert(erstesOid, Kanal.VERSAND, I18n.get("sidebar.ptmonline.stoerung.netz"), null, 3);
        PtmOnlineAktivitaeten.uebertragen(zweitesOid, I18n.get("sidebar.ptmonline.meldungen_angelegt", 12),
                Bedeutung.NENNENSWERT);
        PtmOnlineAktivitaeten.angehalten(zweitesOid, new Halt(I18n.get("sidebar.ptmonline.halt.bindung_abgeloest")));

        PtmOnlineSidebarContent erstesPanel = neuesPanel(erstesWs, doc);
        PtmOnlineSidebarContent zweitesPanel = neuesPanel(zweitesWs, zweitesDokument);

        fokussiere(zweitesDokument);
        Zeilen erstes = erstesPanel.zeilen();
        assertThat(erstes.warnung()).as("Störung von A trotz Fokus auf B")
                .contains(I18n.get("sidebar.ptmonline.warnung", I18n.get("sidebar.ptmonline.stoerung.netz")));
        assertThat(erstes.warnungDetail()).contains(I18n.get("sidebar.ptmonline.warnung.wartend", 3));
        assertThat(erstes.zuletzt()).as("„Zuletzt“ von B darf nicht in A erscheinen").isEmpty();
        assertThat(erstes.fehler()).as("Halt von B darf nicht in A erscheinen").isEmpty();

        fokussiere(doc);
        Zeilen zweites = zweitesPanel.zeilen();
        assertThat(zweites.warnung()).as("Störung von A darf nicht in B erscheinen").isEmpty();
        assertThat(zweites.zuletzt()).hasValueSatisfying(
                text -> assertThat(text).contains(I18n.get("sidebar.ptmonline.meldungen_angelegt", 12)));
        assertThat(zweites.fehler()).contains(I18n.get("sidebar.ptmonline.fehler",
                I18n.get("sidebar.ptmonline.halt.bindung_abgeloest")));
        assertThat(zweites.letzterSync()).as("Übertragung von B setzt den letzten Sync von B").isPresent();
        assertThat(erstesPanel.zeilen().letzterSync()).as("A hat noch nichts übertragen").isEmpty();
    }

    private static void verbinde(WorkingSpreadsheet ws, String turnierId, String bindungsId) throws Exception {
        new SchweizerMeldeListeSheetNew(ws).createMeldelisteWithParams(Formation.TETE, false, false);
        new DocumentPropertiesHelper(ws).setIntProperty(BasePropertiesSpalte.KONFIG_PROP_NAME_TURNIERSYSTEM,
                TurnierSystem.SCHWEIZER.getId());
        PtmOnlineRegistrationMapping mapping = new PtmOnlineRegistrationMapping(ws, TurnierSystem.SCHWEIZER, null);
        OnlineTournamentDto turnier = new OnlineTournamentDto();
        turnier.id = turnierId;
        turnier.name = "Turnier " + turnierId;
        turnier.status = "running";
        mapping.verbinden(turnier, new SyncBindingDto(true, bindungsId, 1), "01234567890123456789012345678901");
    }

    private PtmOnlineSidebarContent neuesPanel(WorkingSpreadsheet ws, XSpreadsheetDocument dokument) {
        XWindow containerWindow = Lo.qi(XModel.class, dokument).getCurrentController().getFrame()
                .getContainerWindow();
        var panel = new PtmOnlineSidebarPanel(ws, containerWindow,
                PetanqueTurnierManagerPanelFactory.URL_PREFIX + "/PtmOnlinePanel", new MinimalXSidebar());
        panels.add(panel);
        return (PtmOnlineSidebarContent) panel.getRealInterface();
    }

    private static void fokussiere(XSpreadsheetDocument dokument) {
        XFrame frame = Lo.qi(XModel.class, dokument).getCurrentController().getFrame();
        frame.activate();
        XTopWindow topWindow = Lo.qi(XTopWindow.class, frame.getContainerWindow());
        if (topWindow != null) {
            topWindow.toFront();
        }
    }
}
