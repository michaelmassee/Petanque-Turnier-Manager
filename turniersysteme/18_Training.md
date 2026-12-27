# Training

Trainingsbetrieb im Verein, ausdrücklich **kein Turnier**: keine Ergebnisse, keine Rangliste.
Anlass: Issue #47 (mehrere Ligamannschaften, Gastbouler, Spielführer testen Formationen).

Untermenü **„Training“** im Hauptmenü „PétTurnMngr“ hinter den Turniersystemen, abgesetzt durch einen Trenner
(`Addons_D2_Separator.xcu`, `Addons_D3_Training.xcu`). Aufbau wie bei den Turnieren: „Start (neuer Trainingstag)“ ·
„Spielsystem-Beschreibung“ (`ptm:training_wiki`) · Trenner · Spielführer-Dateien erstellen/einlesen · Trenner ·
Nächste Runde auslosen (`ptm:training_naechste_runde`) · Aktuelle Runde neu auslosen
(`ptm:training_runde_neu_auslosen`). Turniersystem `TurnierSystem.TRAINING` mit Konfiguration und Turniermodus wie die Turniere. Code: `training/`,
Algorithmus `algorithmen/training/`. Anwender-Doku: Wiki-Seite
[Training](https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Training).

**Toolbar** (`TrainingToolbarStrategie`), jeder Button mit derselben Bedeutung wie in den Turnieren: Weiter → nächste
Runde auslosen, Neu auslosen → aktuelle (letzte) Runde neu auslosen; Spieler-DB übernehmen → Gäste; Checkin → Blatt „Teilnehmer“ (die Anwesenheitsliste) neu
schreiben und anzeigen (`TrainingTeilnehmerAktualisieren`); Spieltag-Leiste (`TurnierSystem.hatSpieltagLeiste()`)
„Nächster Spieltag“ → Start (neuer Trainingstag), im `ProtocolHandler` vor der ProcessBox, weil Dialoge folgen;
Meldeliste aktualisieren, Teilnehmer, Abschluss, Vorrunden-Rangliste und Gesamtrangliste zeigen „nicht
verfügbar“. Spielführer-Dateien, Spieler-DB-Pflege und Mein Verein nur im Menü. Start-Dialog und „Neu in neuer Datei“
führen Training am Ende der Liste und öffnen den Dialog für einen neuen Trainingstag.

**Turniermodus und Blattschutz** wie bei den Turnieren: `TrainingBlattschutzKonfiguration` in der
`BlattschutzRegistry`, geschützt nur bei eingeschaltetem Turniermodus; die Option „Turniermodus automatisch
aktivieren“ gilt auch hier. Editierbar bleiben im Blatt „Teilnehmer“ Mannschaft, Anwesend, Formation, Wunschgegner und Gegner-Formation; die
Rundenblätter sind vollständig gesperrt (`SheetSchutzInfo.vollGesperrt`). `AbstractTrainingSheetRunner.doRun()`
entsperrt alle Training-Blätter im Scope vorab (Datengültigkeit und Zellschutz lösen kein Lazy-Entsperren aus);
`TrainingGaesteUebernehmen` öffnet den Scope selbst (`BlattschutzManager.scopeFuer`). Ohne Turniermodus sind die
Blätter ungeschützt; die Zellen tragen trotzdem Editierfarbe und `IsLocked` wie im Turniermodus.

## Datenquelle: Spieler-DB

