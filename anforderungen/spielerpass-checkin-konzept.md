# Konzept: Check-in per Spielerpass (E-60)

Stand 2026-12-23. Grundlage sind E-09, E-18, E-25, E-28 und E-60 in [turnieranmeldung-ptmonline.md](turnieranmeldung-ptmonline.md). Dieses Konzept beschreibt den Weg von der geparkten Stufe 1 zur Stufe 2 (Scan bei verbundenem Turnierdokument). Umgesetzt ist davon bisher nur Stufe 1 auf dem Branch `spielerpass` des Online-Repos.

## Ziel

Ein Helfer scannt am Turniertag mit dem Handy die Spielerpässe. Führt die Turnierleitung das Turnier in PTM, steht der Check-in wenige Sekunden später von selbst in der Meldeliste des Dokuments. Das Dokument bleibt Master.

## Entscheidungen (2026-12-23)

| Nr. | Frage | Entscheidung |
| - | - | - |
| 1 | Reihenfolge | Stufe 1 zuerst nach `master`, dabei die Sperre für verbundene Dokumente schließen. Danach Stufe 2 in beiden Projekten. Veröffentlicht wird nur auf Anweisung. |
| 2 | Wo wird gescannt? | Bei verbundenem Dokument in der Online-Meldeliste des Turniers, mit demselben Scan-Dialog wie in Stufe 1. PTM erhält keinen eigenen Scanner. |
| 3 | Rückmeldung | Erst „Gescannt, wartet auf PTM“, nach Bestätigung durch das Dokument „Eingecheckt“. Weiterscannen geht sofort. |
| 4 | „PTM gewinnt“ | PTM trägt ohne Rückfrage ein, aber nur in eine leere Zelle. Ausgesetzt (2) bleibt stehen. Jeder Scan wirkt genau einmal: Leert die Turnierleitung die Zelle danach, bleibt sie leer, bis neu gescannt wird. |
| 5 | PTM geschlossen oder offline | Scans werden gesammelt und beim nächsten Verbinden eingetragen. Sie verfallen bei Turnierende oder beim Trennen des Dokuments. |
| 6 | Meldung fehlt noch im Dokument | Der Scan importiert nichts. Er bleibt offen („In PTM noch nicht übernommen“) und wird nach dem nächsten Abgleich eingetragen. |
| 7 | Mêlée | Der Scan setzt „Eingecheckt“ in der Mêlée-Anmeldung. Teams bildet weiterhin nur die Turnierleitung (E-18). |
| 8 | Rückgängig | Nur solange der Scan offen ist. Danach ändert ihn die Turnierleitung im Dokument. |
| 9 | Scan nach der ersten Runde | Nur bei Schweizer, Formule X und Supermêlée. Bei den übrigen Systemen lehnt der Scan nach dem Start ab. |
| 10 | Ältere PTM-Version | Der Scan bleibt gesperrt („Bitte PTM aktualisieren“), bis das Dokument gezeigt hat, dass es Scans abholen kann. |
| 11 | Anzeige in PTM | Eintrag in der Sidebar, kein Dialog, keine Konfliktliste. Nicht übernommene Scans stehen dort mit Grund. |

Unverändert aus E-60: zufälliger, erneuerbarer Code; Teams erst nach Bestätigung des Scannenden; keine Nachmeldung aus dem Scan; unbestätigte und wartende Meldungen ändert ein Scan nie; E-Mail und Telefon werden nicht angezeigt.

## Ablauf bei verbundenem Dokument

1. Der Helfer scannt. PTM Online löst den Pass auf wie in Stufe 1.
2. Ist die Meldung bestätigt und nicht eingecheckt, legt PTM Online einen **offenen Check-in** an. Bei Teams erst nach „Team einchecken“. Die Teilnahme der Anmeldung bleibt dabei unverändert.
3. Das vorhandene Sofort-Signal (WebSocket) weckt PTM. PTM holt die offenen Check-ins ab.
4. PTM trägt sie in die Meldeliste bzw. Mêlée-Anmeldung ein und meldet je Check-in das Ergebnis zurück.
5. Der Scan-Dialog wechselt auf „Eingecheckt“ oder zeigt den Ablehnungsgrund.
6. Die Teilnahme überträgt PTM wie bisher mit dem Auftrag `TEILNAHME`. Es gibt keinen zweiten Weg, auf dem sie online gesetzt wird.

### Zustände eines Check-ins

