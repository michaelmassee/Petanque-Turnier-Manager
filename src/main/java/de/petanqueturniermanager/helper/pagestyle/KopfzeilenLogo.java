/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper.pagestyle;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.Size;
import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertySet;
import com.sun.star.graphic.GraphicProvider;
import com.sun.star.graphic.XGraphic;
import com.sun.star.graphic.XGraphicProvider;
import com.sun.star.lib.uno.adapter.ByteArrayToXInputStreamAdapter;
import com.sun.star.lib.uno.adapter.XOutputStreamToByteArrayAdapter;
import com.sun.star.style.GraphicLocation;
import com.sun.star.uno.AnyConverter;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.helper.Lo;

/**
 * Logo links in der Kopfzeile einer Seitenvorlage, als Hintergrundgrafik der Kopfzeile. Das Bild wird über den
 * GraphicProvider von LibreOffice auf {@value #HOEHE_100MM} hundertstel Millimeter Höhe gebracht – bewusst ohne
 * AWT/ImageIO, das im LO-Prozess unter macOS blockieren kann.
 */
final class KopfzeilenLogo {

	private static final Logger logger = LogManager.getLogger(KopfzeilenLogo.class);

	/** Höhe des Logos (1,5 cm). */
	static final int HOEHE_100MM = 1500;
	/** Breite höchstens 6 cm, damit ein Querformat den Titel in der Mitte nicht überdeckt. */
	private static final int MAX_BREITE_100MM = 6000;
	/** Höhe der Kopfzeile mit Logo, etwas mehr als das Logo. */
	private static final int KOPFZEILE_HOEHE_100MM = 1700;
	private static final int AUFLOESUNG_DPI = 300;

	private KopfzeilenLogo() {
	}

	/** Setzt das Logo; ein nicht lesbares Bild wird protokolliert und übergangen. */
	static void setze(XComponentContext xContext, XPropertySet seitenvorlage, byte[] bild) {
		try {
			XGraphicProvider provider = GraphicProvider.create(xContext);
			XGraphic skaliert = skaliere(provider, provider.queryGraphic(eingabe(bild)));
			seitenvorlage.setPropertyValue("HeaderBackGraphic", skaliert);
			seitenvorlage.setPropertyValue("HeaderBackGraphicLocation", GraphicLocation.LEFT_MIDDLE);
			seitenvorlage.setPropertyValue("HeaderHeight", KOPFZEILE_HOEHE_100MM);
		} catch (com.sun.star.uno.Exception | RuntimeException e) {
			logger.error("Logo konnte nicht in die Kopfzeile gesetzt werden", e);
		}
	}

	/** Entfernt ein früher gesetztes Logo. */
	static void entferne(XPropertySet seitenvorlage) {
		try {
			seitenvorlage.setPropertyValue("HeaderBackGraphicLocation", GraphicLocation.NONE);
		} catch (com.sun.star.uno.Exception | RuntimeException e) {
			logger.error("Logo konnte nicht aus der Kopfzeile entfernt werden", e);
		}
	}

	/** Schreibt das Bild als PNG mit der Zielgröße neu und liest es wieder ein. */
	private static XGraphic skaliere(XGraphicProvider provider, XGraphic original) throws com.sun.star.uno.Exception {
		Size pixel = (Size) AnyConverter.toObject(Size.class,
				Lo.qi(XPropertySet.class, original).getPropertyValue("SizePixel"));
		if (pixel.Width <= 0 || pixel.Height <= 0) {
			return original;
		}
		int breite = Math.min(MAX_BREITE_100MM, Math.round((float) HOEHE_100MM * pixel.Width / pixel.Height));
		int hoehe = Math.round((float) breite * pixel.Height / pixel.Width);
		XOutputStreamToByteArrayAdapter ausgabe = new XOutputStreamToByteArrayAdapter();
		provider.storeGraphic(original, new PropertyValue[] { wert("OutputStream", ausgabe),
				wert("MimeType", "image/png"), wert("FilterData", new PropertyValue[] {
						wert("LogicalSize", new Size(breite, hoehe)), wert("ImageResolution", AUFLOESUNG_DPI) }) });
		ausgabe.closeOutput();
		return provider.queryGraphic(eingabe(ausgabe.getBuffer()));
	}

	private static PropertyValue[] eingabe(byte[] bild) {
		return new PropertyValue[] { wert("InputStream", new ByteArrayToXInputStreamAdapter(bild)) };
	}

	private static PropertyValue wert(String name, Object inhalt) {
		PropertyValue wert = new PropertyValue();
		wert.Name = name;
		wert.Value = inhalt;
		return wert;
	}
}
