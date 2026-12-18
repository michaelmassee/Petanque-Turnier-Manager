/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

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
import com.sun.star.ui.dialogs.ExecutableDialogResults;
import com.sun.star.ui.dialogs.FilePicker;
import com.sun.star.ui.dialogs.TemplateDescription;
import com.sun.star.ui.dialogs.XFilePicker3;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.farbe.FarbwahlDialog;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinLogo;
import de.petanqueturniermanager.spielerdb.VereinsdatenPruefung;

/**
 * Dialog „Vereinsdaten“ der Optionsseite „Mein Verein“: Darstellung (Kürzel, Farbe, Logo) und Kontakt eines Vereins.
 * Speichert bei OK direkt in die Spieler-DB, unabhängig vom OK der Optionsseite. E-Mail und Webseite werden nur auf
 * ihr Format geprüft; passt es nicht, gibt es einen Hinweis, gespeichert wird trotzdem.
 */
public final class VereinsdatenDialog extends AbstractUnoDialog {

	private static final Logger logger = LogManager.getLogger(VereinsdatenDialog.class);

	private static final int B = 320;
	private static final int H = 236;
	private static final int LBL_X = 8;
	private static final int LBL_W = 80;
	private static final int FELD_X = 92;
	private static final int FELD_W = 220;
	private static final int ZEILE_H = 12;
	private static final int ABSTAND = 16;
	private static final int BTN_W = 70;
	private static final int BTN_H = 14;
	private static final String FILTER_BILDER = "*.png;*.jpg;*.jpeg";

	private static final String TXT_KUERZEL = "txtKuerzel";
	private static final String TXT_ANSPRECHPARTNER = "txtAnsprechpartner";
	private static final String TXT_EMAIL = "txtEmail";
	private static final String TXT_TELEFON = "txtTelefon";
	private static final String TXT_WEBSEITE = "txtWebseite";
	private static final String TXT_STRASSE = "txtStrasse";
	private static final String TXT_PLZ = "txtPlz";
	private static final String TXT_ORT = "txtOrt";
	private static final String LBL_FARBE_VORSCHAU = "lblFarbeVorschau";
	private static final String LBL_LOGO_STATUS = "lblLogoStatus";

	private final VereinDatenRepository repo;
	private final int vereinNr;
	private final String vereinName;

	private @Nullable UnoControlsHelper controls;
	private @Nullable XWindowPeer dialogPeer;
	private @Nullable Integer farbe;
	private Optional<VereinLogo> logo = Optional.empty();
	private boolean logoGeaendert;

	public VereinsdatenDialog(XComponentContext xContext, VereinDatenRepository repo, int vereinNr,
			String vereinName) {
		super(xContext);
		this.repo = repo;
		this.vereinNr = vereinNr;
		this.vereinName = vereinName;
	}

	public void zeigen() throws com.sun.star.uno.Exception {
		erstelleUndAusfuehren();
	}

	@Override
	protected String getTitel() {
		return I18n.get("konfig.verein.daten.titel", vereinName);
	}

	@Override
	protected int getBreite() {
		return B;
	}

	@Override
	protected int getHoehe() {
		return H;
	}

