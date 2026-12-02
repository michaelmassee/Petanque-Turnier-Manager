/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ptmonline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.ptmonline.RegistrationImportTask.AbgleichErgebnis;
import de.petanqueturniermanager.ptmonline.RegistrationImportTask.ImportErgebnis;
import de.petanqueturniermanager.ptmonline.RegistrationImportTask.NamensKonflikt;
import de.petanqueturniermanager.ptmonline.RegistrationImportTask.OnlineBefunde;

/** Übernahme online geänderter Anmeldungen vor dem Turnierstart (E-40). */
class OnlineAenderungenVorDemStartTest {

    private static final ImportErgebnis NICHTS_IMPORTIERT = new ImportErgebnis(0, List.of(), List.of());

    private static AbgleichErgebnis ergebnis(ImportErgebnis importErgebnis, OnlineBefunde online) {
        return new AbgleichErgebnis(importErgebnis, 0, List.of(), List.of(), 0, online, List.of(), false);
    }

    private static OnlineBefunde befunde(List<String> entfernt, List<String> onlineUebernommen,
            List<NamensKonflikt> namensKonflikte) {
        return new OnlineBefunde(entfernt, List.of(), List.of(), List.of(), List.of(), onlineUebernommen,
                namensKonflikte);
    }

    @Test
    void vorDemStartUebernimmtDerHintergrund() {
        assertThat(PtmOnlineAnmeldungsUebernahme.istGestartet(Optional.empty(), Optional.empty())).isFalse();
        assertThat(PtmOnlineAnmeldungsUebernahme.istGestartet(Optional.of("registration"), Optional.empty()))
                .isFalse();
    }

    @Test
    void abDemStartUebernimmtDerHintergrundNichtsMehr() {
        assertThat(PtmOnlineAnmeldungsUebernahme.istGestartet(Optional.of("running"), Optional.empty())).isTrue();
        assertThat(PtmOnlineAnmeldungsUebernahme.istGestartet(Optional.of("finished"), Optional.empty())).isTrue();
        assertThat(PtmOnlineAnmeldungsUebernahme.istGestartet(Optional.of("registration"),
                Optional.of(Instant.parse("2026-12-02T10:00:00Z")))).as("erste Runde lokal erzeugt, Start ausstehend")
                .isTrue();
    }

    @Test
    void ohneAenderungLaeuftDieErsteRundeDurch() {
        AbgleichErgebnis ergebnis = ergebnis(NICHTS_IMPORTIERT, OnlineBefunde.KEINE);

        assertThat(ergebnis.meldelisteGeaendert()).isFalse();
        assertThatCode(() -> PtmOnlineSpielrundeSync.pruefeUebernahme(ergebnis)).doesNotThrowAnyException();
    }

    @Test
    void neueMeldungenHaltenDieErsteRundeAn() {
        AbgleichErgebnis ergebnis = ergebnis(new ImportErgebnis(2, List.of(), List.of()), OnlineBefunde.KEINE);

        assertThat(ergebnis.teilnehmerGeaendert()).isTrue();
        assertThatThrownBy(() -> PtmOnlineSpielrundeSync.pruefeUebernahme(ergebnis))
                .isInstanceOf(GenerateException.class)
                .satisfies(e -> assertThat(((GenerateException) e).istNurWarnung()).isTrue());
    }

    @Test
    void onlineEntfernteMeldungenHaltenDieErsteRundeAn() {
        AbgleichErgebnis ergebnis = ergebnis(NICHTS_IMPORTIERT, befunde(List.of("Adler"), List.of(), List.of()));

        assertThat(ergebnis.teilnehmerGeaendert()).isTrue();
        assertThatThrownBy(() -> PtmOnlineSpielrundeSync.pruefeUebernahme(ergebnis))
                .isInstanceOf(GenerateException.class);
    }

    @Test
    void nichtUebernehmbareOnlineAenderungenHaltenDieErsteRundeAn() {
        NamensKonflikt konflikt = new NamensKonflikt("uuid-1", "Anna Adler", "Annika Adler", "Spieler steht schon im Team");
        AbgleichErgebnis namen = ergebnis(NICHTS_IMPORTIERT, befunde(List.of(), List.of(), List.of(konflikt)));
        AbgleichErgebnis nichtZuordenbar = ergebnis(new ImportErgebnis(0, List.of(), List.of("Berg / Cramer")),
                OnlineBefunde.KEINE);

        assertThat(namen.onlineAenderungenOffen()).isTrue();
        assertThat(nichtZuordenbar.onlineAenderungenOffen()).isTrue();
        assertThatThrownBy(() -> PtmOnlineSpielrundeSync.pruefeUebernahme(namen)).isInstanceOf(GenerateException.class);
    }

    @Test
    void uebernommeneNamenAendernNichtDieTeilnehmer() {
        AbgleichErgebnis ergebnis = ergebnis(NICHTS_IMPORTIERT, befunde(List.of(), List.of("Anna → Annika"), List.of()));

        assertThat(ergebnis.meldelisteGeaendert()).isTrue();
        assertThat(ergebnis.teilnehmerGeaendert()).isFalse();
        assertThat(ergebnis.onlineAenderungenOffen()).isFalse();
    }
}
