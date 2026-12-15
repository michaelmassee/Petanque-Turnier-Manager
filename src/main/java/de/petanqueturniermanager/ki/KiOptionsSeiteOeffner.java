/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.ki;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.Lo;

/**
 * Öffnet Extras &gt; Optionen direkt auf der Seite „KI-Assistent“.
 * <p>
 * LibreOffice wählt die Seite über ihre URL aus ({@code OptionsPageURL}, siehe
 * {@code OfaTreeOptionsDialog::ActivateLastSelection} in {@code cui/source/options/treeopt.cxx}). Die URL
 * steht mit expandiertem {@code %origin%} in der Konfiguration und wird von dort gelesen. Fehlt sie,
 * öffnet sich der Optionsdialog ohne Vorauswahl.
 */
final class KiOptionsSeiteOeffner {

    private static final Logger logger = LogManager.getLogger(KiOptionsSeiteOeffner.class);
    private static final String KNOTEN =
            "/org.openoffice.Office.OptionsDialog/Nodes/PetanqueTurnierManager/Leaves/de.petanqueturniermanager.options.ki";

    private KiOptionsSeiteOeffner() {
    }

    static void oeffne(WorkingSpreadsheet ws) {
        PropertyValue seite = new PropertyValue();
        seite.Name = "OptionsPageURL";
        seite.Value = seitenUrl(ws.getxContext());
        ws.executeDispatch(".uno:OptionsTreeDialog", "", 0, new PropertyValue[] { seite });
    }

    private static String seitenUrl(XComponentContext context) {
        XPropertySet knoten = null;
        try {
            Object provider = context.getServiceManager()
                    .createInstanceWithContext("com.sun.star.configuration.ConfigurationProvider", context);
            PropertyValue pfad = new PropertyValue();
            pfad.Name = "nodepath";
            pfad.Value = KNOTEN;
            knoten = Lo.qi(XPropertySet.class, Lo.qi(XMultiServiceFactory.class, provider)
                    .createInstanceWithArguments("com.sun.star.configuration.ConfigurationAccess", new Object[] { pfad }));
            return AnyConverter.toString(knoten.getPropertyValue("OptionsPage"));
        } catch (com.sun.star.uno.Exception | RuntimeException e) {
            logger.warn("URL der KI-Optionsseite nicht lesbar, öffne Optionen ohne Vorauswahl", e);
            return "";
        } finally {
            XComponent komponente = Lo.qi(XComponent.class, knoten);
            if (komponente != null) {
                komponente.dispose();
            }
        }
    }
}