	@Override
	protected void erstelleFelder(XMultiComponentFactory mcf, XMultiServiceFactory xMSF, XNameContainer cont,
			XToolkit xToolkit, XWindowPeer peer, XPropertySet dlgProps, XDialog xDialog)
			throws com.sun.star.uno.Exception {
		UnoControlsHelper c = new UnoControlsHelper(xMSF, cont, Lo.qi(XControlContainer.class, xDialog));
		controls = c;
		dialogPeer = peer;
		VereinDaten daten = ladeDaten();
		farbe = daten.farbe();

		int y = 10;
		y = textZeile(c, TXT_KUERZEL, "konfig.verein.kuerzel", daten.kuerzel(), y);
		y = textZeile(c, TXT_ANSPRECHPARTNER, "konfig.verein.ansprechpartner", daten.ansprechpartner(), y);
		y = textZeile(c, TXT_EMAIL, "konfig.verein.email", daten.email(), y);
		y = textZeile(c, TXT_TELEFON, "konfig.verein.telefon", daten.telefon(), y);
		y = textZeile(c, TXT_WEBSEITE, "konfig.verein.webseite", daten.webseite(), y);
		y = textZeile(c, TXT_STRASSE, "konfig.verein.strasse", daten.strasse(), y);
		y = textZeile(c, TXT_PLZ, "konfig.verein.plz", daten.plz(), y);
		y = textZeile(c, TXT_ORT, "konfig.verein.ort", daten.ort(), y);

		y += 4;
		c.fixedText("lblFarbe", I18n.get("konfig.verein.farbe"), LBL_X, y + 2, LBL_W, ZEILE_H);
		c.fixedText(LBL_FARBE_VORSCHAU, "", FELD_X, y, 40, BTN_H);
		c.button("btnFarbe", I18n.get("konfig.verein.farbe.waehlen"), FELD_X + 46, y, BTN_W, BTN_H);
		c.button("btnFarbeKeine", I18n.get("konfig.verein.farbe.keine"), FELD_X + 46 + BTN_W + 4, y, BTN_W, BTN_H);
		y += ABSTAND + 2;

		c.fixedText("lblLogo", I18n.get("konfig.verein.logo"), LBL_X, y + 2, LBL_W, ZEILE_H);
		c.fixedText(LBL_LOGO_STATUS, "", FELD_X, y + 2, FELD_W, ZEILE_H);
		y += ABSTAND;
		c.button("btnLogo", I18n.get("konfig.verein.logo.waehlen"), FELD_X, y, BTN_W, BTN_H);
		c.button("btnLogoEntfernen", I18n.get("konfig.verein.logo.entfernen"), FELD_X + BTN_W + 4, y, BTN_W,
				BTN_H);

		c.button("btnOk", I18n.get("konfig.verein.ok"), B - 2 * (BTN_W + 6), H - 22, BTN_W, BTN_H,
				(short) PushButtonType.OK_value);
		c.button("btnAbbrechen", I18n.get("konfig.verein.abbrechen"), B - BTN_W - 6, H - 22, BTN_W, BTN_H,
				(short) PushButtonType.CANCEL_value);

		c.registriereActionListener("btnFarbe", this::beimFarbeWaehlen);
		c.registriereActionListener("btnFarbeKeine", () -> zeigeFarbe(null));
		c.registriereActionListener("btnLogo", this::beimLogoWaehlen);
		c.registriereActionListener("btnLogoEntfernen", () -> {
			logo = Optional.empty();
			logoGeaendert = true;
			zeigeLogoStatus();
		});
		zeigeFarbe(farbe);
		zeigeLogoStatus();
	}

