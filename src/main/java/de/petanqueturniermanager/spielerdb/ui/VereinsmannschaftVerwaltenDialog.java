/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.awt.PushButtonType;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XDialog;
import com.sun.star.awt.XToolkit;
import com.sun.star.awt.XWindowPeer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.XMultiComponentFactory;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.algorithmen.common.BahnSperrliste;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository.DuplikatException;

/**
 * Verwaltung der Vereinsmannschaften: oben der Verein, darunter seine Mannschaften mit Buttons für Anlegen,
 * Umbenennen und Löschen. Löschen einer Mannschaft mit Spielern fragt nach; bestätigt entfallen nur die
 * Zuordnungen, die Spieler bleiben.
 */
public final class VereinsmannschaftVerwaltenDialog extends AbstractUnoDialog {

    private static final Logger logger = LogManager.getLogger(VereinsmannschaftVerwaltenDialog.class);

    private static final int B = 320;
    private static final int H = 280;
    private static final int LBL_X = 8, LBL_Y = 12, LBL_W = 40;
    private static final int VEREIN_X = 50, VEREIN_Y = 10, VEREIN_W = 158, VEREIN_H = 12;
    private static final int LIST_X = 8, LIST_Y = 30, LIST_W = 200, LIST_H = 222;
    private static final int BTN_X = 215, BTN_W = 95, BTN_H = 14;

    private final VereinRepository vereinRepo;
    private final VereinsmannschaftRepository mannschaftRepo;

    @Nullable private UnoControlsHelper controls;
    private List<VereinDatensatz> vereine = List.of();
    private List<VereinsmannschaftDatensatz> aktuelleListe = List.of();

    /** Verein ausgewählt beim Öffnen; leer = „Mein Verein“ aus den globalen Einstellungen. */
    private final Optional<VereinDatensatz> startVerein;

    public VereinsmannschaftVerwaltenDialog(XComponentContext xContext, VereinRepository vereinRepo,
            VereinsmannschaftRepository mannschaftRepo) {
        this(xContext, vereinRepo, mannschaftRepo, Optional.empty());
    }

    /** Öffnet mit {@code startVerein} ausgewählt (Optionsseite „Mein Verein“). */
    public VereinsmannschaftVerwaltenDialog(XComponentContext xContext, VereinRepository vereinRepo,
            VereinsmannschaftRepository mannschaftRepo, Optional<VereinDatensatz> startVerein) {
        super(xContext);
        this.vereinRepo = vereinRepo;
        this.mannschaftRepo = mannschaftRepo;
        this.startVerein = startVerein;
    }

    public void zeigen() throws com.sun.star.uno.Exception {
        erstelleUndAusfuehren();
    }

    @Override protected String getTitel() { return I18n.get("spielerdb.mannschaft.titel"); }
    @Override protected int getBreite() { return B; }
    @Override protected int getHoehe() { return H; }

