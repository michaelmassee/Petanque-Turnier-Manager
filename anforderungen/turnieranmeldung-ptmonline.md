# Turnieranmeldung mit PTM Online – Soll-Anforderung

**Status:** fachliche und technische Soll-Spezifikation für die Implementierung. Aussagen mit „muss“ sind Abnahmekriterien; „soll“ kennzeichnet eine wichtige, aber nachrangige Anforderung. Diese Seite beschreibt keinen zugesicherten Ist-Stand.

Die Implementierung muss PTM Online als Eingang für öffentliche Anmeldungen und die PTM-Meldeliste als maßgebliche Arbeitsliste am Turniertag verbinden. Anmeldung und Anwesenheit dürfen dabei nie gleichgesetzt werden.

## Geltungsbereich und Datenhoheit

| Bereich | Führendes System | Vorgabe |
| - | - | - |
| Ausschreibung, Anmeldeformular, Status „offen/bestätigt/Warteliste/storniert“ | PTM Online | PTM darf diese Online-Informationen beim Import lesen, aber nicht durch Check-in ersetzen. |
| Lokale Meldeliste, Check-in, Teilnahme, Setzposition, Auslosung und Ergebnisse | PTM | PTM muss diese Daten während der Turnierdurchführung verbindlich führen und an PTM Online übertragen können. |
| Benutzer-ID registrierter Teilnehmer | PTM Online (Vergabe und Gültigkeit) | Wird in PTM pro Person gespeichert. PTM erhält sie in dieser Ausbaustufe nur aus PTM Online und sendet sie bei Übertragungen unverändert zurück; weder Name noch E-Mail ersetzen sie (E-19). |
| E-Mail, Tarife, Antworten auf Online-Fragen und Nachricht der Turnierleitung | PTM Online | Diese Daten bleiben online geführt und dürfen beim PTM-Abgleich nicht überschrieben werden. |
| Namen von Spielern und Teams | Bis `running` online und in PTM pflegbar, danach nur PTM; mit verbundenem Dokument ist PTM Master | Einseitige Änderungen werden abgeglichen; bei beidseitigen Änderungen gewinnt das verbundene Dokument (E-16, E-40). |
| Teambesetzung eines Formée-Teams | Bis `running` online und in PTM pflegbar, danach nur PTM | Änderungen werden pro Person-Slot abgeglichen; bei beidseitigen Änderungen gewinnt das verbundene Dokument (E-16, E-20, E-40). |
| Technische Zuordnung, Dokumentbindung und Revision | PTM und PTM Online | Diese Daten dienen ausschließlich der Synchronisation und dürfen nicht als normale Meldedaten bearbeitet werden. |


Für eine spätere Ausbaustufe vorgesehen und nicht Teil dieser Anforderung sind Anmeldung und Check-in per Anmelde-Code (Kurzcode oder QR-Code, EW-01) sowie ein Live-Link pro Anmeldung für Teammitglieder ohne Konto (EW-02), siehe Abschnitt „Erweiterungen für einen späteren Ausbau“.

Nicht Teil dieser Anforderung sind automatische Teamentscheidungen bei mehrdeutigen Namen, ein automatischer Check-in durch die Online-Anmeldung oder eine automatische Übernahme offener beziehungsweise stornierter Anmeldungen.

## Geklärte Produktentscheidungen

Diese Entscheidungen schließen die fachlichen Fragen für die Implementierung. Jede Regel ist zusätzlich durch einen Abnahmetest abzusichern.

