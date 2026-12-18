/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * CRUD für {@link VereinsmannschaftDatensatz}. Namen werden getrimmt gespeichert und sind je Verein ohne Beachtung
 * der Groß-/Kleinschreibung eindeutig. Die Spieler-Zuordnung selbst schreibt {@link SpielerRepository} mit dem
 * Spieler zusammen.
 */
public final class VereinsmannschaftRepository {

    private static final String SELECT = "SELECT NR, VEREIN_NR, NAME FROM VEREINSMANNSCHAFT ";

    private final Connection connection;

    public VereinsmannschaftRepository(SpielerDbConnection conn) {
        this.connection = conn.getConnection();
    }

    /** Alle Mannschaften, sortiert nach Vereinsname und Mannschaftsname. */
    public List<VereinsmannschaftDatensatz> findAll() throws SpielerDbException {
        String sql = "SELECT m.NR, m.VEREIN_NR, m.NAME FROM VEREINSMANNSCHAFT m "
                + "JOIN VEREIN v ON v.NR = m.VEREIN_NR "
                + "ORDER BY JAVA_LOWER(v.NAME), JAVA_LOWER(m.NAME)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            return mapList(ps);
        } catch (SQLException e) {
            throw new SpielerDbException("Vereinsmannschaften laden fehlgeschlagen", e);
        }
    }

    /** Mannschaften eines Vereins, sortiert nach Name. */
    public List<VereinsmannschaftDatensatz> findByVerein(int vereinNr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(
                SELECT + "WHERE VEREIN_NR = ? ORDER BY JAVA_LOWER(NAME)")) {
            ps.setInt(1, vereinNr);
            return mapList(ps);
        } catch (SQLException e) {
            throw new SpielerDbException("Vereinsmannschaften laden fehlgeschlagen: vereinNr=" + vereinNr, e);
        }
    }

    public Optional<VereinsmannschaftDatensatz> findById(int nr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + "WHERE NR = ?")) {
            ps.setInt(1, nr);
            return mapList(ps).stream().findFirst();
        } catch (SQLException e) {
            throw new SpielerDbException("Vereinsmannschaft-Lookup fehlgeschlagen: nr=" + nr, e);
        }
    }

    /**
     * Legt eine Mannschaft an. Wirft {@link DuplikatException}, wenn der Verein schon eine Mannschaft dieses Namens
     * hat.
     */
    public VereinsmannschaftDatensatz insert(int vereinNr, String name) throws SpielerDbException {
        String norm = pflichtName(name);
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO VEREINSMANNSCHAFT (VEREIN_NR, NAME) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, vereinNr);
            ps.setString(2, norm);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return new VereinsmannschaftDatensatz(keys.getInt(1), vereinNr, norm);
                }
                throw new SpielerDbException("Insert lieferte keinen Schlüssel");
            }
        } catch (SQLException e) {
            if (SqliteFehler.istFkVerletzung(e)) {
                throw new SpielerDbException("Verein nicht gefunden: nr=" + vereinNr, e);
            }
            if (SqliteFehler.istUniqueVerletzung(e)) {
                throw new DuplikatException("Mannschaft existiert bereits: " + norm, e);
            }
            throw new SpielerDbException("Vereinsmannschaft-Insert fehlgeschlagen: " + norm, e);
        }
    }

    /** Benennt eine Mannschaft um; der Verein bleibt. */
    public void update(int nr, String neuerName) throws SpielerDbException {
        String norm = pflichtName(neuerName);
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE VEREINSMANNSCHAFT SET NAME = ? WHERE NR = ?")) {
            ps.setString(1, norm);
            ps.setInt(2, nr);
            if (ps.executeUpdate() == 0) {
                throw new SpielerDbException("Vereinsmannschaft nicht gefunden: nr=" + nr);
            }
        } catch (SQLException e) {
            if (SqliteFehler.istUniqueVerletzung(e)) {
                throw new DuplikatException("Mannschaft existiert bereits: " + norm, e);
            }
            throw new SpielerDbException("Vereinsmannschaft-Update fehlgeschlagen: nr=" + nr, e);
        }
    }

    /** Löscht eine Mannschaft; die Zuordnungen ihrer Spieler entfallen (CASCADE), die Spieler bleiben. */
    public void delete(int nr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM VEREINSMANNSCHAFT WHERE NR = ?")) {
            ps.setInt(1, nr);
            if (ps.executeUpdate() == 0) {
                throw new SpielerDbException("Vereinsmannschaft nicht gefunden: nr=" + nr);
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Vereinsmannschaft-Delete fehlgeschlagen: nr=" + nr, e);
        }
    }

    /** Anzahl Spieler, die dieser Mannschaft zugeordnet sind. */
    public int countSpieler(int nr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM SPIELER_MANNSCHAFT WHERE MANNSCHAFT_NR = ?")) {
            ps.setInt(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Spieler-Count fehlgeschlagen: mannschaftNr=" + nr, e);
        }
    }

    /**
     * Die beim Training-Start vorausgewählten Mannschaften des Vereins; leer, wenn für ihn nichts vorgegeben ist
     * (dann gelten alle).
     */
    public Set<Integer> findVorauswahl(int vereinNr) throws SpielerDbException {
        return leseNummern("SELECT v.MANNSCHAFT_NR FROM VEREINSMANNSCHAFT_VORAUSWAHL v "
                + "JOIN VEREINSMANNSCHAFT m ON m.NR = v.MANNSCHAFT_NR WHERE m.VEREIN_NR = ?", vereinNr);
    }

    /** Alle vorausgewählten Mannschaften aller Vereine, für den Export. */
    public Set<Integer> findAlleVorausgewaehlt() throws SpielerDbException {
        return leseNummern("SELECT MANNSCHAFT_NR FROM VEREINSMANNSCHAFT_VORAUSWAHL", null);
    }

    /**
     * Ersetzt die Vorauswahl des Vereins. Mannschaften anderer Vereine in {@code mannschaftNrs} werden übergangen.
     */
    public void setzeVorauswahl(int vereinNr, Set<Integer> mannschaftNrs) throws SpielerDbException {
        try (PreparedStatement loeschen = connection.prepareStatement("DELETE FROM VEREINSMANNSCHAFT_VORAUSWAHL "
                + "WHERE MANNSCHAFT_NR IN (SELECT NR FROM VEREINSMANNSCHAFT WHERE VEREIN_NR = ?)");
                PreparedStatement einfuegen = connection.prepareStatement(
                        "INSERT OR IGNORE INTO VEREINSMANNSCHAFT_VORAUSWAHL (MANNSCHAFT_NR) "
                                + "SELECT NR FROM VEREINSMANNSCHAFT WHERE NR = ? AND VEREIN_NR = ?")) {
            loeschen.setInt(1, vereinNr);
            loeschen.executeUpdate();
            for (int mannschaftNr : mannschaftNrs) {
                einfuegen.setInt(1, mannschaftNr);
                einfuegen.setInt(2, vereinNr);
                einfuegen.executeUpdate();
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Vorauswahl speichern fehlgeschlagen: verein=" + vereinNr, e);
        }
    }

    /** Nimmt eine Mannschaft in die Vorauswahl auf (Import). */
    public void merkeVorausgewaehlt(int mannschaftNr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO VEREINSMANNSCHAFT_VORAUSWAHL (MANNSCHAFT_NR) VALUES (?)")) {
            ps.setInt(1, mannschaftNr);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new SpielerDbException("Vorauswahl speichern fehlgeschlagen: mannschaft=" + mannschaftNr, e);
        }
    }

    private Set<Integer> leseNummern(String sql, @Nullable Integer parameter) throws SpielerDbException {
        Set<Integer> nummern = new HashSet<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (parameter != null) {
                ps.setInt(1, parameter);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    nummern.add(rs.getInt(1));
                }
            }
            return Set.copyOf(nummern);
        } catch (SQLException e) {
            throw new SpielerDbException("Vorauswahl laden fehlgeschlagen", e);
        }
    }

    private static String pflichtName(String name) throws SpielerDbException {
        String norm = name.strip();
        if (norm.isEmpty()) {
            throw new SpielerDbException("Mannschaftsname darf nicht leer sein");
        }
        return norm;
    }

    private static List<VereinsmannschaftDatensatz> mapList(PreparedStatement ps) throws SQLException {
        List<VereinsmannschaftDatensatz> ergebnis = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ergebnis.add(new VereinsmannschaftDatensatz(rs.getInt(1), rs.getInt(2), rs.getString(3)));
            }
        }
        return ergebnis;
    }

    /** Der Verein hat schon eine Mannschaft dieses Namens (ohne Beachtung der Groß-/Kleinschreibung). */
    public static final class DuplikatException extends SpielerDbException {
        private static final long serialVersionUID = 1L;

        public DuplikatException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