| Zustand | Bedeutung | Anzeige beim Scannenden |
| - | - | - |
| `open` | wartet auf PTM | Gescannt, wartet auf PTM (bzw. „In PTM noch nicht übernommen“) |
| `applied` | eingetragen oder war dort schon aktiv | Eingecheckt |
| `refused` | nicht eingetragen, mit Grund `withdrawn` (ausgesetzt) oder `too_late` (System ohne späten Einstieg läuft) | Grund im Klartext |
| `cancelled` | am Handy zurückgenommen | nicht eingecheckt |
| `expired` | Turnier beendet, Dokument getrennt oder übernommen, Meldung storniert | nicht eingecheckt |

### Was PTM einträgt

| Stand im Dokument | Verhalten |
| - | - |
| Zelle leer, Turnier nicht gestartet | 1 bzw. „Eingecheckt“ setzen → `applied` |
| Zelle leer, gestartet, Schweizer / Formule X / Supermêlée | 1 setzen, gilt ab der nächsten Auslosung → `applied` |
| Zelle leer, gestartet, übrige Systeme | nichts ändern → `refused` / `too_late` |
| Schon aktiv bzw. eingecheckt | nichts ändern → `applied` |
| Ausgesetzt (2) | nichts ändern → `refused` / `withdrawn` |
| Meldung nicht zugeordnet | nichts ändern, bleibt `open`; PTM meldet „noch nicht übernommen“ |

Bei Mêlée entscheidet der Anmeldemodus statt des Turniersystems nur über das Ziel (Mêlée-Anmeldung statt Meldeliste), die Regel zum späten Einstieg bleibt gleich. Bei Supermêlée gilt der Scan für den verbundenen Spieltag (E-25).

## Umsetzung PTM Online

**Tabelle `document_check_ins`** (neue Migration, nächste freie Nummer), aufgebaut wie `document_result_reports`: `id`, `tournament_id`, `registration_id`, `scanned_by_user_id`, `status`, `reason`, `created_at`, `decided_at`. Ein eindeutiger Teilindex lässt je Meldung höchstens einen offenen Check-in zu; ein Doppelscan zweier Helfer liefert den vorhandenen. Kein Rebuild bestehender Tabellen.

**Kennzeichen „Dokument kann Scans abholen“:** Spalte in `tournament_options`, nicht in `tournaments` (D1-Limit von 100 Ergebnisspalten). Der erste Abruf mit gültigem Lease setzt es, Verbinden, Übernehmen und Trennen löschen es. Bereits verbundene Dokumente müssen nach einem PTM-Update daher nicht neu verbunden werden.

| Endpunkt | Zweck |
| - | - |
| `POST /api/player-pass/scan` | wie Stufe 1; bei gebundenem Dokument zusätzlich mit offenem Check-in je Meldung und Kennzeichen „PTM bereit“ |
| `POST /api/tournaments/:id/check-ins` | offenen Check-in anlegen; prüft Berechtigung, Bindung, „PTM bereit“, Status, Teilnahme und späten Einstieg im selben Schreibvorgang |
| `DELETE /api/tournaments/:id/check-ins/:checkInId` | zurücknehmen, nur im Zustand `open` |
| `GET /api/sync/tournaments/:id/check-ins` | PTM holt offene Check-ins ab (mit Lease) |
| `POST /api/sync/tournaments/:id/check-ins/decisions` | PTM meldet Ergebnisse, über `executeSyncWrite` mit Auftrags-ID und Schreibzähler |

- Der Scan-Dialog erfährt das Ergebnis über den Live-Socket des Turniers, ohne eigenes Polling.
- Offene Check-ins stehen auch in der Online-Meldeliste („wartet auf PTM“), damit nach dem Schließen des Dialogs nichts verloren wirkt.
- Beenden, Trennen, Übernehmen durch ein anderes Dokument und Stornieren setzen offene Check-ins auf `expired`.
- Die Sync-Antworten erhalten keinen weiteren Huckepack-Header. Signal und Sicherheitsabruf genügen, und jeder Sync bliebe sonst eine Abfrage teurer (Free-Plan, 10 ms CPU).

**Sperre in Stufe 1:** `/api/player-pass/scan` prüft auf dem Branch nur `desktop_execution` und damit erst ab dem Start. Maßgeblich muss `isDocumentBound` sein, ebenso beim Einchecken mit `checkIn: true` über `PUT /api/registrations/:id/participation`.

## Umsetzung PTM

