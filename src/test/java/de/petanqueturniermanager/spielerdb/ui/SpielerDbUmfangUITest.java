/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.star.awt.XCheckBox;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XControlContainer;
import com.sun.star.awt.XLayoutConstrains;
import com.sun.star.awt.XListBox;
import com.sun.star.awt.XWindow;
import com.sun.star.beans.XPropertySet;

import de.petanqueturniermanager.BaseCalcUITest;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog;
import de.petanqueturniermanager.konfigdialog.AbstractUnoDialog.DialogAufbau;
import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbDateiFormat;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.export.SpielerDbExportLoader;

/** Häkchen „Umfang“ im Export- und Importdialog der Spieler-DB. */
class SpielerDbUmfangUITest extends BaseCalcUITest {

	private static final List<String> HAEKCHEN = List.of("cbSpieler", "cbVereine", "cbVereinsdaten", "cbLabels");

	private SpielerDbConnection db;

	@BeforeEach
	void oeffneDatenbank() throws Exception {
		db = SpielerDbConnection.fuerJdbcUrl("jdbc:sqlite::memory:");
	}

	@AfterEach
	void schliesseDatenbank() throws Exception {
		db.close();
		I18n.initFuerTest(Locale.GERMAN);
	}

	@Test
	void vereinsdatenSindNurMitVereinenUndNurBeiJsonUndCalcWaehlbar() throws Exception {
		for (AbstractUnoDialog dialog : dialoge()) {
			DialogAufbau aufbau = dialog.baueDialog();
			try {
				assertThat(aktive(aufbau)).as("CSV").containsExactly("cbSpieler");
				for (SpielerDbDateiFormat format : List.of(SpielerDbDateiFormat.JSON, SpielerDbDateiFormat.CALC)) {
					waehleFormat(aufbau, format);
					assertThat(aktive(aufbau)).as("%s", format).containsExactlyElementsOf(HAEKCHEN);
					setzeVereine(aufbau, false);
					assertThat(aktive(aufbau)).as("%s ohne Vereine", format).containsExactly("cbSpieler", "cbVereine",
							"cbLabels");
					setzeVereine(aufbau, true);
				}
				waehleFormat(aufbau, SpielerDbDateiFormat.SQLITE_BACKUP);
				assertThat(aktive(aufbau)).as("SQLite").isEmpty();
			} finally {
				aufbau.dialog().dispose();
			}
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "de", "en", "fr", "nl", "es" })
	void beschriftungenPassenInAllenSprachen(String sprache) throws Exception {
		I18n.initFuerTest(Locale.forLanguageTag(sprache));
		for (AbstractUnoDialog dialog : dialoge()) {
			DialogAufbau aufbau = dialog.baueDialog();
			try {
				for (String name : HAEKCHEN) {
					XControl control = control(aufbau, name);
					int benoetigt = Lo.qi(XLayoutConstrains.class, control).getPreferredSize().Width;
					assertThat(Lo.qi(XWindow.class, control).getPosSize().Width).as("%s in %s", name, sprache)
							.isGreaterThanOrEqualTo(benoetigt);
				}
			} finally {
				aufbau.dialog().dispose();
			}
		}
	}

	private List<AbstractUnoDialog> dialoge() {
		var loader = new SpielerDbExportLoader(new SpielerRepository(db), new VereinRepository(db),
				new LabelRepository(db), new VereinsmannschaftRepository(db), new VereinDatenRepository(db));
		return List.of(new SpielerDbExportDialog(starter.getxComponentContext(), loader, db),
				new SpielerDbImportDialog(starter.getxComponentContext(), db));
	}

	private static XControl control(DialogAufbau aufbau, String name) {
		return Lo.qi(XControlContainer.class, aufbau.control()).getControl(name);
	}

	private static List<String> aktive(DialogAufbau aufbau) throws Exception {
		List<String> aktive = new ArrayList<>();
		for (String name : HAEKCHEN) {
			XPropertySet model = Lo.qi(XPropertySet.class, control(aufbau, name).getModel());
			if (Boolean.TRUE.equals(model.getPropertyValue("Enabled"))) {
				aktive.add(name);
			}
		}
		return aktive;
	}

	private static void waehleFormat(DialogAufbau aufbau, SpielerDbDateiFormat format) {
		Lo.qi(XListBox.class, control(aufbau, "cmbFormat")).selectItemPos((short) format.ordinal(), true);
	}

	/** Über den Peer wie ein Klick des Anwenders: {@code setState} am Control löst kein Ereignis aus. */
	private static void setzeVereine(DialogAufbau aufbau, boolean angekreuzt) {
		Lo.qi(XCheckBox.class, control(aufbau, "cbVereine").getPeer()).setState((short) (angekreuzt ? 1 : 0));
	}
}
