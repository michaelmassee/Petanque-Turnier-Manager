package de.petanqueturniermanager.konfigdialog.properties.element;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Rectangle;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;

import com.sun.star.awt.PosSize;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlModel;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;
import com.sun.star.lang.XComponent;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.helper.Lo;

/**
 * Regressionstest für das gemeinsame Layout von {@link TextAreaDialog}: Die Beschriftung muss
 * oberhalb des Textfelds über die volle Dialogbreite stehen. Andernfalls werden längere
 * Property-Namen links abgeschnitten oder überdecken nachfolgende Controls.
 * <p>
 * Dieser Test baut den echten Dialog auf ({@link TextAreaDialog#baueDialog()}, ohne den
 * blockierenden {@code execute()}) und prüft generisch, dass sich keine zwei Controls im Dialog
 * überlappen.
 */
public class TextAreaDialogLayoutUITest extends BaseCalcUITest {

	/** Zulässige Abweichung in Pixeln durch die Umrechnung zwischen Pixeln und Dialogeinheiten. */
	private static final int RUNDUNG = 6;
	private static final Duration WARTEZEIT = Duration.ofSeconds(5);

	@Test
	void keineZweiControlsUeberlappenSichImKopfFusszeilenTextEditor() throws Exception {
		TextAreaDialog textAreaDialog = new TextAreaDialog(wkingSpreadsheet);
		textAreaDialog.initTextArea("Testfeld", "Testfeld", "Seite {SEITE} von {SEITEN}", true);

		TextAreaDialog.DialogAufbau aufbau = textAreaDialog.baueDialog();
		try {
			List<Rectangle> rechtecke = new ArrayList<>();
			Rectangle labelRechteck = null;
			Rectangle textRechteck = null;
			for (XControl control : aufbau.xControlCont().getControls()) {
				XControlModel model = control.getModel();
				XPropertySet props = Lo.qi(XPropertySet.class, model);
				int x = (Integer) props.getPropertyValue("PositionX");
				int y = (Integer) props.getPropertyValue("PositionY");
				int w = (Integer) props.getPropertyValue("Width");
				int h = (Integer) props.getPropertyValue("Height");
				Rectangle rechteck = new Rectangle(x, y, w, h);
				rechtecke.add(rechteck);
				String name = (String) props.getPropertyValue("Name");
				if (name.startsWith("UILabel")) {
					labelRechteck = rechteck;
				}
				if (name.startsWith("UITextArea")) {
					textRechteck = rechteck;
				}
			}

			assertThat(rechtecke).as("Dialog muss mindestens Label, Textfeld, 6 Platzhalter- und 2 Aktions-Buttons enthalten")
					.hasSizeGreaterThanOrEqualTo(9);
			assertThat(labelRechteck).as("Beschriftung muss vorhanden sein").isNotNull();
			assertThat(textRechteck).as("Textfeld muss vorhanden sein").isNotNull();
			assertThat(labelRechteck.x).isEqualTo(textRechteck.x);
			assertThat(labelRechteck.width).isEqualTo(textRechteck.width);
			assertThat(labelRechteck.y + labelRechteck.height).isLessThanOrEqualTo(textRechteck.y);

			for (int i = 0; i < rechtecke.size(); i++) {
				for (int j = i + 1; j < rechtecke.size(); j++) {
					Rectangle a = rechtecke.get(i);
					Rectangle b = rechtecke.get(j);
					assertThat(a.intersects(b))
							.as("Controls %s und %s dürfen sich nicht überlappen (sonst blockiert eines Klicks auf das andere)", a, b)
							.isFalse();
				}
			}
		} finally {
			Lo.qi(XComponent.class, aufbau.dialog()).dispose();
		}
	}

