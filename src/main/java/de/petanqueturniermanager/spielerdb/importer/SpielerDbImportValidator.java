package de.petanqueturniermanager.spielerdb.importer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.algorithmen.common.BahnSperrliste;
import de.petanqueturniermanager.spielerdb.MannschaftsBahnen;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpieler;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohVerein;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValLabel;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpieler;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpielerLabel;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpielerMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValVerein;
import de.petanqueturniermanager.spielerdb.matching.SpielerMatchKeyNormalizer;

/**
 * Prüft Roh-Daten vor der Transaktion. Sammelt harte Fehler in einer
 * {@link SpielerDbValidationException} (alle auf einmal — kein Hin-und-Her).
 * Nicht-fatale Probleme (Datei-interne Duplikate, Junction-Refs auf
 * unbekannte NRs) werden zu {@link ImportWarnung}en.
 *
 * <p>Datei-interne Duplikate werden Last-Wins zusammengeführt — der letzte
 * Datensatz mit demselben Schlüssel überschreibt frühere.
 *
 * <p>Implizite Verein-Synthese: Hat ein {@link RohSpieler} nur einen
 * {@code vereinName} ohne {@code vereinNr} und gibt es keinen passenden
 * {@link RohVerein}, wird ein synthetischer {@link ValVerein} mit einer
 * Sentinel-Negativ-NR angelegt. Der Importer legt diesen Verein dann beim
 * Apply automatisch an. Sentinel-NRs sind ausschließlich validator-intern;
 * nach dem Verein-Insert führt das Mapping zur echten DB-NR.
 *
 * <p>Vereinsmannschaften ohne bekannten Verein und Zuordnungen auf unbekannte
 * Spieler oder Mannschaften werden mit Warnung übersprungen.
 */
public final class SpielerDbImportValidator {

    public ValidierteDaten validiere(ImportRohdaten roh) throws SpielerDbException {
        List<String> fehler = new ArrayList<>();
        List<ImportWarnung> warnungen = new ArrayList<>();

        List<ValVerein> vereine = validiereVereine(roh.vereine(), fehler, warnungen);
        List<ValLabel> labels = validiereLabels(roh.labels(), fehler, warnungen);

        Map<String, Integer> vereinNameZuAltNr = sammleVereinNamen(vereine);
        ergaenzeImpliziteVereine(roh.spieler(), vereine, vereinNameZuAltNr);

        List<ValSpieler> spieler = validiereSpieler(roh.spieler(), vereinNameZuAltNr,
                fehler, warnungen);
        List<ValSpielerLabel> junction = validiereJunction(roh, warnungen);
        List<ValMannschaft> mannschaften = validiereMannschaften(roh.mannschaften(), vereine, fehler, warnungen);
        List<ValSpielerMannschaft> spielerMannschaften = validiereSpielerMannschaften(roh, mannschaften, warnungen);

        if (!fehler.isEmpty()) {
            throw new SpielerDbValidationException(fehler);
        }
        VereinsdatenBestand vereinsdaten = validiereVereinsdaten(roh.vereinsdaten(), vereine, mannschaften,
                warnungen);
        return new ValidierteDaten(spieler, vereine, labels, junction, mannschaften, spielerMannschaften,
                vereinsdaten, warnungen);
    }

