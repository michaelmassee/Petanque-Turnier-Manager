package de.petanqueturniermanager.spielerdb.importer;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import de.petanqueturniermanager.spielerdb.MannschaftsBahnen;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinsdatenBereich;
import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;
import de.petanqueturniermanager.spielerdb.export.ExportEntity;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpieler;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerLabel;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohSpielerMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ImportRohdaten.RohVerein;

/**
 * Liest eine JSON-Datei mit Top-Level-Struktur
 * {@code {meta, spieler, vereine, vereinsmannschaften, labels, spielerLabels}}.
 * Symmetrisch zu {@code SpielerDbJsonExporter}. Fehlt eine Sektion für eine
 * Scope-Entity, schlägt der Reader hart fehl. Ausnahme: Vereinsmannschaften und
 * die {@code mannschaftNr} der Spieler sind optional, damit Dateien älterer
 * Versionen ohne Mannschaften weiter lesbar bleiben; deren bestehende Zuordnungen
 * im Ziel bleiben unangetastet.
 */
public final class SpielerDbJsonImportReader implements SpielerDbImportReader {

    private static final Logger logger = LogManager.getLogger(SpielerDbJsonImportReader.class);

    @Override
    public ImportRohdaten read(ImportRequest request) throws SpielerDbException {
        Path datei = request.source();
        if (!Files.isRegularFile(datei)) {
            throw ImportLesefehler.von("json_fehlt", datei);
        }
        EnumSet<ExportEntity> entities = request.entities();

        JsonObject root = leseRoot(datei);

        JsonArray spielerArray = entities.contains(ExportEntity.SPIELER)
                ? holeArrayPflicht(datei, root, "spieler")
                : new JsonArray();
        List<RohSpieler> spieler = leseSpieler(datei, spielerArray);
        List<RohVerein> vereine = entities.contains(ExportEntity.VEREINE)
                ? leseVereine(datei, holeArrayPflicht(datei, root, "vereine"))
                : List.of();
        List<RohLabel> labels = entities.contains(ExportEntity.LABELS)
                ? leseLabels(datei, holeArrayPflicht(datei, root, "labels"))
                : List.of();
        List<RohSpielerLabel> junction =
                entities.contains(ExportEntity.SPIELER) && entities.contains(ExportEntity.LABELS)
                        ? leseJunction(datei, holeArrayPflicht(datei, root, "spielerLabels"))
                        : List.of();

        boolean mitMannschaften = entities.contains(ExportEntity.VEREINE);
        JsonArray mannschaftenArray = mitMannschaften
                ? holeArrayOptional(datei, root, "vereinsmannschaften")
                : new JsonArray();
        List<RohMannschaft> mannschaften = leseMannschaften(datei, mannschaftenArray);
        JsonArray vereinsdatenArray = ExportEntity.mitVereinsdaten(entities)
                ? holeArrayOptional(datei, root, "vereinsdaten")
                : new JsonArray();
        VereinsdatenBestand vereinsdaten = mitMannschaften
                ? leseVereinsdaten(datei, vereinsdatenArray, leseMannschaftsBahnen(mannschaftenArray),
                        vollstaendigeBereiche(root, entities, mannschaftenArray))
                : VereinsdatenBestand.LEER;
        List<RohSpielerMannschaft> spielerMannschaften = mitMannschaften && root.has("vereinsmannschaften")
                ? leseSpielerMannschaften(spielerArray)
                : List.of();

        return new ImportRohdaten(spieler, vereine, labels, junction, mannschaften, spielerMannschaften,
                vereinsdaten);
    }

