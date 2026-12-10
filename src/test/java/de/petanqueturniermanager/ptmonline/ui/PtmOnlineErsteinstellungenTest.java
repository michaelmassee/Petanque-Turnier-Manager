/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.basesheet.konfiguration.BasePropertiesSpalte;
import de.petanqueturniermanager.jedergegenjeden.konfiguration.JGJPropertiesSpalte;
import de.petanqueturniermanager.liga.konfiguration.LigaPropertiesSpalte;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterPropertiesSpalte;
import de.petanqueturniermanager.ptmonline.ErgebnisFreigabe;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;
import de.petanqueturniermanager.triptete.konfiguration.TripTetePropertiesSpalte;

/**
 * Ersteinstellungen beim ersten Verbinden: einmal je Dokument, nur für die Schalter des Turniersystems, vorbelegt mit
 * dem Stand des Dokuments (Default: Live-Ansicht und Ergebnismeldung an, Ergebnisse gelten sofort, E-52).
 */
class PtmOnlineErsteinstellungenTest {

    private static final String LIVE = BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_LIVE_ANSICHT;
    private static final String MELDUNG = BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNISMELDUNG;
    private static final String FREIGABE = BasePropertiesSpalte.KONFIG_PROP_PTMONLINE_ERGEBNIS_FREIGABE;

    @Test
    void systemeKennenAlleDreiSchalter() {
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(SchweizerPropertiesSpalte.KONFIG_PROPERTIES))
                .containsExactly(LIVE, MELDUNG, FREIGABE);
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(JGJPropertiesSpalte.KONFIG_PROPERTIES))
                .containsExactly(LIVE, MELDUNG, FREIGABE);
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(MaastrichterPropertiesSpalte.KONFIG_PROPERTIES))
                .containsExactly(LIVE, MELDUNG, FREIGABE);
    }

    @Test
    void tripTeteKenntNurDieLiveAnsichtUndLigaKeinenSchalter() {
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(TripTetePropertiesSpalte.KONFIG_PROPERTIES))
                .containsExactly(LIVE);
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(LigaPropertiesSpalte.KONFIG_PROPERTIES)).isEmpty();
        assertThat(PtmOnlineErsteinstellungen.vorhandeneSchalter(null)).isEmpty();
    }

    @Test
    void gefragtWirdNurBeimErstenMalUndNurMitSchaltern() {
        assertThat(PtmOnlineErsteinstellungen.istAbzufragen(false, Set.of(LIVE))).isTrue();
        assertThat(PtmOnlineErsteinstellungen.istAbzufragen(true, Set.of(LIVE))).isFalse();
        assertThat(PtmOnlineErsteinstellungen.istAbzufragen(false, Set.of())).isFalse();
    }

    @Test
    void ohneGespeichertenStandSindLiveUndMeldungAn() {
        assertThat(PtmOnlineErsteinstellungen.vorbelegung((schalter, defaultWert) -> defaultWert,
                ErgebnisFreigabe.STANDARD))
                .isEqualTo(new PtmOnlineErsteinstellungen.Auswahl(true, true, ErgebnisFreigabe.SOFORT));
    }

    @Test
    void vorbelegungFolgtDemDokument() {
        Map<String, Boolean> dokument = Map.of(LIVE, true, MELDUNG, false);

        assertThat(PtmOnlineErsteinstellungen.vorbelegung((schalter, defaultWert) -> dokument.get(schalter),
                ErgebnisFreigabe.GEGNER))
                .isEqualTo(new PtmOnlineErsteinstellungen.Auswahl(true, false, ErgebnisFreigabe.GEGNER));
    }

    @Test
    void uebernimmtNurDieSchalterDesSystems() {
        Map<String, Boolean> geschrieben = new LinkedHashMap<>();

        List<ErgebnisFreigabe> freigaben = new ArrayList<>();

        PtmOnlineErsteinstellungen.uebernehmen(
                new PtmOnlineErsteinstellungen.Auswahl(false, true, ErgebnisFreigabe.TURNIERLEITUNG), Set.of(LIVE),
                geschrieben::put, freigaben::add);

        assertThat(geschrieben).containsExactly(Map.entry(LIVE, false));
        assertThat(freigaben).isEmpty();
    }

    @Test
    void uebernimmtAlleDreiWerte() {
        Map<String, Boolean> geschrieben = new LinkedHashMap<>();

        List<ErgebnisFreigabe> freigaben = new ArrayList<>();

        PtmOnlineErsteinstellungen.uebernehmen(new PtmOnlineErsteinstellungen.Auswahl(true, true, ErgebnisFreigabe.GEGNER),
                Set.copyOf(List.of(LIVE, MELDUNG, FREIGABE)), geschrieben::put, freigaben::add);

        assertThat(geschrieben).containsExactly(Map.entry(LIVE, true), Map.entry(MELDUNG, true));
        assertThat(freigaben).containsExactly(ErgebnisFreigabe.GEGNER);
    }
}
