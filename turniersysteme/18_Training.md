# Training

Trainingsbetrieb im Verein, ausdrücklich **kein Turnier**: keine Ergebnisse, keine Rangliste.
Anlass: Issue #47 (mehrere Ligamannschaften, Gastbouler, Spielführer testen Formationen).

Untermenü **„Training“** im Hauptmenü „PétTurnMngr“ hinter den Turniersystemen, abgesetzt durch einen Trenner
(`Addons_D2_Separator.xcu`, `Addons_D3_Training.xcu`). Aufbau wie bei den Turnieren: „Start (neuer Trainingstag)“ ·
„Spielsystem-Beschreibung“ (`ptm:training_wiki`) · Trenner · Spielführer-Dateien erstellen/einlesen · Trenner ·
Auslosen. Turniersystem `TurnierSystem.TRAINING` mit Konfiguration und Turniermodus wie die Turniere. Code: `training/`,
Algorithmus `algorithmen/training/`. Anwender-Doku: Wiki-Seite
[Training](https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Training).

**Toolbar** (`TrainingToolbarStrategie`), jeder Button mit derselben Bedeutung wie in den Turnieren: Weiter und Neu
auslosen → Auslosen; Spieler-DB übernehmen → Gäste; Checkin → Blatt „Teilnehmer“ (die Anwesenheitsliste) neu
schreiben und anzeigen (`TrainingTeilnehmerAktualisieren`); Spieltag-Leiste (`TurnierSystem.hatSpieltagLeiste()`)
„Nächster Spieltag“ → Start (neuer Trainingstag), im `ProtocolHandler` vor der ProcessBox, weil Dialoge folgen;
Meldeliste aktualisieren, Teilnehmer, Abschluss, Vorrunden-Rangliste und Gesamtrangliste zeigen „nicht
verfügbar“. Spielführer-Dateien, Spieler-DB-Pflege und Mein Verein nur im Menü. Start-Dialog und „Neu in neuer Datei“
führen Training am Ende der Liste und öffnen den Dialog für einen neuen Trainingstag.

**Turniermodus und Blattschutz** wie bei den Turnieren: `TrainingBlattschutzKonfiguration` in der
`BlattschutzRegistry`, geschützt nur bei eingeschaltetem Turniermodus; die Option „Turniermodus automatisch
aktivieren“ gilt auch hier. Editierbar bleiben im Blatt „Teilnehmer“ Mannschaft, Anwesend und Formation, in „Training
Auslosung“ die Spielerzellen von Spiel 1 ohne die Zellen neben „spielfrei“ und im Bahnmodus L die Bahnspalte
(`TrainingAuslosen.editierbareBereiche` erkennt die Blöcke am Layout). `AbstractTrainingSheetRunner.doRun()` entsperrt
beide Blätter im Scope vorab (Datengültigkeit und Zellschutz lösen kein Lazy-Entsperren aus);
`TrainingGaesteUebernehmen` öffnet den Scope selbst (`BlattschutzManager.scopeFuer`). Ohne Turniermodus sind die
Blätter ungeschützt; die Zellen tragen trotzdem Editierfarbe und `IsLocked` wie im Turniermodus.

## Datenquelle: Spieler-DB

Die Spieler-DB ist alleiniger Master für Mannschaften und Spielerzuordnung; das Dokument enthält nur den
Trainingstag. Tabellen `VEREINSMANNSCHAFT` (je Verein, Name eindeutig ohne Groß/Klein) und `SPIELER_MANNSCHAFT`
(Spieler-Nr als Primärschlüssel → höchstens eine Mannschaft). Trigger `TRG_SM_EIGENER_VEREIN` lehnt eine
Mannschaft aus einem fremden Verein ab, `TRG_SM_VEREINSWECHSEL` löst die Zuordnung bei einem Vereinswechsel –
gilt für jeden Schreibpfad (Dialog, Import). Pflege: `VereinsmannschaftVerwaltenDialog`, Auswahl im
`SpielerErfassenDialog`, Filter im `SpielerSucheDialog`. JSON-Export/-Import und Backup enthalten die
Mannschaften (gehören zu `ExportEntity.VEREINE`, ältere JSON ohne Sektion bleiben lesbar); CSV/Calc nicht.

