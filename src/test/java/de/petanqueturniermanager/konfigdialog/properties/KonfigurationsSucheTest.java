package de.petanqueturniermanager.konfigdialog.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AuswahlConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigProperty;
import de.petanqueturniermanager.konfigdialog.ConfigPropertyType;
import de.petanqueturniermanager.supermelee.konfiguration.SuperMeleePropertiesSpalte;

class KonfigurationsSucheTest {

    private static final int SEITE_FARBEN = 0;
    private static final int SEITE_FARBEN_FORTSETZUNG = 1;
    private static final int SEITE_TEXTE = 2;

    // Ohne Beschreibung ist der Schlüssel zugleich die sichtbare Beschriftung.
    private final ConfigProperty<?> rangliste = feld("Rangliste Hintergrund");
    private final ConfigProperty<?> meldeliste = feld("Meldeliste Hintergrund");
    private final ConfigProperty<?> fusszeile = feld("Fußzeile für Mêlée");
    private final ConfigProperty<?> bahn = AuswahlConfigProperty.from("Bahn").addAuswahl("X", "Keine Spalte");

    private KonfigurationsSuche suche;

    @BeforeEach
    void baueIndex() {
        I18n.initFuerTest(Locale.GERMAN);
        suche = new KonfigurationsSuche(List.of(
                new KonfigurationsPlan.Bereich(FarbenDialog.class, "Farben",
                        List.of(new KonfigurationsPlan.Seite("Wertung (1/2)", "Wertung", List.of(rangliste)),
                                new KonfigurationsPlan.Seite("Wertung (2/2)", "Wertung", List.of(meldeliste)))),
                new KonfigurationsPlan.Bereich(TurnierDialog.class, "Texte",
                        List.of(new KonfigurationsPlan.Seite("Texte", "Texte", List.of(fusszeile, bahn))))));
    }

    private static ConfigProperty<?> feld(String beschriftung) {
        return ConfigProperty.from(ConfigPropertyType.STRING, beschriftung);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   " })
    void ohneSuchwortSindAlleSeitenOhneMarkierungEnthalten(String suchtext) {
        assertThat(suche.suche(suchtext)).containsOnlyKeys(SEITE_FARBEN, SEITE_FARBEN_FORTSETZUNG, SEITE_TEXTE)
                .allSatisfy((seite, felder) -> assertThat(felder).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = { "fußzeile", "FUSSZEILE", "zeile", "melee", "Mêlée", "für", "fur", "fuer", "melee fuss" })
    void schreibweiseUndWortreihenfolgeSindEgal(String suchtext) {
        assertThat(suche.suche(suchtext)).containsOnlyKeys(SEITE_TEXTE).containsEntry(SEITE_TEXTE, List.of(fusszeile));
    }

    @Test
    void auswahlwerteWerdenGefundenAberNichtIhrInternerSchluessel() {
        assertThat(suche.suche("keine spalte")).containsOnlyKeys(SEITE_TEXTE).containsEntry(SEITE_TEXTE, List.of(bahn));
        assertThat(suche.suche("x keine")).as("„x“ steckt nur im Titel „Texte“").containsOnlyKeys(SEITE_TEXTE);
        assertThat(suche.suche("keine y")).isEmpty();
    }

    @Test
    void reineTiteltrefferZeigenDieSeitenOhneMarkierung() {
        assertThat(suche.suche("farben")).containsOnlyKeys(SEITE_FARBEN, SEITE_FARBEN_FORTSETZUNG)
                .allSatisfy((seite, felder) -> assertThat(felder).isEmpty());
    }

    @Test
    void woerterDuerfenSichAufTitelUndFeldVerteilen() {
        assertThat(suche.suche("rangliste farben")).containsOnlyKeys(SEITE_FARBEN)
                .containsEntry(SEITE_FARBEN, List.of(rangliste));
    }

    @ParameterizedTest
    @CsvSource({ "gibtesnicht", "rangliste gibtesnicht", "rangliste fusszeile", "1/2" })
    void ohneVollstaendigenTrefferIstDasErgebnisLeer(String suchtext) {
        assertThat(suche.suche(suchtext)).isEmpty();
    }

    @Test
    void jedesFeldEinesEchtenTurniersystemsIstUeberSeineBeschriftungAuffindbar() {
        for (Locale sprache : List.of(Locale.GERMAN, Locale.ENGLISH, Locale.FRENCH, Locale.of("nl"), Locale.of("es"))) {
            I18n.initFuerTest(sprache);
            var plan = KonfigurationsPlan.erstelle(KonfigurationsPlanTest.einstiege(mock(WorkingSpreadsheet.class)),
                    SuperMeleePropertiesSpalte.KONFIG_PROPERTIES, 8);
            var echteSuche = new KonfigurationsSuche(plan);
            var seiten = plan.stream().flatMap(bereich -> bereich.seiten().stream()).toList();
            for (int nummer = 0; nummer < seiten.size(); nummer++) {
                for (var property : seiten.get(nummer).properties()) {
                    assertThat(echteSuche.suche(property.getLabelText()).get(nummer)).contains(property);
                }
            }
        }
    }
}
