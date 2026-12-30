# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Petanque-Turnier-Manager is a **LibreOffice Calc Extension** (.oxt) for managing Petanque/Boule tournaments. It is written in Java and uses the LibreOffice UNO component model. The codebase and comments are primarily in German.

## LibreOffice Source Reference

LO source: **`/home/michael/devel/projects_massee/libreoffice`** — always check first before guessing. Key areas: `sc/` (Calc internals), `framework/` (menus/toolbars/Add-on), `framework/source/fwe/classes/addonsoptions.cxx` (XCU processing), `framework/source/uielement/toolbarmanager.cxx` (toolbar icons).

## Code Quality & Refactoring Rules

- **Strict Clean Code:** All code modifications and additions MUST strictly adhere to Clean Code principles. No exceptions.
- **Zero Warnings:** The resulting code must compile and run without ANY warnings. Proactively fix any warnings you encounter.
- **Replace Deprecated Code:** Any deprecated (`@Deprecated`) methods, classes, or APIs encountered in the modified context MUST be proactively migrated to their current, recommended alternatives.
- **Boy Scout Rule:** If you touch or modify an existing class, you MUST clean it up and refactor it to meet current quality standards (remove code smells, improve readability and structure).
- **Test Classes Included:** The strict Clean Code, zero warnings, and refactoring rules apply equally to all Test classes. Treat test code with the same care as production code.
- **Kein zellenweises Schreiben in Schleifen:** Schleifen, die einzelne Zellen nacheinander beschreiben, sind zu vermeiden. Stattdessen MUSS `RangeHelper` (zusammen mit `RangeData`/`RowData`) verwendet werden, um Daten als Block in einen Zellbereich zu schreiben.

## SpotBugs

Lauf: `./gradlew spotbugsMain` — Reports: `build/reports/spotbugs/main.{html,xml}`. Konfiguration in `build.gradle`, Filter in `config/spotbugs/exclude.xml`. Das Gate läuft mit `effort=MAX` und `reportLevel=LOW`.

**Aktueller Stand: 0 Findings bis LOW confidence.** Alle Kategorien (CORRECTNESS, MT_CORRECTNESS, PERFORMANCE, BAD_PRACTICE, STYLE, I18N, MALICIOUS_CODE) sind triagiert — entweder per Fix oder per dokumentiertem Exclude in `exclude.xml`.

**Neue Findings:** Beim Hinzufügen/Ändern von Code MUSS `spotbugsMain` clean bleiben. Echte Bugs werden gefixt; nur bei begründeten False Positives wird ein neuer `<Match>`-Block in `exclude.xml` ergänzt mit klarer Begründung (warum FP, was die Pattern-Annahme verletzt). Niemals stillschweigend per `@SuppressFBWarnings` im Code suppress'en.

**Architekturweite Excludes** (akzeptierte Kategorie-/Klassen-Pauschalen, alle in `exclude.xml` begründet):
- **`MALICIOUS_CODE`** (komplette Kategorie): Defensive-Copy-Pflicht greift nicht für UNO-Remote-Proxies, geteiltes Domain-Modell und statische Property-Registries.
- **`CT_CONSTRUCTOR_THROW`** (7 Klassen): Kein Finalizer-Attack-Risiko in plugin-internem Code.
- **`EQ_COMPARETO_USE_OBJECT_EQUALS`** (`Spieler*Ergebnis`): `compareTo` definiert Sortierung, `equals` bleibt bewusst identity-basiert.
- **`UG_SYNC_SET_UNSYNC_GET`** + **`SING_SINGLETON_GETTER_NOT_SYNCHRONIZED`**: Felder sind `volatile`, Reads brauchen kein `synchronized`.
- **`ProtocolHandler.SHARED_CONTEXT`** + **`ProtocolHandler.isEnabled` (`REC_CATCH_EXCEPTION`)**: Beabsichtigter Cross-Instance-State bzw. defensiver Catch-all für Toolbar-Stabilität.

## Build Commands

The project uses Gradle
Direct Gradle commands (when no conflicting global init.gradle exists):

```bash
./gradlew buildPlugin            # Build OXT and show output path
./gradlew buildOXT               # Create OXT extension
./gradlew test                   # Run all tests (unit only, UI tests need LibreOffice)
./gradlew test --tests "de.petanqueturniermanager.algorithmen.schweizer.SchweizerSystemTest"  # Single test class
./gradlew reinstallExtension     # Uninstall + install extension in LibreOffice
./gradlew debugLibreOffice       # Reinstall and start LibreOffice with JDWP on port 5005
```

**Build output**: `build/distributions/PetanqueTurnierManager-1.0.0.oxt`

**Requirements**: Java 25 (configured via SDKMAN in gradle.properties), LibreOffice SDK jars from `/usr/lib/libreoffice/program/classes/`.

## Architecture

### This is a LibreOffice Extension, not a standalone app

The project produces an `.oxt` file (a ZIP containing JARs, XCU config files, images, IDL interfaces). It runs inside LibreOffice Calc, not as a standalone process. All UI interaction goes through the LibreOffice UNO API.

### Entry Points

- **`comp/PetanqueTurnierManagerImpl`** — XJobExecutor: handles menu actions from the "PétTurnMngr" menu in Calc
- **`comp/RegistrationHandler`** — UNO component registration (referenced in JAR manifest)
- **`addins/GlobalImpl`** — Calc add-in implementing `addin/XGlobal`: custom spreadsheet functions (`PTM.ALG.*`)
- **`SheetRunner`** — Abstract base for long-running tournament operations (one thread at a time)

### Tournament Systems

Each tournament type has its own package under `src/main/java/de/petanqueturniermanager/`:

| Package | Tournament Type |
|---------|----------------|
| `supermelee/` | Super Melee |
| `liga/` | League |
| `jedergegenjeden/` | Round-robin (Jeder gegen Jeden) |
| `schweizer/` | Swiss system |
| `forme/` | KO rounds / elimination |

