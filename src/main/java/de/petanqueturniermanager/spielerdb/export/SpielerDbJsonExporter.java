package de.petanqueturniermanager.spielerdb.export;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import de.petanqueturniermanager.spielerdb.LabelDatensatz;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;

/**
 * Schreibt einen JSON-Export mit Top-Level-Struktur
 * {@code {meta, spieler, vereine, vereinsmannschaften, vereinsdaten, labels, spielerLabels}}.
 * Nur die im Scope gewählten Arrays werden geschrieben; Vereinsmannschaften und
 * die {@code mannschaftNr} der Spieler gehören zu den Vereinen (leere Arrays für nicht gewählte
 * Entities würden Re-Importer in die Irre führen).
 *
 * <p>Feldnamen werden bewusst explizit gesetzt (kein automatisches Mapping
 * aus Record-Komponentennamen), damit ein späterer Refactor der Java-Records
 * das JSON-Schema nicht versehentlich bricht.
 */
public final class SpielerDbJsonExporter implements SpielerDbExporter {

    @Override
    public void export(SpielerDbExportData data, ExportRequest request) throws SpielerDbException {
        EnumSet<ExportEntity> entities = request.entities();
        JsonObject root = new JsonObject();
        root.add("meta", baueMeta(data.meta()));

        boolean mitVereinen = entities.contains(ExportEntity.VEREINE);
        if (entities.contains(ExportEntity.SPIELER)) {
            root.add("spieler", baueSpielerArray(data, mitVereinen));
        }
        if (mitVereinen) {
            root.add("vereine", baueVereineArray(data));
            boolean mitVereinsdaten = ExportEntity.mitVereinsdaten(entities);
            root.add("vereinsmannschaften", baueMannschaftenArray(data, !mitVereinsdaten));
            if (mitVereinsdaten) {
                root.add("vereinsdaten", baueVereinsdatenArray(data.vereinsdaten()));
            }
        }
        if (entities.contains(ExportEntity.LABELS)) {
            root.add("labels", baueLabelsArray(data));
        }
        if (entities.contains(ExportEntity.SPIELER) && entities.contains(ExportEntity.LABELS)) {
            root.add("spielerLabels", baueJunctionArray(data));
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        Path datei = request.target();
        try {
            Path eltern = datei.toAbsolutePath().getParent();
            if (eltern != null) {
                Files.createDirectories(eltern);
            }
            try (BufferedWriter w = Files.newBufferedWriter(datei, StandardCharsets.UTF_8)) {
                gson.toJson(root, w);
            }
        } catch (IOException e) {
            throw new SpielerDbException("JSON-Export fehlgeschlagen: " + datei, e);
        }
    }

    private static JsonObject baueMeta(ExportMeta meta) {
        JsonObject o = new JsonObject();
        o.addProperty("version", meta.version());
        o.addProperty("exportedAt", meta.exportedAt().toString());
        if (meta.appVersion() != null) {
            o.addProperty("appVersion", meta.appVersion());
        }
        return o;
    }

    private static JsonArray baueSpielerArray(SpielerDbExportData data, boolean mitMannschaft) {
        JsonArray arr = new JsonArray();
        for (SpielerMitVerein s : data.spieler()) {
            JsonObject o = new JsonObject();
            o.addProperty("nr", s.nr());
            o.addProperty("vorname", s.vorname());
            o.addProperty("nachname", s.nachname());
            addNullableInt(o, "vereinNr", s.vereinNr());
            addNullableString(o, "lizenznr", s.lizenznr());
            if (mitMannschaft) {
                addNullableInt(o, "mannschaftNr", s.mannschaftNr());
            }
            arr.add(o);
        }
        return arr;
    }

    private static JsonArray baueVereineArray(SpielerDbExportData data) {
        JsonArray arr = new JsonArray();
        for (VereinDatensatz v : data.vereine()) {
            JsonObject o = new JsonObject();
            addNullableInt(o, "nr", v.nr());
            o.addProperty("name", v.name());
            arr.add(o);
        }
        return arr;
    }

    /**
     * Mannschaften mit ihren Lieblingsbahnen ({@code lieblingsbahnen}). Leere Lieblingsbahnen fehlen normalerweise; die
     * Sektion {@code vereinsdaten} zeigt dem Import, dass sie leer sind. Ohne diese Sektion müssen sie ausdrücklich in
     * der Datei stehen ({@code leereAngeben}).
     */
    private static JsonArray baueMannschaftenArray(SpielerDbExportData data, boolean leereAngeben) {
        Map<Integer, String> bahnen = new HashMap<>();
        data.vereinsdaten().mannschaftsBahnen().forEach(b -> bahnen.put(b.mannschaftNr(), b.bahnen()));
        JsonArray arr = new JsonArray();
        for (VereinsmannschaftDatensatz m : data.mannschaften()) {
            JsonObject o = new JsonObject();
            addNullableInt(o, "nr", m.nr());
            o.addProperty("vereinNr", m.vereinNr());
            o.addProperty("name", m.name());
            String lieblingsbahnen = m.nr() == null ? null : bahnen.get(m.nr());
            if (lieblingsbahnen != null) {
                o.addProperty("lieblingsbahnen", lieblingsbahnen);
            } else if (leereAngeben) {
                o.addProperty("lieblingsbahnen", "");
            }
            arr.add(o);
        }
        return arr;
    }

    /** Je Verein mit Angaben oder Logo ein Eintrag; das Logo als Base64. */
    private static JsonArray baueVereinsdatenArray(VereinsdatenBestand bestand) {
        Map<Integer, JsonObject> jeVerein = new TreeMap<>();
        for (VereinDatenRepository.Eintrag eintrag : bestand.daten()) {
            JsonObject o = vereinsdatenObjekt(jeVerein, eintrag.vereinNr());
            VereinDaten d = eintrag.daten();
            o.addProperty("kuerzel", d.kuerzel());
            addNullableInt(o, "farbe", d.farbe());
            o.addProperty("ansprechpartner", d.ansprechpartner());
            o.addProperty("email", d.email());
            o.addProperty("telefon", d.telefon());
            o.addProperty("webseite", d.webseite());
            o.addProperty("strasse", d.strasse());
            o.addProperty("plz", d.plz());
            o.addProperty("ort", d.ort());
            o.addProperty("anzahlBahnen", eintrag.bahnen().anzahl());
            o.addProperty("gesperrteBahnen", eintrag.bahnen().gesperrte());
        }
        for (VereinDatenRepository.LogoEintrag eintrag : bestand.logos()) {
            JsonObject logo = new JsonObject();
            logo.addProperty("mimeTyp", eintrag.logo().mimeTyp());
            logo.addProperty("daten", Base64.getEncoder().encodeToString(eintrag.logo().daten()));
            vereinsdatenObjekt(jeVerein, eintrag.vereinNr()).add("logo", logo);
        }
        JsonArray arr = new JsonArray();
        jeVerein.values().forEach(arr::add);
        return arr;
    }

    private static JsonObject vereinsdatenObjekt(Map<Integer, JsonObject> jeVerein, int vereinNr) {
        return jeVerein.computeIfAbsent(vereinNr, nr -> {
            JsonObject o = new JsonObject();
            o.addProperty("vereinNr", nr);
            return o;
        });
    }

    private static JsonArray baueLabelsArray(SpielerDbExportData data) {
        JsonArray arr = new JsonArray();
        for (LabelDatensatz l : data.labels()) {
            JsonObject o = new JsonObject();
            addNullableInt(o, "nr", l.nr());
            o.addProperty("name", l.name());
            arr.add(o);
        }
        return arr;
    }

    private static JsonArray baueJunctionArray(SpielerDbExportData data) {
        JsonArray arr = new JsonArray();
        for (SpielerLabelZuordnung z : data.spielerLabels()) {
            JsonObject o = new JsonObject();
            o.addProperty("spielerNr", z.spielerNr());
            o.addProperty("labelNr", z.labelNr());
            arr.add(o);
        }
        return arr;
    }

    private static void addNullableInt(JsonObject o, String key, @Nullable Integer wert) {
        if (wert == null) {
            o.add(key, com.google.gson.JsonNull.INSTANCE);
        } else {
            o.addProperty(key, wert);
        }
    }

    private static void addNullableString(JsonObject o, String key, @Nullable String wert) {
        if (wert == null) {
            o.add(key, com.google.gson.JsonNull.INSTANCE);
        } else {
            o.addProperty(key, wert);
        }
    }
}
