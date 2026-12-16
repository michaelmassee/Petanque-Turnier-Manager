/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Die Mannschaften des Blatts „Mannschaften“ zusammen mit den Stammspielern. Eine Mannschaft wird zuerst über ihre
 * UUID gefunden, sonst über den Namen (ohne Groß-/Kleinschreibung und Randleerzeichen).
 */
final class TrainingMannschaften {

	private final List<TrainingMannschaft> mannschaften;
	private final List<TrainingStammspieler> stammspieler;

	TrainingMannschaften(List<TrainingMannschaft> mannschaften, List<TrainingStammspieler> stammspieler) {
		this.mannschaften = List.copyOf(mannschaften);
		this.stammspieler = List.copyOf(stammspieler);
	}

	boolean istLeer() {
		return mannschaften.isEmpty();
	}

	List<TrainingMannschaft> mannschaften() {
		return mannschaften;
	}

	/**
	 * @param uuid UUID aus der Spielführer-Datei, leer wenn sie keine trägt
	 * @param name Mannschaftsname aus der Spielführer-Datei
	 */
	Optional<TrainingMannschaft> finde(String uuid, String name) {
		String gesuchteUuid = uuid.strip().toLowerCase(Locale.ROOT);
		Optional<TrainingMannschaft> ueberUuid = gesuchteUuid.isEmpty() ? Optional.empty()
				: mannschaften.stream().filter(m -> m.uuid().equalsIgnoreCase(gesuchteUuid)).findFirst();
		return ueberUuid.or(() -> mannschaften.stream().filter(m -> TrainingStammspieler.namensSchluessel(m.name())
				.equals(TrainingStammspieler.namensSchluessel(name))).findFirst());
	}

	List<String> spielerVon(TrainingMannschaft mannschaft) {
		return stammspieler.stream().filter(s -> s.gehoertZu(mannschaft.name())).map(TrainingStammspieler::name)
				.toList();
	}
}