	/** Beim Vergrößern wachsen Textfeld und Platzhalter-Zeile mit, die Aktions-Buttons bleiben unten rechts. */
	@Test
	void controlsFolgenDerDialoggroesse() throws Exception {
		TextAreaDialog textAreaDialog = new TextAreaDialog(wkingSpreadsheet);
		textAreaDialog.initTextArea("Testfeld", "Testfeld", "", true);
		TextAreaDialog.DialogAufbau aufbau = textAreaDialog.baueDialog();
		try {
			XWindow fenster = Lo.qi(XWindow.class, aufbau.dialog());
			Rectangle dialogVorher = rechteck(fenster);
			Map<String, Rectangle> vorher = controlRechtecke(aufbau);

			fenster.setPosSize(0, 0, dialogVorher.width + 300, dialogVorher.height + 200, PosSize.SIZE);
			warteBis(() -> controlRechtecke(aufbau).get("cancelBtn_FieldName").x > vorher.get("cancelBtn_FieldName").x + 250
					&& controlRechtecke(aufbau).get("cancelBtn_FieldName").y > vorher.get("cancelBtn_FieldName").y + 150);
			Map<String, Rectangle> gross = controlRechtecke(aufbau);

			assertZuwachs(gross.get("UILabel").width, vorher.get("UILabel").width, 300);
			assertZuwachs(gross.get("UITextArea").width, vorher.get("UITextArea").width, 300);
			assertZuwachs(gross.get("UITextArea").height, vorher.get("UITextArea").height, 200);
			for (String button : List.of("okBtn_FieldName", "cancelBtn_FieldName")) {
				assertZuwachs(gross.get(button).x, vorher.get(button).x, 300);
				assertZuwachs(gross.get(button).y, vorher.get(button).y, 200);
				assertThat(gross.get(button).getSize()).isEqualTo(vorher.get(button).getSize());
			}
			assertZuwachs(gross.get("platzhalterBtn_SEITE").y, vorher.get("platzhalterBtn_SEITE").y, 200);
			assertThat(gross.get("platzhalterBtn_SEITE").width).isGreaterThan(vorher.get("platzhalterBtn_SEITE").width);

			// Kleiner als beim Öffnen geht nicht: Sonst wären die Buttons nicht mehr erreichbar.
			fenster.setPosSize(0, 0, dialogVorher.width / 2, dialogVorher.height / 2, PosSize.SIZE);
			warteBis(() -> rechteck(fenster).width >= dialogVorher.width - RUNDUNG
					&& rechteck(fenster).height >= dialogVorher.height - RUNDUNG);
			assertZuwachs(rechteck(fenster).width, dialogVorher.width, 0);
			assertZuwachs(rechteck(fenster).height, dialogVorher.height, 0);
			warteBis(() -> controlRechtecke(aufbau).get("UITextArea").width <= vorher.get("UITextArea").width + RUNDUNG);
			assertZuwachs(controlRechtecke(aufbau).get("UITextArea").width, vorher.get("UITextArea").width, 0);
		} finally {
			Lo.qi(XComponent.class, aufbau.dialog()).dispose();
		}
	}

	private static void assertZuwachs(int neu, int alt, int erwartet) {
		assertThat(neu - alt).isBetween(erwartet - RUNDUNG, erwartet + RUNDUNG);
	}

	/** Pixelmaße der sichtbaren Controls; die laufende Nummer von Beschriftung und Textfeld entfällt. */
	private static Map<String, Rectangle> controlRechtecke(TextAreaDialog.DialogAufbau aufbau) {
		Map<String, Rectangle> rechtecke = new HashMap<>();
		for (XControl control : aufbau.xControlCont().getControls()) {
			try {
				String name = (String) Lo.qi(XPropertySet.class, control.getModel()).getPropertyValue("Name");
				rechtecke.put(name.replaceFirst("^(UILabel|UITextArea)\\d+$", "$1"),
						rechteck(Lo.qi(XWindow.class, control)));
			} catch (com.sun.star.uno.Exception e) {
				throw new IllegalStateException(e);
			}
		}
		return rechtecke;
	}

	private static Rectangle rechteck(XWindow fenster) {
		com.sun.star.awt.Rectangle groesse = fenster.getPosSize();
		return new Rectangle(groesse.X, groesse.Y, groesse.Width, groesse.Height);
	}

	/** Das Layout läuft verzögert auf dem LO-Main-Thread; nach Ablauf entscheidet die folgende Prüfung. */
	private static void warteBis(BooleanSupplier bedingung) throws InterruptedException {
		long ende = System.nanoTime() + WARTEZEIT.toNanos();
		while (!bedingung.getAsBoolean() && System.nanoTime() < ende) {
			Thread.sleep(50);
		}
	}
}