**Lieblingsbahnen:** Tabelle `VEREINSMANNSCHAFT_BAHNEN` (Mannschaft → Text in Sperrlisten-Syntax, Cascade),
`VereinsmannschaftRepository.findLieblingsbahnen/speichereLieblingsbahnen/findLieblingsbahnenDesVereins`, gepflegt
über den Knopf „Lieblingsbahnen“ im `VereinsmannschaftVerwaltenDialog` (Prüfung `BahnSperrliste.istGueltig`, leer
löscht). JSON: `vereinsmannschaften[].lieblingsbahnen`, transportiert über `VereinsdatenBestand.mannschaftsBahnen`;
der Import übernimmt sie wie Vereinsdaten (überschreibt nur bei „Aktualisieren“ oder wenn leer), unlesbare oder zu
unbekannten Mannschaften mit Warnung übersprungen.

## Blatt „Teilnehmer“ (`TrainingTeilnehmerBlatt`)

Aufgebaut wie eine Meldeliste: Kopf je Spalte über Zeile 1–2 verbunden, Daten ab Zeile 3. Der Titel (Verein ·
Datum) steht in der Kopfzeile der eigenen Seitenvorlage „PTM Training Teilnehmer“. Mannschaft | Vorname | Nachname | Anwesend | Formation |
Spieler-Nr (ausgeblendet, `TrainingTeilnehmerZeile.spielerNr`, 0 = nicht aus der DB). Sortiert nach Mannschaft,
Nachname, Vorname; Gäste („Gast“) am Ende. Doppelte Vor-/Nachnamen-Kombination rot (gleiche Regel wie die Meldeliste,
`MeldeListeHelper.doppelteSpielerNamenFormel`), aber kein Abbruch – Identität ist die
Spieler-Nr. Spalte G „Hinweis“ (Formel, gesperrt, ohne Kopf, Rahmen und Zeilenfarbe) nennt den Grund einer roten Formation: haben in einer Mannschaft
mehr als 3 Anwesende dieselbe Formation, wird die Formationszelle rot (`COUNTIFS` über Mannschaft, Formation,
Anwesend; `TrainingTeilnehmerBlatt.formationZuGrossBedingung`) und G zeigt „Formation n: x Anwesende, höchstens 3“.
Die Gültigkeitsprüfung kann das nicht verhindern (eine Regel je Zelle, belegt durch die Auswahlliste); das
Auslosen bricht weiterhin ab.

**Eingaben:** Nur Mannschaft (Auswahl, siehe „Spieler umsetzen“), Anwesend (Auswahl „x“) und Formation (Auswahl
1 … Teilnehmer ÷ 2, mindestens 1 – umgesetzte Spieler können jede Mannschaft vergrößern;
`TrainingTeilnehmerBlatt.formationsNummern`) sind entsperrt und in der Editierfarbe – nur in den belegten Zeilen;
geschützt wird im Turniermodus (siehe oben). Die Spielführer-Datei nutzt dieselben Auswahllisten (Nummern bis
Spielerzahl der Mannschaft ÷ 2).

## Ablauf

1. **Start (neuer Trainingstag)** (`TrainingBefehle.trainingstagVorbereiten` → `TrainingTagVorbereiten`): nur in
   KEIN/TRAINING-Dokumenten. Bei vorhandenen Teilnehmern Rückfrage „neuer Trainingstag“. Dialog
   `VereinsmannschaftAuswahlDialog` (Verein + Häkchenliste, vorbelegt aus den Dokument-Properties
   `PTM Training Verein` / `PTM Training Mannschaften`, beim ersten Mal alle; ohne gemerkten Verein vorbelegt mit
   „Mein Verein“ aus den globalen Einstellungen, `MeinVereinVorbelegung` – fehlt er in der DB, wird er still
   angelegt). Spieler je Mannschaft über
   `SpielerRepository.findByMannschaft`, die Namen aller Vereinsmannschaften über
   `VereinsmannschaftRepository.findByVerein` (Main-Thread), dann der Runner: setzt `TRAINING`, merkt die Auswahl
   und die Namen (`PTM Training Vereinsmannschaften`, zeilenweise; `TrainingMannschaften`),
   löscht die Auslosung und baut das Blatt neu auf (Anwesend/Formation leer, ohne Gäste).