Each tournament system typically has sheet classes for: Meldeliste (entry list), Spielrunde (game round), and Rangliste (ranking).

### Key Packages

- **`comp/`** — LibreOffice integration, startup, component lifecycle, `WorkingSpreadsheet`, `OfficeStarter`
- **`helper/`** — UNO API abstraction layer (SheetHelper, ColorHelper, MessageBox, Lo)
- **`model/`** — Data classes: Team, Spieler, TeamPaarung, TeamRangliste, SpielErgebnis
- **`basesheet/`** — Base classes for sheet types (meldeliste, spielrunde, konfiguration)
- **`algorithmen/`** — Core algorithms, thematisch in Sub-Packages organisiert:

  | Sub-Package | Inhalt |
  |---|---|
  | `algorithmen/common/` | Querschnitt-Utilities: `CadrageRechner`, `GruppenAufteilungRechner`, `KoRundeTeamPaarungen`, `IsEvenOrOdd`, `WiederholungsarmePaarung` (gemeinsame Paarung mit minimalen Gegnerwiederholungen für Schweizer, Formule X und KO-Runde – keine eigene Tauschlogik mehr bauen), `MaximalePaarung` (möglichst viele erwünschte Paare, exakt, darauf aufbauend) |
  | `algorithmen/liga/` | `JederGegenJeden`, `Direktvergleich`, `DirektvergleichResult` |
  | `algorithmen/schweizer/` | `SchweizerSystem`, `SchweizerTeamErgebnis` |
  | `algorithmen/poule/` | `PouleRanglisteRechner`, `PouleGruppenRechner`, `PouleTeamErgebnis` |
  | `algorithmen/kaskaden/` | `KaskadenKoRundenPlaner`, `KaskadenKoRundenPlan`, `KaskadenKoRunde`, `KaskadenKoGruppenRunde`, `KaskadenKoFeldRechner`, `KaskadenKoFeldInfo`, `KaskadenKoSpielPaar`, `KaskadenKoPaarungsStrategie`, `KaskadenFeldBelegung` |
  | `algorithmen/formulex/` | `FormuleX`, `FormuleXErgebnis` |
  | `algorithmen/triptete/` | `TripTeteRangliste`, `TripTeteTeamErgebnis`, `TripTeteBegegnungErgebnis`, `TripTetePaarungen`, `TripTeteAufstellung`, `TripTetePartie` |
  | `algorithmen/supermelee/` | `SuperMeleePaarungenV2` |
  | `algorithmen/training/` | `TrainingsAuslosung`, `TrainingTeilnehmer`, `TrainingFormation`, `TrainingSpiel`, `TrainingAuslosungErgebnis` |
- **`addin/`** — Generated Java interface (`XGlobal`) from IDL; **`addins/`** contains the implementations (`GlobalImpl`, `AbstractAddInImpl`)
- **`konfigdialog/`** — Configuration UI dialogs
- **`sidebar/`** — Sidebar info panels (zeigt Plugin-Version als Label)

### Menu Configuration

Menu items are defined in XCU files under `registry/org/openoffice/Office/` (one per tournament system + config/download/stop).

**Jede neue oder umbenannte XCU MUSS in `META-INF/manifest.xml` als `<manifest:file-entry>` eingetragen werden.** Das Manifest ist statisch und wird nicht von Gradle generiert. Fehlt der Eintrag, wird die Datei zwar in die OXT gepackt und beim Install ins LO-Profil entpackt, aber LO ignoriert sie stillschweigend — der Menüpunkt erscheint einfach nicht. Symptom ist sehr verwirrend, weil Build, `reinstallExtension` und Datei-Inhalte alle korrekt aussehen. Bei `git mv` einer XCU also **immer** auch den `manifest:full-path`-Pfad anpassen; bei neuer Datei einen Block ergänzen; bei Löschung den Block entfernen.

**Node-Namen in XCU-Menüs müssen strikt sequenziell nummeriert sein.** Die dritte Stelle (der Zähler) darf **niemals** alphanumerische Suffixe enthalten (z.B. `B2A`, `A5A2S`). LibreOffice sortiert Nodes nach dem Namen — ein Suffix wie `A` in `B2A` führt zu falscher Anzeigereihenfolge. Bei jeder Änderung (Einfügen, Löschen) alle betroffenen Nummern neu durchnummerieren.

**Hintergrund:** Die Sortierung erfolgt in `configmgr/source/config_map.hxx` über `LengthContentsCompare` — primär nach **Stringlänge**, sekundär lexikographisch. Daher sortiert „B2A" (Länge 3) hinter alle Length-2-Slots wie „A1", „W1" etc., unabhängig von der lexikographischen Stelle. Konsequenz: einen Trenner zwischen `A0` und `A1` einzufügen ist nicht möglich, ohne *alle* anderen Top-Level-Slots derselben Submenu-Ebene auf gleiche Länge zu bringen — und selbst dann ist das Verhalten nicht stabil reproduzierbar (Versuch mit dreistelliger Normalisierung A00..A10/W10/X10..Y80/Z10/Z20 ließ in einem Test nur die `Y*`/`Z*`-Einträge sichtbar; Ursache nicht abschließend geklärt). **Pragmatik:** beim Original-Schema (zweistellig, A0..A9, W1, X1..) bleiben und auf Trenner zwischen den Top-Level-Slots verzichten.

Separator-Nodes belegen einfach den nächsten freien Slot:
```xml
<node oor:name="A5" oor:op="replace">
    <prop oor:name="URL" oor:type="xs:string">
        <value>private:separator</value>
    </prop>
</node>
```
Falsch: `B2A`, `A5A2S`, `A5A4S`

### LO-Optionsseiten (Extras > Optionen > PétTurnMngr)