    private static JsonObject leseRoot(Path datei) throws SpielerDbException {
        try (Reader r = Files.newBufferedReader(datei, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(r);
            if (!root.isJsonObject()) {
                throw ImportLesefehler.von("json_wurzel", datei);
            }
            return root.getAsJsonObject();
        } catch (IOException | JsonSyntaxException e) {
            throw ImportLesefehler.mitUrsache(e, "json_lesen", datei);
        }
    }

    private static JsonArray holeArrayPflicht(Path datei, JsonObject root, String key)
            throws SpielerDbException {
        JsonElement el = root.get(key);
        if (el == null || el.isJsonNull()) {
            throw ImportLesefehler.von("json_sektion_fehlt", datei, key);
        }
        if (!el.isJsonArray()) {
            throw ImportLesefehler.von("json_sektion_kein_array", key, datei);
        }
        return el.getAsJsonArray();
    }

    private static JsonArray holeArrayOptional(Path datei, JsonObject root, String key)
            throws SpielerDbException {
        JsonElement el = root.get(key);
        return el == null || el.isJsonNull() ? new JsonArray() : holeArrayPflicht(datei, root, key);
    }

    private static List<RohMannschaft> leseMannschaften(Path datei, JsonArray arr)
            throws SpielerDbException {
        List<RohMannschaft> erg = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "vereinsmannschaften");
            erg.add(new RohMannschaft(nullableInt(o, "nr"), nullableInt(o, "vereinNr"),
                    pflichtString(datei, o, "name")));
        }
        return erg;
    }

    /** Lieblingsbahnen aus {@code vereinsmannschaften[].lieblingsbahnen}; ältere Dateien haben keine. */
    private static List<MannschaftsBahnen> leseMannschaftsBahnen(JsonArray mannschaften) {
        List<MannschaftsBahnen> erg = new ArrayList<>();
        for (JsonElement el : mannschaften) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject o = el.getAsJsonObject();
            Integer nr = nullableInt(o, "nr");
            String bahnen = text(o, "lieblingsbahnen").strip();
            if (nr != null && !bahnen.isEmpty()) {
                erg.add(new MannschaftsBahnen(nr, bahnen));
            }
        }
        return erg;
    }

    /**
     * Was die Datei vollständig enthält. Der Exporter schreibt Angaben, Logo und Lieblingsbahnen nur, wenn sie gesetzt
     * sind; mit der Sektion {@code vereinsdaten} ist Fehlendes daher in der Quelle leer. Fehlt die Sektion, ist die
     * Datei älter oder ohne Vereinsdaten exportiert – dann stehen auch leere Lieblingsbahnen ausdrücklich darin.
     */
    private static Set<VereinsdatenBereich> vollstaendigeBereiche(JsonObject root, EnumSet<ExportEntity> entities,
            JsonArray mannschaften) {
        boolean mitSektion = root.has("vereinsdaten");
        Set<VereinsdatenBereich> bereiche = EnumSet.noneOf(VereinsdatenBereich.class);
        if (mitSektion && ExportEntity.mitVereinsdaten(entities)) {
            bereiche.add(VereinsdatenBereich.ANGABEN);
            bereiche.add(VereinsdatenBereich.LOGOS);
        }
        if (mitSektion || alleMitLieblingsbahnen(mannschaften)) {
            bereiche.add(VereinsdatenBereich.LIEBLINGSBAHNEN);
        }
        return bereiche;
    }

    private static boolean alleMitLieblingsbahnen(JsonArray mannschaften) {
        for (JsonElement el : mannschaften) {
            if (!el.isJsonObject() || !el.getAsJsonObject().has("lieblingsbahnen")) {
                return false;
            }
        }
        return true;
    }

    /**
     * Vereinsdaten ({@code vereinsdaten[]}); fehlen sie, ist die Liste leer. Ein angegebenes, aber unlesbares Logo fehlt nicht, sondern ist übersprungen.
     */
    private static VereinsdatenBestand leseVereinsdaten(Path datei, JsonArray arr,
            List<MannschaftsBahnen> mannschaftsBahnen, Set<VereinsdatenBereich> vollstaendig) throws SpielerDbException {
        List<VereinDatenRepository.Eintrag> daten = new ArrayList<>();
        List<VereinDatenRepository.LogoEintrag> logos = new ArrayList<>();
        Set<Integer> logosUnlesbar = new HashSet<>();
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "vereinsdaten");
            Integer vereinNr = nullableInt(o, "vereinNr");
            if (vereinNr == null) {
                continue;
            }
            VereinDaten vereinDaten = new VereinDaten(text(o, "kuerzel"), nullableInt(o, "farbe"),
                    text(o, "ansprechpartner"), text(o, "email"), text(o, "telefon"), text(o, "webseite"),
                    text(o, "strasse"), text(o, "plz"), text(o, "ort"));
            Integer anzahlBahnen = nullableInt(o, "anzahlBahnen");
            daten.add(new VereinDatenRepository.Eintrag(vereinNr, vereinDaten,
                    new VereinBahnen(anzahlBahnen == null ? 0 : anzahlBahnen, text(o, "gesperrteBahnen"))));
            Optional<VereinLogo> logo = leseLogo(o);
            if (logo.isPresent()) {
                logos.add(new VereinDatenRepository.LogoEintrag(vereinNr, logo.get()));
            } else if (hatLogoAngabe(o)) {
                logosUnlesbar.add(vereinNr);
            }
        }
        return new VereinsdatenBestand(daten, logos, mannschaftsBahnen, vollstaendig, logosUnlesbar, Set.of());
    }

    /** Steht in der Datei ein Logo – auch ein unlesbares? Ein solches darf das Logo im Ziel nicht löschen. */
    private static boolean hatLogoAngabe(JsonObject verein) {
        JsonElement el = verein.get("logo");
        return el != null && !el.isJsonNull();
    }

    /** Logo als {@code {mimeTyp, daten}} mit Base64-Daten; unlesbare Angaben werden übergangen. */
    private static Optional<VereinLogo> leseLogo(JsonObject verein) {
        JsonElement el = verein.get("logo");
        if (el == null || !el.isJsonObject()) {
            return Optional.empty();
        }
        String mimeTyp = nullableString(el.getAsJsonObject(), "mimeTyp");
        String daten = nullableString(el.getAsJsonObject(), "daten");
        if (mimeTyp == null || daten == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new VereinLogo(mimeTyp, Base64.getDecoder().decode(daten)));
        } catch (IllegalArgumentException e) {
            logger.warn("Vereinslogo in der JSON-Datei ist kein gültiges Base64 – übergangen", e);
            return Optional.empty();
        }
    }

    private static String text(JsonObject o, String key) {
        String wert = nullableString(o, key);
        return wert == null ? "" : wert;
    }

    /**
     * Zuordnungen aus {@code spieler[].mannschaftNr}; nur für Dateien mit Sektion {@code vereinsmannschaften}. Dort
     * steht die Zuordnung jedes Spielers vollständig in der Datei: Ein fehlendes oder leeres Feld bedeutet „ohne
     * Mannschaft“ (der Exporter lässt {@code null} weg) und wird mitgeliefert, damit „Aktualisieren“ eine in der
     * Quelle entfernte Zuordnung auch im Ziel entfernt. Unlesbare Angaben und Spieler ohne NR entfallen.
     */
    private static List<RohSpielerMannschaft> leseSpielerMannschaften(JsonArray spieler) {
        List<RohSpielerMannschaft> erg = new ArrayList<>();
        for (JsonElement el : spieler) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject o = el.getAsJsonObject();
            Integer spielerNr = nullableInt(o, "nr");
            if (spielerNr == null) {
                continue;
            }
            JsonElement mannschaft = o.get("mannschaftNr");
            Integer mannschaftNr = nullableInt(o, "mannschaftNr");
            if (mannschaft == null || mannschaft.isJsonNull()) {
                erg.add(new RohSpielerMannschaft(spielerNr, null));
            } else if (mannschaftNr != null) {
                erg.add(new RohSpielerMannschaft(spielerNr, mannschaftNr));
            }
        }
        return erg;
    }

    private static List<RohSpieler> leseSpieler(Path datei, JsonArray arr)
            throws SpielerDbException {
        List<RohSpieler> erg = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "spieler");
            erg.add(new RohSpieler(
                    nullableInt(o, "nr"),
                    pflichtString(datei, o, "vorname"),
                    pflichtString(datei, o, "nachname"),
                    nullableInt(o, "vereinNr"),
                    null,
                    nullableString(o, "lizenznr")));
        }
        return erg;
    }

    private static List<RohVerein> leseVereine(Path datei, JsonArray arr)
            throws SpielerDbException {
        List<RohVerein> erg = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "vereine");
            erg.add(new RohVerein(nullableInt(o, "nr"), pflichtString(datei, o, "name")));
        }
        return erg;
    }

    private static List<RohLabel> leseLabels(Path datei, JsonArray arr)
            throws SpielerDbException {
        List<RohLabel> erg = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "labels");
            erg.add(new RohLabel(nullableInt(o, "nr"), pflichtString(datei, o, "name")));
        }
        return erg;
    }

    private static List<RohSpielerLabel> leseJunction(Path datei, JsonArray arr)
            throws SpielerDbException {
        List<RohSpielerLabel> erg = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonObject o = pflichtObjekt(datei, arr, i, "spielerLabels");
            Integer sNr = nullableInt(o, "spielerNr");
            Integer lNr = nullableInt(o, "labelNr");
            if (sNr == null || lNr == null) {
                throw ImportLesefehler.von("json_label_zuordnung_nr", i + 1, datei);
            }
            erg.add(new RohSpielerLabel(sNr, lNr));
        }
        return erg;
    }

    private static JsonObject pflichtObjekt(Path datei, JsonArray arr, int i, String section)
            throws SpielerDbException {
        JsonElement el = arr.get(i);
        if (!el.isJsonObject()) {
            throw ImportLesefehler.von("json_eintrag_kein_objekt", i + 1, section, datei);
        }
        return el.getAsJsonObject();
    }

    private static String pflichtString(Path datei, JsonObject o, String key)
            throws SpielerDbException {
        JsonElement el = o.get(key);
        if (el == null || el.isJsonNull()) {
            throw ImportLesefehler.von("json_feld_fehlt", key, datei);
        }
        return el.getAsString();
    }

    @Nullable
    private static String nullableString(JsonObject o, String key) {
        JsonElement el = o.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        String s = el.getAsString();
        return s.isEmpty() ? null : s;
    }

    @Nullable
    private static Integer nullableInt(JsonObject o, String key) {
        JsonElement el = o.get(key);
        if (el == null || el == JsonNull.INSTANCE || el.isJsonNull()) {
            return null;
        }
        try {
            return el.getAsInt();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            return null;
        }
    }
}
