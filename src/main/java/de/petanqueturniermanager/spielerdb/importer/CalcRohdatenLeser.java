package de.petanqueturniermanager.spielerdb.importer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.spielerdb.MannschaftsBahnen;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat;
import de.petanqueturniermanager.spielerdb.SpielerDbCalcFormat.Blatt;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinsdatenBereich;
import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpieler;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohVerein;
import de.petanqueturniermanager.spielerdb.matching.SpielerMatchKeyNormalizer;

/**
 * Baut aus den Blättern eines Calc-Dokuments die {@link ImportRohdaten}.
 *
 * <p>Die Blätter {@code Mannschaften} und {@code Vereinsdaten} sind optional: Fehlen sie (ältere Dateien), bleibt das
 * Betreffende im Ziel unverändert.
 *
 * <p>Von Hand ergänzte Zeilen haben oft keine Nummer. Verweise auf Vereine und Mannschaften gelten dann über den Namen,
 * bei Mannschaften innerhalb des Vereins; eine angegebene Nummer hat immer Vorrang. Zeilen ohne eigene Nummer erhalten
 * eine freie, die nur für diesen Import gilt. Was sich nicht zuordnen lässt, führt zu einer Warnung und nie dazu, dass
 * im Ziel etwas gelöscht wird.
 */
final class CalcRohdatenLeser {

    private static final Pattern FARBE = Pattern.compile("#[0-9a-fA-F]{6}");

    private final CalcBlattQuelle quelle;
    private final EnumSet<ExportEntity> umfang;
    private final List<ImportWarnung> warnungen = new ArrayList<>();

    /** Datenzeile eines Blatts; {@code nummer} ist die 1-basierte Zeilennummer in Calc. */
    private record Zeile(Blatt blatt, int nummer, List<String> zellen) {

        String text(String spalte) {
            return zellen.get(blatt.spalte(spalte)).strip();
        }

        @Nullable String textOderNull(String spalte) {
            String text = text(spalte);
            return text.isEmpty() ? null : text;
        }

        @Nullable Integer zahl(String spalte) {
            return zahlAus(text(spalte));
        }
    }

    CalcRohdatenLeser(CalcBlattQuelle quelle, EnumSet<ExportEntity> umfang) {
        this.quelle = quelle;
        this.umfang = EnumSet.copyOf(umfang);
    }

    ImportRohdaten lese() throws SpielerDbException {
        boolean mitSpielern = umfang.contains(ExportEntity.SPIELER);
        boolean mitVereinen = umfang.contains(ExportEntity.VEREINE);
        boolean mitLabels = umfang.contains(ExportEntity.LABELS);
        boolean mitMannschaften = mitVereinen && quelle.hatBlatt(SpielerDbCalcFormat.MANNSCHAFTEN.name());
        boolean mitVereinsdaten = ExportEntity.mitVereinsdaten(umfang)
                && quelle.hatBlatt(SpielerDbCalcFormat.VEREINSDATEN.name());
        boolean mitZuordnung = mitSpielern && mitMannschaften && hatMannschaftsSpalten();

        List<Zeile> spielerZeilen = mitSpielern
                ? leseBlatt(mitZuordnung ? SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT : SpielerDbCalcFormat.SPIELER,
                        "nr", "vorname", "nachname")
                : List.of();
        List<Zeile> vereinZeilen = mitVereinen ? leseBlatt(SpielerDbCalcFormat.VEREINE, "nr", "name") : List.of();
        List<Zeile> mannschaftZeilen = mitMannschaften
                ? leseBlatt(SpielerDbCalcFormat.MANNSCHAFTEN, "nr", "name")
                : List.of();
        List<Zeile> vereinsdatenZeilen = mitVereinsdaten
                ? leseBlatt(SpielerDbCalcFormat.VEREINSDATEN, "vereinNr", "vereinName")
                : List.of();
        List<RohLabel> labels = mitLabels ? leseLabels() : List.of();
        List<RohSpielerLabel> spielerLabels = mitSpielern && mitLabels ? leseSpielerLabels() : List.of();

        List<RohVerein> vereine = baueVereine(vereinZeilen,
                Stream.of(spielerZeilen, mannschaftZeilen, vereinsdatenZeilen)
                        .flatMap(zeilen -> nummern(zeilen, "vereinNr")));
        Map<String, Integer> vereinNrJeName = new HashMap<>();
        vereine.forEach(v -> vereinNrJeName.put(SpielerMatchKeyNormalizer.vereinSchluessel(v.name()), v.nr()));

        List<MannschaftsBahnen> lieblingsbahnen = new ArrayList<>();
        List<RohMannschaft> mannschaften = baueMannschaften(mannschaftZeilen, vereinNrJeName,
                mitZuordnung ? nummern(spielerZeilen, "mannschaftNr") : Stream.empty(), lieblingsbahnen);

        List<RohSpieler> spieler = baueSpieler(spielerZeilen, spielerLabels);
        List<RohSpielerMannschaft> zuordnungen = mitZuordnung
                ? baueZuordnungen(spielerZeilen, spieler, mannschaften, vereinNrJeName)
                : List.of();

        Set<VereinsdatenBereich> vollstaendig = EnumSet.noneOf(VereinsdatenBereich.class);
        if (mitMannschaften) {
            vollstaendig.add(VereinsdatenBereich.LIEBLINGSBAHNEN);
        }
        List<VereinDatenRepository.Eintrag> angaben = baueVereinsdaten(vereinsdatenZeilen, vereine, vereinNrJeName);
        if (mitVereinsdaten && angaben.size() == vereinsdatenZeilen.size()) {
            // Eine nicht zugeordnete Zeile könnte zu jedem Verein gehören – dann darf nichts als fehlend gelten.
            vollstaendig.add(VereinsdatenBereich.ANGABEN);
        }
        return new ImportRohdaten(spieler, vereine, labels, spielerLabels, mannschaften, zuordnungen,
                new VereinsdatenBestand(angaben, List.of(), lieblingsbahnen, vollstaendig), warnungen);
    }

