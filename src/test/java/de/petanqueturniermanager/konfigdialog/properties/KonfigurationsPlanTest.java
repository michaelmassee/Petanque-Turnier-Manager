package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.formulex.konfiguration.FormuleXPropertiesSpalte;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.jedergegenjeden.konfiguration.JGJPropertiesSpalte;
import de.petanqueturniermanager.kaskade.konfiguration.KaskadePropertiesSpalte;
import de.petanqueturniermanager.ko.konfiguration.KoPropertiesSpalte;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.liga.konfiguration.LigaPropertiesSpalte;
import de.petanqueturniermanager.maastrichter.konfiguration.MaastrichterPropertiesSpalte;
import de.petanqueturniermanager.poule.konfiguration.PoulePropertiesSpalte;
import de.petanqueturniermanager.schweizer.konfiguration.SchweizerPropertiesSpalte;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleePropertiesSpalte;
import de.petanqueturniermanager.training.konfiguration.TrainingPropertiesSpalte;
import de.petanqueturniermanager.triptete.konfiguration.TripTetePropertiesSpalte;

class KonfigurationsPlanTest {

    @BeforeEach
    void sprache() {
        I18n.initFuerTest(Locale.GERMAN);
    }

    static Stream<List<ConfigProperty<?>>> systemProperties() {
        return Stream.of(SuperMeleePropertiesSpalte.KONFIG_PROPERTIES, SchweizerPropertiesSpalte.KONFIG_PROPERTIES,
                MaastrichterPropertiesSpalte.KONFIG_PROPERTIES, JGJPropertiesSpalte.KONFIG_PROPERTIES,
                KoPropertiesSpalte.KONFIG_PROPERTIES, PoulePropertiesSpalte.KONFIG_PROPERTIES,
                KaskadePropertiesSpalte.KONFIG_PROPERTIES, FormuleXPropertiesSpalte.KONFIG_PROPERTIES,
                LigaPropertiesSpalte.KONFIG_PROPERTIES, TripTetePropertiesSpalte.KONFIG_PROPERTIES,
                TrainingPropertiesSpalte.KONFIG_PROPERTIES);
    }

    @ParameterizedTest
    @MethodSource("systemProperties")
    void labelsEnthaltenKeineLegendeDerAuswahlwerte(List<ConfigProperty<?>> properties) {
        for (Locale sprache : List.of(Locale.GERMAN, Locale.ENGLISH, Locale.FRENCH, Locale.of("nl"), Locale.of("es"))) {
            I18n.initFuerTest(sprache);
            assertThat(properties).filteredOn(p -> !p.isIntern()).extracting(ConfigProperty::getLabelText)
                    .allSatisfy(label -> assertThat(label).isNotBlank().doesNotContain("\n")
                            .doesNotContainPattern("\\b[A-Z]+="));
        }
    }

    @ParameterizedTest
    @MethodSource("systemProperties")
    void jedesSichtbareFeldIstGenauEinmalErreichbarAuchBeiSehrKleinenSeiten(List<ConfigProperty<?>> properties) {
        WorkingSpreadsheet ws = mock(WorkingSpreadsheet.class);
        List<KonfigurationsBereich> einstiege = einstiege(ws);
        List<ConfigProperty<?>> original = List.copyOf(properties);
        List<KonfigurationsPlan.Bereich> plan = KonfigurationsPlan.erstelle(einstiege, properties, 2);
        List<ConfigProperty<?>> geplanteFelder = plan.stream().flatMap(b -> b.seiten().stream())
                .flatMap(s -> s.properties().stream()).toList();

        assertThat(geplanteFelder).containsExactlyInAnyOrderElementsOf(
                properties.stream().filter(p -> !p.isIntern()).toList());
        assertThat(geplanteFelder).extracting(ConfigProperty::getKey).doesNotHaveDuplicates();
        assertThat(properties).containsExactlyElementsOf(original);
        assertThat(plan).allSatisfy(bereich -> {
            List<ConfigProperty<?>> erwartet = new ArrayList<>(properties.stream().filter(p -> !p.isIntern())
                    .filter(einstiege.stream().filter(e -> e.getClass() == bereich.dialogTyp()).findFirst()
                            .orElseThrow().getKonfigFieldFilter()).toList());
            var einstieg = einstiege.stream().filter(e -> e.getClass() == bereich.dialogTyp()).findFirst().orElseThrow();
            if (einstieg.getKonfigFieldComparator() != null) {
                erwartet.sort(einstieg.getKonfigFieldComparator());
            }
            // Die Gruppierung darf nur thematisch umordnen; innerhalb jedes Teilbereichs bleibt die Fachreihenfolge.
            for (var seite : bereich.seiten()) {
                assertThat(erwartet).containsSubsequence(seite.properties());
                int zeilen = seite.properties().stream().mapToInt(ConfigProperty::getAnzahlDialogZeilen).sum();
                assertThat(zeilen).isLessThanOrEqualTo(2);
            }
        });
    }

    static List<KonfigurationsBereich> einstiege(WorkingSpreadsheet ws) {
        return List.of(new TurnierDialog(ws), new BahnenDialog(ws), new ZeitplanDialog(ws), new FarbenDialog(ws),
                new KopfFusszeilenDialog(ws), new SpielrundeFooterDialog(ws), new ExportUploadKonfigDialog(ws),
                new PtmOnlineKonfigDialog(ws));
    }
}
