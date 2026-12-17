/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/**
 * Wählt einen Verein und einige seiner Vereinsmannschaften aus der Spieler-DB, z.&nbsp;B. für einen Trainingstag.
 * Vorbelegt werden der zuletzt gewählte Verein und dessen zuletzt gewählte Mannschaften; ohne Vorgabe sind alle
 * Mannschaften angehakt.
 */
public final class VereinsmannschaftAuswahlDialog extends AbstractUnoDialog {

    /**
     * @param verein       gewählter Verein
     * @param mannschaften gewählte Mannschaften, mindestens eine
     */
    public record Auswahl(VereinDatensatz verein, List<VereinsmannschaftDatensatz> mannschaften) {

        public Auswahl {
            mannschaften = List.copyOf(mannschaften);
        }
    }

    private static final Logger logger = LogManager.getLogger(VereinsmannschaftAuswahlDialog.class);

    private static final int B = 280;
    private static final int H = 230;
    private static final int LBL_X = 8, LBL_W = 60;
    private static final int FELD_X = 70, FELD_W = 200, FELD_H = 12;
    private static final int LISTE_Y = 30, LISTE_H = 150;

    private final VereinRepository vereinRepo;
    private final VereinsmannschaftRepository mannschaftRepo;
    @Nullable private final Integer vorgabeVerein;
    private final Set<Integer> vorgabeMannschaften;

    @Nullable private UnoControlsHelper controls;
    @Nullable private XDialog xDialog;
    private List<VereinDatensatz> vereine = List.of();
    private List<VereinsmannschaftDatensatz> mannschaften = List.of();
    @Nullable private Auswahl ergebnis;

    /**
     * @param vorgabeVerein       zuletzt gewählter Verein, {@code null} beim ersten Mal
     * @param vorgabeMannschaften zuletzt gewählte Mannschaften dieses Vereins; leer = alle
     */
    public VereinsmannschaftAuswahlDialog(XComponentContext xContext, VereinRepository vereinRepo,
            VereinsmannschaftRepository mannschaftRepo, @Nullable Integer vorgabeVerein,
            Set<Integer> vorgabeMannschaften) {
        super(xContext);
        this.vereinRepo = vereinRepo;
        this.mannschaftRepo = mannschaftRepo;
        this.vorgabeVerein = vorgabeVerein;
        this.vorgabeMannschaften = Set.copyOf(vorgabeMannschaften);
    }

    /** Zeigt den Dialog modal; leer bei Abbruch. */
    public Optional<Auswahl> zeigen() throws com.sun.star.uno.Exception {
        erstelleUndAusfuehren();
        return Optional.ofNullable(ergebnis);
    }

    @Override protected String getTitel() { return I18n.get("spielerdb.mannschaft.auswahl.titel"); }
    @Override protected int getBreite() { return B; }
    @Override protected int getHoehe() { return H; }