2. **Spielführer-Dateien erstellen**: Ordnerdialog, je Mannschaft des Blatts „Teilnehmer“ eine ODS
   („Training – &lt;Mannschaft&gt;.ods“, `TrainingSpielfuehrerDatei`). Einfaches Calc-Dokument ohne Makros/PTM:
   Kopfzelle „Mannschaft:“ plus Property `PTM Training Mannschaft`, Hinweiszeile, Vorname | Nachname | Anwesend | Formation
   (wie im Blatt „Teilnehmer“; abgeglichen wird über „Vorname Nachname“).
   Ohne Blattschutz (eigenes Dokument, kein Turniermodus); ein geänderter Name gilt beim Einlesen als unbekannt.
   Gäste bekommen keine Datei.
   Vorhandene Dateien: eine Sammelrückfrage, „Nein“ schreibt nichts.
3. **Spielführer-Dateien einlesen**: Mehrfachauswahl (ODS, XLSX), versteckt geladen. Mannschaft über den Namen
   (Property, sonst Kopfzelle). Die Datei bestimmt Anwesend und Formation der Spieler, die im Blatt in ihrer
   Mannschaft stehen (`TrainingAbgleich`). Die Datei enthält alle Spieler, die beim Erstellen in der Mannschaft
   standen (Namen gesperrt): Wer im Blatt in der Mannschaft steht, aber in der Datei fehlt, ist danach dazugekommen
   (umgesetzt, Gast übernommen) und **bleibt unverändert**. Das Blatt hat Vorrang: Namen, die im Blatt inzwischen
   in einer anderen Mannschaft stehen, werden nicht übernommen und in der Bilanz als „Name (Mannschaft)“ genannt;
   **unbekannte Namen** ebenso nicht, die Bilanz nennt sie. Unbekannte Mannschaft oder doppelter Name in der
   Datei: Datei übersprungen.
4. **Gäste** über die Toolbar `ptm:spielerdb_in_meldeliste`: Der `ProtocolHandler` leitet TRAINING-Dokumente zu
   `TrainingBefehle.gaesteAusSpielerDb`. `SpielerSucheDialog` mit `TrainingTeilnehmerZiel`: wie bei einer
   Meldeliste trägt jeder Doppelklick sofort ein – `TrainingGaesteUebernehmen` schreibt ohne SheetRunner auf dem
   LO-Main-Thread des Dialogs (im Turniermodus eigener Blattschutz-Scope, `TrainingDokumentBlatt` als `ISheet`),
   keine Bilanz,
   der Dialog zeigt „… übernommen“ (`TrainingGastPlan`): gleiche Spieler-Nr → nur anwesend
   (umgesetzt bleibt umgesetzt); DB-Mannschaft im Blatt → ans Ende dieser Mannschaft; DB-Mannschaft gehört zum
   Verein, steht aber nicht im Blatt → mit ihr ans Ende (das Schreiben ordnet ein); sonst Gast am Ende; immer
   anwesend. Kein Rückschreiben
   in die DB, kein freies Eintragen.
5. **Auslosen**: Blatt „Training Auslosung“ im Layout einer Supermêlée-Spielrunde, ohne Ergebnisspalten (siehe
   unten). Ein anwesender Spieler ohne Spieler-Nr bricht mit Zeilenangabe ab. Vorhandene Auslosung wird nach
   Rückfrage überschrieben.

## Vorgaben von „Mein Verein“