    /**
     * Vereinsdaten und Logos zu unbekannten Vereinen sowie Logos in anderem Format als PNG/JPEG oder über
     * {@value VereinLogo#MAX_BYTES} Bytes werden mit Warnung übersprungen, ebenso nicht lesbare Lieblingsbahnen.
     */
    private static VereinsdatenBestand validiereVereinsdaten(VereinsdatenBestand roh, List<ValVerein> vereine,
            List<ValMannschaft> mannschaften, List<ImportWarnung> warnungen) {
        Set<Integer> bekannteVereine = new HashSet<>();
        vereine.stream().map(ValVerein::altNr).filter(Objects::nonNull).forEach(bekannteVereine::add);

        List<VereinDatenRepository.Eintrag> daten = new ArrayList<>();
        for (VereinDatenRepository.Eintrag eintrag : roh.daten()) {
            if (bekannteVereine.contains(eintrag.vereinNr())) {
                daten.add(eintrag);
            } else {
                warnungen.add(new ImportWarnung("Vereinsdaten verweisen auf unbekannte vereinNr="
                        + eintrag.vereinNr() + " — übersprungen"));
            }
        }
        List<VereinDatenRepository.LogoEintrag> logos = new ArrayList<>();
        for (VereinDatenRepository.LogoEintrag eintrag : roh.logos()) {
            VereinLogo logo = eintrag.logo();
            boolean gueltigesFormat = VereinLogo.MIME_PNG.equals(logo.mimeTyp())
                    || VereinLogo.MIME_JPEG.equals(logo.mimeTyp());
            if (!bekannteVereine.contains(eintrag.vereinNr())) {
                warnungen.add(new ImportWarnung("Vereinslogo verweist auf unbekannte vereinNr="
                        + eintrag.vereinNr() + " — übersprungen"));
            } else if (!gueltigesFormat || logo.daten().length > VereinLogo.MAX_BYTES) {
                warnungen.add(new ImportWarnung("Vereinslogo zu vereinNr=" + eintrag.vereinNr()
                        + " ist kein PNG/JPEG bis 1 MB — übersprungen"));
            } else {
                logos.add(eintrag);
            }
        }
        return new VereinsdatenBestand(daten, logos, validiereMannschaftsBahnen(roh.mannschaftsBahnen(),
                mannschaften, warnungen), roh.vollstaendig());
    }

    private static List<MannschaftsBahnen> validiereMannschaftsBahnen(List<MannschaftsBahnen> roh,
            List<ValMannschaft> mannschaften, List<ImportWarnung> warnungen) {
        Set<Integer> bekannteMannschaften = new HashSet<>();
        mannschaften.stream().map(ValMannschaft::altNr).filter(Objects::nonNull).forEach(bekannteMannschaften::add);
        List<MannschaftsBahnen> gueltige = new ArrayList<>();
        for (MannschaftsBahnen eintrag : roh) {
            if (!bekannteMannschaften.contains(eintrag.mannschaftNr())) {
                warnungen.add(new ImportWarnung("Lieblingsbahnen verweisen auf unbekannte Mannschaft nr="
                        + eintrag.mannschaftNr() + " — übersprungen"));
            } else if (!BahnSperrliste.istGueltig(eintrag.bahnen())) {
                warnungen.add(new ImportWarnung("Lieblingsbahnen „" + eintrag.bahnen() + "“ der Mannschaft nr="
                        + eintrag.mannschaftNr() + " nicht lesbar — übersprungen"));
            } else {
                gueltige.add(eintrag);
            }
        }
        return gueltige;
    }

    private static List<ValMannschaft> validiereMannschaften(List<RohMannschaft> roh, List<ValVerein> vereine,
            List<String> fehler, List<ImportWarnung> warnungen) {
        Set<Integer> bekannteVereine = new HashSet<>();
        vereine.forEach(v -> {
            if (v.altNr() != null) {
                bekannteVereine.add(v.altNr());
            }
        });
        LinkedHashMap<String, ValMannschaft> dedup = new LinkedHashMap<>();
        for (int i = 0; i < roh.size(); i++) {
            RohMannschaft m = roh.get(i);
            String name = m.name() == null ? "" : m.name().strip();
            if (name.isEmpty()) {
                fehler.add("Mannschaft-Eintrag " + (i + 1) + ": Name fehlt");
                continue;
            }
            Integer vereinNr = m.vereinNr();
            if (vereinNr == null || !bekannteVereine.contains(vereinNr)) {
                warnungen.add(new ImportWarnung("Mannschaft '" + name + "' verweist auf unbekannte vereinNr="
                        + vereinNr + " — übersprungen"));
                continue;
            }
            String key = vereinNr + "|" + SpielerMatchKeyNormalizer.labelSchluessel(name);
            if (dedup.put(key, new ValMannschaft(m.nr(), vereinNr, name)) != null) {
                warnungen.add(new ImportWarnung(
                        "Mannschaft '" + name + "' kommt mehrfach in der Datei vor — letzter Eintrag gewinnt"));
            }
        }
        return new ArrayList<>(dedup.values());
    }

