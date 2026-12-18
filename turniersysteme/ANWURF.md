# Anwurf auslosen (PTM)

Mit der Einstellung **„Anwurf auslosen“** bestimmt PTM beim Erzeugen einer Spielrunde für jede Begegnung, welches
Team die erste Aufnahme hat: Es wirft die Sau aus und spielt die erste Kugel. Das ersetzt den Münzwurf an der Bahn.

## Regeln

- Default: aus. Die Einstellung steht im Turnier-Dialog und gilt pro Dokument.
- Gewürfelt wird **einmal beim Erzeugen der Spielrunde**, je Teambegegnung, beide Seiten gleich wahrscheinlich
  (`RandomSource`). Der Wert ist fest gespeichert (keine Formel) und ändert sich bei Neuaufbau, Sortierung,
  Neuberechnung oder Neu laden nicht. Nur beim neuen Auslosen der Runde wird neu gewürfelt.
- Ein **Freilos** hat keinen Anwurf (leere Zelle).
- Systeme mit mehreren Partien je Teambegegnung (Trip-Tête, Kölner Sextet): ein Anwurf je Begegnung, nicht je
  Partie.
- **Umschalten** wirkt ab der nächsten erzeugten Runde. Bestehende Runden behalten ihren Anwurf bzw. bleiben ohne.
- Ohne die Einstellung wird nicht gewürfelt – die Zufallsfolge der Auslosung bleibt dadurch unverändert.

## Darstellung (Plugin und PTM-Online gleich)

| | |
|---|---|
| Überschrift | `●` (die Sau), Kommentar/Tooltip „Anwurf“ |
| Wert | `A` oder `B` – bezieht sich auf die Seiten Team A / Team B |
| Freilos | leer |

Im Plugin ist das eine schmale Spalte (ein Buchstabe breit) **direkt vor Team A**, nach der Bahnspalte. Sie gehört
fest zum Layout; mit ausgeschalteter Einstellung bleibt sie leer und ausgeblendet. Druck, Webserver und
WhatsApp-Bild zeigen sie, weil sie das Blatt lesen.

## KO-Turnierbaum

Der Baum wird einmal komplett erzeugt; die Teams späterer Runden stehen dann noch nicht fest. Deshalb gilt im Baum:

- Gewürfelt wird **beim Erzeugen des Baums für jede Partie** – Cadrage, alle Runden bis zum Finale und das Spiel um
  Platz 3. Der Wert gilt für die obere (A) bzw. untere (B) Position der Partie.
- Je Runde (und Cadrage) eine schmale Spalte `●` direkt **vor der Team-Spalte**, nach der Bahn. Statt „A“/„B“ steht
  das Symbol `●` **in der Zeile des beginnenden Teams**, die andere Zeile bleibt leer.
- Die Spalten gibt es **nur, wenn „Anwurf auslosen“ beim Erzeugen aktiv war** – keine feste Spalte, keine Migration
  bestehender Bäume. Leser erkennen das am Kopf `●` der ersten Anwurf-Spalte
  (`KoTurnierbaumLayout.anwurfKopfZelle`) bzw. am Symbol neben den Team-Zellen (Live-Sync).
- Die Einstellung gilt für das ganze Turnier, also auch für Maastrichter-Finalrunden, die JGJ-Finalrunde und Poule-KO.
  Umschalten wirkt beim nächsten Erzeugen des Baums.
- Live-Sync: Das markierte Team wird zu `anwurf` `"A"` (obere Zeile) bzw. `"B"` (untere Zeile).

## PTM-Online

- Verbundene Turniere: Der Live-Sync (`PUT rounds`) überträgt je Partie das Feld `anwurf` (`"A"`/`"B"`, fehlt ohne
  Anwurf). Online zeigt den Anwurf des Dokuments nur an; eine eigene Option gibt es dort nicht.
- Reine Online- und Schnellstart-Turniere haben eine eigene Option `anwurf_auslosen` (Default aus) und würfeln beim
  Erzeugen bzw. neuen Auslosen einer Runde selbst.