    @Override
    protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog) throws com.sun.star.uno.Exception {

        XControlContainer xcc = Lo.qi(XControlContainer.class, xDialog);
        this.controls = new UnoControlsHelper(xMSF, cont, xcc);

        controls.fixedText("lblVerein", I18n.get("spielerdb.mannschaft.verein"), LBL_X, LBL_Y, LBL_W, 10);
        // vor dem Laden der Liste: die Vorbelegung legt „Mein Verein“ notfalls erst an
        Optional<VereinDatensatz> meinVerein = startVerein.isPresent() ? startVerein
                : MeinVereinVorbelegung.verein(vereinRepo);
        controls.dropdownListBox("lstVerein", ladeVereinsnamen(), VEREIN_X, VEREIN_Y, VEREIN_W, VEREIN_H);
        meinVerein.ifPresent(this::waehleVerein);
        controls.listBox("lstMannschaften", LIST_X, LIST_Y, LIST_W, LIST_H);

        int by = LIST_Y;
        controls.button("btnNeu", I18n.get("spielerdb.verein.btn.neu"), BTN_X, by, BTN_W, BTN_H);
        by += 18;
        controls.button("btnBearbeiten", I18n.get("spielerdb.verein.btn.bearbeiten"), BTN_X, by, BTN_W, BTN_H);
        by += 18;
        controls.button("btnLoeschen", I18n.get("spielerdb.verein.btn.loeschen"), BTN_X, by, BTN_W, BTN_H);
        by += 18;
        controls.button("btnBahnen", I18n.get("spielerdb.mannschaft.btn.bahnen"), BTN_X, by, BTN_W, BTN_H);
        controls.button("btnSchliessen", I18n.get("spielerdb.suche.btn.schliessen"),
                BTN_X, H - 22, BTN_W, BTN_H, (short) PushButtonType.OK_value);

        controls.registriereActionListener("btnNeu", this::beimNeu);
        controls.registriereActionListener("btnBearbeiten", this::beimBearbeiten);
        controls.registriereActionListener("btnLoeschen", this::beimLoeschen);
        controls.registriereActionListener("btnBahnen", this::beimLieblingsbahnen);
        controls.registriereListBoxAuswahl("lstVerein", this::ladeListe, () -> { /* Doppelklick ohne Aktion */ });
        // Doppelklick auf Liste → Umbenennen
        controls.registriereListBoxAuswahl("lstMannschaften", () -> { /* selection only */ }, this::beimBearbeiten);

        ladeListe();
    }

    private String[] ladeVereinsnamen() {
        try {
            vereine = vereinRepo.findAll();
        } catch (SpielerDbException e) {
            logger.error("Vereine laden fehlgeschlagen", e);
            zeigeFehler(I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
            vereine = List.of();
        }
        return vereine.stream().map(VereinDatensatz::name).toArray(String[]::new);
    }

    private void waehleVerein(VereinDatensatz verein) {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        for (short index = 0; index < vereine.size(); index++) {
            if (Objects.equals(vereine.get(index).nr(), verein.nr())) {
                c.waehleIndex("lstVerein", index);
                return;
            }
        }
    }

    private Optional<Integer> gewaehlterVerein() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return Optional.empty();
        }
        short idx = c.ausgewaehlterIndex("lstVerein");
        return idx < 0 || idx >= vereine.size() ? Optional.empty() : Optional.ofNullable(vereine.get(idx).nr());
    }

    private void ladeListe() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        Optional<Integer> vereinNr = gewaehlterVerein();
        c.enabled("btnNeu", vereinNr.isPresent());
        try {
            aktuelleListe = vereinNr.isEmpty() ? List.of() : mannschaftRepo.findByVerein(vereinNr.get());
            Map<String, String> bahnen = vereinNr.isEmpty() ? Map.of()
                    : mannschaftRepo.findLieblingsbahnenDesVereins(vereinNr.get());
            c.setzeListItems("lstMannschaften", aktuelleListe.stream()
                    .map(m -> bahnen.containsKey(m.name())
                            ? I18n.get("spielerdb.mannschaft.bahnen.liste", m.name(), bahnen.get(m.name()))
                            : m.name())
                    .toArray(String[]::new));
        } catch (SpielerDbException e) {
            logger.error("Vereinsmannschaften laden fehlgeschlagen", e);
            zeigeFehler(I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
        }
    }

    private void beimNeu() {
        Optional<Integer> vereinNr = gewaehlterVerein();
        if (vereinNr.isEmpty()) {
            return;
        }
        Optional<String> eingabe = nameDialog(null);
        if (eingabe.isEmpty()) {
            return;
        }
        try {
            mannschaftRepo.insert(vereinNr.get(), eingabe.get());
            ladeListe();
        } catch (DuplikatException e) {
            logger.debug("Mannschaftsname doppelt", e);
            zeigeFehler(I18n.get("spielerdb.fehler.mannschaft_name_doppelt", eingabe.get()));
        } catch (SpielerDbException e) {
            logger.error("Vereinsmannschaft anlegen fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    private void beimBearbeiten() {
        Optional<VereinsmannschaftDatensatz> sel = ausgewaehlt();
        if (sel.isEmpty() || sel.get().nr() == null) {
            return;
        }
        int nr = sel.get().nr();
        Optional<String> eingabe = nameDialog(sel.get().name());
        if (eingabe.isEmpty()) {
            return;
        }
        try {
            mannschaftRepo.update(nr, eingabe.get());
            ladeListe();
        } catch (DuplikatException e) {
            logger.debug("Mannschaftsname doppelt", e);
            zeigeFehler(I18n.get("spielerdb.fehler.mannschaft_name_doppelt", eingabe.get()));
        } catch (SpielerDbException e) {
            logger.error("Vereinsmannschaft umbenennen fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    private void beimLoeschen() {
        Optional<VereinsmannschaftDatensatz> sel = ausgewaehlt();
        if (sel.isEmpty() || sel.get().nr() == null) {
            return;
        }
        int nr = sel.get().nr();
        try {
            int anzSpieler = mannschaftRepo.countSpieler(nr);
            String frage = anzSpieler > 0
                    ? I18n.get("spielerdb.frage.mannschaft_loeschen_mit_spielern", sel.get().name(), anzSpieler)
                    : I18n.get("spielerdb.frage.mannschaft_loeschen", sel.get().name());
            MessageBoxResult res = MessageBox.from(xContext, MessageBoxTypeEnum.QUESTION_YES_NO)
                    .caption(I18n.get("spielerdb.frage.titel"))
                    .message(frage)
                    .show();
            if (res != MessageBoxResult.YES) {
                return;
            }
            mannschaftRepo.delete(nr);
            ladeListe();
        } catch (SpielerDbException e) {
            logger.error("Vereinsmannschaft löschen fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        }
    }

    /** Lieblingsbahnen fürs Training, Schreibweise wie die Bahn-Sperrliste; leer löscht sie. */
    private void beimLieblingsbahnen() {
        Optional<VereinsmannschaftDatensatz> sel = ausgewaehlt();
        if (sel.isEmpty() || sel.get().nr() == null) {
            return;
        }
        int nr = sel.get().nr();
        try {
            Optional<String> eingabe = new NameEingabeDialog(xContext, NameEingabeDialog.Texte.LIEBLINGSBAHNEN,
                    mannschaftRepo.findLieblingsbahnen(nr)).zeigen().map(String::strip);
            if (eingabe.isEmpty()) {
                return;
            }
            if (!BahnSperrliste.istGueltig(eingabe.get())) {
                zeigeFehler(I18n.get("spielerdb.fehler.mannschaft_bahnen", eingabe.get()));
                return;
            }
            mannschaftRepo.speichereLieblingsbahnen(nr, eingabe.get());
            ladeListe();
        } catch (SpielerDbException e) {
            logger.error("Lieblingsbahnen speichern fehlgeschlagen", e);
            zeigeFehler(e.getMessage());
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Lieblingsbahnen-Dialog fehlgeschlagen", e);
        }
    }

    private Optional<VereinsmannschaftDatensatz> ausgewaehlt() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return Optional.empty();
        }
        short idx = c.ausgewaehlterIndex("lstMannschaften");
        if (idx < 0 || idx >= aktuelleListe.size()) {
            return Optional.empty();
        }
        return Optional.of(aktuelleListe.get(idx));
    }

    private Optional<String> nameDialog(@Nullable String vorbelegt) {
        try {
            return new NameEingabeDialog(xContext, NameEingabeDialog.Texte.MANNSCHAFT, vorbelegt).zeigen()
                    .map(String::strip).filter(s -> !s.isEmpty());
        } catch (com.sun.star.uno.Exception e) {
            logger.error("Mannschafts-Name-Dialog fehlgeschlagen", e);
            return Optional.empty();
        }
    }

    private void zeigeFehler(@Nullable String text) {
        MessageBox.from(xContext, MessageBoxTypeEnum.ERROR_OK)
                .caption(I18n.get("spielerdb.fehler.titel"))
                .message(text == null ? "" : text)
                .show();
    }
}