    private static List<ValSpielerMannschaft> validiereSpielerMannschaften(ImportRohdaten roh,
            List<ValMannschaft> mannschaften, List<ImportWarnung> warnungen) {
        Set<Integer> bekannteSpieler = new HashSet<>();
        for (RohSpieler s : roh.spieler()) {
            if (s.nr() != null) {
                bekannteSpieler.add(s.nr());
            }
        }
        Set<Integer> bekannteMannschaften = new HashSet<>();
        mannschaften.forEach(m -> {
            if (m.altNr() != null) {
                bekannteMannschaften.add(m.altNr());
            }
        });
        List<ValSpielerMannschaft> erg = new ArrayList<>(roh.spielerMannschaften().size());
        for (RohSpielerMannschaft z : roh.spielerMannschaften()) {
            boolean mannschaftBekannt = z.mannschaftNr() == null || bekannteMannschaften.contains(z.mannschaftNr());
            if (!bekannteSpieler.contains(z.spielerNr()) || !mannschaftBekannt) {
                warnungen.add(new ImportWarnung("Mannschafts-Zuordnung spielerNr=" + z.spielerNr()
                        + ", mannschaftNr=" + z.mannschaftNr() + " verweist auf Unbekanntes — übersprungen"));
                continue;
            }
            erg.add(new ValSpielerMannschaft(z.spielerNr(), z.mannschaftNr()));
        }
        return erg;
    }

    private static List<ValVerein> validiereVereine(List<RohVerein> roh, List<String> fehler,
            List<ImportWarnung> warnungen) {
        LinkedHashMap<String, ValVerein> dedup = new LinkedHashMap<>();
        for (int i = 0; i < roh.size(); i++) {
            RohVerein v = roh.get(i);
            String name = v.name() == null ? "" : v.name().strip();
            if (name.isEmpty()) {
                fehler.add("Verein-Eintrag " + (i + 1) + ": Name fehlt");
                continue;
            }
            String key = SpielerMatchKeyNormalizer.vereinSchluessel(name);
            ValVerein neu = new ValVerein(v.nr(), name);
            if (dedup.put(key, neu) != null) {
                warnungen.add(new ImportWarnung(
                        "Verein '" + name + "' kommt mehrfach in der Datei vor — letzter Eintrag gewinnt"));
            }
        }
        return new ArrayList<>(dedup.values());
    }

    private static Map<String, Integer> sammleVereinNamen(List<ValVerein> vereine) {
        Map<String, Integer> erg = new HashMap<>();
        for (ValVerein v : vereine) {
            if (v.altNr() != null) {
                erg.put(SpielerMatchKeyNormalizer.vereinSchluessel(v.name()), v.altNr());
            }
        }
        return erg;
    }

    /**
     * Für jeden RohSpieler mit {@code vereinName} aber ohne {@code vereinNr}
     * (und ohne passenden expliziten RohVerein) wird ein synthetischer
     * {@link ValVerein} mit Sentinel-Negativ-NR angelegt. Die NR ist
     * ausschließlich validator-intern und wird vom Importer beim Apply auf
     * eine echte DB-NR gemappt.
     */
    private static void ergaenzeImpliziteVereine(List<RohSpieler> spieler,
            List<ValVerein> vereine, Map<String, Integer> nameZuAltNr) {
        int sentinel = -1;
        // Schon vergebene negative AltNrs (z.B. aus expliziten RohVereinen mit nr=null
        // wären in vereine schon mit altNr=null vermerkt — diese betreffen den Sentinel
        // nicht). Wir starten frisch bei -1, da Sentinel-NRs nur dann benutzt werden,
        // wenn der explizite RohVerein keine altNr hatte; das stört das Mapping nicht.
        Set<Integer> bereitsBenutzteSentinels = new HashSet<>();
        for (RohSpieler s : spieler) {
            if (s.vereinNr() != null) {
                continue;
            }
            String vereinName = s.vereinName();
            if (vereinName == null) {
                continue;
            }
            String getrimmt = vereinName.strip();
            if (getrimmt.isEmpty()) {
                continue;
            }
            String key = SpielerMatchKeyNormalizer.vereinSchluessel(getrimmt);
            if (nameZuAltNr.containsKey(key)) {
                continue;
            }
            while (bereitsBenutzteSentinels.contains(sentinel)) {
                sentinel--;
            }
            int altNr = sentinel--;
            bereitsBenutzteSentinels.add(altNr);
            vereine.add(new ValVerein(altNr, getrimmt));
            nameZuAltNr.put(key, altNr);
        }
    }

