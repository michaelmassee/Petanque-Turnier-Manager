# Kapitel 08 – Formule X

Das **Formule‑X‑System** ist ein modernes, praxisorientiertes Rundensystem aus dem französischen Pétanque‑Turnierbetrieb. Es wurde entwickelt, um **große Teilnehmerfelder**, **zeitbegrenzte Spiele** und **viele garantierte Partien pro Team** effizient zu organisieren. Grundlage dieses Kapitels (Quellen nicht abschließend verifiziert):
- Beschreibungen auf petanque-turnier.de,
- die technische Erläuterung des TV Dreieichenhain,
- Erfahrungsberichte aus Vereinen und Verbänden.

Das Kapitel enthält:
- Funktionslogik
- vollständige Wertungsformel
- Paarungsalgorithmus
- Rundentaktik
- komplexe Praxisbeispiele (20, 32, 64 Teams)
- Vor- & Nachteile
- Turnierleiter-Hinweise
- Diagramme & Flussstrukturen

---
# 1. Grundidee von Formule‑X

Formule‑X ist ein **Rundensystem mit Wertungspunkten**, das zeitlich effizient ist und eine **vollständige Rangliste** erstellt – ganz ohne Buchholz, Feinbuchholz oder Gegnerabhängigkeit. Alle Teams spielen immer **gleich viele Runden**, niemand scheidet aus.

Wesentliche Merkmale laut Quelle:
- Formule‑X wird häufig mit **Zeitbegrenzung** gespielt.
- Die **erste Runde wird frei gelost**.
- Danach spielt gemäß Rangliste: **1 vs 2**, **3 vs 4**, **5 vs 6** usw.
- Der Sieger erhält eine **Wertung nach spezieller Formel** (dazu unten).
- Rematches werden durch **Tauschlogik** vermieden.
- Ideal für **viele Runden pro Tag** (4–8 oder mehr).

Formule‑X ist besonders in Frankreich verbreitet und gewinnt in Deutschland an Bedeutung.

---
# 2. Die Wertungsformel (Herzstück von Formule‑X)

Die Wertungsformel entscheidet die Rangliste. Laut beiden Hauptquellen gilt:

## 2.1 Formel für Sieger
> **Wertungsscore = Siegaufschlag + eigene Punkte + Differenzpunkte**  

Beispiel: Sieg 13:7 → 100 + 13 + (13–7) = **119 Punkte**.

## 2.2 Formel für Verlierer
> **Wertungsscore = eigene Punkte**  

Beispiel: 7 Punkte → **7 Punkte**.

## 2.3 Siegaufschlag („Bonus X“)
Staffelung nach Anzahl der bisher gespielten Runden:  
- **bis 4 Runden:** 100 Punkte  
- **5–8 Runden:** 200 Punkte  
- **9–12 Runden:** 300 Punkte  

Damit bleibt die Rangliste auch bei vielen Runden eindeutig.

## 2.4 Kriterien zur Ermittlung der Platzierung

Die Software (PTM) wendet folgende Reihenfolge an:

1. **Sieganzahl** (absteigend) – Hauptkriterium
2. **Formule-X-Wertungspunkte** (absteigend) – Feinwertung

Ab hier greifen die Tie-Breaker (nur bei Gleichstand in 1+2):

3. **Punktedifferenz** (Spielpunkte+ minus Spielpunkte-, absteigend)
4. **Eigene Spielpunkte** (absteigend)

Sind Teams in allen vier Kriterien gleich, **teilen sie sich den Platz** (z. B. 1, 1, 3). Einen Losentscheid gibt
es nicht. Innerhalb eines geteilten Platzes legt PTM nur die **Zeilenreihenfolge** fest:

- **Direktvergleich** – bei genau zwei gleichen Teams, sofern sie gegeneinander gespielt haben
- sonst **Teamnummer** aufsteigend (z. B. bei zyklischem Dreier-Gleichstand)

Implementierung: `algorithmen/formulex/FormuleXRanglisteRechner.java`.

---
# 3. Zeitlimit & flexible Ergebnisse

