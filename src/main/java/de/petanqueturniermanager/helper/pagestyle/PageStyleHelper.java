package de.petanqueturniermanager.helper.pagestyle;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.sun.star.beans.PropertyVetoException;
import com.sun.star.beans.UnknownPropertyException;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.NoSuchElementException;
import com.sun.star.container.XNameAccess;
import com.sun.star.container.XNameContainer;
import com.sun.star.lang.IllegalArgumentException;
import com.sun.star.lang.WrappedTargetException;
import com.sun.star.lang.XMultiServiceFactory;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.uno.Exception;

import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.ISheet;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.sheet.BaseHelper;
import de.petanqueturniermanager.helper.sheet.XPropertyHelper;
import de.petanqueturniermanager.supermelee.SpielTagNr;

/**
 * Zwischensumme auf jeder Seite in der Fußzeile<br>
 * http://www.oooforum.de/viewtopic.php?t=12916<br>
 * https://www.openoffice.org/api/docs/common/ref/com/sun/star/style/PageProperties.html<br>
 * https://api.libreoffice.org/docs/idl/ref/servicecom_1_1sun_1_1star_1_1sheet_1_1TablePageStyle.html<br>
 *
 * @author michael
 *
 */

public class PageStyleHelper extends BaseHelper {

	private static final Logger logger = LogManager.getLogger(PageStyleHelper.class);

	private final PageStyleDef pageStyleDef;
	/** {@code false}: ein vorhandenes Kopfzeilen-Logo bleibt unangetastet. */
	private boolean kopfzeilenLogoSetzen;
	private byte @Nullable [] kopfzeilenLogo;

	private PageStyleHelper(ISheet iSheet, PageStyleDef pageStyleDef) {
		super(iSheet);
		this.pageStyleDef = checkNotNull(pageStyleDef);
	}

	public static PageStyleHelper from(ISheet iSheet, SpielTagNr spielTag) {
		return new PageStyleHelper(iSheet, new PageStyleDef(spielTag));
	}

	public static PageStyleHelper from(ISheet iSheet, String pageStyleName) {
		return new PageStyleHelper(iSheet, new PageStyleDef(pageStyleName, new PageProperties()));
	}

	public static PageStyleHelper from(ISheet iSheet, PageStyleDef pageStyleDef) {
		return new PageStyleHelper(iSheet, pageStyleDef);
	}

	public static PageStyleHelper from(ISheet iSheet, PageStyle pageStyle) {
		return PageStyleHelper.from(iSheet, pageStyle.getName());
	}

	/**
	 * eigene Footer für Pétanque-Turnier-Manager
	 *
	 * @return
	 */
	public PageStyleHelper initDefaultFooter() {
		pageStyleDef.setFooterRight("* Pétanque-Turnier-Manager *");
		return this;
	}

	/**
	 * Logo links in der Kopfzeile (1,5 cm hoch); ohne Logo wird ein früher gesetztes entfernt. Ohne Aufruf bleibt
	 * die Kopfzeilengrafik der Seitenvorlage unverändert.
	 */
	public PageStyleHelper setKopfzeilenLogo(Optional<byte[]> logo) {
		kopfzeilenLogoSetzen = true;
		kopfzeilenLogo = logo.map(byte[]::clone).orElse(null);
		return this;
	}

	/** Verkleinert den Ausdruck so, dass alle Spalten auf eine Seitenbreite passen; die Seitenzahl nach unten ist frei. */
	public PageStyleHelper aufSeitenbreiteVerkleinern() {
		pageStyleDef.getPageProperties().put(PageProperties.SCALE_TO_PAGES_X, (short) 1);
		pageStyleDef.getPageProperties().put(PageProperties.SCALE_TO_PAGES_Y, (short) 0);
		return this;
	}

	public PageStyleHelper create() {
		checkNotNull(pageStyleDef);
		String styleName = pageStyleDef.getPageStyleName();

		try {
			XSpreadsheetDocument currentSpreadsheetDocument = getWorkingSpreadsheetDocument();

			XStyleFamiliesSupplier xFamiliesSupplier = Lo.qi(XStyleFamiliesSupplier.class, currentSpreadsheetDocument);
			XNameAccess xFamiliesNA = xFamiliesSupplier.getStyleFamilies();
			Object pageStylesObj = xFamiliesNA.getByName("PageStyles");
			XNameContainer xCellStylesNA = Lo.qi(XNameContainer.class, pageStylesObj);

			Object pageStyle = null;
			try {
				pageStyle = xCellStylesNA.getByName(styleName);
			} catch (NoSuchElementException e) {
				// create a new Page style
				XMultiServiceFactory xDocServiceManager = Lo.qi(XMultiServiceFactory.class, currentSpreadsheetDocument);
				// TablePageStyle
				pageStyle = xDocServiceManager.createInstance("com.sun.star.style.PageStyle");
				xCellStylesNA.insertByName(styleName, pageStyle);
			}

			// modify properties of the (new) style
			XPropertySet xPropSet = Lo.qi(XPropertySet.class, pageStyle);
			pageStyleDef.formatHeaderFooter(XPropertyHelper.from(xPropSet, getISheet()));

			// TODO Move this code to XPropertyHelper
			for (String propKey : pageStyleDef.getPageProperties().keySet()) {
				xPropSet.setPropertyValue(propKey, pageStyleDef.getPageProperties().get(propKey));
			}
			if (kopfzeilenLogoSetzen) {
				byte[] logo = kopfzeilenLogo;
				if (logo == null) {
					KopfzeilenLogo.entferne(xPropSet);
				} else {
					KopfzeilenLogo.setze(getWorkingSpreadsheet().getxContext(), xPropSet, logo);
				}
			}
		} catch (Exception e) {
			logger.error(e.getMessage(), e);
		}

		return this;
	}

	public PageStyleHelper applytoSheet(XSpreadsheet xSpreadsheet) {
		XPropertySet xPropertySet = Lo.qi(XPropertySet.class, xSpreadsheet);
		if (xPropertySet == null) {
			logger.error("PageStyle konnte nicht gesetzt werden: XPropertySet ist null (Sheet: {})", xSpreadsheet);
			return this;
		}
		try {
			xPropertySet.setPropertyValue("PageStyle", pageStyleDef.getPageStyleName());
		} catch (IllegalArgumentException | UnknownPropertyException | PropertyVetoException
				| WrappedTargetException e) {
			logger.error(e.getMessage(), e);
		}
		return this;
	}

	public PageStyleHelper applytoSheet() throws GenerateException {
		return applytoSheet(getXSpreadSheet());
	}

	public PageStyleHelper setFooterLeft(String string) {
		pageStyleDef.setFooterLeft(string);
		return this;
	}

	public PageStyleHelper setFooterCenter(String string) {
		pageStyleDef.setFooterCenter(string);
		return this;
	}

	public PageStyleHelper setFooterRight(String string) {
		pageStyleDef.setFooterRight(string);
		return this;
	}

	public PageStyleHelper setHeaderLeft(String string) {
		pageStyleDef.setHeaderLeft(string);
		return this;
	}

	public PageStyleHelper setHeaderCenter(String string) {
		pageStyleDef.setHeaderCenter(string);
		return this;
	}

	public PageStyleHelper setHeaderRight(String string) {
		pageStyleDef.setHeaderRight(string);
		return this;
	}

}