    // ---- Vereine und Mannschaften --------------------------------------------

    private static List<RohVerein> baueVereine(List<Zeile> zeilen, Stream<Integer> verweise) {
        FreieNummern freie = new FreieNummern(nummern(zeilen, "nr"), verweise);
        return zeilen.stream().map(z -> new RohVerein(freie.nrOderNeue(z.zahl("nr")), z.text("name"))).toList();
    }

    private List<RohMannschaft> baueMannschaften(List<Zeile> zeilen, Map<String, Integer> vereinNrJeName,
            Stream<Integer> verweise, List<MannschaftsBahnen> lieblingsbahnen) {
        FreieNummern freie = new FreieNummern(nummern(zeilen, "nr"), verweise);
        List<RohMannschaft> mannschaften = new ArrayList<>();
        for (Zeile zeile : zeilen) {
            Integer vereinNr = vereinNr(zeile, vereinNrJeName);
            if (vereinNr == null) {
                warnungen.add(ImportWarnung.von("mannschaft_verein_name_unbekannt",
                        ImportWarnung.zeilenPraefix(zeile.nummer()), zeile.text("name"), zeile.text("vereinName")));
                continue;
            }
            int nr = freie.nrOderNeue(zeile.zahl("nr"));
            mannschaften.add(new RohMannschaft(nr, vereinNr, zeile.text("name")));
            String bahnen = zeile.text("lieblingsbahnen");
            if (!bahnen.isEmpty()) {
                lieblingsbahnen.add(new MannschaftsBahnen(nr, bahnen));
            }
        }
        return mannschaften;
    }

    /** Nummer des Vereins einer Zeile: die angegebene, sonst über den Namen; {@code null}, wenn beides fehlt. */
    private static @Nullable Integer vereinNr(Zeile zeile, Map<String, Integer> vereinNrJeName) {
        Integer nr = zeile.zahl("vereinNr");
        return nr != null ? nr
                : vereinNrJeName.get(SpielerMatchKeyNormalizer.vereinSchluessel(zeile.text("vereinName")));
    }

    // ---- Spieler ---------------------------------------------------------------

    private static List<RohSpieler> baueSpieler(List<Zeile> zeilen, List<RohSpielerLabel> spielerLabels) {
        FreieNummern freie = new FreieNummern(nummern(zeilen, "nr"),
                spielerLabels.stream().map(RohSpielerLabel::spielerNr));
        return zeilen.stream().map(z -> new RohSpieler(freie.nrOderNeue(z.zahl("nr")), z.text("vorname"),
                z.text("nachname"), z.zahl("vereinNr"), z.textOderNull("vereinName"), z.textOderNull("lizenznr")))
                .toList();
    }

