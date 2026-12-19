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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    /** @return die Lieblingsbahnen der Mannschaft, leer wenn keine eingetragen sind */
    public String findLieblingsbahnen(int nr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT BAHNEN FROM VEREINSMANNSCHAFT_BAHNEN WHERE MANNSCHAFT_NR = ?")) {
            ps.setInt(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "";
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Lieblingsbahnen laden fehlgeschlagen: mannschaftNr=" + nr, e);
        }
    }

    /** Speichert die Lieblingsbahnen (Text wie eingegeben, ohne Randleerzeichen); leer löscht sie. */
    public void speichereLieblingsbahnen(int nr, String bahnen) throws SpielerDbException {
        String norm = bahnen.strip();
        try {
            if (norm.isEmpty()) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM VEREINSMANNSCHAFT_BAHNEN WHERE MANNSCHAFT_NR = ?")) {
                    ps.setInt(1, nr);
                    ps.executeUpdate();
                }
                return;
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO VEREINSMANNSCHAFT_BAHNEN (MANNSCHAFT_NR, BAHNEN) VALUES (?, ?) "
                            + "ON CONFLICT(MANNSCHAFT_NR) DO UPDATE SET BAHNEN = excluded.BAHNEN")) {
                ps.setInt(1, nr);
                ps.setString(2, norm);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Lieblingsbahnen speichern fehlgeschlagen: mannschaftNr=" + nr, e);
        }
    }

    /** Alle eingetragenen Lieblingsbahnen, für den Export. */
    public List<MannschaftsBahnen> findAlleLieblingsbahnen() throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT MANNSCHAFT_NR, BAHNEN FROM VEREINSMANNSCHAFT_BAHNEN ORDER BY MANNSCHAFT_NR");
                ResultSet rs = ps.executeQuery()) {
            List<MannschaftsBahnen> ergebnis = new ArrayList<>();
            while (rs.next()) {
                ergebnis.add(new MannschaftsBahnen(rs.getInt(1), rs.getString(2)));
            }
            return ergebnis;
        } catch (SQLException e) {
            throw new SpielerDbException("Lieblingsbahnen laden fehlgeschlagen", e);
        }
    }

    /** @return Lieblingsbahnen der Mannschaften eines Vereins, Schlüssel ist der Mannschaftsname */
    public Map<String, String> findLieblingsbahnenDesVereins(int vereinNr) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT m.NAME, b.BAHNEN FROM VEREINSMANNSCHAFT m "
                + "JOIN VEREINSMANNSCHAFT_BAHNEN b ON b.MANNSCHAFT_NR = m.NR WHERE m.VEREIN_NR = ? "
                + "ORDER BY JAVA_LOWER(m.NAME)")) {
            ps.setInt(1, vereinNr);
            Map<String, String> ergebnis = new LinkedHashMap<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ergebnis.put(rs.getString(1), rs.getString(2));
                }
            }
            return ergebnis;
        } catch (SQLException e) {
            throw new SpielerDbException("Lieblingsbahnen laden fehlgeschlagen: vereinNr=" + vereinNr, e);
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