	private VereinDaten ladeDaten() {
		try {
			logo = repo.findLogo(vereinNr);
			return repo.findDaten(vereinNr);
		} catch (SpielerDbException e) {
			logger.error("Vereinsdaten laden fehlgeschlagen", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
			return VereinDaten.LEER;
		}
	}

	private static int textZeile(UnoControlsHelper c, String name, String labelKey, String wert, int y)
			throws com.sun.star.uno.Exception {
		c.fixedText(name + "Label", I18n.get(labelKey), LBL_X, y + 2, LBL_W, ZEILE_H);
		c.edit(name, wert, FELD_X, y, FELD_W, ZEILE_H + 2);
		return y + ABSTAND;
	}

	private void beimFarbeWaehlen() {
		OptionalInt gewaehlt = FarbwahlDialog.waehle(xContext, dialogPeer, farbe == null ? -1 : farbe);
		gewaehlt.ifPresent(rgb -> zeigeFarbe(rgb));
	}

	private void zeigeFarbe(@Nullable Integer neueFarbe) {
		farbe = neueFarbe;
		UnoControlsHelper c = controls;
		if (c != null) {
			c.hintergrundFarbe(LBL_FARBE_VORSCHAU, neueFarbe == null ? -1 : neueFarbe);
			c.label(LBL_FARBE_VORSCHAU, neueFarbe == null ? I18n.get("konfig.verein.farbe.ohne") : "");
		}
	}

	private void beimLogoWaehlen() {
		XFilePicker3 auswahl = FilePicker.createWithMode(xContext, TemplateDescription.FILEOPEN_SIMPLE);
		auswahl.setTitle(I18n.get("konfig.verein.logo.waehlen"));
		auswahl.appendFilter(I18n.get("konfig.verein.logo.filter"), FILTER_BILDER);
		if (auswahl.execute() != ExecutableDialogResults.OK || auswahl.getSelectedFiles().length == 0) {
			return;
		}
		Path datei = Path.of(URI.create(auswahl.getSelectedFiles()[0]));
		Path dateiname = datei.getFileName();
		Optional<String> mimeTyp = dateiname == null ? Optional.empty()
				: VereinLogo.mimeTypZuDatei(dateiname.toString());
		try {
			if (mimeTyp.isEmpty() || Files.size(datei) > VereinLogo.MAX_BYTES) {
				zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("konfig.verein.logo.ungueltig"));
				return;
			}
			logo = Optional.of(new VereinLogo(mimeTyp.get(), Files.readAllBytes(datei)));
			logoGeaendert = true;
			zeigeLogoStatus();
		} catch (IOException e) {
			logger.error("Logo-Datei nicht lesbar: {}", datei, e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("konfig.verein.logo.nicht.lesbar", e.getMessage()));
		}
	}

	private void zeigeLogoStatus() {
		UnoControlsHelper c = controls;
		if (c != null) {
			c.label(LBL_LOGO_STATUS, logo.map(l -> I18n.get("konfig.verein.logo.vorhanden",
					l.mimeTyp().equals(VereinLogo.MIME_PNG) ? "PNG" : "JPEG", (l.daten().length + 1023) / 1024))
					.orElse(I18n.get("konfig.verein.logo.keins")));
		}
	}

	@Override
	protected void beiOkGeklickt() throws Exception {
		UnoControlsHelper c = controls;
		if (c == null) {
			return;
		}
		VereinDaten daten = new VereinDaten(c.leseText(TXT_KUERZEL), farbe, c.leseText(TXT_ANSPRECHPARTNER),
				c.leseText(TXT_EMAIL), c.leseText(TXT_TELEFON), c.leseText(TXT_WEBSEITE), c.leseText(TXT_STRASSE),
				c.leseText(TXT_PLZ), c.leseText(TXT_ORT));
		try {
			repo.speichereDaten(vereinNr, daten);
			if (logoGeaendert) {
				if (logo.isPresent()) {
					repo.speichereLogo(vereinNr, logo.get());
				} else {
					repo.loescheLogo(vereinNr);
				}
			}
		} catch (SpielerDbException e) {
			logger.error("Vereinsdaten speichern fehlgeschlagen", e);
			zeigeMeldung(MessageBoxTypeEnum.ERROR_OK, I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
			return;
		}
		List<String> hinweise = new ArrayList<>();
		if (!VereinsdatenPruefung.istEmailPlausibel(daten.email())) {
			hinweise.add(I18n.get("konfig.verein.email.unplausibel", daten.email()));
		}
		if (!VereinsdatenPruefung.istWebseitePlausibel(daten.webseite())) {
			hinweise.add(I18n.get("konfig.verein.webseite.unplausibel", daten.webseite()));
		}
		if (!hinweise.isEmpty()) {
			zeigeMeldung(MessageBoxTypeEnum.WARN_OK, String.join("\n", hinweise));
		}
	}

	private void zeigeMeldung(MessageBoxTypeEnum typ, String text) {
		MessageBox.from(xContext, typ).caption(I18n.get("konfig.mein.verein.titel")).message(text).show();
	}
}