Jede Optionsseite (z.B. Tab-Farben, FTP-Server) braucht **drei** Registrierungsstellen, die alle zusammenpassen müssen:
1. `registry/data/org/openoffice/Office/OptionsDialog.xcu` — `<node>` unter `Nodes/PetanqueTurnierManager/Leaves` mit `Label`, `OptionsPage` (Pfad zur `.xdl`) und `EventHandlerService` (Service-Name).
2. `PetanqueTurnierManager.components` — `<implementation>`/`<service>`-Eintrag für den Event-Handler (moderner UNO-Registrierungsmechanismus).
3. **`src/main/resources/de/petanqueturniermanager/comp/RegistrationHandler.classes`** — reine Text-Liste, eine Klasse pro Zeile, von `RegistrationHandler.__getComponentFactory()` durchsucht (Backward-Compat-Mechanismus, siehe `RegistrationHandler.java`).

**Fehlt der Event-Handler in `RegistrationHandler.classes` (Nr. 3), liefert `__getComponentFactory` `null`.** Laut LO-Quellcode (`cui/source/options/treeopt.cxx`, `ExtensionsTabPage::CreateDialogWithHandler`) wird die Optionsseite dann **überhaupt nicht erstellt** — der Baum-Eintrag erscheint normal und ist klickbar, aber die Seite bleibt komplett leer (kein Label, keine Controls, keine Fehlermeldung, keine Exception irgendwo im Log). Sehr verwirrend, weil `.components`, `OptionsDialog.xcu` und die `.xdl` alle korrekt aussehen und Build/`reinstallExtension` fehlerfrei laufen.

Bei jeder neuen Optionsseite: alle drei Stellen ergänzen. `LibreOfficeOptionsPackagingTest.optionsEventHandlerSindRegistriert()` prüft automatisch, dass jeder bekannte Options-Event-Handler in **beiden** Registrierungspfaden (`.components` UND `RegistrationHandler.classes`) eingetragen ist — bei neuem Handler dort in die Liste aufnehmen.

### IDL / Add-in Interfaces

IDL files in `idl/` define the XGlobal interface for Calc functions. The `addin/` package contains the generated Java interface from IDL. IDL compilation is not automated in Gradle (see BUILD_ISSUES.md) — interfaces must be generated manually or the project should be migrated to a modern IDL-free approach.

## Testing

- **Framework**: JUnit 4, AssertJ, Mockito, PowerMock
- **Unit tests**: Algorithm and model tests run standalone with `./gradlew test`
- **UI tests**: Classes ending in `UITest` extend `BaseCalcUITest`, which launches a headless LibreOffice instance via `OfficeStarter` using the user's installed extension from `~/.config/libreoffice/4`. These tests require the extension to be installed first via `./gradlew reinstallExtension`.
- **PTM-Online-Zusammenspiel**: eigenes Sourceset `src/ptmOnlineTest`, nur über `./gradlew ptmOnlineTests` (nicht Teil von `test`, `uiTests`, `runAllTests`). Startet einen echten PTM-Online-Worker (`wrangler dev` aus dem Online-Repo, Standard `../Petanque-Turnier-Manager-Online`, sonst `-Pptmonline.repo=...`) lokal mit frischer D1 unter `build/ptmonline-e2e`, ohne `.dev.vars` (kein Mailversand). Voraussetzung im Online-Repo: `npm install` und `npm run build`. Zugangsdaten werden nur im Speicher ersetzt (`LibreOfficePtmOnlineSpeicher.setZugangsdatenForTest`), das LO-Profil bleibt unberührt.

### Reproduzierbare Zufallsdaten – `RandomSource`

Alle `Random`-/`ThreadLocalRandom.current()`-/`Collections.shuffle(list)`-Aufrufe im Produktivcode laufen über `de.petanqueturniermanager.helper.random.RandomSource`. Default-Pfad ist verhaltensgleich zu `ThreadLocalRandom`; im Test kann per Thread-lokal gesetztem Seed exakte Reproduzierbarkeit erzwungen werden.

**Regeln für neuen Code:**
- Niemals `new Random()` oder `ThreadLocalRandom.current()` direkt verwenden – immer `RandomSource.nextInt(...)` bzw. `RandomSource.asJavaRandom()`.
- `Collections.shuffle(list)` ist verboten – stattdessen `Collections.shuffle(list, RandomSource.asJavaRandom())`.

**Test-Pattern für E2E-`*TurnierTestDaten`-UI-Tests:**

```java
@BeforeEach @Override
public void beforeTest() {
    super.beforeTest();
    RandomSource.setSeed(42L);
}

@AfterEach
public void resetRandom() {
    RandomSource.reset();
}
```

Anschließend Sheets per `validateWithJson(rangeData, jsonFile)` (aus `BaseCalcUITest`) gegen JSON-Referenzdateien unter `src/test/resources/de/petanqueturniermanager/<system>/` validieren.

**JSON-Referenzen erfassen / aktualisieren:**
1. Im Test temporär `writeToJson(name, range, sheet, doc)` vor dem `validateWithJson(...)`-Aufruf aktivieren.
2. Test laufen lassen – die Datei wird in `$HOME` geschrieben.
3. Datei nach `src/test/resources/.../<package>/` kopieren.
4. `writeToJson(...)`-Aufruf wieder auskommentieren.
5. Bei mehreren JSONs pro Test: iterativ vorgehen, nach jedem Capture die JSON nach Resources kopieren und Test erneut laufen lassen (jeder Lauf erfasst eine weitere Datei, da der Test beim ersten fehlenden Reference-File abbricht).

Beispiele: `KoTurnierTestDatenUITest`, `MaastrichterTurnierTestDatenUITest`, `JGJTurnierTestDatenUITest`, `FormuleXTurnierTestDatenUITest`.

## tools/ – Standalone-Analyseskripte

Unter `tools/` liegen Python-Skripte (nur Standard-Bibliothek), die unabhängig von LibreOffice eine ODS einlesen und Konsistenz prüfen. Sind nicht Teil der OXT.