    /** Eine leere Angabe heißt „ohne Mannschaft“; eine nicht zuzuordnende lässt die Zuordnung im Ziel unverändert. */
    private List<RohSpielerMannschaft> baueZuordnungen(List<Zeile> zeilen, List<RohSpieler> spieler,
            List<RohMannschaft> mannschaften, Map<String, Integer> vereinNrJeName) {
        Map<String, Integer> mannschaftNrJeName = new HashMap<>();
        mannschaften.forEach(m -> mannschaftNrJeName.put(mannschaftSchluessel(m.vereinNr(), m.name()), m.nr()));
        List<RohSpielerMannschaft> zuordnungen = new ArrayList<>();
        for (int i = 0; i < zeilen.size(); i++) {
            Zeile zeile = zeilen.get(i);
            RohSpieler person = spieler.get(i);
            int spielerNr = Objects.requireNonNull(person.nr());
            String nrText = zeile.text("mannschaftNr");
            String name = zeile.text("mannschaftName");
            Integer mannschaftNr = nrText.isEmpty()
                    ? mannschaftNrJeName.get(mannschaftSchluessel(vereinNr(zeile, vereinNrJeName), name))
                    : zahlAus(nrText);
            boolean ohneMannschaft = nrText.isEmpty() && name.isEmpty();
            if (ohneMannschaft || mannschaftNr != null) {
                zuordnungen.add(new RohSpielerMannschaft(spielerNr, ohneMannschaft ? null : mannschaftNr));
            } else {
                warnungen.add(ImportWarnung.von("spieler_mannschaft_unbekannt",
                        ImportWarnung.zeilenPraefix(zeile.nummer()), person.vorname() + " " + person.nachname(),
                        nrText.isEmpty() ? name : nrText));
            }
        }
        return zuordnungen;
    }

    private static String mannschaftSchluessel(@Nullable Integer vereinNr, String name) {
        return vereinNr + "|" + SpielerMatchKeyNormalizer.labelSchluessel(name);
    }

    // ---- Vereinsdaten ------------------------------------------------------------

    private List<VereinDatenRepository.Eintrag> baueVereinsdaten(List<Zeile> zeilen, List<RohVerein> vereine,
            Map<String, Integer> vereinNrJeName) throws SpielerDbException {
        Set<Integer> bekannte = new HashSet<>();
        vereine.forEach(v -> bekannte.add(v.nr()));
        List<VereinDatenRepository.Eintrag> eintraege = new ArrayList<>();
        for (Zeile zeile : zeilen) {
            Integer vereinNr = vereinNr(zeile, vereinNrJeName);
            if (vereinNr == null || !bekannte.contains(vereinNr)) {
                warnungen.add(ImportWarnung.von("vereinsdaten_verein_nicht_in_datei",
                        ImportWarnung.zeilenPraefix(zeile.nummer()),
                        zeile.text("vereinName").isEmpty() ? zeile.text("vereinNr") : zeile.text("vereinName")));
                continue;
            }
            VereinDaten daten = new VereinDaten(zeile.text("kuerzel"), farbe(zeile), zeile.text("ansprechpartner"),
                    zeile.text("email"), zeile.text("telefon"), zeile.text("webseite"), zeile.text("strasse"),
                    zeile.text("plz"), zeile.text("ort"));
            eintraege.add(new VereinDatenRepository.Eintrag(vereinNr, daten,
                    new VereinBahnen(anzahlBahnen(zeile), zeile.text("gesperrteBahnen"))));
        }
        return eintraege;
    }

    private static @Nullable Integer farbe(Zeile zeile) throws SpielerDbException {
        String text = zeile.text("farbe");
        if (text.isEmpty()) {
            return null;
        }
        if (!FARBE.matcher(text).matches()) {
            throw ungueltigeZelle(zeile, "farbe");
        }
        return Integer.valueOf(text.substring(1), 16);
    }

    private static int anzahlBahnen(Zeile zeile) throws SpielerDbException {
        if (zeile.text("anzahlBahnen").isEmpty()) {
            return 0;
        }
        Integer anzahl = zeile.zahl("anzahlBahnen");
        if (anzahl == null) {
            throw ungueltigeZelle(zeile, "anzahlBahnen");
        }
        return anzahl;
    }

