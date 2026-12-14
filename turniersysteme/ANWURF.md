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

## PTM-Online

- Verbundene Turniere: Der Live-Sync (`PUT rounds`) überträgt je Partie das Feld `anwurf` (`"A"`/`"B"`, fehlt ohne
  Anwurf). Online zeigt den Anwurf des Dokuments nur an; eine eigene Option gibt es dort nicht.
- Reine Online- und Schnellstart-Turniere haben eine eigene Option `anwurf_auslosen` (Default aus) und würfeln beim
  Erzeugen bzw. neuen Auslosen einer Runde selbst.

## Umsetzungsstand

| System | Stand |
|---|---|
| Schweizer | umgesetzt (5.40.56) |
| Maastrichter (Vorrunden) | umgesetzt (5.40.56, gleiche Spielrunden-Basis wie Schweizer) |
| übrige Systeme | offen |

## Technik

- `algorithmen/common/Anwurf` würfelt, `basesheet/spielrunde/AnwurfSpalte` schreibt Kopf, Breite, Sichtbarkeit und
  liefert die Werte je Paarung. Property `Anwurf auslosen` in `BasePropertiesSpalte.addAnwurfAuslosenProp`.
- Schweizer/Maastrichter: `SchweizerAbstractSpielrundeSheet.ANWURF_SPALTE` (1), alle folgenden Spalten um eins
  verschoben. Migration `SchweizerAnwurfSpalteEinfuegen` (ab 5.40.56) fügt die Spalte in bestehenden Spielrunden
  und Vorrunden ein (ausgeblendet, idempotent über den Kopf `●`).
- Die Anwurf-Spalte ist keine Eingabe und gehört nicht in die Ranglisten-Signatur (`SignaturQuellen`).
- „Spielrunde werten / nicht werten“: Titel und belegte Datenspalte liegen über bzw. in Team A
  (`titelSpalte()`/`belegteDatenSpalte()` in den Schweizer-/Maastrichter-Unterklassen).
- Live-Sync: `TeamSpielrundenLeser.Layout` mit Anwurf-Spalte → `LivePartie.anwurf` → `LiveMatchDto.anwurf`.