Ein großer Vorteil: Formule‑X **erlaubt gewertete Ergebnisse unter 13 Punkten** – entscheidend für Zeitbegrenzungen.

Beispiel laut Quelle:
- Spiel endet mit **10:4** nach Ablauf der Zeit → Wertungsscore: 100 + 10 + 6 = **116 Punkte**.

Diese Eigenschaft macht Formule‑X ideal für:
- Abendturniere
- Winterturniere
- Ranglistenturniere mit hartem Zeitplan

---
# 4. Paarungsalgorithmus (offizielle Logik)

Quellen übereinstimmend:
- **Runde 1:** freie Losung.
- **Runde ≥2:** Sortierung nach Wertungspunkten.
- Paarungen:
  - Rang 1 vs Rang 2
  - Rang 3 vs Rang 4
  - Rang 5 vs Rang 6 usw.
- **Keine Doppelspiele!**  
Wenn 1 schon gegen 2 gespielt hat:
  - 1 vs 3, 2 vs 4  

### 4.1 Rematch‑Vermeidung
Die Turniersoftware nutzt dasselbe Verfahren wie beim Schweizer System (`WiederholungsarmePaarung`):
- Von oben nach unten nimmt jedes Team den nächstplatzierten freien Gegner – aber nur, wenn danach für die ganze
  Runde noch die kleinstmögliche Zahl an Wiederholungen erreichbar ist (exakte Prüfung per maximalem Matching).
- Wiederholungen gibt es also nur, wenn keine Paarung ohne Wiederholung existiert, und dann so wenige wie möglich.
- Ein reiner Tausch mit dem nächsten Paar reicht nicht: Ist z. B. das letzte Paar schon gegeneinander angetreten,
  gibt es darunter kein Paar mehr zum Tauschen (bis Version 5.37.80 entstand dort eine vermeidbare Wiederholung).

### 4.2 Freilos (BYE)
- Nur bei ungerader Teamzahl.
- Freilos → zählt als Sieg mit den konfigurierten Punkten `Freispiel Punkte +` / `Freispiel Punkte -`
  (Standard 13:0):

  > **Freilos-Wertung = Siegaufschlag + Plus + (Plus − Minus)**

- Der Siegaufschlag wächst mit der Rundenzahl (2.3), die Freilos-Wertung wächst mit. Wie bei Siegen gilt
  rückwirkend der Aufschlag der bisher gespielten Runden. Bei Standard 13:0:

  | Gespielte Runden | Siegaufschlag | schwächster Sieg (13:12) | Freilos (13:0) |
  |---|---|---|---|
  | bis 4 | 100 | 114 | 126 |
  | 5–8 | 200 | 214 | 226 |
  | ab 9 | 300 | 314 | 326 |