| Nr. | Frage | Verbindliche Entscheidung |
| - | - | - |
| E-01 | Private oder öffentliche Turniere | Ein **öffentliches** Turnier ist in Suche und Listen sichtbar und über seine normale URL erreichbar. Ein **privates** Turnier ist nicht suchbar und nicht gelistet. Es darf jedoch über einen widerrufbaren privaten Freigabelink erreichbar sein. Beide Arten dürfen Online-Anmeldungen zulassen. Ein Entwurf ist weder öffentlich noch über einen Freigabelink anmeldbar. |
| E-02 | Ab wann ist eine Online-Anmeldung möglich? | Erst wenn das Turnier als öffentlich oder privat freigegeben ist, die Anmeldung geöffnet und der Turnierstatus noch nicht `running` ist. Unabhängig von PTM schließt PTM Online die Anmeldung spätestens zum angesetzten Turnierbeginn (Datum und Startzeit) automatisch, damit sie auch bei einem Turnier ohne Netz nicht offen bleibt. Ist keine Startzeit angegeben, schließt sie erst mit Ende des Turniertags (Mitternacht in der Zeitzone des Turniers), nicht schon um 00:00 Uhr am Turniertag (Korrektur 21.10.2026). Bei privaten Turnieren ist zusätzlich ein gültiger Freigabelink nötig. Das Anmeldeformular muss bei geschlossener Anmeldung, ungültigem Link oder laufendem Turnier serverseitig ablehnen und die Ursache anzeigen. |
| E-03 | Ab wann darf ein PTM-Dokument verbinden? | Sobald ein passendes Online-Turnier existiert, das API-Key-Konto es verwalten darf und die lokale PTM-Datei dasselbe Turniersystem, dieselbe Anmeldeart und dieselbe Formation verwendet (Formation „andere“ online entspricht „ohne feste Teamgröße“ lokal, also „Mêlée“ oder „nur Teamname“; Liga ohne Formationsvergleich). **Entscheidung 2026-11-23:** „andere“ heißt nur, dass Tête/Doublette/Triplette nicht passt und die Teamgröße in der Ausschreibung steht. Online hat es keine eigene Logik und ist mit jeder Anmeldeart kombinierbar; ob ein Teamname abgefragt wird, steuert allein der Schalter „Teamname abfragen“, und der Teamname ist immer freiwillig. **Offen (Hauptprojekt):** `OnlineTurnierAnlage` legt aus einem Online-Turnier mit „andere“ bisher fest eine „Nur Teamname“-Meldeliste an (`TeamnameModus.ausOnline`: Teamname immer an). Das passt nicht zu Online-Meldungen mit Spielernamen, etwa bei Mêlée, und muss angepasst werden.. Die Verbinden-Auswahl zeigt immer alle Turniere des API-Keys in zwei Listen: verbindbare zur Auswahl, nicht verbindbare mit Grund (abgeschlossen, anderes Turniersystem, andere Anmeldeart, andere Formation). Entscheidung vom 2026-10-19. Die Verbindung muss auch vor der Veröffentlichung möglich sein, damit der Veranstalter testen kann. Nach dem Turnierstart ist eine neue Verbindung nur als explizite Wiederherstellung mit Warnung zulässig, niemals stillschweigend. |
| E-04 | Ab wann sind lokale/offline Meldungen erlaubt? | Die Turnierleitung darf lokale Meldungen unmittelbar nach dem Erzeugen der PTM-Meldeliste erfassen, auch ohne Netz und auch vor der Verbindung. Ein Abgleich darf erst nach erfolgreicher Verbindung ausgeführt werden. Vor dem ersten Rundenstart muss PTM einen letzten Abgleich anbieten; bei fehlendem Netz muss die Turnierleitung die Abweichung ausdrücklich bestätigen, bevor sie fortfährt. |
| E-05 | Was geschieht beim Turnierstart? | Der erste Rundenstart ist die fachliche Grenze: PTM prüft fehlende bestätigte Online-Meldungen, setzt das Online-Turnier als ersten Schreibvorgang atomar auf `running` und überträgt danach lokalen Check-in und Setzpositionen (KP-05). Die Auslosung darf durch Netzfehler nicht blockieren. Sie darf aber erst nach einer sichtbaren Entscheidung der Turnierleitung erfolgen, wenn der Vorabcheck nicht vollständig war. Vor dem ersten Übergang zu `running` warnt PTM ausdrücklich, dass damit die Online-Anmeldung geschlossen wird (E-23). Ist die Anmeldung online bereits geschlossen und der Vorabcheck ohne Befund, startet die Runde ohne Rückfrage – der Start schließt dann nichts mehr. |
| E-06 | Doppelte oder dreifache Erfassung | Eine Anmeldung wird durch stabile IDs, nicht durch Name oder E-Mail, wiedererkannt. Für registrierte Teilnehmer ist die Benutzer-ID der Personenschlüssel, online wie in PTM (E-19). Eine identische Online- und lokale Meldung muss verknüpft statt erneut angelegt werden. Meldet sich eine Person mehrfach an oder ist sie in mehreren Teams, darf PTM keine automatische Auswahl treffen. Ist die Identität über dieselbe Benutzer-ID und denselben (normalisierten) Personennamen sicher, sind die betroffenen Meldungen als Konflikt zu markieren und von der Auslosung auszuschließen, bis die Turnierleitung sie auflöst. Beruht der Verdacht nur auf Namen oder E-Mail (Gäste), wird er als Hinweis ohne automatische Wirkung angezeigt (KP-06). Eine Konto- oder Kontaktadresse darf mehrere Personen anmelden, z. B. Ehepartner mit gemeinsamer E-Mail; dieselbe Benutzer-ID bei verschiedenen Namen ist deshalb kein Konflikt und auch kein Dubletten-Hinweis (Entscheidung 2026-10-02, P-75). Bekannte Folge: Beide Slots bleiben mit diesem einen Konto verknüpft – Live-Ansicht und Postbox laufen über dieses Konto, und PTM sieht dieselbe Benutzer-ID bei zwei Personen. |
| E-07 | Online-Turnier wird gelöscht | PTM Online muss das Löschen eines verbundenen Turniers bestätigen lassen und die Folgen nennen. Nach dem Löschen muss PTM die Verbindung als beendet markieren, das Sync-Blatt als Archiv erhalten und das lokale Turnier ohne Datenverlust weiterführen. Weitere Online-Schreibvorgänge sind zu sperren; ein neues, passendes Online-Turnier kann anschließend bewusst verbunden werden. |
| E-08 | PTM-Dokument wird gelöscht oder ist verloren | PTM Online darf die Bindung nicht automatisch freigeben, da es das lokale Löschen nicht erkennen kann. Ein neues Dokument muss über einen expliziten Wiederherstellungsablauf verbinden: Online-Turnier auswählen, bestehende Bindung sehen, Übernahme ausdrücklich bestätigen. Die Übernahme muss die alte Schreibberechtigung atomar ungültig machen. Anschließend werden bestätigte Online-Meldungen importiert. Rein lokale, nie abgeglichene Daten sind nicht wiederherstellbar und müssen vor der Übernahme deutlich als Verlusthinweis erscheinen. |
| E-08a | „Neue Meldeliste“ in einem verbundenen Dokument | Das Anlegen löscht alle Blätter, auch „PTMOnline Sync“. Vorher fragt PTM nach und trennt die Verbindung ordentlich (bei Supermêlée jeden verbundenen Spieltag), damit PTM Online keine Bindung an ein Dokument behält, das sie nicht mehr kennt. Ist PTM Online nicht erreichbar, wird auf Nachfrage nur lokal getrennt (wie bei „Verbindung trennen“). Online-Turnier und Anmeldungen bleiben erhalten; nach erneutem Verbinden werden die Anmeldungen wieder übernommen. Eine gesperrte Formation (Anmeldungen zugeordnet) bricht vor dem Trennen ab. Entscheidung vom 2026-10-19. |
| E-08b | Verbinden aus einem leeren Dokument | Ein Dokument ohne Turniersystem kann sich mit jedem Online-Turnier verbinden, das mit keinem Dokument verbunden (`documentManaged=false`) und nicht abgeschlossen ist; gebundene, abgeschlossene und nicht abbildbare Turniere erscheinen mit Begründung. Turniersystem, Formation und Anmeldeart kommen aus dem Online-Turnier (`melee` → Mêlée-Anmeldung „einfach“, `andere` → nur Teamname, Liga: Turniername als Gruppenname). Die Meldeliste wird ohne Start-Dialog mit dessen Vorbelegungen angelegt, danach wird verbunden und sofort abgeglichen wie bei „Anmeldungen importieren“. Scheitert das Verbinden, bleibt die Meldeliste stehen und der Hinweis nennt den erneuten Versuch. Entscheidung vom 2026-11-13. |
| E-09 | Check-in und Benachrichtigung | Check-in wird ausschließlich von der Turnierleitung in PTM gesetzt; eine Online-Anmeldung setzt ihn nie. Nach erfolgreichem Check-in aktualisiert die Live-Ansicht der Anmeldung (E-21) den Status ohne Seitenwechsel. Beim Check-in wird **weder eine E-Mail noch eine Push-/Postbox-Nachricht** versandt (Entscheidung 2026-10-02, ersetzt die frühere Nachricht „Eingecheckt“ an verknüpfte Konten samt Abschaltoption). Den persönlichen Live-Link gibt es mit der Anmeldebestätigung (E-21). |
| E-10 | Teilnehmer ändert E-Mail im Benutzerprofil | Die Zugehörigkeit zu einer Anmeldung und die Berechtigung für „Meine Live-Turniere“ müssen an der stabilen Benutzer-ID hängen und durch eine E-Mail-Änderung erhalten bleiben. Die in der Anmeldung gespeicherte Kontaktadresse bleibt als historischer Kontakt erhalten; konto-bezogene Benachrichtigungen gehen an die aktuelle, verifizierte Profiladresse. |
| E-11 | Turnierleitung korrigiert eine E-Mail | Eine eigene **Kontakt-E-Mail** der Anmeldung gibt es nicht mehr (Entscheidung 2026-10-02): Jede Person hat eine **Slot-E-Mail** (E-22); die E-Mail von **Spieler 1 ist Pflicht** und zugleich die Adresse der Anmeldung für Bestätigung, Storno-Link und Live-Link. Nur die Turnierleitung darf in der Verwaltung „Keine E-Mail-Adresse vorhanden“ wählen (z. B. Nachmeldung vor Ort). Bestehende Daten migriert Migration 0087: Fehlt die E-Mail von Spieler 1, wird die bisherige Kontaktadresse übernommen; weicht die Kontaktadresse ab, gilt künftig die E-Mail von Spieler 1 als Adresse der Anmeldung. Kontoverknüpfungen ändert die Migration nicht, weil die frühere Kontaktadresse oft die des Melders war. Eine Korrektur ändert nur die betreffende Adresse dieser Anmeldung und nie ein Benutzerprofil. Wird eine Slot-E-Mail korrigiert und ist der Slot noch unverknüpft, gilt E-22: Gehört die Adresse zu genau einem verifizierten Konto, wird der Slot verknüpft; bei Mehrdeutigkeit ist eine manuelle Klärung erforderlich. Ein bereits verknüpfter Slot bleibt verknüpft (KP-11). Jede Änderung wird protokolliert. |
| E-12 | Anzeige für Teilnehmer nach Check-in | In „Meine Live-Turniere“ und der Live-Detailansicht seiner Anmeldung (E-21) muss der Teilnehmer nach dem Check-in mindestens Turniername, Status „eingecheckt“, zugewiesenes Team beziehungsweise Partner, Teilnahmezustand und – sobald ausgelost – Runde, Gegner und Bahn sehen. Persönliche Kontodaten anderer Teilnehmer dürfen nie sichtbar werden. Vor Check-in zeigt die Ansicht klar „noch nicht eingecheckt“. |
| E-13 | Anmeldungen nach Turnierstart | Sobald der Status `running` gesetzt ist, muss PTM Online jede neue öffentliche, private oder API-basierte Anmeldung serverseitig ablehnen. Die Anmeldeseite zeigt „Anmeldung geschlossen – Turnier läuft“. Nachmeldungen sind danach nur lokal in PTM durch die Turnierleitung möglich; sie werden als lokale Turnierentscheidung behandelt und dürfen keine neue öffentliche Online-Anmeldung erzeugen. Das verbundene Dokument legt sie aber über seinen eigenen Zugangsweg (T-24) mit Herkunft „Dokument“ online an, damit Online denselben Stand hat (A-05). |
| E-14 | Online-Storno oder Warteliste nach dem Import | Ist die lokale Meldung noch nicht eingecheckt, entfernt der Abgleich sie aus der Meldeliste samt ihrer Zuordnung. So entsteht kein Doppeleintrag, wenn sich dasselbe Team nach der Stornierung neu anmeldet oder von der Warteliste nachrückt; es wird dann wie jede neue Anmeldung übernommen. Bei Supermêlée bleibt der Spieler im Spielerpool, nur seine Meldung für den Spieltag entfällt. Ist die Meldung bereits eingecheckt (das Team steht vor Ort), wird sie nicht entfernt, sondern als „online storniert“ bzw. „online Warteliste“ markiert und von der Auslosung ausgeschlossen, bis die Turnierleitung sie lokal entfernt oder bewusst behält (KP-14). Entscheidung vom 2026-10-02. |
| E-15 | Verknüpfte Meldung wird in PTM gelöscht | Keine automatische Online-Stornierung. PTM fragt „online stornieren“ oder „nur lokal entfernen“. Eine nur lokal entfernte Meldung wird nicht erneut importiert (KP-15). |
| E-16 | Name oder Teambesetzung online und lokal geändert | Eine einseitige Änderung wird in ihre Richtung übertragen. Bei beidseitiger, unterschiedlicher Änderung gewinnt das verbundene Dokument, es ist Master (E-28); der lokale Stand wird online übernommen. Ein Konflikt entsteht nur, wenn sich der Online-Stand lokal nicht schreiben lässt (KP-16, KP-20). Geändert am 2026-12-02 (E-40); vorher war ein Konflikt mit vorausgewähltem Online-Stand vorgesehen, umgesetzt war aber bereits „Dokument gewinnt“. |
| E-17 | Gültigkeit des Schreib-Lease | Kein zeitlicher Ablauf. Der Lease endet nur durch kontrollierte Trennung, bestätigte Übernahme, ausdrückliches Lösen durch den Veranstalter oder Löschung des Online-Turniers (KP-17). |
| E-18 | Mêlée-Teambildung | Die Teambildung ist die in PTM **bereits vorhandene** Mêlée-Übernahme: ein eigener, separater Schritt kurz vor dem Turnierstart, nach Abschluss des Check-ins in der Mêlée-Anmeldeliste und vor dem Start der ersten Runde. Sie mischt nur eingecheckte, noch nicht übernommene Spieler zu Teams in die Meldeliste; übernommene Zeilen werden nie ein zweites Mal übernommen, gebildete Teams nie neu gemischt. Diese Anforderung ändert die Funktion nicht, sondern legt nur ihr Zusammenspiel mit PTM Online fest: Sie ist weder Teil des Abgleichs noch des Rundenstarts; online bleiben die Anmeldungen Einzelanmeldungen, die Teamzuordnung wird übertragen und in der Live-Ansicht angezeigt (KP-18). |
| E-19 | Registrierte Teilnehmer | Ist ein Teilnehmer registrierter Benutzer von PTM Online, ist seine Benutzer-ID online **und** in PTM der Schlüssel für diese Person. Sie wird in PTM pro Person gespeichert, beim Import mitgeliefert, bei Übertragungen zurückgesendet und für Dublettenerkennung, Kontoverknüpfung, Live-Ansicht und Benachrichtigung verwendet. In dieser Ausbaustufe gelangt sie ausschließlich über PTM Online nach PTM (Verknüpfung über die Slot-E-Mail nach E-22, auch nach einer Korrektur nach E-11 oder bei später angelegtem Konto nach KP-10); PTM selbst erfasst keine Benutzer-IDs. Die Erfassung in PTM per Anmelde- oder Spieler-Code ist eine Erweiterung für später (EW-01). Name und E-Mail dienen nur noch bei Gästen ohne Konto als unsicherer Hinweis (KP-19). |
| E-20 | Was ist eine Anmeldung? | Die Anmeldeeinheit hängt von System und Anmeldeart ab. **Genau eine Person** bei Supermêlée, bei Mêlée-Anmeldung (Teams entstehen erst in PTM) und bei der Formation Tête-à-tête. **Team mit 2 Personen bis zur Formationsstärke** bei allen anderen Systemen und Formationen (Formée): Doublette 2, Triplette 2 oder 3. Ersatzspieler gibt es nicht; die Obergrenze ist immer die Formationsstärke. Ein Formée-Team mit weniger Personen, als die Formation verlangt (z. B. Triplette mit 2), ist zulässig und wird normal importiert; vollständig muss es erst zur Auslosung sein. Die Besetzung eines Formée-Teams darf sich während der Anmeldephase (online manuell ausschließlich durch Turnierersteller, Mitverwalter oder Admin, lokal durch die Turnierleitung mit Übertragung durch das verbundene PTM-Dokument; Teammitglieder dürfen die Besetzung nicht ändern) und beim Check-in (nur in PTM) ändern; das Team behält dabei UUID und Online-ID (KP-20). |
| E-21 | Woran hängt die Live-Ansicht? | Die Turnierleitung schaltet die Live-Ansicht pro Turnier mit „Live-Ansicht freischalten“ frei; **Standard für neue Turniere: aus** (Entscheidung 2026-10-18, ersetzt „für jedes Turnier verfügbar“; bestehende Turniere bleiben freigeschaltet). Ohne Freischaltung zeigt der persönliche Link deutlich „Live-Ansicht von der Turnierleitung nicht freigeschaltet“ (E-42) statt Runden, Ergebnissen und Rangliste; Push-Abo und Push bei neuer Runde entfallen. Die Live-Ansicht hängt an der **Online-Anmeldung**; alle Personen einer Anmeldung sehen denselben Inhalt (Status, Team, Runde, Gegner, Bahn, Platz). Zugang (Entscheidung 2026-10-02, ersetzt den Zugang nur über verknüpfte Konten): (1) **persönlicher Link** `/live/t/<token>` in der Anmeldebestätigung an die E-Mail-Adressen der Spieler, ohne Konto und ohne Login, weitergebbar, z. B. an Teammitglieder ohne E-Mail; (2) **Konto als Abkürzung**: unter „Live“ erscheinen Anmeldungen, in deren Slot das Konto verknüpft ist. Ein Melder, der selbst nicht mitspielt, bekommt weder Bestätigung noch Link (Entscheidung 2026-10-02). Das Gerät merkt sich geöffnete Links („Auf diesem Gerät gemerkt“, wieder vergessbar). Push bei neuer Runde wird pro Gerät abonniert, ohne Login; der Klick öffnet den persönlichen Link. Er ist **immer aktiv, ohne eigenen Ein-/Ausschalter** (Entscheidung 2026-11-24, ersetzt „Benachrichtigungen aktivieren/ausschalten“): Die Live-Ansicht fragt beim Öffnen die Browser-Erlaubnis an (Browser, die das nur nach einer Nutzeraktion zulassen, einmal beim ersten Tippen) und meldet das Abo bei jedem Öffnen beim Server an; abbestellen geht nur über die Browser-Einstellungen. Der Link berechtigt bei freigeschalteter Ergebnismeldung auch zum Melden (E-27). Eine Teamauswahl auf der öffentlichen Turnierseite gibt es bewusst nicht. Bei Storno oder gelöschtem Turnier ist der Link ungültig. Bei Einzelanmeldungen (Mêlée, Supermêlée, Tête-à-tête) zeigt die Ansicht ab der Teambildung das zugeordnete Team. **QR-Code aus dem Turnierdokument** (2026-11-17): Die Turnierleitung markiert in der Meldeliste (Supermêlée: Mêlée-Anmeldung) eine Zelle der Meldung und wählt „PTM-Online → QR-Code Live-Ansicht öffnen“; PTM holt per API-Schlüssel den bestehenden persönlichen Link (`GET /api/sync/tournaments/:id/registrations/:registrationId/live-link`, ein nicht wiederherstellbarer wird nur nach Rückfrage per `POST` ersetzt) und öffnet `/live/t/<token>/qr` im Browser: großer QR-Code mit Team und Turnier zum Vorzeigen oder Drucken, ohne Login und ohne den Link auf dem Gerät zu merken. Ohne Zuordnung, ohne Bestätigung (`registration_not_confirmed`) oder ohne Freischaltung (`live_view_disabled`) erscheint ein Hinweis. |
| E-22 | Wie wird ein Teammitglied mit seinem Konto verknüpft? | Wer eine Anmeldung abschickt, spielt keine Rolle: Das kann ein Teammitglied sein, aber auch ein Vereinsvertreter, der Turnierersteller oder ein Admin. Das absendende Konto erhält dadurch weder einen Slot noch Sonderrechte noch die Bestätigung oder den Live-Link, sofern es nicht selbst in einem Slot steht (E-21). Zur Bequemlichkeit ist die Slot-E-Mail der ersten Person mit der Adresse des absendenden Kontos vorbelegt; wer für andere anmeldet, leert oder ändert sie bewusst (Entscheidung: Vorbelegung bleibt). Jeder Personen-Slot wird mit Name und optionaler E-Mail erfasst. Gehört die E-Mail eines Slots zu genau einem verifizierten Konto **und** passt der normalisierte Name des Slots (ohne Groß-/Kleinschreibung, Akzente, Sonder- und Leerzeichen) zum Namen des Kontos, wird der Slot automatisch verknüpft, ohne weitere Bestätigung. Eine gemeinsame Adresse mit anderem Namen ist eine andere Person (E-06) und bleibt unverknüpft, etwa wenn jemand eine fremde Person mit der eigenen E-Mail als Kontakt anmeldet. Auch Spitznamen („Andi“/„Andreas“) verknüpfen nicht automatisch; dafür gibt es die Spielerauswahl oder „Konto neu zuordnen“. Hat das Konto keinen Namen, entscheidet die E-Mail allein (Entscheidung 2026-11-23, Migration 0166 entkoppelte Altfälle). Das gilt ebenso für die spätere Verknüpfung nach KP-10; wird ein Konto mit dieser E-Mail später angelegt, erfolgt die Verknüpfung nach der Verifikation (KP-10). Schutz vor Missbrauch: Das Formular und die Bestätigung zeigen dem absendenden Konto nie an, ob eine Slot-E-Mail zu einem Konto gehört oder verknüpft wurde. Ausnahme ohne Informationsgewinn: Das Formular zeigt das Konto-Symbol 👤 sofort, wenn ein Slot über die Spielerauswahl eine Benutzer-ID bekommt oder das eigene, bestätigte Konto mit eigenem Namen und eigener E-Mail eingetragen ist (Entscheidung 2026-11-23). Die Verknüpfung dient der Benutzer-ID für PTM (E-19), der Dublettenprüfung und der Abkürzung unter „Live“; eine Postbox-Nachricht „Du wurdest eingetragen“ und „Das bin ich nicht“ entfallen (Entscheidung 2026-10-02), weil die Live-Ansicht nicht mehr am Konto hängt. Ist ein Konto dadurch in zwei aktiven Anmeldungen, wird keine Anmeldung abgelehnt, sondern beide werden als Konflikt markiert (KP-06 b). Die Slot-E-Mail ist Kontaktdatum und wird online geführt (Datenhoheit). |
| E-23 | Kann `running` zurückgenommen werden? | PTM setzt `running` nie automatisch zurück, auch nicht beim Löschen der ersten Runde. Turnierersteller, Mitverwalter oder Admin dürfen `running` in PTM Online ausdrücklich zurücksetzen, solange online noch kein Rundenergebnis vorliegt, z. B. nach einem Testlauf vor der Veröffentlichung. Das Zurücksetzen öffnet die Anmeldung nicht automatisch wieder, wird protokolliert und dem verbundenen Dokument beim nächsten Abgleich gemeldet. |
| E-24 | Kopien des PTM-Dokuments | Eine Kopie der verbundenen Datei trägt dieselbe Dokument-ID und denselben Lease. Deshalb führt jedes Dokument einen fortlaufenden Schreibzähler, den der Server mitprüft. Schreibt eine Kopie mit einem veralteten Zählerstand, lehnt der Server ab und meldet „Dokument wurde parallel verändert – Kopie im Einsatz?“. Die Turnierleitung klärt, welche Datei gilt; die andere wird über die Übernahme (E-08) ausgeschlossen. |
| E-25 | Supermêlée mit mehreren Spieltagen | Es bleibt **eine** Meldeliste: Sie ist der Spielerpool aller Spieltage, jeder Spieler behält seine Spieler-Nr, und Spieltag- sowie Endrangliste werten über diese Nummer. Jeder Spieltag ist online ein eigenes Turnier mit eigenem Sync-Blatt; ein neuer Spieltag trennt die bisherigen Verbindungen und archiviert deren Sync-Blätter. Der Abgleich ist auf den verbundenen Spieltag beschränkt: Eine Online-Anmeldung mit derselben Besetzung (alle Namen der Meldung, Reihenfolge egal) wie eine vorhandene Zeile wird ohne Rückfrage mit dieser Zeile verknüpft (die Meldeliste lässt keine doppelten Namen zu, Ausnahme zu KP-06 a2); bei Supermêlée ist eine Meldung nach A-28 genau eine Person. Online angelegt werden nur Meldungen mit einem Eintrag in der Spalte des aktiven Spieltags; der übrige Pool bleibt rein lokal. |
| E-26 | Darf die Turnierleitung eine Anmeldung ablehnen? | Ja, eine **offene** Anmeldung (`pending`) kann von Turnierersteller, Mitverwalter oder Admin über die eigene Aktion „Ablehnen“ abgelehnt werden, optional mit einem Grund (höchstens 500 Zeichen). Status `rejected`; Grund, Zeitpunkt und bearbeitendes Konto werden gespeichert und protokolliert. Das Team erhält eine E-Mail an die Slot-E-Mails und eine Postbox-Nachricht, beide mit dem Grund; die Turnierleitung eine Postbox-Nachricht. Eine abgelehnte Anmeldung ist wie eine stornierte **keine aktive Meldung**: Sie belegt keinen Platz und keinen Teamnamen, zählt nicht für die Rückkehr zum Entwurf, erscheint nicht in der öffentlichen Meldeliste, der Live-Link ist ungültig, und PTM übernimmt sie nicht bzw. schließt eine bereits importierte Meldung wie eine stornierte aus (E-14). `rejected` lässt sich weder im Bearbeiten-Dialog noch über den Dokument-Sync setzen, nur über „Ablehnen“. Die Turnierleitung kann eine abgelehnte Anmeldung über das Bearbeiten wieder aufnehmen; Grund, Zeitpunkt und Bearbeiter werden dabei geleert. Entscheidung vom 2026-10-10. |
| E-27 | Dürfen Spieler ein Ergebnis melden? | Die optionale Einstellung „Spieler dürfen Ergebnisse melden“ ist für neue Turniere standardmäßig eingeschaltet (Entscheidung 2026-11-21, auch Schnellstart; vorher bewusst einzuschalten), die Turnierleitung kann sie pro Turnier abschalten – seit 2026-11-19 nicht mehr im Turnierformular, sondern bei Online-Durchführung in der Spielverwaltung (Block „Live-Ansicht und Ergebnismeldung“, ebenso Live-Ansicht und Bestätigungspflicht), bei verbundenem Turnierdokument im Dokument (E-28, Dokument ist Master; online nur Anzeige); sie ist nur bei freigeschalteter Live-Ansicht (E-21) verfügbar und wird beim Abschalten der Live-Ansicht mit abgeschaltet (Entscheidung 2026-10-18). Dann darf ein nicht zurückgezogenes Team einer bestätigten Online-Anmeldung das Ergebnis **seiner offenen aktuellen Partie** melden – über den persönlichen Link bzw. Live-QR ohne Login (`POST /api/live/token/<token>/result`) oder eingeloggt mit einem in der Anmeldung verknüpften Konto (`POST /api/live/registrations/<Meldung>/result`). Die Live-Ansicht nennt die Eingaben „Eigene Punkte“ und „Gegner“; der Client übermittelt diese Sicht, der Server ordnet sie anhand der Teamzugehörigkeit Team A oder B zu. Zulässig sind nur eindeutige Pétanque-Ergebnisse von 0 bis 13 ohne Gleichstand. Der persönliche Link berechtigt zur Meldung (Entscheidung 2026-11-22, ersetzt die Login-Pflicht vom 2026-10-30): Schnellstart-Teams und im Turnierdokument erfasste Teams haben meist kein verknüpftes Konto, der Hinweis „Bitte anmelden“ half ihnen nicht. Der Link ist weitergebbar; das nehmen wir in Kauf, weil nur das Siegerteam die eigene offene Partie meldet, eine zweite Meldung einen Konflikt erhält, die Turnierleitung jede Meldung korrigieren kann und die Bestätigungs-Option eine Veröffentlichung erst nach Prüfung erlaubt. Bei einer Meldung über den Link ist kein Konto vermerkt (`reported_by_user_id` leer), gemeldet hat die Anmeldung. Das Speichern ist atomar: Liegt inzwischen ein Ergebnis, ein Nichtantritt oder eine andere Meldung vor, erhält der Spieler einen Konflikt statt ein Ergebnis zu überschreiben. Die Meldung wird sofort in der Partie gespeichert und der Turnierleitung angezeigt (Spielbetrieb per WebSocket sofort aktualisiert, dazu Push „Ergebnis gemeldet“), ist standardmäßig **sofort öffentlich** (Turnierseite, Anzeige, Rangliste, Live-Ansichten). Nur mit der Unteroption „Gemeldete Ergebnisse erst nach Bestätigung durch die Turnierleitung veröffentlichen“ (Standard aus; Entscheidung 2026-11-19, ersetzt die Pflichtbestätigung vom 2026-10-30; gespeichert in `tournament_options.result_report_confirmation_required`, Migration 0164, weil `tournaments` am D1-Spaltenlimit steht) gilt sie erst nach ihrer **Bestätigung** öffentlich: Bis dahin zeigen Turnierseite, Anzeige, Rangliste und die Live-Ansichten die Partie als offen; die beiden beteiligten Teams sehen „Gemeldet: 13:7. Die Turnierleitung bestätigt das Ergebnis.“ Bestätigt ist die Meldung mit **Gesehen** im Hinweis „Neue Ergebnismeldungen von Teams: N“ (bestätigt alle angezeigten offenen Meldungen; eine erst nach dem letzten Laden eingegangene bleibt offen), wenn die Turnierleitung das Ergebnis selbst speichert, beim Start der nächsten Runde und nach Turnierende. Umsetzung: `tournament_matches.result_report_pending` (Migration 0147), `POST /api/tournaments/:id/result-reports/confirm`. Die Turnierleitung kann jede Meldung wie jedes übertragene Ergebnis korrigieren. Ist das Turnier mit einem Turnierdokument verbunden, wird die Meldung nicht in die Partie geschrieben, sondern als **offene Meldung** gespeichert (Entscheidung 2026-10-16): PTM holt sie ab und stellt sie als Fall „Ergebnis gemeldet“ in die Konfliktliste; erst „Ergebnis übernehmen“ der Turnierleitung trägt sie in die Spielrunde ein, „Meldung verwerfen“ lehnt sie ab (das Team kann neu melden). Die Live-Ansicht zeigt dem Team die offene bzw. verworfene Meldung. Ohne aktuelle Dokumentbindung (z.&nbsp;B. nach dem Trennen) bleibt die Meldung gesperrt. |
| E-28 | Was gilt online, sobald ein Turnierdokument verbunden ist? | Das Dokument ist **ab dem Verbinden** Master, nicht erst ab seinem ersten Rundenstart. Online sind dann Turnierstart (samt automatischem Check-in), Auslosung, Mêlée-Teamauslosung und Ergebniseingabe der Turnierleitung gesperrt; Ergebnismeldungen von Spielern gehen als offene Meldung an das Dokument (E-27); das Turnier erscheint nicht in der Online-Spielverwaltung. Die Anmeldung bleibt bis zum Start online pflegbar, auch nach Anmeldeschluss (E-40). Die Spieleinstellungen kommen aus dem Dokument und überschreiben die Online-Werte, auch nach dem Start: Formation, Schweizer Ranglistenmodus (mit/ohne Buchholz), Spiel um Platz 3 sowie seit 2026-11-19 Live-Ansicht (`liveViewEnabled`) und Ergebnismeldung durch Spieler (`playerResultReportingEnabled`; online nur mit Live-Ansicht und nicht bei Trip-Tête wirksam) (Auftrag „Spieleinstellungen“; Formule X hat seit 2026-10-24 keine feste Rundenzahl mehr, `formuleXRounds` wird nicht mehr gesendet und online ignoriert); im Web sind sie gesperrt. Ausnahme Formation: Liegen Anmeldungen vor (aktiv oder Warteliste), ist sie online wie lokal gesperrt – PTM Online lehnt eine Änderung mit `formation_locked` ab, im Dokument ist sie bei zugeordneten Anmeldungen nicht mehr änderbar (Entscheidung vom 2026-10-19). Die Rangliste gilt als Snapshot des Dokuments mit den Wertungskriterien des Systems (Niederlagen, Spieldifferenz, Buchholz, Feinbuchholz, Formule-X-Wertung), auch nach einem Zurücksetzen des Starts. Live-Ansicht und öffentlicher Spielplan zeigen ein verbundenes Turnier wie ein online durchgeführtes, mit Bahn und Stufe aus dem Dokument; der öffentliche Spielplan gibt es dann auch für Systeme ohne Online-Durchführung (Poule, Kaskade, Maastrichter, Trip-Tête). Liga hat in dieser Ausbaustufe keine Live-Übertragung. Entscheidung vom 2026-10-14. |
| E-29 | Rückt die Warteliste automatisch nach? | Ja, per Turnier-Option „Automatisch von der Warteliste nachrücken“ (Standard an, auch für bestehende Turniere). Wird ein Platz frei (Storno, Ablehnung, Löschen, Erhöhung der Kapazität), rücken die Ersten der Warteliste in Meldereihenfolge nach, bis zum Turnierstart (`running`) und auch nach dem Anmeldeschluss; mit Freigabe als „offen“, sonst „bestätigt“. Setzt die Turnierleitung selbst eine Meldung auf die Warteliste, wird nicht nachgerückt. Nicht nach dem Online-Start bzw. bei `desktop_execution`; der Dokument-Abgleich löst kein Nachrücken aus. Das ganze Team wird per E-Mail und Postbox informiert, die Turnierleitung per Postbox. Beim Desktop-Abgleich erscheint der Nachrücker wie eine neue Anmeldung (E-14). Umgesetzt in PTM Online (Migration 0119). Entscheidung vom 2026-10-21. |
| E-30 | Wer meldet bei Online-Durchführung nach? | Ist kein Turnierdokument verbunden, führt die Turnierleitung das Turnier online unter „Turnier starten“. Turnierersteller, Mitverwalter oder Admin dürfen dort auch nach `running` nachmelden; die Nachmeldung ist sofort bestätigt und aktiv, ohne E-Mail (Platzhalter nach E-11). Erfasst wird immer eine **vollständige Anmeldeeinheit nach E-20**: bei Doublette Spieler und Partner, bei Triplette zusätzlich optional Partner 2, bei Supermêlée, Mêlée und Tête eine Person (Entscheidung 2026-10-24; vorher war nur eine Person erfassbar, Doublette-Nachmeldungen scheiterten an der Partnerprüfung). Öffentliche Anmeldungen bleiben nach E-13 gesperrt. Mit verbundenem Dokument gilt E-28: Nach dem Start aus dem Dokument (`desktop_execution`) ist die Online-Pflege gesperrt, Nachmeldungen legt das Dokument über T-24 an. |
| E-31 | Welche Kombinationen von Turniersystem, Anmeldeart und Formation sind erlaubt, und welche Systeme laufen online? | **Rangliste** gibt es nur mit der Anmeldeart **Supermêlée**, **Trip-Tête** nur mit der Formation **Triplette** (Hauptprojekt `TripTeteAufstellung`: zwei spielen Doublette, der dritte Tête). Das Formular bietet andere Kombinationen nicht an; der Server lehnt sie beim Anlegen und bei einer Änderung von System, Anmeldeart oder Formation ab. Bestehende Turniere mit älterer Kombination bleiben bearbeitbar, solange diese drei Werte unverändert bleiben; Kalendereinträge sind ausgenommen. Online durchführbar sind nur Schweizer System, Supermêlée, Jeder gegen Jeden, Formule X und K.-o. Turniere mit anderen Systemen dürfen online angelegt werden und Anmeldungen sammeln; durchgeführt werden sie mit PTM. Das muss für Turnierersteller, Mitverwalter und Admin unübersehbar sein (Entscheidung 2026-10-24): roter Hinweis mit Verweis auf PTM Desktop im Turnierformular, rotes Kennzeichen in der Turnierverwaltung, unter „Turnier starten“ auswählbar mit rotem ✕ und rotem Hinweis statt Start-Button. Die öffentliche Turnierliste und die Anmeldeseite zeigen davon nichts. |
| E-32 | Wird der Live-Link beim erneuten Versand ersetzt? | Nein (Entscheidung 2026-10-29). Der Link gehört zur ganzen Anmeldung und ist an Teammitglieder weitergegeben, per QR-Code gezeigt, auf Geräten gemerkt und für Push abonniert; ein Ersetzen würde ihn für alle ungültig machen. Seit der verschlüsselten Speicherung (`live_token_enc`, `LIVE_LINK_KEY`) ist er wiederherstellbar. Deshalb: „Live-Link erneut senden“ im Bearbeiten-Dialog verschickt den **bestehenden** Link, eine spätere Anmeldebestätigung (z. B. Nachrücken von der Warteliste) verwendet ihn ebenfalls wieder. Nur ein alter, nur als Hash gespeicherter Link lässt sich nicht wiederherstellen: Die Turnierleitung sieht dann einen Hinweis und kann ausdrücklich „Neuen Live-Link senden“ (der alte wird für das ganze Team ungültig, die Mail sagt das). Eine Anmeldebestätigung ersetzt einen solchen Link ohne Rückfrage, weil sie einen gültigen Link enthalten muss. Einen eigenen Button zum Sperren eines weitergegebenen Links gibt es bewusst nicht. |
| E-33 | Wie viele Meldungen darf ein Turnier höchstens haben? | Als Schutz vor Missbrauch (Spam-Anmeldungen, Last auf D1, Mail und Push) nimmt ein Turnier höchstens so viele Meldungen an, wie das **Teilnehmer-Limit** seines Besitzers erlaubt: Standard **70**, in der Benutzerverwaltung pro Benutzer einstellbar (`users.participant_limit`, Migration 0149), Turniere von Admins sind unbegrenzt – wie beim Turnier-Limit. Gezählt werden Meldungen (Person bzw. Team) mit Status offen, bestätigt und Warteliste; abgesagte und abgelehnte zählen nicht. Die Grenze gilt für alle Wege: öffentliches Formular, Freigabelink, Turnierleitung, Sync-Bootstrap, Nachmeldung aus dem Turnierdokument (T-24, anders als die Kapazität) und das Wiederaufnehmen einer abgesagten Meldung; Antwort 409 mit `participant_limit_reached`. Zusätzlich schützt ein Datenbank-Trigger (Migration 0150) jede Wiederaufnahme; ein Sync-Auftrag mit einer blockierten Wiederaufnahme wird dadurch vollständig zurückgerollt und speichert nichts halb. „Max. Meldungen“ darf das Limit nicht übersteigen (Web: 400 `participant_limit_exceeded`; die Metadaten aus dem Dokument werden stattdessen auf das Limit begrenzt, damit die Übertragung nicht scheitert); `0` bleibt „unbegrenzt“ bis zum Limit. Entscheidung vom 2026-10-30. |
| E-34 | Wie wird eine Pflichtauswahl bei der Anmeldung abgefragt (z. B. Essen, Issue #33)? | Neben den freiwilligen Ankreuzfragen gibt es den Fragetyp **Auswahl**: freier Fragetext, 2–20 Einträge, jeder Spieler der Meldung wählt genau einen. Das Feld startet leer („Bitte wählen …“), es gibt keine Vorauswahl, damit niemand ungefragt als „nichts essen“ zählt. Pflicht ist die Auswahl nur bei der Selbstanmeldung; Turnierleitung, Schnellstart-Nachmeldung und Turnierdokument dürfen ohne Auswahl eintragen. Die Meldeliste zählt die Auswahl je Eintrag über offene und bestätigte Meldungen (ohne Warteliste) und weist Spieler ohne Auswahl aus. An PTM gehen Auswahl-Antworten wie angekreuzte Fragen mit `questionLabel` „Frage: Eintrag“ (zusätzlich `optionId`/`optionLabel`), PTM braucht dafür keine Änderung. Wird ein Eintrag entfernt, fallen die Antworten darauf weg. Entscheidung vom 2026-11-08. |
| E-35 | Gibt es Abstufungen beim VIP-Vorrang (Issue #34, „halbes VIP“)? | Ja, drei Stufen **VIP Gold > Silber > Bronze** plus „ohne VIP“ (Entscheidung 2026-11-08). Bei vollem Turnier verdrängt eine Meldung nur Meldungen mit **niedrigerer** Stufe, und zwar die mit der niedrigsten Stufe, darunter die zuletzt angemeldete; gleiche oder höhere Stufen nie. Warteliste und Nachrücken (E-29) sortieren nach Stufe, dann nach Meldezeit; die öffentliche Warteliste zeigt dieselbe Reihenfolge. Hochstufen einer Wartelisten-Meldung holt sie nach vorn (wie bisher „VIP an“), Herabstufen oder Ausschalten verschiebt nichts. Gespeichert als `registrations.vip_level` (3/2/1/0, Migration 0151); bestehende VIPs wurden Gold. `is_vip`/`isVip` bleibt abgeleitet (`vip_level > 0`) für den Desktop-Client; sendet ein Client nur `isVip: true`, bleibt eine gespeicherte Stufe erhalten, ohne Stufe wird Gold gesetzt. Die Stufen sind zentral in `src/lib/vip.js` definiert. **Benachrichtigung bei Verdrängung (2026-11-15):** Das verdrängte Team erhält Mail (nur mit Mail-Freischaltung) sowie Postbox/Push (immer, `displaced: true` im Ereignis); der Turnierbesitzer erhält eine Postbox-Nachricht, außer er hat selbst gespeichert. `POST /api/tournaments/:id/registrations` und `PUT /api/registrations/:id` liefern dann `displaced: { id, participant, teamName, status }`, die Weboberfläche zeigt daraus eine Warnung. Umgesetzt in PTM Online. |
| E-36 | Kann die Turnierleitung eine Namensliste als CSV importieren? | Ja, über den Button „CSV“ (ein Dialog mit den Reitern Exportieren/Importieren) in der Meldeliste und unter „Turnier starten“ vor und nach dem Start (also auch nach dem Schnellstart); dort ist damit auch der Export möglich. Eingelesen werden **nur Namen**: eine Zeile pro Anmeldeeinheit nach E-20 (Vorname;Nachname, bei Formée-Teams weitere Namenspaare), Trennzeichen Semikolon, Komma oder Tabulator, Kopfzeile optional, alternativ der ganze Name je Person in einer Zelle; der Export „Nur Namen“ lässt sich wieder einlesen. Eine Vorschau zeigt je Zeile, ob sie übernommen wird. Angelegt wird über `POST /api/tournaments/:id/registrations/import` in einem Batch (höchstens 200 Zeilen) wie eine Erfassung der Turnierleitung ohne E-Mail (Platzhalter nach E-11): sofort bestätigt, bei laufender Online-Durchführung aktiv (E-30), Kapazität/Warteliste und Teilnehmer-Limit (E-33) gelten je Zeile. Übersprungen werden zu kurze Namen, falsche Personenzahl, Lizenzpflicht ohne Lizenz und bereits aktiv gemeldete Namen (gleicher Namensschlüssel wie KP-06). Keine Postfach-Nachricht, kein Push und keine Mail je Zeile, Protokoll je Meldung plus Sammeleintrag. Nach dem Start aus dem verbundenen Dokument gesperrt; davor auch mit verbundenem Dokument möglich, PTM übernimmt die Meldungen beim Abgleich (E-40). Entscheidung vom 2026-11-24. |
| E-37 | Können Teilnehmer ein gespieltes Turnier behalten, auch wenn es gelöscht wird? | Ja, über das **Turnierarchiv** (Entscheidung 2026-12-01). Nach Turnierende zeigt die Live-Ansicht (nur bei freigeschalteter Live-Ansicht) den Hinweis „Dieses Turnier bleibt noch X Tage unter Meine Turniere sichtbar“ (am letzten Tag „nur noch heute“) mit dem Button **Archivieren**; die Karte unter „Meine Turniere“ zeigt die Restzeit. Frist: bis einschließlich zum **4. Tag nach dem Turnierdatum** (Zeitzone des Turniers), serverseitig geprüft; so lange bleiben beendete Turniere unter „Meine Turniere“ (statt 48 Stunden nach Beginn). Ältere Turniere lassen sich nicht nachträglich archivieren. Archivieren braucht ein **Konto**; mit dem persönlichen Link genügt ein beliebiges Konto, die Anmeldung muss nicht verknüpft sein (der Link weist die Teilnahme nach). Gespeichert wird eine **unabhängige Kopie** ohne Fremdschlüssel aufs Turnier: Kopfdaten, alle Runden mit Ergebnissen und die komplette Endrangliste, Personen nur als Namen. **Je Turnier gibt es nur eine Kopie**, egal wie viele Teilnehmer archivieren; jedes Konto hat nur einen Verweis darauf, die persönliche Sicht (eigene Partien, Platz, Bilanz) wird beim Lesen berechnet. Das Archiv ist privat (eigener Menüpunkt **„Archiv“** im Live-Bereich unter `/live/archiv`, nicht mehr als Abschnitt unter „Meine Turniere“, damit die Weiterleitung zum einzigen laufenden Turnier es nicht verdeckt; schreibgeschützte Detailansicht wie die Live-Ansicht); je Eintrag „Löschen“ (mit Rückfrage), „Aktualisieren“ und „Zur Live-Ansicht“, die beiden letzten nur solange das Turnier existiert und die Frist läuft. „Aktualisieren“ erneuert die gemeinsame Kopie für alle Verweise; automatisch wird nichts abgeglichen. Kein Push, keine Mail zur Frist, keine Vorwarnung beim Löschen eines Turniers (der Löschhinweis verweist aufs Archiv). Konto gelöscht → Verweise weg; die Kopie verschwindet mit dem letzten Verweis (sonst täglicher Cron). Keine automatische Bereinigung, weiche Obergrenze 1000 Einträge je Konto. Bekannte Einschränkung: Die Änderungs-Revision steigt erst nach dem Schreibzugriff. Wird genau in diesem Moment archiviert, kann die Kopie den unmittelbar vorherigen Stand behalten; das nächste Archivieren oder „Aktualisieren“ zieht sie nach. Bewusst nicht geschlossen (Entscheidung 2026-12-01), weil das ein Erhöhen der Revision in derselben Transaktion wie jeder Schreibzugriff erfordern würde. |
| E-38 | Kann die Turnierleitung Meldefrist, Kapazität und Warteliste eines verbundenen Turniers noch ändern? | Ja (Entscheidung 2026-12-01, Anlass: Meldefrist nach Ablauf verlängern, um Wartelistenplätze anzunehmen). Die **Anmeldeeinstellungen gehören PTM Online**, auch wenn das Turnier mit einem Turnierdokument verbunden ist: Meldefrist, „Anmeldung möglich ab“, „Max. Meldungen“, Warteliste und automatisches Nachrücken, Freigabe durch die Turnierleitung, Pflichtangaben (Telefon, Lizenz), Teamname, Teilnehmerfragen, Startgeld/Währung/Tarife und öffentliche Meldeliste. Sie sind online über **„Anmeldung bearbeiten“** (zusammen mit Status und Sichtbarkeit, `PUT /api/tournaments/:id/registration-settings`) bis zum Turnierstart änderbar; ab `running`/`finished` gesperrt. Berechtigt sind Ersteller, Mitverwalter und Admin. Nebenwirkungen wie beim normalen Bearbeiten (mehr Plätze oder neu eingeschaltetes Nachrücken lassen die Warteliste nachrücken, E-29; niemand wird verdrängt). Der Schreibauftrag **Eckdaten** aus PTM überträgt diese Felder nicht und überschreibt sie online nicht; PTM zeigt Kapazität und Anmeldeschluss nur an. Die übrigen Eckdaten (Name, Datum, Ort, System, Formation …) bleiben bei verbundenen Turnieren online gesperrt. Eine Obergrenze für die Warteliste ist nicht Teil dieser Entscheidung. Umgesetzt in PTM Online. |
| E-39 | Kann ein Teilnehmer sein Turnier als Datei teilen? | Ja, über **„Als PDF teilen“** in der Live-Ansicht und im Archiveintrag, sobald Partien gespielt sind (Entscheidung 2026-12-01). Das PDF entsteht im Browser im Stil der Endrangliste (A4, Vereinslogo links, PTM-Logo oben rechts, Fußzeile „Pétanque Turnier Manager Online · ptmonline.org · Seite x / y“): Seite 1 mit Kopf, eigenem Ergebnis (Team, Teamnummer, Platz von N, Bilanz) und den eigenen Partien in Rundenfolge, danach die vollständige Rangliste mit allen Namen wie in der Live-Ansicht und hervorgehobenem eigenem Team (bei KO keine Rangliste, wie in der Live-Ansicht). Während des Turniers als „Zwischenstand nach Runde X“, danach als „Endstand“. Am Handy über das System-Teilen als Datei, sonst als Download; verlangt der Browser eine frische Nutzeraktion, steht das fertige PDF hinter „Jetzt teilen“ bereit. Begleittext: Ergebnis und – nur bei öffentlicher Turnierseite – deren Link, **nie** der persönliche Live-Link. Funktioniert auch ohne Konto über den persönlichen Link und bei gelöschten Turnieren aus der Archivkopie. Dateiname `JJJJ-MM-TT_turnier_team.pdf`. Umgesetzt in PTM Online. Bei **Maastrichter** ist die Rangliste nur die Vorrunde: Der Platz heißt dort ausdrücklich „Vorrunde“, das Finalergebnis steht getrennt („Sieger A-Finale“ bzw. die letzte Finalrunden-Partie), die Rangliste trägt wie die Endrangliste den Block „Sieger der KO-Runden“ – im PDF, im Begleittext, in der Live-Ansicht („Mein Platz (Vorrunde)“) und in der Archivliste. |
| E-40 | Wie lange kann die Turnierleitung ein verbundenes Turnier online pflegen? | **Bis zum Start** (Entscheidung 2026-12-02). Anlass: Nach Anmeldeschluss ließen sich bei verbundenem Dokument keine Spielernamen mehr korrigieren, obwohl das Turnier noch nicht lief. **Sperre:** Maßgeblich ist allein der Start aus dem Dokument (`running` bzw. `desktop_execution`), nicht der Anmeldeschluss; die Frist regelt nur neue Anmeldungen von Spielern. Online pflegbar sind bis dahin Namen, Verein, Lizenz, Teamname, Besetzung, Rückzug, neue Meldungen und CSV-Import (E-36), und zwar nur durch Turnierersteller, Mitverwalter und Admins (Spieler ändern ihre Anmeldung nicht selbst). Gestartet bleibt gestartet: Löscht die Turnierleitung lokal alle Runden, wird online nicht wieder freigegeben; frei wird die Pflege nur durch Trennen oder online „Laufstatus zurücksetzen“ (nur ohne Ergebnisse, E-23). Bei Supermêlée gilt das je Spieltag, weil jeder Spieltag ein eigenes Online-Turnier ist (E-25). Nach dem Start sind die Aktionen in „Anmeldungen“ online deaktiviert, mit Hinweis statt Fehlermeldung beim Speichern; Korrekturen erfolgen im Dokument und gehen per Sync online. **Dokument ist Master:** Bei beidseitiger Änderung gewinnt das Dokument (E-16). **Automatische Übernahme in PTM:** Online geänderte und neue Meldungen sowie Rückzüge holt PTM vor dem Start ohne manuellen Abgleich ins Dokument, ausgelöst durch das Sofort-Signal (`PtmOnlineAenderungsKanal`, entprellt) und einmal beim Öffnen des verbundenen Dokuments. Die Übernahme folgt den Regeln des manuellen Abgleichs, läuft aber still im Hintergrund: eingabeschonend, ohne eigenen Rückgängig-Eintrag, ohne ProcessBox. Konflikte kommen wie bisher in die Konfliktliste, die Sidebar weist darauf hin; statt Dialogen gilt bei einem Fork der Halt-Zustand (Infoleiste, Sidebar), Hinweise stehen in Sidebar und Protokoll; „Online-Anmeldung schließen?“ bietet nur der manuelle Abgleich an. **Pflichtabruf vor Runde 1:** Beim Erzeugen der ersten Runde holt PTM die Anmeldungen zuerst synchron ab und übernimmt sie (`PtmOnlineSpielrundeSync.abgleichen`). Ist PTM Online nicht erreichbar, fragt PTM, ob die Runde ohne Abgleich erzeugt werden soll; bleiben nach der Übernahme Konflikte offen, wird keine Runde erzeugt. |
| E-41 | Startet der Schnellstart das Turnier sofort? | **Nein** (Entscheidung 2026-12-02). Anlass: Ein sofort gestartetes Schnellstart-Turnier ließ keine Selbstanmeldung zu, die Turnierleitung musste alle Meldungen selbst erfassen. Der Schnellstart legt das private Turnier mit Status `registration` und **ohne Startzeit** an (mit „jetzt“ als Beginn schlösse der automatische Anmeldeschluss nach E-02 die Selbstanmeldung sofort; ohne Startzeit bleibt sie bis zum Ende des Turniertags bzw. bis zum Start offen) und aktiviert serverseitig im selben Request den Freigabelink; danach führt er in „Turnier starten“. Dort erfasst die Turnierleitung Meldungen (einzeln oder per CSV, E-36), und der Bereich **„Selbstanmeldung“** zeigt den QR-Code des festen Links `/q/…`, über den Spieler sich auf der Turnierseite selbst anmelden (gleiche Regeln wie bei jedem privaten Turnier mit Freigabelink). Der Bereich erscheint bei **jedem** Turnier mit offener, nicht geschlossener und nicht erst zeitgesteuert ausstehender Anmeldung, nicht nur beim Schnellstart; verbundene Turniere aus dem Turnierdokument bleiben außen vor. Neben „Turnier starten“ steht die Zahl der bestätigten Meldungen; neue Selbstanmeldungen kommen über den vorhandenen Live-Socket ohne Neuladen. „Turnier starten“ schließt die Selbstanmeldung, danach meldet nur noch die Turnierleitung nach (E-30). Bestehende Schnellstart-Turniere bleiben unverändert. |
| E-42 | Woran erkennt ein Teilnehmer, dass die Turnierleitung Live-Ansicht oder Ergebnismeldung nicht freigeschaltet hat? | Die Live-Ansicht nennt die **Turnierleitung ausdrücklich als Urheber** (Entscheidung 2026-12-03). Ohne Freischaltung der Live-Ansicht: orange Box „Live-Ansicht von der Turnierleitung nicht freigeschaltet“ (Kopf, Ansage und Timer bleiben sichtbar). Live-Ansicht an, Ergebnismeldung aus: bei der offenen Partie eines laufenden Turniers orange Box „Ergebnismeldung von der Turnierleitung nicht freigeschaltet – Bitte melde dein Ergebnis direkt bei der Turnierleitung.“ statt des Meldeformulars. Fälle, die keine Entscheidung der Turnierleitung sind, behalten eigene, neutrale Hinweise: Trip-Tête (Turniersystem ohne Spielermeldung) und Durchführung im Turnierdokument ohne verbundenes Dokument (praktisch nur Altdaten). |
| E-43 | Was sehen Teilnehmer, wenn ein Turnier komplett offline gespielt wird (weder online gestartet noch mit einem Turnierdokument verbunden)? | Einen **Hinweis statt „Noch nicht begonnen“** (Entscheidung 2026-12-03). Anlass: Ohne Online-Start bleibt das Turnier online in `registration`; die Live-Ansicht sah bis zum automatischen Beenden (48 Stunden, `finishStaleTournaments`) aus, als hätte es nicht begonnen, danach „Beendet“ ohne jedes Ergebnis. Beides: (a) **Turnieroption** „Turnier wird offline durchgeführt (ohne Online-Start und ohne verbundenes Turnierdokument)“ im Turnierformular beim Anlegen und Bearbeiten, unter dem Hinweis zur Live-Ansicht (`tournament_options.offline_execution`, Standard aus; nicht bei verbundenen, laufenden oder beendeten Turnieren). Ist sie gesetzt, zeigt die Live-Ansicht „Turnier ohne Live-Daten – Die Turnierleitung führt dieses Turnier offline durch …“ ohne Status-Badge, nach Turnierende „… hat dieses Turnier offline durchgeführt. Ergebnisse und Rangliste gibt es bei der Turnierleitung.“ Solche Turniere erscheinen **nicht** in „Meine Live-Turniere“ und werden nicht unter „Auf diesem Gerät gemerkt“ gespeichert; der persönliche Link funktioniert weiter. (b) **Automatisch** ohne Option: Ist der angesetzte Beginn vorbei (ohne Startzeit: Ende des Turniertags) und das Turnier weder gestartet noch verbunden, zeigt die Live-Ansicht „Turnier nicht online gestartet“; ein beendetes Turnier ohne Runden „Keine Live-Daten“. Die Option wird **automatisch zurückgenommen**, sobald das Turnier online gestartet, aus einem Turnierdokument gestartet oder mit einem Dokument verbunden wird – dann gilt die normale Live-Ansicht. |
| E-44 | Wann ist der Freigabe-Link eines privaten Turniers aktiv? | **Sofort** (Entscheidung 2026-12-03, erweitert E-41 vom Schnellstart auf alle privaten Turniere). Anlass: Private Turniere sind nur über den Freigabe-Link erreichbar; ohne Link zeigte die Turnierseite „Das Turnier ist privat und der Freigabe-Link ist nicht aktiv …“, und von 8 offenen privaten Turnieren hatten nur 3 einen Link. Der Link wird angelegt beim Anlegen eines privaten Turniers, beim Duplizieren eines privaten Turniers und beim Umstellen auf privat (Turnierformular, Anmeldeeinstellungen, „Status und Sichtbarkeit“). Ein bereits privates Turnier bleibt beim Bearbeiten unberührt: Ein von der Turnierleitung deaktivierter Link lebt nicht wieder auf. Bestehende private Turniere ohne Link bleiben so, bis die Turnierleitung „QR-Code“, „Turnier teilen“, „Flyer erstellen“ oder „Freigabe-Link aktivieren“ nutzt. |


### Zustandsmodell

```
Entwurf ── freigeben ──> öffentlich / privat ── Anmeldung öffnen ──> Anmeldung aktiv    
                                                                |    
                                  Anmeldung schließen <─────────+    
                                                                |    
PTM: Check-in und Vorabprüfung ── erste Runde ──> running ──> abgeschlossen    
                                                    |    
                                      keine neuen Online-Anmeldungen
```

`privat` beschreibt die Sichtbarkeit, nicht die Möglichkeit zur Anmeldung. `running` sperrt dagegen ausnahmslos jede neue Online-Anmeldung.

Ergänzende Übergänge:

- `running` wird nie automatisch zurückgenommen. Wird die erste Runde in PTM gelöscht, bleibt das Online-Turnier `running`. Nur Turnierersteller, Mitverwalter oder Admin können `running` ausdrücklich zurücksetzen, solange online noch kein Rundenergebnis vorliegt (E-23); die Anmeldung öffnet sich dadurch nicht automatisch wieder.

- Ab dem Verbinden ist das Turnierdokument Master (E-28): Ein verbundenes Turnier wird nur aus dem Dokument gestartet; Start und Auslosung in PTM Online sind gesperrt.

- `abgeschlossen` ist ein Endzustand. Ein abgeschlossenes Turnier ist nicht anmeldbar und nicht neu verbindbar, auch nicht über eine Wiederherstellung.

- PTM Online schließt ein laufendes Turnier 48 Stunden nach dem angesetzten Beginn automatisch ab, auch wenn es mit einem Dokument verbunden ist.

- Die Rückkehr von `öffentlich/privat` zu `Entwurf` ist nur ohne bestehende aktive Anmeldungen zulässig; stornierte und abgelehnte zählen nicht.

- Anmeldestatus: `pending` → `confirmed` oder `waitlist` durch Bestätigung bzw. Kapazität; `pending` → `rejected` nur über „Ablehnen“ (E-26); jede aktive Anmeldung → `cancelled` durch Storno. Aktiv sind `pending`, `confirmed` und `waitlist`.

## Identitäten und Mapping-Tabelle

Es gibt drei Schlüssel mit klar getrennten Aufgaben:

| Schlüssel | Vergeben durch | Zeitpunkt | Identifiziert | Lebensdauer |
| - | - | - | - | - |
| **Online-Anmeldungs-ID** | PTM Online | im Moment der Online-Anmeldung (schon im Status „offen“, vor der Bestätigung) bzw. bei der Online-Anlage einer lokalen Meldung durch den Abgleich | die Anmeldung, also Team oder Einzelperson, systemübergreifend | unveränderlich, auch bei Namens- oder Besetzungsänderungen, Storno und Wiederbestätigung; unabhängig von Benutzer-IDs – auch eine Anmeldung ohne Konto (Gast) hat sie, und das Verknüpfen oder Lösen von Konten ändert sie nicht |
| **Lokale UUID** | PTM | sofort beim Erfassen einer lokalen Meldung (auch offline, auch vor der Verbindung) bzw. beim Import einer Online-Anmeldung | die Meldung im PTM-Dokument | unveränderlich innerhalb des Dokuments; ein neues Dokument (KP-08) vergibt neue UUIDs |
| **Benutzer-ID** | PTM Online | bei der Registrierung eines Kontos | eine registrierte Person | unveränderlich, auch bei E-Mail-Änderung |

Die Online-Anmeldungs-ID ist der systemübergreifende Schlüssel der Meldung und trägt die Live-Ansicht (E-21). Die lokale UUID existiert, damit eine Meldung schon vor der ersten Online-Anlage eindeutig ist. Sie dient beim Anlegen online als **Idempotenzschlüssel**: Der Server speichert sie pro Turnier eindeutig zur neuen Anmeldung. Ein wiederholter Anlageversuch mit derselben UUID liefert die bestehende Online-Anmeldungs-ID zurück, statt eine zweite Anmeldung zu erzeugen (A-13).

**Wie die Zuordnung entsteht:**

- **Online-Anmeldung → PTM:** Beim Import vergibt PTM eine UUID und schreibt sofort die Zeile UUID ↔ Online-Anmeldungs-ID.
- **Lokale Meldung → PTM Online:** PTM vergibt die UUID beim Erfassen; die Spalte Online-Anmeldungs-ID bleibt leer. Der Abgleich sendet die UUID mit, erhält die Online-Anmeldungs-ID und trägt sie ein.
- **Mêlée-Übernahme:** Jede Einzelanmeldung hat ihre eigene Zeile (UUID ↔ Online-Anmeldungs-ID). Das daraus gebildete Team in der Meldeliste erhält eine eigene lokale Team-UUID ohne Online-Anmeldung. Die Mapping-Tabelle hält zusätzlich die Teamzuordnung Team-UUID → Online-Anmeldungs-IDs der Einzelanmeldungen; diese Teamzuordnung wird übertragen (KP-18).

**Inhalt der Mapping-Tabelle im Blatt `PTMOnline Sync`:**

| Ebene | Felder |
| - | - |
| Dokument | Online-Turnier-ID, Dokument-ID, Lease-Token, Schreibzähler (E-24), letzter erfolgreicher Sync-Zeitpunkt, Pause-Status, Puffer ausstehender Übertragungen (T-09), ausstehender `running`-Übergang (KP-05) |
| Meldung (eine Zeile pro Meldung) | lokale UUID; Online-Anmeldungs-ID (leer bis zur Online-Anlage); Herkunft (online/lokal); Anmeldeeinheit (Einzel/Team); zuletzt abgeglichener Online-Status; zuletzt abgeglichener Name; Revision für den Check-in-Push; Vermerke („lokal entfernt“, „online storniert“, „online Warteliste“, „nach Turnierstart eingegangen“, „Konflikt“, „unvollständig“); ausstehende Aufträge (z. B. „online stornieren“) |
| Person (eine Zeile pro Personen-Slot einer Meldung) | lokale UUID der Meldung, Slot-Nummer, zuletzt abgeglichener Name, Benutzer-ID (leer bei Gästen und lokal erfassten Personen, E-19) |
| Mêlée-Teamzuordnung | Team-UUID der Meldeliste → Liste der Online-Anmeldungs-IDs der Einzelanmeldungen |

Nicht in der Mapping-Tabelle stehen Kontakt- und Slot-E-Mails, Tarif und Antworten auf Online-Fragen (Datenhoheit PTM Online). Die Tabelle ist technisch, nicht frei editierbar und wird nicht als Erfassungsblatt verwendet (A-12, T-15, T-17, T-18). Weil der Blattschutz in LibreOffice umgangen werden kann, muss PTM die Zuordnung UUID ↔ Online-Anmeldungs-ID aus dem Server wiederherstellen können: Der Server kennt die UUIDs als Idempotenzschlüssel (T-21).

### Auftragsmatrix der Sync-Schreibaufrufe

| Operation | Auftrags-ID | Schreibzähler | Lease/Dokument |
| - | - | - | - |
| Erstverbindung | stabile Verbindungs-Auftrags-ID, vor dem Senden im Sync-Blatt gespeichert | Ausnahme: Es gibt noch keinen Zähler; eine neue Bindung setzt ihn auf 0, eine Wiederholung liefert den aktuellen Stand | wird erzeugt |
| Übernahme | Übernahme-Auftrags-ID | Ausnahme: setzt den Zähler auf 0 | wird ersetzt |
| Trennen, Start, Anlage/Änderung einer Anmeldung, Teilnahme/Setzposition, Runde, Rangliste, Eckdaten, Spieleinstellungen (E-28), Mêlée-Teamzuordnung, Online-Storno einer lokal gelöschten Meldung, Entscheidungsprotokoll, Schließen der Online-Anmeldung | ja | ja | ja |
| Lesende Aufrufe (Turnierliste, Anmeldungen, Zuordnung) | nein | nein | beim Wiederherstellen der Zuordnung lesend geprüft |

**Kompatibilitätsspiegel:** Online sind die Personen-Slots führend. Die bisherigen festen Personen- und Benutzer-ID-Felder einer Anmeldung (Spieler, Partner, Partner 2) werden als Spiegel der Slots 1–3 in derselben Transaktion mitgeschrieben, bis sie in einem späteren Projekt abgelöst werden.

## Kritische Pfade

Jeder kritische Pfad beschreibt einen End-to-End-Ablauf zu einer Produktentscheidung (E-xx). Aufgeführt sind die Stellen, an denen Daten verloren gehen, doppelt entstehen oder falsch zugeordnet werden können, sowie das verbindliche Verhalten dort. „Bruchstelle“ bezeichnet den Punkt, an dem der Pfad durch Netz, Nebenläufigkeit oder Bedienfehler abweichen kann. Jede Bruchstelle braucht einen Prüffall.

### KP-01 Sichtbarkeit öffentlich/privat (E-01, A-17, T-11)

**Ablauf:** Entwurf anlegen → als öffentlich oder privat freigeben → bei privat Freigabelink erzeugen und verteilen → Anmeldung öffnen.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Freigabelink wird widerrufen, während eine Person das Formular geöffnet hat | Das Absenden wird serverseitig abgelehnt („Link nicht mehr gültig“). Es entsteht keine Anmeldung. Bestehende Anmeldungen über den alten Link bleiben gültig. | P-19 |
| Privates Turnier wird öffentlich | Das Turnier wird ab sofort gelistet. Ein bestehender Freigabelink bleibt bis zum Widerruf gültig. | P-20 |
| Öffentliches Turnier wird privat | Es verschwindet aus Suche und Listen. Bestehende Anmeldungen und die Live-Ansicht der angemeldeten Konten bleiben erhalten. Neue Anmeldungen sind nur noch über einen Freigabelink möglich. | P-20 |
| Freigabelink eines Entwurfs | Der Link darf die Vorschau zeigen, aber keine Anmeldung annehmen (E-01). | P-21 |
| Rückkehr zu Entwurf mit bestehenden Anmeldungen | Der Server lehnt ab und nennt die Anzahl der Anmeldungen. | P-21 |


### KP-02 Beginn der Online-Anmeldung (E-02)

Dieser Pfad gilt für Anmeldungen über das öffentliche Formular, den Freigabelink, manuelle Anlage in der Weboberfläche und die öffentliche API. Die Online-Anlage lokaler Meldungen durch das verbundene PTM-Dokument ist ein eigener Zugangsweg mit eigenen Regeln (KP-04, T-24).

**Ablauf der Serverprüfung beim Absenden, in dieser Reihenfolge; die erste fehlschlagende Bedingung bestimmt die Meldung:**

1. Turnier existiert und ist nicht gelöscht.

2. Status ist nicht `draft`, `running` oder `abgeschlossen`.

3. Zugriff: Bei einem öffentlichen Turnier genügt die normale URL, bei einem privaten ist ein gültiger, nicht widerrufener Freigabelink nötig.

4. Die Anmeldung ist geöffnet, ein gegebenenfalls gesetzter Anmeldeschluss ist nicht überschritten, und der angesetzte Turnierbeginn ist noch nicht erreicht (automatischer Anmeldeschluss, E-02).

5. Die Anmeldeeinheit stimmt (E-20): genau eine Person bei Supermêlée, Mêlée und Tête-à-tête, sonst 2 Personen bis zur Formationsstärke.

6. Doppelbelegung: Steht eine Benutzer-ID eines Personen-Slots bereits in einer anderen aktiven Anmeldung dieses Turniers, wird die Anmeldung trotzdem angenommen, aber beide Anmeldungen werden als Konflikt markiert (KP-06 b). Das absendende Konto erfährt davon nichts (E-22). Das absendende Konto selbst zählt nur, wenn es in einem Slot steht; ein Konto darf beliebig viele Teams anmelden.

7. Die Kapazität ist nicht erschöpft; andernfalls kommt die Anmeldung auf die Warteliste, falls aktiviert, sonst wird sie abgelehnt. Wird später ein Platz frei, rückt die Warteliste automatisch nach (E-29).

Alle Prüfungen und das Anlegen der Anmeldung laufen in einer atomaren Operation (T-12). Eine clientseitige Prüfung ist nur Komfort.

### KP-03 Verbinden eines Dokuments (E-03, A-01, A-02, T-01)

| Online-Zustand | Verbinden |
| - | - |
| Entwurf, öffentlich, privat, Anmeldung offen oder geschlossen | zulässig, wenn System und Anmeldeart passen und das Konto berechtigt ist |
| bereits mit einem anderen Dokument verbunden | nur über die Übernahme nach KP-08 |
| `running` | nur als ausdrückliche Wiederherstellung mit Warnung (KP-08) |
| abgeschlossen | nicht zulässig; das Turnier erscheint nicht in der Auswahlliste |


**Bruchstellen:** Zwei Dokumente verbinden gleichzeitig (P-08). Die Verbindung gelingt serverseitig, aber die Antwort geht verloren: Der erneute Versuch desselben Dokuments muss als dieselbe Verbindung erkannt werden (gleiche Dokument-ID) und darf nicht als Fremdbindung gelten (P-22).

### KP-04 Offline-Meldungen und Abgleich (E-04, A-05, A-13)

**Ablauf:** Meldeliste erzeugen → lokale Meldungen erfassen (jede erhält sofort eine UUID) → verbinden → erster Abgleich: Online-Import und Anlage der lokalen Meldungen → weitere Abgleiche → letzter Abgleich vor dem ersten Rundenstart.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Lokale Meldungen vor der Verbindung | Sie bleiben lokal und werden erst beim ersten Abgleich nach der Verbindung online angelegt. Die Verbindung selbst importiert und exportiert nichts. | P-23 |
| Abbruch mitten im Abgleich (Netz, LibreOffice beendet) | Bereits angelegte Online-Anmeldungen werden beim Wiederholen über die UUID als Idempotenzschlüssel wiedererkannt. Der letzte Sync-Zeitpunkt bleibt unverändert (T-08). | P-06 |
| Online-Kapazität ist erschöpft oder Anmeldeschluss erreicht, lokal wird nachgemeldet | Eine lokale Meldung der Turnierleitung ist eine bewusste Entscheidung. Über den lease-gebundenen PTM-Zugangsweg (T-24), nicht über KP-02, wird sie online als bestätigt angelegt, auch über die Kapazität hinaus und nach Anmeldeschluss, solange das Turnier nicht `running` ist. Der Server kennzeichnet sie atomar mit `over_capacity` und protokolliert das; und in der Zusammenfassung als „über Kapazität“ ausgewiesen. In der öffentlichen Teilnehmerliste erscheint sie als „Nachmeldung der Turnierleitung“, damit Wartende die Abweichung nachvollziehen können. | P-24 |
| Letzter Abgleich ohne Netz | PTM zeigt, wann zuletzt erfolgreich abgeglichen wurde, und verlangt eine ausdrückliche Bestätigung. Die Bestätigung wird im Sync-Blatt protokolliert. | P-25 |


### KP-05 Turnierstart (E-05, E-13, A-08, A-18, T-12)

**Ablauf:**

1. Die Turnierleitung wählt „Erste Runde starten“.

2. Vorabcheck, nur lesend, angezeigt in der gesammelten Konfliktliste (A-29): Fehlen bestätigte Online-Anmeldungen lokal? Gibt es offene Konflikte (KP-06)? Bei Mêlée-Anmeldung: Wurde der Schritt „Mêlée-Übernahme“ ausgeführt, und gibt es eingecheckte Personen ohne Team (KP-18)?

3. Bei Abweichung: sichtbare Entscheidung „Abbrechen und passende Aktion ausführen“ (abgleichen, Konflikt auflösen oder Mêlée-Übernahme) oder „Trotzdem starten“.

4. Die Runde wird lokal ausgelost. Das geschieht sofort und unabhängig vom Netz.

5. Asynchron als **erster** Schreibvorgang: Online-Status atomar auf `running` setzen. Das sperrt neue Anmeldungen. Ausnahme: Lokal erfasste Meldungen, die noch nicht online angelegt sind, legt PTM unmittelbar vor dem Vorabcheck synchron mit kurzem Zeitlimit an (Dokument ist Master, Online soll beim Start denselben Stand haben). Erst danach folgt `running`.

6. Danach Teilnahme, Setzpositionen und Runde übertragen.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Kein Netz beim Start | Das Turnier läuft lokal, online ist die Anmeldung aber noch offen. PTM merkt sich „`running` ausstehend“ und setzt es bei der nächsten Verbindung vor allen anderen Schreibvorgängen. PTM zeigt dauerhaft sichtbar: „Online-Anmeldung noch offen – Turnierstart nicht übertragen“. Spätestens zum angesetzten Turnierbeginn schließt PTM Online die Anmeldung ohnehin selbst (E-02). | P-26, P-65 |
| Online-Anmeldungen zwischen lokalem Start und online gesetztem `running` | Sie werden angenommen, aber mit „nach Turnierstart eingegangen“ markiert, nie automatisch importiert und der Turnierleitung beim nächsten Abgleich gesondert gezeigt. Die Turnierleitung entscheidet: übernehmen (die bestehende Online-Anmeldung wird mit einer lokalen Meldung verknüpft; es entsteht keine neue Online-Anmeldung, E-13) oder stornieren. | P-26 |
| Vorbeugung | PTM bietet beim manuellen Abgleich an, die Online-Anmeldung zu schließen, sobald der Check-in ansteht: Die Anmeldung ist online noch offen, und der Turniertag ist erreicht oder lokal ist bereits jemand eingecheckt. Das Schließen ist ein gezählter Schreibauftrag (`PUT /api/sync/tournaments/{id}/registration-closed`); ohne Netz wird er nachgeholt, wieder geöffnet wird in PTM Online. | P-73 |
| Beim lokalen Start liegen noch nicht gesendete Aufträge aus der Zeit vor dem Start im Puffer | PTM dokumentiert diese Aufträge im Sync-Blatt als „verworfen“ (Auftrags-ID, Zähler, Art, Grund) und sendet sie nie mehr. Danach wird der `running`-Auftrag mit dem nächsten Zähler gespeichert; er ist der einzige Auftrag, der auch während einer Pause gesendet werden darf. Noch nicht online angelegte lokale Meldungen legt der Start vorher synchron an (Schritt 5); scheitert das ohne Netz, legt der Hintergrund-Abgleich sie nach dem Start an (A-05). Den vollständigen Stand von Teilnahme und Setzpositionen überträgt anschließend ein neuer Status-Auftrag mit höherem Zähler. | P-26, P-58 |
| Sync ist beim Start pausiert | Behandlung wie „kein Netz beim Start“: `running` bleibt ausstehend. Der Vorabcheck weist ausdrücklich darauf hin, dass die Online-Anmeldung offen bleibt, und bietet an, trotz Pause nur den Übergang zu `running` zu senden. | P-58 |
| Erste Runde wird lokal gelöscht | `running` bleibt online bestehen, die Anmeldung bleibt geschlossen (siehe Zustandsmodell). | P-27 |
| Versehentlicher Start, z. B. Testlauf vor der Veröffentlichung | PTM hat vor dem ersten `running` gewarnt. Solange online kein Rundenergebnis vorliegt, können Turnierersteller, Mitverwalter oder Admin `running` online zurücksetzen (E-23). | P-64 |
| Lease beim Start ungültig (Übernahme durch ein anderes Dokument) | Die lokale Runde bleibt gültig. Schreibvorgänge werden abgewiesen, und PTM zeigt „Dieses Dokument ist nicht mehr verbunden“ (A-16). | P-15 |


### KP-06 Doppelte und dreifache Erfassung (E-06, A-07)

| Variante | Erkennung | Verbindliches Verhalten | Prüffall |
| - | - | - | - |
| a1) *(greift erst mit Erweiterung EW-01, weil PTM vorher keine Benutzer-IDs lokal erfasst)* Dasselbe Team online **und** lokal erfasst, alle Personen mit Benutzer-ID | Beim Abgleich: Die lokale Meldung ohne Online-ID hat genau dieselbe Menge an Benutzer-IDs wie eine Online-Anmeldung, die noch keiner UUID zugeordnet ist. | Automatisch verknüpfen: Die UUID erhält die Online-ID, es entsteht keine zweite Anmeldung. In der Zusammenfassung als „verknüpft“ ausgewiesen. | P-43 |
| a1') *(Erweiterung EW-01)* Benutzer-IDs überschneiden sich nur teilweise | Mindestens eine gemeinsame Benutzer-ID, aber unterschiedliche Besetzung | Keine automatische Wirkung. Anzeige „möglicherweise dasselbe Team mit geänderter Besetzung“. Die Turnierleitung wählt „verknüpfen“ (die Besetzung wird nach E-16 abgeglichen) oder „getrennt“ (dann gilt c) für die gemeinsamen Personen). | P-48 |
| a2) Dieselbe Person oder dasselbe Team online **und** lokal erfasst, bevor abgeglichen wurde (in dieser Ausbaustufe der Regelfall, weil lokal erfasste Personen keine Benutzer-ID haben) | Beim Abgleich: Die lokale Meldung ohne Online-ID hat dieselben normalisierten Spielernamen wie eine Online-Anmeldung, die noch keiner UUID zugeordnet ist, und keine widersprechende Benutzer-ID. | Weder anlegen noch importieren. Beide werden als „möglicherweise identisch“ gezeigt. Die Turnierleitung wählt entweder „verknüpfen“ (die UUID erhält die Online-ID, die Online-Daten bleiben führend für E-Mail und Tarif) oder „bewusst getrennt“ (danach normale Anlage bzw. normaler Import). Ausnahme Supermêlée-Spielerpool: dort wird ohne Rückfrage verknüpft (E-25). Zusätzlich zeigt PTM ähnliche Namen (Schreibvarianten wie „Müller“/„Mueller“, vertauschte Vor- und Nachnamen) als Hinweis ohne Wirkung an. | P-28 |
| b) Eine Person mit Konto steht in mehreren Anmeldungen (von wem auch immer eingetragen, online oder lokal durch die Turnierleitung) | Serverseitig über die Benutzer-ID zusammen mit dem normalisierten Personennamen in allen Personen-Slots (gleiche Benutzer-ID mit anderem Namen ist eine andere Person mit gemeinsamer Adresse, E-06); das absendende Konto zählt nur, wenn es selbst in einem Slot steht | Online: Die zweite Anmeldung wird angenommen; beide Anmeldungen werden als Konflikt markiert, die betroffene Person erhält eine Postbox-Nachricht, und die Turnierleitung löst den Konflikt auf. Keine harte Ablehnung, damit ein Fremder niemanden durch Eintragen aus einem Turnier aussperren kann; das absendende Konto erfährt nichts über die Belegung (E-22). Lokal erfasste Personen haben in dieser Ausbaustufe keine Benutzer-ID; dort gilt nur der Namenshinweis nach c). Mit EW-01 warnt PTM bereits bei der Erfassung, wenn dieselbe Benutzer-ID schon in der Meldeliste steht. | P-29, P-44 |
| b') Mehrfachanmeldung ohne Konto bzw. als Gast | Nur über Namen oder E-Mail, also unsicher | Die Anmeldung wird angenommen und für die Turnierleitung als „möglicherweise doppelt angemeldet“ markiert, ohne automatische Wirkung. Ausnahme: Eine Selbstanmeldung mit genau derselben Besetzung wie eine aktive Anmeldung (alle Personen mit gleichem normalisierten Namen und gleicher Slot-E-Mail, die erste Person mit E-Mail) wird mit „Diese Anmeldung liegt für dieses Turnier bereits vor“ abgewiesen, statt eine Dublette anzulegen (Entscheidung 2026-10-25, Issue #31: erneutes Absenden, weil die eigene Anmeldung nicht sichtbar war). Weil nur die vollständig gleiche Besetzung zählt, kann niemand eine Person durch Eintragen in ein anderes Team aussperren (vgl. b). Turnierleitung und Turnierdokument sind ausgenommen; nach Absage oder Ablehnung ist eine neue Anmeldung möglich. | P-29, P-86 |
| c) Eine Person steht in mehreren Teams (online, lokal oder gemischt) | Gleiche Benutzer-ID in PTM und online; ohne Konto gleicher normalisierter Name (nur Hinweis) | Alle betroffenen Meldungen werden als Konflikt markiert. Check-in ist möglich, aber die Auslosung schließt Konfliktmeldungen aus, bis die Turnierleitung eine davon storniert oder den Konflikt als „verschiedene Personen“ auflöst. | P-30 |


