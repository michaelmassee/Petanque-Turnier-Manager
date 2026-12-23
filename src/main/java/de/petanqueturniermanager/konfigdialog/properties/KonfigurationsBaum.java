package de.petanqueturniermanager.konfigdialog.properties;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.tree.XMutableTreeDataModel;
import com.sun.star.awt.tree.XMutableTreeNode;
import com.sun.star.awt.tree.XTreeControl;
import com.sun.star.beans.XPropertySet;
import com.sun.star.view.SelectionType;
import com.sun.star.view.XSelectionChangeListener;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.sidebar.GuiFactory;
import de.petanqueturniermanager.sidebar.GuiFactoryCreateParam;

/**
 * Baumnavigation des Konfigurationsfensters. Jeder Knoten trägt die Nummer seiner Seite, fortlaufend über alle Bereiche
 * des {@link KonfigurationsPlan}s. Alle Aufrufe nur auf dem LO-Main-Thread.
 */
final class KonfigurationsBaum {

    private final GuiFactoryCreateParam param;
    private final List<KonfigurationsPlan.Bereich> plan;
    private final Map<Integer, XMutableTreeNode> knotenJeSeite = new HashMap<>();
    private final XControl control;
    private final XTreeControl baum;

    KonfigurationsBaum(GuiFactoryCreateParam param, List<KonfigurationsPlan.Bereich> plan) {
        this.param = param;
        this.plan = plan;
        control = GuiFactory.createControl(param, "com.sun.star.awt.tree.TreeControl",
                Map.of("RootDisplayed", Boolean.FALSE, "SelectionType", SelectionType.SINGLE,
                        "ShowsRootHandles", Boolean.TRUE, "Editable", Boolean.FALSE, "Border", (short) 1),
                new Rectangle(0, 0, 210, 300));
        baum = Lo.qi(XTreeControl.class, control);
    }

    XControl control() {
        return control;
    }

    void beiAuswahl(XSelectionChangeListener listener) {
        baum.addSelectionChangeListener(listener);
    }

    /** Baut den Baum mit genau diesen Seiten neu auf; Bereiche ohne Seite entfallen. */
    void zeigeSeiten(Set<Integer> seiten) throws com.sun.star.uno.Exception {
        knotenJeSeite.clear();
        var modell = Lo.qi(XMutableTreeDataModel.class, param.getxMCF()
                .createInstanceWithContext("com.sun.star.awt.tree.MutableTreeDataModel", param.getContext()));
        var wurzel = modell.createNode(I18n.get("konfig.dialog.titel"), false);
        wurzel.setDataValue(-1);
        modell.setRoot(wurzel);
        int nummer = 0;
        for (var bereich : plan) {
            XMutableTreeNode gruppe = null;
            for (var seite : bereich.seiten()) {
                if (seiten.contains(nummer)) {
                    if (gruppe == null) {
                        gruppe = fuegeKnotenEin(modell, wurzel, bereich.titel(), nummer);
                    }
                    knotenJeSeite.put(nummer, bereich.seiten().size() == 1 ? gruppe
                            : fuegeKnotenEin(modell, gruppe, seite.titel(), nummer));
                }
                nummer++;
            }
        }
        // Erst das fertig befüllte Modell anhängen: Beim nachträglichen Einfügen von Knoten legt LO die Wurzel
        // trotz RootDisplayed=false als sichtbaren Eintrag an (TreeControlPeer::updateTree).
        Lo.qi(XPropertySet.class, control.getModel()).setPropertyValue("DataModel", modell);
    }

    private static XMutableTreeNode fuegeKnotenEin(XMutableTreeDataModel modell, XMutableTreeNode eltern, String titel,
            int seite) {
        var knoten = modell.createNode(titel, false);
        knoten.setDataValue(seite);
        eltern.appendChild(knoten);
        return knoten;
    }

    void klappeAllesAuf() throws com.sun.star.uno.Exception {
        for (XMutableTreeNode knoten : knotenJeSeite.values()) {
            baum.makeNodeVisible(knoten);
        }
    }

    /** Wählt die Seite im Baum aus; ohne Wirkung, wenn sie gerade nicht enthalten ist. */
    void waehle(int seite) throws com.sun.star.uno.Exception {
        XMutableTreeNode knoten = knotenJeSeite.get(seite);
        if (knoten != null) {
            baum.makeNodeVisible(knoten);
            baum.select(knoten);
        }
    }

    OptionalInt gewaehlteSeite() {
        var knoten = Lo.qi(XMutableTreeNode.class, baum.getSelection());
        return knoten != null && knoten.getDataValue() instanceof Number seite ? OptionalInt.of(seite.intValue())
                : OptionalInt.empty();
    }
}
