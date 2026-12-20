package de.petanqueturniermanager.spielerdb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * CRUD für {@link VereinDatensatz}. Neue und umbenannte Namen werden bereinigt
 * ({@link VereinsName}); Lookup ist case-insensitiv.
 */
public final class VereinRepository {

    private final Connection connection;

    public VereinRepository(SpielerDbConnection conn) {
        this.connection = conn.getConnection();
    }

    public List<VereinDatensatz> findAll() throws SpielerDbException {
        String sql = "SELECT NR, NAME FROM VEREIN ORDER BY JAVA_LOWER(NAME)";
        List<VereinDatensatz> ergebnis = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ergebnis.add(new VereinDatensatz(rs.getInt("NR"), rs.getString("NAME")));
            }
            return ergebnis;
        } catch (SQLException e) {
            throw new SpielerDbException("Vereine laden fehlgeschlagen", e);
        }
    }

    /**
     * Case-insensitiver Lookup in drei Stufen, die erste passende gewinnt (siehe {@link #waehle}). Alle Pfade, die
     * einen Vereinsnamen auflösen – auch die Optionsseite „Mein Verein“ auf ihrer geladenen Liste –, nutzen dieselbe
     * Regel, damit Anzeige und Speichern denselben Verein treffen.
     */
    public Optional<VereinDatensatz> findByName(String name) throws SpielerDbException {
        return waehle(findAll(), name);
    }

    /** Nur Stufe 1 von {@link #waehle}: gespeicherter Wortlaut (getrimmt, ohne Groß-/Kleinschreibung). */
    public Optional<VereinDatensatz> findByWortlaut(String name) throws SpielerDbException {
        return findeGleich(findAll(), name.strip());
    }

    /**
     * Wählt aus {@code vereine} den Verein zu {@code name}, case-insensitiv in drei Stufen, die erste passende gewinnt:
     * <ol>
     * <li>gespeicherter Wortlaut (getrimmt) – so bleibt „Boule-Club: West“ bei sich, auch wenn es daneben „Boule-Club
     * West“ gibt, dessen Name die bereinigte Form von „Boule-Club: West“ ist;</li>
     * <li>bereinigter Name ({@link VereinsName}) als gespeicherter Wortlaut;</li>
     * <li>bereinigte Form gespeicherter Altnamen (z. B. „Boule  Club“ mit doppeltem Leerzeichen); bei mehreren der
     * erste in der Reihenfolge von {@link #findAll}.</li>
     * </ol>
     */
    public static Optional<VereinDatensatz> waehle(List<VereinDatensatz> vereine, String name) {
        Optional<VereinDatensatz> wortlaut = findeGleich(vereine, name.strip());
        if (wortlaut.isPresent()) {
            return wortlaut;
        }
        String bereinigt = VereinsName.bereinige(name);
        if (bereinigt.isEmpty()) {
            return Optional.empty();
        }
        Optional<VereinDatensatz> exakt = findeGleich(vereine, bereinigt);
        if (exakt.isPresent()) {
            return exakt;
        }
        String gesucht = bereinigt.toLowerCase(Locale.ROOT);
        return vereine.stream()
                .filter(v -> VereinsName.bereinige(v.name()).toLowerCase(Locale.ROOT).equals(gesucht))
                .findFirst();
    }

    private static Optional<VereinDatensatz> findeGleich(List<VereinDatensatz> vereine, String name) {
        if (name.isEmpty()) {
            return Optional.empty();
        }
        String gesucht = name.toLowerCase(Locale.ROOT);
        return vereine.stream().filter(v -> v.name().toLowerCase(Locale.ROOT).equals(gesucht)).findFirst();
    }

    public Optional<VereinDatensatz> findById(int nr) throws SpielerDbException {
        String sql = "SELECT NR, NAME FROM VEREIN WHERE NR = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, nr);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new VereinDatensatz(rs.getInt("NR"), rs.getString("NAME")));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new SpielerDbException("Verein-Lookup fehlgeschlagen: nr=" + nr, e);
        }
    }

    /**
     * Insert mit bereinigtem Namen ({@link VereinsName}). Wirft {@link DuplikatException}, wenn der
     * Name (case-insensitiv) bereits existiert.
     */
    public VereinDatensatz insert(String name) throws SpielerDbException {
        String norm = VereinsName.bereinige(name);
        if (norm.isEmpty()) {
            throw new SpielerDbException("Vereinsname darf nicht leer sein");
        }
        String sql = "INSERT INTO VEREIN (NAME) VALUES (?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, norm);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return new VereinDatensatz(keys.getInt(1), norm);
                }
                throw new SpielerDbException("Insert lieferte keinen Schlüssel");
            }
        } catch (SQLException e) {
            if (SqliteFehler.istUniqueVerletzung(e)) {
                throw new DuplikatException("Verein existiert bereits: " + norm, e);
            }
            throw new SpielerDbException("Verein-Insert fehlgeschlagen: " + norm, e);
        }
    }

    /** Benennt um; der neue Name wird bereinigt ({@link VereinsName}). */
    public void update(int nr, String neuerName) throws SpielerDbException {
        String norm = VereinsName.bereinige(neuerName);
        if (norm.isEmpty()) {
            throw new SpielerDbException("Vereinsname darf nicht leer sein");
        }
        String sql = "UPDATE VEREIN SET NAME = ? WHERE NR = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, norm);
            ps.setInt(2, nr);
            int n = ps.executeUpdate();
            if (n == 0) {
                throw new SpielerDbException("Verein nicht gefunden: nr=" + nr);
            }
        } catch (SQLException e) {
            if (SqliteFehler.istUniqueVerletzung(e)) {
                throw new DuplikatException("Verein existiert bereits: " + norm, e);
            }
            throw new SpielerDbException("Verein-Update fehlgeschlagen: nr=" + nr, e);
        }
    }

    /**
     * Löscht einen Verein. Schlägt mit {@link InBenutzungException} fehl,
     * wenn noch Spieler oder Vereinsmannschaften zugeordnet sind (FK ON DELETE RESTRICT).
     */
    public void delete(int nr) throws SpielerDbException {
        String sql = "DELETE FROM VEREIN WHERE NR = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, nr);
            int n = ps.executeUpdate();
            if (n == 0) {
                throw new SpielerDbException("Verein nicht gefunden: nr=" + nr);
            }
        } catch (SQLException e) {
            if (SqliteFehler.istFkVerletzung(e)) {
                throw new InBenutzungException("Verein wird noch von Spielern oder Mannschaften verwendet: nr=" + nr, e);
            }
            throw new SpielerDbException("Verein-Delete fehlgeschlagen: nr=" + nr, e);
        }
    }

    /** Anzahl Spieler, die diesem Verein zugeordnet sind. */
    public int countSpieler(int vereinNr) throws SpielerDbException {
        return zaehle("SELECT COUNT(*) FROM SPIELER WHERE VEREIN_NR = ?", vereinNr, "Spieler");
    }

    /** Anzahl Vereinsmannschaften dieses Vereins. */
    public int countMannschaften(int vereinNr) throws SpielerDbException {
        return zaehle("SELECT COUNT(*) FROM VEREINSMANNSCHAFT WHERE VEREIN_NR = ?", vereinNr, "Mannschaften");
    }

    private int zaehle(String sql, int vereinNr, String was) throws SpielerDbException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, vereinNr);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new SpielerDbException(was + "-Count fehlgeschlagen: vereinNr=" + vereinNr, e);
        }
    }

    /** Name (case-insensitiv) ist bereits vergeben. */
    public static final class DuplikatException extends SpielerDbException {
        private static final long serialVersionUID = 1L;
        public DuplikatException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Verein hat noch zugeordnete Spieler oder Mannschaften (RESTRICT). */
    public static final class InBenutzungException extends SpielerDbException {
        private static final long serialVersionUID = 1L;
        public InBenutzungException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