Optionsseite `MeinVereinSeite` (Extras → Optionen → PétTurnMngr → Mein Verein). Der Name liegt in den globalen
Einstellungen, der Rest in der Spieler-DB (`VEREIN_DETAIL`, `VEREIN_LOGO`; JSON-Export/-Import über
`VereinsdatenBestand`). Bahnen: `BasePropertiesSpalte.getAnzahlBahnen/getGesperrteBahnen` übernehmen sie, solange
das Dokument noch keine Property „Anzahl Bahnen“ hat (`MeinVereinVorgaben.bahnen`). Logo: `TrainingLogo` setzt es
über `PageStyleHelper.setKopfzeilenLogo` links in die Kopfzeile der Seitenvorlagen „PTM Training Teilnehmer“ und
„PetTurnMngr“ (Auslosung); ohne Logo wird es entfernt. UITests setzen „Mein Verein“ über
`GlobalProperties.setMeinVereinFuerTest` leer und nutzen für die Spieler-DB `SpielerDbConnection.setzeInstanzFuerTest`.

## Spieler umsetzen

Spalte „Mannschaft“ ist eine Auswahlliste (Datengültigkeit, Abweisen bei anderen Werten, leer erlaubt =
Gast): alle Vereinsmannschaften aus `PTM Training Vereinsmannschaften`, dann Mannschaften, die nur im Blatt
stehen (Ersatz für Trainingstage ohne gemerkte Liste), dann „Gast“ (`TrainingMannschaften.auswahl`). Umsetzen
gilt nur für den Trainingstag, kein Rückschreiben in die DB; „Start (neuer Trainingstag)“ setzt zurück. Die
Formation bleibt beim Umsetzen stehen (kein Listener), die Rotmarkierung zeigt zu große Formationen. Kein
Umsortieren während der Eingabe: Jedes `schreibeDaten` ordnet nach Mannschaft in der Reihenfolge der Auswahl,
Gäste am Ende, innerhalb der Mannschaft stabil (`TrainingMannschaften.sortiere`). Spielführer-Dateien entstehen
je Mannschaft im Blatt, eine durch Umsetzen gebildete Mannschaft bekommt also ihre Datei.

Namensvergleich ohne Randleerzeichen und ohne Groß-/Kleinschreibung. Leere Mannschaft oder „Gast“ =
Gastbouler. Jeder nicht leere Eintrag in „Anwesend“ zählt.

## Konfiguration (`training/konfiguration/`)

`TrainingKonfigurationSheet`/`TrainingPropertiesSpalte` wie bei den Turnieren: Werte in den Dokument-Properties,
gepflegt über die Konfigurationsdialoge (Turnier, Farben, Kopf-/Fußzeilen, Spielrunden-Footer, Bahnen). Jeder
Training-Befehl aktualisiert vor dem Lauf Turniersystem und Seitenvorlagen (`AbstractTrainingSheetRunner`).
PTM-Online- und Export-Dialog gibt es im Training nicht (`TurnierSystem.istTurnier()`).

- Basis-Properties (`ADDBaseProp` ohne Rangliste): Fußzeilen, Spielrunden-Footer, Editierfarbe, Meldelisten-Farben,
  Tab-Farben. Das Blatt „Teilnehmer“ nutzt Meldelisten-Farben und -Tabfarbe, die Auslosung die Spielrunden-Tabfarbe.
- Kopfzeilen links/Mitte/rechts, Spielrunde-Farben (gleiche Schlüssel wie Supermêlée).
- **Bahnspalte** `Spielrunde Spielbahn`, Default **N** (durchnummerieren), plus Bahnvorrat/Sperrliste.
- **Anwurf auslosen** (Default aus).
- **Training Anzahl Spiele** (`TrainingPropertiesSpalte.getAnzahlSpiele`, Auswahl 1–3, Default **2**, Dialog Turnier):
  Spiele des Tages mit denselben Formationen.

