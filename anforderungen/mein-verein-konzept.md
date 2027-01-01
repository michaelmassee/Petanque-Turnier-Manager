# Konzept: Bereich „Mein Verein“ (E-63)

Stand 2027-01-01. Anlass ist [Issue #49](https://github.com/michaelmassee/Petanque-Turnier-Manager/issues/49). Grundlage sind E-61 und E-62 in [turnieranmeldung-ptmonline.md](turnieranmeldung-ptmonline.md) sowie das Training am Desktop ([18_Training.md](../turniersysteme/18_Training.md)). Umgesetzt sind die Etappen 1.1 bis 1.10, also Schritt 1 (2026-12-25, noch nicht veröffentlicht), siehe „Etappen“.

## Ziel

PTM Online bekommt einen Hauptbereich „Mein Verein“ neben Turnieren, Boule-Plätzen usw. Ein Verein verwaltet dort seine Mitglieder und Ligamannschaften selbst, jeder Mannschaftsführer seine eigene Mannschaft. Der Bereich ist zugleich die zentrale Stelle für die Rechte des Vereins an Turnieren, Bouleplätzen und Vermietung, die heute getrennt vergeben werden.

- **Schritt 1:** Rollen und zentrale Rechte, Mitglieder, Ligamannschaften, Mannschaftsseite mit Kader.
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
| 5 | Wie wird man Vereins-Admin? | Antrag „Vereinsverwaltung beantragen“ mit Begründung. Gehört der Verein einem Plattform-Admin, entscheidet die Plattform; mit der Zusage wird das Konto Owner und vertrauenswürdig. Hat der Verein einen echten Owner, entscheiden er und die Vereins-Admins. |
| 6 | Vertrauenswürdige Konten (E-62) | Pflicht für Owner, Admins und Bearbeiter, nicht für Mannschaftsführer und Mitglieder. |
| 7 | Bestehende Bearbeiter | Bleiben Bearbeiter mit dem Recht „Plätze und Vermietung“, werden nicht Admin. |
| 8 | Wer kann Mitglied sein? | Nur bestehende Nutzer mit Konto. Personen ohne Konto kann der Verein nicht erfassen. |
| 9 | Konto und Verein verbinden | Nur mit Zustimmung beider Seiten: Antrag der Person oder Einladung durch den Verein. |
| 10 | Bestehende Profile mit Verein | Werden nicht automatisch Mitglied. „Mein Verein“ schlägt den Profilverein zum Beantragen vor. |
| 11 | Mehrere Vereine je Person | Erlaubt, einer ist der Hauptverein. |
| 12 | Mannschaften je Mitglied | Höchstens eine je Verein, wie in der Spieler-DB. |
| 13 | Mitgliedsfelder | Keine eigenen Personendaten. Name und Lizenznummer kommen aus dem Profil. Keine Kontakt- und Geburtsdaten. |
| 14 | Mannschaftsfelder | Name (je Verein eindeutig), Reihenfolge, Mannschaftsführer, optional Stellvertreter mit gleichen Rechten. |
| 15 | Mannschaftsführer | Muss Mitglied sein, aber nicht im Kader stehen. Darf mehrere Mannschaften führen. |
| 16 | Kader | Der Mannschaftsführer wählt nur unter Mitgliedern ohne Mannschaft. Umsetzen dürfen nur Admin und Bearbeiter. |
| 17 | Austritt | Mitglied und Kaderplatz werden gelöscht, ohne Historie. |
| 18 | Benachrichtigungen | Nur Postfach und Push, keine E-Mail. |
| 19 | Obergrenzen je Verein | 500 Mitglieder, 30 Mannschaften, 50 offene Einladungen. |
| 20 | CSV-Import | Entfällt, weil Mitglieder nur bestehende Nutzer sein können und zustimmen müssen. |
| 21 | Master | PTM Online für Mitglieder mit Konto und ihre Mannschaften, jeweils mit fester Online-ID. Spieler ohne Konto bleiben in der Spieler-DB am Desktop. |
| 22 | Terminabsprache | Beides: feste Termine mit Ja, Nein oder Vielleicht und Terminumfragen mit mehreren Vorschlägen. |
| 23 | Wer legt Termine und Umfragen an? | Mannschaftsführer, Stellvertreter, Owner, Admins und Bearbeiter. Spieler antworten nur. |
| 24 | Antwort für andere eintragen | Entfällt. Jeder antwortet selbst, weil alle Mitglieder ein Konto haben. |
| 25 | Aushelfer | Einzelne Vereinsmitglieder können für einen Termin eingeladen werden. Sie sehen nur diesen Termin. |
| 26 | Wer liest den Chat? | Nur Kader, Mannschaftsführer und Stellvertreter. Owner, Admins und Bearbeiter lesen nicht automatisch mit. |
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

| Aktion | Owner | Admin | Bearbeiter | Mannschaftsführer | Mitglied |
| - | - | - | - | - | - |
| Verein löschen | ja | – | – | – | – |
| Verein übergeben | ja | – | – | – | – |
| Rollen vergeben | ja | ja | – | – | – |
| Vereinsdaten, Spielorte und Vermietung pflegen | ja | ja | Recht „Plätze und Vermietung“ | – | – |
| Dem Verein zugeordnete Turniere verwalten | ja | ja | Recht „Turniere“ | – | – |
| Mitglieder einladen und entfernen; Anträge entscheiden | ja | ja | M | – | – |
| Mannschaften anlegen, umbenennen, sortieren, löschen | ja | ja | M | – | – |
| Mannschaftsführer bestimmen, Spieler umsetzen | ja | ja | M | – | – |
| Kader pflegen | ja | ja | M | eigene Mannschaft | – |
| Alle Mitgliedernamen sehen | ja | ja | M | ja | – |
| Lizenznummern sehen | alle | alle | M: alle | eigener Kader | – |
| Mannschaften mit Kadernamen sehen | ja | ja | ja | ja | ja |
| Termine und Umfragen anlegen, ändern, absagen | ja | ja | M | eigene Mannschaft | – |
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
| Mitglieder | Liste mit Suche, Einladen, Anträge | Owner, Admin, Bearbeiter mit „Mitglieder und Mannschaften“ |
| Mannschaften | Alle Mannschaften; je Mannschaft eine eigene Seite mit Termine, Chat und Kader | alle Mitglieder und Verwalter |
| Turniere | Dem Verein zugeordnete Turniere mit Sprung in die Turnierverwaltung | Owner, Admin, Bearbeiter mit „Turniere“ |
| Verwaltung | Vereinsdaten, Spielorte, Vermietung; Rollen und Rechte; Verein löschen | Owner, Admin, Bearbeiter mit „Plätze und Vermietung“ (Rollen und Rechte nur Owner und Admin) |

**Mannschaftsseite** (eigene Adresse, damit Push-Meldungen direkt dorthin führen). In Schritt 1 enthält sie nur den Kader, Termine und Chat kommen mit Schritt 2:

- **Termine:** kommende zuerst, je Termin eigene Antwort als Knöpfe und der Stand „5 von 6 zugesagt“; darunter offene Umfragen, vergangene Termine eingeklappt.
- **Chat:** nur sichtbar, wenn er eingeschaltet ist und die Person mitlesen darf.
- **Kader:** Spieler, Mannschaftsführer, Stellvertreter.

Die Übersicht zeigt die nächsten eigenen Termine aller Mannschaften und alle ohne eigene Antwort.

- **Noch kein Verein:** Vorschlag aus dem Profil, Vereinssuche mit „Mitgliedschaft beantragen“, offene Einladungen. „Vereinsverwaltung beantragen“ und „Organisation anlegen“ (nur für vertrauenswürdige Konten) stehen im Hamburger-Menü des Bereichs (Entscheidung 2026-12-24).
- **Mannschaftsführer** landen beim Öffnen direkt auf ihrer Mannschaft, wenn sie nur eine führen und keine Verwalterrolle haben.
- Es gelten die Projektregeln: `Button` mit `loading`, `Feedback`, alle Texte über `t()` in allen sechs Sprachdateien, nutzbar auf Handy, Tablet und Desktop.

## Abläufe

### Mitgliedschaft
1. **Antrag:** Die Person wählt einen veröffentlichten Verein mit eigenem Owner. Admins und Bearbeiter bestätigen oder lehnen ab.
2. **Einladung:** Der Verein sucht die Person über die Benutzersuche (ohne E-Mail-Anzeige). Die Person nimmt im Postfach oder in „Mein Verein“ an.
3. Vor der Zustimmung steht im Dialog, was der Verein sieht: Name und Lizenznummer aus dem Profil.
4. Treffen Antrag und Einladung aufeinander, gilt das als beidseitige Zustimmung.

Wer noch kein Konto hat, kann nicht eingeladen oder eingetragen werden, sondern registriert sich und stellt einen Antrag.

### Name und Lizenznummer
Beide kommen immer aus dem Profil. Der Verein kann sie weder ändern noch ergänzen.

### Hauptverein
Die erste bestätigte Mitgliedschaft wird Hauptverein und ins Profil übernommen (`users.club_id`, `users.club`). Bei mehreren wählt die Person im Profil. Freitext ohne Mitgliedschaft bleibt möglich, dann ohne Zeichen „bestätigt“. Das Zeichen wird aus der Mitgliedschaft abgeleitet und nicht gespeichert.

### Austritt und Löschung

| Ereignis | Folge |
| - | - |
| Mitglied tritt aus oder wird entfernt | Mitglied, Kaderplatz, Amt als Mannschaftsführer und Terminantworten werden gelöscht. Der Chatzugang endet sofort, die eigenen Nachrichten bleiben bis zum Ablauf der 90 Tage. |
| Owner, Vereins-Admin oder Bearbeiter beendet die eigene Mitgliedschaft | Dieselben Folgen wie beim Austritt, die Verwaltungsrolle mit allen Rechten bleibt aber. Die Aktion heißt dort deshalb „Mitgliedschaft beenden“ statt „Austreten“. |
| Spieler verlässt oder wechselt die Mannschaft | Der Zugang zu Chat und Terminen endet sofort. Antworten zu künftigen Terminen der alten Mannschaft werden gelöscht. |
| Konto wird gelöscht | Wie beim Austritt, zusätzlich verschwinden alle Chatnachrichten der Person. |
| Mannschaft wird gelöscht | Termine, Umfragen und Chat verschwinden mit. Die Spieler bleiben Mitglieder ohne Mannschaft. |
| Owner löscht sein Konto | Der Verein geht an den dienstältesten vertrauenswürdigen Vereins-Admin, ohne einen solchen an einen Plattform-Admin. Gilt für Selbst- und Admin-Löschung. |
| Verein wird gelöscht | Mitglieder, Mannschaften samt Terminen und Chats, Anträge und Einladungen verschwinden mit. Spielorte bleiben wie heute erhalten. Zugeordnete Turniere bleiben bei ihrem Besitzer, nur die Zuordnung entfällt. |

### Benachrichtigungen

| Ereignis | Empfänger |
| - | - |
| Mitgliedsantrag | Owner, Admins, Bearbeiter mit „Mitglieder und Mannschaften“ |
| Einladung | eingeladene Person |
| Entscheidung über Mitgliedsantrag | antragstellende Person |
| Antrag „Vereinsverwaltung beantragen“ | Plattform-Admins bzw. Owner und Vereins-Admins |
| Entscheidung darüber, Vergabe einer Rolle | betroffene Person |
| Ernennung zum Mannschaftsführer | betroffene Person |
| Termin neu, geändert oder abgesagt; neue Umfrage | Kader, Mannschaftsführer und Stellvertreter (auch ohne Kaderplatz); bei Terminen auch eingeladene Aushelfer |
| Erinnerung 2 Tage vor dem Termin | alle ohne Antwort |
| Neue Chatnachricht (nur Push, nicht ins Postfach) | wer mitlesen darf und nicht stummgeschaltet hat; höchstens eine Meldung in 10 Minuten je Person, solange sie nicht liest |
| Gemeldete Chatnachricht | Owner und Vereins-Admins |

Kaderänderungen lösen nichts aus. Wer selbst handelt, bekommt keine Nachricht.

### Termine (Schritt 2)
- **Angaben:** Art (Ligaspiel, Training, Sonstiges), Datum, Beginn, Ort (Vereinsspielort oder freie Adresse); optional Ende, Gegner, Treffpunkt mit Uhrzeit, Notiz und benötigte Spielerzahl.
- **Antworten:** Ja, Nein oder Vielleicht, bis zum Beginn änderbar. Als zugesagt zählt nur „Ja“, Aushelfer zählen mit.
- **Änderung:** Ändern sich Datum, Beginn oder Ort, werden alle Antworten zurückgesetzt und neu abgefragt. Andere Änderungen lassen sie stehen.
- **Terminversion:** Jeder Termin hat einen Zähler, der nur bei Änderung von Datum, Beginn oder Ort steigt, im selben Vorgang wie das Zurücksetzen. Die Antwort schickt die angezeigte Version mit. Ist sie veraltet, lehnt der Schreibvorgang selbst die Antwort mit 409 ab; die App zeigt den geänderten Termin und fragt neu. So bestätigt ein „Ja“ zum Dienstag nie den auf Mittwoch verschobenen Termin.
- **Mannschaftsführer und Stellvertreter ohne Kaderplatz** bekommen Meldungen und Kalendereinträge wie der Kader und dürfen antworten. Im Stand „5 von 6 zugesagt“ zählen sie nur mit, wenn sie „Ja“ gesagt haben.
- **Neu im Kader:** Kommende Termine erscheinen als unbeantwortet.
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
Ein geheimer, erneuerbarer Link je Person, aufgebaut wie `rental_calendar_feeds`. Enthalten sind die Termine der eigenen Mannschaften (auch der geführten ohne eigenen Kaderplatz) und Einladungen als Aushelfer, ohne abgesagte und ohne solche, bei denen die Person „Nein“ gesagt hat. Die Berechtigung wird bei jedem Abruf geprüft.

## Datenmodell

Neue Migrationen mit der nächsten freien Nummer, kein Rebuild bestehender Tabellen. Zu Schritt 2 gehören `club_teams.chat_enabled`, `club_privacy_confirmations` und alle Tabellen ab `club_team_events`; sie werden erst dann angelegt.

| Tabelle | Felder | Hinweise |
| - | - | - |
| `club_editors` (vorhanden) | neu `role` (`admin`, `editor`), Vorgabe `editor`; `can_tournaments` und `can_members`, Vorgabe 0; `can_places`, Vorgabe 1 | nur `ADD COLUMN`; die Vorgaben erhalten die Rechte bestehender Bearbeiter. Neue Bearbeiter schreibt der Worker immer mit ausdrücklichen Werten. |
| `tournament_clubs` | `tournament_id` (Primärschlüssel), `club_id`, `assigned_by`, `assigned_at` | höchstens ein Verein je Turnier; CASCADE über beide; Index auf `club_id`; eigene Tabelle statt Spalte an `tournaments` (D1-Limit) |
| `club_teams` | `id`, `club_id`, `name`, `position`, `chat_enabled` (Vorgabe 0), `created_at`, `updated_at` | Name je Verein eindeutig; CASCADE über `club_id` |
| `club_members` | `id`, `club_id`, `user_id` (Pflicht), `team_id`, `created_at`, `updated_at` | CASCADE über `club_id` und `user_id`; `team_id` mit SET NULL; eindeutig je (`club_id`, `user_id`) |
| `club_team_leaders` | `team_id`, `member_id`, `role` (`leader`, `deputy`) | CASCADE über beide; höchstens ein `leader` und ein `deputy` je Mannschaft |
| `club_membership_requests` | `id`, `club_id`, `user_id`, `direction` (`request`, `invite`), `created_by`, `created_at`, `declined_at` | offene Vorgänge, nach der Entscheidung gelöscht (Ausnahme: abgelehnte Einladung, 30 Tage); einer je (`club_id`, `user_id`) |
| `club_claims` | `id`, `club_id`, `user_id`, `reason`, `created_at`, `declined_at` | einer je (`club_id`, `user_id`); nach der Zusage gelöscht, nach einer Ablehnung ohne Begründung noch 7 Tage; ersetzt die ungenutzte `club_editor_requests`, diese bleibt stehen |
| `club_privacy_confirmations` | `id`, `club_id`, `team_id`, `user_id`, `confirmed_at` | Schritt 2: Nachweis der Bestätigung beim Einschalten des Chats |
| `club_team_events` | `id`, `team_id`, `kind`, `date`, `start_time`, `end_time`, `timezone`, `start_utc`, `boule_place_id`, `location`, `opponent`, `meeting_point`, `meeting_time`, `note`, `needed_players`, `status`, `answer_version` (Vorgabe 1), `reminded_at`, `created_by`, `created_at`, `updated_at` | CASCADE über `team_id`; `boule_place_id` und `created_by` mit SET NULL |
| `club_event_responses` | `event_id`, `member_id`, `answer` (`yes`, `no`, `maybe`, leer), `is_guest`, `updated_at` | eine Zeile je Termin und Mitglied; leere Antwort nur bei eingeladenen Aushelfern |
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
| `GET /api/clubs/:id/members`, `DELETE …/:memberId` | Mitglieder; Entfernen des eigenen Mitglieds ist der Austritt |
| `POST /api/clubs/:id/membership-requests`, `POST …/:requestId/decision`, `DELETE …/:requestId` | Antrag und Einladung stellen, entscheiden, zurückziehen |
| `GET /api/clubs/:id/teams`, `POST`, `PUT …/:teamId`, `DELETE …/:teamId` | Mannschaften, Reihenfolge, Mannschaftsführer |
| `PUT` und `DELETE /api/clubs/:id/teams/:teamId/players/:memberId` | Kader |
| `GET /api/teams/:teamId/events`, `POST`, `PUT …/:eventId`, `DELETE …/:eventId`, `POST …/:eventId/cancel` | Termine |
| `PUT /api/teams/:teamId/events/:eventId/response` | eigene Antwort mit Terminversion; 409, wenn sie veraltet ist |
| `PUT` und `DELETE /api/teams/:teamId/events/:eventId/guests/:memberId` | Aushelfer |
| `POST /api/teams/:teamId/polls`, `PUT …/:pollId/votes`, `POST …/:pollId/close` | Umfrage, Stimmen, Termin daraus machen |
| `GET /api/teams/:teamId/chat?before=…`, `POST`, `DELETE …/:messageId`, `POST …/:messageId/report` | Chat, je Abruf 50 Nachrichten |
| `PUT /api/teams/:teamId/chat/settings`, `PUT …/chat/state` | ein- und ausschalten; gelesen, stumm |
| `GET /api/teams/:teamId/live` | WebSocket der Mannschaftsseite |
| `GET /api/clubs/:id/chat-reports`, `POST …/:reportId/decision` | gemeldete Nachrichten |
| `/api/me/team-calendar`, `/api/team-calendar/:token.ics` | Kalender-Abo |
| `GET` und `POST /api/clubs/:id/claims`, `DELETE …/:claimId`, `POST …/:claimId/decision`; `GET /api/admin/club-claims` | Antrag „Vereinsverwaltung beantragen“: ansehen, stellen, zurückziehen, entscheiden; Anträge der Plattform |
| `/api/clubs/:id/editors` (vorhanden), neu `PUT …/:userId` | zusätzlich mit Rolle und Rechten |
| `PUT` und `DELETE /api/tournaments/:id/club` | Turnier dem Verein zuordnen oder lösen |
| `GET /api/clubs/:id/tournaments` | zugeordnete Turniere |

- Antworten enthalten nur Felder, die die Rolle sehen darf. Die Oberfläche blendet nichts aus, was sie nicht bekommen soll.
- Turnierrechte prüft weiterhin nur `canManageTournament`; der Vereinszugriff kommt dort hinzu, nicht an einzelnen Endpunkten. Auch die Liste der verwalteten Turniere muss ihn kennen. Die anonyme, gecachte Turnierliste bekommt keine zusätzliche Abfrage.
- Keine E-Mail-Adressen in den Antworten und keine Suche per E-Mail, die verrät, ob ein Konto existiert.
- Geladen wird beim Öffnen und nach Aktionen, ohne Polling. Nur die Mannschaftsseite aktualisiert sich über den WebSocket. Die öffentliche, edge-gecachte Vereinsliste bleibt unverändert.

## Echtzeit und Kosten (Schritt 2)

- **Durable Object je Mannschaft** nach dem Muster von `TournamentLiveHub` (WebSockets im Ruhezustand), als eigene Klasse mit eigenem Migrations-Tag. Gespeichert wird in D1, das Objekt verteilt nur.
- Eine neue Nachricht wird den offenen Geräten direkt mitgeschickt und löst keinen Abruf je Gerät aus. Das schont die Monatskontingente von Workers Paid (seit 2026-12-26, vorher Free-Plan mit Tageslimits). Beim Wiederverbinden holt die Seite nur Nachrichten nach der letzten bekannten.
- **Zugriff:** Der Worker prüft beim Verbinden. Verliert jemand den Zugang, beendet er dessen offene Verbindungen im selben Vorgang.
- **Push** läuft über die vorhandene Queue, nicht in der Anfrage des Absenders.
- **Schutz vor Überlast:** höchstens 20 Nachrichten je Minute und Konto, höchstens 100 kommende Termine und 10 offene Umfragen je Mannschaft.
- Erinnerungen und Löschfristen laufen in den vorhandenen Cron-Läufen, über Indizes auf `start_utc` und `created_at`.
- Vor der Veröffentlichung wird gemessen: CPU beim Senden (Ziel höchstens 5 ms) und gelesene sowie geschriebene D1-Zeilen je Nachricht.

## Datenschutz

- Die Datenschutzerklärung erhält Abschnitte zu Vereinsmitgliedern, Terminen und Chat: welche Daten, wer sie sieht, wann sie gelöscht werden.
- Der Chat ist nicht Ende-zu-Ende-verschlüsselt. Die Datenschutzerklärung sagt das offen, auch dass der Betreiber technisch Zugriff auf die Datenbank hat.
- Namen im Kader sehen alle bestätigten Mitglieder des Vereins, sonst niemand.
- **Offen:** Ob Bestätigung und Text rechtlich genügen, ob der Chat mit Minderjährigen so zulässig ist, welche Pflichten beim Melden rechtswidriger Inhalte gelten und ob mit den Vereinen eine Vereinbarung zur Auftragsverarbeitung nötig ist, muss vor der Veröffentlichung fachlich geprüft werden.

## Beim Schreiben ergänzte Details

Diese Punkte folgen aus den Entscheidungen, wurden aber nicht einzeln besprochen:

1. Owner, Admins und Bearbeiter müssen nicht Mitglied des Vereins sein.
2. Beantragen kann man die Mitgliedschaft nur bei veröffentlichten Vereinen mit eigenem Owner (Entscheidung 2026-12-24). Gehört der Verein einem Plattform-Admin, etwa nach dem Import, prüft dort niemand Anträge. Einladen und sich als Verwalter selbst eintragen geht weiterhin.
3. Nach dem Austritt aus dem Hauptverein rückt eine andere bestätigte Mitgliedschaft nach. Gibt es keine, bleibt der Vereinsname ohne „bestätigt“ im Profil stehen.
4. Wer sich um einen Verein mit echtem Owner bewirbt und noch nicht vertrauenswürdig ist, muss zuerst die Freischaltung beantragen. Ein Verein kann dieses Merkmal nicht vergeben.
5. Ein Vereins-Admin kann andere Admins ernennen und entfernen, aber nicht den Owner. Den Owner wechselt der Owner selbst mit „Verein übergeben“ oder ein Plattform-Admin. Übergeben geht nur bei einem freigegebenen Verein und nur an einen freigeschalteten Vereins-Admin; der bisherige Owner bleibt Vereins-Admin, der neue bekommt eine Nachricht.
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

Alles auf dem Branch `mein-verein` des Online-Repos, nicht auf `master` (Entscheidung 2026-12-23). Jede Etappe ist klein, für sich lauffähig und getestet und wird einzeln committet; die nächste beginnt erst danach. Texte in allen sechs Sprachen und der passende Teil der Datenschutzerklärung gehören jeweils dazu. Veröffentlicht wird nur auf Anweisung: Schritt 1, wenn 1.1 bis 1.10 fertig sind, Schritt 2 und Schritt 3 danach jeweils gesondert.

### Schritt 1

| Etappe | Inhalt | Fertig, wenn | Baut auf |
| - | - | - | - |
| **Rechte und Bereich** | | | |
| 1.1 Rechte am Server (umgesetzt) | Rolle und drei Rechte an `club_editors`; Prüfung bei Verein, Spielorten und Vermietung samt Benachrichtigungen und Kalender-Abo; Verein löschen nur noch Owner | bestehende Bearbeiter können alles wie bisher, außer den Verein löschen; keine neue Oberfläche | – |
| 1.2 Bereich „Mein Verein“ (umgesetzt) | Menüpunkt statt „Anleitung“, diese ins Hamburger-Menü; Übersicht und Verwaltung; Umzug von „Meine Vereine“, Weiterleitung von `/vereine` | alle bisherigen Funktionen sind im neuen Bereich erreichbar | 1.1 |
| 1.3 Rollen vergeben (umgesetzt) | Admins ernennen, Rechte je Bearbeiter setzen, Nachricht an die Person | Rechte wirken sofort und nur im gewählten Verein | 1.2 |
| 1.4 Turniere zuordnen (umgesetzt) | „Vom Verein verwaltet“ im Turnier, Reiter „Turniere“, Prüfung in `canManageTournament` | Zugriff nur mit Zuordnung und Recht; Einzelrechte unverändert | 1.3 |
| 1.5 Nachfolge (umgesetzt) | Kontolöschung des Owners übergibt den Verein an den dienstältesten Vereins-Admin | Selbst- und Admin-Löschung getestet | 1.3 |
| 1.6 „Vereinsverwaltung beantragen“ (umgesetzt) | Antrag, Entscheidung durch Plattform bzw. Owner und Admins | Zusage macht zum Owner bzw. Admin oder Bearbeiter | 1.3 |
| **Mitglieder** | | | |
| 1.7 Mitglieder (umgesetzt) | Antrag, Einladung, Liste, Entfernen, Austritt, Obergrenze | beide Seiten müssen zustimmen | 1.3 |
| 1.8 Hauptverein (umgesetzt) | Auswahl im Profil, Zeichen „bestätigt“, Vorschlag aus dem Profilverein | bestehende Profile bleiben unverändert | 1.7 |
| **Mannschaften** | | | |
| 1.9 Mannschaften (umgesetzt) | Anlegen, Umbenennen, Sortieren, Löschen; Kader durch Verwalter; Mannschaftsseite mit Kader | jedes Mitglied steht in höchstens einer Mannschaft | 1.7 |
| 1.10 Mannschaftsführer (umgesetzt) | Mannschaftsführer und Stellvertreter bestimmen; sie pflegen ihren Kader selbst | kein Zugriff auf andere Mannschaften | 1.9 |

1.1 und 1.4 ändern bestehende Rechteprüfungen und sind am heikelsten. Vor beiden werden zuerst Tests geschrieben, die das heutige Verhalten festhalten.

**Stand 1.1:** Migration `0185_club_editor_rights.sql`, Tests in `worker.club-rights.test.js`. Vereins-Admins haben bereits vollen Zugriff auf Vereinsdaten, Spielorte und Vermietung; ernennen lassen sie sich erst mit 1.3, bis dahin vergibt nur der Owner Bearbeiter. „Turniere“ und „Mitglieder und Mannschaften“ sind gespeichert, wirken aber noch nicht. In „Meine Vereine“ erscheint „Löschen“ nur noch für Owner und Plattform-Admins.

**Stand 1.2:** Seite `MyClubPage.jsx` mit den Reitern Übersicht und Verwaltung, Adresse `/mein-verein/<Vereins-ID>` bzw. `…/verwaltung`. Ohne ID wird der erste Verein eingetragen, eine unbekannte ID zeigt einen Hinweis statt eines anderen Vereins. `GET /api/clubs/mine` liefert dafür Rolle und Rechte; `GET /api/my-clubs` kommt erst mit den Mitgliedern (1.7). Unabhängige Spielorte haben die eigene Seite „Meine Spielorte“ (`/meine-spielorte`) im Menü von „Boule-Plätze“. „Vermietung verwalten“ öffnet die vorhandene Verwaltung mit dem gewählten Verein. Bearbeiter sehen die Liste der Bearbeiter, vergeben kann sie nur der Owner.

**Nachtrag vor 1.3:** Neue und erneut eingereichte Vereine stehen bei Plattform-Admins als Aufgabe in der Postbox. Der Owner bekommt bei Freigabe oder Ablehnung eine Nachricht (Postfach und Push, keine E-Mail). „Mein Verein“ zeigt „Abgelehnt“ statt „In Prüfung“; ändert der Owner die Angaben, wird erneut geprüft.

**Stand 1.3:** Abschnitt „Rollen und Rechte“ in der Verwaltung, `PUT /api/clubs/:id/editors/:userId`. Owner, Vereins-Admins und Plattform-Admins vergeben, ändern und entziehen Rollen; Vereins-Admins können auch andere Admins und sich selbst entfernen. Ein Bearbeiter braucht mindestens ein Recht. Die Person bekommt bei Vergabe, Änderung und Entzug eine Nachricht (Postfach und Push), bei eigenen oder wirkungslosen Änderungen nicht. Bearbeiter mit „Plätze und Vermietung“ sehen die Liste weiterhin, ohne etwas zu ändern. „Turniere“ wirkt erst ab 1.4, „Mitglieder und Mannschaften“ erst ab 1.7.

**Stand 1.4:** Migration `0186_tournament_clubs.sql`, Abschnitt „Vom Verein verwaltet“ im Turnierformular, Reiter „Turniere“ in „Mein Verein“, Tests in `worker.club-tournaments.test.js`. Der Vereinszugriff steckt nur in `canManageTournament`, das Löschen prüft `canDeleteTournament`. Plattform-Admins können ebenfalls zuordnen, aber nur zu Vereinen, in denen der Turnierbesitzer das Recht „Turniere“ hat. Die Vereinsverwalter stehen im vorhandenen Feld `editors_json`, weil `getTournamentById` schon 100 Spalten liefert (D1-Limit, durch Tests abgesichert). Die öffentliche Turnierliste hat keine zusätzliche Abfrage. Eine Kopie übernimmt die Zuordnung nicht. Auch der Abruf über PTM Desktop (API-Schlüssel) kennt den Vereinszugriff.

**Stand 1.5:** Keine Migration, Tests in `worker.user-deletion.test.js`. Die Nachfolge läuft im selben Batch wie die Löschung, je Verein einzeln. „Dienstältester“ zählt ab der Ernennung zum Vereins-Admin: Beim Rollenwechsel werden `approved_at` und `approved_by` neu gesetzt, bei reinen Rechteänderungen nicht. Ohne vertrauenswürdigen Vereins-Admin geht der Verein bei der Selbstlöschung an den ältesten Plattform-Admin, bei der Admin-Löschung an den löschenden. Der neue Owner bekommt eine Nachricht (Postfach und Push), außer er hat selbst gelöscht. Selbst gemeldete Bouleplätze gehen wie bisher an einen Plattform-Admin.

**Stand 1.6:** Migration `0187_club_claims.sql`, Tests in `worker.club-claims.test.js` und `ClubClaims.test.jsx`. Beantragt wird in „Mein Verein“. Entschieden wird dort in der Übersicht (Owner, Vereins-Admins) oder in der Vereinsverwaltung der Plattform-Admins, die eine Aufgabe in der Postbox bekommen. Beim Umsetzen festgelegt: höchstens 3 offene Anträge je Person; nach einer Ablehnung 7 Tage Sperre wie bei der Freischaltung; nur mit bestätigter E-Mail-Adresse; eigene Anträge lassen sich zurückziehen. Sind bei einem fremden Verein weder Owner noch Vereins-Admins freigeschaltet, entscheidet die Plattform; die Person bekommt dann eine Rolle, der Owner bleibt. Wird jemand auf anderem Weg Owner oder Bearbeiter, entfällt der Antrag. Die alte, nie befüllte Admin-Liste der Bearbeiter-Anfragen samt Endpunkten ist entfernt. Der Knopf heißt seit dem 2026-12-24 „Vereinsverwaltung beantragen“ (vorher „Ich verwalte diesen Verein“), weil der Verein erst im Dialog gewählt wird und es ein Antrag ist.

**Stand 1.7:** Migration `0188_club_members.sql` (`club_members` noch ohne `team_id`, das kommt mit 1.9), Server in `club-members.js`, Tests in `worker.club-members.test.js` und `ClubMembership.test.jsx`. „Mein Verein“ lädt über `GET /api/my-clubs`; `GET /api/clubs/mine` liefert weiterhin nur verwaltete Vereine (Vermietung). Offene Anträge entscheidet der Reiter „Mitglieder“, der ihre Zahl zeigt, statt der Übersicht. Beim Umsetzen festgelegt: höchstens ein offener Mitgliedsantrag je Person (Entscheidung 2026-12-24, zuerst 5; Einladungen und das eigene Eintragen als Verwalter zählen nicht); Einladungen nur an Konten mit bestätigter E-Mail-Adresse und erst nach Freigabe des Vereins; wer Mitglieder verwaltet, trägt sich selbst ohne Antrag ein; die Lizenznummer sieht der Verein erst nach beidseitiger Zustimmung; eine abgelehnte Einladung sperrt nur den Verein, die Person kann weiterhin selbst beantragen. Entfernen und Austritt lösen keine Nachricht aus. Seit dem 2026-12-24 nehmen Vereine, die einem Plattform-Admin gehören, keine Mitgliedsanträge an (`GET /api/clubs/joinable` liefert die Auswahl).

**Stand 1.8:** Ohne Migration: Hauptverein ist `users.club_id`, „bestätigt“ ist er, wenn dort eine Mitgliedschaft besteht. Server in `club-members.js` (`mainClubSuccessionStatement`, `GET /api/me/memberships`), Oberfläche in `ProfileClubField.jsx`, Tests in `worker.club-members.test.js` und `ProfileClubField.test.jsx`. Beim Umsetzen festgelegt: Die erste Mitgliedschaft ersetzt auch einen vorhandenen Freitext im Profil; darauf weisen Antrag und Annahme der Einladung hin. Weitere Mitgliedschaften ändern den Hauptverein nicht. Nach Austritt, Entfernen oder Löschen des Vereins rückt die älteste andere Mitgliedschaft nach. „Bestätigt“ sieht nur die Person selbst im Profil, andere Nutzer sehen wie bisher den Vereinsnamen. „Mein Verein“ schlägt den Profilverein nur vor, solange es keine Mitgliedschaft und dort keinen offenen Antrag gibt. Ein offenes Profilformular überschreibt einen inzwischen neuen Hauptverein nicht.

**Nachtrag 2026-12-24 (vor 1.9):** Rollen und Rechte lassen sich erst vergeben oder ändern, wenn der Verein freigegeben ist, auch durch Plattform-Admins und über einen Antrag auf Vereinsverwaltung; entziehen geht immer. Bestehende Rollen bleiben, falls ein Verein die Freigabe verliert. Eigene Einladungen und Anträge stehen in „Mein Verein“ über dem Vereinsblock und nur in der Übersicht, weil sie andere Vereine betreffen als den gewählten; dort steht auch „Mitgliedschaft beantragen“.

**Stand 1.9:** Migration `0189_club_teams.sql` (`club_teams`, `club_members.team_id`, zwei Trigger für „selber Verein“), Server in `club-teams.js`, Oberfläche in `ClubTeams.jsx`, Tests in `worker.club-teams.test.js` und `ClubTeams.test.jsx`. Reiter „Mannschaften“ für alle Mitglieder und Verwalter, je Mannschaft die Adresse `/mein-verein/<Vereins-ID>/mannschaften/<Mannschafts-ID>`. Beim Umsetzen festgelegt: Name höchstens 60 Zeichen, eindeutig ohne Unterscheidung von Groß- und Kleinschreibung; anlegen erst nach Freigabe des Vereins; sortiert wird mit Pfeilen; Verwalter können ein Mitglied direkt aus einer anderen Mannschaft übernehmen, der Dialog weist darauf hin; Kaderänderungen lösen keine Nachricht aus. Die Mitgliederliste zeigt die Mannschaft, die Übersicht „Deine Mannschaft“. Lizenznummern im Kader liefert der Server nur an Verwalter von Mitgliedern; für Mannschaftsführer kamen sie mit 1.10.

**Stand 1.10:** Migration `0190_club_team_leaders.sql`, Endpunkte `PUT /api/clubs/:id/teams/:teamId/leaders` und `GET …/:teamId/candidates`, Tests in denselben Dateien wie 1.9. Verwalter bestimmen auf der Mannschaftsseite Mannschaftsführer und Stellvertreter (zwei verschiedene Mitglieder, beide freiwillig). Diese pflegen nur den eigenen Kader, brauchen keine Freischaltung und nehmen nur Mitglieder ohne Mannschaft auf; das prüft der Schreibvorgang selbst. Zur Auswahl bekommen sie nur Namen und Benutzernamen dieser Mitglieder, nicht die ganze Mitgliederliste. Neu Ernannte bekommen eine Nachricht (Postfach und Push), der Entzug bleibt ohne Nachricht. Wer genau eine Mannschaft führt und in keinem Verein eine Verwalterrolle hat, landet in „Mein Verein“ direkt auf ihrer Seite.

**Nachtrag 2026-12-29:** Verliert ein Verein die Freigabe, lassen sich offene Einladungen und Mitgliedsanträge nicht mehr annehmen, nur noch ablehnen oder zurückziehen; das prüft der Schreibvorgang selbst. Sie bleiben erhalten und gelten nach erneuter Freigabe wieder. Dasselbe gilt für Anträge auf Vereinsverwaltung, auch wenn die Person dadurch Owner würde. Ein Mitgliedsantrag entsteht nur, wenn ihn beim Speichern noch jemand entscheiden kann. Profil speichern ohne Vereinsangabe lässt den Hauptverein unverändert, auch wenn währenddessen eine Mitgliedschaft bestätigt wird. `GET /api/my-clubs` liefert zusätzlich `trusted`, damit eine Freischaltung durch Vereinsübernahme ohne Neuladen der App wirkt.

**Nachtrag 2027-01-01:** Verliert jemand während eines laufenden Aufrufs Rolle, Freischaltung oder Mannschaftsführung, ändert der Aufruf nichts mehr (403); das prüft bei Mitgliedern, Anträgen, Einladungen, Mannschaften und Kadern der Schreibvorgang selbst. Eine verschickte Einladung gilt weiter, auch wenn der Einladende sein Recht verliert. Push bei gemeldeten und strittigen Ergebnissen bekommen auch die Verwalter des zugeordneten Vereins mit dem Recht „Turniere“, generell aber nur freigeschaltete Konten. Das Recht wird beim Versand noch einmal geprüft, weil es nach dem Einreihen entzogen sein kann.

### Schritt 2

| Etappe | Inhalt | Baut auf |
| - | - | - |
| **Termine** | | |
| 2.1 Termine und Antworten | Anlegen, Ändern, Absagen, Duplizieren; Ja, Nein, Vielleicht; Löschfrist | 1.10 |
| 2.2 Benachrichtigungen | Postfach und Push bei neuem, geändertem, abgesagtem Termin; Erinnerung 2 Tage vorher | 2.1 |
| 2.3 Aushelfer | Einladung einzelner Mitglieder zu einem Termin | 2.2 |
| 2.4 Terminumfragen | Vorschläge, Abstimmung, Termin daraus machen | 2.2 |
| 2.5 Kalender-Abo | geheimer Link, Erneuern, Berechtigung je Abruf | 2.3 |
| **Chat** | | |
| 2.6 Chat | Einschalten mit Bestätigung, Schreiben, Verlauf, eigene und fremde Nachrichten löschen, Löschfrist; Laden beim Öffnen und nach dem Senden | 1.10 |
| 2.7 Echtzeit | Durable Object je Mannschaft, Verbindung endet bei Entzug des Zugangs, Messung von CPU und D1-Zeilen | 2.6 |
| 2.8 Push und Stummschalten | höchstens eine Meldung in 10 Minuten, Hinweise auf neue Termine und Umfragen im Chat | 2.4, 2.7 |
| 2.9 Melden | Meldung an Owner und Vereins-Admins, Weiterleiten an die Plattform | 2.6 |

Wichtige Prüfungen: jede Zelle der Rechtetabelle am Server, unveränderte Rechte bestehender Bearbeiter und Mitverwalter nach der Migration, Bearbeiter ohne das jeweilige Recht (auch bei Mails, Benachrichtigungen und Kalender-Abo der Vermietung), kein Turnierzugriff allein über den Veranstalternamen, fremde Vereins-, Mitglieds- und Mannschafts-IDs, Lizenznummern je Rolle, Obergrenzen, gleichzeitige Kaderaufnahme, Chatzugang nach Kaderwechsel (auch bei offener Verbindung), Aushelfer ohne Zugriff auf Chat und andere Termine, Löschfristen, Zeitumstellung, Kontolöschung mit und ohne Vereins-Admin, Entzug von „vertrauenswürdig“.

## Schritt 3: Training und PTM Desktop

Kommt nach Schritt 2. Noch nicht entschieden, nur die Richtung aus Issue #49 und #47; Etappen folgen nach der Klärung.

- Grundlage ist ein Termin der Art „Training“: Die Zusagen sind die Anwesenden. Der Mannschaftsführer stellt daraus am Handy Formationen zusammen und wählt Wunschgegner.
- PTM Desktop holt diese Angaben ins Blatt „Teilnehmer“. Das ersetzt den Weg über die Spielführer-Dateien, ohne ihn abzuschaffen. Ausgelost wird weiter am Desktop.
- PTM Desktop übernimmt Mitglieder mit Konto und Mannschaften in die Spieler-DB, zugeordnet über die Online-ID.

Zu klären sind dann:

- **Sportwart:** Ob er eine eigene Rolle oder ein viertes Recht neben „Turniere“, „Plätze und Vermietung“ und „Mitglieder und Mannschaften“ bekommt. Er soll Trainings für den ganzen Verein organisieren, also über mehrere Mannschaften hinweg. Zu klären ist auch, was er darf und was beim Mannschaftsführer bleibt.
- **Spieler ohne Konto:** Sie stehen nur in der Spieler-DB und brauchen am Trainingstag einen eigenen Weg, zum Beispiel wie bisher am Desktop.
- **Erstabgleich:** Zuordnung vorhandener Spieler der Spieler-DB zu den Online-IDs.
- **Namensgleiche Mitglieder:** Die Spieler-DB verlangt je Verein eindeutige Vor- und Nachnamen (`UQ_SPIELER_NAME_VEREIN`), online sind zwei gleichnamige Mitglieder mit Konto möglich.
- **Gelöschte Mitglieder:** Was am Desktop mit ihnen geschieht.
- **Lieblingsbahnen:** Wo sie künftig gepflegt werden.
