/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import org.jspecify.annotations.Nullable;

/**
 * Stammdaten einer Vereinsmannschaft (z. B. „Überherrn 1“). Jede Mannschaft gehört zu genau einem Verein; der Name
 * ist innerhalb des Vereins eindeutig. {@code nr} ist {@code null} für noch nicht persistierte Datensätze.
 */
public record VereinsmannschaftDatensatz(@Nullable Integer nr, int vereinNr, String name) {
}