Die Spielführer-Datei ist ein eigenes Dokument ohne Training-Konfiguration und bleibt bei den Standardfarben
(`TrainingFormat`).

## Blatt „Training Auslosung“ (`TrainingAuslosen`)

Ohne Gitter, Layout wie die Supermêlée-Spielrunde: Spalte Bahn (Modus aus der Konfiguration, spielfrei belegt keine
Bahn) | Anwurf `●` (A/B, spielfrei leer; ohne „Anwurf auslosen“ leer und ausgeblendet) | Mannschaft A: 3 Spieler |
Mannschaft B: 3 Spieler. Titel „Training – Datum“ über den Spielerspalten, Zebra in den Spielrunde-Farben,
Zeilenhöhe und Rahmen wie die Spielrunde. Keine Vereinsmannschaft und keine Markierung fester Formationen.
Spielfrei steht bei Spieler B1. Die Spalten des dritten Spielers bleiben immer sichtbar (freie Zelle für Zuspätkommer). Eine Leerzeile
unter der Tabelle steht die Bilanz; der Druckbereich reicht bis zur Bilanz, darunter der Spielrunden-Footer.

**Mehrere Spiele:** Jedes Spiel des Tages ist ein eigener Block (Titel „Training – Datum · Spiel n“, bei nur einem
Spiel ohne Nummer, Kopf, Spielzeilen), getrennt durch eine Leerzeile. Ab Spiel 2 trägt die Titelzeile
`IsStartOfNewPage` → jedes Spiel beginnt auf einer neuen Druckseite. Bahn und Anwurf je Spiel neu. Die gemeinsame
Bilanz steht unter dem letzten Block, Auffälligkeiten je Spiel mit Präfix „Spiel n:“. „Neu auslosen“ lost immer
den ganzen Tag neu aus (Formationen und alle Spiele).

**Spieler verschieben:** Im Turniermodus geschützt wie „Teilnehmer“. Editierbar (Editierfarbe, entsperrt) sind
nur die Spielerzellen von Spiel 1, ohne die Zellen neben „spielfrei“; im Bahnmodus L zusätzlich die Bahnspalte.
Spiel 1 ist die Quelle der Formationen: Spiel 2/3 schreiben je Spielerzelle `=$C$5&""` auf dieselbe Formation in
Spiel 1 (`schreibeVerweiseAufSpiel1`), ein Tausch gilt so in allen Spielen. Gültigkeit:
`DatengueltigkeitHelper.setzeTextVorschlagsliste` mit allen Namen des Blatts „Teilnehmer“, fremde Namen nur mit
Warnung (später dazugekommene Gäste). Fehlerregel `doppeltEingeteiltBedingung`: Name mehrfach in den Spielerzellen
von Spiel 1 → rot. Unter der Bilanz Array-Formel `nichtEingeteiltFormel`: anwesende Teilnehmer, die in Spiel 1
fehlen („Nicht eingeteilt: …“), sonst leer. Zuspätkommer: im Blatt „Teilnehmer“ anwesend setzen, dann in eine freie
dritte Zelle von Spiel 1 eintragen.

**Webserver:** `SheetResolverFactory` kennt den Schlüssel `TRAINING_AUSLOSUNG` (nur im Training angeboten) und
löst zusätzlich die generische Rolle `AKTUELLE_SPIELRUNDE` im Training auf das Auslosungsblatt auf (eine
Turnier-Konfiguration des Monitors funktioniert ohne Umstellen). Gerendert wird der Druckbereich, also alle Spiele
samt Bilanz; das Blatt „Teilnehmer“ hat bewusst keinen Resolver.

