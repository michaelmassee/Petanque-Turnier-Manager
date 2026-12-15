/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.comp.kompatibilitaet;

import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.frame.InfobarType;
import com.sun.star.sheet.XSpreadsheetDocument;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.ProtocolHandler;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.adapter.IGlobalEventListener;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Infoleiste;
import de.petanqueturniermanager.helper.Infoleiste.Inhalt;
import de.petanqueturniermanager.helper.Infoleiste.Knopf;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Weist beim Öffnen eines Turnier-Dokuments per Infoleiste darauf hin, wenn es nicht zur installierten Plugin-Version
 * passt ({@link DokumentKompatibilitaet}). Das Dokument öffnet normal; die Leiste bleibt stehen, solange es offen ist.
 * Wer trotzdem eine Turnierfunktion startet, erfährt den Grund aus deren Fehlermeldung.
 */
public final class DokumentKompatibilitaetsHinweis implements IGlobalEventListener {

	static final String ID = "DokumentKompatibilitaet";

	private static final Logger logger = LogManager.getLogger(DokumentKompatibilitaetsHinweis.class);

	private final XComponentContext context;

	public DokumentKompatibilitaetsHinweis(XComponentContext context) {
		this.context = context;
	}

	@Override
	public void onLoad(Object source) {
		XSpreadsheetDocument xDoc = Lo.qi(XSpreadsheetDocument.class, source);
		if (xDoc == null || new DocumentPropertiesHelper(xDoc).getTurnierSystemAusDocument() == TurnierSystem.KEIN) {
			return;
		}
		DokumentKompatibilitaet.Ergebnis ergebnis = DokumentKompatibilitaet.pruefe(new WorkingSpreadsheet(context, xDoc));
		inhalt(ergebnis).ifPresent(inhalt -> {
			logger.warn("Turnier-Dokument nicht kompatibel: {}", ergebnis);
			// Nach dem Lade-Event anzeigen, wenn die Ansicht des Dokuments steht.
			LoMainThread.post(context, new Anzeige(xDoc, inhalt)::zeigen);
		});
	}

	/** Was die Infoleiste zeigt; leer, wenn das Dokument passt oder still migriert wird. */
	static Optional<Inhalt> inhalt(DokumentKompatibilitaet.Ergebnis ergebnis) {
		String titel = I18n.get("dokument.kompatibilitaet.titel");
		String dokumentVersion = ergebnis.dokumentVersion().orElse(I18n.get("version.unbekannt"));
		String pluginVersion = ergebnis.pluginVersion().orElse(I18n.get("version.unbekannt"));
		return switch (ergebnis.status()) {
		case ZU_ALT -> Optional.of(new Inhalt(titel, I18n.get("dokument.kompatibilitaet.zu_alt", dokumentVersion,
				ergebnis.grenzVersion().orElse("")), InfobarType.DANGER));
		case NEUER_ALS_PLUGIN -> Optional.of(new Inhalt(titel, I18n.get("dokument.kompatibilitaet.neuer_als_plugin",
				dokumentVersion, pluginVersion), InfobarType.WARNING,
				List.of(new Knopf(I18n.get("dokument.kompatibilitaet.knopf.aktualisieren"),
						ProtocolHandler.PROTOCOL + ProtocolHandler.CMD_DIREKT_AKTUALISIEREN))));
		case KOMPATIBEL, MIGRATION_NOETIG -> Optional.empty();
		};
	}

	/** Nur auf dem Main-Thread. */
	private record Anzeige(XSpreadsheetDocument xDoc, Inhalt inhalt) {
		void zeigen() {
			Infoleiste.aktualisiere(xDoc, ID, Optional.of(inhalt), null);
		}
	}
}
