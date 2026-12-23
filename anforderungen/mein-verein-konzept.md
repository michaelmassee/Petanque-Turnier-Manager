# Konzept: Bereich „Mein Verein“ (E-63)

Stand 2026-12-23. Anlass ist [Issue #49](https://github.com/michaelmassee/Petanque-Turnier-Manager/issues/49). Grundlage sind E-61 und E-62 in [turnieranmeldung-ptmonline.md](turnieranmeldung-ptmonline.md) sowie das Training am Desktop ([18_Training.md](../turniersysteme/18_Training.md)). Umgesetzt ist noch nichts.

## Ziel

PTM Online bekommt einen Hauptbereich „Mein Verein“ neben Turnieren, Boule-Plätzen usw. Ein Verein verwaltet dort seine Mitglieder und Ligamannschaften selbst, jeder Mannschaftsführer seine eigene Mannschaft. Der Bereich ist zugleich die zentrale Stelle für die Rechte des Vereins an Turnieren, Bouleplätzen und Vermietung, die heute getrennt vergeben werden.

- **Schritt 1:** Rollen und zentrale Rechte, Mitglieder, Ligamannschaften, Mannschaftsseite mit Kader, CSV-Import.
- **Schritt 2:** Terminabsprache und Chat auf der Mannschaftsseite.
- **Schritt 3 (noch nicht ausgearbeitet, siehe Ende):** Training, also Trainingsvorbereitung mit Formationen und Wunschgegnern, Abgleich mit PTM Desktop.

Nicht Teil des Vorhabens sind Ligaspielplan und Ligaergebnisse, Saisons und Spielklassen sowie der Spielerpass (E-60, eigene Baustelle).

## Entscheidungen (2026-12-23)

Nr. 1 bis 21 gehören zu Schritt 1, Nr. 22 bis 31 zu Schritt 2. Nr. 32 betrifft Schritt 3. Nr. 33 bis 35 (zentrale Rechte) gehören zu Schritt 1.

| Nr. | Frage | Entscheidung |
| - | - | - |
| 1 | Platz in der App | Eigener Punkt in der Bereichsleiste an der Stelle von „Anleitung“. „Anleitung“ wandert ins Hamburger-Menü. |
| 2 | Heutige Seite „Meine Vereine“ | Geht im neuen Bereich auf. Vereinsverzeichnis und unabhängige Spielorte bleiben unter „Boule-Plätze“. |
| 3 | Gruppen | Organisationen vom Typ „Gruppe“ haben dieselben Funktionen. |
| 4 | Vereins-Admin | Mehrere je Verein. Der Owner ist automatisch Admin und ernennt weitere. |
| 5 | Wie wird man Vereins-Admin? | Antrag „Ich verwalte diesen Verein“ mit Begründung. Gehört der Verein einem Plattform-Admin, entscheidet die Plattform; mit der Zusage wird das Konto Owner und vertrauenswürdig. Hat der Verein einen echten Owner, entscheiden er und die Vereins-Admins. |
| 6 | Vertrauenswürdige Konten (E-62) | Pflicht für Owner, Admins und Bearbeiter, nicht für Mannschaftsführer und Mitglieder. |
| 7 | Bestehende Bearbeiter | Bleiben Bearbeiter mit dem Recht „Plätze und Vermietung“, werden nicht Admin. |
| 8 | Mitglieder ohne Konto | Erlaubt. Ein Mitglied ist ein Datensatz des Vereins, der später mit einem Konto verknüpft werden kann. |
| 9 | Konto und Verein verbinden | Nur mit Zustimmung beider Seiten: Antrag der Person oder Einladung durch den Verein. |
| 10 | Bestehende Profile mit Verein | Werden nicht automatisch Mitglied. „Mein Verein“ schlägt den Profilverein zum Beantragen vor. |
| 11 | Mehrere Vereine je Person | Erlaubt, einer ist der Hauptverein. |
| 12 | Mannschaften je Mitglied | Höchstens eine je Verein, wie in der Spieler-DB. |
| 13 | Mitgliedsfelder | Vorname, Nachname, optional Lizenznummer. Keine Kontakt- und Geburtsdaten. |
| 14 | Mannschaftsfelder | Name (je Verein eindeutig), Reihenfolge, Mannschaftsführer, optional Stellvertreter mit gleichen Rechten. |
| 15 | Mannschaftsführer | Muss Mitglied mit verknüpftem Konto sein, aber nicht im Kader stehen. Darf mehrere Mannschaften führen. |
| 16 | Kader | Der Mannschaftsführer wählt nur unter Mitgliedern ohne Mannschaft. Umsetzen dürfen nur Admin und Bearbeiter. |
| 17 | Austritt | Mitglied und Kaderplatz werden gelöscht, ohne Historie. |
| 18 | Benachrichtigungen | Nur Postfach und Push, keine E-Mail. |
| 19 | Obergrenzen je Verein | 500 Mitglieder, 30 Mannschaften, 50 offene Einladungen. |
| 20 | Erstbefüllung | CSV-Import, der nur ergänzt. |
| 21 | Master | PTM Online, sobald der Verein dort gepflegt wird. Jedes Mitglied und jede Mannschaft hat dafür von Anfang an eine feste Online-ID. |
| 22 | Terminabsprache | Beides: feste Termine mit Ja, Nein oder Vielleicht und Terminumfragen mit mehreren Vorschlägen. |
| 23 | Wer legt Termine und Umfragen an? | Mannschaftsführer, Stellvertreter, Owner, Admins und Bearbeiter. Spieler antworten nur. |
| 24 | Zusage ohne Konto | Der Mannschaftsführer trägt sie ein, erkennbar als „eingetragen von …“. |
| 25 | Aushelfer | Einzelne Vereinsmitglieder können für einen Termin eingeladen werden. Sie sehen nur diesen Termin. |
| 26 | Wer liest den Chat? | Nur Kader mit Konto, Mannschaftsführer und Stellvertreter. Owner, Admins und Bearbeiter lesen nicht automatisch mit. |
| 27 | Umfang des Chats | Ein Chat je Mannschaft, nur Text mit Links, höchstens 1.000 Zeichen je Nachricht. Keine Bilder, Einzel- oder Vereinschats, Lesebestätigungen, Reaktionen. |
| 28 | Moderation | Eigene Nachrichten löscht jeder, fremde nur Mannschaftsführer und Stellvertreter. Kein Bearbeiten. Eine gemeldete Nachricht geht einzeln an Owner und Vereins-Admins. |
| 29 | Aufbewahrung | Nachrichten 90 Tage, Termine und Umfragen 12 Monate nach dem Datum. |
| 30 | Kalender | Persönliches Kalender-Abo (ICS) mit den Terminen aller eigenen Mannschaften. |
| 31 | Minderjährige | Der Chat ist je Mannschaft abschaltbar und zunächst aus. Beim Einschalten wird die Zustimmung der Eltern bestätigt. |
| 32 | Training | Folgt als Schritt 3. In Schritt 2 ist „Training“ nur eine Terminart ohne Formationen. |
| 33 | Rechte der Bearbeiter | Drei Rechte, je Person einzeln vergebbar: „Turniere“, „Plätze und Vermietung“, „Mitglieder und Mannschaften“. Admins und Owner haben immer alle drei. |
| 34 | Turniere des Vereins | Der Verein verwaltet ein Turnier nur, wenn dessen Besitzer es ausdrücklich zuordnet und selbst im Verein das Recht „Turniere“ hat. Der Veranstaltername allein gibt keine Rechte. |
| 35 | Bisherige Einzelrechte | Mitverwalter an einzelnen Turnieren und Mietangeboten bleiben möglich. Bestehende Rechte bleiben unverändert. |

## Rollen und Rechte

| Aktion | Owner | Admin | Bearbeiter | Mannschaftsführer | Mitglied mit Konto |
| - | - | - | - | - | - |
| Verein löschen | ja | – | – | – | – |
| Rollen vergeben | ja | ja | – | – | – |
| Vereinsdaten, Spielorte und Vermietung pflegen | ja | ja | Recht „Plätze und Vermietung“ | – | – |
| Dem Verein zugeordnete Turniere verwalten | ja | ja | Recht „Turniere“ | – | – |
| Mitglieder anlegen, entfernen, einladen; Anträge entscheiden | ja | ja | M | – | – |
| Mannschaften anlegen, umbenennen, sortieren, löschen | ja | ja | M | – | – |
| Mannschaftsführer bestimmen, Spieler umsetzen | ja | ja | M | – | – |
| Kader pflegen | ja | ja | M | eigene Mannschaft | – |
| Alle Mitgliedernamen sehen | ja | ja | M | ja | – |
| Lizenznummern sehen | alle | alle | M: alle | eigener Kader | – |
| Mannschaften mit Kadernamen sehen | ja | ja | ja | ja | ja |
| Termine und Umfragen anlegen, ändern, absagen | ja | ja | M | eigene Mannschaft | – |
| Antwort für andere eintragen | ja | ja | M | eigene Mannschaft | – |
| Termine sehen | ja | ja | M | eigene Mannschaft | eigener Kader, als Aushelfer nur der Termin |
| Selbst antworten | – | – | – | eigene Mannschaft | eigener Kader, Aushelfer |
| Chat lesen und schreiben | – | – | – | eigene Mannschaft | eigener Kader |
| Fremde Chatnachrichten löschen, Chat ein- und ausschalten | – | – | – | eigene Mannschaft | – |
| Gemeldete Nachrichten bearbeiten | ja | ja | – | – | – |

- **M** = Bearbeiter mit dem Recht „Mitglieder und Mannschaften“. Wo in diesem Dokument Bearbeiter Mitglieder, Mannschaften, Termine oder Anträge verwalten, ist immer dieses Recht gemeint.
- Außenstehende sehen nichts davon, auch keine Mannschaftsnamen.
- Der Stellvertreter hat dieselben Rechte wie der Mannschaftsführer. Rechte addieren sich: Ein Admin, der im Kader steht, liest den Chat als Spieler mit.
- Plattform-Admins haben wie heute alle Rechte, lesen aber keine Chats. Sie sehen nur gemeldete Nachrichten, die ihnen ein Verein weiterleitet.
- **Änderung gegenüber heute:** Bearbeiter dürfen den Verein nicht mehr löschen.
- Verliert ein Konto das Merkmal „vertrauenswürdig“, ruhen seine Rechte als Owner, Admin oder Bearbeiter. Geprüft wird bei jeder Aktion, nicht nur bei der Vergabe.
- Bei Mietangeboten haben Admins und Bearbeiter mit „Plätze und Vermietung“ die Rechte, die heute jeder Vereins-Bearbeiter hat. Alle Stellen, die `club_editors` abfragen (auch Benachrichtigungen und Kalender-Abo der Vermietung), müssen auf dieses Recht prüfen.

### Turniere des Vereins

- **Zuordnen:** Der Turnierbesitzer wählt im Turnier „Vom Verein verwaltet“. Zur Auswahl stehen nur Vereine, in denen er Owner oder Admin ist oder das Recht „Turniere“ hat. Vor dem Zuordnen zeigt der Dialog, wer Zugriff auf Turnier und Meldeliste bekommt.
- **Wirkung:** Owner, Admins und Bearbeiter mit „Turniere“ haben die Rechte eines Mitverwalters, dürfen das Turnier aber nicht löschen. Mitverwalter vergeben und einem anderen Verein zuordnen kann nur der Turnierbesitzer; den Besitzer wechselt wie heute nur ein Plattform-Admin.
- **Aufheben:** Turnierbesitzer jederzeit; auch Owner und Vereins-Admins können ein Turnier aus dem Verein lösen.
- **Veranstalter:** Das Feld „Verein“ bzw. der Veranstalterverein bleibt eine reine Anzeige und kann abweichen. Bestehende Turniere werden nicht automatisch zugeordnet.
- **Turnierteilnehmer** erfahren aus der Datenschutzerklärung, dass Verwalter des zugeordneten Vereins ihre Meldedaten sehen.

## Oberfläche

Route `/mein-verein`, sichtbar für alle; ohne Anmeldung mit Hinweis zum Anmelden. `/vereine` leitet dorthin weiter. Bei mehreren Vereinen steht oben eine Auswahl, die gewählte Vereins-ID steht in der URL. Aktionen richten sich nur nach dieser ID.

| Reiter | Inhalt | Sichtbar für |
| - | - | - |
| Übersicht | Verein, eigene Rolle, eigene Mannschaft, Austreten; offene Anträge für Verwalter | alle Mitglieder und Verwalter |
| Mitglieder | Liste mit Suche, Anlegen, Einladen, Anträge, CSV-Import | Owner, Admin, Bearbeiter mit „Mitglieder und Mannschaften“ |
| Mannschaften | Alle Mannschaften; je Mannschaft eine eigene Seite mit Termine, Chat und Kader | alle Mitglieder und Verwalter |
| Turniere | Dem Verein zugeordnete Turniere mit Sprung in die Turnierverwaltung | Owner, Admin, Bearbeiter mit „Turniere“ |
| Verwaltung | Vereinsdaten, Spielorte, Vermietung; Rollen und Rechte; Verein löschen | Owner, Admin, Bearbeiter mit „Plätze und Vermietung“ (Rollen und Rechte nur Owner und Admin) |

**Mannschaftsseite** (eigene Adresse, damit Push-Meldungen direkt dorthin führen). In Schritt 1 enthält sie nur den Kader, Termine und Chat kommen mit Schritt 2:

- **Termine:** kommende zuerst, je Termin eigene Antwort als Knöpfe und der Stand „5 von 6 zugesagt“; darunter offene Umfragen, vergangene Termine eingeklappt.
- **Chat:** nur sichtbar, wenn er eingeschaltet ist und die Person mitlesen darf.
- **Kader:** Spieler, Mannschaftsführer, Stellvertreter.

Die Übersicht zeigt die nächsten eigenen Termine aller Mannschaften und alle ohne eigene Antwort.

- **Noch kein Verein:** Vorschlag aus dem Profil, Vereinssuche mit „Mitgliedschaft beantragen“, offene Einladungen, „Ich verwalte diesen Verein“ und „Organisation anlegen“ (wie heute nur für vertrauenswürdige Konten).
- **Mannschaftsführer** landen beim Öffnen direkt auf ihrer Mannschaft, wenn sie nur eine führen und keine Verwalterrolle haben.
- Es gelten die Projektregeln: `Button` mit `loading`, `Feedback`, alle Texte über `t()` in allen sechs Sprachdateien, nutzbar auf Handy, Tablet und Desktop.

## Abläufe

### Mitgliedschaft
1. **Antrag:** Die Person wählt einen veröffentlichten Verein. Admins und Bearbeiter bestätigen oder lehnen ab.
2. **Einladung:** Der Verein sucht die Person über die Benutzersuche (ohne E-Mail-Anzeige). Die Person nimmt im Postfach oder in „Mein Verein“ an.
3. Vor der Zustimmung steht im Dialog, was der Verein sieht: Name und Lizenznummer aus dem Profil.
4. Gibt es ein namensgleiches Mitglied ohne Konto, schlägt die App beim Bestätigen die Verknüpfung vor. Der Verwalter entscheidet, automatisch verknüpft wird nie. Der Kaderplatz bleibt bei der Verknüpfung erhalten. Bei einer Einladung wählt der Verwalter das Mitglied schon beim Einladen.
5. Treffen Antrag und Einladung aufeinander, gilt das als beidseitige Zustimmung.

Personen ohne Konto können nicht eingeladen werden. Sie registrieren sich und stellen einen Antrag.

### Name und Lizenznummer
Bei verknüpften Mitgliedern gilt der Name aus dem Profil, der Verein kann ihn nicht ändern. Für die Lizenznummer gilt dasselbe, sofern sie im Profil steht; sonst zählt die vom Verein eingetragene.

### Hauptverein
Die erste bestätigte Mitgliedschaft wird Hauptverein und ins Profil übernommen (`users.club_id`, `users.club`). Bei mehreren wählt die Person im Profil. Freitext ohne Mitgliedschaft bleibt möglich, dann ohne Zeichen „bestätigt“. Das Zeichen wird aus der Mitgliedschaft abgeleitet und nicht gespeichert.

### Austritt und Löschung

| Ereignis | Folge |
| - | - |
| Mitglied tritt aus oder wird entfernt | Mitglied, Kaderplatz, Amt als Mannschaftsführer und Terminantworten werden gelöscht. Der Chatzugang endet sofort, die eigenen Nachrichten bleiben bis zum Ablauf der 90 Tage. |
| Spieler verlässt oder wechselt die Mannschaft | Der Zugang zu Chat und Terminen endet sofort. Antworten zu künftigen Terminen der alten Mannschaft werden gelöscht. |
| Konto wird gelöscht | Wie beim Austritt, zusätzlich verschwinden alle Chatnachrichten der Person. Der Verein kann die Person ohne Konto neu anlegen. |
| Mannschaft wird gelöscht | Termine, Umfragen und Chat verschwinden mit. Die Spieler bleiben Mitglieder ohne Mannschaft. |
| Owner löscht sein Konto | Der Verein geht an den dienstältesten vertrauenswürdigen Vereins-Admin, ohne einen solchen an einen Plattform-Admin. Gilt für Selbst- und Admin-Löschung. |
| Verein wird gelöscht | Mitglieder, Mannschaften samt Terminen und Chats, Anträge und Einladungen verschwinden mit. Spielorte bleiben wie heute erhalten. Zugeordnete Turniere bleiben bei ihrem Besitzer, nur die Zuordnung entfällt. |

### Benachrichtigungen

| Ereignis | Empfänger |
| - | - |
| Mitgliedsantrag | Owner, Admins, Bearbeiter mit „Mitglieder und Mannschaften“ |
| Einladung | eingeladene Person |
| Entscheidung über Mitgliedsantrag | antragstellende Person |
| Antrag „Ich verwalte diesen Verein“ | Plattform-Admins bzw. Owner und Vereins-Admins |
| Entscheidung darüber, Vergabe einer Rolle | betroffene Person |
| Ernennung zum Mannschaftsführer | betroffene Person |
| Termin neu, geändert oder abgesagt; neue Umfrage | Kader und eingeladene Aushelfer |
| Erinnerung 2 Tage vor dem Termin | alle ohne Antwort |
| Neue Chatnachricht (nur Push, nicht ins Postfach) | wer mitlesen darf und nicht stummgeschaltet hat; höchstens eine Meldung in 10 Minuten je Person, solange sie nicht liest |
| Gemeldete Chatnachricht | Owner und Vereins-Admins |

Kaderänderungen lösen nichts aus. Wer selbst handelt, bekommt keine Nachricht.

### Termine (Schritt 2)
- **Angaben:** Art (Ligaspiel, Training, Sonstiges), Datum, Beginn, Ort (Vereinsspielort oder freie Adresse); optional Ende, Gegner, Treffpunkt mit Uhrzeit, Notiz und benötigte Spielerzahl.
- **Antworten:** Ja, Nein oder Vielleicht, bis zum Beginn änderbar. Als zugesagt zählt nur „Ja“, Aushelfer zählen mit.
- **Änderung:** Ändern sich Datum, Beginn oder Ort, werden alle Antworten zurückgesetzt und neu abgefragt. Andere Änderungen lassen sie stehen.
- **Absage:** Der Termin bleibt als „abgesagt“ sichtbar. Löschen geht nur, solange niemand geantwortet hat.
- **Duplizieren** statt Serienterminen.
- **Zeitzone:** Uhrzeiten gelten am Spielort und werden wie bei „Platz mieten“ mit Zeitzone gespeichert.

### Terminumfragen (Schritt 2)
- Titel, Art und 2 bis 10 Vorschläge mit Datum und Beginn. Jede Person kreuzt je Vorschlag „passt“ oder „passt nicht“ an.
- Der Mannschaftsführer wählt einen Vorschlag und macht daraus mit einem Klick einen Termin. Wer „passt“ angekreuzt hatte, ist dort schon mit „Ja“ eingetragen und kann das ändern. Die Umfrage ist damit geschlossen.

### Aushelfer (Schritt 2)
Der Mannschaftsführer lädt Mitglieder anderer Mannschaften oder ohne Mannschaft zu einem Termin ein. Sie sehen Termin und Antworten, aber weder Chat noch andere Termine. Ihre Mannschaft bleibt unverändert.

### Chat (Schritt 2)
- Beim Einschalten bestätigt der Mannschaftsführer, dass bei Minderjährigen die Eltern einverstanden sind. Ausschalten sperrt den Chat für alle; die Nachrichten laufen normal ab.
- Wer neu in die Mannschaft kommt, sieht den bisherigen Verlauf. Darauf weist die App im Chat hin.
- Neue Termine und Umfragen erscheinen automatisch als Eintrag mit Link.
- Gelöschte Nachrichten werden durch „Nachricht gelöscht“ ersetzt, der Text ist dann auch in der Datenbank weg.
- **Melden:** Owner und Vereins-Admins erhalten eine Kopie der einen Nachricht mit Verfasser und Zeit, nicht den übrigen Chat. Sie können die Nachricht löschen, die Meldung verwerfen oder sie an die Plattform weiterleiten. Die Kopie wird mit der Entscheidung gelöscht, spätestens nach 90 Tagen.
- Text wird nie als HTML ausgegeben. Links sind nur `http` und `https`.

### Kalender-Abo (Schritt 2)
Ein geheimer, erneuerbarer Link je Person, aufgebaut wie `rental_calendar_feeds`. Enthalten sind die Termine der eigenen Mannschaften und Einladungen als Aushelfer, ohne abgesagte und ohne solche, bei denen die Person „Nein“ gesagt hat. Die Berechtigung wird bei jedem Abruf geprüft.

### CSV-Import
Spalten: Vorname, Nachname, Lizenznummer, Mannschaft; UTF-8, Trennzeichen Komma oder Semikolon. Vorhandene Bausteine des Meldelisten-Imports (`src/lib/registration-csv-import.js`) werden genutzt.

- Eine Vorschau zeigt je Zeile „neu“, „vorhanden, wird übersprungen“ oder den Fehler.
- Als vorhanden gilt eine Person mit gleicher Lizenznummer oder gleichem Vor- und Nachnamen (ohne Groß- und Kleinschreibung).
- Fehlende Mannschaften werden angelegt. Vorhandene Mitglieder werden nie geändert, umgesetzt oder gelöscht.
- Die Obergrenzen gelten für den ganzen Import: Passt er nicht, wird nichts geschrieben.

## Datenmodell

Neue Migrationen mit der nächsten freien Nummer, kein Rebuild bestehender Tabellen. Zu Schritt 2 gehören `club_teams.chat_enabled`, `club_privacy_confirmations.team_id` und alle Tabellen ab `club_team_events`; sie werden erst dann angelegt.

| Tabelle | Felder | Hinweise |
| - | - | - |
| `club_editors` (vorhanden) | neu `role` (`admin`, `editor`), Vorgabe `editor`; `can_tournaments` und `can_members`, Vorgabe 0; `can_places`, Vorgabe 1 | nur `ADD COLUMN`; die Vorgaben erhalten die Rechte bestehender Bearbeiter. Neue Bearbeiter schreibt der Worker immer mit ausdrücklichen Werten. |
| `tournament_clubs` | `tournament_id` (Primärschlüssel), `club_id`, `assigned_by`, `assigned_at` | höchstens ein Verein je Turnier; CASCADE über beide; Index auf `club_id`; eigene Tabelle statt Spalte an `tournaments` (D1-Limit) |
| `club_teams` | `id`, `club_id`, `name`, `position`, `chat_enabled` (Vorgabe 0), `created_at`, `updated_at` | Name je Verein eindeutig; CASCADE über `club_id` |
| `club_members` | `id`, `club_id`, `user_id`, `first_name`, `last_name`, `license_nr`, `team_id`, `created_at`, `updated_at` | CASCADE über `club_id` und `user_id`; `team_id` mit SET NULL; eindeutig je (`club_id`, `user_id`) |
| `club_team_leaders` | `team_id`, `member_id`, `role` (`leader`, `deputy`) | CASCADE über beide; höchstens ein `leader` und ein `deputy` je Mannschaft |
| `club_membership_requests` | `id`, `club_id`, `user_id`, `direction` (`request`, `invite`), `member_id`, `created_by`, `created_at`, `declined_at` | offene Vorgänge, nach der Entscheidung gelöscht (Ausnahme: abgelehnte Einladung, 30 Tage); einer je (`club_id`, `user_id`) |
| `club_claims` | `id`, `club_id`, `user_id`, `reason`, `created_at` | ersetzt die ungenutzte `club_editor_requests`; diese bleibt stehen |
| `club_privacy_confirmations` | `id`, `club_id`, `team_id`, `user_id`, `kind` (`members`, `import`, `chat`), `confirmed_at` | Nachweis der Bestätigungen; `team_id` nur beim Chat |
| `club_team_events` | `id`, `team_id`, `kind`, `date`, `start_time`, `end_time`, `timezone`, `start_utc`, `boule_place_id`, `location`, `opponent`, `meeting_point`, `meeting_time`, `note`, `needed_players`, `status`, `reminded_at`, `created_by`, `created_at`, `updated_at` | CASCADE über `team_id`; `boule_place_id` und `created_by` mit SET NULL |
| `club_event_responses` | `event_id`, `member_id`, `answer` (`yes`, `no`, `maybe`, leer), `is_guest`, `answered_by`, `updated_at` | eine Zeile je Termin und Mitglied; leere Antwort nur bei eingeladenen Aushelfern |
| `club_team_polls`, `club_poll_options`, `club_poll_votes` | Umfrage, Vorschläge, Stimme je Vorschlag und Mitglied | CASCADE; die Umfrage verweist auf den daraus entstandenen Termin |
| `club_chat_messages` | `id`, `team_id`, `user_id`, `body`, `event_id`, `poll_id`, `created_at`, `deleted_at` | Index (`team_id`, `created_at`); CASCADE über `team_id` und `user_id`; Hinweise auf Termine ohne `user_id` |
| `club_chat_states` | `team_id`, `user_id`, `last_read_at`, `last_push_at`, `muted` | für „neu“-Markierung, Push-Abstand, Stummschalten |
| `club_chat_reports` | `id`, `club_id`, `message_id`, `body_copy`, `author_id`, `reported_by`, `forwarded_at`, `created_at` | CASCADE über `club_id` |
| `club_calendar_feeds` | wie `rental_calendar_feeds` | ein Link je Person |

- `team_id` direkt am Mitglied stellt „höchstens eine Mannschaft“ durch die Struktur sicher.
- Dass Mannschaft und Mitglied zum selben Verein gehören, prüft die Datenbank per Trigger, wie `TRG_SM_EIGENER_VEREIN` am Desktop.
- Kaderaufnahme durch Mannschaftsführer schreibt nur bei `team_id IS NULL`, damit zwei gleichzeitige Zugriffe sich nicht überschreiben. Obergrenzen werden im selben Schreibvorgang geprüft.

## Endpunkte

Termine, Umfragen, Chat, WebSocket und Kalender-Abo gehören zu Schritt 2.

| Endpunkt | Zweck |
| - | - |
| `GET /api/my-clubs` | eigene Vereine mit Rolle und Mannschaft, offene Einladungen und Anträge |
| `GET /api/clubs/:id/members`, `POST`, `PUT …/:memberId`, `DELETE …/:memberId` | Mitglieder; Entfernen des eigenen Mitglieds ist der Austritt |
| `POST /api/clubs/:id/members/import` | CSV-Import, mit Prüflauf für die Vorschau |
| `POST /api/clubs/:id/membership-requests`, `POST …/:requestId/decision`, `DELETE …/:requestId` | Antrag und Einladung stellen, entscheiden, zurückziehen |
| `GET /api/clubs/:id/teams`, `POST`, `PUT …/:teamId`, `DELETE …/:teamId` | Mannschaften, Reihenfolge, Mannschaftsführer |
| `PUT` und `DELETE /api/clubs/:id/teams/:teamId/players/:memberId` | Kader |
| `GET /api/teams/:teamId/events`, `POST`, `PUT …/:eventId`, `DELETE …/:eventId`, `POST …/:eventId/cancel` | Termine |
| `PUT /api/teams/:teamId/events/:eventId/responses/:memberId` | eigene Antwort oder Antwort für andere |
| `PUT` und `DELETE /api/teams/:teamId/events/:eventId/guests/:memberId` | Aushelfer |
| `POST /api/teams/:teamId/polls`, `PUT …/:pollId/votes`, `POST …/:pollId/close` | Umfrage, Stimmen, Termin daraus machen |
| `GET /api/teams/:teamId/chat?before=…`, `POST`, `DELETE …/:messageId`, `POST …/:messageId/report` | Chat, je Abruf 50 Nachrichten |
| `PUT /api/teams/:teamId/chat/settings`, `PUT …/chat/state` | ein- und ausschalten; gelesen, stumm |
| `GET /api/teams/:teamId/live` | WebSocket der Mannschaftsseite |
| `GET /api/clubs/:id/chat-reports`, `POST …/:reportId/decision` | gemeldete Nachrichten |
| `/api/me/team-calendar`, `/api/team-calendar/:token.ics` | Kalender-Abo |
| `POST /api/clubs/:id/claims`, `POST …/:claimId/decision` | Antrag „Ich verwalte diesen Verein“ |
| `/api/clubs/:id/editors` (vorhanden), neu `PUT …/:userId` | zusätzlich mit Rolle und Rechten |
| `PUT` und `DELETE /api/tournaments/:id/club` | Turnier dem Verein zuordnen oder lösen |
| `GET /api/clubs/:id/tournaments` | zugeordnete Turniere |

- Antworten enthalten nur Felder, die die Rolle sehen darf. Die Oberfläche blendet nichts aus, was sie nicht bekommen soll.
- Turnierrechte prüft weiterhin nur `canManageTournament`; der Vereinszugriff kommt dort hinzu, nicht an einzelnen Endpunkten. Auch die Liste der verwalteten Turniere muss ihn kennen. Die anonyme, gecachte Turnierliste bekommt keine zusätzliche Abfrage.
- Keine E-Mail-Adressen in den Antworten und keine Suche per E-Mail, die verrät, ob ein Konto existiert.
- Geladen wird beim Öffnen und nach Aktionen, ohne Polling. Nur die Mannschaftsseite aktualisiert sich über den WebSocket. Die öffentliche, edge-gecachte Vereinsliste bleibt unverändert.

## Echtzeit und Kosten (Schritt 2)

- **Durable Object je Mannschaft** nach dem Muster von `TournamentLiveHub` (WebSockets im Ruhezustand), als eigene Klasse mit eigenem Migrations-Tag. Gespeichert wird in D1, das Objekt verteilt nur.
- Eine neue Nachricht wird den offenen Geräten direkt mitgeschickt und löst keinen Abruf je Gerät aus. Das schont das Limit von 100.000 Anfragen am Tag (Free-Plan). Beim Wiederverbinden holt die Seite nur Nachrichten nach der letzten bekannten.
- **Zugriff:** Der Worker prüft beim Verbinden. Verliert jemand den Zugang, beendet er dessen offene Verbindungen im selben Vorgang.
- **Push** läuft über die vorhandene Queue, nicht in der Anfrage des Absenders.
- **Schutz vor Überlast:** höchstens 20 Nachrichten je Minute und Konto, höchstens 100 kommende Termine und 10 offene Umfragen je Mannschaft.
- Erinnerungen und Löschfristen laufen in den vorhandenen Cron-Läufen, über Indizes auf `start_utc` und `created_at`.
- Vor der Veröffentlichung wird gemessen: CPU beim Senden (Ziel höchstens 5 ms) und gelesene sowie geschriebene D1-Zeilen je Nachricht.

## Datenschutz

- Beim ersten Anlegen eines Mitglieds ohne Konto und bei jedem Import bestätigt die handelnde Person per Häkchen, dass die Betroffenen informiert sind und bei Kindern die Eltern einverstanden sind.
- Die Datenschutzerklärung erhält Abschnitte zu Vereinsmitgliedern, Terminen und Chat: welche Daten, wer sie sieht, wann sie gelöscht werden.
- Der Chat ist nicht Ende-zu-Ende-verschlüsselt. Die Datenschutzerklärung sagt das offen, auch dass der Betreiber technisch Zugriff auf die Datenbank hat.
- Kadernamen, auch von Kindern, sehen alle bestätigten Mitglieder des Vereins, sonst niemand.
- **Offen:** Ob Bestätigung und Text rechtlich genügen, ob der Chat mit Minderjährigen so zulässig ist, welche Pflichten beim Melden rechtswidriger Inhalte gelten und ob mit den Vereinen eine Vereinbarung zur Auftragsverarbeitung nötig ist, muss vor der Veröffentlichung fachlich geprüft werden.

## Beim Schreiben ergänzte Details

Diese Punkte folgen aus den Entscheidungen, wurden aber nicht einzeln besprochen:

1. Owner, Admins und Bearbeiter müssen nicht Mitglied des Vereins sein.
2. Beantragen kann man die Mitgliedschaft nur bei veröffentlichten Vereinen.
3. Nach dem Austritt aus dem Hauptverein rückt eine andere bestätigte Mitgliedschaft nach. Gibt es keine, bleibt der Vereinsname ohne „bestätigt“ im Profil stehen.
4. Wer sich um einen Verein mit echtem Owner bewirbt und noch nicht vertrauenswürdig ist, muss zuerst die Freischaltung beantragen. Ein Verein kann dieses Merkmal nicht vergeben.
5. Ein Vereins-Admin kann andere Admins ernennen und entfernen, aber nicht den Owner. Den Owner wechselt wie heute nur ein Plattform-Admin.
6. Lehnt eine Person eine Einladung ab, kann derselbe Verein sie 30 Tage lang nicht erneut einladen. Dafür bleibt die Ablehnung so lange gespeichert (`declined_at` in `club_membership_requests`).
7. Ändern sich Datum, Beginn oder Ort eines Termins, müssen alle neu antworten.
8. Wer in einer Umfrage „passt“ angekreuzt hat, ist beim daraus gemachten Termin schon mit „Ja“ eingetragen.
9. Nach dem Austritt bleiben die Chatnachrichten bis zum Ablauf der 90 Tage stehen. Nur die Kontolöschung entfernt sie sofort.
10. Plattform-Admins lesen keine Chats, obwohl sie sonst alle Rechte haben.
11. Owner und Admins können sich selbst in den Kader aufnehmen und dann mitlesen. Das ist für die Mannschaft im Kader sichtbar.
12. Obergrenzen für Nachrichten, Termine und Umfragen (siehe „Echtzeit und Kosten“).
13. Das Recht „Plätze und Vermietung“ schließt die Vereinsdaten ein, weil Bearbeiter sie heute schon pflegen.
14. Vereins-Verwalter bekommen bei zugeordneten Turnieren keine Postfach-Meldungen über Anmeldungen. Die gehen wie bisher an Besitzer und einzelne Mitverwalter.
15. Verlässt der Turnierbesitzer den Verein oder verliert er dort das Recht „Turniere“, bleibt die Zuordnung bestehen, bis sie jemand aufhebt.
16. Vereins-Verwalter dürfen zugeordnete Turniere nicht löschen. Einzelne Mitverwalter dürfen es heute und behalten das; das Löschen braucht deshalb eine eigene Prüfung neben `canManageTournament`.

## Etappen

Alles auf `master` des Online-Repos, je Etappe mit Tests. Veröffentlicht wird nur auf Anweisung: Schritt 1, wenn seine vier Etappen fertig sind, Schritt 2 und Schritt 3 danach jeweils gesondert.

**Schritt 1**
1. **Bereich, Rollen und zentrale Rechte:** `/mein-verein`, Umzug von „Meine Vereine“ und „Anleitung“, Rolle Admin, die drei Rechte der Bearbeiter, Turniere dem Verein zuordnen, Antrag „Ich verwalte diesen Verein“, Nachfolge bei Kontolöschung.
2. **Mitglieder:** Anlegen, Antrag, Einladung, Verknüpfung, Hauptverein, Austritt, Datenschutzerklärung.
3. **Mannschaften:** Verwaltung, Mannschaftsführer, Mannschaftsseite, Kader.
4. **CSV-Import.**

**Schritt 2**
5. **Termine:** Termine, Antworten, Umfragen, Aushelfer, Erinnerung, Kalender-Abo, Datenschutzerklärung.
6. **Chat:** Durable Object, Nachrichten, Push, Stummschalten, Moderation, Löschfristen, Datenschutzerklärung.

Wichtige Prüfungen: jede Zelle der Rechtetabelle am Server, unveränderte Rechte bestehender Bearbeiter und Mitverwalter nach der Migration, Bearbeiter ohne das jeweilige Recht (auch bei Mails, Benachrichtigungen und Kalender-Abo der Vermietung), kein Turnierzugriff allein über den Veranstalternamen, fremde Vereins-, Mitglieds- und Mannschafts-IDs, Lizenznummern je Rolle, Obergrenzen, gleichzeitige Kaderaufnahme, Chatzugang nach Kaderwechsel (auch bei offener Verbindung), Aushelfer ohne Zugriff auf Chat und andere Termine, Löschfristen, Zeitumstellung, Kontolöschung mit und ohne Vereins-Admin, Entzug von „vertrauenswürdig“.

## Schritt 3: Training und PTM Desktop

Kommt nach Schritt 2. Noch nicht entschieden, nur die Richtung aus Issue #49 und #47; Etappen folgen nach der Klärung.

- Grundlage ist ein Termin der Art „Training“: Die Zusagen sind die Anwesenden. Der Mannschaftsführer stellt daraus am Handy Formationen zusammen und wählt Wunschgegner.
- PTM Desktop holt diese Angaben ins Blatt „Teilnehmer“. Das ersetzt den Weg über die Spielführer-Dateien, ohne ihn abzuschaffen. Ausgelost wird weiter am Desktop.
- PTM Desktop übernimmt Mitglieder und Mannschaften in die Spieler-DB, zugeordnet über die Online-ID.

Zu klären sind dann:

- **Erstabgleich:** Zuordnung vorhandener Spieler der Spieler-DB zu den Online-IDs.
- **Namensgleiche Mitglieder:** Die Spieler-DB verlangt je Verein eindeutige Vor- und Nachnamen (`UQ_SPIELER_NAME_VEREIN`), online sind zwei gleichnamige Mitglieder mit Konto möglich.
- **Gelöschte Mitglieder:** Was am Desktop mit ihnen geschieht.
- **Lieblingsbahnen:** Wo sie künftig gepflegt werden.
