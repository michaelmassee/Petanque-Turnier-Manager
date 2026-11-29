/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Paarungen ohne gültiges Ergebnis – Grundlage der Rückfrage, bevor die nächste Runde bzw. Phase erstellt
 * wird. UNO-frei, damit die Bewertung ohne LibreOffice testbar ist.
 */
public final class OffeneErgebnisse {

	/** Höchstzahl der in der Meldung einzeln aufgeführten Paarungen. */
	static final int MAX_AUFGEFUEHRT = 10;

	private static final int KEINE_ZAHL = -1;

	/** Warum eine Paarung als offen gilt. */
	public enum Mangel {
		FEHLT("ergebnis.pruefung.mangel.fehlt"), GLEICHSTAND("ergebnis.pruefung.mangel.gleichstand");

		private final String key;

		Mangel(String key) {
			this.key = key;
		}

		String text() {
			return I18n.get(key);
		}
	}

	/**
	 * Eine offene Paarung samt Grund.
	 */
	public record Eintrag(ErgebnisPaarung paarung, Mangel mangel) {
	}

	private final List<Eintrag> eintraege;

	private OffeneErgebnisse(List<Eintrag> eintraege) {
		this.eintraege = List.copyOf(eintraege);
	}

	/**
	 * Bewertet alle Paarungen. Offen ist eine Paarung, wenn ihr Ergebnis fehlt (siehe
	 * {@link ErgebnisEingabe#istEingetragen}) oder unentschieden ist – Pétanque kennt kein Unentschieden.
	 */
	public static OffeneErgebnisse pruefe(Collection<ErgebnisPaarung> paarungen) {
		checkNotNull(paarungen);
		List<Eintrag> offen = new ArrayList<>();
		for (ErgebnisPaarung paarung : paarungen) {
			if (!ErgebnisEingabe.istEingetragen(paarung.ergebnisA(), paarung.ergebnisB())) {
				offen.add(new Eintrag(paarung, Mangel.FEHLT));
			} else if (istGleichstand(paarung)) {
				offen.add(new Eintrag(paarung, Mangel.GLEICHSTAND));
			}
		}
		return new OffeneErgebnisse(offen);
	}

	public boolean sindVollstaendig() {
		return eintraege.isEmpty();
	}

	public List<Eintrag> eintraege() {
		return eintraege;
	}

	/**
	 * Text der Rückfrage: Anzahl, die ersten {@value #MAX_AUFGEFUEHRT} Paarungen und die Frage, ob trotzdem
	 * fortgefahren werden soll.
	 */
	public String meldungstext() {
		StringBuilder liste = new StringBuilder();
		eintraege.stream().limit(MAX_AUFGEFUEHRT).forEach(eintrag -> liste.append(zeile(eintrag)).append('\n'));
		int weitere = eintraege.size() - MAX_AUFGEFUEHRT;
		if (weitere > 0) {
			liste.append(I18n.get("ergebnis.pruefung.weitere", weitere)).append('\n');
		}
		return I18n.get("ergebnis.pruefung.text", eintraege.size(), liste.toString().stripTrailing());
	}

	private static String zeile(Eintrag eintrag) {
		ErgebnisPaarung paarung = eintrag.paarung();
		String mangel = eintrag.mangel().text();
		if (paarung.bezeichnung().isEmpty()) {
			return I18n.get("ergebnis.pruefung.zeile.ohne.bezeichnung", paarung.blatt(), paarung.teamA(),
					paarung.teamB(), mangel);
		}
		return I18n.get("ergebnis.pruefung.zeile", paarung.blatt(), paarung.bezeichnung(), paarung.teamA(),
				paarung.teamB(), mangel);
	}

	private static boolean istGleichstand(ErgebnisPaarung paarung) {
		return paarung.ergebnisA().getIntVal(KEINE_ZAHL) == paarung.ergebnisB().getIntVal(KEINE_ZAHL);
	}
}
