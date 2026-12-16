# Training (PTM-Training)

Trainingsbetrieb im Verein, ausdrücklich **kein Turnier**: keine Ergebnisse, keine Rangliste, kein Anwurf.
Anlass: Issue #47 (mehrere Ligamannschaften, Gastbouler, Spielführer testen Formationen).

Eigenes Top-Menü **„PTM-Training“** (`Addons_T1_Training.xcu`), Turniersystem `TurnierSystem.TRAINING`
ohne Konfigurationsblatt und ohne Blattschutz. Code: `training/`, Algorithmus `algorithmen/training/`.
Anwender-Doku: Wiki-Seite [Training](https://github.com/michaelmassee/Petanque-Turnier-Manager/wiki/Training),
im Menü verlinkt über „PTM-Training → Anleitung“ (`ptm:training_wiki`).
Die Option „Turniermodus automatisch aktivieren“ greift beim Training nicht (`TurnierSystem.istTurnier()`).

## Ablauf

1. **Stammspieler anlegen**: setzt im leeren Dokument `TRAINING` und legt das Blatt „Stammspieler“ an
   (Mannschaft | Name | Anwesend | Formation). Ein vorhandenes Blatt wird nur aktiviert. In Dokumenten
   anderer Turniersysteme Abbruch mit Meldung.
2. **Spielführer-Dateien erstellen**: Ordnerdialog, pro Mannschaft eine vorbefüllte ODS
   („Training – &lt;Mannschaft&gt;.ods“). Einfaches Calc-Dokument ohne Makros/PTM: Kopfzelle „Mannschaft:“
   plus Dokument-Property `PTM Training Mannschaft`, Hinweiszeile, Spalten Name | Anwesend | Formation,
   Anwesend/Formation leer. Gäste bekommen keine Datei. Vorhandene Dateien: eine Sammelrückfrage, „Nein“
   schreibt nichts.
3. **Spielführer-Dateien einlesen**: Mehrfachauswahl (ODS, XLSX), versteckt geladen. Mannschaft aus der
   Property, sonst aus der Kopfzelle (Dateiname egal). Die Datei bestimmt Anwesend und Formation ihrer
   Mannschaft; neue Namen werden angehängt; fehlende Namen gelten als nicht anwesend, werden nicht gelöscht.
   Erneutes Einlesen ändert nichts. Unbekannte/fehlende Mannschaft oder doppelter Name: Datei übersprungen,
   steht in der Bilanz.
4. **Auslosen**: Blatt „Training Auslosung“ (A4 quer), eine Paarungsliste „Spiel 1..n“. Vorhandene
   Auslosung wird nach Rückfrage überschrieben.

Namensvergleich überall ohne Randleerzeichen und ohne Groß-/Kleinschreibung. Doppelte Namen im
Stammspieler-Blatt brechen ab. Leere Mannschaft oder „Gast“ = Gastbouler. Jeder nicht leere Eintrag in
„Anwesend“ zählt.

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
zweite Runde, „Neuer Trainingstag“, Import aus der Spieler-DB, Blattschutz, Datengültigkeit.
