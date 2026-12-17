# Training (PTM-Training)

Trainingsbetrieb im Verein, ausdrücklich **kein Turnier**: keine Ergebnisse, keine Rangliste, kein Anwurf.
Anlass: Issue #47 (mehrere Ligamannschaften, Gastbouler, Spielführer testen Formationen).

Eigenes Top-Menü **„PTM-Training“** (`Addons_T1_Training.xcu`), Turniersystem `TurnierSystem.TRAINING`
ohne Konfigurationsblatt und ohne Blattschutz. Code: `training/`, Algorithmus `algorithmen/training/`.
Anwender-Doku: Wiki-Seite [Training](https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Training),
im Menü verlinkt über „PTM-Training → Anleitung“ (`ptm:training_wiki`).
Die Option „Turniermodus automatisch aktivieren“ greift beim Training nicht (`TurnierSystem.istTurnier()`).

## Blatt „Mannschaften“

Spalten Nr | Mannschaft (`TrainingMannschaftenBlatt`), ganz links vor „Stammspieler“. Zeile 2 ist fest „Gast“
(grau, ohne Nummer). Nr und UUID wie in der Meldeliste: Die Nr-Zelle trägt `PTM.ALG.TNRUUID(nr;"uuid")`,
vergeben über `TeamNummernPlan` (HOCHZAEHLEN). Regeln des Abgleichs (`TrainingMannschaftenPlan`, UNO-frei):
neue Zeile → UUID + nächste Nummer, nie umnummerieren oder sortieren, kopierte UUID wird neu vergeben,
eine doppelte Nr (andere UUID) bekommt die nächste Nummer und behält ihre UUID, Nr-Zelle ohne Namen wird
geleert, eine Mannschaft in der Gast-Zeile rückt mit Nr/UUID ans Ende, doppelter Name (auch „Gast“) ändert
nichts.

Der Abgleich läuft
- zu Beginn **jedes Training-Befehls** (`AbstractTrainingSheetRunner.abgleichen()`): ein doppelter Name bricht
  mit Meldung und Zeilenangabe ab;
- **beim Verlassen des Blatts** (`SheetSyncKatalog.training()`, `SheetSyncListener.beimVerlassen`,
  `TrainingMannschaftenSheetUpdate`): sobald ein anderes Blatt aktiv wird und sich Nr/Name geändert haben,
  eingabeschonend und ohne Rückgängig-Eintrag. Ein doppelter Name bricht hier still ab (nur Log), die rote
  Markierung zeigt ihn.

Beide ziehen umbenannte Mannschaften in den Spielerzeilen nach (`TrainingUmbenennung`): Die Dokument-Property
`PTM Training Mannschaftsnamen` hält je UUID den Namen vom letzten Lauf als JSON.

Im Blatt „Stammspieler“ ist „Mannschaft“ eine Auswahlliste aus `$'Mannschaften'.$B$2:$B$1000`, „Anwesend“
eine Auswahl „x“; andere Werte lehnt Calc ab, leer bleibt erlaubt. `clearRange` löscht Gültigkeit und bedingte
Formate mit, daher setzt `TrainingStammspielerBlatt.schreibeDaten` beides bei jedem Schreiben neu.

## Aussehen wie die Meldeliste

`TrainingFormat`: Kopf- und Zebrafarben sind die Standardfarben der Meldeliste (`BasePropertiesSpalte.DEFAULT_*`),
Training hat kein Konfigurationsblatt. Zebra direkt in den Zellen, Gast-Zeile grau.
- Doppelte Namen („Mannschaften“ und „Stammspieler“) per bedingter Formatierung rot (`COUNTIF`, ohne
  Groß-/Kleinschreibung), danach die Editierfarbe.
- Editierfarbe und entsperrt: Mannschaftsname; in „Stammspieler“ alle Spalten. Nr-Spalte und Gast-Zeile gesperrt
  und ohne Editierfarbe. Training hat keinen Blattschutz – die Sperre wirkt erst, wenn ihn jemand von Hand
  einschaltet.
- Spielführer-Datei (läuft ohne PTM): alle Farben direkt in den Zellen, Anwesend und Formation in der
  Editierfarbe, 10 vorbereitete Leerzeilen für neue Spieler.
- „Stammspieler anlegen“ setzt Formate und Zellschutz beider Blätter neu (ergänzt auch ältere Dokumente).

## Ablauf

1. **Stammspieler anlegen**: setzt im leeren Dokument `TRAINING` und legt die Blätter „Mannschaften“ und
   „Stammspieler“ (Mannschaft | Name | Anwesend | Formation) an. Vorhandene Blätter werden nie überschrieben,
   fehlende Teile (Gast-Zeile, Nummern, Auswahllisten) ergänzt. In Dokumenten anderer Turniersysteme Abbruch
   mit Meldung.
2. **Spielführer-Dateien erstellen**: Ordnerdialog, für jede Mannschaft des Blatts „Mannschaften“ (auch ohne
   Spieler) eine vorbefüllte ODS
   („Training – &lt;Mannschaft&gt;.ods“). Einfaches Calc-Dokument ohne Makros/PTM: Kopfzelle „Mannschaft:“
   plus Dokument-Properties `PTM Training Mannschaft` und `PTM Training Mannschaft-ID` (UUID), Hinweiszeile, Spalten Name | Anwesend | Formation,
   Anwesend/Formation leer. Gäste bekommen keine Datei. Vorhandene Dateien: eine Sammelrückfrage, „Nein“
   schreibt nichts.