- Ein fester Wert (früher 126) würde das Freilos-Team ab 5 Runden innerhalb seiner Siegesgruppe ans Ende
  stellen (Issue #39).
- Plus ≤ Minus ist erlaubt: Das Freilos zählt trotzdem als Sieg, die Differenz geht mit null oder negativ ein
  (7:13 → Aufschlag + 7 − 6).
- Die Werte werden beim Berechnen aus der aktuellen Konfiguration gelesen. Eine Änderung mitten im Turnier
  wirkt auf alle bisherigen Freilose; die vorbelegten Freilos-Zellen älterer Runden zeigen dann noch die alten
  Werte.

### 4.3 Ausstieg und Wiedereinstieg eines Teams (PTM)
In der Meldeliste steht Aktiv = 1 für „nimmt teil“ und Aktiv = 2 für „ausgestiegen“. Ein Team kann jederzeit
aussteigen und später wieder einsteigen.

- **Auslosung:** Gelost werden nur Teams mit Aktiv = 1.
- **Bereits gespielte Begegnungen bleiben gültig:** Siege, Wertung und Punkte aus Begegnungen gegen inzwischen
  ausgestiegene Teams zählen für den Gegner unverändert weiter. Auslosung und Rangliste rechnen dabei mit
  denselben Werten.
- **Verpasste Runden zählen nicht:** Runden, die ein Team während des Ausstiegs verpasst, gehen weder als
  Niederlage noch als Freilos in die Wertung ein. Es gibt keine Default-Wertung; die Buchung „Nicht gespielte
  Runde“ ist eine Supermêlée-Sonderregel.
- **Wiedereinstieg:** Die früheren Begegnungen des Teams zählen wieder vollständig, frühere Gegner werden nach
  Möglichkeit nicht erneut gelost.
- **Leere Aktiv-Zelle nach gespielten Partien:** Wurde die Zelle eines Teams geleert, statt 2 einzutragen, wird es
  wie ausgestiegen gewertet: Seine Ergebnisse zählen weiter, es bleibt in der Rangliste und wird nicht mehr gelost.
  Beim Auslosen der nächsten Runde trägt das Plugin für diese Teams automatisch 2 ein (Vermerk in der
  Fortschrittsanzeige), damit Meldeliste und PTM-Online den Ausstieg zeigen. Teams mit leerer Zelle ohne Partie
  erscheinen nicht in der Rangliste.
- Nur gelöschte Meldungen (Zeile aus der Meldeliste entfernt) fallen aus der Auswertung heraus.

---
# 5. ASCII-Flowchart der Rundenstruktur
```
Runde 1:   Freilose Auslosung
             ↓
    Ergebnisse erfassen
             ↓
   Wertungspunkte berechnen
             ↓
     Rangliste sortieren
             ↓
Runde ≥2: Paarung: 1vs2, 3vs4, 5vs6
             ↓
     Rematch vermeiden (Tausch)
             ↓
     Spiele + Wertung
             ↓
        Neue Rangliste
             ↓
        Finale oder Ende
```

---
# 6. Komplexe Praxisbeispiele

## 6.1 Beispiel: 20 Teams (Zeitlimit 40 Minuten)

### Runde 1 – freie Losung
Team A gewinnt 9:7 → Wertung 111  
Team B gewinnt 13:4 → Wertung 119

### Sortierte Rangliste
1. B – 119  
2. A – 111
3. C – 110
4. D – 104
...

### Runde 2 Paarungen
- B (119) vs A (111)  
- C (110) vs D (104)  
- usw.

### Runde 2 Beispielergebnis
A gewinnt 10:5 → Score = 100 + 10 + 5 = **115**.

### Endrangliste (Beispiel nach 4 Runden)
1. Team M – 460  
2. Team J – 451
3. Team A – 432
...

Da keine Fremdwertung nötig ist, verändert ein Aussteiger die Wertung der übrigen Teams nicht (siehe 4.3).

---
## 6.2 Beispiel: 32 Teams – 4 Runden

### Erwartete Scorepyramide
- 1–2 Teams mit ~460–480 Punkten
- 3–6 Teams um ~400–450 Punkte
- große Mitte um ~350
- Rest ~200–280 Punkte

### Paarung ab Runde 2
1 vs 2, 3 vs 4, 5 vs 6 …  
Backtracking bei Wiederholungen.

### Finale
Option 1: **Platz 1 ist Turniersieger**  
Option 2: **1 vs 2 im Endspiel** (französisch verbreitet).

---
## 6.3 Beispiel: 64 Teams – hoher Rundendruck

### Rundenanzahl (Richtwerte)
- bis 16 Teams → 4 Runden
- bis 32 Teams → 5 Runden
- bis 64 Teams → 6 Runden  

### Ablauf
- R1: freie Losung
- R2: sortiert nach Score
- R3–R6: Paarungen gemäß 1vs2 etc.

### Vorteil bei 64 Teams
Keine KO‑Phase nötig → Rangliste ist sofort final.

### Nachteil
Große Unterschiede in der Spielstärke werden durch hohe Siegaufschläge verstärkt.

---
# 7. Vor- & Nachteile laut Quellen

## Vorteile
- unabhängig von Gegnerstärke (keine Buchholz‑Logik)
- perfekt für große Felder + Zeitbegrenzung
- klare Rangliste durch Summenwertung
- fair gegenüber Teams, die viele Punkte machen  
- flexibel: Runden frei wählbar

## Nachteile
- wenig „Drama“ gegenüber klassischem Finale
- großer Vorteil für Teams mit hohen Punktesiegen
- Überraschungssiege (z. B. 13:12 nach 0:12) werden kaum belohnt

---
# 8. Empfehlungen für Turnierleitungen

## Anzahl Runden
- bis 16 Teams → 4 Runden
- bis 32 Teams → 5 Runden
- bis 64 Teams → 6 Runden
- 100+ Teams → 7–8 Runden

## Zeitmanagement
- Zeitlimit: 40–60 Minuten + 1 Aufnahme
- Ergebnisse sofort digital erfassen
- klare Runde-für-Runde-Kommunikation

## Bahnenbedarf
- ca. N/2 Bahnen
- Beispiel: 50 Teams → 25 Paare → 13 Bahnen

## Software
- Formule‑X wird idealerweise mit Turniersoftware (PTM etc.) gespielt

---
# 8.3a Spielrunde nicht werten (PTM)

Über **„Spielrunde werten / nicht werten"** im Turniermenü lässt sich die Spielrunde des gerade
aktiven Blatts aus der Wertung nehmen, z. B. eine versehentlich ausgeloste oder vor Ort abgesagte
Runde. Ein zweiter Aufruf nimmt die Runde wieder in die Wertung auf.

- Das Blatt und die Nummerierung aller Runden bleiben unverändert, der Tab wird grau, und in der Sidebar-Blätterliste erscheint der Blattname durchgestrichen.
- Im Blatt selbst ist die Runde deutlich gekennzeichnet: Die ganze Tabelle (Kopf und alle Paarungen) erscheint per **bedingter Formatierung** hellgrau mit grauer, durchgestrichener Schrift, und der Titel erhält den Zusatz „– NICHT GEWERTET“. Der Titelzusatz ist direkt geschrieben und damit auch im HTML-/Webserver-/PDF-Export sichtbar; die bedingte Formatierung gilt nur in Calc. Beim Wiederaufnehmen wird beides entfernt, die übrigen Regeln (Fehler-, Editierfarbe) bleiben unverändert.
- Die Runde zählt **nicht in der Rangliste** (Siege, Punkte).
- Die Runde zählt **nicht in der Paarungshistorie**: Weitere Auslosungen dürfen ihre Paarungen wiederholen.
- Bereits ausgeloste spätere Runden bleiben unverändert.
- Wird die Runde neu ausgelost, ist sie wieder gewertet.
- Der Siegaufschlag richtet sich weiterhin nach der Anzahl der Spielrunden des Turniers.

Technisch: blattgebundener Named Range `__PTM_NICHT_GEWERTET_<Rundenschlüssel>` (`RundenWertungHelper`); Kennzeichnung im Blatt über `NichtGewertetFormatHelper` (Regel wird allen vorhandenen Regeln vorangestellt, da bei LO das erste passende Format gewinnt).

---
# Anwurf auslosen (PTM)

Optional würfelt PTM beim Erzeugen einer Runde je Begegnung aus, welches Team die erste Aufnahme hat (Spalte „●“
direkt vor Team A mit „A“/„B“). Regeln und Darstellung: [`ANWURF.md`](ANWURF.md).

---
# 8.4 Optionales Zeitplan-Feature: Rundenzeitplanung mit Durchgang-Aufteilung

Reichen die verfügbaren Bahnen nicht für alle Paarungen einer Runde, kann PTM die Runde
automatisch in mehrere zeitlich versetzte Durchgänge aufteilen und dafür Start-/Endzeiten je
Durchgang sowie eine pro Durchgang neu beginnende Bahn-Nummerierung berechnen — dieselbe Logik wie
im Schweizer System. Ausführlich dokumentiert in [`ZEITPLAN.md`](ZEITPLAN.md).

---
# 9. Zusammenfassung

Formule‑X ist:
- ein **fair gestaltetes Rundensystem**,
- mit **klarer mathematischer Wertung**,
- ideal für **große, zeitbegrenzte, offene Turniere**,
- perfekt geeignet für Ranglistenerstellung.

Nicht ideal, wenn ein **klassisches KO‑Finale** oder ein aufsteigendes Dramaturgiemodell gewünscht ist.