### KP-07 Online-Turnier wird gelöscht (E-07)

**Ablauf:** Löschen in PTM Online → Bestätigungsdialog nennt verbundenes Dokument, Anzahl der Anmeldungen, Turnierstatus und das Ende der Live-Ansicht → Löschen → Server hinterlässt einen Löschnachweis (Tombstone) mit Turnier-ID und Zeitpunkt → PTM erhält beim nächsten Aufruf den eindeutigen Code `tournament_deleted`.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| PTM erhält 404, 403 oder einen Netzfehler | Das gilt **nicht** als Löschung. Nur der ausdrückliche Code `tournament_deleted` beendet die Verbindung. Sonst droht ein unbeabsichtigtes Archivieren. | P-31 |
| Löschung während `running` | Zusätzliche Warnung „Turnier läuft“. Löscht nicht der Turnierersteller selbst, erhält er eine Benachrichtigung (T-22). Das lokale Turnier läuft weiter, Schreibvorgänge werden gesperrt, und das Sync-Blatt wird archiviert. | P-31 |
| Angemeldete Teilnehmer | Ihre Anmeldungen verschwinden; die Live-Ansicht zeigt „Turnier wurde vom Veranstalter gelöscht“ statt eines Fehlers. | P-31 |


### KP-08 Lokales Dokument gelöscht oder verloren – Wiederaufsetzen (E-08, A-19)