- Umgesetzt im Online-Projekt (Migration 0181): Spalte `tournament_matches.anwurf`, Option
  `tournament_options.anwurf_auslosen` in den Turnieroptionen (Spielverwaltung und Schnellstart, nicht bei verbundenem
  Dokument), Würfeln in `drawAnwurf` (`src/lib/pairing/index.js`). Anzeige: Spalte `●` vor Team A in der
  Rundentabelle, `●` am beginnenden Team in Spielverwaltung und Live-Ansicht.

## Umsetzungsstand

| System | Stand |
|---|---|
| Schweizer | umgesetzt (5.40.56) |
| Maastrichter (Vorrunden) | umgesetzt (5.40.56, gleiche Spielrunden-Basis wie Schweizer) |
| Formule X | umgesetzt (5.40.56) |
| Supermêlée | umgesetzt (5.40.56); Spalte vor Spieler A1, kein Freilos |
| KO-Turnierbaum | umgesetzt (5.40.56) – KO, Maastrichter-Finalrunden, JGJ-Finalrunde, Poule-KO (gemeinsamer Generator) |
| Liga | bewusst ohne Anwurf (Heim/Gast, Spieltage über die Saison) |
| Training | umgesetzt: Spalte vor Spieler A1 im Blatt „Training Auslosung“, spielfrei ohne Anwurf; Option in der Training-Konfiguration |
| übrige Systeme | offen (Kaskaden-Felder nutzen den Baumgenerator, haben aber keine Einstellung) |

## Technik

- `algorithmen/common/Anwurf` würfelt, `basesheet/spielrunde/AnwurfSpalte` schreibt Kopf, Breite, Sichtbarkeit und
  liefert die Werte je Paarung. Property `Anwurf auslosen` in `BasePropertiesSpalte.addAnwurfAuslosenProp`,
  Zugriff über `IPropertiesSpalte`/`BaseKonfigurationSheet.isAnwurfAuslosen()`.
- Spalte 1 (`ANWURF_SPALTE`) in `SchweizerAbstractSpielrundeSheet`, `FormuleXAbstractSpielrundeSheet` und
  `SpielrundeSheetKonstanten` (Supermêlée); alle folgenden Spalten um eins verschoben.
- Migration `AnwurfSpalteEinfuegen` (ab 5.40.56) fügt die Spalte in bestehenden Rundenblättern aller vier Systeme ein
  (ausgeblendet, idempotent über den Kopf `●`). Calc zieht dabei keine festen Spaltennummern in `ADDRESS(…)` mit:
  Die Migration erhöht sie in den Fehlerregeln der Ergebniszellen (`ADDRESS(ROW();n)`) und schreibt die
  Supermêlée-Plus-/Minus-Formeln neu. Neue Blätter verwenden dort `COLUMN($X$1)`-Bezüge
  (`SpielrundeHelper.formatiereErgebnissRange`, `VertikaleErgebnisFormeln`) – keine festen Spaltennummern mehr in
  Formeln von Spielrunden schreiben.
- Die Anwurf-Spalte ist keine Eingabe und gehört nicht in die Ranglisten-Signatur (`SignaturQuellen`).
- „Spielrunde werten / nicht werten“: Titel und belegte Datenspalte liegen über bzw. in Team A
  (`titelSpalte()`/`belegteDatenSpalte()` in den Unterklassen von `AbstractSpielrundeWertungUmschalten`).
- Live-Sync: `TeamSpielrundenLeser.Layout` bzw. `SupermeleeLiveQuelle` lesen die Anwurf-Spalte →
  `LivePartie.anwurf` → `LiveMatchDto.anwurf`.
- KO-Turnierbaum: `KoTurnierbaumSheet.anwurfSpalte(runde)`/`cadrageAnwurfSpalte()` vor der Team-Spalte, Option über
  `IKoBracketKonfiguration.isAnwurfAuslosen()` (Default `false`, z. B. Kaskade). `TurnierbaumLiveLeser` erkennt die
  Spalte am Symbol links neben den Team-Zellen und liest die Bahn dann eine Spalte weiter links.
