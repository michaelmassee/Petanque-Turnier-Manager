/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.algorithmen.common;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.Collections;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.IntStream;

/**
 * Die auf dem Gelände vorhandenen Bahnen: {@code 1..anzahlBahnen} ohne die gesperrten Bahnen.
 * <p>
 * {@code anzahlBahnen == 0} bedeutet „kein Bahnvorrat konfiguriert“: Die Bahnen werden dann fortlaufend ab 1
 * vergeben, gesperrte Bahnen werden dabei übersprungen (siehe {@link BahnVerteiler}). Mit Vorrat spielen gesperrte
 * Bahnen oberhalb von {@code anzahlBahnen} keine Rolle.
 *
 * @param anzahlBahnen    Anzahl vorhandener Bahnen, 0 = kein Vorrat
 * @param gesperrteBahnen Bahnen, die nie belegt werden
 */
public record BahnVorrat(int anzahlBahnen, SortedSet<Integer> gesperrteBahnen) {

	/** Kein Bahnvorrat und keine gesperrten Bahnen: Vergabe lückenlos ab 1. */
	public static final BahnVorrat OHNE = new BahnVorrat(0, Collections.emptySortedSet());

	public BahnVorrat {
		checkArgument(anzahlBahnen >= 0, "anzahlBahnen darf nicht negativ sein");
		gesperrteBahnen = Collections.unmodifiableSortedSet(new TreeSet<>(gesperrteBahnen));
	}

	/**
	 * @param anzahlBahnen Anzahl vorhandener Bahnen, Werte &lt;= 0 bedeuten „kein Vorrat“
	 * @param sperrliste   gesperrte Bahnen in Bereichssyntax, siehe {@link BahnSperrliste#parse(String)}
	 * @throws BahnSperrlisteException wenn die Sperrliste nicht lesbar ist
	 */
	public static BahnVorrat von(int anzahlBahnen, String sperrliste) {
		return new BahnVorrat(Math.max(0, anzahlBahnen), BahnSperrliste.parse(sperrliste));
	}

	/** @return {@code true}, wenn ein Bahnvorrat konfiguriert ist */
	public boolean istAktiv() {
		return anzahlBahnen > 0;
	}

	/** @return freie Bahnen aufsteigend; leer, wenn kein Vorrat konfiguriert ist */
	public List<Integer> freieBahnen() {
		return IntStream.rangeClosed(1, anzahlBahnen).filter(bahn -> !gesperrteBahnen.contains(bahn)).boxed()
				.toList();
	}

	/** @return Anzahl freier Bahnen; 0, wenn kein Vorrat konfiguriert ist */
	public int anzahlFreieBahnen() {
		return freieBahnen().size();
	}
}