**Ablauf:**

1. Neues PTM-Turnier mit gleichem System anlegen und Meldeliste erzeugen.

2. „Mit Online-Turnier verbinden“ → das gebundene Turnier ist mit dem Hinweis „bereits verbunden seit …, letzter Sync …“ sichtbar.

3. „Verbindung übernehmen“ → Verlusthinweis: Alle lokalen, nie abgeglichenen Meldungen und Check-ins nach dem letzten Sync sind verloren.

4. Ausdrückliche Bestätigung → der Server ersetzt Bindung und Lease atomar (A-19). Führt nicht der Turnierersteller die Übernahme aus, erhält er eine Benachrichtigung (T-22).

5. Abgleich → bestätigte Online-Anmeldungen werden importiert, alle ohne Check-in. Weil das Dokument ab dem Verbinden Master ist (E-28), setzt derselbe Abgleich die Online-Teilnahme auf den lokalen Stand zurück: Online noch eingecheckte Meldungen gelten danach auch online als nicht eingecheckt (Entscheidung vom 2026-11-16).

6. Die Turnierleitung wiederholt den Check-in.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Die alte Datei taucht wieder auf (Backup, zweiter Laptop) | Alle ihre Schreibvorgänge werden abgewiesen. PTM meldet „nicht mehr verbunden“ und bietet **keine** automatische Rückübernahme an. | P-15 |
| Verlust während `running`, Runden sind bereits online | Die Übernahme warnt zusätzlich: „Online existieren n Runden“. Die neue Datei darf Online-Runden nicht stillschweigend überschreiben oder löschen. Ein Rundenpush, der bestehende Online-Runden ersetzen würde, verlangt eine ausdrückliche Bestätigung. | P-32 |
| Online importierte Meldungen, die lokal Nachmeldungen waren | Sie werden wie Online-Anmeldungen importiert, weil sie online bestätigt sind. | P-15 |


### KP-09 Check-in und Benachrichtigung (E-09, A-20)

**Ablauf:** Die Turnierleitung setzt den Check-in in PTM → die Meldung ist lokal sofort aktiv → asynchroner Push der Teilnahme mit Revision → Server aktualisiert → die Live-Ansicht der Anmeldung zeigt allen berechtigten Konten „eingecheckt“ ohne Neuladen, spätestens 30 Sekunden nach erfolgreichem Push.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| E-Mail | Beim Check-in wird nie eine E-Mail versandt. | P-18 |
| Option „Benachrichtigung bei Check-in“ (Standard: aktiv, pro Turnier abschaltbar) | Genau eine Push- bzw. Postbox-Nachricht pro Anmeldung und Konto, auch bei mehrfachem Ein- und Auschecken (einmaliger Merker). Ziel ist das verknüpfte Konto, nicht die Kontakt-E-Mail der Anmeldung. | P-33 |
| Check-in versehentlich gesetzt und zurückgenommen | Die Live-Ansicht folgt dem aktuellen Stand. Eine bereits versandte Nachricht wird nicht widerrufen, aber auch nicht wiederholt. | P-33 |
| Check-in ohne Netz | Er wird lokal gespeichert und beim Fortsetzen oder beim nächsten Push übertragen (T-09). Die Live-Ansicht zeigt bis dahin „noch nicht eingecheckt“. | P-11 |
| Teilnehmer ohne Konto oder ohne Kontoverknüpfung (auch lokale Nachmeldung, die online noch nicht verknüpft wurde) | Kein Zugriff auf eine Live-Ansicht und keine Nachricht. Die Person erscheint nur in öffentlichen Paarungen und Ranglisten. | P-34 |


### KP-10 Teilnehmer ändert die Profil-E-Mail (E-10, A-21, T-13)

**Ablauf:** Profil-E-Mail ändern → neue Adresse verifizieren → erst danach neue Adresse aktiv. Die Anmeldung hängt weiterhin an der Benutzer-ID.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Die neue Adresse ist noch nicht verifiziert | Kontobezogene Nachrichten gehen weiter an die alte, verifizierte Adresse. | P-16 |
| Person ohne Konto angemeldet, Konto wird später mit der Slot-E-Mail angelegt | Die Verknüpfung dieses Slots entsteht erst nach Verifikation der Kontoadresse und nur bei eindeutiger Übereinstimmung (E-22); sie wird protokolliert. | P-35 |
| Konto wird gelöscht | Die Verknüpfung des Slots entfällt; Name, Slot-E-Mail und Anmeldung bleiben bestehen, die Person gilt danach als Gast. | P-35 |


### KP-11 Turnierleitung korrigiert eine E-Mail (E-11, A-22, T-14)

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Ein Slot ist bereits mit Konto A verknüpft, die korrigierte Slot-E-Mail gehört Konto B (mit Erweiterung EW-01 ebenso, wenn in PTM eine andere Benutzer-ID erfasst wird) | Die Verknüpfung zu A bleibt bestehen. Ein Wechsel auf B ist nur über eine ausdrückliche, protokollierte Aktion „Konto neu zuordnen“ möglich. Sonst könnte eine Tippkorrektur die Live-Ansicht an eine fremde Person übergeben. | P-36 |
| Ein Slot ist unverknüpft, die korrigierte Slot-E-Mail gehört genau einem verifizierten Konto | Der Slot wird verknüpft (E-11, E-22) und das wird protokolliert. Eine Korrektur der Kontakt-E-Mail verknüpft nie. | P-17 |
| Die korrigierte Adresse ist mehrdeutig oder gehört keinem Konto | Keine Verknüpfung, nur die korrigierte Adresse ändert sich. | P-17 |
| Korrektur in PTM statt online | Kontakt- und Slot-E-Mails werden online geführt; PTM überträgt keine E-Mail-Änderungen (Datenhoheit). | P-17 |


### KP-12 Live-Ansicht nach Check-in (E-12, E-21)

Die Ansicht gehört zur Anmeldung, nicht zur einzelnen Person: Alle Personen einer Anmeldung sehen denselben Inhalt. Zugriff hat, wer den persönlichen Link hat, sowie die verknüpften Konten (E-21).

| Phase | Anzeige für den Teilnehmer |
| - | - |
| Angemeldet, nicht eingecheckt | Turniername, Anmeldestatus, „noch nicht eingecheckt“ |
| Eingecheckt, noch nicht ausgelost | „eingecheckt“ und aktuelle Teambesetzung; bei unvollständigem Formée-Team „Team noch unvollständig“; bei Mêlée vor der Teambildung „Team wird kurz vor Turnierstart gebildet“; bei Supermêlée „Team wird bei der Auslosung gebildet“ |
| Ausgelost | Runde, eigenes Team, Mitspieler, Gegner (nur Namen), Bahn |
| Ausgesetzt | „aktuell ausgesetzt“ statt „eingecheckt“ |
| Datenstand älter als der letzte erfolgreiche Push | Zeitstempel „Stand hh:mm“, damit ein Netzausfall in PTM nicht als falsche Auslosung wirkt |
| Live-Ansicht nicht freigeschaltet | „Live-Ansicht von der Turnierleitung nicht freigeschaltet“; keine Paarungen, Ergebnisse, Rangliste (E-42) |
| Ergebnismeldung nicht freigeschaltet | Bei der offenen Partie „Ergebnismeldung von der Turnierleitung nicht freigeschaltet“ statt Meldeformular (E-42) |
| Als offline markiert | „Turnier ohne Live-Daten“, nach Turnierende mit Verweis auf die Turnierleitung; nicht in „Meine Live-Turniere“ (E-43) |
| Angesetzter Beginn vorbei, nicht online gestartet, kein Dokument | „Turnier nicht online gestartet“; nach Turnierende ohne Runden „Keine Live-Daten“ (E-43) |


Nie sichtbar sind E-Mail, Telefon, Kontodaten oder Tarif anderer Teilnehmer.

### KP-13 Keine Online-Anmeldung nach Turnierstart (E-13, A-18)

| Zugangsweg | Verhalten ab `running` |
| - | :-: |
| Öffentliches Formular, Freigabelink, API | Serverseitige Ablehnung „Anmeldung geschlossen – Turnier läuft“ |
| Veranstalter legt online manuell eine Anmeldung an | Nach dem Start aus dem verbundenen Dokument gesperrt (vor dem Start möglich, E-40); Nachmeldungen erfolgen dann ausschließlich in PTM. Bei Online-Durchführung ohne Dokument meldet die Turnierleitung unter „Turnier starten“ nach (E-30). |
| Formular war vor dem Start geöffnet, Absenden danach | Abgelehnt, keine Anmeldung (P-14) |
| Lokale Nachmeldung in PTM nach dem Start | Keine Online-Anmeldung. Sie erscheint online über die Runden- und Ranglistenübertragung. Sie hat in dieser Ausbaustufe keine Benutzer-ID und erscheint nur mit Namen; nach `running` ist auch keine Online-Verknüpfung mehr möglich, weil keine Online-Anmeldung existiert. Eine Live-Ansicht gibt es für sie nicht, weil die Live-Ansicht eine Online-Anmeldungs-ID voraussetzt (E-21). Das gilt auch mit Erweiterung EW-01: Eine dort per Code erfasste Benutzer-ID wird nur in Runden- und Ranglistenübertragung mitgeführt. |
| Warteliste und offene Anmeldungen beim Start | Sie bleiben unverändert und werden nicht automatisch storniert. Die Turnierleitung kann sie nach dem Turnier bereinigen. |


### KP-14 Online-Storno oder Warteliste nach dem Import (E-14)

**Ablauf:** Eine bestätigte Online-Anmeldung wurde importiert → die Turnierleitung storniert sie online, setzt sie auf die Warteliste oder setzt sie auf offen zurück und lehnt sie ab (E-26) → nächster Abgleich. Eine abgelehnte Meldung wird dabei wie eine stornierte behandelt.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Die lokale Meldung ist noch nicht eingecheckt | Der Abgleich entfernt sie aus der Meldeliste und löscht ihre Zuordnung im Sync-Blatt; die Abgleich-Zusammenfassung nennt sie. Supermêlée: Der Spieler bleibt im Pool, nur die Zuordnung zum Spieltag entfällt. Meldet sich dasselbe Team neu an oder rückt es nach, wird es neu übernommen (bei Supermêlée wieder mit seiner Pool-Zeile verknüpft). | P-74 |
| Die lokale Meldung ist bereits eingecheckt | Sie bleibt in der Meldeliste, wird als „online storniert“ bzw. „online Warteliste“ markiert und erscheint in der Konfliktliste. Die Meldung wird zusätzlich von der Auslosung ausgeschlossen und in der Abgleich-Zusammenfassung sowie im Vorabcheck vor der nächsten Runde ausdrücklich genannt. | P-37 |
| Die Turnierleitung entscheidet | „Lokal entfernen“ löscht die Meldung. „Bewusst behalten“ hebt den Ausschluss auf. Die Online-Anmeldung bleibt dabei storniert; es entsteht keine neue Online-Anmeldung. Die Entscheidung wird protokolliert. | P-37 |
| Die Anmeldung wird online wieder bestätigt | Eingecheckt markiert: Die Markierung entfällt beim nächsten Abgleich, der lokale Check-in-Zustand bleibt unverändert. Entfernt: Die Anmeldung wird beim nächsten Abgleich neu übernommen. | P-37, P-74 |


### KP-15 Löschen einer verknüpften Meldung in PTM (E-15)

**Ablauf:** Die Turnierleitung löscht in PTM eine Meldung mit Online-ID → PTM fragt sofort nach der Online-Wirkung.

| Wahl | Wirkung | Prüffall |
| - | - | - |
| „Online stornieren“ | Beim nächsten Abgleich wird die Online-Anmeldung auf `storniert` gesetzt. Bis dahin steht der Auftrag im Sync-Blatt. Ohne Verbindung wird er nachgeholt. | P-38 |
| „Nur lokal entfernen“ | Die Online-Anmeldung bleibt unverändert. Sie wird beim nächsten Abgleich **nicht** erneut importiert, weil ihre Online-ID im Sync-Blatt als „lokal entfernt“ vermerkt ist. | P-38 |
| Löschen ohne Dialog (Zeile manuell entfernt) | Der Abgleich erkennt die fehlende UUID. Er storniert nichts und importiert nichts, sondern stellt die Frage aus diesem Dialog erneut. | P-38 |


Ab `running` wird eine Stornierung nur übertragen, wenn die Meldung noch in keiner Runde ausgelost wurde. Sonst wird sie lokal ausgesetzt statt gelöscht.

### KP-16 Namensänderung online und lokal (E-16)

| Situation seit dem letzten Abgleich | Verhalten | Prüffall |
| - | - | - |
| Nur online geändert | Der Name wird lokal übernommen. | P-39 |
| Nur lokal geändert | Der Name wird online übernommen (Änderung des Personen-Slots, A-14). | P-10 |
| Beide Seiten geändert, unterschiedlich | Das verbundene Dokument gewinnt: Der lokale Name wird online übernommen (E-16, E-40). Ein Namenskonflikt entsteht nur, wenn sich der Online-Name lokal nicht schreiben lässt. | P-39 |
| Beide Seiten geändert, identisch | Kein Konflikt. | P-39 |


Voraussetzung: Das Sync-Blatt speichert pro Meldung den zuletzt abgeglichenen Namen, damit „nur eine Seite geändert“ erkennbar ist (T-15).

### KP-17 Gültigkeit des Schreib-Lease (E-17)

| Situation | Verhalten | Prüffall |
| - | - | - |
| Lange Offline-Phase oder langes Turnier | Der Lease läuft zeitlich nicht ab. Er endet nur durch kontrollierte Trennung, bestätigte Übernahme (KP-08), ausdrückliches Lösen durch den Veranstalter oder Löschung des Online-Turniers (KP-07). | P-40 |
| Anderes Dokument will verbinden | Nur über die Übernahme nach KP-08, nie weil der bestehende Lease „alt“ ist. | P-40 |
| Vergessene Bindung nach dem Turnier | Es gibt keinen automatischen Ablauf. Turnierersteller, Mitverwalter oder Admin können die Bindung in PTM Online ausdrücklich lösen; das beendet den Lease sofort und wird protokolliert. Ist der Turnierersteller nicht mehr erreichbar, löst ein Admin die Bindung. | P-40 |


### KP-18 Mêlée-Teambildung als eigener Schritt vor Turnierstart (E-18)

**Ablauf:** Einzelanmeldungen abgleichen → letzter Abgleich → Check-in in PTM abschließen → **separater Schritt „Mêlée-Übernahme“** → Kontrolle der Teams → Start der ersten Runde (Vorabcheck nach KP-05) → Push der Teamzuordnung.

Die Mêlée-Übernahme ist in PTM bereits vorhanden (Mêlée-Anmeldeliste mit den Spalten „Eingecheckt“ und „Übernommen“). Sie findet bewusst kurz vor dem Turnierstart statt, weil erst dann feststeht, wer anwesend ist, und braucht kein Netz. Neu festgelegt wird hier nur das Verhalten gegenüber PTM Online.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Teambildung im Abgleich, beim Check-in oder beim Rundenstart | Nicht zulässig. Der Abgleich übernimmt nur Einzelanmeldungen (A-10), der Check-in setzt nur die Anwesenheit, und der Rundenstart bildet keine Teams verdeckt. Die Teambildung ist ausschließlich der eigene, ausdrücklich ausgelöste Schritt. | P-41 |
| Rundenstart ohne vorherige Teambildung | Der Vorabcheck hält den Start an und bietet an, den Schritt jetzt auszuführen (KP-05). | P-53 |
| Online-Darstellung gebildeter Teams | Die Anmeldungen bleiben online Einzelanmeldungen und werden weder zusammengelegt noch storniert. Übertragen wird nur die Teamzuordnung; die Live-Ansicht zeigt darüber Team und Mitspieler (E-21). | P-41 |
| Weitere Personen checken ein, nachdem Teams gebildet wurden (Nachzügler) | Der Vorabcheck nennt sie. Ein erneutes „Mêlée-Übernahme“ verwendet nur eingecheckte, noch keinem Team zugeordnete Personen. Bereits gebildete Teams bleiben unverändert und werden nicht neu gemischt. | P-54 |
| Zu wenige offene Personen für ein vollständiges Team | Sie bleiben offen und werden in der Aktion mit Anzahl genannt. Freilos und Ergänzung folgen der Mêlée-Regel des jeweiligen Turniersystems im Hauptprojekt. | P-41 |
| Eine Person aus einem gebildeten Team checkt aus | Das Team wird nicht automatisch aufgelöst. PTM zeigt es als unvollständig; die Turnierleitung entscheidet über Ersatz oder Auflösung. | P-42 |


### KP-19 Registrierte Teilnehmer: Benutzer-ID als Schlüssel online und in PTM (E-19)

Die Meldung (Einzelanmeldung oder Team mit 2 Personen bis zur Formationsstärke, E-20) wird über UUID ↔ Online-Anmeldungs-ID identifiziert (T-03, T-04). Die **Person** wird, sofern sie registriert ist, in beiden Systemen über ihre Benutzer-ID identifiziert. Name und E-Mail sind für registrierte Teilnehmer nie Schlüssel.

**Ablauf in dieser Ausbaustufe:**

1. Online-Anmeldung: Jeder Personen-Slot mit Konto erhält serverseitig die Benutzer-ID nach E-22 über die Slot-E-Mail, unabhängig davon, wer die Anmeldung abgeschickt hat.
2. Import in PTM: Die Benutzer-IDs werden pro Person mitgeliefert und in PTM bei der Meldung gespeichert; beim Sortieren bleiben sie bei der Person.
3. Lokale Erfassung: Die Turnierleitung erfasst Personen in PTM nur mit Namen. PTM vergibt oder sucht keine Benutzer-IDs. Eine Kontoverknüpfung für eine lokal erfasste Meldung entsteht erst online, nachdem der Abgleich sie angelegt hat: Turnierersteller, Mitverwalter oder Admin tragen dort die Slot-E-Mail ein (E-22). Der nächste Abgleich liefert die Benutzer-ID dann an PTM zurück.
4. Check-in, Runden- und Ranglistenübertragung enthalten die Benutzer-IDs; darüber autorisiert die Live-Ansicht (T-13) und werden Benachrichtigungen zugestellt (E-09).

Die Erfassung einer Benutzer-ID direkt in PTM (auch offline) über einen Anmelde- oder Spieler-Code ist ausdrücklich eine **Erweiterung für einen späteren Ausbau** (EW-01).

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Benutzer-ID einer importierten Person wird in PTM verändert | Nicht möglich: Die Benutzer-ID liegt im technischen Sync-Speicher und ist keine frei editierbare Zelle (T-17). Wird die Person in PTM durch eine andere ersetzt (Besetzungsänderung, KP-20), entfällt die Benutzer-ID dieses Slots. | P-45 |
| Lokal erfasste Nachmeldung einer registrierten Person | Wird online ohne Kontoverknüpfung angelegt. Turnierersteller, Mitverwalter oder Admin können in PTM Online die Slot-E-Mail eintragen, wodurch der Slot nach E-22 verknüpft wird; der nächste Abgleich überträgt die Benutzer-ID nach PTM. Vor `running` ist das der Weg zur Live-Ansicht der Anmeldung. | P-47 |
| Konto wird gelöscht | Der Server liefert die Benutzer-ID als ungültig; PTM behält die Person mit Namen, entfernt die Kontoverknüpfung und meldet dies im Abgleich. | P-35 |
| Profil-E-Mail oder Name im Konto ändert sich | Keine Wirkung auf die Zuordnung (E-10). Der Name in der Meldeliste folgt den Regeln aus KP-16, nicht dem Kontonamen. | P-16 |

### KP-20 Teambesetzung ändert sich (E-20)

**Ablauf (nur Formée):** Anmeldung eines Teams mit 2 Personen bis zur Formationsstärke → Änderungen der Besetzung in der Anmeldephase (online oder lokal) → Abgleich → Änderungen beim Check-in (nur PTM) → Push.

| Bruchstelle | Verbindliches Verhalten | Prüffall |
| - | - | - |
| Online-Änderung der Besetzung | Nur durch Turnierersteller, Mitverwalter oder Admin, zulässig bis `running`, auch nach Anmeldeschluss (T-18, E-40). Teammitglieder können die Besetzung weder online noch über die Live-Ansicht ändern; sie wenden sich an den Veranstalter. Das Team behält Online-ID und UUID; der Abgleich übernimmt die Besetzung lokal, sofern lokal seit dem letzten Abgleich nichts geändert wurde. | P-49 |
| Lokale Änderung (Anmeldephase oder Check-in) | Wird beim nächsten Abgleich bzw. Push online übernommen. Die Übertragung ist durch Dokumentbindung und Schreib-Lease berechtigt (T-18). Neue Personen ohne Konto werden nur mit Namen übertragen. | P-42 |
| Beide Seiten ändern unterschiedlich | Besetzungskonflikt nach E-16; keine Seite überschreibt still. Vorausgewählt ist nach Check-in der lokale Stand. | P-50 |
| Hinzugefügte Person steht bereits in einem anderen Team | Konflikt nach KP-06 c). | P-44 |
| Person wird aus dem Team entfernt | Ihr Konto verliert den Zugriff auf die Live-Ansicht dieser Anmeldung (E-21); es geht standardmäßig keine Nachricht an sie. | P-49 |
| Verknüpftes Konto wählt „Das bin ich nicht“ | Das ist keine Besetzungsänderung: Nur die Kontoverknüpfung des Slots wird gelöst, Name und Besetzung bleiben unverändert (E-22). | P-60 |
| Teammitglied versucht, die Besetzung online zu ändern | Serverseitig abgelehnt; keine Änderung. | P-61 |
| Formationsstärke überschritten | Online beim Speichern abgelehnt; lokal Warnung, beim Abgleich als nicht übertragbar mit Grund gezeigt. | P-51 |
| Supermêlée, Mêlée, Tête-à-tête | Jede Anmeldung ist genau eine Person; es gibt keine Teambesetzung. Personenzahl 2 wird abgelehnt. | P-52 |