- `tools/analyse_supermelee_spieltag.py <datei.ods>` – Konsistenz-Analyse eines Supermelee-Spieltags: Mitspieler-/Gegner-Wiederholungen, Rangliste-Werte (inkl. Default-Buchung für nicht angetretene Spieler via Property `Nicht gespielte Runde, ± Punkte`) und Sortierung (`Siege ↓ → Punkte ↓ → Δ ↓ → Σ+ ↓`, **kein Direktvergleich**).

Details: `tools/README.md`.

## Known Build Issues

See `BUILD_ISSUES.md` for details on:
1. IDL-to-Java interface generation not automated in Gradle

## Sidebar

Factory-Eintrag in `.components` aktiv. `InfoSidebarContent` zeigt nur die installierte Plugin-Version als einzelnes Label (via `ExtensionsHelper.getVersionNummer()`). `SidebarUITest` ist aktiv – setzt `reinstallExtension` voraus.

**Regeln:** Keine globalen Komponenten (`NewReleaseChecker` o.ä.) in der Sidebar verwenden. Sidebar-Inhalt minimal halten.


### Zellstile (CellStyles) und Sheet-Schutz – kritische LO-Einschränkung

**Regel**: `CellStyleHelper.apply()` wirft `RuntimeException` sobald **irgendein** Sheet tab-geschützt ist (LO: `sc/source/ui/unoobj/styleuno.cxx` `ScStyleObj::setPropertyValue_Impl`). Absichtliche LO-Einschränkung, kein Bug.


## Blattschutz im Turnier-Modus
Details und Implementierungsmuster: `turniersysteme/BLATTSCHUTZ.md`

**Kritische Regeln:**
- `zelleStylesAktualisieren(ws)` **vor** jedem `protect()` – sonst LO-RuntimeException
- Lazy-Unprotect **pro Blatt**: `ensureUnprotectedInScope(zielSheet)`, wenn das Zielblatt bekannt ist. Die Variante ohne Parameter entsperrt alle Blätter und ist nur für Strukturänderungen gedacht. Grund: Jedes protect/unprotect zeichnet in LO neu, und Hintergrundläufe nach jeder Eingabe ließen sonst die gerade getippte Zelle in der Spielrunde flackern
- `setPropertyValue("ConditionalFormat", ...)` bei aktivem Sheet-Schutz: **lautlos** gelöscht → vor `upDateSheet()` entsperren
- `CellProtection.IsLocked = false` (nicht IsProtected) für editierbare Bereiche; Klasse `com.sun.star.util.CellProtection`
- Neues System: `FooBlattschutzKonfiguration implements IBlattschutzKonfiguration` + `BlattschutzRegistry.register()`
- `CellStyleHelper.from(XSpreadsheetDocument, AbstractCellStyleDef).apply()` für Kontexte ohne ISheet

## Zebra-Zeilenfarbe & Editierfarbe

**Regel:** Die Zeilen-Zebrafarbe wird **immer direkt** als Zellhintergrund geschrieben (`SheetHelper.faerbeZeilenAbwechselnd`), **nie** als bedingte Formatierung (CF). Gründe: CF geht bei der HTML-Generierung verloren, und eine unbedingte Zebra-CF (`ISEVEN(ROW())`) greift immer zuerst und verdeckt jede danach angehängte Regel – insbesondere die Editierfarbe (Bug: Formule-X/KO/Kaskade/TripTete-Meldeliste zeigte Teamname/Verein/SP/Aktiv nicht als editierbar).

- Editierbare Zellen: `EditierbaresZelleFormatHelper.anwenden()` **nach** dem `clear()`-Aufbau der Fehlerregeln einer Spalte (Fehler hat Vorrang, Editierfarbe danach). Zusammengesetzte Bedingungen wie `AND(ISEVEN(ROW());<Bedingung>)` sind erlaubt.
- Meldelisten-Aufbau: `formatZeilenfarben()` löscht zuerst alte CF spaltenweise (`ConditionalFormatHelper.clearSpaltenweise`, bereinigt Altdokumente) und schreibt dann das Zebra direkt.

**Quality Gate (dreistufig):** `formulaIsEvenRow()/formulaIsOddRow()` existieren nicht mehr (Compile-Zeit); `ConditionalFormatHelper.applyAndDoReset()` überspringt eine reine Zebra-Formel (`istReineZebraFormel`) und loggt sie als Warnung (mit Stacktrace zur Aufrufstelle) – **bewusst ohne Abbruch**, die Sheet-Generierung darf deswegen nie stoppen; `ZebraNichtPerConditionalFormatKonventionTest` (Quelltext-Scan in `arch/`) bricht den Build. UITest-Prüfhilfe: `EditierfarbePruefung` (`src/test/.../helper/sheet/`), Beispiele `*MeldeListeEditierfarbeUITest`.

## Native Datengültigkeit (Eingabeprüfung)
Details und Übersicht aller Regeln: `turniersysteme/DATENGUELTIGKEIT.md`

**Kritische Regel:** Die Bahnspalte (manuelle Bahnvergabe) ist **bewusst locker**: Text erlaubt, keine Eindeutigkeitsprüfung, nur Warnung statt Ablehnung. Nicht wieder verschärfen – harte Eindeutigkeit blockiert das Tauschen zweier Bahnen, Bahnbezeichnungen wie „A3" sind üblich.

## SheetSyncListener – Architekturregeln
Details und Muster: `turniersysteme/RANGLISTE_LISTENER.md`. Generische Infrastruktur in `helper/sheetsync/` (ehemals `helper/rangliste/`), genutzt für Ranglisten UND andere Sheet-Synchronisationen (z. B. Supermelee-Spieltag-Teilnehmerliste).

