/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;

/**
 * Öffnet Extras &gt; Optionen direkt auf einer Seite des Plugins.
 * <p>
 * LibreOffice wählt die Seite über ihre URL aus ({@code OptionsPageURL}, siehe
 * {@code OfaTreeOptionsDialog::ActivateLastSelection} in {@code cui/source/options/treeopt.cxx}). Die URL
 * steht mit expandiertem {@code %origin%} in der Konfiguration und wird von dort gelesen. Fehlt sie,
 * öffnet sich der Optionsdialog ohne Vorauswahl.
 */
public final class OptionsSeiteOeffner {

    /** Seite „KI-Assistent“. */
    public static final String SEITE_KI = "de.petanqueturniermanager.options.ki";
    /** Seite „PTM-Online“ mit den Zugangsdaten. */
    public static final String SEITE_PTMONLINE = "de.petanqueturniermanager.options.ptmonline";

    private static final Logger logger = LogManager.getLogger(OptionsSeiteOeffner.class);
    private static final String BLAETTER =
            "/org.openoffice.Office.OptionsDialog/Nodes/PetanqueTurnierManager/Leaves/";

    private OptionsSeiteOeffner() {
    }

    /**
     * @param seite Knotenname der Seite in {@code OptionsDialog.xcu}, z.&nbsp;B. {@link #SEITE_PTMONLINE}
     */
    public static void oeffne(WorkingSpreadsheet ws, String seite) {
        PropertyValue url = new PropertyValue();
        url.Name = "OptionsPageURL";
        url.Value = seitenUrl(ws.getxContext(), seite);
        ws.executeDispatch(".uno:OptionsTreeDialog", "", 0, new PropertyValue[] { url });
    }

    private static String seitenUrl(XComponentContext context, String seite) {
        XPropertySet knoten = null;
        try {
            Object provider = context.getServiceManager()
                    .createInstanceWithContext("com.sun.star.configuration.ConfigurationProvider", context);
            PropertyValue pfad = new PropertyValue();
            pfad.Name = "nodepath";
            pfad.Value = BLAETTER + seite;
            knoten = Lo.qi(XPropertySet.class, Lo.qi(XMultiServiceFactory.class, provider)
                    .createInstanceWithArguments("com.sun.star.configuration.ConfigurationAccess", new Object[] { pfad }));
            return AnyConverter.toString(knoten.getPropertyValue("OptionsPage"));
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.warn("URL der Optionsseite {} nicht lesbar, öffne Optionen ohne Vorauswahl", seite, e);
            return "";
        } finally {
            XComponent komponente = Lo.qi(XComponent.class, knoten);
            if (komponente != null) {
                komponente.dispose();
            }
        }
    }
}