## Ziel und Beteiligte

| Rolle | Aufgabe und Rechte |
| - | - |
| Turnierersteller (Veranstalter) | Konto, das das Online-Turnier angelegt hat. Pflegt die Ausschreibung, bestätigt und storniert Anmeldungen, korrigiert E-Mails, ändert online die Teambesetzung, kann die Dokumentbindung lösen und das Turnier löschen. |
| Admin | Plattform-Administrator mit allen Rechten des Turniererstellers für jedes Turnier. |
| Mitverwalter | Konto mit Verwaltungsberechtigung für das Turnier (Voraussetzung 2). Hat dieselben Rechte wie der Turnierersteller. |
| Turnierleitung | Person(en), die PTM am Turniertag bedienen: Abgleich, Meldeliste, Check-in, Mêlée-Übernahme, Runden. Online handelt PTM über das API-Key-Konto des verbundenen Dokuments. Wo dieses Dokument von Aktionen der Turnierleitung in PTM Online spricht (bestätigen, stornieren, E-Mails korrigieren), handelt sie mit einem Konto als Turnierersteller, Mitverwalter oder Admin. |
| Absendendes Konto | Konto, das eine Online-Anmeldung abschickt. Hat keine Sonderrolle (E-22). |
| Teammitglied mit Konto | Mit einem Personen-Slot verknüpft. Sieht die Live-Ansicht seiner Anmeldung und kann sich mit „Das bin ich nicht“ lösen; ändert nichts an der Anmeldung. |
| PTM Online | Nimmt Anmeldungen entgegen, verwaltet Status und stellt die Meldungen für den Abgleich bereit. |
| PTM | Führt die lokale Meldeliste, die Auslosung und die Turnierdurchführung. |


## User Story

> Als Veranstalter möchte ich Anmeldungen vor dem Turnier über PTM Online sammeln und sie in meine PTM-Meldeliste übernehmen, damit ich am Turniertag mit einer geprüften Liste arbeiten kann. Neue Online-Anmeldungen sollen nicht versehentlich als anwesend gelten. Lokale Nachmeldungen sollen umgekehrt nach PTM Online übertragen werden können.

### Akzeptanzkriterien

- Ein PTM-Dokument kann nur mit einem passenden, für den API-Key berechtigten Online-Turnier verbunden werden.

- Eine bestätigte Online-Anmeldung wird nach einem manuellen Abgleich in die passende lokale Anmeldeliste übernommen.

- Eine übernommene Anmeldung ist zunächst **nicht eingecheckt**.

- Eine lokal erfasste Meldung wird beim Abgleich als Anmeldung in PTM Online angelegt, sofern dort keine gleichartige Anmeldung besteht.

- Der Abgleich zeigt nachvollziehbar an, wie viele Meldungen lokal übernommen und wie viele online angelegt wurden.

- Vor dem Start der ersten Runde warnt PTM, falls bestätigte Online-Anmeldungen noch nicht in der Meldeliste stehen.

- Während der Verbindung darf nicht unbemerkt ein zweites Turnierdokument denselben Online-Turnierstand beschreiben: Die Bindung ist 1:1.

## Voraussetzungen für die Ausführung

1. In PTM Online existiert ein veröffentlichungsfähiges Turnier mit dem passenden Turniersystem und der passenden Anmeldeart.

2. Das Turnier gehört dem Konto des verwendeten API-Keys, oder dieses Konto hat die Berechtigung zur Verwaltung.

3. In PTM ist das Turnier erzeugt und die zugehörige Meldeliste vorhanden.

4. Unter den PTM-Optionen sind **Base-URL** (standardmäßig `https://ptmonline.org`) und der freigeschaltete **API-Key** hinterlegt. Die Aktion „Verbindung testen“ muss erfolgreich sein.

5. Das PTM-Dokument ist die aktuelle Arbeitsdatei und wird regelmäßig gespeichert.

Die Implementierung muss die Verbindung für Supermêlée, Liga, Maastrichter, Schweizer System, Jeder-gegen-Jeden, K.-o., Poule A/B, Kaskade, Formule X und Trip-Tête ermöglichen. Die Auswahlliste darf nur Online-Turniere anzeigen, deren System und Anmeldeart zur offenen PTM-Datei passen. Die Anmeldeart unterscheidet Einzelanmeldung (Supermêlée, Mêlée-Anmeldung, Tête-à-tête) und Team-Anmeldung (Formée, E-20); eine PTM-Datei mit Mêlée-Anmeldeliste passt nur zu einem Online-Turnier mit Mêlée-Anmeldung.

## Soll-Workflow

```
PTM Online: Turnier anlegen und Anmeldung öffnen        
                    |        
                    v        
PTM: Turnier erzeugen, Zugang testen, Online-Turnier verbinden        
                    |        
                    v        
Spieler/Teams melden sich online an  <-->  Turnierleitung erfasst Nachmeldungen lokal        
                    |                                  |        
                    +------------ PTM-Online > Meldungen abgleichen ------------+        
                                                       |        
                                                       v        
                         geprüfte Meldeliste, noch ohne Check-in        
                                                       |        
                                                       v        
                                  Check-in in PTM  
                                                       |  
                                                       v  
                  nur bei Mêlée: Mêlée-Übernahme (separater Schritt)  
                                                       |  
                                                       v  
                              Start der ersten Runde
```

### 1. Online-Turnier vorbereiten

Der Veranstalter muss das Turnier zuerst in PTM Online anlegen. Dort müssen mindestens Turniername, Termin, System, Formation beziehungsweise Anmeldeart und die Regeln für die Anmeldung gepflegt werden. Die Implementierung darf keine Verbindung zu einem fachlich unpassenden Turnier herstellen.

Bei Supermêlée, Mêlée-Anmeldung und Tête-à-tête meldet sich jede Person einzeln an. Bei Mêlée entstehen die Teams erst nach dem Check-in in PTM, bei Supermêlée erst bei der Auslosung; Einzelanmeldungen dürfen nie vorab als fertiges Team behandelt werden. Bei allen anderen Systemen wird ein Team mit 2 Personen bis zur Formationsstärke angemeldet (E-20). Ein unvollständiges Team ist zulässig und wird vor Ort vervollständigt.

Je nach Einstellung bestätigt die Turnierleitung Online-Anmeldungen in PTM Online oder sie werden automatisch bestätigt. Für die Übernahme nach PTM darf nur eine bestätigte Anmeldung zählen; offene, wartende oder stornierte Einträge dürfen nicht als reguläre lokale Teilnehmer angelegt werden.

### 2. PTM vorbereiten und verbinden

1. Ein neues PTM-Turnier mit demselben Turniersystem anlegen und die Meldeliste erzeugen.

2. In den PTM-Optionen Base-URL und API-Key eintragen und **Verbindung testen** wählen.

3. Im Menü **PTM-Online → Mit Online-Turnier verbinden** das richtige Turnier auswählen. Turniere mit anderem System, anderer Anmeldeart oder anderer Formation stehen in der unteren Liste mit Grund und lassen sich nicht verbinden.

4. Die erfolgreiche Verbindung bestätigen und das automatisch angelegte Blatt **PTMOnline Sync** nicht für normale Eingaben verwenden.

Die Verbindung enthält eine Dokumentbindung und einen Schreib-Lease. Ein Online-Turnier kann immer nur mit einem PTM-Dokument verbunden sein. Das Übernehmen einer bereits bestehenden Verbindung ist nur sinnvoll, wenn die neue Datei wirklich den aktuellen Stand enthält: Beim nächsten Rundenstart kann sie Online-Teilnahme und Setzpositionen überschreiben.

### 3. Anmeldungen entgegennehmen

Spieler oder Teams melden sich in PTM Online an. Die Turnierleitung kontrolliert dort gegebenenfalls offene Anmeldungen, Warteliste, Stornierungen und die Angaben der bestätigten Meldungen.

Zusätzliche Anmeldungen am Telefon oder am Platz werden in PTM direkt in der Meldeliste erfasst. Sie werden nicht automatisch sofort in PTM Online sichtbar; dafür ist der nächste manuelle Abgleich vorgesehen.

### 4. Meldungen abgleichen

Die Turnierleitung wählt **PTM-Online → Meldungen abgleichen**. Der Abgleich arbeitet in zwei Richtungen:

1. PTM ruft neue oder geänderte bestätigte Online-Anmeldungen ab und übernimmt sie in die lokale Meldeliste.

2. PTM legt lokale Meldungen, die online noch fehlen, als Anmeldung in PTM Online an.

Danach zeigt PTM eine Zusammenfassung, beispielsweise: „3 Meldungen lokal übernommen, 1 online angelegt.“ Alle offenen Fälle stehen gesammelt im Blatt **PTMOnline Konflikte** (A-29): möglicherweise identisch, Namens- und Besetzungskonflikte, online storniert, lokal gelöscht, nach Turnierstart eingegangen, Konto doppelt angemeldet, unvollständige Teams, mögliche Dubletten, nicht übertragene Einträge und vom Server abgelehnte Schreibaufträge. Wo eine Wahl möglich ist, trägt die Turnierleitung sie in der Spalte „Entscheidung“ ein (Auswahlliste, auch im Turnier-Modus bearbeitbar); der nächste Abgleich wendet sie an, protokolliert sie online und schreibt die Liste neu. Ein vom Server abgelehnter Auftrag verschwindet aus der Liste, sobald „Zur Kenntnis genommen“ gewählt ist. Hinweise müssen vor dem Turnierstart bearbeitet werden.

| Hinweis oder Fall | Vorgehen |
| - | - |
| Name ist bereits lokal vorhanden | Prüfen, ob es dieselbe Person beziehungsweise dasselbe Team ist. Bei zwei unterschiedlichen Personen die lokale Bezeichnung eindeutig machen, z. B. „Müller jun.“; dann erneut abgleichen. |
| Namen oder Formation lassen sich nicht eindeutig zuordnen | Schreibweise und Teamzusammensetzung prüfen. PTM versucht die Meldung beim nächsten Abgleich erneut. |
| Lokale Meldung konnte online nicht angelegt werden („möglicherweise identisch“) | Online existiert eine gleichnamige, noch nicht zugeordnete Anmeldung. Diese entweder mit der lokalen Meldung verknüpfen oder bewusst als getrennt markieren (KP-06 a2); danach erneut abgleichen. |
| Abgleich pausiert | Im Menü **PTM-Online → Sync fortsetzen** wählen und anschließend erneut abgleichen. |
| Netzwerk- oder Berechtigungsfehler | Verbindung testen, API-Key und Berechtigung prüfen; lokale Turnierarbeit kann weitergehen, der Abgleich wird später wiederholt. |


Der manuelle Abgleich ist bewusst der kontrollierte Zeitpunkt für den Import. Ein Rundenstart importiert nicht automatisch stillschweigend.

### 5. Meldeliste prüfen und Check-in durchführen

Nach jedem Abgleich prüft die Turnierleitung die Meldeliste: vollständige Namen und Teams, Dubletten, Status und eventuell notwendige Nachmeldungen. Erst am Turniertag wird in PTM der **Check-in** gesetzt.

| Zustand | Bedeutung |
| - | - |
| bestätigt (PTM Online) | Anmeldung ist organisatorisch akzeptiert; die Person oder das Team kann in PTM übernommen werden. |
| nicht eingecheckt (PTM) | Die Meldung ist vorhanden, nimmt aber noch nicht an der Auslosung teil. Dies ist der Anfangszustand einer aus PTM Online importierten Meldung. |
| eingecheckt/aktiv (PTM) | Die Person oder das Team ist anwesend und nimmt an der nächsten Runde teil, sofern kein Ausschlussgrund besteht (Konflikt nach KP-06, unvollständiges Team, „online storniert“). |
| ausgesetzt (PTM) | Die Meldung bleibt bekannt, nimmt aber aktuell nicht teil. |


Beim Check-in darf die Turnierleitung die Besetzung eines Formée-Teams ändern (Ersatz, fehlende Person). Unvollständige Teams nehmen nicht an der Auslosung teil, bis sie vervollständigt sind (KP-20). Bei Mêlée folgt nach Abschluss des Check-ins und kurz vor dem Turnierstart der separate Schritt **Mêlée-Übernahme**, der Teams aus den eingecheckten Einzelanmeldungen bildet; ein erneutes Ausführen verwendet nur noch nicht zugeordnete Personen, gebildete Teams bleiben unverändert (KP-18).

### 6. Erste Runde starten und Turnier durchführen

Beim Start der ersten Runde führt PTM den Vorabcheck nach KP-05 aus: fehlende bestätigte Online-Anmeldungen, offene Konflikte und bei Mêlée die ausstehende Mêlée-Übernahme. Bei einem Befund bietet PTM an, den Start abzubrechen und die passende Aktion auszuführen: **Meldungen abgleichen**, Konflikt auflösen oder **Mêlée-Übernahme**. Diese Prüfung dient als Schutz vor einer versehentlich unvollständigen Auslosung.

Nach dem Start übermittelt PTM den lokalen Teilnahmezustand und die Setzpositionen an PTM Online. Das PTM-Dokument ist für diese Turnierdaten maßgeblich. Der laufende Abgleich erfolgt so, dass die Auslosung nicht auf eine Netzwerkantwort warten muss; eine gestörte Verbindung darf die lokale Runde nicht blockieren.

## So soll der Betrieb laufen

Für ein normales Turnier gibt es einen klaren Takt. Er verhindert, dass die Turnierleitung gleichzeitig in zwei Oberflächen dieselbe Information pflegt.

| Zeitpunkt | Verbindliche Aktion | Führendes System |
| - | - | - |
| Vor Veröffentlichung | Online-Turnier vollständig einrichten, PTM-Datei erzeugen, Verbindung testen und herstellen. | PTM Online für Ausschreibung; PTM für die Turnierdatei |
| Anmeldephase | Anmeldungen und Bestätigungen in PTM Online pflegen; regelmäßigen manuellen Abgleich in PTM durchführen. | PTM Online für den Anmeldestatus |
| Unmittelbar vor Turnierbeginn | Letzten Abgleich ausführen, Meldeliste kontrollieren, dann ausschließlich den Check-in in PTM setzen. | PTM für Anwesenheit |
| Nach Abschluss des Check-ins, nur bei Mêlée | Separaten Schritt „Mêlée-Übernahme“ ausführen und die Teams kontrollieren. | PTM |
| Rundenstart und laufendes Turnier | Runden und Ergebnisse in PTM führen; PTM überträgt Teilnahme und Setzpositionen. | PTM |
| Nach dem Turnier | Verbindung kontrolliert trennen, wenn das Turnier abgeschlossen ist; Dokument und Sync-Blatt archivieren. | PTM |


Die zentrale Regel lautet: **Eine Anmeldung ist keine Anwesenheit.** PTM Online verwaltet, wer angemeldet und bestätigt ist. PTM entscheidet durch den Check-in, wer tatsächlich ausgelost wird. Eine Änderung wird stets zuerst dort vorgenommen, wo sie fachlich hingehört, und danach kontrolliert abgeglichen.

## Risiken und erforderliches Fehlerverhalten

Die folgende Tabelle ist verbindlich für die Implementierung: In jeder aufgeführten Situation muss die Anwendung die angegebene Wirkung vermeiden und die Turnierleitung handlungsfähig informieren. Ein Fehlerdialog ohne nächste sinnvolle Aktion erfüllt die Anforderung nicht.

| Risiko oder Fehlersituation | Auswirkung | Erkennung | Sofortmaßnahme | Vorbeugung |
| - | - | - | - | - |
| Internet oder PTM Online nicht erreichbar | Neue Online-Meldungen und Statusänderungen erreichen PTM nicht; das lokale Turnier kann weitergeführt werden. | Netzwerk-/Serverfehler, fehlender erfolgreicher Abgleich. | Nicht wiederholt blind starten. PTM-Datei speichern, Sync pausieren, lokal weiterarbeiten; nach Rückkehr Sync fortsetzen und manuell abgleichen. | Verbindung am Vortag und vor Öffnung der Anmeldung testen; lokale Kopie der Meldeliste bereithalten. |
| API-Key fehlt, ist ungültig oder nicht freigeschaltet | Verbinden und Abgleich scheitern. | Fehler beim Verbindungstest oder Berechtigungsmeldung. | API-Key und Konto-Berechtigung prüfen; bei Bedarf PTM-Online-Administration einbeziehen. | API-Key früh eintragen und erfolgreich testen, nicht erst am Turniertag. |
| Falsches Online-Turnier oder falsches System | Eine Verbindung kommt nicht zustande oder Meldungen würden fachlich nicht passen. | Turnier steht in der Liste „Nicht verbindbar“ mit Grund (System, Anmeldeart oder Formation passt nicht). | Verbindung abbrechen, Online-Turnier und lokale PTM-Datei prüfen. Die Formation lässt sich nur ändern, solange keine Anmeldungen vorliegen. | Gleichen Namen, Termin, System, Anmeldeart (Einzel- oder Team-Anmeldung) und Formation vor dem Verbinden kontrollieren. |
| Zwei PTM-Dateien sollen dasselbe Online-Turnier steuern | Gefahr, dass ein veraltetes Dokument Teilnahme oder Setzpositionen überschreibt. | Hinweis, dass das Turnier bereits mit einem anderen Dokument verbunden ist, oder verlorene Bindung. | Keine Übernahme „auf Verdacht“. Nur die nachweislich aktuelle Datei verwenden; gegebenenfalls alte Datei korrekt trennen. | Eine Arbeitsdatei als verbindlich festlegen; keine Kopien parallel einsetzen. |
| Lokale Datei hat die Bindung verloren | Schreibvorgänge werden abgewiesen, weil ein anderes Dokument die Verbindung übernommen hat. | Meldung, dass dieses Dokument nicht mehr verbunden ist. | Lokale Arbeit speichern; prüfen, welches Dokument aktuell ist. Dieses entweder verbinden oder die alte Bindung kontrolliert lösen. | Dokumentbindung und Lease nicht manuell im Sync-Blatt ändern. |
| Bestätigte Online-Anmeldung fehlt in PTM | Team oder Spieler fehlt möglicherweise in der Auslosung. | Warnung vor Rundenstart; Abgleich meldet nicht übernommene Einträge. | Rundenstart abbrechen, **Meldungen abgleichen** ausführen und Meldeliste prüfen. | Letzten manuellen Abgleich als festen Punkt vor dem Check-in vorsehen. |
| Gleichnamige Personen oder Teams | PTM könnte die falsche Meldung zuordnen; daher wird sie nicht übernommen. | Hinweis zu Namensgleichheit oder nicht eindeutiger Zuordnung. | Nicht die Zuordnung erzwingen. Lokalen Namen eindeutig machen, z. B. mit Verein oder „jun.", dann erneut abgleichen. | Eindeutige Namen bereits in der Online-Anmeldung verlangen oder früh bereinigen. |
| Team wurde lokal umsortiert oder Namen in einer Zeile geändert | Online-IDs könnten scheinbar zu falschen Teams gehören. | Abweichender Name an einer Zeile mit Online-ID. | Sortieren ist unkritisch, weil die UUID bei der Meldung bleibt (T-03/T-04). Ein abweichender Name gilt als Änderung dieses Personen-Slots, also als Korrektur oder Personenwechsel innerhalb des Teams (A-14). Ein Teamtausch ist nicht vorgesehen: Soll ein Team ersetzt werden, wird die alte Meldung storniert und die neue als neue Meldung erfasst. | Keine IDs händisch kopieren; ein anderes Team nicht durch Überschreiben aller Personen einer bestehenden Zeile „eintauschen“. |
| Unvollständiges Team wird ausgelost oder Mêlée-Einzelanmeldungen als fertiges Team behandelt | Falsche Teilnahme oder Team mit fehlender Person in der Runde. | Formée-Team hat weniger Personen, als die Formation verlangt; Mêlée-Einzelanmeldungen ohne Teamzuordnung. | Formée-Team vervollständigen; bei Mêlée nur eingecheckte Einzelanmeldungen über „Mêlée-Übernahme“ zusammenstellen; bis dahin nicht auslosen. | Anmeldeeinheit (E-20) in der Ausschreibung erklären; fehlende Personen früh klären. |
| Online-Anmeldung ist offen, wartet oder storniert | Sie erscheint nicht als reguläre lokale Meldung. | Status in PTM Online; keine Übernahme beim Abgleich. | Status bewusst in PTM Online bearbeiten; danach erneut abgleichen. | Zuständigkeit für Bestätigung und Warteliste vorab festlegen. |
| Revisionskonflikt bei Live-Check-in | Eine konkurrierende Online-Änderung wird nicht endlos überschrieben. | Statusänderung wird verworfen; späterer Rundenstart gleicht vollständig ab. | Lokalen Check-in prüfen; beim nächsten Rundenstart beziehungsweise nach stabilem Netz vollständig abgleichen. | Check-in ausschließlich in PTM durchführen, sobald das Turnier läuft. |
| Kopie der verbundenen PTM-Datei wird parallel benutzt | Zwei Dateien schreiben mit derselben Bindung; ein veralteter Stand kann Online-Daten überschreiben. | Server lehnt mit `document_forked` ab (E-24, T-19). | Klären, welche Datei aktuell ist; die andere über die Übernahme ausschließen. | Verbundene Datei nicht kopieren oder weitergeben; Backups nur zur Wiederherstellung nutzen. |
| Sync-Blatt beschädigt oder Zeilen gelöscht | Zuordnungen fehlen; drohende Dubletten oder falsche Konflikte. | Abgleich findet Meldungen ohne Zuordnung oder Zuordnungen ohne Meldung. | „Zuordnung vom Server wiederherstellen“ ausführen (T-21), danach abgleichen. | Sync-Blatt nicht bearbeiten; Blattschutz aktiv lassen. |
| Testlauf setzt das Turnier versehentlich auf `running` | Online-Anmeldung geschlossen. | Warnung vor dem ersten `running`; Status `running` in PTM Online. | Turnierersteller, Mitverwalter oder Admin setzen `running` zurück, solange kein Rundenergebnis vorliegt (E-23). | Testläufe mit einer Kopie ohne Verbindung durchführen. |
| Online-Turnier wurde gelöscht | Synchronisation endet, das lokale Turnier bleibt aber lauffähig. | PTM meldet die Löschung; Sync-Blatt wird archiviert. | Lokal weiterführen; nur falls erforderlich ein neues passendes Online-Turnier verbinden. | Löschrechte beschränken und das Online-Turnier erst nach Abschluss löschen. |


### Vorgehen bei einem Fehler

1. **Stoppen und sichern:** PTM-Datei speichern und den genauen Fehlertext notieren oder fotografieren.

2. **Fachliche Wirkung bestimmen:** Betrifft der Fehler nur die Online-Anzeige, die Anmeldung oder die aktuelle Auslosung? Eine bereits erzeugte Runde wird nicht durch einen fehlgeschlagenen Online-Aufruf ungültig.

3. **Keine manuelle Zuordnung erzwingen:** Insbesondere keine Online-IDs, Revisionen oder Lease-Werte im Blatt `PTMOnline Sync` kopieren, löschen oder umhängen.

4. **Wiederherstellen:** Bei Netzwerkproblemen Sync pausieren und später fortsetzen. Bei Status-, Namens- oder Teamproblemen die Daten an der fachlichen Quelle korrigieren und erneut abgleichen.

5. **Vor nächster Runde prüfen:** Meldeliste, Check-in und die Zusammenfassung des letzten Abgleichs kontrollieren. Bei fehlenden bestätigten Online-Meldungen die Runde nicht starten, bevor die Turnierleitung die Abweichung bewusst entschieden hat.

## Fachliche Anforderungen

| ID | Anforderung | Priorität |
| - | - | - |
| A-01 | PTM muss nur passende, für den API-Key verwaltbare Online-Turniere zur Verbindung anbieten. | Muss |
| A-02 | Eine Verbindung muss pro Online-Turnier genau einem aktiven PTM-Dokument zugeordnet sein. | Muss |
| A-03 | Der Abgleich muss bestätigte Online-Anmeldungen in die richtige PTM-Meldeliste übernehmen. | Muss |
| A-04 | Übernommene Online-Anmeldungen müssen in PTM zunächst inaktiv sein; Anmeldestatus und Check-in sind getrennt. | Muss |
| A-05 | Der Abgleich muss lokale, noch nicht vorhandene Meldungen online anlegen, solange das Online-Turnier nicht abgeschlossen ist – auch Nachmeldungen nach `running`, denn das Dokument ist Master (Entscheidung 2026-11-29). | Muss |
| A-06 | PTM muss Import, Online-Anlage und nicht bearbeitete Fälle für die Turnierleitung sichtbar zusammenfassen. | Muss |
| A-07 | Bei Namensgleichheit oder unklarer Formation darf PTM keine Zuordnung erraten oder Daten überschreiben. | Muss |
| A-08 | Vor der ersten Runde muss PTM auf bestätigte, aber noch nicht lokal übernommene Online-Meldungen hinweisen. | Muss |
| A-09 | Die Turnierleitung muss den Sync pausieren und fortsetzen können, ohne die Verbindung zu verlieren. | Muss |
| A-10 | Einzelanmeldungen (Supermêlée, Mêlée, Tête-à-tête) müssen online und lokal Einzelanmeldungen bleiben, auch nachdem PTM daraus Mêlée-Teams gebildet hat. Unvollständige Formée-Teams müssen importiert, als „unvollständig“ gekennzeichnet und bis zur Vervollständigung von der Auslosung ausgeschlossen werden. | Muss |
| A-11 | Fehler bei Netz, API-Key oder Serverantwort müssen verständlich angezeigt werden; lokale Turnierarbeit darf dadurch nicht verloren gehen. | Muss |
| A-12 | Das technische Blatt `PTMOnline Sync` muss Zuordnungen und letzten Sync nachvollziehbar dokumentieren, ist aber kein reguläres Erfassungsblatt. | Muss |
| A-13 | Ein manueller Abgleich muss idempotent sein: Wiederholen nach Abbruch oder Netzfehler darf keine Anmeldung doppelt anlegen. | Muss |
| A-14 | Ein Teamtausch (zwei Meldungen tauschen ihre Identität bzw. Online-ID) ist kein unterstützter Anwendungsfall; PTM darf keine Tauscherkennung durchführen. Änderungen der Besetzung innerhalb eines Teams sind dagegen zulässig (E-20): Ein geänderter Name in einem Personen-Slot ohne Benutzer-ID wird als Änderung dieses Slots übertragen; eine geänderte Benutzer-ID bedeutet Personenwechsel. Soll ein ganzes Team ersetzt werden, erfolgt das über Storno und Neuerfassung. | Muss |
| A-15 | Ein Revisionskonflikt darf nicht zu automatischen Endloswiederholungen oder zum Überschreiben einer neueren Online-Änderung führen. | Muss |
| A-16 | Schreibende Synchronisation muss eine gültige Dokumentbindung und einen Schreib-Lease verlangen. Verliert ein Dokument diese Bindung, darf es keine Daten mehr online verändern. | Muss |
| A-17 | Sichtbarkeit und Anmeldeberechtigung müssen getrennt sein: private Turniere sind nur über einen gültigen Freigabelink anmeldbar, öffentliche über die normale URL; Entwürfe sind nie anmeldbar. | Muss |
| A-18 | Mit dem atomaren Übergang zu `running` muss PTM Online neue Anmeldungen für alle Zugangswege sperren. | Muss |
| A-19 | Eine verlorene PTM-Datei muss über eine bestätigungspflichtige Bindungsübernahme wiederherstellbar sein; die alte Schreibberechtigung muss dabei atomar erlöschen. | Muss |
| A-20 | Check-in muss ausschließlich in PTM erfolgen und für das zugehörige Konto in der Live-Ansicht zeitnah sichtbar werden. Er darf nie eine E-Mail auslösen; die Push-/Postbox-Nachricht an verknüpfte Konten ist Standard und pro Turnier abschaltbar. | Muss |
| A-21 | Konto-Zuordnung und Live-Berechtigung müssen eine stabile Benutzer-ID verwenden. Eine Änderung der Profil-E-Mail darf weder die Anmeldung noch Live-Zugriff oder konto-bezogene Benachrichtigungen lösen. | Muss |
| A-22 | Eine durch die Turnierleitung korrigierte Kontakt- oder Slot-E-Mail muss auf die betreffende Anmeldung begrenzt bleiben und darf kein Benutzerprofil ändern. Die Kontakt-E-Mail darf nie ein Konto verknüpfen; eine Slot-E-Mail verknüpft nur einen unverknüpften Slot nach E-22. | Muss |
| A-23 | Online stornierte oder auf die Warteliste gesetzte, bereits importierte Meldungen müssen lokal markiert und bis zur Entscheidung der Turnierleitung von der Auslosung ausgeschlossen werden; sie dürfen nicht automatisch gelöscht werden. | Muss |
| A-24 | Das lokale Löschen einer verknüpften Meldung darf online nichts ohne ausdrückliche Wahl der Turnierleitung ändern; eine nur lokal entfernte Meldung darf nicht erneut importiert werden. | Muss |
| A-25 | Beidseitige, unterschiedliche Änderungen an Namen oder Teambesetzung müssen als Konflikt angezeigt werden; keine Seite darf die andere still überschreiben. | Muss |
| A-26 | Mêlée-Teams müssen ausschließlich über die vorhandene Mêlée-Übernahme als separaten Schritt aus eingecheckten, noch nicht zugeordneten Einzelanmeldungen gebildet werden; bestehende Teams bleiben unverändert. | Muss |
| A-27 | Für registrierte Teilnehmer muss die Benutzer-ID in PTM und PTM Online der Personenschlüssel sein, für Dublettenerkennung, automatische Verknüpfung, Live-Ansicht und Benachrichtigung. In dieser Ausbaustufe bezieht PTM sie ausschließlich aus PTM Online. | Muss |
| A-28 | Die Anmeldeeinheit muss System und Anmeldeart folgen: genau eine Person bei Supermêlée, Mêlée und Tête-à-tête, sonst ein Team mit 2 Personen bis zur Formationsstärke. Besetzungsänderungen von Formée-Teams während der Anmeldephase und beim Check-in müssen in beide Richtungen abgeglichen werden, ohne die Identität des Teams zu ändern. | Muss |
| A-29 | PTM muss alle offenen Fälle (möglicherweise identisch, Namens- und Besetzungskonflikte, Doppelbelegungen, online storniert, nach Turnierstart eingegangen, unvollständige Teams, Mêlée-Nachzügler, nicht übertragbare Einträge) in einer gesammelten Konfliktliste zeigen, statt einzelner aufeinanderfolgender Dialoge. Den Rundenstart halten nur echte Ausschlussgründe an; reine Hinweise blockieren nicht. | Muss |
| A-30 | Datenschutz: Die Anforderungen im Abschnitt „Datenschutz“ sind verbindlich. | Muss |