**Kritische Regeln:**
- **NIEMALS** Vollaufbau-Klassen (`*RanglisteSheet`, `SupermeleeTeilnehmerSheet`) direkt im Listener registrieren → Race Condition mit `forceCreate()`
- **IMMER** `*SheetUpdate`-Klasse verwenden (nur Datenbereich, kein `forceCreate`)
- `setActiveSheet()` in `*SheetUpdate.doRun()` verboten – revertiert LO-Tab-Klick-Handling
- Neue Sync-Einträge nur in `comp/SheetSyncKatalog` (eine Registry für Tab-Wechsel **und** Nachziehen)
- Leser abgeleiteter Blätter (Webserver, PTM-Online-Live, Export, WhatsApp, neue Exporte) rufen vor dem Lesen `SheetSyncNachzieher.get().zieheNach(ws, modus)` – keine eigenen Pro-System-Listen
- Jeder Sync-Neuaufbau läuft ohne eigenen Rückgängig-Eintrag (`RueckgaengigSperre` = versteckter Undo-Kontext, `SheetRunner.ohneRueckgaengig()`); **nicht** `XUndoManager.lock()` (Calc hebt die Sperre per `ScDocument::EnableUndo(bOld)` wieder auf), **nicht** `IsUndoEnabled=false` (löscht die Rückgängig-Liste)

## Threading: VCL/UNO-UI NUR auf dem LO-Main-Thread

**Eiserne Regel:** Jede VCL-/UNO-UI-Operation MUSS auf dem LO-Main-Thread laufen. Dazu gehören u.a. `window.dispose()`, Fenster-/Control-Neuaufbau, `XFixedText.setText()`, `XPropertySet.setPropertyValue(...)` auf UI-Models/Peers, `XLayoutManager.requestElement()/showElement()`, `setVisible(...)`.

**Warum:** VCL ist durch die SolarMutex geschützt und nicht thread-safe. Die UNO-Bridge synchronisiert nur **Inter-Prozess**-Aufrufe, NICHT in-process-Java-Calls — ein direkter UI-Aufruf aus einem Fremd-Thread geht ungebremst an VCL. Folge: **Deadlock/Freeze** (v.a. Windows; Linux-Backend ist toleranter und maskiert den Bug) oder **SIGSEGV**. Symptom einer solchen Race: „mit TRACE-Logging langsamer, aber stabiler".

**Hintergrund-Thread-Notification-Quellen (Callbacks feuern NICHT auf dem Main-Thread):**
- `SheetRunner.benachrichtigeListener()` → SheetRunner-Worker-Thread
- `TimerManager.emittiere()` → `PTM-Timer`-Executor-Thread (jeder Tick)
- `WebServerManager` / `ReleaseUpdateService`-StatusListener → eigene Threads
- `PtmOnlineAenderungsKanal` (WebSocket-Sofort-Signal von PTM-Online) → Listener auf `HttpClient`-Threads; ruft nur `planeMeldungsAbruf` auf, nie UNO/VCL

**Pflicht:** In jedem Listener/Callback, der aus einem dieser Threads feuert, NIE direkt UI anfassen. Stattdessen Zustand im Fremd-Thread lesen, dann die UI-Arbeit per **`LoMainThread.post(xContext, () -> ...)`** auf den Main-Thread marshallen. `LoMainThread.post` reiht das Runnable via `AsyncCallback`/`PostUserEvent` in die Main-Thread-Queue ein (FIFO, läuft erst nach dem aktuellen Event → löst zugleich Thread-Wechsel UND VCL-Re-Entranz). Referenz-Implementierungen: `ProcessBox` (`runOnMain`), `InfoSidebarContent` (`aufMainThread`), `SheetListeSidebarContent`, `TimerToolbarSteuerung`.

**Ausnahme:** Reines „Pull"-Statusmelden ist ok — z.B. `ProtocolHandler.notifyAllListeners()` feuert nur `statusChanged(FeatureStateEvent)`; LO holt sich den Zustand thread-sicher selbst ab.

**Neuer Listener-Code:** Vor dem Commit prüfen, ob der Callback auf einem Fremd-Thread feuert. Wenn ja UND er UI anfasst → `LoMainThread.post` ist Pflicht.

**Absicherung (zweistufig):**

1. `HintergrundListenerVclKonventionTest` (Quelltext-Scan) schlägt fehl, wenn eine Klasse einen Fremd-Thread-Listener registriert/implementiert UND eindeutige VCL-Control-APIs (`showElement`/`requestElement`/`XFixedText`/`XListBox`/`XControl`/…) referenziert, ohne `LoMainThread`/`runOnMain` zu nutzen. Heuristik: UI-Mutation, die in eine **Hilfsklasse** ausgelagert ist, wird hier nicht erkannt.

2. `ThreadingCallGraphArchTest` (ArchUnit, `src/test/java/de/petanqueturniermanager/arch/`) schließt genau diese Hilfsklassen-Lücke: er verfolgt den **klassenübergreifenden Aufruf-Graphen** ab den Off-Thread-Wurzeln (`TimerListener`, `ITurnierEventListener`, `IGlobalEventListener`, `ProtocolHandler.notifyAllListeners`) und meldet jede erreichbare UNO-UI/VCL-Senke (`XLayoutManager.requestElement/showElement/hideElement`, `XFixedText.setText`, …). Wrapper: `FreezingArchRule` — der eingefrorene Bestand liegt in `config/archunit/frozen-threading-violations/`, **nur NEU** hinzukommende Off-Thread→VCL-Kanten brechen den Build.

**Wichtig zum Freeze:** Eingefrorene Einträge sind NICHT automatisch „ok". ArchUnit faltet inline-Lambdas (`LoMainThread.post(ctx, () -> …)`) in die umschließende Methode → der Marshalling-Schnitt ist im Graph unsichtbar, korrekt-marshallte Pfade erscheinen daher als (akzeptierte) Verstöße. **Methodenreferenzen** (`post(ctx, this::foo)`) wirken dagegen als echter Schnitt und tauchen gar nicht erst auf — bei neuem Marshalling-Code daher Methodenreferenz bevorzugen. Re-Freeze nur nach manueller Prüfung, dass der neue Pfad wirklich über `LoMainThread.post`/`runOnMain` läuft: `freeze.refreeze=true` in `src/test/resources/archunit.properties` setzen, einmal laufen lassen, Store committen, Flag zurücknehmen.

