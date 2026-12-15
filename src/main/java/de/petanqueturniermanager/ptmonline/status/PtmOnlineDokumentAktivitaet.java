/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Aktivitätsstand von PTM-Online für ein Turnierdokument, nur im Speicher. Wird aus mehreren Threads fortgeschrieben
 * (Hintergrundversand, SheetRunner) und von der Sidebar als unveränderliche {@link Ansicht} gelesen.
 * <p>
 * Zeitschwellen:
 * <ul>
 * <li>Ein laufender Vorgang erscheint erst nach {@link #AKTIVITAET_SICHTBAR_AB}, damit kurze Übertragungen nicht
 * aufblitzen.</li>
 * <li>Eine Störung verlangt erst nach {@link #INFOLEISTE_AB} nach der Infoleiste; ein endgültiger Halt sofort.</li>
 * <li>Gleiche Erfolge innerhalb von {@link #ZUSAMMENFASSEN_INNERHALB} werden zu einem Protokolleintrag
 * zusammengefasst; das Protokoll hält höchstens {@link #PROTOKOLL_GROESSE} Einträge.</li>
 * </ul>
 */
public final class PtmOnlineDokumentAktivitaet {

    public static final Duration AKTIVITAET_SICHTBAR_AB = Duration.ofMillis(500);
    public static final Duration INFOLEISTE_AB = Duration.ofMinutes(2);
    public static final Duration ZUSAMMENFASSEN_INNERHALB = Duration.ofMinutes(5);
    public static final int PROTOKOLL_GROESSE = 5;

    /** Ein Vorgang mit Zeitpunkt, z.&nbsp;B. „12 Meldungen online angelegt“ um 10:42. */
    public record Vermerk(String text, Instant zeitpunkt) {
    }

    /**
     * Vorübergehende Störung: PTM-Online wird später erneut versucht.
     *
     * @param kanal            Weg, auf dem PTM-Online scheiterte
     * @param grund            fertig übersetzter Grund
     * @param seit             Beginn der Störungsphase
     * @param naechsterVersuch geplanter nächster Versuch, sofern bekannt
     * @param wartend          Anzahl noch nicht übertragener Änderungen
     */
    public record Stoerung(Kanal kanal, String grund, Instant seit, Optional<Instant> naechsterVersuch,
            int wartend) {
    }

    /**
     * Was die Sidebar zeigt.
     *
     * @param aktivitaet         laufender Vorgang, sobald er lange genug läuft
     * @param zuletzt            letzter nennenswerter Vorgang
     * @param letzteUebertragung letzter vollständig erfolgreicher Versand in dieser Sitzung
     * @param stoerung           vorübergehende Störung
     * @param halt               endgültiger Halt (Eingreifen der Turnierleitung nötig)
     * @param protokoll          jüngste Einträge, neuester zuerst
     * @param infoleiste         ob das Problem auch außerhalb der Sidebar sichtbar sein soll
     */
    public record Ansicht(Optional<String> aktivitaet, Optional<Vermerk> zuletzt, Optional<Instant> letzteUebertragung,
            Optional<Stoerung> stoerung, Optional<Halt> halt, List<ProtokollEintrag> protokoll, boolean infoleiste) {

        public Ansicht {
            protokoll = List.copyOf(protokoll);
        }
    }

    private final Clock uhr;
    private @Nullable Vermerk laufend;
    private @Nullable Vermerk zuletzt;
    private @Nullable Instant letzteUebertragung;
    private @Nullable Stoerung stoerung;
    private @Nullable Halt halt;
    private final Deque<ProtokollEintrag> protokoll = new ArrayDeque<>();

    public PtmOnlineDokumentAktivitaet(Clock uhr) {
        this.uhr = uhr;
    }

    /** Ein Vorgang beginnt; ersetzt einen noch laufenden. */
    public synchronized void begonnen(String vorgang) {
        laufend = new Vermerk(vorgang, uhr.instant());
    }

    public synchronized void beendet() {
        laufend = null;
    }

    /**
     * PTM-Online hat über diesen Kanal geantwortet. Ein erfolgreicher Versand beendet jede Störungsphase und gilt als
     * letzte Übertragung; ein erfolgreicher Abruf beendet nur eine Störung beim Abrufen – wartende Änderungen bleiben
     * sonst hinter regelmäßigen Abrufen verborgen.
     *
     * @return ob dadurch eine Störungsphase endete
     */
    public synchronized boolean erreicht(Kanal kanal) {
        Stoerung bisher = stoerung;
        if (kanal == Kanal.VERSAND) {
            letzteUebertragung = uhr.instant();
        } else if (bisher != null && bisher.kanal() == Kanal.VERSAND) {
            return false;
        }
        stoerung = null;
        return bisher != null;
    }

    /** Ein Vorgang ist erledigt; nennenswerte erscheinen zusätzlich als „Zuletzt“. */
    public synchronized void erledigt(String text, Bedeutung bedeutung) {
        Instant jetzt = uhr.instant();
        protokolliere(new ProtokollEintrag(jetzt, text, false));
        if (bedeutung == Bedeutung.NENNENSWERT) {
            zuletzt = new Vermerk(text, jetzt);
        }
    }

    /** Ein einzelner Vorgang ist fehlgeschlagen, ohne dass die Verbindung als gestört gilt. */
    public synchronized void fehlgeschlagen(String text) {
        protokolliere(new ProtokollEintrag(uhr.instant(), text, true));
    }

    /**
     * PTM-Online war nicht erreichbar oder hat mit einem Fehler geantwortet; es wird später erneut versucht. Eine
     * laufende Störungsphase behält ihren Beginn, damit die Schwelle der Infoleiste nicht immer neu beginnt. Eine
     * Störung beim Versand hat Vorrang: ein gescheiterter Abruf überschreibt sie nicht.
     *
     * @return ob damit eine neue Störungsphase beginnt
     */
    public synchronized boolean gestoert(Kanal kanal, String grund, @Nullable Instant naechsterVersuch, int wartend) {
        Stoerung bisher = stoerung;
        if (kanal == Kanal.ABRUF && bisher != null && bisher.kanal() == Kanal.VERSAND) {
            return false;
        }
        Instant jetzt = uhr.instant();
        stoerung = new Stoerung(kanal, grund, bisher == null ? jetzt : bisher.seit(),
                Optional.ofNullable(naechsterVersuch), wartend);
        if (bisher == null || !bisher.grund().equals(grund)) {
            protokolliere(new ProtokollEintrag(jetzt, grund, true));
        }
        return bisher == null;
    }

    /**
     * Versand endgültig angehalten, bis die Turnierleitung eingreift.
     *
     * @return ob der Halt neu ist
     */
    public synchronized boolean angehalten(Halt neuerHalt) {
        boolean neu = !neuerHalt.equals(halt);
        halt = neuerHalt;
        stoerung = null;
        laufend = null;
        if (neu) {
            protokolliere(new ProtokollEintrag(uhr.instant(), neuerHalt.grund(), true));
        }
        return neu;
    }

    /** Neue Bindung oder übernommener Dokumentstand: der Versand läuft wieder. */
    public synchronized void haltAufgehoben() {
        halt = null;
    }

    public synchronized Ansicht ansicht() {
        Instant jetzt = uhr.instant();
        Vermerk aktiv = laufend;
        Optional<String> aktivitaet = aktiv != null && !jetzt.isBefore(aktiv.zeitpunkt().plus(AKTIVITAET_SICHTBAR_AB))
                ? Optional.of(aktiv.text()) : Optional.empty();
        Stoerung gestoert = stoerung;
        boolean infoleiste = halt != null
                || (gestoert != null && !jetzt.isBefore(gestoert.seit().plus(INFOLEISTE_AB)));
        return new Ansicht(aktivitaet, Optional.ofNullable(zuletzt), Optional.ofNullable(letzteUebertragung),
                Optional.ofNullable(gestoert), Optional.ofNullable(halt), List.copyOf(protokoll), infoleiste);
    }

    /**
     * Wann sich die {@link Ansicht} ohne weiteres Ereignis ändert (laufender Vorgang wird sichtbar, Störung erreicht
     * die Schwelle der Infoleiste).
     */
    public synchronized Optional<Duration> naechsteAenderung() {
        Instant jetzt = uhr.instant();
        Optional<Duration> naechste = Optional.empty();
        Vermerk aktiv = laufend;
        if (aktiv != null) {
            naechste = frueher(naechste, jetzt, aktiv.zeitpunkt().plus(AKTIVITAET_SICHTBAR_AB));
        }
        Stoerung gestoert = stoerung;
        if (gestoert != null && halt == null) {
            naechste = frueher(naechste, jetzt, gestoert.seit().plus(INFOLEISTE_AB));
        }
        return naechste;
    }

    private static Optional<Duration> frueher(Optional<Duration> bisher, Instant jetzt, Instant faellig) {
        if (!faellig.isAfter(jetzt)) {
            return bisher;
        }
        Duration bis = Duration.between(jetzt, faellig);
        return bisher.filter(b -> b.compareTo(bis) <= 0).or(() -> Optional.of(bis));
    }

    private void protokolliere(ProtokollEintrag eintrag) {
        ProtokollEintrag neuester = protokoll.peekFirst();
        if (neuester != null && !eintrag.fehler() && !neuester.fehler() && neuester.text().equals(eintrag.text())
                && !eintrag.zeitpunkt().isAfter(neuester.zeitpunkt().plus(ZUSAMMENFASSEN_INNERHALB))) {
            protokoll.removeFirst();
            protokoll.addFirst(neuester.erneut(eintrag.zeitpunkt()));
            return;
        }
        protokoll.addFirst(eintrag);
        while (protokoll.size() > PROTOKOLL_GROESSE) {
            protokoll.removeLast();
        }
    }
}