## Technische Implementierungsanforderungen

| ID | Anforderung | Priorität |
| - | - | - |
| T-01 | Die Verbindung muss serverseitig atomar erzeugt werden. Zwei gleichzeitig gestartete Verbindungsversuche dürfen nicht zu zwei schreibberechtigten PTM-Dokumenten führen. | Muss |
| T-02 | Jeder schreibende Aufruf von PTM an PTM Online muss die Dokument-ID und den Lease-Token übermitteln; der Server muss beides prüfen. | Muss |
| T-03 | Für jede lokale Meldung muss eine stabile lokale UUID gespeichert werden. Zeilennummer, Sortierung, Name und E-Mail-Adresse dürfen nicht als Identität verwendet werden. Die UUID identifiziert die Meldung (Team), die Benutzer-ID den einzelnen registrierten Spieler (T-17). | Muss |
| T-04 | Die Zuordnung lokale UUID ↔ Online-Anmeldungs-ID muss im technischen Sync-Speicher gehalten werden, mit dem Inhalt nach Abschnitt „Identitäten und Mapping-Tabelle“. Beim Sortieren der Meldeliste muss die UUID bei der Meldung bleiben. | Muss |
| T-05 | Online-Importe dürfen nur im explizit ausgelösten Meldungsabgleich die Meldeliste verändern. Der Rundenstart darf fehlende Meldungen prüfen und warnen, aber nicht verdeckt importieren. | Muss |
| T-06 | Ein Import muss alle bestätigten Anmeldungen mit gültiger Anmeldeeinheit anlegen (1 Person bzw. 2 Personen bis zur Formationsstärke), unvollständige Formée-Teams gekennzeichnet. Anmeldungen mit falscher Personenzahl oder nicht zuordenbare Einträge müssen mit Grund sichtbar bleiben und beim nächsten Abgleich erneut prüfbar sein. | Muss |
| T-07 | Der Check-in-Push und andere Netzaufrufe dürfen die LibreOffice-Oberfläche, die Auslosung oder UNO-Zugriffe nicht blockieren. UI-Änderungen müssen auf dem LibreOffice-Hauptthread erfolgen. | Muss |
| T-08 | Bei Fehlern muss der zuletzt erfolgreich bekannte Sync-Zeitpunkt unverändert bleiben, sofern der Import nicht vollständig verarbeitet wurde. | Muss |
| T-09 | PTM muss alle lokalen Änderungen, die während einer Unterbrechung entstehen, puffern und danach vollständig übertragen, auch wenn sie gegenüber dem zuletzt gemerkten Stand gleich wirken. Das gilt für eine bewusste Pause (A-09) ebenso wie für einen Netz- oder Serverausfall ohne Pause (KP-05, KP-09). Der Puffer muss mit dem Dokument gespeichert werden und einen Neustart von LibreOffice überstehen. Aufträge werden nur auf dem LibreOffice-Hauptthread aus einem Dokument-Snapshot erzeugt, fertig serialisiert gespeichert und erst dann dem Hintergrundversand übergeben; der Hintergrund liest und schreibt keine Dokumentinhalte. Beim lokalen Turnierstart werden ungesendete Vorstart-Aufträge verworfen (KP-05). | Muss |
| T-10 | Benutzertexte, Fortschritt, Warnungen und Fehler müssen lokalisiert und so konkret sein, dass die Turnierleitung Ursache und nächste Aktion erkennt. | Muss |
| T-11 | Freigabelinks für private Turniere müssen widerrufbar sein; im Speicher darf nur ihr kryptografischer Hash liegen. Die Berechtigung muss beim Detailabruf, beim Anmeldeformular und beim Absenden serverseitig geprüft werden. | Muss |
| T-12 | Der Übergang zu `running` und die Sperre neuer Anmeldungen müssen in einer atomaren Serveroperation erfolgen, damit parallele Anmeldeversuche nicht nach dem Start durchrutschen. Da D1 keine interaktiven Transaktionen bietet, müssen alle Prüfungen aus KP-02 (Status, Anmeldeschluss, Kapazität, Doppelbelegung) bzw. für den PTM-Zugangsweg die Prüfungen aus T-24 (Bindung, Lease, Zähler, Status, Kennzeichnung `over_capacity`) jeweils zusammen mit dem Anlegen als bedingte Einzelbefehle bzw. als D1-Batch umgesetzt werden, deren Wirkung über die Zahl der betroffenen Zeilen geprüft wird. Nebenläufigkeitstests mit parallelen Anmeldungen sind Pflicht. Dasselbe gilt für die atomare Verbindung (T-01) und die Übernahme (A-19). | Muss |
| T-13 | Die Live-Ansicht muss inhaltlich an der Online-Anmeldungs-ID hängen (für alle Personen der Anmeldung identisch) und den Zugriff ausschließlich anhand der stabilen Benutzer-IDs der verknüpften Personen-Slots autorisieren; das absendende Konto hat keine Sonderrolle. Die Kontakt-E-Mail einer Anmeldung darf nicht als Login- oder Live-Berechtigung dienen. | Muss |
| T-14 | Änderungen an Kontakt- und Slot-E-Mails, Kontoverknüpfungen (automatisch, „Das bin ich nicht“, „Konto neu zuordnen“), manuellen Besetzungsänderungen, Anmeldestatus, Entscheidungen zu online stornierten Meldungen, Bindungsübernahme, Lösen der Bindung und Löschung müssen mit Zeitpunkt, handelnder Rolle und Zielobjekt revisionssicher protokolliert werden. | Muss |
| T-15 | Das Sync-Blatt muss pro Meldung den zuletzt abgeglichenen Namen und Online-Status sowie ausstehende Aufträge (z. B. „online stornieren“) und den Vermerk „lokal entfernt“ speichern. | Muss |
| T-16 | Der Schreib-Lease darf keine zeitliche Gültigkeit haben. Der Server muss ein ausdrückliches, protokolliertes Lösen der Bindung durch den Veranstalter anbieten. | Muss |
| T-17 | PTM muss die Benutzer-ID pro Person im technischen Sync-Speicher an der Meldung halten, sortierstabil und nicht als freie Zelle editierbar. Import, Anlage, Check-in, Runden- und Ranglistenpush müssen sie übertragen; der Server muss jede empfangene Benutzer-ID auf Existenz und auf Zugehörigkeit zur betreffenden Anmeldung prüfen. | Muss |
| T-18 | Die Teambesetzung muss pro Person-Slot (Name, optionale Benutzer-ID) übertragen werden. Das Sync-Blatt muss die zuletzt abgeglichene Besetzung speichern, damit einseitige und beidseitige Änderungen unterscheidbar sind (E-16). Manuelle Online-Besetzungsänderungen in der Weboberfläche sind ausschließlich Turnierersteller, Mitverwaltern und Admins erlaubt, und nur bis `running` (nicht begrenzt durch den Anmeldeschluss, E-40); der Server muss diese Berechtigung prüfen. Übertragungen aus dem verbundenen PTM-Dokument mit gültigem Schreib-Lease (T-02) sind davon ausgenommen und immer zulässig, unabhängig davon, welchem berechtigten Konto der API-Key gehört. Bei Mêlée muss PTM die Teamzuordnung (Team-UUID → Online-Anmeldungs-IDs) nach der Mêlée-Übernahme übertragen. | Muss |
| T-19 | Jeder schreibende Aufruf muss zusätzlich einen fortlaufenden Schreibzähler des Dokuments übermitteln. Der Server speichert den zuletzt angenommenen Zählerstand und lehnt kleinere oder gleiche Stände mit dem Code `document_forked` ab (E-24). Wiederholungen regelt T-23: Der Zähler wird nur für neue Auftrags-IDs geprüft. | Muss |
| T-20 | Datenbankänderungen in PTM Online für diese Anforderung (Personen-Slots, Slot-E-Mails, Idempotenzschlüssel, Löschnachweis, Schreibzähler) dürfen nur per ADD COLUMN oder neuer Tabelle erfolgen, nie per Neuaufbau einer Tabelle mit eingehenden ON-DELETE-CASCADE-Fremdschlüsseln. Nach jeder Migration auf dem Server sind die Zeilenzahlen betroffener Tabellen zu prüfen. | Muss |
| T-21 | PTM muss eine Funktion „Zuordnung vom Server wiederherstellen“ anbieten, die die Zuordnung UUID ↔ Online-Anmeldungs-ID sowie den zuletzt abgeglichenen Stand anhand der serverseitig gespeicherten Idempotenzschlüssel neu aufbaut, wenn das Sync-Blatt beschädigt oder unvollständig ist. | Muss |
| T-22 | Übernahme der Bindung, Lösen der Bindung, Zurücksetzen von `running` und Löschen eines verbundenen Turniers müssen dem Turnierersteller per Postbox mitgeteilt werden, wenn ein anderes Konto (Mitverwalter oder Admin) sie auslöst. | Muss |
| T-23 | Jeder schreibende Auftrag von PTM erhält beim Entstehen eine eigene Auftrags-ID (UUID), die zusammen mit Zählerstand und Nutzlast im Puffer (T-09) gespeichert wird, damit ein Wiederholungsversuch auch nach einem Neustart dieselbe ID verwendet. Der Server speichert pro Turnier Auftrags-ID, Hash der Nutzlast und die erzeugte Antwort. Kommt dieselbe Auftrags-ID mit identischem Hash erneut, liefert der Server die gespeicherte Antwort ohne erneute Wirkung und ohne Zählerprüfung. Kommt dieselbe Auftrags-ID mit anderem Hash, lehnt er mit `idempotency_mismatch` ab und ändert nichts. Nur eine neue Auftrags-ID wird gegen den Schreibzähler geprüft (T-19). Die Einträge werden bis zur Löschfrist nach DS-04 aufbewahrt. Absturzsicherheit: Die Registrierung der Auftrags-ID (mit Prüfung von Zähler und Bindung), die fachlichen Änderungen und der Abschluss mit gespeicherter Antwort laufen in genau einer Datenbanktransaktion; die Antwort wird aus dem Zustand nach den Änderungen berechnet. Einen sichtbaren Zwischenzustand „in Bearbeitung“ gibt es nicht. Die lokale UUID als Idempotenzschlüssel der Online-Anlage (Abschnitt „Identitäten und Mapping-Tabelle“) bleibt davon unberührt. | Muss |
| T-24 | Die Online-Anlage lokaler Meldungen durch PTM ist ein eigener, lease-gebundener Zugangsweg und nicht der Anmeldeweg nach KP-02. Er prüft: gültige Bindung, Lease und Schreibzähler (T-02, T-19), Status nicht abgeschlossen (A-05), Anmeldeeinheit (E-20) und Idempotenz über die lokale UUID. Er ist ausgenommen von Kapazität, Warteliste, Anmeldeschluss, automatischem Anmeldeschluss zum Turnierbeginn und Freigabelink. Überschreitet die Anlage die Kapazität, setzt der Server in derselben atomaren Operation die Kennzeichnung `over_capacity` und schreibt einen Audit-Eintrag (T-14). Eine Doppelbelegung einer Benutzer-ID führt wie online zum Konflikt (KP-06 b). | Muss |


## Prüffälle für die Abnahme