## Hintergrundläufe: keine Neuberechnung während der Zelleingabe

`XCalculatable.calculate()`/`calculateAll()` schließen in LO eine laufende Zelleingabe ab (`ScDocShell::DoRecalc` → `ScModule::InputEnterHandler()`, `sc/source/ui/docshell/docsh4.cxx`). Läuft das im Hintergrund, während der Anwender zügig „13“ tippt, wird die „1“ übernommen und die „3“ überschreibt sie – die erste Ziffer verschwindet.

- `XCalculatable` nur über `WorkingSpreadsheet.getxCalculatable()` bzw. `helper/Neuberechnung` beziehen.
- Automatische Läufe während der Ergebniserfassung (Sheet-Sync beim Tabwechsel, Nachzieher des Webservers, PTM-Online) starten mit `SheetRunner.eingabeschonend()`: Die Automatik bleibt an (`enableAutomaticCalculation(false)` wird ignoriert), `calculate()`/`calculateAll()` laufen nur bei ausgeschalteter Automatik – Calc rechnet veraltete Formeln beim Lesen/Sortieren ohnehin nach.
- Derselbe Modus verhindert Blattwechsel: `TurnierSheet.setActiv()` ist darin wirkungslos, `NewSheet.forceCreate()` leert ein vorhandenes Blatt statt es neu anzulegen. Blätter nie an `TurnierSheet` vorbei aktivieren.
- Webserver-Leser: `Neuberechnung.nurFallsAutomatikAus(...)`.
- Gate: `NeuberechnungEingabeschonendKonventionTest` (Quelltext-Scan nach `XCalculatable.class`, begründete Allowlist).

## Mehrere offene Turnier-Dokumente: kein fokus-basierter Dokumentzugriff

**Bug-Klasse (zwei Fixes am 2026-08-19, `286754dc` und `e828766b`):** Code, der für ein bestimmtes, konkretes Dokument gelten soll (ein Hintergrund-Thread, der Sheets für Dokument B aufbaut; ein Toolbar-Status-Listener, der zu Dokument A/dessen Frame gehört), löste das relevante `XSpreadsheetDocument` fokus-basiert auf (`DocumentHelper.getCurrentSpreadsheetDocument(...)`, `getCurrentSpreadsheetDocumentFrom(...)`, `ProtocolHandler.holeAktivesDokument()`). Ist parallel ein zweites Turnier-Dokument geöffnet und hält gerade den UI-Fokus, liefert dieser Pfad das falsche Dokument — Properties (`PTM.ALG.INTPROPERTY(...)`), Toolbar-Enabled-Status oder Sortier-Dropdown-Häkchen "lecken" dann zwischen den Dokumenten.

**Regel:** Diese fokus-basierten Methoden dürfen NICHT für funktionale Entscheidungen (Properties lesen/schreiben, Enabled-/Status-Berechnung, Dropdown-Zustand o.ä.) verwendet werden, wenn der Aufrufer eigentlich ein bestimmtes Dokument meint. Zulässig bleiben sie nur für reines UI-Tracing/Logging oder echte "was hat gerade den Fokus"-Fragen (z.B. Druckvorschau-Erkennung).

**Stattdessen, je nach Kontext:**
- Callback/Listener, der an einem Frame hängt → Dokument beim Registrieren über den Frame auflösen (Muster: `ProtocolHandler.ermittleDokumentAusFrame()`), nicht bei jeder Statusabfrage neu fokus-basiert.
- Hintergrund-Code (SheetRunner, onLoad), der für ein bestimmtes Dokument läuft → `de.petanqueturniermanager.comp.DokumentKontext` (ThreadLocal) setzen, bevor die Arbeit läuft (`mitKontext`/`mitKontextWerfend`).
- Calc-Add-in-Funktion (`PTM.ALG.*`), die Dokumentdaten liest → in `AddInGlobal.idl`/`XGlobal` als ersten Parameter `XPropertySet dokument` (Caller, `SC_ADDINARG_CALLER`). Calc setzt dort verdeckt das Modell des Dokuments der Formelzelle ein; in der Formel erscheint er nicht. Funktionen, die nur mit ihren Argumenten rechnen (auch Bereiche/Arrays aus anderen Blättern), brauchen ihn nicht.

**Pflicht-Regressionstest:** Jeder neue dokumentbezogene State-Mechanismus (Property, Toolbar-Status, Sidebar-Inhalt, Dropdown, …) braucht einen Test nach dem Muster von `GlobalImplMehrDokumenteUITest` bzw. `ProtocolHandlerStatusPerFrameTest`: zwei Dokumente gleichzeitig offen, unterschiedliche Werte, Fokus explizit auf das "falsche" Dokument gelegt, dann prüfen dass der Mechanismus trotzdem den Wert des gemeinten Dokuments liefert.

**Automatisiertes Gate:** `DokumentFokusKonventionTest` (Quelltext-Scan, `src/test/java/de/petanqueturniermanager/arch/`) vergleicht alle Aufrufstellen der o.g. fokus-basierten Methoden gegen eine hart codierte Allowlist. Eine neue Datei oder eine höhere Trefferzahl in einer bestehenden Datei lässt den Test fehlschlagen — jeder neue fokus-basierte Zugriff muss dadurch bewusst geprüft und die Allowlist im selben Commit begründet erweitert werden.

## Dokument-Kompatibilität & Migration (Dokument- vs. Plugin-Version)

