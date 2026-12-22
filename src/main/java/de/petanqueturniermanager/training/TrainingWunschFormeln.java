/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import de.petanqueturniermanager.helper.i18n.I18n;

/**
 * Calc-Formeln des Blatts „Teilnehmer“ für ungültige Wunschgegner, relativ zur ersten Datenzeile: Rotmarkierung und
 * Grund in der Spalte „Hinweis“. Gleiche Regeln wie {@link TrainingWuensche}; geprüft werden nur Anwesende.
 */
final class TrainingWunschFormeln {

	/** Eine Regel: ist {@code bedingung} wahr, gilt der Eintrag nicht und {@code hinweisKey} nennt den Grund. */
	private record Regel(String bedingung, String hinweisKey) {
	}

	private static final String MANNSCHAFT = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT);
	private static final String ANWESEND = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_ANWESEND);
	private static final String FORMATION = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_FORMATION);
	private static final String GEGNER = TrainingTeilnehmerBlatt.zelle(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER);
	private static final String GEGNER_FORMATION = TrainingTeilnehmerBlatt
			.zelle(TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION);

	private TrainingWunschFormeln() {
	}

	/** Wahr, wenn der Wunsch der Zeile nicht berücksichtigt wird oder der Formation widerspricht. */
	static String ungueltigBedingung(int letzteDatenZeile) {
		return "AND(" + hatWunsch() + ";OR("
				+ regeln(letzteDatenZeile).stream().map(Regel::bedingung).collect(Collectors.joining(";")) + "))";
	}

	/** Der Grund in Worten, sonst leerer Text; ohne führendes {@code =}, zum Einsetzen in die Hinweis-Formel. */
	static String hinweisAusdruck(int letzteDatenZeile) {
		StringBuilder formel = new StringBuilder("IF(" + hatWunsch() + ";");
		List<Regel> regeln = regeln(letzteDatenZeile);
		regeln.forEach(regel -> formel.append("IF(").append(regel.bedingung()).append(';')
				.append(textKonstante(I18n.get(regel.hinweisKey()))).append(';'));
		return formel.append("\"\"").append(")".repeat(regeln.size())).append(";\"\")").toString();
	}

	private static String hatWunsch() {
		return "AND(" + ANWESEND + "<>\"\";OR(" + GEGNER + "<>\"\";" + GEGNER_FORMATION + "<>\"\"))";
	}

	private static List<Regel> regeln(int letzteDatenZeile) {
		String gast = textKonstante(TrainingTeilnehmerZeile.gastBezeichnung());
		String mannschaften = bereich(TrainingTeilnehmerBlatt.SPALTE_MANNSCHAFT, letzteDatenZeile);
		String formationen = bereich(TrainingTeilnehmerBlatt.SPALTE_FORMATION, letzteDatenZeile);
		String gegner = bereich(TrainingTeilnehmerBlatt.SPALTE_WUNSCHGEGNER, letzteDatenZeile);
		String gegnerFormationen = bereich(TrainingTeilnehmerBlatt.SPALTE_GEGNER_FORMATION, letzteDatenZeile);
		String anwesende = bereich(TrainingTeilnehmerBlatt.SPALTE_ANWESEND, letzteDatenZeile);

		List<Regel> regeln = new ArrayList<>();
		regeln.add(new Regel(FORMATION + "=\"\"", "training.hinweis.wunsch.ohne.formation"));
		regeln.add(new Regel(GEGNER + "=\"\"", "training.hinweis.wunsch.ohne.mannschaft"));
		regeln.add(new Regel("AND(" + GEGNER_FORMATION + "<>\"\";" + GEGNER_FORMATION + "=" + FORMATION + ";OR("
				+ GEGNER + "=" + MANNSCHAFT + ";AND(" + MANNSCHAFT + "=\"\";" + GEGNER + "=" + gast + ")))",
				"training.hinweis.wunsch.eigene.formation"));
		// Leere Mannschaft = Gast. Summen und Produkte statt AND/OR, weil je Zeile des Bereichs geprüft wird.
		regeln.add(new Regel("AND(" + GEGNER_FORMATION + "<>\"\";SUMPRODUCT(((" + mannschaften + "=" + GEGNER + ")+("
				+ mannschaften + "=\"\")*(" + GEGNER + "=" + gast + "))*(" + formationen + "=" + GEGNER_FORMATION
				+ "))=0)", "training.hinweis.wunsch.formation.unbekannt"));
		regeln.add(new Regel("SUMPRODUCT((" + anwesende + "<>\"\")*(" + mannschaften + "=" + MANNSCHAFT + ")*("
				+ formationen + "=" + FORMATION + ")*(" + gegner + "<>\"\")*(((" + gegner + "<>" + GEGNER + ")+("
				+ gegnerFormationen + "<>" + GEGNER_FORMATION + "))>0))>0", "training.hinweis.wunsch.verschieden"));
		return regeln;
	}

	private static String bereich(int spalte, int letzteDatenZeile) {
		return TrainingTeilnehmerBlatt.spaltenBereich(spalte, letzteDatenZeile);
	}

	private static String textKonstante(String text) {
		return "\"" + text.replace("\"", "\"\"") + "\"";
	}
}
