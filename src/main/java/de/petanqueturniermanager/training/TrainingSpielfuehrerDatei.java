/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.net.MalformedURLException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.awt.FontWeight;
import com.sun.star.beans.PropertyAttribute;
import com.sun.star.beans.PropertyValue;
import com.sun.star.beans.XPropertyContainer;
import com.sun.star.beans.XPropertySet;
import com.sun.star.container.XIndexAccess;
import com.sun.star.container.XNameAccess;
import com.sun.star.container.XNamed;
import com.sun.star.document.XDocumentPropertiesSupplier;
import com.sun.star.frame.XComponentLoader;
import com.sun.star.frame.XStorable;
import com.sun.star.lang.XComponent;
import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.style.XStyleFamiliesSupplier;
import com.sun.star.table.XColumnRowRange;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.CellProtection;

import de.petanqueturniermanager.comp.OfficeDocumentHelper;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties;
import de.petanqueturniermanager.helper.cellvalue.properties.RangeProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.pagestyle.PageProperties;
import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.DatengueltigkeitHelper;
import de.petanqueturniermanager.helper.sheet.EditierbaresZelleFormatHelper;
import de.petanqueturniermanager.helper.sheet.RangeHelper;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.rangedata.RangeData;
import de.petanqueturniermanager.helper.sheet.rangedata.RowData;

/**
 * Spielführer-Datei einer Mannschaft: ein einfaches Calc-Dokument ohne Makros und ohne PTM-Abhängigkeit.
 * <pre>
 * Zeile 1: Mannschaft: | &lt;Name der Mannschaft&gt;
 * Zeile 2: Bedienhinweis
 * Zeile 4: Vorname | Nachname | Anwesend | Formation | Wunschgegner | Gegner-Formation
 * ab Zeile 5: Spieler
 * </pre>
 * Der Name der Mannschaft steht zusätzlich als Dokument-Property in der Datei. Beim Einlesen wird die
 * Mannschaft über diesen Namen erkannt (Property, sonst Kopfzelle); der Dateiname spielt keine Rolle.
 * Die Namen kommen aus der Spieler-DB; auszufüllen sind nur „Anwesend“ (Auswahl „x“), „Formation“ (Auswahl
 * der Nummern) und bei Bedarf der Wunschgegner (Auswahl der Mannschaften und Nummern). Dateien älterer
 * Plugin-Versionen ohne die Wunschgegner-Spalten bleiben lesbar. Die Datei ist nicht geschützt: Ein geänderter Name gilt beim Einlesen als unbekannt.
 */
final class TrainingSpielfuehrerDatei {

	private static final Logger logger = LogManager.getLogger(TrainingSpielfuehrerDatei.class);

	static final String PROPERTY_MANNSCHAFT = "PTM Training Mannschaft";
	static final String ENDUNG = ".ods";

	private static final String FILTER_ODS = "calc8";
	static final int SPALTE_VORNAME = 0;
	static final int SPALTE_NACHNAME = 1;
	static final int SPALTE_ANWESEND = 2;
	static final int SPALTE_FORMATION = 3;
	static final int SPALTE_WUNSCHGEGNER = 4;
	static final int SPALTE_GEGNER_FORMATION = 5;
	private static final int LETZTE_SPALTE = SPALTE_GEGNER_FORMATION;
	static final int SPALTE_MANNSCHAFT_WERT = 1;
	static final int ZEILE_MANNSCHAFT = 0;
	private static final int ZEILE_HINWEIS = 1;
	private static final int ZEILE_KOPF = 3;
	static final int ERSTE_DATENZEILE = 4;
	private static final int MAX_DATENZEILEN = TrainingTeilnehmerBlatt.MAX_DATENZEILEN;
	/** Spaltenbreiten in 1/100 mm. */
	private static final int[] SPALTENBREITEN = { 4000, 4000, 2800, 2800,
			TrainingTeilnehmerBlatt.BREITE_MANNSCHAFT, TrainingTeilnehmerBlatt.BREITE_GEGNER_FORMATION };
	/** In Dateinamen nicht erlaubte Zeichen (Windows ist am strengsten). */
	private static final Pattern UNERLAUBT_IM_DATEINAMEN = Pattern.compile("[\\\\/:*?\"<>|]");