Zentrale Stelle: `comp/kompatibilitaet/DokumentKompatibilitaet`. Sie vergleicht die im Dokument gespeicherte Version (`BasePropertiesSpalte.KONFIG_PROP_ERSTELLT_MIT_VERSION`) mit der installierten Plugin-Version und mit der Liste der Migrationsschritte (`SCHRITTE`, je ein `DokumentMigration` pro Versionssprung).

**Ergebnis (`Status`):**
- `KOMPATIBEL` – nichts zu tun.
- `MIGRATION_NOETIG` – alle offenen Schritte sind migrierbar: Sie laufen vor dem Lauf nacheinander (aufsteigend nach `abVersion()`), **danach** wird die Plugin-Version ins Dokument geschrieben.
- `ZU_ALT` – mindestens ein offener Schritt ist nicht migrierbar: Das Dokument wird **nicht** aktualisiert, auch die gespeicherte Version bleibt. Jeder Lauf bricht mit `AltesDokumentException` ab; beim Öffnen erscheint einmal eine Warnung (`DokumentKompatibilitaetsHinweis`), das Dokument öffnet aber normal.
- `NEUER_ALS_PLUGIN` – Dokument einer neueren Plugin-Version: Warnung beim Öffnen, die gespeicherte Version wird nie heruntergesetzt.

**Einstiegspunkte:**
- `SheetRunner.run()` ruft `stelleAktualisierbarSicher(ws)` vor jeder Änderung auf (vor `updateKonfigurationSheet()` und vor dem Blattschutz-Scope).
- Geänderte Übersetzung eines Blattnamens (`sheet.name.*`): alten Namen in `AlteBlattnamen.UMBENENNUNGEN` eintragen. Formeln werden mit dem aktuellen Namen aufgebaut; `stelleAktualisierbarSicher` benennt den alten Reiter versionsunabhängig um, Calc zieht die Bezüge mit.
- `DocumentHelper.setDocErstelltMitVersion()` schreibt nur, wenn `darfVersionSchreiben(ws)` es erlaubt – also nur bei `KOMPATIBEL`, **nie vor einer offenen Migration** (die angehobene Version ließe sie sonst für immer aus). Das schützt auch den Dialog „Version stimmt nicht überein“ (`BaseKonfigurationSheet`) und den Menüpunkt „Update Dokument Plugin-Version“ (läuft als SheetRunner `PluginVersionAktualisieren`, migriert also zuerst). Nach der Migration schreibt nur `stelleAktualisierbarSicher` über `setDocErstelltMitVersionNachMigration`.

**Aktuelle Schritte:** `TeamUuidUmstellung` (ab `5.40.00`, **nicht migrierbar**): Seit 5.40.00 identifiziert die UUID in der Nr-Zelle ein Team, vorher die Teamnummer. Ältere Dokumente werden bewusst nicht umgestellt, weil ihre Spielrunden über Nummern auf Teams verweisen. `AnzahlBahnenUmbenennung` (ab `5.40.46`, migrierbar): Property „Zeitplan Anzahl Bahnen“ → „Anzahl Bahnen“. `MeleeAnmeldungStatusZeilenEinfuegen` (ab `5.40.53`, migrierbar): fügt in Mêlée-Anmeldung-Blättern oben Status- und Zählerzeile ein (`MeleeAnmeldungStatusZeilen`); altes Layout erkannt an der Überschrift in Zeile 0 / Spalte „Übernommen“. `AnwurfSpalteEinfuegen` (ab `5.40.56`, migrierbar): fügt in Spielrunden von Schweizer, Maastrichter-Vorrunden, Formule X und Supermêlée die Anwurf-Spalte vor Team A ein (ausgeblendet); erkannt am Kopf „●“ (`AnwurfSpalte.SYMBOL`). Zieht feste Spaltennummern in `ADDRESS(…)` (Fehlerregeln der Ergebniszellen, Supermêlée-Plus-/Minus-Formeln) nach – Calc passt diese beim Spalteneinfügen nicht an; neue Formeln nutzen `COLUMN($X$1)`. `TrainingWunschgegnerSpaltenEinfuegen` (ab `5.50.20`, migrierbar): fügt im Blatt „Teilnehmer“ des Trainings die Spalten Wunschgegner und Gegner-Formation vor der ausgeblendeten Spieler-Nr ein; erkannt an deren Überschrift.

**Dokumente ohne gespeicherte Version:** Jeder Schritt entscheidet selbst über `istNoetigOhneVersion(ws)` am Inhalt (Team-UUID: nummerierte Meldungen ohne jede UUID). Ohne Merkmal gilt ein Dokument als aktuell – sonst würde ein gerade neu angelegtes Dokument gesperrt. Mit gespeicherter Version entscheidet **nur** die Version, nicht der Inhalt (eine in ein aktuelles Dokument eingefügte nummerierte Liste wird normal übernommen).

**Neuen Migrationsschritt anlegen:**
1. Klasse in `comp/kompatibilitaet/` mit `implements DokumentMigration`: `abVersion()` = erste Plugin-Version mit dem neuen Format, `istMigrierbar()`, ggf. `istNoetigOhneVersion()`.
2. Bei migrierbaren Schritten `migriere(ws)` implementieren. Muss **idempotent** sein (die Version wird erst nach allen Schritten angehoben) und läuft noch ohne Blattschutz-Scope → selbst über `BlattschutzManager` absichern; blockweise schreiben (`RangeHelper`).
3. In `DokumentKompatibilitaet.SCHRITTE` eintragen.
4. Unit-Test in `DokumentKompatibilitaetTest` (UNO-frei über `bewerte(...)`), bei Bedarf UITest nach dem Muster `AltesDokumentUITest`.
5. Zeile in der Wiki-Tabelle „Wann wird eine Turnierdatei umgestellt?“ (`../Petanque-Turnier-Manager.wiki/Update-und-Version-zuruecksetzen.md`) ergänzen – wird zusätzlich bei jedem Release geprüft (`RELEASE.md`, Schritt 1).