Die Spieler-DB ist alleiniger Master für Mannschaften und Spielerzuordnung; das Dokument enthält nur den
Trainingstag. Tabellen `VEREINSMANNSCHAFT` (je Verein, Name eindeutig ohne Groß/Klein) und `SPIELER_MANNSCHAFT`
(Spieler-Nr als Primärschlüssel → höchstens eine Mannschaft). Trigger `TRG_SM_EIGENER_VEREIN` lehnt eine
Mannschaft aus einem fremden Verein ab, `TRG_SM_VEREINSWECHSEL` löst die Zuordnung bei einem Vereinswechsel –
gilt für jeden Schreibpfad (Dialog, Import). Pflege: `VereinsmannschaftVerwaltenDialog`, Auswahl im
`SpielerErfassenDialog`, Filter im `SpielerSucheDialog`. JSON-Export/-Import und Backup enthalten die
Mannschaften (gehören zu `ExportEntity.VEREINE`, ältere JSON ohne Sektion bleiben lesbar); CSV nicht. Calc: Blatt `Mannschaften` (mit
Lieblingsbahnen) und Spalten `mannschaftNr`/`mannschaftName` im Blatt `Spieler` (`SpielerDbCalcFormat`, UNO-freie Auswertung in
`CalcRohdatenLeser`: Nummer vor Name, fehlende Blätter lassen das Ziel unverändert). Vereinsdaten sind mit
`ExportEntity.VEREINSDATEN` wählbar; Calc ohne Logo, daher `VereinsdatenBestand.vollstaendig` je `VereinsdatenBereich`.

**Lieblingsbahnen:** Tabelle `VEREINSMANNSCHAFT_BAHNEN` (Mannschaft → Text in Sperrlisten-Syntax, Cascade),
`VereinsmannschaftRepository.findLieblingsbahnen/speichereLieblingsbahnen/findLieblingsbahnenDesVereins`, gepflegt
über den Knopf „Lieblingsbahnen“ im `VereinsmannschaftVerwaltenDialog` (Prüfung `BahnSperrliste.istGueltig`, leer
löscht). JSON: `vereinsmannschaften[].lieblingsbahnen`, transportiert über `VereinsdatenBestand.mannschaftsBahnen`;
der Import übernimmt sie wie Vereinsdaten (überschreibt nur bei „Aktualisieren“ oder wenn leer), unlesbare oder zu
unbekannten Mannschaften mit Warnung übersprungen.

## Blatt „Teilnehmer“ (`TrainingTeilnehmerBlatt`)