    private static List<ValLabel> validiereLabels(List<RohLabel> roh, List<String> fehler,
            List<ImportWarnung> warnungen) {
        LinkedHashMap<String, ValLabel> dedup = new LinkedHashMap<>();
        for (int i = 0; i < roh.size(); i++) {
            RohLabel l = roh.get(i);
            String name = l.name() == null ? "" : l.name().strip();
            if (name.isEmpty()) {
                fehler.add("Label-Eintrag " + (i + 1) + ": Name fehlt");
                continue;
            }
            String key = SpielerMatchKeyNormalizer.labelSchluessel(name);
            ValLabel neu = new ValLabel(l.nr(), name);
            if (dedup.put(key, neu) != null) {
                warnungen.add(new ImportWarnung(
                        "Label '" + name + "' kommt mehrfach in der Datei vor — letzter Eintrag gewinnt"));
            }
        }
        return new ArrayList<>(dedup.values());
    }

    private static List<ValSpieler> validiereSpieler(List<RohSpieler> roh,
            Map<String, Integer> vereinNameZuAltNr, List<String> fehler,
            List<ImportWarnung> warnungen) {
        LinkedHashMap<String, ValSpieler> dedup = new LinkedHashMap<>();
        for (int i = 0; i < roh.size(); i++) {
            RohSpieler s = roh.get(i);
            String vorname = s.vorname() == null ? "" : s.vorname().strip();
            String nachname = s.nachname() == null ? "" : s.nachname().strip();
            String herkunft = herkunftsLabel(s, i);
            if (vorname.isEmpty() || nachname.isEmpty()) {
                fehler.add(herkunft + ": Vor-/Nachname fehlt");
                continue;
            }
            Integer effektiveVereinNr = effektiveVereinNr(s, vereinNameZuAltNr);
            String key = SpielerMatchKeyNormalizer.spielerSchluesselMitVereinNr(
                    vorname, nachname, effektiveVereinNr);
            ValSpieler neu = new ValSpieler(s.nr(), vorname, nachname,
                    effektiveVereinNr, s.vereinName(), s.lizenznr(), s.quellZeile());
            if (dedup.put(key, neu) != null) {
                String praefix = s.quellZeile() != null ? "Zeile " + s.quellZeile() + ": " : "";
                warnungen.add(new ImportWarnung(praefix
                        + "Spieler '" + vorname + " " + nachname + "' kommt mehrfach in der Datei vor"
                        + " — letzter Eintrag gewinnt"));
            }
        }
        return new ArrayList<>(dedup.values());
    }

    @Nullable
    private static Integer effektiveVereinNr(RohSpieler s, Map<String, Integer> nameZuAltNr) {
        if (s.vereinNr() != null) {
            return s.vereinNr();
        }
        String name = s.vereinName();
        if (name == null) {
            return null;
        }
        String getrimmt = name.strip();
        if (getrimmt.isEmpty()) {
            return null;
        }
        return nameZuAltNr.get(SpielerMatchKeyNormalizer.vereinSchluessel(getrimmt));
    }

    private static String herkunftsLabel(RohSpieler s, int idx) {
        return s.quellZeile() != null
                ? "Zeile " + s.quellZeile()
                : "Spieler-Eintrag " + (idx + 1);
    }

    private static List<ValSpielerLabel> validiereJunction(ImportRohdaten roh,
            List<ImportWarnung> warnungen) {
        Set<Integer> bekannteSpielerNrs = new HashSet<>();
        for (RohSpieler s : roh.spieler()) {
            if (s.nr() != null) {
                bekannteSpielerNrs.add(s.nr());
            }
        }
        Set<Integer> bekannteLabelNrs = new HashSet<>();
        for (RohLabel l : roh.labels()) {
            if (l.nr() != null) {
                bekannteLabelNrs.add(l.nr());
            }
        }
        List<ValSpielerLabel> erg = new ArrayList<>(roh.spielerLabels().size());
        for (RohSpielerLabel j : roh.spielerLabels()) {
            if (!bekannteSpielerNrs.contains(j.spielerNr())) {
                warnungen.add(new ImportWarnung("Junction-Eintrag verweist auf unbekannte spielerNr="
                        + j.spielerNr() + " — übersprungen"));
                continue;
            }
            if (!bekannteLabelNrs.contains(j.labelNr())) {
                warnungen.add(new ImportWarnung("Junction-Eintrag verweist auf unbekannte labelNr="
                        + j.labelNr() + " — übersprungen"));
                continue;
            }
            erg.add(new ValSpielerLabel(j.spielerNr(), j.labelNr()));
        }
        return erg;
    }
}