**Versionsvergleich:** ausschließlich über `VersionVergleicher` bzw. `io.github.g00fy2.versioncompare.Version` (`alsVersion`, `istAelterAls` = `isAtLeast(v, ignoreSuffix=true)`, Sortierung über `Version` als `Comparable`). Vorabversionen (`-dev`, `-rc1`) zählen wie ihr Release. Keine eigenen Parser/Comparatoren bauen.

## Business Logic & Rules

Regeln für jedes Turniersystem sind in `turniersysteme/` dokumentiert:

| System | Datei |
|---|---|
| Schweizer System | `03_Schweizer.md` |
| Supermelee | `07_Supermelee.md` |
| KO | `05_KO.md` |
| Maastrichter | `04_Maastrichter.md` |
| Kaskaden / A-B-C-D | `06_Kaskaden-KO.md` |
| Arena-Pétanque | `16_ArenaPetanque.md` |
| Crazy-Mêlée | `15_CrazyMelee.md` |
| Dänisches System | `11_DaenischesSystem.md` |
| Kölner Sextet | `10_KoelnerSextet.md` |
| Monrad-System | `12_MonradSystem.md` |
| Tête-Series | `14_TeteSeries.md` |
| Trip-Tête / Trio | `09_TripTete.md` |
| Poule-AB | `02_Poule-AB.md` |
| Formule_X | `08_Formule_X.md` |
| Training (kein Turnier) | `18_Training.md` |
| Anwurf auslosen (systemübergreifend) | `ANWURF.md` |

### UNO API Strict Rules
- **NEVER use standard Java casts** for UNO interfaces (e.g., `(XSpreadsheetDocument) doc` is forbidden).
- **ALWAYS use `UnoRuntime.queryInterface()`**: `XSpreadsheetDocument doc = UnoRuntime.queryInterface(XSpreadsheetDocument.class, obj);`
- **Helper Usage:** Whenever possible, use the abstractions in `de.petanqueturniermanager.helper.Lo` instead of writing raw UNO boilerplate.

### Calc-Formeln in `SheetHelper.setFormulaInCell()` – immer englische ODF-Funktionsnamen

`SheetHelper.setFormulaInCell()` ruft intern `xCell.setFormula()` auf – das ist die **ODF-Formelsprache**, die **sprachunabhängig** und immer englisch ist. Das gilt für **alle Locales** (Deutsch, Französisch, Niederländisch, Spanisch, …) – lokalisierte Funktionsnamen führen in jeder Spracheinstellung zu `#NAME?`.

Eine kleine Übersetzungsliste (`FORMULA_GERMAN_SEARCH_LIST` in `SheetHelper`) übersetzt einige deutsche Namen automatisch – aber diese Liste ist unvollständig:

| Java-Code (deutsch, übersetzt) | ODF-Name |
|-------------------------------|---------|
| WENN | IF |
| ISTZAHL | ISNUMBER |
| ISTNV | ISNA |
| WENNNV | IFNA |
| ANZAHL | COUNT |
| ANZAHL2 | COUNTA |
| ZÄHLENWENN | COUNTIF |
| ISOKALENDERWOCHE | ISOWEEKNUM |

**Alle anderen Funktionen MÜSSEN direkt mit ODF-Namen geschrieben werden** – insbesondere:
- `VLOOKUP` (nicht `SVERWEIS`, nicht `RECHERCHEV`, nicht `VERT.ZOEKEN` o.ä.)
- Referenz-Syntax für Fremdblätter: `$'Sheetname'.$A$1:$B$999` (mit `$`-Prefix und Single Quotes)

Beispiel korrekt: `"VLOOKUP(" + nr + ";$'" + SheetNamen.meldeliste() + "'.$A$1:$B$999;2;0)"`

## Code Style & Language
- **Language:** All new class names, methods, variable names, JavaDoc, and inline comments MUST be in German to match the existing codebase.
- **UI Strings & i18n:** **EVERY string visible to the user** (sheet column headers, cell contents, comments, MessageBox texts, processbox messages, error messages, labels,menus, titles – anything the user can read) **MUST be managed via the i18n framework** using `I18n.get("key")`. This applies to all new code AND any previously hardcoded strings found during work. Translations must be added to all existing language files: `messages.properties` (DE/default), `messages_en.properties`, `messages_fr.properties`, `messages_nl.properties`, `messages_es.properties` in `src/main/resources/de/petanqueturniermanager/i18n/`. Never write a user-visible string literal directly into Java code.
- **Java Features:** The project uses Java 25. Feel free to use modern features like `var`, records, switch expressions, and text blocks where appropriate.
- **Nullness-Annotationen — Standard ist JSpecify** (`org.jspecify.annotations.*`). Andere Annotationen (`javax.annotation.Nullable` aus JSR-305, `org.jetbrains.annotations.*`, `org.checkerframework.*`) sind **verboten** für neuen Code. Konvention:
  - `@NullMarked` an `package-info.java` setzen, sobald ein (Sub-)Paket NullAway-clean ist; dann gilt dort *non-null by default*.
  - Innerhalb annotierter Pakete nur `@org.jspecify.annotations.Nullable` für Felder/Parameter/Rückgaben, die `null` sein dürfen.
  - Außerhalb annotierter Pakete: keine Annotationen — alter Code bleibt unangetastet, NullAway ignoriert ihn (`AnnotatedPackages` in `build.gradle` ist die Allowlist).
  - Aktuell annotiert: `de.petanqueturniermanager.helper.random`. Weitere Pakete iterativ.

## Error Handling & Logging
- **Do not swallow exceptions:** Never write empty `catch` blocks.
- **User Feedback:** If an error occurs during a user action (e.g., in a menu command), catch the exception and display it to the user using the `de.petanqueturniermanager.helper.MessageBox` class.
- **Stacktraces:** Always log the stacktrace to the logger
