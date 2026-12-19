/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb.ui;

import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.spielerdb.MeinVerein;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsName;

/**
 * Feld „Mein Verein“ der Optionsseite „Plugin Konfiguration“: Auswahl der Vereine aus der Spieler-DB und Speichern.
 * Beim Speichern wird der Name bereinigt; gibt es den Verein schon, gilt dessen Schreibweise, sonst wird er nach
 * einem Hinweis angelegt. Gespeichert wird der Name immer, auch wenn die Spieler-DB nicht erreichbar ist.
 */
public final class MeinVereinEinstellung {

	private static final Logger logger = LogManager.getLogger(MeinVereinEinstellung.class);

	private MeinVereinEinstellung() {
	}

	/** Die Vereine der Spieler-DB für die Auswahl; leer, wenn die DB nicht erreichbar ist (freie Eingabe). */
	public static List<VereinDatensatz> vereine() {
		try {
			return new VereinRepository(SpielerDbConnection.getInstance()).findAll();
		} catch (SpielerDbException | RuntimeException e) {
			logger.warn("Vereine für „Mein Verein“ konnten nicht geladen werden", e);
			return List.of();
		}
	}

	/**
	 * Bereinigt {@code eingabe}, gleicht mit der Spieler-DB ab (legt notfalls an) und speichert den Namen.
	 *
	 * @return der Verein aus der DB; leer bei leerem Namen oder wenn die DB nicht erreichbar ist
	 */
	public static Optional<VereinDatensatz> speichere(XComponentContext xContext, String eingabe) {
		String bereinigt = VereinsName.bereinige(eingabe);
		Optional<VereinDatensatz> verein = Optional.empty();
		if (!bereinigt.isEmpty()) {
			try {
				verein = Optional.of(abgleichen(xContext, new VereinRepository(SpielerDbConnection.getInstance()),
						eingabe, bereinigt));
			} catch (SpielerDbException | RuntimeException e) {
				logger.error("Mein Verein „{}“ konnte nicht mit der Spieler-DB abgeglichen werden", bereinigt, e);
				MessageBox.from(xContext, MessageBoxTypeEnum.ERROR_OK).caption(I18n.get("konfig.mein.verein.titel"))
						.message(I18n.get("konfig.mein.verein.fehler.db", bereinigt, e.getMessage())).show();
			}
		}
		GlobalProperties.get().setMeinVerein(verein.map(VereinDatensatz::name).orElse(bereinigt));
		return verein;
	}

	/**
	 * Sucht mit der unbereinigten Eingabe, damit ein in der DB so geschriebener Verein (z. B. „Boule-Club: West“)
	 * nicht mit einem anderen verwechselt wird, dessen Name nur die bereinigte Form ist („Boule-Club West“).
	 */
	private static VereinDatensatz abgleichen(XComponentContext xContext, VereinRepository repo, String eingabe,
			String bereinigt) throws SpielerDbException {
		Optional<VereinDatensatz> vorhanden = MeinVerein.finde(repo, eingabe);
		if (vorhanden.isPresent()) {
			return vorhanden.get();
		}
		MessageBox.from(xContext, MessageBoxTypeEnum.INFO_OK).caption(I18n.get("konfig.mein.verein.titel"))
				.message(I18n.get("konfig.mein.verein.wird.angelegt", bereinigt)).show();
		return MeinVerein.stelleSicher(repo, bereinigt).orElseThrow().verein();
	}
}
