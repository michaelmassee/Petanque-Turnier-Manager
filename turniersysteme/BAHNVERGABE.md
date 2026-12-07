# Bahnvergabe: Modi, Bahnvorrat und gesperrte Bahnen

Wie PTM den Partien einer Runde Bahnen zuweist. Grundlage: Issue #40 („Anzahl der verfügbaren
Bahnen berücksichtigen“), abgestimmt am 2026-12-07.

Alle Einstellungen stehen im Dialog **Konfiguration › Bahnen** (`BahnenDialog`,
`Dialoggruppe.BAHNEN`, Kommando `ptm:konfiguration_bahnen`). Der Dialog zeigt nur die Felder, die
das aktuelle Turniersystem hat. Die Bahn-Farbe des K.-o.-Baums bleibt im Farben-Dialog.

---

## 1. Modus der Bahnspalte (`SpielrundeSpielbahn`)

| Modus | Bedeutung | Bahnvorrat wirkt? |
|---|---|---|
| `X` | Keine Bahnspalte, nur laufende Paarungsnummer (`#`) | nein |
| `L` | Leere Spalte, die Turnierleitung trägt die Bahnen ein (Datengültigkeit bewusst locker, siehe [`DATENGUELTIGKEIT.md`](DATENGUELTIGKEIT.md)) | nein |
| `N` | Bahnen aus dem Vorrat, aufsteigend in Partie-Reihenfolge | ja |
| `R` | Dieselben Bahnen wie bei `N`, zufällig auf die Partien verteilt | ja |

Property je System: `Spielrunde Spielbahn` (Schweizer/Maastrichter-Vorrunde, Formule X,
Supermêlée) bzw. `Spielbaum Spielbahn` (K.-o.-Baum: KO, Maastrichter-Finalrunde, JGJ-Finalrunde).
Poule kennt nur `Spielplan Bahnspalte` (J/N) und nutzt keinen Vorrat.

---

## 2. Bahnvorrat

| Property | Typ / Default | Bedeutung |
|---|---|---|
| `Anzahl Bahnen` | Integer / `0` | Bahnen des Geländes (1..N). `0` = kein Vorrat, Bahnen fortlaufend ab 1 (gesperrte Bahnen werden übersprungen). |
| `Gesperrte Bahnen` | Text / leer | Bahnen, die nie belegt werden, z. B. `4, 11, 20-22`. Trenner: Komma, Semikolon oder Leerraum. Mit Vorrat werden Nummern über N ignoriert; ohne Vorrat gilt die Liste ebenfalls. |

Definiert in `IBahnVorratKonfiguration`, registriert über `BasePropertiesSpalte.addBahnVorratProps`
in Schweizer (und darüber Maastrichter), Formule X, Supermêlée, KO und JGJ.

**Eingabeprüfung:** Im Dialog wird eine ungültige Sperrliste live rot markiert und nicht gespeichert
(gleicher Mechanismus wie die Startzeit im Zeitplan-Dialog, bewusst ohne MessageBox). Steht trotzdem
ein unlesbarer Wert im Dokument, bricht das Erzeugen einer Runde mit einer Meldung ab
(`IBahnVorratKonfiguration.getBahnVorrat()`).

---

## 3. Verteilung (`algorithmen/common/BahnVerteiler`)

- **Weniger Partien als freie Bahnen:** Die idealen Positionen liegen gleichmäßig über `1..N`
  (erste Partie auf Bahn 1, letzte auf Bahn N). Jede wird auf die nächstgelegene freie, noch
  unbelegte Bahn verschoben, bei Gleichstand die kleinere. Beispiel aus dem Issue: 6 Partien auf
  10 Bahnen → 1, 3, 5, 6, 8, 10.
- **Mindestens so viele Partien wie freie Bahnen:** Alle freien Bahnen werden belegt, überzählige
  Partien bekommen fortlaufende Nummern hinter N. Die Runde wird **immer** erzeugt; die ProcessBox
  zeigt einen Hinweis (`processbox.bahnen.ueberlauf`).
- **Freilose** belegen keine Bahn, ihre Zelle bleibt leer.
- **Modus `R`** mischt über `RandomSource`. Ohne Vorrat entsteht exakt dieselbe Zufallsfolge wie vor
  dem Bahnvorrat; bestehende JSON-Referenzen der UITests bleiben gültig.

Die Spielrunden-Systeme rechnen über `basesheet/spielrunde/BahnSpaltenRechner` (mit `BahnBelegung`
= Vorrat, Durchgänge, Freilose), der K.-o.-Baum direkt über den `BahnVerteiler`
(`KoTurnierbaumSheet.berechneBahnNummern`, auch für Cadrage und spätere Runden; „Bahn nur Runde 1“
bleibt wirksam).

---

## 4. Zusammenspiel mit dem Zeitplan

Bei aktiver Durchgang-Aufteilung ist die Größe eines Durchgangs die Anzahl **freier** Bahnen. Jeder
Durchgang belegt die Bahnen neu aus dem Vorrat; ein unvollständiger letzter Durchgang wird gespreizt.
Details: [`ZEITPLAN.md`](ZEITPLAN.md), Abschnitt 5.

---

## 5. Migration

Bis 5.40.45 hieß die Anzahl `Zeitplan Anzahl Bahnen` und wirkte nur auf den Zeitplan. Der
migrierbare Schritt `comp/kompatibilitaet/AnzahlBahnenUmbenennung` (ab `5.40.46`) übernimmt den Wert
in `Anzahl Bahnen` und entfernt den alten Schlüssel. Folge: Ein Altdokument mit Anzahl > 0 spreizt
nach dem Update automatisch (bewusst so entschieden).

---

## 6. Nicht im Umfang

- Trip-Tête (drei Bahnspalten je Begegnung) und Poule (nur J/N) haben keinen Vorrat.
- Bahnvergabe in PTM-Online (`assignCourts`): Folge-Issue #46. Die Bahn aus dem Plugin überträgt
  Online weiterhin als Text.
- Änderungen am Vorrat wirken nur auf künftig erzeugte Runden; bestehende Runden bleiben unverändert.