Aufgebaut wie eine Meldeliste: Kopf je Spalte über Zeile 1–2 verbunden, Daten ab Zeile 3. Der Titel (Verein ·
Datum) steht in der Kopfzeile der eigenen Seitenvorlage „PTM Training Teilnehmer“. Mannschaft | Vorname | Nachname | Anwesend | Formation |
Wunschgegner | Gegner-Formation | Spieler-Nr (ausgeblendet, `TrainingTeilnehmerZeile.spielerNr`, 0 = nicht aus der DB). Sortiert nach Mannschaft,
Nachname, Vorname; Gäste („Gast“) am Ende. Doppelte Vor-/Nachnamen-Kombination rot (gleiche Regel wie die Meldeliste,
`MeldeListeHelper.doppelteSpielerNamenFormel`), aber kein Abbruch – Identität ist die
Spieler-Nr. Spalte I „Hinweis“ (Formel, gesperrt, ohne Kopf, Rahmen und Zeilenfarbe) nennt
Fehler und Informationen zur Zeile, siehe [Hinweise](#hinweise-im-blatt-teilnehmer). Die Gültigkeitsprüfung kann Fehler
nicht verhindern (eine Regel je Zelle, belegt durch die Auswahlliste).

**Eingaben:** Nur Mannschaft (Auswahl, siehe „Spieler umsetzen“), Anwesend (Auswahl „x“) und Formation (Auswahl
1 … Teilnehmer ÷ 2, mindestens 1 – umgesetzte Spieler können jede Mannschaft vergrößern;
`TrainingTeilnehmerBlatt.formationsNummern`) sind entsperrt und in der Editierfarbe – nur in den belegten Zeilen;
geschützt wird im Turniermodus (siehe oben). Die Spielführer-Datei nutzt dieselben Auswahllisten (Nummern bis
Spielerzahl der Mannschaft ÷ 2).

## Hinweise im Blatt „Teilnehmer“

Spalte I nennt je Zeile höchstens einen Hinweis, nur für Anwesende (`TrainingHinweise`). Text und Farbe liefern die
Calc-Funktionen `PTM.TRAINING.HINWEIS` und `PTM.TRAINING.HINWEISART` (`TrainingHinweisFormel`; 0 keiner, 1 Info, 2 Fehler
im Wunschgegner, 3 beim Spieler, 4 in der Formation). Reihenfolge:

1. **Zu große Formation** (mehr als 3 Anwesende): Formation rot, Auslosen bricht ab. Wie in der Auslosung zählen „Gast“
   und leere Mannschaft zusammen.
2. **Spieler ohne Spieler-Nr** oder **dieselbe Spieler-Nr mehrfach anwesend:** Name rot, Auslosen bricht ab.
3. **Ungültiger Wunschgegner:** beide Wunschzellen rot (Regeln siehe „Wunschgegner“).
4. **Info, Wunschgegner schon gespielt:** gleiche Bedingung wie in der Auslosung. Die ausgeblendete Spalte J nennt je
   Spieler die erfüllten Wünsche aus den Rundenblättern (`TrainingRunden.leseErfuellteWuensche`); geschrieben wird sie
   mit dem Blatt und nach jedem Auslosen. Der Eintrag belegt den Gegner weiter, bis er gelöscht wird.
5. **Info, der Wunschgegner fehlt noch:** niemand aus der Mannschaft bzw. weniger als zwei der Gegner-Formation
   anwesend. Der Wunsch gilt und bleibt offen.
6. **Info, feste Formation mit nur einem Anwesenden:** wird automatisch eingeteilt.

**Weniger als 4 Anwesende** (Info) steht bei der ersten anwesenden Zeile ohne Fehler, nicht solange niemand da ist.

Fehler stehen in roter fetter Schrift (`HinweisFehlerStyle`), Infos schwarz und ohne gefärbte Zellen.

## Wunschgegner

Zusätzlich zur normalen Auslosung kann sich eine **feste Formation** einen Gegner wünschen (Issue #47). Eingabe im
Blatt „Teilnehmer“ und in der Spielführer-Datei: „Wunschgegner“ (Auswahl wie „Mannschaft“, also auch „Gast“ und die
eigene Mannschaft) und „Gegner-Formation“ (Nummer; leer = irgendeine Formation dieser Mannschaft). Ein Eintrag je
Formation genügt; es zählen nur Einträge von Anwesenden.

- **Prüfung** (`TrainingWuensche`, dieselbe Klasse für Auslosung und Blatt; dort über die Calc-Funktion
  `PTM.TRAINING.HINWEIS`, `TrainingHinweisFormel`): ohne Formation, Nummer ohne Mannschaft, eigene Formation,
  nirgends eingetragene Gegner-Formation, verschiedene Wünsche in einer Formation, **vergebener Gegner**, **keine freie
  Formation**, gewünschte Mannschaft nicht im Blatt (außer „Gast“), wünschende Formation mit nur einem Anwesenden,
  eigene Mannschaft ohne andere Formation. Folge: rot, Grund in „Hinweis“, Name in der Bilanz, **kein Abbruch**. Bei verschiedenen
  Wünschen gilt der oberste, nur die widersprechenden Zeilen werden rot. Ein abwesender Gegner ist kein Fehler, der Wunsch bleibt offen.
- **Vergeben:** Eine bestimmte Gegner-Formation kann nur eine Formation wünschen; es gilt die oberste im Blatt – Formationen, die sich
  gegenseitig wünschen, gehen vor, mit möglichst vielen Paaren (`MaximalePaarung`) –, solange ihr Eintrag steht – auch nach dem Spiel. Nicht vergeben ist sie, wenn der
  Gegner selbst einen anderen Wunsch hat (sonst könnte man dessen Wunsch blockieren).
- **Keine freie Formation** (`TrainingFreieFormationen`): Eine Mannschaft kann nur so oft gewünscht werden, wie sie mit
  ihren Anwesenden Formationen stellt – feste ab zwei Anwesenden plus höchstmögliche Zahl automatischer (aufgerundet,
  ein Einzelner kann mit einem Gast spielen), bei Wünschen an die eigene Mannschaft ohne die eigene Formation. Ist noch
  niemand aus der Mannschaft da, bleibt der Wunsch offen.
- **Spielführer-Datei:** nur Auswahllisten, keine Prüfung der Wünsche; korrigiert wird nach dem Einlesen im Blatt.
- **Vorrang** (`TrainingWunschliste`, `TrainingPaarungOptimierer`): offene Wünsche gehen vor alle Kriterien der
  Paarung – erst möglichst viele gegenseitige, dann möglichst viele insgesamt, bei Gleichstand der Zufall. Keine
  Zustimmung des Gegners nötig. Ohne offene Wünsche ist die Auslosung unverändert.
- **Spielfrei:** Die wünschende Formation und besonders ihr einziger möglicher Gegner haben nur spielfrei, wenn keine
  andere Formation übrig ist.
- **Einmal pro Trainingstag:** Kommt die Paarung bei offenem Wunsch zustande, vermerkt das Rundenblatt ausgeblendet den
  Schlüssel des Ziels (Spalten O/P für Seite A/B). Spätere Runden lesen ihn über `TrainingVerlauf`; dieselbe Formation
  = mindestens zwei gemeinsame Spieler, ein geändertes Ziel ist ein neuer Wunsch. Begegnungen vor dem Eintragen zählen
  nicht. „Aktuelle Runde neu auslosen“ liest nur die früheren Runden, die Wünsche der Runde sind also wieder offen.
- **Anzeige:** nur eine zweite Bilanzzeile unter der Runde (`TrainingRundeAuslosen.wunschBilanz`), keine Markierung in
  der Spielzeile.
- **Altdokumente:** Migrationsschritt `TrainingWunschgegnerSpaltenEinfuegen` (ab 5.50.20) fügt die Spalten ein.
  Spielführer-Dateien ohne die Spalten bleiben lesbar und lassen die Wünsche im Blatt unverändert.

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
   löscht alle Rundenblätter und baut das Blatt neu auf (Anwesend/Formation leer, ohne Gäste).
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
5. **Runden auslosen**: Jede Runde ein eigenes Blatt „Training n. Runde“ im Layout einer Supermêlée-Spielrunde,
   ohne Ergebnisspalten (siehe unten), beliebig viele Runden. Ein anwesender Spieler ohne Spieler-Nr bricht mit
   Zeilenangabe ab.

## Vorgaben von „Mein Verein“

Optionsseite `MeinVereinSeite` (Extras → Optionen → PétTurnMngr → Mein Verein). Der Name liegt in den globalen
Einstellungen, der Rest in der Spieler-DB (`VEREIN_DETAIL`, `VEREIN_LOGO`; JSON-Export/-Import über
`VereinsdatenBestand`). Bahnen: `BasePropertiesSpalte.getAnzahlBahnen/getGesperrteBahnen` übernehmen sie, solange
das Dokument noch keine Property „Anzahl Bahnen“ hat (`MeinVereinVorgaben.bahnen`). Logo: `TrainingLogo` setzt es
über `PageStyleHelper.setKopfzeilenLogo` links in die Kopfzeile der Seitenvorlagen „PTM Training Teilnehmer“ und
„PetTurnMngr“ (Rundenblätter); ohne Logo wird es entfernt. UITests setzen „Mein Verein“ über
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
  Tab-Farben. Das Blatt „Teilnehmer“ nutzt Meldelisten-Farben und -Tabfarbe, die Rundenblätter die Spielrunden-Tabfarbe.
- Kopfzeilen links/Mitte/rechts, Spielrunde-Farben (gleiche Schlüssel wie Supermêlée).
- **Bahnspalte** `Spielrunde Spielbahn`, Default **N** (durchnummerieren), plus Bahnvorrat/Sperrliste.
- **Anwurf auslosen** (Default aus).

Die Spielführer-Datei ist ein eigenes Dokument ohne Training-Konfiguration und bleibt bei den Standardfarben
(`TrainingFormat`).

## Rundenblätter „Training n. Runde“ (`TrainingRundeAuslosen`, `TrainingRunden`)

Wie bei Supermêlée bekommt jede Runde ein eigenes Blatt, beliebig viele (Metadaten-Schlüssel
`__PTM_TRAINING_RUNDE_<n>__`, `SheetNamen.trainingRunde(n)`, Position hinter „Teilnehmer“ in Rundenfolge).
**„Nächste Runde auslosen“** (`Modus.NAECHSTE_RUNDE`) legt die Runde nach der höchsten an, **„Aktuelle Runde neu
auslosen“** (`Modus.LETZTE_RUNDE_NEU`) ersetzt nur die letzte nach der Rückfrage von `NewSheet` (ohne Runde wie
„Nächste Runde“). Einzelne Runden löschen gibt es nicht; „Start (neuer Trainingstag)“ löscht alle.

Ohne Gitter, Layout wie die Supermêlée-Spielrunde: Spalte Bahn (Modus aus der Konfiguration, spielfrei belegt keine
Bahn) | Anwurf `●` (A/B, spielfrei leer; ohne „Anwurf auslosen“ leer und ausgeblendet) | Mannschaft A: 3 Spieler |
Mannschaft B: 3 Spieler. Titel „Training – Datum · Runde n“ über den Spielerspalten, Zebra in den Spielrunde-Farben,
Zeilenhöhe und Rahmen wie die Spielrunde. Keine Vereinsmannschaft und keine Markierung fester Formationen.
Zeilenreihenfolge wie in der Supermêlée-Spielrunde (`TrainingsAuslosung.sortiertWieSupermelee`): erst Doublette gegen
Doublette, dann Doublette gegen Triplette (Doublette auf Seite A), dann Triplette gegen Triplette, innerhalb einer
Gruppe zufällig; die Bahnvergabe folgt den Zeilen. Spielfrei steht in der letzten Zeile bei Spieler B1. Ohne Triplette werden die Spalten des dritten Spielers ausgeblendet. Eine Leerzeile
unter der Tabelle steht die Bilanz der Runde; der Druckbereich reicht bis zur Bilanz, darunter der Spielrunden-Footer.

**Spieler-Nr ausgeblendet:** Rechts neben den Spielern (Spalten I–N) stehen je Spielerzelle die Spieler-Nr, erst
Mannschaft A, dann B; spielfrei = B leer. Nur sie identifiziert einen Spieler über die Runden (Namen können doppelt
sein). `TrainingRunden.leseVerlauf` liest daraus die Runden 1 … n-1 als `TrainingVerlauf` (Mitspieler-, Gegner- und
Spielfrei-Zählung); das Rundenblatt ist die einzige Quelle der Historie.

**Nicht editierbar:** Die Rundenblätter haben keine Eingabezellen, keine Auswahllisten und keine Fehlerregeln.
Korrigiert wird im Blatt „Teilnehmer“ (Anwesend, Formation, Mannschaft) und danach die aktuelle Runde neu ausgelost.
Zuspätkommer: im Blatt „Teilnehmer“ anwesend setzen, sie spielen ab der nächsten Runde.

**Webserver:** `SheetResolverFactory` kennt den Schlüssel `TRAINING_RUNDE` (nur im Training angeboten, „Aktuelle
Trainingsrunde“) und löst zusätzlich die generische Rolle `AKTUELLE_SPIELRUNDE` im Training auf die höchste Runde auf
(`MetadatenPrefixSheetResolver`; eine Turnier-Konfiguration des Monitors funktioniert ohne Umstellen). Gerendert wird
der Druckbereich, also die Spiele
samt Bilanz; das Blatt „Teilnehmer“ hat bewusst keinen Resolver.

**Lieblingsbahnen** (`TrainingLieblingsbahnen`, `TrainingBahnVergabe`): nur im Bahnmodus N/R. Beim Auslosen frisch
aus der Spieler-DB für den gemerkten Verein (`PTM Training Verein`); DB nicht erreichbar oder Eintrag unlesbar →
ohne. Je Begegnung erst eine freie Bahn aus dem Bereich der vorrangigen Mannschaft (ungerade Runden: A, gerade Runden: B),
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
   drei Doubletten. Geht beides nicht, hat eine Formation **spielfrei** (Bilanz-Hinweis): die, deren Spieler bisher am
   seltensten spielfrei waren (Maximum je Spieler), bei Gleichstand die kleinere, sonst zufällig.
5. **Paarung**: zuerst gleiche Größe (Triplette gegen Triplette), dann Gegner aus einer anderen Mannschaft
   (größte gegen zweitgrößte Mannschaft). Doublette gegen Triplette nur bei ungerader Triplettenzahl;
   unvermeidbare Spiele innerhalb einer Mannschaft nennt die Bilanz.
6. **Jede Runde neu aus den aktuell Anwesenden** (`TrainingsAuslosung.auslosen(rundeNr, anwesende, verlauf)`):
   Feste Formationen bleiben fest, automatische Formationen werden je Runde neu gebildet. Gibt es frühere Runden,
   gewinnt unter mehreren zufälligen Einteilungen (20, je Mannschaft 30 Aufteilungen der Freien) die beste nach
   dieser Rangfolge: (a) Formationsregeln 1–5 (immer erfüllt), danach offene Wunschgegner (siehe oben), (b) wenige **Mitspieler-Wiederholungen**
   (Spielerpaare, die schon zusammen spielten; gewollte feste Partner zählen nicht), (c) wenige
   **Gegner-Wiederholungen**, gezählt als wiederholte **Spielerpaare** – nicht als wiederholte Begegnungen: eine
   Begegnung mit vier bekannten Gegnerpaaren ist schlechter als zwei mit je einem –, (d) wenig Doublette gegen
   Triplette, (e) wenig Spiele innerhalb einer Mannschaft. Die Paarung je Einteilung (`TrainingPaarungOptimierer`)
   minimiert (c)–(e) als gewichtete Kosten je Begegnung: bis 14 Formationen exakt (DP über Teilmengen), darüber per
   Paartausch ausgehend von 20 Startpaarungen (bevorzugte Paarung + `WiederholungsarmePaarung`). Folge der Rangfolge: Um Gegner-Wiederholungen
   zu vermeiden, spielen ab Runde 2 auch Formationen derselben Mannschaft gegeneinander (Bilanz-Hinweis). Die Bilanz
   nennt unvermeidbare Mitspieler- und Gegner-Wiederholungen. Abwesende aus früheren Runden zählen in der Historie
   mit, werden aber nicht eingeteilt. Abgesichert durch einen Zufallstest über 100 Tage mit je 4 Runden und
   wechselnder Anwesenheit.
7. Mindestens 4 Anwesende. **Genau 7 Anwesende gehen mathematisch nicht auf** (zwei Formationen fassen
   höchstens 6, vier brauchen mindestens 8): ein Spiel Doublette gegen Triplette, eine Doublette spielfrei.

Zufall über `RandomSource` (Seed im Test).

## Bewusst später

Online-Zugang der Spielführer (PTM-Online, Freigabe, API-Abruf),
VIP-Spiele, Schalter „frei gemischt“.