- **Abruf** im `PtmOnlineLiveBeobachter` neben den Ergebnismeldungen: nach Signal, nach (Wieder-)Verbinden und als Sicherheitsnetz im vorhandenen Abstand (60 s ohne, 300 s mit Sofort-Signal). Anders als Ergebnismeldungen auch vor dem Start und ohne Live-Ansicht. Antwortet der Server mit 404 (ältere Version), nur selten erneut versuchen.
- **Eintragen** im `PtmOnlineErfassungsRunner`, nie im Hintergrund-Thread. Zuordnung über die Online-ID und lokale UUID. Geschrieben wird über `MeldelisteZiel.stelleAktivWertWiederHer`; die Methode bedient Meldeliste und Mêlée-Anmeldung und beachtet den Blattschutz. Ihr Name passt für den neuen Zweck nicht mehr und sollte allgemeiner werden.
- **Neue Auftragsart `CHECKIN_ERGEBNISSE`**, vor dem Senden mit dem Dokument gespeichert. Sie wird beim Turnierstart nicht verworfen.
- **Genau einmal:** Ein Check-in, für den schon ein Ergebnis im Auftragsbestand steht, wird nicht erneut angewendet, auch wenn PTM Online ihn noch als offen liefert. Wird PTM ohne Speichern beendet, bevor das Ergebnis gesendet ist, kommt der Check-in erneut und wird erneut eingetragen.
- **Vor der ersten Runde** holt der Vorabcheck (KP-05) offene Check-ins ab und trägt sie ein, damit kurz vor der Auslosung Gescannte mitspielen. Ein Netzfehler blockiert die Auslosung nicht.
- **Sidebar:** „3 Check-ins per Spielerpass übernommen“ und Ablehnungen mit Name und Grund.

## Grenzfälle

| Fall | Verhalten |
| - | - |
| Rücknahme am Handy, während PTM gerade einträgt | Kommt das Ergebnis nach der Rücknahme an, gilt das Dokument: Der Dialog zeigt „Eingecheckt“ mit dem Hinweis, dass nur noch die Turnierleitung es ändern kann. |
| Scan kurz vor dem Start, Abruf danach | PTM entscheidet nach dem Stand beim Eintragen. Ohne späten Einstieg wird mit `too_late` abgelehnt. |
| Dokument wird nach dem Abruf mit einer älteren PTM-Version geöffnet | Nicht erkennbar; Scans bleiben offen und sichtbar wartend. |
| Dokument von einem anderen Dokument abgelöst | Offene Check-ins verfallen, der neue Stand gilt; bei Bedarf neu scannen. |
| Helfer ohne Netz | Kein Scan möglich. Der Pass selbst lässt sich offline zeigen, eingecheckt wird dann in PTM. |

## Etappen

1. **Stufe 1 nach `master`:** Branch `spielerpass` mergen (ein Konflikt, `src/App.jsx`), Sperre auf `isDocumentBound` umstellen, Tests dafür ergänzen.
2. **PTM Online, Stufe 2:** Tabelle, Endpunkte, Scan-Knopf in der Meldeliste, Zustände im Dialog, Übersetzungen. Ohne neues PTM bleibt alles gesperrt, daher unabhängig veröffentlichbar.
3. **PTM, Stufe 2:** Abruf, Eintragen, Auftragsart, Vorabcheck, Sidebar.
4. **Abnahme** im Zusammenspiel und Nachführen von E-09, E-28, E-60 und KP-09.

## Prüffälle

| Nr. | Prüfung |
| - | - |
| 1 | Gebundenes, nicht gestartetes Turnier ohne „PTM bereit“: Scan und Check-in werden abgelehnt, Teilnahme unverändert. |
| 2 | Einzelmeldung gescannt: offen → im Dokument aktiv → Dialog „Eingecheckt“, ohne Neuladen. |
| 3 | Team: ohne Bestätigung entsteht kein Check-in. |
| 4 | Ausgesetzte Meldung bleibt 2, Ablehnungsgrund kommt an. |
| 5 | Zelle nach dem Eintragen geleert: bleibt leer, auch nach erneutem Abruf und Neustart; ein neuer Scan trägt wieder ein. |
| 6 | PTM geschlossen, fünf Scans, PTM öffnen: alle fünf eingetragen, je genau ein Ergebnis. |
| 7 | Meldung noch nicht im Dokument: bleibt offen, nach dem Abgleich eingetragen. |
| 8 | Mêlée: „Eingecheckt“ gesetzt, kein Team gebildet; übernommener Spieler bleibt unverändert. |
| 9 | Nach dem Start: Schweizer nimmt an, K.O. lehnt ab. |
| 10 | Zwei Helfer scannen dieselbe Meldung gleichzeitig: ein offener Check-in. |
| 11 | Rücknahme vor und nach dem Eintragen. |
| 12 | Trennen, Übernehmen, Beenden und Storno lassen offene Check-ins verfallen. |
| 13 | Supermêlée mit mehreren Spieltagen: nur die Spalte des verbundenen Spieltags ändert sich. |

## Nicht Teil dieses Konzepts

Wallet-Pässe (Apple/Google), Scanner in PTM, Offline-Scan, Nachmeldung oder Kontoverknüpfung aus dem Scan sowie der Anmelde-Code aus EW-01.
