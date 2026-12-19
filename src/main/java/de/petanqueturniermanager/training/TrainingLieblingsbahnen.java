/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SortedSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import de.petanqueturniermanager.algorithmen.common.BahnSperrliste;
import de.petanqueturniermanager.algorithmen.common.BahnSperrlisteException;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;

/**
 * Lieblingsbahnen der Vereinsmannschaften des Trainingstags, beim Auslosen frisch aus der Spieler-DB (sie ist Master).
 * Verein ist der beim Start gemerkte. Ist die DB nicht erreichbar oder ein Eintrag nicht lesbar, wird ohne die
 * betroffenen Lieblingsbahnen ausgelost.
 */
final class TrainingLieblingsbahnen {

	private static final Logger logger = LogManager.getLogger(TrainingLieblingsbahnen.class);

	private TrainingLieblingsbahnen() {
	}

	/** @return Bahnen je Mannschaftsname; leer ohne gemerkten Verein oder ohne Einträge */
	static Map<String, SortedSet<Integer>> ausDb(WorkingSpreadsheet ws) {
		int vereinNr = new DocumentPropertiesHelper(ws).getIntProperty(TrainingTagVorbereiten.PROPERTY_VEREIN, 0);
		if (vereinNr == 0) {
			return Map.of();
		}
		try {
			Map<String, String> texte = new VereinsmannschaftRepository(SpielerDbConnection.getInstance())
					.findLieblingsbahnenDesVereins(vereinNr);
			Map<String, SortedSet<Integer>> bahnen = new LinkedHashMap<>();
			texte.forEach((mannschaft, text) -> {
				try {
					bahnen.put(mannschaft, BahnSperrliste.parse(text));
				} catch (BahnSperrlisteException e) {
					logger.warn("Lieblingsbahnen „{}“ der Mannschaft „{}“ nicht lesbar – übergangen", text, mannschaft,
							e);
				}
			});
			return bahnen;
		} catch (SpielerDbException | RuntimeException e) {
			logger.warn("Lieblingsbahnen nicht lesbar – Auslosung ohne Lieblingsbahnen", e);
			return Map.of();
		}
	}
}
