/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.sql.SQLException;
import java.util.Locale;

/**
 * Erkennt die Constraint-Verletzungen der Spieler-DB an der SQLite-Fehlermeldung. SQLite liefert dafür keinen
 * eigenen SQL-State je Constraint, nur den Text ({@code "[SQLITE_CONSTRAINT_UNIQUE] … UNIQUE constraint failed"}).
 */
final class SqliteFehler {

    private SqliteFehler() {
    }

    /** UNIQUE-Verletzung; generischer 23xxx-State als Rückfallebene für andere Treiber. */
    static boolean istUniqueVerletzung(SQLException e) {
        String msg = kleingeschrieben(e);
        if (msg.contains("unique constraint failed") || msg.contains("sqlite_constraint_unique")) {
            return true;
        }
        String state = e.getSQLState();
        return state != null && state.startsWith("23");
    }

    /** Fremdschlüssel-Verletzung, z. B. Löschen eines noch verwendeten Vereins (RESTRICT). */
    static boolean istFkVerletzung(SQLException e) {
        String msg = kleingeschrieben(e);
        if (msg.contains("foreign key constraint failed") || msg.contains("sqlite_constraint_foreignkey")) {
            return true;
        }
        String state = e.getSQLState();
        return state != null && state.startsWith("23") && (msg.contains("foreign") || msg.contains("integrity"));
    }

    /** Ablehnung durch den Trigger „Mannschaft nur aus dem eigenen Verein“. */
    static boolean istMannschaftAusFremdemVerein(SQLException e) {
        String raw = e.getMessage();
        return raw != null && raw.contains(SpielerDbConnection.FEHLER_MANNSCHAFT_FREMDER_VEREIN);
    }

    private static String kleingeschrieben(SQLException e) {
        String raw = e.getMessage();
        return raw == null ? "" : raw.toLowerCase(Locale.ROOT);
    }
}