    private static SpielerDbException ungueltigeZelle(Zeile zeile, String spalte) {
        return ImportLesefehler.von("ods_zelle_ungueltig", zeile.blatt().name(), zeile.nummer(), spalte,
                zeile.text(spalte));
    }

    // ---- Labels ------------------------------------------------------------------

    private List<RohLabel> leseLabels() throws SpielerDbException {
        return leseBlatt(SpielerDbCalcFormat.LABELS, "nr", "name").stream()
                .map(z -> new RohLabel(z.zahl("nr"), z.text("name"))).toList();
    }

    private List<RohSpielerLabel> leseSpielerLabels() throws SpielerDbException {
        List<RohSpielerLabel> zuordnungen = new ArrayList<>();
        for (Zeile zeile : leseBlatt(SpielerDbCalcFormat.SPIELER_LABELS, "spielerNr", "labelNr")) {
            Integer spielerNr = zeile.zahl("spielerNr");
            Integer labelNr = zeile.zahl("labelNr");
            if (spielerNr == null || labelNr == null) {
                throw ImportLesefehler.von("ods_label_zuordnung_nr", zeile.nummer());
            }
            zuordnungen.add(new RohSpielerLabel(spielerNr, labelNr));
        }
        return zuordnungen;
    }

    // ---- Blätter lesen -------------------------------------------------------------

    /** Stehen im Blatt „Spieler“ hinter den festen Spalten weitere? Ältere Dateien haben dort keine. */
    private boolean hatMannschaftsSpalten() throws SpielerDbException {
        Blatt blatt = SpielerDbCalcFormat.SPIELER_MIT_MANNSCHAFT;
        if (!quelle.hatBlatt(blatt.name())) {
            return false;
        }
        List<String> kopf = quelle.leseZeilen(blatt.name(), blatt.spalten().size()).getFirst();
        return kopf.subList(SpielerDbCalcFormat.SPIELER.spalten().size(), kopf.size()).stream()
                .anyMatch(ueberschrift -> !ueberschrift.isBlank());
    }

    /** Datenzeilen bis zur ersten Zeile, in der alle {@code schluesselSpalten} leer sind. */
    private List<Zeile> leseBlatt(Blatt blatt, String... schluesselSpalten) throws SpielerDbException {
        if (!quelle.hatBlatt(blatt.name())) {
            throw ImportLesefehler.von("ods_blatt_fehlt", blatt.name());
        }
        List<List<String>> zeilen = quelle.leseZeilen(blatt.name(), blatt.spalten().size());
        pruefeKopfzeile(blatt, zeilen.getFirst());
        List<Zeile> daten = new ArrayList<>();
        for (int i = 1; i < zeilen.size(); i++) {
            Zeile zeile = new Zeile(blatt, i + 1, zeilen.get(i));
            if (Stream.of(schluesselSpalten).allMatch(spalte -> zeile.text(spalte).isEmpty())) {
                break;
            }
            daten.add(zeile);
        }
        return daten;
    }

    private static void pruefeKopfzeile(Blatt blatt, List<String> kopf) throws SpielerDbException {
        for (int i = 0; i < blatt.spalten().size(); i++) {
            String erwartet = blatt.spalten().get(i);
            if (!erwartet.equals(kopf.get(i))) {
                throw ImportLesefehler.von("ods_header_spalte", blatt.name(), i + 1, erwartet, kopf.get(i));
            }
        }
    }

    private static Stream<Integer> nummern(Collection<Zeile> zeilen, String spalte) {
        return zeilen.stream().map(z -> z.zahl(spalte)).filter(Objects::nonNull);
    }

    /** Ganze Zahl; Calc zeigt sie je nach Zellformat als „1234“ oder „1234,0“. {@code null}, wenn es keine ist. */
    private static @Nullable Integer zahlAus(String text) {
        try {
            return (int) Double.parseDouble(text.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Vergibt Nummern, die in der Datei weder vorkommen noch von anderen Zeilen gemeint sein können. */
    private static final class FreieNummern {

        private int letzte;

        FreieNummern(Stream<Integer> eigene, Stream<Integer> verweise) {
            letzte = Stream.concat(eigene, verweise).mapToInt(Integer::intValue).max().orElse(0);
        }

        int nrOderNeue(@Nullable Integer nr) {
            return nr != null ? nr : ++letzte;
        }
    }
}