| ID | Ausgangslage | Aktion | Erwartetes Ergebnis |
| - | - | - | - |
| P-01 | Passendes Online-Turnier, gültiger API-Key | Verbinden | Verbindung entsteht, Sync-Speicher enthält Dokumentbindung und Lease; nur dieses Dokument darf schreiben. |
| P-02 | Drei bestätigte Online-Teams, lokale Liste leer | Meldungen abgleichen | Genau drei lokale, inaktive Meldungen werden angelegt; keine ist eingecheckt. |
| P-03 | Eine offene und eine bestätigte Online-Anmeldung | Meldungen abgleichen | Nur die bestätigte Anmeldung wird lokal angelegt. |
| P-04 | Lokale Nachmeldung ohne Online-ID | Meldungen abgleichen, danach denselben Abgleich wiederholen | Die Meldung wird genau einmal online angelegt und anschließend verknüpft. |
| P-05 | Zwei unterschiedliche Meldungen mit gleichem Namen | Meldungen abgleichen | Keine unsichere Zuordnung; sichtbarer Hinweis mit Korrekturweg. |
| P-06 | Verbindung während des Imports unterbrochen | Abgleich nach Wiederherstellung erneut starten | Keine Duplikate; nicht vollständig verarbeitete Meldungen werden erneut geprüft. |
| P-07 | Bestätigte Online-Meldung fehlt lokal | Erste Runde starten | PTM warnt sichtbar und bietet an, den Start abzubrechen und abzugleichen. |
| P-08 | Zwei PTM-Dateien verbinden sich gleichzeitig | Beide verbinden | Höchstens eine erhält die Schreibberechtigung; die andere erhält einen Konflikt statt einer stillen Übernahme. |
| P-09 | Meldeliste wurde nach der Verbindung umsortiert | Abgleich | Alle Zuordnungen bleiben über die UUID erhalten; online ändert sich nichts. |
| P-10 | Name in einer Zeile mit Online-ID wurde lokal korrigiert | Abgleich | Die zugeordnete Online-Anmeldung erhält den korrigierten Namen; es entsteht keine neue Anmeldung und keine Tauschlogik greift. |
| P-11 | Sync ist pausiert, Check-ins ändern sich | Sync fortsetzen | Alle während der Pause aufgelaufenen Änderungen werden übertragen. |
| P-12 | Netzfehler beim Rundenstart | Runde erzeugen | Die Runde wird lokal nicht blockiert; der Fehler wird sichtbar dokumentiert. |
| P-13 | Privates, freigegebenes Turnier | Ohne und mit gültigem Freigabelink anmelden | Ohne Link wird der Zugriff abgelehnt; mit Link ist die Anmeldung bis zum Start möglich. |
| P-14 | Turnierstatus wechselt parallel zum Absenden einer Anmeldung auf `running` | Anmeldung absenden | Anmeldung wird serverseitig abgelehnt und nicht angelegt. |
| P-15 | Die ursprüngliche PTM-Datei ist verloren | Neues Dokument verbindet und bestätigt die Übernahme | Alte Bindung verliert Schreibrecht; bestätigte Online-Meldungen werden importiert; Hinweis auf nicht synchronisierte lokale Daten erscheint. |
| P-16 | Teilnehmer ändert verifizierte Profil-E-Mail | „Meine Live-Turniere“ öffnen und eine konto-bezogene Nachricht auslösen | Bestehende Anmeldung bleibt sichtbar; Nachricht geht an die neue Profil-E-Mail. |
| P-17 | Turnierleitung korrigiert die E-Mail von Spieler 1 einer Anmeldung | Korrektur speichern | Nur diese Anmeldung ändert sich; Benutzerprofil und fremde Kontoverknüpfungen bleiben unverändert; Audit-Eintrag entsteht. |
| P-18 | Teilnehmer wurde lokal eingecheckt | Live-Ansicht seiner Anmeldung über den persönlichen Link öffnen | Ansicht aktualisiert Status „eingecheckt“ und zeigt ab Auslosung Team, Runde, Gegner und Bahn; es geht weder eine E-Mail noch eine Postbox-Nachricht raus (E-09). |
| P-19 | Privates Turnier, Formular über Freigabelink geöffnet | Link widerrufen, dann Formular absenden | Ablehnung „Link nicht mehr gültig“; keine Anmeldung; frühere Anmeldungen über den Link bleiben bestehen. |
| P-20 | Turnier mit Anmeldungen | Sichtbarkeit öffentlich ↔ privat wechseln | Listung folgt der Sichtbarkeit; Anmeldungen und Live-Zugriff bleiben; neue private Anmeldungen nur mit Link. |
| P-21 | Entwurf mit Freigabelink; Turnier mit Anmeldungen | Über den Link anmelden; zurück auf Entwurf setzen | Keine Anmeldung möglich; Rückkehr zu Entwurf wird mit Anzahl der Anmeldungen abgelehnt. |
| P-22 | Verbinden gelingt serverseitig, Antwort geht verloren | Dasselbe Dokument verbindet erneut | Die Verbindung wird als dieselbe erkannt; kein Konflikt, kein zweiter Lease. |
| P-23 | Zwei lokale Meldungen vor der Verbindung | Verbinden, danach abgleichen | Verbinden ändert nichts; erst der Abgleich legt beide genau einmal online an. |
| P-24 | Online-Kapazität voll | Lokale Nachmeldung abgleichen | Online als bestätigt angelegt, in der Zusammenfassung als „über Kapazität“ ausgewiesen. |
| P-25 | Kein Netz vor der ersten Runde | Erste Runde starten | Hinweis mit Zeitpunkt des letzten Abgleichs; Start erst nach Bestätigung; Bestätigung im Sync-Blatt protokolliert. |
| P-26 | Start ohne Netz; danach geht online eine Anmeldung ein; Netz kommt zurück | Weiterarbeiten, dann abgleichen | `running` wird als erster Schreibvorgang gesetzt; die Anmeldung trägt „nach Turnierstart eingegangen“, wird nicht importiert und im Abgleich gesondert gezeigt; der Hinweis „Turnierstart nicht übertragen“ war bis dahin sichtbar. |
| P-27 | Turnier `running` | Erste Runde in PTM löschen | Online bleibt `running`; neue Anmeldungen bleiben gesperrt. |
| P-28 | Team online angemeldet und vor dem Abgleich lokal zusätzlich erfasst | Abgleichen | Weder Neuanlage noch Import; Anzeige „möglicherweise identisch“; „verknüpfen“ ergibt genau eine Meldung. |
| P-29 | Konto X steht bereits in einem Personen-Slot einer aktiven Anmeldung | Zweite Anmeldung mit X in einem Slot absenden; zusätzlich zwei Gastanmeldungen mit gleichem Namen | Zweite Anmeldung mit X angenommen, beide als Konflikt markiert, X erhält eine Postbox-Nachricht, das absendende Konto sieht keinen Hinweis; Gastanmeldungen angenommen und als „möglicherweise doppelt angemeldet“ markiert. |
| P-30 | Dieselbe Benutzer-ID in zwei Teams | Beide einchecken, Runde auslosen | Beide als Konflikt markiert und nicht ausgelost, bis die Turnierleitung auflöst. |
| P-31 | Verbundenes, laufendes Turnier | a) Server liefert 404/403/Timeout, b) Turnier wird gelöscht | a) Verbindung bleibt, Fehler mit nächster Aktion; b) erst `tournament_deleted` beendet die Verbindung und archiviert das Sync-Blatt; die Live-Ansicht zeigt einen Löschhinweis. |
| P-32 | Laufendes Turnier mit Online-Runden, Datei verloren | Übernahme mit neuem Dokument, dann Runde pushen | Warnung „n Online-Runden vorhanden“; Überschreiben nur nach ausdrücklicher Bestätigung. |
| P-33 | Live-Ansicht ist geöffnet | Einchecken, auschecken, erneut einchecken | Die Live-Ansicht folgt jedem Wechsel; keine Nachricht (E-09). |
| P-34 | Lokale Nachmeldung ohne Konto nach dem Start | Auslosen und Runde pushen | Keine Online-Anmeldung; die Person erscheint nur namentlich in Paarung und Rangliste. |
| P-35 | Person ohne Konto in einem Slot mit Slot-E-Mail; später Konto mit dieser Adresse, danach Konto gelöscht | Konto verifizieren, dann löschen | Verknüpfung erst nach Verifikation und bei Eindeutigkeit, protokolliert; nach dem Löschen bleibt eine Gastanmeldung. |
| P-36 | Slot mit Konto A verknüpft | Turnierleitung korrigiert die Slot-E-Mail auf die Adresse von Konto B | Verknüpfung bleibt bei A; B erhält keinen Live-Zugriff; Audit-Eintrag entsteht. |
| P-37 | Importierte, eingecheckte Meldung | Online stornieren, abgleichen, dann „bewusst behalten“; zweiter Fall: online wieder bestätigen | Markierung „online storniert“ und Ausschluss von der Auslosung; nach „bewusst behalten“ wieder auslosbar ohne neue Online-Anmeldung; nach erneuter Bestätigung entfällt die Markierung. |
| P-38 | Verknüpfte Meldung | a) löschen mit „online stornieren“ ohne Netz, b) „nur lokal entfernen“, c) Zeile manuell löschen; jeweils abgleichen | a) Stornierung wird nachgeholt; b) online unverändert, kein Re-Import; c) Rückfrage statt Storno oder Import. |
| P-39 | Name seit letztem Abgleich nur online / beidseitig unterschiedlich / beidseitig gleich geändert | Abgleich vor und nach `running` | Übernahme nach lokal; Konflikt mit korrekter Vorauswahl ohne Datenänderung; kein Konflikt. |
| P-40 | Verbundenes Dokument 48 Stunden offline | Danach zweites Dokument verbindet; danach Veranstalter löst Bindung online | Erstes Dokument schreibt weiter; zweites erhält nur die Übernahme nach KP-08; nach dem Lösen werden Schreibvorgänge des ersten Dokuments abgewiesen, Audit-Eintrag entsteht. |
| P-41 | Mêlée-Anmeldung, Doublette: 7 eingecheckte Einzelanmeldungen, Teams gebildet; danach 1 weiterer Check-in | Abgleich; dann Mêlée-Übernahme erneut | Der Abgleich bildet keine Teams; das erneute Bilden verwendet nur die noch nicht übernommenen Personen (Teamgrößen nach der vorhandenen Mêlée-Regel); bestehende Teams bleiben unverändert; online bleiben alle 8 Anmeldungen Einzelanmeldungen mit Teamzuordnung. |
| P-42 | Vollständiges, eingechecktes Formée-Team (Triplette) | Eine Person fehlt beim Check-in und wird entfernt | Team wird als unvollständig angezeigt, nicht ausgelost und nicht automatisch aufgelöst; die Online-Besetzung wird beim nächsten Push aktualisiert. |
| P-43 | *(Erweiterung EW-01)* Team A/B online angemeldet (beide mit Konto); vor dem Abgleich lokal mit denselben Anmelde- bzw. Spieler-Codes erfasst | Abgleich | Automatische Verknüpfung, genau eine Anmeldung, Zusammenfassung „1 verknüpft“. |
| P-44 | Person X mit Konto ist online in Team 1 angemeldet | X online zusätzlich in Team 2 eintragen; in einer zweiten Variante in PTM eine gleichnamige Person in ein lokales Team aufnehmen und abgleichen | Online: angenommen, beide Anmeldungen als Konflikt markiert (KP-06 b). Lokal: nur Namenshinweis nach KP-06 c), keine automatische Wirkung. |
| P-45 | Importiertes Team mit Person X (Konto) | In PTM X durch Person Y ersetzen, abgleichen | Online-Slot enthält Y ohne Benutzer-ID; X verliert die Live-Ansicht dieses Teams; die Benutzer-ID von X lässt sich in PTM nicht direkt bearbeiten. |
| P-46 | Slot einer Online-Anmeldung mit Konto A verknüpft | In PTM Online die Kontakt-E-Mail und die Slot-E-Mail auf Adressen von Konto B korrigieren, abgleichen | Verknüpfung bleibt bei A (KP-11); PTM erhält weiter die Benutzer-ID von A. |
| P-47 | Lokale Nachmeldung einer registrierten Person vor `running` | Abgleich, online die Slot-E-Mail eintragen (E-22), erneut abgleichen, Check-in | Nach dem zweiten Abgleich trägt die Meldung in PTM die Benutzer-ID; die Person sieht den Check-in in der Live-Ansicht ihrer Anmeldung. |
| P-48 | *(Erweiterung EW-01)* Online-Team A/B, lokal Team A/C erfasst (A, B, C mit Konto) | Abgleich | Keine automatische Verknüpfung; Hinweis „möglicherweise dasselbe Team“; nach „verknüpfen“ genau eine Anmeldung mit abgeglichener Besetzung. |
| P-49 | Anmeldephase offen | Turnierersteller tauscht in Team A/B online den Partner B gegen D, danach Abgleich | Lokale Besetzung wird übernommen; B verliert, D erhält die Live-Ansicht; Team behält UUID und Online-ID. |
| P-50 | Team eingecheckt | Online und lokal wird die Besetzung unterschiedlich geändert, dann Abgleich | Besetzungskonflikt ohne Datenänderung; lokaler Stand vorausgewählt. |
| P-51 | Triplette | Online Anmeldung mit 1, 2, 3 und 4 Personen absenden | 1 und 4 abgelehnt (Anmeldeeinheit 2 bis 3); 2 als unvollständig angenommen; 3 angenommen. |
| P-52 | Supermêlée, Mêlée-Anmeldung und Tête-à-tête | Anmeldung mit zwei Personen absenden | Jeweils abgelehnt; die Anmeldung ist dort genau eine Person. |
| P-53 | Mêlée-Anmeldung, Check-in abgeschlossen, Teams noch nicht gebildet | Erste Runde starten | Start wird angehalten mit Hinweis „Mêlée-Teams noch nicht gebildet“ und Angebot, den Schritt jetzt auszuführen; es wird nicht verdeckt gebildet. |
| P-54 | Mêlée-Teams gebildet, danach checkt eine weitere Person ein | Erste Runde starten | Vorabcheck nennt die nicht zugeordnete Person; Turnierleitung führt den Schritt erneut nur für offene Personen aus oder startet bewusst ohne sie. |
| P-55 | Kein Netz, Sync nicht pausiert | Drei Check-ins setzen, Dokument speichern, LibreOffice neu starten, Netz wiederherstellen | Alle drei Check-ins werden nach Rückkehr des Netzes übertragen; kein Check-in geht durch den Neustart verloren. |
| P-56 | Doublette-Team A/B, beide Slots mit Konto verknüpft | A und B öffnen die Live-Ansicht vor und nach Check-in; danach wird B online durch D ersetzt | A und B sehen identischen Inhalt derselben Anmeldung; nach dem Wechsel sieht D denselben Inhalt, B hat keinen Zugriff mehr. |
| P-57 | Lokale Nachmeldung vor der Verbindung; danach verbinden und zweimal abgleichen, wobei die Antwort der ersten Online-Anlage verloren geht | Abgleich wiederholen | Die Mapping-Tabelle enthält genau eine Zeile UUID ↔ Online-Anmeldungs-ID; online existiert genau eine Anmeldung (Idempotenzschlüssel UUID). |
| P-58 | Sync pausiert, Online-Anmeldung offen | Erste Runde starten | Vorabcheck weist auf die offene Online-Anmeldung hin; nach Wahl „nur `running` senden“ ist die Online-Anmeldung gesperrt, alle übrigen Übertragungen bleiben pausiert. |
| P-59 | Konto V (z. B. Vereinsvertreter oder Admin) steht in keinem Slot | V meldet drei Teams an | Alle drei Anmeldungen werden angenommen; V erhält dadurch keine Einträge unter „Meine Live-Turniere“ und keine Check-in-Nachricht (ein Admin sieht das Turnier nur über seine Verwaltungsansicht); die Teammitglieder werden über ihre Slot-E-Mails verknüpft. |
| P-60 | Team A/B, abgeschickt von einem Dritten ohne eigenen Slot | Anmeldung absenden, bestätigen | Bestätigung mit persönlichem Live-Link nur an die Slot-E-Mails (Spieler 1 Pflicht); der Melder ohne Slot bekommt nichts und sieht die Anmeldung nicht unter „Live“; eine Verknüpfungsnachricht gibt es nicht. |
| P-61 | Team A/B, A mit Konto verknüpft | A versucht online, B durch D zu ersetzen; danach macht es ein Admin | Änderung durch A serverseitig abgelehnt; Änderung durch den Admin angenommen und beim nächsten Abgleich lokal übernommen. |
| P-62 | Mitverwalter M; PTM-Dokument ist mit dem API-Key von M verbunden | Beim Check-in eine Person des Teams lokal austauschen und pushen; in einem zweiten Team ändert M die Besetzung manuell in der Weboberfläche | Beide Änderungen werden angenommen; die manuelle Änderung wird beim nächsten Abgleich lokal übernommen. |
| P-63 | Verbundene Datei wurde kopiert; Original und Kopie schreiben nacheinander | Check-in in der Kopie pushen, danach im Original | Der zweite Schreibvorgang mit veraltetem Zählerstand wird mit `document_forked` abgelehnt; PTM zeigt den Hinweis auf eine Kopie. |
| P-64 | Verbundenes Turnier vor der Veröffentlichung, Testlauf | Erste Runde starten, danach online `running` zurücksetzen; zweiter Fall: mit bereits übertragenem Rundenergebnis zurücksetzen | Warnung vor dem Start; Zurücksetzen ohne Ergebnis möglich und protokolliert, Anmeldung bleibt geschlossen bis zum ausdrücklichen Öffnen; mit Ergebnis abgelehnt. |
| P-65 | Turnier ohne Netz, angesetzter Beginn 10:00 | Um 10:01 online anmelden | Abgelehnt „Anmeldung geschlossen“, obwohl PTM `running` nie übertragen hat. |
| P-66 | Zeilen im Sync-Blatt gelöscht | „Zuordnung vom Server wiederherstellen“, dann abgleichen | Zuordnungen vollständig wiederhergestellt; keine Dubletten, keine falschen Konflikte. |
| P-67 | Mitverwalter übernimmt die Bindung während `running` | Übernahme bestätigen | Turnierersteller erhält eine Postbox-Nachricht; Audit-Eintrag entsteht. |
| P-68 | Konto X, Slot-E-Mail von X wird von einem Fremden in ein Team eingetragen | Absenden; X meldet sich danach selbst in einem anderen Team an | Absender sieht keinen Verknüpfungsstatus; X erhält eine Postbox-Nachricht; die eigene Anmeldung von X wird angenommen, beide Anmeldungen stehen als Konflikt in der Konfliktliste. |
| P-69 | Push eines Check-ins; Antwort geht verloren; LibreOffice wird neu gestartet | Puffer wird erneut übertragen; zusätzlich wird testweise derselbe Auftrag mit veränderter Nutzlast gesendet | Wiederholung mit gleicher Auftrags-ID und gleicher Nutzlast erhält dieselbe Antwort, keine doppelte Wirkung, kein `document_forked`; gleiche Auftrags-ID mit anderer Nutzlast wird mit `idempotency_mismatch` abgelehnt. |
| P-70 | Kapazität voll, Anmeldeschluss überschritten, Turnier nicht `running` | Öffentliche Anmeldung absenden; parallel lokale Nachmeldung abgleichen | Öffentliche Anmeldung abgelehnt bzw. Warteliste; lokale Nachmeldung über den PTM-Zugangsweg angelegt, als `over_capacity` gekennzeichnet, Audit-Eintrag vorhanden. |
| P-71 | Supermêlée, 2. Spieltag mit neuem Online-Turnier verbunden; Stammspieler A online angemeldet, B nur lokal für den Spieltag gemeldet, C spielt nicht, D neu online angemeldet | Abgleichen | A ohne Rückfrage mit seiner Pool-Zeile verknüpft (behält die Spieler-Nr), B online angelegt, C nicht angelegt, D als neue Zeile übernommen. |
| P-72 | Ein Schreibauftrag wird online fachlich abgelehnt (z. B. Besetzung nach Turnierstart gesperrt) | Abgleichen, dann „Zur Kenntnis genommen“ wählen und erneut abgleichen | Der Auftrag steht mit Schreibzähler und Hinweis in der Konfliktliste; danach nicht mehr, die Protokollzeile im Sync-Blatt bleibt (quittiert). |
| P-73 | Online-Anmeldung offen, Turniertag erreicht | Abgleichen, Rückfrage bejahen | Online-Anmeldung geschlossen, Auftrag im Audit-Log mit Rolle „document“; ohne Netz nachgeholt. |
| P-74 | Importierte, nicht eingecheckte Meldung | a) Online stornieren, abgleichen, dasselbe Team neu anmelden, abgleichen; b) auf die Warteliste setzen, abgleichen, wieder bestätigen, abgleichen; c) Supermêlée: Spieler am Spieltag stornieren, abgleichen, neu anmelden, abgleichen | a) und b) Meldung nach dem ersten Abgleich entfernt, nach dem zweiten genau einmal in der Meldeliste; c) Spieler bleibt im Pool, Neuanmeldung wird mit seiner Pool-Zeile verknüpft, kein Doppeleintrag. |
| P-75 | Ein Konto mit der E-Mail X ist verifiziert | Zwei Anmeldungen mit Slot-E-Mail X und verschiedenen Namen (z. B. Ehepartner) absenden; zusätzlich dieselbe Person mit X in Schreibvariante (Groß-/Kleinschreibung, Akzente) zweimal anmelden | Verschiedene Namen: kein Konflikt, kein Dubletten-Hinweis, beide werden ausgelost. Gleicher Name in Schreibvariante: Konflikt nach KP-06 b. Gäste ohne Konto mit gleicher E-Mail: weiterhin „möglicherweise doppelt angemeldet“. |
| P-76 | Turnier | Anmeldung bestätigen, Link aus der Mail ohne Login öffnen, Seite „Live“ neu laden, Push aktivieren | Team-Ansicht ohne Konto; das Team steht unter „Auf diesem Gerät gemerkt“; Push bei neuer Runde öffnet den Link. |
| P-77 | Anmeldung mit persönlichem Link | Anmeldung stornieren oder das Turnier löschen, Link öffnen | „Dieser Live-Link ist ungültig oder abgelaufen“; ein gemerkter Eintrag verschwindet vom Gerät. |
| P-78 | Bestehendes Turnier mit altem `live_view_enabled = 0` | Migration ausführen, Anmeldung bestätigen, Runde übertragen | Link in der Bestätigung, Push und Eintrag unter „Live“ sind verfügbar; die Migration setzt den Altdatenwert auf 1. Seit E-21 (2026-10-18) gilt das nur für Bestandsturniere; neue Turniere starten ohne Freischaltung (P-82). |
| P-79 | Offene Anmeldung mit Teamname | Mit Grund ablehnen; danach ein anderes Team mit demselben Teamnamen anmelden; Live-Link der abgelehnten Anmeldung öffnen; abgleichen | Status „Abgelehnt“, Grund in der Verwaltung sichtbar; Team erhält E-Mail und Postbox-Nachricht mit Grund; öffentliche Meldeliste ohne die Anmeldung; neuer Teamname wird angenommen; Live-Link ungültig; PTM übernimmt die Anmeldung nicht. |
| P-80 | Offene bzw. abgelehnte Anmeldung | a) Im Bearbeiten-Dialog bzw. per Dokument-Sync den Status `rejected` setzen; b) abgelehnte Anmeldung über Bearbeiten auf „Bestätigt“ setzen; c) bereits importierte Meldung online auf offen setzen und ablehnen, abgleichen | a) Abgelehnt mit „nur über die Ablehnen-Funktion“, Status unverändert; b) bestätigt, Grund, Zeitpunkt und Bearbeiter geleert; c) wie P-74 bzw. P-37: entfernt oder, wenn eingecheckt, von der Auslosung ausgeschlossen, Anzeige „Abgelehnt“. |
| P-81 | Laufende Doublette, Ergebnismeldung eingeschaltet | Spieler aus Team B meldet aus seiner Sicht 13:7; danach meldet Team A parallel ein Ergebnis; anschließend beginnt die nächste Runde | Gespeichert wird `score_a = 7`, `score_b = 13`. Die parallele zweite Meldung erhält einen Konflikt und überschreibt nichts. Die Erfolgsmeldung verschwindet mit der neuen Partie. Über den persönlichen Link bzw. Live-QR gelingt die Meldung auch ohne Login. Mit einem fremden Konto, einem ungültigen Link, bei zurückgezogener Teilnahme oder bei abgeschalteter Einstellung ist die Meldung abgelehnt. |
| P-82 | Neues Turnier, Live-Ansicht nicht freigeschaltet | Neues Turnier anlegen (Live-Ansicht und Ergebnismeldung sind seit 2026-11-21 standardmäßig an), in der Spielverwaltung „Live-Ansicht freischalten“ abschalten; Ergebnismeldung ankreuzen wollen; Anmeldung bestätigen, Live-Link öffnen, Push aktivieren, Runde übertragen; danach Live-Ansicht freischalten und neu laden | „Live-Ansicht freischalten“ ist aus, „Spieler dürfen Ergebnisse … melden“ gesperrt; der Link zeigt deutlich „Live-Ansicht von der Turnierleitung nicht freigeschaltet“ (E-42) ohne Runden und Rangliste; Push-Abo abgelehnt, kein Push bei neuer Runde, Ergebnismeldung abgelehnt. Nach der Freischaltung zeigt der Link die Team-Ansicht. |
| P-83 | Laufendes Online-Turnier ohne Dokument: a) Doublette Formée, b) Triplette Formée, c) Supermêlée; d) Turnier nach Start aus dem Dokument | Unter „Turnier starten“ nachmelden | a) Spieler und Partner sind Pflicht, die Meldung ist sofort bestätigt und aktiv; b) Partner Pflicht, Partner 2 optional, aber vollständig, sobald etwas eingetragen ist; c) eine Person; d) Server lehnt mit „Die Meldeliste wird nach Turnierstart ausschließlich im Turnierdokument geführt.“ ab. |
| P-84 | Neues Turnier bzw. bestehendes Turnier mit Rangliste ohne Supermêlée | a) Rangliste mit Formée anlegen; b) Trip-Tête mit Doublette anlegen; c) Anmeldeart von Supermêlée auf Formée wechseln; d) Altturnier umbenennen; e) Altturnier auf Formation Triplette ändern | a), b) Formular bietet die Kombination nicht an, Server lehnt ab; c) System springt auf Formule X; d) Speichern gelingt; e) Server lehnt ab. |
| P-85 | Turnier mit System Liga, Turnierleitung angemeldet; anonymer Besucher | Turnierformular, Turnierverwaltung und „Turnier starten“ öffnen; als Besucher Turnierliste und Anmeldeseite öffnen | Roter Hinweis mit Link zu PTM Desktop im Formular, rotes Kennzeichen in der Verwaltung, unter „Turnier starten“ rotes ✕ und Hinweis statt Start-Button, keine Online-Abfragen der Runden; für den Besucher keine Kennzeichnung. |
| P-86 | Gast ohne Konto ist mit Name N und E-Mail X aktiv angemeldet; Doublette-Team A+B ist angemeldet | a) N mit X erneut absenden (andere Schreibweise, X in Großbuchstaben); b) N mit anderer E-Mail; c) nach Ablehnung der ersten Anmeldung N mit X erneut; d) A+B erneut, A mit anderem Partner; e) Turnierleitung legt N mit X an | a) abgewiesen mit „Diese Anmeldung liegt für dieses Turnier bereits vor“, keine neue Zeile; b), c) angenommen, b) als „möglicherweise doppelt angemeldet“ markiert; d) A+B abgewiesen, A mit anderem Partner angenommen; e) angenommen. |
| P-87 | Bestätigte Doublette mit E-Mail, Live-Ansicht freigeschaltet, Link verschlüsselt gespeichert; zweite Anmeldung mit nur als Hash gespeichertem Link (E-32) | a) QR-Code anzeigen, dann „Live-Link erneut senden“; b) Anmeldung auf offen setzen und wieder bestätigen; c) bei der zweiten Anmeldung „Live-Link erneut senden“, dann „Neuen Live-Link senden“ | a) Mail enthält denselben Link wie der QR-Code, ohne Hinweis auf einen ungültigen Link; QR-Code und Link bleiben gültig; Protokoll `live_link_resent`. b) Die Bestätigung enthält denselben Link. c) Erst Hinweis „kann nicht erneut verschickt werden“ ohne Mail; danach Mail mit neuem Link und Hinweis, dass der frühere ungültig ist; alter Link ungültig; Protokoll `live_link_reissued`. |
| P-88 | Besitzer mit Teilnehmer-Limit 2, Turnier mit Warteliste | Zwei Meldungen (eine bestätigt, eine auf der Warteliste); dritte Anmeldung öffentlich, durch die Turnierleitung und als Nachmeldung aus PTM; abgesagte Meldung wieder aufnehmen; „Max. Meldungen“ auf 3 setzen; Besitzer zum Admin machen | Alle drei Anmeldewege und das Wiederaufnehmen werden mit `participant_limit_reached` abgelehnt, eine Absage gibt einen Platz frei. „Max. Meldungen“ 3 wird abgelehnt, 2 und 0 nicht. Als Admin-Turnier gibt es keine Grenze. |
| P-89 | Beendetes Turnier mit freigeschalteter Live-Ansicht, zwei Teilnehmer (einer mit verknüpftem Konto, einer nur mit persönlichem Link) (E-37) | a) Beide archivieren aus der Live-Ansicht (der zweite meldet sich dafür an); b) Ergebnis ändern, im Archiv „Aktualisieren“; c) Turnier löschen; d) einen Eintrag löschen, dann den zweiten; e) Archivieren am 5. Tag nach dem Turnierdatum | a) Beide Einträge im Menüpunkt „Archiv“ mit eigenem Platz, nur **eine** Turnierkopie gespeichert. b) Beide sehen das neue Ergebnis. c) Einträge bleiben mit Partien und Rangliste, ohne „Aktualisieren“ und „Zur Live-Ansicht“; der Löschhinweis verweist aufs Archiv. d) Die Kopie verschwindet mit dem letzten Eintrag. e) Turnier steht nicht mehr unter „Meine Turniere“, Archivieren wird abgelehnt (409). |
| P-90 | Verbundenes Turnier, voll, Meldefrist abgelaufen (E-38) | a) Online „Anmeldung bearbeiten“, Meldefrist verlängern; b) öffentliche Anmeldung; c) „Max. Meldungen“ erhöhen; d) Eckdaten-Übertragung aus PTM mit anderer Meldefrist/Kapazität; e) nach dem Turnierstart erneut „Anmeldung bearbeiten“ | a) Gespeichert, Name/Datum/Ort unverändert, Bindung bleibt. b) Anmeldung landet auf der Warteliste. c) Erster der Warteliste rückt nach. d) Meldefrist und Kapazität bleiben wie online gesetzt. e) Nur noch Status und Sichtbarkeit änderbar, der Endpunkt antwortet mit 409. |
| P-91 | Laufendes und beendetes Turnier, Teilnehmer mit persönlichem Link ohne Konto; Archiveintrag eines gelöschten Turniers (E-39) | a) Live-Ansicht während des Turniers „Als PDF teilen“; b) nach Turnierende; c) am Desktop; d) Archiveintrag des gelöschten Turniers | a) PDF „Zwischenstand nach Runde X“ mit Ergebnis, Partien und Rangliste (eigenes Team hervorgehoben), am Handy System-Teilen mit Datei, Text ohne persönlichen Link. b) Titel „Endstand“. c) Download. d) PDF aus der Kopie, ohne Turnierlink. |
| P-92 | Laufendes Online-Turnier, offene Partie; Live-Ansicht an (E-42) | a) Ergebnismeldung aus; b) Turniersystem Trip-Tête; c) Live-Ansicht aus | a) Box „Ergebnismeldung von der Turnierleitung nicht freigeschaltet“, kein Meldeformular. b) Hinweis zu Trip-Tête, keine Nennung einer Abschaltung. c) Box „Live-Ansicht von der Turnierleitung nicht freigeschaltet“, keine Paarungen. |
| P-93 | Turnier in `registration` mit Startzeit, Teilnehmer mit Konto und persönlichem Link, kein Dokument (E-43) | a) Vor dem Beginn öffnen; b) nach dem Beginn; c) im Formular „offline durchgeführt“ setzen, Live-Ansicht und „Meine Live-Turniere“ öffnen; d) Turnier danach online starten; e) ohne Option 48 Stunden später (automatisch beendet) | a) Normale Ansicht „Noch nicht begonnen“. b) „Turnier nicht online gestartet“. c) „Turnier ohne Live-Daten“ ohne Status-Badge; Turnier fehlt in „Meine Live-Turniere“ und unter „Auf diesem Gerät gemerkt“, der Link öffnet weiter. d) Option ist zurückgenommen, normale Live-Ansicht, Turnier wieder in der Liste. e) „Beendet“ mit „Keine Live-Daten“. |


## Abnahmeszenario

**Ausgangslage:** Für das „Herbstpokal Doublette“ sind in PTM Online drei Teams bestätigt. Am Turniertag meldet sich Team Berger/Nguyen zusätzlich am Platz.

1. Die Turnierleitung legt in PTM eine Schweizer-System-Doublette an und verbindet sie mit dem Online-Turnier.

2. Sie wählt **Meldungen abgleichen**. Die drei bestätigten Teams erscheinen in der Meldeliste, jeweils noch ohne Check-in.

3. Sie trägt Team Berger/Nguyen in PTM ein und führt den Abgleich erneut aus. PTM meldet: „0 Meldungen lokal übernommen, 1 online angelegt.“

4. Beim Eintreffen checkt die Turnierleitung die vier anwesenden Teams in PTM ein. Ein bestätigtes, aber nicht erschienenes Team bleibt inaktiv.

5. Vor der ersten Runde meldet PTM keine fehlenden Online-Anmeldungen. Die Auslosung enthält genau die vier eingecheckten Teams.

Damit bleiben öffentliche Anmeldung, lokale Anwesenheit und Turnierauslosung nachvollziehbar getrennt, aber konsistent verbunden.

## Betriebshinweise

- Vor jeder Auslosung Meldeliste und Check-in prüfen; nach eingetragenen Ergebnissen keine Anmeldung oder Teambildung unkontrolliert umsortieren.

- Bei längerer Offline-Phase den Sync pausieren. Nach Wiederherstellung der Verbindung Sync fortsetzen und einen manuellen Abgleich ausführen.

- Eine lokale Trennung bei nicht erreichbarem PTM Online löst die Online-Sperre nicht. Das Online-Turnier bleibt dort gebunden, bis es mit einem PTM-Dokument erneut verbunden und korrekt getrennt wird oder der Veranstalter die Bindung in PTM Online ausdrücklich löst (E-17).

- Wird das Online-Turnier gelöscht, läuft das lokale PTM-Turnier weiter. Das Sync-Blatt bleibt als Archiv; bei Bedarf wird ein anderes Online-Turnier neu verbunden.

## Datenschutz

| ID | Anforderung |
| - | - |
| DS-01 | Wer eine Anmeldung abschickt, bestätigt im Formular mit **einer** Pflicht-Checkbox (seit 2026-10-02 zusammengefasst mit dem Veröffentlichungshinweis), dass alle eingetragenen Personen einverstanden sind, dass ihre Anmeldedaten (Name, E-Mail-Adresse) an den Veranstalter gehen und Name, Verein, Teamname und Partnernamen bei öffentlicher Teilnehmerliste auf der Turnierseite erscheinen können. |
| DS-02 | Alle Personen mit Slot-E-Mail erhalten die Anmeldebestätigung (E-11); eine Postbox-Nachricht bei automatischer Kontoverknüpfung gibt es seit 2026-10-02 nicht mehr (E-22). Personen ohne E-Mail informiert das absendende Konto (DS-01). |
| DS-03 | Namen erscheinen in öffentlichen Teilnehmerlisten, Paarungen und Ranglisten nur, wenn das Turnier seine Teilnehmer öffentlich zeigt; das gilt auch für lokal nachgemeldete Personen. E-Mails, Kontodaten und Tarife sind nie öffentlich (KP-12). |
| DS-04 | Kontakt- und Slot-E-Mails, Antworten auf Online-Fragen und Tarife werden nach Abschluss des Turniers nach einer festen Frist von 12 Monaten ab Turnierdatum gelöscht. Die Frist gilt für alle Turniere und ist nicht einstellbar; Namen, Ergebnisse und Ranglisten bleiben erhalten. |
| DS-05 | Das Protokoll nach T-14 bleibt revisionssicher, wird aber nach derselben Frist pseudonymisiert: E-Mail-Adressen und Kontozuordnungen werden durch nicht rückführbare Kennungen ersetzt. |
| DS-06 | Beim Löschen eines Kontos entfällt die Verknüpfung sofort (KP-10). Die vom absendenden Konto eingetragene Slot-E-Mail bleibt bis zur Frist nach DS-04 als Kontaktdatum des Veranstalters erhalten. |

## Umsetzungsstufen

Die Anforderung wird in dieser Reihenfolge umgesetzt; jede Stufe ist für sich abnahmefähig.

| Stufe | Inhalt | Wichtigste Prüffälle |
| - | - | - |
| 1 | Verbinden mit Lease und Schreibzähler, Import bestätigter Anmeldungen, Online-Anlage lokaler Meldungen mit Idempotenz, Check-in-Übertragung, Puffer, Übergang zu `running` inklusive automatischem Anmeldeschluss und Zurücksetzen, Datenbankmigration nach T-20, Wiederherstellung der Zuordnung, Auftrags-Idempotenz (T-23), PTM-Zugangsweg mit `over_capacity` (T-24) | P-01 bis P-15, P-22 bis P-27, P-55, P-57, P-58, P-63 bis P-66, P-69, P-70 |
| 2 | Konfliktliste, Dubletten, Namens- und Besetzungskonflikte, Storno- und Löschpfade, Mêlée-Teamzuordnung | P-28 bis P-30, P-37 bis P-39, P-41, P-42, P-49 bis P-54 |
| 3 | Personen-Slots mit Slot-E-Mail, Kontoverknüpfung, Live-Ansicht der Anmeldung, Check-in-Nachricht, Rollen und Benachrichtigungen, Datenschutz | P-16 bis P-21, P-31 bis P-36, P-44 bis P-47, P-56, P-59 bis P-62, P-67, P-68 |
| Später | EW-01 (Anmelde- und Spieler-Code) mit Vorrang vor EW-02, weil EW-01 den Namensabgleich am Turniertag entlastet | P-43, P-48 |

### Umsetzungsstand (Stand 2026-10-01)

Stufe 1 bis 3 sind umgesetzt, PTM Online und PTM jeweils auf dem Branch `ptm-online-2` (nicht live geschaltet). Bewusste Abweichungen und offene Punkte:

| Punkt | Stand |
| - | - |
| Konfliktliste und Entscheidungen (A-29) | Blatt „PTMOnline Konflikte“ mit Entscheidungsspalte; Entscheidungen wirken beim nächsten Abgleich und werden online protokolliert. |
| Gelöschtes Online-Turnier (KP-07) | Nur 410 bzw. `tournament_deleted` beendet die Verbindung; 404 nie. Auch Turniere, die mit einem Konto gelöscht werden (Admin-Löschung mit „Turniere mitlöschen“, Selbstlöschung), hinterlassen den Löschnachweis und einen Protokolleintrag; die Admin-Löschung läuft atomar. |
| Supermêlée mehrere Spieltage | Nach E-25 umgesetzt. |
| Auslosung schließt Konfliktmeldungen aus (P-30, P-42) | Umgesetzt: Meldungen mit Konto-Doppelbelegung (gleiche Benutzer-ID und gleicher Name; verschiedene Personen mit gemeinsamer Adresse zählen nicht, P-75; bis online aufgelöst oder in der Konfliktliste als „Verschiedene Personen“ freigegeben, KP-06 c) und unvollständige Teams bleiben eingecheckt, werden aber nicht ausgelost; die Turnierleitung sieht, welche Meldungen warum fehlen. Gilt bei verbundenem Dokument für Schweizer, Formule X, Supermêlée, JGJ, Poule und KO; bei Kaskade nur für die Eröffnungsrunde (danach ist die Gruppenstruktur fixiert). Nicht bei Trip-Tête (spielt immer mit allen Meldungen) und bei Mêlée-Anmeldung (Teams entstehen lokal). Die Doppelbelegung kennt PTM aus dem letzten Abgleich bzw. dem Vorabcheck. |
| Nach Turnierstart eingegangene Anmeldung stornieren | Aus PTM nur „Übernehmen“; Stornieren erfolgt in PTM Online. |
| Lokale UUID einer Online-Anmeldung | Das gebundene Dokument darf sie weiter überschreiben (bestehendes PTM-Verhalten). |
| Automatische Löschung personenbezogener Daten (DS-04) | Läuft nur, wenn ein Admin sie im Admin-Dashboard („Datenschutz“) eingeschaltet hat; Standard ist aus. Das Dashboard zeigt vorher, wie viele beendete Turniere ein Löschlauf bereinigen würde. Jede Umschaltung wird protokolliert. Die frühere Einstellmöglichkeit pro Turnier (1–60 Monate) ist entfallen: Die DSGVO schreibt keine Zahl vor, eine einheitliche Frist ist für Veranstalter einfacher und in der Datenschutzerklärung eindeutig beschreibbar; die Spalte `data_retention_months` bleibt ungenutzt stehen. So pseudonymisiert ein Deploy keine historischen Daten, bevor Frist und Einwilligungstext rechtlich geprüft sind (R-04). |
| Vorbeugung „Anmeldung schließen“ | Bei Team-Meldelisten zählt jede belegte Aktiv-Spalte als begonnener Check-in; die Rückfrage kann daher etwas früher kommen. |
| Live-Ansicht und Ergebnismeldung (E-21, E-27, E-09, P-76 bis P-82) | Live-Ansicht: pro Turnier freizuschalten, Standard für neue Turniere an (seit 2026-11-21, vorher aus seit 2026-10-18, P-82; gilt auch für den Schnellstart); Bestandsturniere bleiben freigeschaltet (Migration 0107 hatte Altdaten auf `live_view_enabled = 1` gesetzt); ohne Freischaltung deutlicher Status statt Runden, kein Push, keine Ergebnismeldung; Link `/live/t/<token>` in der Anmeldebestätigung an die Slot-E-Mails, Ansicht und Push ohne Login, gemerkte Links auf dem Gerät. Formular ohne Kontakt-E-Mail, E-Mail von Spieler 1 Pflicht (außer „Keine E-Mail-Adresse vorhanden“ durch die Turnierleitung). Entfallen: Check-in-Nachricht samt Option, Verknüpfungsnachricht und „Das bin ich nicht“. Link als Hash und (mit `LIVE_LINK_KEY`) verschlüsselt gespeichert; „Live-Link erneut senden“ schickt den bestehenden Link, nur ein alter, nicht wiederherstellbarer Link wird nach Hinweis ersetzt (EW-02, E-32, Migration 0091, 2026-10-29). Ergebnismeldung: pro Turnier schaltbar (Migration 0106), Standard für neue Turniere an (2026-11-21, nicht bei Trip-Tête), Bestätigungspflicht vor Veröffentlichung als Unteroption, Standard aus (2026-11-19, Migration 0164); seit 2026-11-19 alle drei Schalter in der Online-Spielverwaltung (`PUT /api/tournaments/:id/options`), nicht mehr im Turnierformular; bei verbundenem Dokument kommen Live-Ansicht und Ergebnismeldung aus dem Dokument (`PUT /api/sync/tournaments/:id/settings`, online 409 bei Änderungsversuch). PTM (2026-11-19, seit 2026-11-21 Ja/Nein): Turnier-Konfiguration „PTM-Online Live-Ansicht“, „PTM-Online Ergebnismeldung durch Spieler“ (`BasePropertiesSpalte.addPtmOnlineLiveProps`, alle Systeme mit Live-Übertragung, Ergebnismeldung nicht bei Trip-Tête) und „PTM-Online Ergebnismeldungen durch Turnierleitung prüfen“ (Anzeige „Ergebnisse müssen von der Turnierleitung geprüft werden“, seit 2026-11-23, vorher umgekehrt als „Ergebnismeldungen direkt eintragen“, Issue #43) als Ja/Nein-Schalter, Standard: Live-Ansicht und Ergebnismeldung an, Prüfung aus. Ein Turnier wird entweder online oder im Dokument geführt; das verbundene Dokument ist Master und überträgt beide Live-Schalter immer mit dem Auftrag „Spieleinstellungen“ (`SpieleinstellungenDto.liveViewEnabled`/`playerResultReportingEnabled`). Beim ersten Verbinden eines Dokuments fragt PTM die drei Schalter einmal ab (`PtmOnlineErsteinstellungenDialog`, vorbelegt mit dem Stand des Dokuments; Merker „PTM-Online Ersteinstellungen abgefragt“, gilt dokumentweit). Tests: `PtmOnlineSpieleinstellungenTest`, `PtmOnlineErsteinstellungenTest`, `TournamentSyncClientTest`. eingeloggte aktive Spieler melden ausschließlich ihre eigene offene Partie, serverseitig Team A/B-sicher und atomar. |
| Ablehnung durch die Turnierleitung (E-26, P-79, P-80) | Umgesetzt 2026-10-10: PTM Online auf `master` und live (Migration 0102, Aktion „Ablehnen“ mit Grund, Freigabe-Ansicht aus der Postbox; öffentliche Meldeliste zeigt nur noch bestätigte Anmeldungen, eigene unbestätigte nur für das eigene Konto). PTM-Client auf `ptm-online-2`: Status „Abgelehnt“ wird angezeigt und wie „Storniert“ behandelt. P-79 und P-80 sind in `ptmOnlineTests` abgedeckt (`PtmOnlineAblehnungZusammenspielTest`, 2026-10-16), ausgenommen E-Mail an das Team und Live-Link mit Token: Der Test-Worker versendet keine Mails, beides prüfen die Unit-Tests im Online-Projekt (`worker.registration-rejection.test.js`, `worker.live-link.test.js`). |
| Ergebnismeldung bei verbundenem Dokument (E-27, E-28) | Umgesetzt 2026-10-16. Online: Tabelle `document_result_reports` (Migration 0112), je Partie höchstens eine offene Meldung; Sync-API `GET …/result-reports` und `POST …/result-reports/decisions`; ein Runden-PUT mit Ergebnis bzw. das Löschen der Runde erledigt offene Meldungen. Jede Sync-Antwort trägt im Huckepack `X-PTM-Result-Reporting` und `X-PTM-Open-Result-Reports`. PTM: Abruf im Thread „PTM-Online-Live“ nur bei eingeschalteter Meldung und laufendem Turnier; bei abweichender Zahl im Huckepack sofort. Sofort-Signal (2026-11-12, seit 2026-11-17 unabhängig von der Ergebnismeldung): Solange das Dokument verbunden und der Versand nicht angehalten ist, hält PTM einen WebSocket zu `GET /api/sync/tournaments/:id/socket` (API-Schlüssel + Dokument-Lease, TournamentLiveHub); jede Änderung aus PTM Online (`source: online`) stößt den Abruf nach 1&nbsp;s an, das Echo eigener Schreibaufträge (`source: document`) nicht. Mit verbundenem Signal wird nur noch alle 5&nbsp;min als Sicherheitsnetz abgerufen, ohne (alter Server, Proxy ohne WebSocket, Abbruch) wie bisher alle 60&nbsp;s. Der Abruf liefert auch den Turnierstatus; weicht er vom bekannten ab (z.&nbsp;B. online Entwurf → Anmeldung), ruft der nächste Durchlauf den Online-Zustand neu ab und führt Sync-Blatt und Sidebar nach. Klasse `PtmOnlineAenderungsKanal`. Fälle stehen als Block „Ergebnis gemeldet“ am Ende der Konfliktliste; eine gewählte Entscheidung wirkt beim nächsten Live-Durchlauf (wenige Sekunden) oder beim Abgleich. Eintragen in zeilenbasierte Spielrunden (Schweizer, Formule X, Maastrichter-Vorrunden, Kaskaden-Runden (seit 2026-11-18), Supermêlée, JGJ) und seit 2026-11-17 auch in die Poule-Vorrunde und in Turnierbäume (KO, Maastrichter-Finalrunden, Poule-KO, Kaskaden-Felder) über die beim Erzeugen gespeicherten Ergebnis-Zellen; der Sieger rückt über die Formeln vor. **Direkt-Eintrag** (2026-11-19, gilt, solange die Turnier-Konfiguration „PTM-Online Ergebnismeldungen durch Turnierleitung prüfen“ ausgeschaltet ist (Standard; bis 2026-11-23 als „Ergebnismeldungen direkt eintragen“); alle Systeme mit eintragbaren Meldungen, nicht Liga/Trip-Tête): Eine Meldung ohne Entscheidung in der Konfliktliste trägt PTM direkt in die Spielrunde ein, wenn beide Ergebniszellen der Partie leer sind (unmittelbar vor dem Schreiben neu gelesen, weil die Turnierleitung parallel eintippt); steht dort bereits genau das gemeldete Ergebnis, gilt die Meldung ebenfalls als übernommen. Steht ein anderes oder nur halb eingetragenes Ergebnis dort, bleibt es unangetastet und die Meldung kommt wie bei eingeschalteter Prüfung in die Konfliktliste; eine dort schon gewählte Entscheidung hat Vorrang. Online gilt die Meldung als „übernommen“ (dieselbe Entscheidung wie per Konfliktliste). Tests: `ErgebnisSchreiberTest`, `PtmOnlineErgebnismeldungZusammenspielTest.mitDirektEintragStehtDieMeldungOhneEntscheidungInDerSpielrunde`. Trip-Tête: Online meldet ein Team nur ein Ergebnis je Begegnung, das Dokument braucht die drei Einzelpartien. Deshalb schaltet PTM-Online die Spielermeldung bei Trip-Tête vorerst ab (`src/lib/result-reporting.js`, Checkbox in der Turnierverwaltung ausgegraut). **TODO:** Trip-Tête-Meldung mit drei Einzelergebnissen – eigene Maske in der Live-Ansicht, Meldungs-API und `document_result_reports` um die Einzelpartien erweitern, `TripTeteLiveQuelle` liefert einen Ergebnis-Ort für die sechs Zellen der Begegnung. Kein Handy-Push an die Turnierleitung bei verbundenem Dokument. Tests: `worker.document-result-reports.test.js`, `worker.live-socket.test.js`, `PtmOnlineErgebnismeldungenTest`, `PtmOnlineAenderungsKanalTest`, `PtmOnlineErgebnismeldungZusammenspielTest`. |
| Nachmelden und Turniersysteme (E-30, E-31, P-83 bis P-85) | Umgesetzt 2026-10-24, PTM Online auf `master` und live: Nachmelden ganzer Teams unter „Turnier starten“ (nach `registrationUnit`), Server-Regel `assertTournamentSystemAllowed` beim Anlegen und Ändern, rote Kennzeichnung nicht online durchführbarer Turniere nur für die Turnierleitung. Abweichung: Ein Bestandsturnier mit Rangliste ohne Supermêlée bleibt bis zu einer Änderung dieser Werte bestehen. |
| Doppelte Selbstanmeldung (KP-06 b', P-86) | Umgesetzt 2026-10-25, PTM Online auf `master` und live: Server-Prüfung `assertNotAlreadyRegistered` in `createRegistration`; Etikett „mögliche Dublette“ in der Verwaltung heißt jetzt „möglicherweise doppelt angemeldet“ (Verwechslung mit der Formation Doublette, Issue #31). |
| Protokoll der Meldeliste (T-14) | Umgesetzt 2026-11-15, PTM Online auf `master`, live seit 2026-11-15: Zusätzlich zu den bisherigen Einträgen werden jetzt protokolliert: Anlegen einer Meldung (Formular, Turnierleitung, Turnierdokument), Absage durch Spieler (Konto oder Abmelde-Link), „Alle bestätigen“, Löschen (mit Teamname und letztem Status, überlebt die Löschung), VIP-Verdrängung, Teamname und VIP-Stufe sowie Status-, Besetzungs- und Teamnamen-Änderungen aus dem Dokument (nur wenn das UPDATE greift). Anzeige nur für die Turnierleitung: Button „Protokoll“ in „Anmeldungen“ öffnet die durchsuchbare Liste (neueste zuerst, höchstens 500 Einträge; `GET /api/tournaments/:id/registration-log`). Konto-IDs werden nie ausgeliefert, nur Name bzw. Rolle der handelnden Person. Einträge ohne Meldungsbezug (Bindung, Zurücksetzen, Einstellungen) erscheinen dort nicht. Ergänzt 2026-11-15: Verein und Lizenznummer je Spieler, Telefon, Setzposition, Ablehnungsgrund (ohne Statuswechsel), Gebührenauswahl und Antworten auf Zusatzfragen (nur „geändert“, ohne Inhalte), Teilnahme aktiv/inaktiv/ausgesetzt (einzeln, „Alle aktivieren/deaktivieren“ und automatischer Check-in beim Turnierstart, jeweils mit handelnder Person); die VIP-Verdrängung nennt die auslösende Person statt „Automatisch“. Die Antwort des Protokoll-Endpunkts liegt im Edge-Cache; der Schlüssel enthält den Zeitpunkt des jüngsten Eintrags (neuer Eintrag = neuer Schlüssel), höchstens 1 Stunde alt. Beim Löschen eines Turniers (auch über Kontolöschung) werden alle Protokolleinträge des Turniers mitgelöscht; übrig bleibt nur der Löschnachweis `tournament_deleted` (Entscheidung 2026-11-15). Auch die stündliche Bereinigung abgelaufener „Turnier melden“-Einträge löscht deren Protokolleinträge mit (ohne Löschnachweis, die Einträge laufen nur ab). Tests: `worker.registration-log.test.js`, `RegistrationLogDialog.test.jsx`, `worker.registration-stages.test.js`. |
| Turnierarchiv (E-37, P-89) | Umgesetzt 2026-12-01, PTM Online auf `master` (nicht deployt): Migration 0169 (`tournament_archives` je Turnier, `tournament_archive_entries` je Konto), Endpunkte `POST /api/live/registrations/:id/archive`, `POST /api/live/token/:token/archive` (mit Login), `GET /api/archive`, `GET /api/archive/registrations/:id`, `GET`/`DELETE /api/archive/:id`, `POST /api/archive/:id/refresh`; Cron-Job `archiveCleanup`; Datenschutzerklärung Abschnitt 5 ergänzt. Kein Anteil in PTM. |
| Online-Pflege bis zum Start (E-40) | PTM Online umgesetzt 2026-12-02 auf Branch `online-pflege-bis-start` (nicht gemergt, nicht deployt): `assertCompositionEditable` sperrt nur noch ab `running`/`finished`, „Anmeldungen“ deaktiviert nach dem Start Bearbeiten, Löschen, Bestätigen, Ablehnen und Neue Anmeldung mit Hinweis. Tests: `worker.document-master.test.js`, `RegistrationsManagement.test.jsx`. PTM umgesetzt 2026-12-02 auf demselben Branch: `PtmOnlineAnmeldungsUebernahme` (stiller Lauf des Live-Beobachters bei Sofort-Signal und nach dem Laden, nur vor dem Start, mit `PtmOnlineAbgleichSheetRunner.automatisch`) und Pflichtabruf in `PtmOnlineSpielrundeSync.uebernimmOnlineAenderungen` (kurzer Erreichbarkeitstest vorab; ohne Netz entscheidet die Rückfrage des Vorabchecks). Abweichung von der ursprünglichen Abstimmung: Die erste Runde hält auch an, wenn der Pflichtabruf neue, entfernte oder wieder bestätigte Meldungen übernommen hat – neue Meldungen sind noch nicht eingecheckt, und die Turnierleitung soll die geänderte Meldeliste vor der Auslosung sehen; reine Namenskorrekturen halten nicht an. Als „nicht übernommen“ zählen nur nicht übernehmbare Online-Änderungen (Namenskonflikt, nicht zuordenbare oder möglicherweise identische Anmeldungen), nicht die übrigen Fälle der Konfliktliste (z.&nbsp;B. Konto doppelt, unvollständige Teams – diese bleiben wie bisher beim Vorabcheck). Tests: `OnlineAenderungenVorDemStartTest`, `PtmOnlineAenderungenVorDemStartZusammenspielTest`. |
| Schnellstart mit Anmeldeschritt (E-41) | PTM Online umgesetzt 2026-12-02 auf Branch `schnellstart-mit-anmeldung` (nicht gemergt, nicht deployt): `createTournament` legt bei `quickStart` den Freigabelink an, `quickStartPayload` sendet `status: 'registration'`, der Schnellstart ruft kein `/start` mehr auf; Bereich „Selbstanmeldung“ (`TournamentQrPanel` mit eigener Überschrift) und Meldungszähler in `TournamentPlayManagement`, Live-Socket auch bei offener Anmeldung. |
| Hinweise ohne Freischaltung (E-42, P-92) | Umgesetzt 2026-12-03, PTM Online auf `master` und live (344f931): `ReportingOffNotice` in `PlayerLivePage.jsx` unterscheidet Turnierleitung (`organizer`), Trip-Tête (`type`) und Dokument ohne Verbindung (`document`). Kein Anteil in PTM. |
| Offline durchgeführte Turniere (E-43, P-93) | Umgesetzt 2026-12-03, PTM Online auf `master` und live (8f823dd, d1931a9, a7318ad, 145cb7c): Migration 0172 (`tournament_options.offline_execution`), Option im Turnierformular (`tournamentOptionsStatement`, Laden über `GET …/settings`), Live-Daten mit `offlineExecution` und `scheduledStartAt` (Optionen nur einmal je Änderungs-Revision gelesen), `offlineNoticeKind` in `PlayerLivePage.jsx` mit Serverzeit, Rücknahme bei Online-Start, Sync-Start und Dokumentverbindung, Ausschluss in `listMyLiveRegistrations`. Kein Anteil in PTM. |
| Freigabe-Link privater Turniere sofort aktiv (E-44) | Umgesetzt 2026-12-03, PTM Online auf `master` und live (ac2a994): `activateShareLink` beim Anlegen (`createTournament`) und Duplizieren, `activateShareLinkWhenMadePrivate` in `finishTournamentUpdate` und `updateTournamentPublication`. Dazu Kennzeichen „🔒 Privat“ in der Turnierverwaltung. Kein Anteil in PTM. |
| **TODO (Ticket 2026-12-02):** Spieltagwechsel beendet das alte Online-Turnier nicht | `PtmOnlineSpieltagWechsel` trennt das Online-Turnier des vorigen Spieltags, ruft aber nicht `/finish` auf. Es bleibt online `running` mit `desktop_execution = 0` und ist damit wieder online bearbeitbar, obwohl der Spieltag gespielt ist; Änderungen erreichen kein Dokument mehr, verfälschen aber die Online-Daten (seit E-40 auch Namen und Besetzung). Vorschlag: vor dem Auftrag `TRENNEN` das Turnier über `/finish` abschließen. Nicht Teil von E-40. |
| Zusammenspieltests PTM ↔ PTM Online | Eigene Suite `./gradlew ptmOnlineTests` im Hauptprojekt gegen einen lokal gestarteten PTM-Online-Worker mit eigener D1: Import, Online-Anlage (T-24), Verknüpfen nach Entscheidung (KP-06 a2), Konto-Doppelbelegung bis „Verschiedene Personen“ (KP-06 b/c), Auslosungsausschluss unvollständiger Teams mit Turnierstart online (P-42), Online-Storno nach Import (E-14), Schließen der Anmeldung am Turniertag bzw. ab Check-in (KP-05); Supermêlée mit einem Spieltag bis zum Start und Spieltagwechsel mit Stammspielern aus dem Pool, Online-Anlage nur der am Spieltag gemeldeten Spieler (E-25); Mêlée-Anmeldung mit in PTM gebildeten Teams bis zur ersten Runde online; Ausschluss unvollständiger Teams bei Formule X, KO, JGJ, Poule und Kaskade, geprüft an den online übertragenen Paarungen; Live-Übertragung von Paarungen und Ergebnissen. Dabei gefunden und behoben: Rundenstart nach einem am Turniertag gemeldeten Check-in brach ab. |

## Restrisiken und Maßnahmen

| Nr. | Risiko | Maßnahme im Dokument | Restrisiko |
| - | - | - | - |
| R-01 | Kopie der verbundenen Datei schreibt mit | Schreibzähler (E-24, T-19) | Eine Kopie wird erst beim nächsten Schreibversuch erkannt. |
| R-02 | Testlauf sperrt die Anmeldung | Warnung und Zurücksetzen von `running` (E-23) | Nach dem ersten Rundenergebnis nicht mehr umkehrbar. |
| R-03 | Aussperren oder Ausspähen über Slot-E-Mails | Kein Statushinweis, Postbox-Nachricht, Konflikt statt Ablehnung (E-22) | Die Turnierleitung muss Konflikte auflösen. |
| R-04 | Datenschutz bei Daten Dritter | Abschnitt „Datenschutz“ (DS-01 bis DS-06) | Rechtliche Prüfung der Frist und des Einwilligungstexts steht aus. |
| R-05 | Datenverlust durch Migration | T-20 | Keins bei Einhaltung. |
| R-06 | Anmeldung bleibt ohne Netz offen | Automatischer Anmeldeschluss zum Turnierbeginn (E-02) | Anmeldungen zwischen tatsächlichem Start und angesetztem Beginn bleiben möglich und werden nach KP-05 markiert. |
| R-07 | Namensabgleich unter Zeitdruck | Ähnlichkeitshinweis (KP-06 a2), EW-01 priorisiert | Schreibvarianten bleiben bis EW-01 manuell zu prüfen. |
| R-08 | Dialogflut am Turniertag | Gesammelte Konfliktliste (A-29) | – |
| R-09 | Beschädigtes Sync-Blatt | Wiederherstellung vom Server (T-21) | Nie abgeglichene lokale Meldungen sind nicht wiederherstellbar. |
| R-10 | Atomarität in D1 | Bedingte Befehle und Batch, Nebenläufigkeitstests (T-12) | – |
| R-11 | Weitreichende Rechte von Mitverwaltern | Benachrichtigung des Turniererstellers (T-22), Protokoll (T-14) | Die Aktion selbst wird nicht verhindert. |
| R-12 | Bindung ohne Ablauf | Lösen durch Turnierersteller, Mitverwalter oder Admin (KP-17) | – |
| R-13 | Nachmeldungen über Kapazität | Kennzeichnung in der öffentlichen Liste (KP-04) | – |
| R-14 | Umfang und Reihenfolge | Umsetzungsstufen | – |

## Erweiterungen für einen späteren Ausbau

Die folgenden Punkte sind ausdrücklich **nicht Teil dieser Anforderung**. Sie sind vermerkt, damit die jetzige Umsetzung sie nicht verbaut.

### EW-01 Anmelde-Code und Spieler-Code (Kurzcode/QR-Code)

**Ziel:** Die Turnierleitung soll eine Anmeldung oder eine registrierte Person in PTM eindeutig und auch offline erfassen oder einchecken können, ohne Namen abzutippen.

| Element | Beschreibung |
| - | - |
| Anmelde-Code | Jede Online-Anmeldung, ob Einzelperson oder Team, erhält einen eigenen Code, abgeleitet von der Anmelde-ID, als Kurzcode mit Prüfziffer und als QR-Code. Er wird den verknüpften Teammitgliedern und der Turnierleitung angezeigt und ist in der Anmeldebestätigung enthalten. Beim Check-in scannt oder tippt die Turnierleitung ihn und findet so die Meldung mit allen Personen und Benutzer-IDs. |
| Spieler-Code | Jeder registrierte Benutzer hat im Profil einen persönlichen Code, abgeleitet von der Benutzer-ID. Damit kann die Turnierleitung eine registrierte Person bei einer lokalen Nachmeldung oder Besetzungsänderung, auch offline, mit ihrer Benutzer-ID erfassen. |
| Gemeinsame Regeln | Beide Codes enthalten eine Prüfziffer gegen Tippfehler und geben keine weiteren Konto- oder Kontaktdaten preis. Der Anmelde-Code wird mit dem Storno der Anmeldung ungültig. Eine freie Namenssuche über alle Konten ist nicht vorgesehen (Datenschutz). Offline erfasste Codes werden beim nächsten Abgleich serverseitig geprüft; ungültige Codes lassen die Meldung bestehen, aber ohne Kontoverknüpfung und mit Hinweis. |
| Folgewirkungen | Erst mit EW-01 greifen die automatische Verknüpfung über Benutzer-IDs (KP-06 a1/a1'), die sofortige Warnung bei doppelter Benutzer-ID in PTM, und Kontokonflikte durch lokal erfasste Benutzer-IDs. Lokale Nachmeldungen nach `running` erhalten auch mit EW-01 keine Live-Ansicht (KP-13). Die Prüffälle P-43 und P-48 gehören zu EW-01. |
| Vorbereitung jetzt | Die Speicherung der Benutzer-ID pro Person (T-17) und die serverseitige Prüfung empfangener Benutzer-IDs werden schon jetzt so umgesetzt, dass EW-01 ohne Datenmodelländerung ergänzt werden kann. |

### EW-02 Live-Link pro Anmeldung

**Stand 2026-10-02: vorgezogen und umgesetzt** (siehe E-21). Abweichend von dieser Skizze wird der Link mit der Anmeldebestätigung automatisch an die Spieler versandt. Gespeichert werden sein Hash (Migration 0091) und, mit `LIVE_LINK_KEY`, der verschlüsselte Link (QR-Code für die Turnierleitung). **Seit 2026-10-29 (E-32)** bleibt der Link bestehen: Weitere Mails und „Live-Link erneut senden“ im Bearbeiten-Dialog verwenden ihn wieder (protokolliert als `live_link_resent`); nur ein alter, nicht wiederherstellbarer Link wird nach Hinweis durch „Neuen Live-Link senden“ ersetzt (`live_link_reissued`). Vorher erzeugte jede Mail einen neuen Link und machte den vorherigen ungültig. Push-Nachrichten verweisen auf `/live/<Anmeldungs-ID>`; die App öffnet darüber den auf dem Gerät gemerkten Link.

**Ziel:** Teammitglieder ohne Benutzerkonto sollen dieselbe Live-Ansicht ihrer Anmeldung sehen können wie die Konten des Teams (E-21).

| Element | Beschreibung |
| - | - |
| Live-Link | Jede Online-Anmeldung erhält einen geheimen, nicht erratbaren Link auf ihre Live-Ansicht. Er zeigt denselben Inhalt wie die kontobasierte Ansicht und nur diese eine Anmeldung. |
| Weitergabe | Die verknüpften Teammitglieder und die Turnierleitung sehen den Link und geben ihn an das Team weiter. PTM Online versendet ihn nicht automatisch. |
| Sicherheit | Gespeichert wird nur ein kryptografischer Hash (wie beim Freigabelink, T-11). Verknüpfte Teammitglieder oder die Turnierleitung können den Link widerrufen und neu erzeugen, z. B. nach einem Besetzungswechsel. Der Link gewährt nur Lesezugriff und keine Änderungen an der Anmeldung. Bei Storno der Anmeldung oder Löschung des Turniers wird er ungültig. |
| Datenschutz | Wie bei der kontobasierten Ansicht werden keine Kontaktdaten, Kontodaten oder Tarife angezeigt (KP-12). |
| Vorbereitung jetzt | Da die Live-Ansicht schon jetzt an der Online-Anmeldungs-ID hängt (T-13), kann der Link später ohne Änderung des Inhaltsmodells ergänzt werden. |