    @Override
    protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF,
            XNameContainer cont, XToolkit xToolkit, XWindowPeer peer,
            XPropertySet dlgProps, XDialog xDialog) throws com.sun.star.uno.Exception {

        this.xDialog = xDialog;
        XControlContainer xcc = Lo.qi(XControlContainer.class, xDialog);
        UnoControlsHelper c = new UnoControlsHelper(xMSF, cont, xcc);
        this.controls = c;

        c.fixedText("lblVerein", I18n.get("spielerdb.mannschaft.verein"), LBL_X, 12, LBL_W, 10);
        c.dropdownListBox("lstVerein", ladeVereine(), FELD_X, 10, FELD_W, FELD_H);
        c.fixedText("lblMannschaften", I18n.get("spielerdb.mannschaft.auswahl.mannschaften"),
                LBL_X, LISTE_Y + 2, LBL_W, 10);
        c.multiSelectListBox("lstMannschaften", new String[0], FELD_X, LISTE_Y, FELD_W, LISTE_H);
        c.fixedText("lblHinweis", I18n.get("spielerdb.erfassen.label.hinweis"),
                FELD_X, LISTE_Y + LISTE_H + 2, FELD_W, 10);

        c.button("btnOk", I18n.get("spielerdb.erfassen.btn.ok"),
                B - 110, H - 22, 50, 14, (short) PushButtonType.STANDARD_value);
        c.button("btnAbbrechen", I18n.get("spielerdb.erfassen.btn.abbrechen"),
                B - 56, H - 22, 50, 14, (short) PushButtonType.CANCEL_value);
        c.registriereActionListener("btnOk", this::beimOk);
        c.registriereListBoxAuswahl("lstVerein", this::ladeMannschaften, () -> { /* Doppelklick ohne Aktion */ });

        waehleVorgabeVerein(c);
        ladeMannschaften();
    }

    private String[] ladeVereine() {
        try {
            vereine = vereinRepo.findAll();
        } catch (SpielerDbException e) {
            logger.error("Vereine laden fehlgeschlagen", e);
            vereine = List.of();
        }
        return vereine.stream().map(VereinDatensatz::name).toArray(String[]::new);
    }

    private void waehleVorgabeVerein(UnoControlsHelper c) {
        for (short index = 0; index < vereine.size(); index++) {
            Integer nr = vereine.get(index).nr();
            if (nr != null && nr.equals(vorgabeVerein)) {
                c.waehleIndex("lstVerein", index);
                return;
            }
        }
    }

    private Optional<VereinDatensatz> gewaehlterVerein() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return Optional.empty();
        }
        short idx = c.ausgewaehlterIndex("lstVerein");
        return idx < 0 || idx >= vereine.size() ? Optional.empty() : Optional.of(vereine.get(idx));
    }

    /** Mannschaften des gewählten Vereins; angehakt sind die Vorgabe, sonst alle. */
    private void ladeMannschaften() {
        UnoControlsHelper c = this.controls;
        if (c == null) {
            return;
        }
        Optional<Integer> vereinNr = gewaehlterVerein().map(VereinDatensatz::nr);
        try {
            mannschaften = vereinNr.isEmpty() ? List.of() : mannschaftRepo.findByVerein(vereinNr.get());
        } catch (SpielerDbException e) {
            logger.error("Vereinsmannschaften laden fehlgeschlagen", e);
            mannschaften = List.of();
        }
        c.setzeListItems("lstMannschaften",
                mannschaften.stream().map(VereinsmannschaftDatensatz::name).toArray(String[]::new));
        boolean mitVorgabe = vereinNr.isPresent() && vereinNr.get().equals(vorgabeVerein)
                && !vorgabeMannschaften.isEmpty();
        List<Short> angehakt = new ArrayList<>();
        for (short index = 0; index < mannschaften.size(); index++) {
            if (!mitVorgabe || vorgabeMannschaften.contains(mannschaften.get(index).nr())) {
                angehakt.add(index);
            }
        }
        short[] indizes = new short[angehakt.size()];
        for (int i = 0; i < indizes.length; i++) {
            indizes[i] = angehakt.get(i);
        }
        c.setzeAusgewaehlteIndizes("lstMannschaften", indizes);
    }

    private void beimOk() {
        UnoControlsHelper c = this.controls;
        XDialog dlg = this.xDialog;
        Optional<VereinDatensatz> verein = gewaehlterVerein();
        if (c == null || dlg == null || verein.isEmpty()) {
            return;
        }
        List<VereinsmannschaftDatensatz> gewaehlt = new ArrayList<>();
        for (short index : c.ausgewaehlteIndizes("lstMannschaften")) {
            if (index >= 0 && index < mannschaften.size()) {
                gewaehlt.add(mannschaften.get(index));
            }
        }
        if (gewaehlt.isEmpty()) {
            MessageBox.from(xContext, MessageBoxTypeEnum.WARN_OK)
                    .caption(I18n.get("spielerdb.mannschaft.auswahl.titel"))
                    .message(I18n.get("spielerdb.mannschaft.auswahl.keine"))
                    .show();
            return;
        }
        ergebnis = new Auswahl(verein.get(), gewaehlt);
        dlg.endExecute();
    }
}