	/**
	 * Inhalt einer eingelesenen Datei.
	 *
	 * @param mannschaft Mannschaft laut Property bzw. Kopfzelle; leer, wenn keine erkennbar
	 * @param zeilen     Spielerzeilen mit Namen
	 */
	record Inhalt(String mannschaft, List<TrainingDateiZeile> zeilen) {
	}

	/**
	 * Auswahllisten für den Wunschgegner, wie im Blatt „Teilnehmer“.
	 *
	 * @param mannschaften alle Mannschaften und „Gast“
	 * @param formationen  mögliche Nummern der Gegner-Formation
	 */
	record GegnerAuswahl(List<String> mannschaften, List<Integer> formationen) {
	}

	private TrainingSpielfuehrerDatei() {
	}

	static String dateiname(String mannschaft) {
		return dateinameOhneEndung(mannschaft) + ENDUNG;
	}

	/**
	 * Eindeutige Dateinamen je Mannschaft, in deren Reihenfolge. Ergeben zwei Mannschaften denselben Namen (etwa
	 * „Team A/B“ und „Team A_B“ nach dem Ersetzen unerlaubter Zeichen, oder nur in Groß-/Kleinschreibung
	 * verschieden, was Windows nicht unterscheidet), bekommt die spätere eine laufende Nummer „ (2)“.
	 */
	static Map<String, String> dateinamen(List<String> mannschaften) {
		Map<String, String> dateinamen = new LinkedHashMap<>();
		Set<String> vergeben = new HashSet<>();
		for (String mannschaft : mannschaften) {
			String basis = dateinameOhneEndung(mannschaft);
			String name = basis + ENDUNG;
			for (int nummer = 2; !vergeben.add(name.toLowerCase(Locale.ROOT)); nummer++) {
				name = basis + " (" + nummer + ")" + ENDUNG;
			}
			dateinamen.put(mannschaft, name);
		}
		return dateinamen;
	}

	private static String dateinameOhneEndung(String mannschaft) {
		String name = I18n.get("training.dateien.dateiname", mannschaft);
		return UNERLAUBT_IM_DATEINAMEN.matcher(name).replaceAll("_");
	}

	/** Erzeugt die Datei mit leerer Anwesenheit, leerer Formation und ohne Wunschgegner. */
	static void schreibe(XComponentContext xContext, Path datei, String mannschaft,
			List<TrainingTeilnehmerZeile> spieler, GegnerAuswahl gegnerAuswahl) throws GenerateException {
		XSpreadsheetDocument dokument = OfficeDocumentHelper.from(loader(xContext)).createCalc();
		if (dokument == null) {
			throw new GenerateException(I18n.get("training.dateien.fehler.schreiben", datei.getFileName()));
		}
		try {
			XSpreadsheet blatt = erstesBlatt(dokument);
			Lo.qi(XNamed.class, blatt).setName(I18n.get("training.dateien.blattname"));
			schreibeInhalt(blatt, dokument, mannschaft, spieler, gegnerAuswahl);
			druckeAufEineSeitenbreite(blatt, dokument);
			formatiereHinweis(new SheetHelper(xContext, dokument), blatt, dokument);
			setzeProperty(dokument, PROPERTY_MANNSCHAFT, mannschaft);
			speichere(dokument, datei);
		} finally {
			OfficeDocumentHelper.closeDoc(dokument);
		}
	}