3. **Spielführer-Dateien einlesen**: Mehrfachauswahl (ODS, XLSX), versteckt geladen. Mannschaft zuerst über
   die UUID (auch nach Umbenennung), sonst über den Namen aus Property bzw. Kopfzelle (Dateiname egal). Die Datei bestimmt Anwesend und Formation ihrer
   Mannschaft; neue Namen werden angehängt; fehlende Namen gelten als nicht anwesend, werden nicht gelöscht.
   Erneutes Einlesen ändert nichts. Unbekannte/fehlende Mannschaft oder doppelter Name: Datei übersprungen,
   steht in der Bilanz.
4. **Auslosen**: Blatt „Training Auslosung“ (A4 quer), eine Paarungsliste „Spiel 1..n“. Vorhandene
   Auslosung wird nach Rückfrage überschrieben.

Namensvergleich überall ohne Randleerzeichen und ohne Groß-/Kleinschreibung. Doppelte Namen im
Stammspieler-Blatt brechen ab. Leere Mannschaft oder „Gast“ = Gastbouler. Jeder nicht leere Eintrag in
„Anwesend“ zählt.

## Übernahme aus der Spieler-DB

Spieler-DB: Tabelle `VEREINSMANNSCHAFT` (je Verein, Name eindeutig ohne Groß/Klein) und `SPIELER_MANNSCHAFT`
(Spieler-Nr als Primärschlüssel → höchstens eine Mannschaft). Trigger `TRG_SM_EIGENER_VEREIN` lehnt eine
Mannschaft aus einem fremden Verein ab, `TRG_SM_VEREINSWECHSEL` löst die Zuordnung bei einem Vereinswechsel –
gilt für jeden Schreibpfad (Dialog, Import). Pflege: `VereinsmannschaftVerwaltenDialog`, Auswahl im
`SpielerErfassenDialog`, Filter im `SpielerSucheDialog`. JSON-Export/-Import und Backup enthalten die
Mannschaften (gehören zu `ExportEntity.VEREINE`, ältere JSON ohne Sektion bleiben lesbar); CSV/Calc nicht.

Einstieg: Toolbar-Button `ptm:spielerdb_in_meldeliste` im TRAINING-Dokument → `SpielerDbDispatcher`
öffnet den `SpielerSucheDialog` mit `TrainingStammspielerZiel` (`SpielerUebernahmeZiel` +
`MannschaftsUebernahmeZiel`). Der Dialog merkt nur vor; nach dem Schließen trägt
`TrainingSpielerDbUebernahme` (SheetRunner, legt fehlende Blätter an) alles in einem Rutsch ein. Regeln
(`TrainingDbUebernahmePlan`, UNO-frei):

- „Ganze Mannschaft übernehmen“ legt die Mannschaft im Blatt „Mannschaften“ an, falls sie fehlt.
- Einzeln übernommen: DB-Mannschaft steht im Blatt → dorthin, sonst Gast (auch Spieler fremder Vereine
  oder ohne Mannschaft).
- Vorhandener Name: nur Mannschaft nachziehen (Formation leeren, Anwesend bleibt), nie zum Gast
  herabstufen. Nicht übernommene Zeilen bleiben unverändert, idempotent. Kein Rückschreiben in die DB.

## Auslosungsregeln (`TrainingsAuslosung`)

1. **Feste Formationen**: gleicher Eintrag in „Formation“ **innerhalb einer Mannschaft** (jeder Spielführer
   nummeriert ab 1). Nur Anwesende zählen. 2–3 Spieler, bleiben unverändert und werden mit ★ markiert.
   Mehr als 3 → Abbruch mit Meldung (Mannschaft + Formation). Nur 1 Anwesender → automatisch eingeteilt,
   Hinweis in der Bilanz.
2. **Gäste** füllen zuerst Mannschaften mit ungerader Zahl freier Spieler auf; übrige Gäste bilden eigene
   Formationen.
3. **Automatische Formationen** pro Mannschaft: Doubletten, bei ungerader Zahl eine Triplette.
   Einzelne (Mannschaft mit nur einem Freien) bilden untereinander Doubletten; ein übriger Einzelner stockt
   eine Doublette zur Triplette auf, bevorzugt seiner Mannschaft.
4. **Ungerade Formationszahl**: eine automatische Doublette wird aufgelöst, ihre Spieler stocken zwei andere
   Doubletten auf (die beiden Tripletten spielen dann gegeneinander). Hilfsweise werden zwei Tripletten zu
   drei Doubletten. Geht beides nicht, hat eine Formation **spielfrei** (Bilanz-Hinweis).
5. **Paarung**: zuerst gleiche Größe (Triplette gegen Triplette), dann Gegner aus einer anderen Mannschaft
   (größte gegen zweitgrößte Mannschaft). Doublette gegen Triplette nur bei ungerader Triplettenzahl;
   unvermeidbare Spiele innerhalb einer Mannschaft nennt die Bilanz.
6. Mindestens 4 Anwesende. **Genau 7 Anwesende gehen mathematisch nicht auf** (zwei Formationen fassen
   höchstens 6, vier brauchen mindestens 8): ein Spiel Doublette gegen Triplette, eine Doublette spielfrei.

Zufall über `RandomSource` (Seed im Test).

## Bewusst später

Online-Zugang der Spielführer (PTM-Online, Freigabe, API-Abruf), Webserver-Anzeige, Bahnen/Lieblingsbahn,
Spieler nach der Auslosung verschieben, VIP-Spiele, Gegner selbst wählen, Schalter „frei gemischt“,
zweite Runde, „Neuer Trainingstag“, Blattschutz, Datengültigkeit.
