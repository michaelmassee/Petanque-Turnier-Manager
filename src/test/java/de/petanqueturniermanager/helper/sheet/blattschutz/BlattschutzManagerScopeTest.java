/*
 * Erstellung : 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper.sheet.blattschutz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.star.container.XNamed;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.util.XProtectable;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.toolbar.TurnierModus;

/**
 * Unit-Tests für den thread-lokalen Command-Scope im {@link BlattschutzManager}:
 * Refcount-Verhalten, Lazy-Unprotect, Fail-fast und Robustness gegen Exceptions
 * im {@code doSchuetzen}-Pfad.
 */
class BlattschutzManagerScopeTest {

    private BlattschutzManager manager;
    private IBlattschutzKonfiguration konfigA;
    private IBlattschutzKonfiguration konfigB;
    private WorkingSpreadsheet ws;

    @BeforeEach
    void setUp() {
        manager = BlattschutzManager.get();
        manager.resetCallCounters();
        manager.resetScopeForTest();
        TurnierModus.get().setAktivForTest(false);

        konfigA = mock(IBlattschutzKonfiguration.class);
        when(konfigA.berechneSchutzInfos(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());
        konfigB = mock(IBlattschutzKonfiguration.class);
        when(konfigB.berechneSchutzInfos(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        ws = mock(WorkingSpreadsheet.class);
        when(ws.getWorkingSpreadsheetDocument()).thenReturn(null);
    }

    @AfterEach
    void tearDown() {
        manager.resetScopeForTest();
        manager.resetCallCounters();
        TurnierModus.get().setAktivForTest(false);
    }

    // ── Lazy unprotect, aber: protect läuft IMMER am Scope-Ende ──────────────
    // Begründung: Doc-Struktur-Mutationen wie NewSheet.forceCreate() (Sheet
    // entfernen und ungeschützt neu anlegen) feuern keinen
    // ensureUnprotectedInScope-Trigger. Ein abschließendes doSchuetzen ist
    // daher unverzichtbar, sonst bleiben neu angelegte Sheets ungeschützt.

    @Test
    void scopeOhneTrigger_keinUnprotect_aberProtectAmEnde() {
        manager.beginCommandScope(konfigA, ws);
        manager.endCommandScope();

        assertThat(manager.getUnprotectCallCount()).isZero();
        assertThat(manager.getProtectCallCount()).isEqualTo(1);
    }

    @Test
    void scopeMitTrigger_genauEinUnprotectEinProtect() {
        manager.beginCommandScope(konfigA, ws);
        manager.ensureUnprotectedInScope();
        manager.ensureUnprotectedInScope(); // mehrfach Trigger → bleibt 1 unprotect
        manager.endCommandScope();

        assertThat(manager.getUnprotectCallCount()).isEqualTo(1);
        assertThat(manager.getProtectCallCount()).isEqualTo(1);
    }

    // ── Refcount: nested Scopes ──────────────────────────────────────────────

    @Test
    void nestedScopes_gleicheKonfig_einProtectAmAeusserenEnde() {
        manager.beginCommandScope(konfigA, ws);
        manager.beginCommandScope(konfigA, ws);
        manager.ensureUnprotectedInScope();
        manager.endCommandScope(); // inner: nichts
        assertThat(manager.getProtectCallCount()).isZero();
        manager.endCommandScope(); // outer: einmal schützen
        assertThat(manager.getProtectCallCount()).isEqualTo(1);
        assertThat(manager.getUnprotectCallCount()).isEqualTo(1);
    }

    // ── Fail-fast: nested Scope mit anderer Konfiguration ────────────────────

    @Test
    void nestedScopeAndereKonfig_wirftIllegalStateException() {
        manager.beginCommandScope(konfigA, ws);
        assertThatThrownBy(() -> manager.beginCommandScope(konfigB, ws))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Konfigurationswechsel");
        // Aufräumen, sonst leakt der Scope in andere Tests
        manager.endCommandScope();
    }

    // ── Fail-fast: Trigger ohne Scope bei aktivem Turnier-Modus ──────────────

    @Test
    void ensureUnprotectedOhneScope_aktiverTurnierModus_wirft() {
        TurnierModus.get().setAktivForTest(true);
        assertThatThrownBy(() -> manager.ensureUnprotectedInScope())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BlattschutzScope");
    }

    @Test
    void ensureUnprotectedOhneScope_inaktiverTurnierModus_istNoOp() {
        TurnierModus.get().setAktivForTest(false);
        manager.ensureUnprotectedInScope(); // darf nicht werfen

        assertThat(manager.getUnprotectCallCount()).isZero();
    }

    // ── Scope-aware entsperren()/schuetzen() im Scope: No-Op ─────────────────

    @Test
    void entsperrenSchuetzenInScope_sindNoOp_aberProtectAmScopeEnde() {
        manager.beginCommandScope(konfigA, ws);
        manager.entsperren(konfigA, ws);
        manager.schuetzen(konfigA, ws);
        manager.endCommandScope();

        // entsperren/schuetzen im Scope: weiterhin No-Op (keine Direkt-Aufrufe
        // an doEntsperren). Aber endCommandScope schützt jetzt am Ende immer.
        assertThat(manager.getUnprotectCallCount()).isZero();
        assertThat(manager.getProtectCallCount()).isEqualTo(1);
    }

    // ── Robustness: Scope-State wird auch bei Exception in doSchuetzen aufgeräumt
    // (verifiziert via Folge-beginCommandScope, der sonst Konfig-Konflikt würfe). ─

    @Test
    void exceptionInDoSchuetzen_threadLocalAufgeraeumt() {
        IBlattschutzKonfiguration werfendeKonfig = mock(IBlattschutzKonfiguration.class);
        // zelleStylesAktualisieren wirft → doSchuetzen propagiert
        org.mockito.Mockito.doThrow(new RuntimeException("simulierter Fehler"))
                .when(werfendeKonfig).zelleStylesAktualisieren(org.mockito.ArgumentMatchers.any());
        when(werfendeKonfig.berechneSchutzInfos(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        manager.beginCommandScope(werfendeKonfig, ws);
        manager.ensureUnprotectedInScope();
        assertThatThrownBy(() -> manager.endCommandScope())
                .isInstanceOf(RuntimeException.class);

        // ThreadLocal muss trotzdem geleert sein → neuer Scope mit anderer Konfig läuft sauber
        manager.beginCommandScope(konfigA, ws);
        manager.endCommandScope();
    }

    // ── Entsperren pro Blatt: unberührte, gesperrte Blätter bleiben unangetastet ──
    // Regression: Ein Hintergrundlauf (Rangliste nachziehen) entsperrte und sperrte jedes Blatt, auch die
    // Spielrunde – LO zeichnet dabei neu, die gerade getippte Zelle verschwand kurz.

    @Test
    void einzelnesBlattEntsperrt_andereGesperrteBlaetterUnberuehrt() {
        var rangliste = new TestBlatt("Rangliste", true);
        var spielrunde = new TestBlatt("1. Spielrunde", true);
        var konfig = konfigMit(rangliste, spielrunde);

        manager.beginCommandScope(konfig, ws);
        manager.ensureUnprotectedInScope(rangliste.sheet());
        manager.ensureUnprotectedInScope(rangliste.sheet()); // zweiter Trigger: kein weiteres Entsperren
        manager.endCommandScope();

        verify(rangliste.schutz(), times(1)).unprotect("");
        verify(rangliste.schutz(), times(1)).protect("");
        verify(spielrunde.schutz(), never()).unprotect("");
        verify(spielrunde.schutz(), never()).protect("");
        assertThat(rangliste.istGeschuetzt()).isTrue();
        assertThat(spielrunde.istGeschuetzt()).isTrue();
        assertThat(manager.getEntsperrtAnzahl("1. Spielrunde")).isZero();
    }

    @Test
    void ungeschuetztesBlattDerKonfig_wirdAmScopeEndeGeschuetzt() {
        // z. B. von NewSheet.forceCreate() ungeschützt neu angelegt, ohne Lazy-Trigger
        var neuesBlatt = new TestBlatt("Rangliste", false);
        var spielrunde = new TestBlatt("1. Spielrunde", true);

        manager.beginCommandScope(konfigMit(neuesBlatt, spielrunde), ws);
        manager.endCommandScope();

        assertThat(neuesBlatt.istGeschuetzt()).isTrue();
        verify(spielrunde.schutz(), never()).unprotect("");
    }

    @Test
    void einzelnEntsperrtesBlattAusserhalbKonfig_wirdWiederGeschuetzt() {
        var fremdesBlatt = new TestBlatt("Fremd", true);

        manager.beginCommandScope(konfigA, ws);
        manager.ensureUnprotectedInScope(fremdesBlatt.sheet());
        assertThat(fremdesBlatt.istGeschuetzt()).isFalse();
        manager.endCommandScope();

        assertThat(fremdesBlatt.istGeschuetzt()).isTrue();
    }

    @Test
    void einzelnEntsperrtesBlattAusserhalbKonfig_danachKomplettEntsperrt_wirdWiederGeschuetzt() {
        var rangliste = new TestBlatt("Rangliste", true);
        var fremdesBlatt = new TestBlatt("Fremd", true);

        manager.beginCommandScope(konfigMit(rangliste), ws);
        manager.ensureUnprotectedInScope(fremdesBlatt.sheet());
        manager.ensureUnprotectedInScope();
        manager.endCommandScope();

        assertThat(fremdesBlatt.istGeschuetzt()).isTrue();
        assertThat(rangliste.istGeschuetzt()).isTrue();
    }

    @Test
    void ungeschuetztesBlattAusserhalbKonfig_bleibtUngeschuetzt() {
        var fremdesBlatt = new TestBlatt("Fremd", false);

        manager.beginCommandScope(konfigA, ws);
        manager.ensureUnprotectedInScope(fremdesBlatt.sheet());
        manager.endCommandScope();

        assertThat(fremdesBlatt.istGeschuetzt()).isFalse();
        verify(fremdesBlatt.schutz(), never()).protect("");
    }

    @Test
    void komplettEntsperrt_alleBlaetterNeuGeschuetzt() {
        var rangliste = new TestBlatt("Rangliste", true);
        var spielrunde = new TestBlatt("1. Spielrunde", true);

        manager.beginCommandScope(konfigMit(rangliste, spielrunde), ws);
        manager.ensureUnprotectedInScope();
        manager.ensureUnprotectedInScope(rangliste.sheet()); // nach Komplett-Entsperren: No-Op
        manager.endCommandScope();

        // einmal beim Komplett-Entsperren, ein weiteres Mal beim Schützen vor dem Setzen des Zellschutzes – das
        // zweite ist ein No-Op, weil das Blatt dann schon ungeschützt ist
        verify(spielrunde.schutz(), times(1)).unprotect("");
        verify(spielrunde.schutz(), times(1)).protect("");
        assertThat(rangliste.istGeschuetzt()).isTrue();
        assertThat(spielrunde.istGeschuetzt()).isTrue();
    }

    private static IBlattschutzKonfiguration konfigMit(TestBlatt... blaetter) {
        IBlattschutzKonfiguration konfig = mock(IBlattschutzKonfiguration.class);
        List<SheetSchutzInfo> infos = Arrays.stream(blaetter).map(b -> SheetSchutzInfo.vollGesperrt(b.sheet()))
                .toList();
        when(konfig.berechneSchutzInfos(any())).thenReturn(infos);
        return konfig;
    }

    /** Blatt-Mock, der seinen Schutzzustand wie LO mitführt. */
    private static final class TestBlatt {
        private final XSpreadsheet sheet = mock(XSpreadsheet.class,
                withSettings().extraInterfaces(XProtectable.class, XNamed.class));
        private final AtomicBoolean geschuetzt;

        TestBlatt(String name, boolean geschuetzt) {
            this.geschuetzt = new AtomicBoolean(geschuetzt);
            when(((XNamed) sheet).getName()).thenReturn(name);
            when(schutz().isProtected()).thenAnswer(aufruf -> this.geschuetzt.get());
            doAnswer(aufruf -> {
                this.geschuetzt.set(true);
                return null;
            }).when(schutz()).protect(any());
            doAnswer(aufruf -> {
                this.geschuetzt.set(false);
                return null;
            }).when(schutz()).unprotect(any());
        }

        XSpreadsheet sheet() {
            return sheet;
        }

        XProtectable schutz() {
            return (XProtectable) sheet;
        }

        boolean istGeschuetzt() {
            return geschuetzt.get();
        }
    }
}