	/**
	 * @return Inhalt der Datei; leer, wenn sie sich nicht als Tabellendokument öffnen lässt
	 */
	static Optional<Inhalt> lese(XComponentContext xContext, Path datei) {
		XSpreadsheetDocument dokument = oeffneVersteckt(xContext, datei);
		if (dokument == null) {
			return Optional.empty();
		}
		try {
			XSpreadsheet blatt = erstesBlatt(dokument);
			String mannschaft = leseProperty(dokument, PROPERTY_MANNSCHAFT)
					.orElseGet(() -> text(bereich(blatt, dokument, SPALTE_MANNSCHAFT_WERT, ZEILE_MANNSCHAFT,
							SPALTE_MANNSCHAFT_WERT, ZEILE_MANNSCHAFT), 0, 0));
			return Optional.of(new Inhalt(mannschaft, leseZeilen(blatt, dokument)));
		} catch (GenerateException | RuntimeException e) {
			logger.error("Spielführer-Datei nicht lesbar: {}", datei, e);
			return Optional.empty();
		} finally {
			OfficeDocumentHelper.closeDoc(dokument);
		}
	}

	// ── Schreiben ───────────────────────────────────────────────────────────────────────────

	private static void schreibeInhalt(XSpreadsheet blatt, XSpreadsheetDocument dokument, String mannschaft,
			List<TrainingTeilnehmerZeile> spieler, GegnerAuswahl gegnerAuswahl) throws GenerateException {
		RangeData kopf = new RangeData();
		kopf.add(kopfZeile(I18n.get("training.dateien.kopf.mannschaft"), mannschaft));
		kopf.add(kopfZeile(I18n.get("training.dateien.hinweis")));
		kopf.add(kopfZeile());
		kopf.add(kopfZeile(I18n.get("column.header.vorname"), I18n.get("column.header.nachname"),
				I18n.get("training.spalte.anwesend"), I18n.get("training.spalte.formation"),
				I18n.get("training.spalte.wunschgegner"), I18n.get("training.spalte.gegner.formation")));
		RangeHelper.from(blatt, dokument,
				RangePosition.from(SPALTE_VORNAME, ZEILE_MANNSCHAFT, LETZTE_SPALTE, ZEILE_KOPF)).setDataInRange(kopf);
		RangeHelper.from(blatt, dokument, RangePosition.from(SPALTE_VORNAME, ZEILE_MANNSCHAFT, SPALTE_MANNSCHAFT_WERT,
				ZEILE_MANNSCHAFT)).setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD));
		RangeHelper.from(blatt, dokument, RangePosition.from(SPALTE_VORNAME, ZEILE_KOPF, LETZTE_SPALTE, ZEILE_KOPF))
				.setRangeProperties(RangeProperties.from().setCharWeight(FontWeight.BOLD)
						.setCellBackColor(TrainingFormat.KOPF_FARBE).setAllThinBorder());

		int anzahlZeilen = Math.max(1, spieler.size());
		DatengueltigkeitHelper.setzeTextListe(blatt, RangePosition.from(SPALTE_ANWESEND, ERSTE_DATENZEILE,
				SPALTE_ANWESEND, ERSTE_DATENZEILE + anzahlZeilen - 1),
				List.of(TrainingTeilnehmerBlatt.ANWESEND_MARKE), TrainingTeilnehmerBlatt.ANWESEND_MELDUNGEN);
		DatengueltigkeitHelper.setzeZahlenListe(blatt, RangePosition.from(SPALTE_FORMATION, ERSTE_DATENZEILE,
				SPALTE_FORMATION, ERSTE_DATENZEILE + anzahlZeilen - 1),
				TrainingTeilnehmerBlatt.formationsNummern(spieler.size()), TrainingTeilnehmerBlatt.FORMATION_MELDUNGEN);
		DatengueltigkeitHelper.setzeTextListe(blatt, RangePosition.from(SPALTE_WUNSCHGEGNER, ERSTE_DATENZEILE,
				SPALTE_WUNSCHGEGNER, ERSTE_DATENZEILE + anzahlZeilen - 1),
				gegnerAuswahl.mannschaften(), TrainingTeilnehmerBlatt.WUNSCHGEGNER_MELDUNGEN);
		DatengueltigkeitHelper.setzeZahlenListe(blatt, RangePosition.from(SPALTE_GEGNER_FORMATION, ERSTE_DATENZEILE,
				SPALTE_GEGNER_FORMATION, ERSTE_DATENZEILE + anzahlZeilen - 1),
				gegnerAuswahl.formationen(), TrainingTeilnehmerBlatt.GEGNER_FORMATION_MELDUNGEN);
		if (!spieler.isEmpty()) {
			RangeData daten = new RangeData();
			for (TrainingTeilnehmerZeile teilnehmer : spieler) {
				RowData zeile = daten.addNewRow();
				zeile.newString(teilnehmer.vorname());
				zeile.newString(teilnehmer.nachname());
				for (int spalte = SPALTE_ANWESEND; spalte <= LETZTE_SPALTE; spalte++) {
					zeile.newEmpty();
				}
			}
			RangeHelper.from(blatt, dokument, RangePosition.from(SPALTE_VORNAME, ERSTE_DATENZEILE, LETZTE_SPALTE,
					ERSTE_DATENZEILE + spieler.size() - 1)).setDataInRange(daten);
		}
		formatiereFormular(blatt, dokument, anzahlZeilen);
		setzeSpaltenbreiten(blatt);
	}

	/** Eine Zeile über alle Spalten des Formulars; fehlende Werte bleiben leer. */
	private static RowData kopfZeile(String... werte) {
		RowData zeile = new RowData();
		for (int spalte = SPALTE_VORNAME; spalte <= LETZTE_SPALTE; spalte++) {
			if (spalte < werte.length) {
				zeile.newString(werte[spalte]);
			} else {
				zeile.newEmpty();
			}
		}
		return zeile;
	}

	/**
	 * Der Bedienhinweis ist breiter als die Tabelle: über alle Spalten verbunden und umgebrochen, damit er auch im
	 * Ausdruck vollständig ist. Calc berechnet die optimale Zeilenhöhe bei nur waagerecht verbundenen Zellen über die
	 * ganze Breite. Erst nach dem Setzen der Spaltenbreiten aufrufen.
	 */
	private static void formatiereHinweis(SheetHelper helper, XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		RangePosition hinweis = RangePosition.from(SPALTE_VORNAME, ZEILE_HINWEIS, LETZTE_SPALTE, ZEILE_HINWEIS);
		helper.mergeRange(blatt, hinweis);
		RangeHelper.from(blatt, dokument, hinweis)
				.setRangeProperties(RangeProperties.from(ICommonProperties.IS_TEXT_WRAPPED, Boolean.TRUE));
		helper.setOptimaleHoehePlusMarge(blatt, ZEILE_HINWEIS, 0);
	}

	/**
	 * Rahmen und Zebra wie in der Meldeliste, Anwesend bis Gegner-Formation in der Editierfarbe und als einzige Zellen
	 * entsperrt. Die Datei läuft auch ohne PTM, deshalb stehen alle Farben direkt in den Zellen statt als bedingtes
	 * Format.
	 */
	private static void formatiereFormular(XSpreadsheet blatt, XSpreadsheetDocument dokument, int anzahlZeilen) {
		int letzteZeile = ERSTE_DATENZEILE + anzahlZeilen - 1;
		RangeHelper.from(blatt, dokument, RangePosition.from(SPALTE_VORNAME, ERSTE_DATENZEILE, LETZTE_SPALTE,
				letzteZeile)).setRangeProperties(RangeProperties.from().setAllThinBorder());
		SheetHelper.faerbeZeilenAbwechselnd(blatt, dokument,
				RangePosition.from(SPALTE_VORNAME, ERSTE_DATENZEILE, SPALTE_NACHNAME, letzteZeile),
				TrainingFormat.ZEBRA_GERADE, TrainingFormat.ZEBRA_UNGERADE);
		SheetHelper.faerbeZeilenAbwechselnd(blatt, dokument,
				RangePosition.from(SPALTE_ANWESEND, ERSTE_DATENZEILE, LETZTE_SPALTE, letzteZeile),
				EditierbaresZelleFormatHelper.EDITIERBAR_GERADE_FARBE,
				EditierbaresZelleFormatHelper.EDITIERBAR_UNGERADE_FARBE);
		CellProtection entsperrt = new CellProtection();
		entsperrt.IsLocked = false;
		RangeHelper.from(blatt, dokument, RangePosition.from(SPALTE_ANWESEND, ERSTE_DATENZEILE, LETZTE_SPALTE,
				letzteZeile)).setRangeProperties(RangeProperties.from().setCellProtection(entsperrt).centerHoriJustify());
	}

	private static void setzeSpaltenbreiten(XSpreadsheet blatt) {
		XIndexAccess spalten = Lo.qi(XIndexAccess.class, Lo.qi(XColumnRowRange.class, blatt).getColumns());
		for (int spalte = 0; spalte < SPALTENBREITEN.length; spalte++) {
			try {
				Lo.qi(XPropertySet.class, spalten.getByIndex(spalte)).setPropertyValue("Width", SPALTENBREITEN[spalte]);
			} catch (com.sun.star.uno.Exception e) {
				// Breite ist Kosmetik, die Datei bleibt nutzbar
				logger.warn("Spaltenbreite nicht gesetzt: {}", e.getMessage(), e);
			}
		}
	}

	/** Die Tabelle ist breiter als eine Hochformat-Seite: Der Ausdruck wird auf die Seitenbreite verkleinert. */
	private static void druckeAufEineSeitenbreite(XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		try {
			Object vorlagenName = Lo.qi(XPropertySet.class, blatt).getPropertyValue("PageStyle");
			XNameAccess vorlagen = Lo.qi(XNameAccess.class, Lo.qi(XStyleFamiliesSupplier.class, dokument)
					.getStyleFamilies().getByName("PageStyles"));
			XPropertySet vorlage = Lo.qi(XPropertySet.class, vorlagen.getByName((String) vorlagenName));
			vorlage.setPropertyValue(PageProperties.SCALE_TO_PAGES_X, (short) 1);
			vorlage.setPropertyValue(PageProperties.SCALE_TO_PAGES_Y, (short) 0);
		} catch (com.sun.star.uno.Exception e) {
			// Nur der Ausdruck ist betroffen, die Datei bleibt nutzbar
			logger.warn("Druckbreite nicht gesetzt: {}", e.getMessage(), e);
		}
	}

	private static void setzeProperty(XSpreadsheetDocument dokument, String name, String wert)
			throws GenerateException {
		XPropertyContainer eigene = Lo.qi(XDocumentPropertiesSupplier.class, dokument).getDocumentProperties()
				.getUserDefinedProperties();
		try {
			eigene.addProperty(name, PropertyAttribute.REMOVABLE, wert);
		} catch (com.sun.star.uno.Exception e) {
			throw new GenerateException(e.getMessage());
		}
	}

	private static void speichere(XSpreadsheetDocument dokument, Path datei) throws GenerateException {
		PropertyValue[] optionen = { property("FilterName", FILTER_ODS), property("Overwrite", Boolean.TRUE) };
		try {
			Lo.qi(XStorable.class, dokument).storeToURL(alsUrl(datei), optionen);
		} catch (com.sun.star.io.IOException | MalformedURLException e) {
			logger.error("Spielführer-Datei nicht gespeichert: {}", datei, e);
			throw new GenerateException(I18n.get("training.dateien.fehler.schreiben", datei.getFileName()));
		}
	}

	// ── Lesen ───────────────────────────────────────────────────────────────────────────────

	private static XSpreadsheetDocument oeffneVersteckt(XComponentContext xContext, Path datei) {
		try {
			PropertyValue[] optionen = { property("Hidden", Boolean.TRUE), property("ReadOnly", Boolean.TRUE) };
			XComponent komponente = loader(xContext).loadComponentFromURL(alsUrl(datei), "_blank", 0, optionen);
			return Lo.qi(XSpreadsheetDocument.class, komponente);
		} catch (com.sun.star.uno.Exception | MalformedURLException | GenerateException e) {
			logger.error("Spielführer-Datei nicht geöffnet: {}", datei, e);
			return null;
		}
	}

	private static Optional<String> leseProperty(XSpreadsheetDocument dokument, String name) {
		XPropertySet eigene = Lo.qi(XPropertySet.class, Lo.qi(XDocumentPropertiesSupplier.class, dokument)
				.getDocumentProperties().getUserDefinedProperties());
		if (!eigene.getPropertySetInfo().hasPropertyByName(name)) {
			return Optional.empty();
		}
		try {
			return Optional.of(String.valueOf(eigene.getPropertyValue(name)).strip()).filter(m -> !m.isEmpty());
		} catch (com.sun.star.uno.Exception e) {
			logger.warn("Property {} nicht lesbar", name, e);
			return Optional.empty();
		}
	}

	private static List<TrainingDateiZeile> leseZeilen(XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		boolean mitWunschgegner = hatWunschgegnerSpalten(blatt, dokument);
		RangeData daten = bereich(blatt, dokument, SPALTE_VORNAME, ERSTE_DATENZEILE, LETZTE_SPALTE,
				ERSTE_DATENZEILE + MAX_DATENZEILEN - 1);
		List<TrainingDateiZeile> zeilen = new ArrayList<>();
		for (int i = 0; i < daten.size(); i++) {
			TrainingDateiZeile zeile = new TrainingDateiZeile(text(daten, i, SPALTE_VORNAME),
					text(daten, i, SPALTE_NACHNAME), !text(daten, i, SPALTE_ANWESEND).isEmpty(),
					text(daten, i, SPALTE_FORMATION),
					mitWunschgegner ? Optional.of(new TrainingWunschEintrag(text(daten, i, SPALTE_WUNSCHGEGNER),
							text(daten, i, SPALTE_GEGNER_FORMATION))) : Optional.empty());
			if (!zeile.name().isEmpty()) {
				zeilen.add(zeile);
			}
		}
		return zeilen;
	}

	/** Dateien älterer Plugin-Versionen enden mit der Spalte „Formation“. */
	private static boolean hatWunschgegnerSpalten(XSpreadsheet blatt, XSpreadsheetDocument dokument) {
		String ueberschrift = text(bereich(blatt, dokument, SPALTE_WUNSCHGEGNER, ZEILE_KOPF, SPALTE_WUNSCHGEGNER,
				ZEILE_KOPF), 0, 0);
		return I18n.getInAllenSprachen("training.spalte.wunschgegner").contains(ueberschrift);
	}

	private static RangeData bereich(XSpreadsheet blatt, XSpreadsheetDocument dokument, int ersteSpalte,
			int ersteZeile, int letzteSpalte, int letzteZeile) {
		return RangeHelper.from(blatt, dokument,
				RangePosition.from(ersteSpalte, ersteZeile, letzteSpalte, letzteZeile)).getDataFromRange();
	}

	private static String text(RangeData daten, int zeile, int spalte) {
		if (zeile >= daten.size() || spalte >= daten.get(zeile).size()) {
			return "";
		}
		String wert = daten.get(zeile).get(spalte).getStringVal();
		return wert == null ? "" : wert.strip();
	}

	// ── UNO-Hilfen ──────────────────────────────────────────────────────────────────────────

	private static XComponentLoader loader(XComponentContext xContext) throws GenerateException {
		try {
			return Lo.qi(XComponentLoader.class, xContext.getServiceManager()
					.createInstanceWithContext("com.sun.star.frame.Desktop", xContext));
		} catch (com.sun.star.uno.Exception e) {
			throw new GenerateException(e.getMessage());
		}
	}

	private static XSpreadsheet erstesBlatt(XSpreadsheetDocument dokument) throws GenerateException {
		try {
			return Lo.qi(XSpreadsheet.class, Lo.qi(XIndexAccess.class, dokument.getSheets()).getByIndex(0));
		} catch (com.sun.star.uno.Exception e) {
			throw new GenerateException(e.getMessage());
		}
	}

	private static String alsUrl(Path datei) throws MalformedURLException {
		return datei.toAbsolutePath().toUri().toURL().toExternalForm();
	}

	private static PropertyValue property(String name, Object wert) {
		PropertyValue property = new PropertyValue();
		property.Name = name;
		property.Value = wert;
		return property;
	}
}