**Lieblingsbahnen** (`TrainingLieblingsbahnen`, `TrainingBahnVergabe`): nur im Bahnmodus N/R. Beim Auslosen frisch
aus der Spieler-DB für den gemerkten Verein (`PTM Training Verein`); DB nicht erreichbar oder Eintrag unlesbar →
ohne. Je Begegnung erst eine freie Bahn aus dem Bereich der vorrangigen Mannschaft (Spiel 1 und 3: A, Spiel 2: B),
dann aus dem der anderen; die übrigen Begegnungen bekommen die restlichen freien Bahnen aufsteigend (N) bzw.
zufällig (R), reicht der Vorrat nicht, Bahnen darüber. Gesperrte Bahnen und Bahnen außerhalb des Vorrats nie; ohne
Vorrat ab 1. Gäste haben keinen Bereich. Die Bahnspalte wird nach `datenErsteSpalte` überschrieben.

## Auslosungsregeln (`TrainingsAuslosung`)

1. **Feste Formationen**: gleicher Eintrag in „Formation“ **innerhalb einer Mannschaft** (jeder Spielführer
   nummeriert ab 1). Nur Anwesende zählen. 2–3 Spieler, bleiben unverändert.
   Mehr als 3 → Abbruch mit Meldung (Mannschaft + Formation). Nur 1 Anwesender → automatisch eingeteilt,
   Hinweis in der Bilanz.
2. **Gäste** füllen zuerst Mannschaften mit ungerader Zahl freier Spieler auf; übrige Gäste bilden eigene
   Formationen.
3. **Automatische Formationen** pro Mannschaft: Doubletten, bei ungerader Zahl eine Triplette.
   Einzelne (Mannschaft mit nur einem Freien) bilden untereinander Doubletten. Ein übriger Einzelner, jeweils
   bevorzugt in seiner Mannschaft: stockt eine automatische Doublette zur Triplette auf; sonst gibt eine
   automatische Triplette einen Spieler an ihn ab (Doublette); sonst stockt er eine **feste** Doublette auf; ist
   die einzige Formation eine feste Triplette, werden sie und er zu zwei Doubletten (sonst spielte niemand). Die
   beiden letzten Fälle nennt die Bilanz („Zu einer festen Formation dazugenommen“,
   `TrainingAuslosungErgebnis.zuFesterFormation`). Abgesichert durch einen Zufallstest über 3000 Besetzungen mit
   festen Formationen (`TrainingsAuslosungTest`).
4. **Ungerade Formationszahl**: eine automatische Doublette wird aufgelöst, ihre Spieler stocken zwei andere
   Doubletten auf (die beiden Tripletten spielen dann gegeneinander). Hilfsweise werden zwei Tripletten zu
   drei Doubletten. Geht beides nicht, hat eine Formation **spielfrei** (Bilanz-Hinweis).
5. **Paarung**: zuerst gleiche Größe (Triplette gegen Triplette), dann Gegner aus einer anderen Mannschaft
   (größte gegen zweitgrößte Mannschaft). Doublette gegen Triplette nur bei ungerader Triplettenzahl;
   unvermeidbare Spiele innerhalb einer Mannschaft nennt die Bilanz.
6. **Weitere Spiele** (`TrainingRunde`, ab Spiel 2): dieselben Formationsobjekte, nur die Gegner wechseln.
   Spielfrei hat die Formation, die bisher am seltensten spielfrei war (Gleichstand zufällig). Gepaart wird über
   `WiederholungsarmePaarung` (exakt minimale Zahl Wiederholungen); die bevorzugte Paarung der ersten Runde liefert
   die Kandidatenreihenfolge. Aus 200 zufälligen Reihenfolgen gewinnt die beste nach Wiederholungen, dann Doublette
   gegen Triplette, dann innerhalb einer Mannschaft. Unvermeidbare Wiederholungen nennt die Bilanz.
7. Mindestens 4 Anwesende. **Genau 7 Anwesende gehen mathematisch nicht auf** (zwei Formationen fassen
   höchstens 6, vier brauchen mindestens 8): ein Spiel Doublette gegen Triplette, eine Doublette spielfrei.

Zufall über `RandomSource` (Seed im Test).

## Bewusst später

Online-Zugang der Spielführer (PTM-Online, Freigabe, API-Abruf),
VIP-Spiele, Gegner selbst wählen, Schalter „frei gemischt“.
