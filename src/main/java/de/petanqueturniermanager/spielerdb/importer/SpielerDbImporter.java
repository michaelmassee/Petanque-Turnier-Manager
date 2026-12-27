package de.petanqueturniermanager.spielerdb.importer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import de.petanqueturniermanager.spielerdb.MannschaftsBahnen;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.VereinBahnen;
import de.petanqueturniermanager.spielerdb.VereinDaten;
import de.petanqueturniermanager.spielerdb.VereinDatenRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsName;
import de.petanqueturniermanager.spielerdb.VereinsdatenBereich;
import de.petanqueturniermanager.spielerdb.VereinsdatenBestand;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValLabel;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpieler;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpielerLabel;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValSpielerMannschaft;
import de.petanqueturniermanager.spielerdb.importer.ValidierteDaten.ValVerein;
import de.petanqueturniermanager.spielerdb.matching.SpielerMatchKeyNormalizer;

/**
 * Apply-Schicht des Imports. Wendet die {@link ValidierteDaten} in einer
 * einzigen Transaktion an. Reihenfolge: Vereine → Vereinsmannschaften → Vereinsdaten → Labels
 * → Spieler → Junction → Mannschafts-Zuordnungen (FK-Constraints).
 *
 * <p>Bei {@code dryRun=true} wird die Transaktion am Ende zurückgerollt; die
 * Counts im {@link ImportErgebnis} sind trotzdem korrekt — Vorbereitung für
 * eine spätere Preview-UI.
 *
 * <p>Konflikt-Logik je Entity (per {@link ImportModus}):
 * <ul>
 *   <li>Vereine/Labels: SKIP oder UPDATE (kein INSERT_NEU — Identität läuft
 *       über den Namen).</li>
 *   <li>Spieler: SKIP, UPDATE_MERGE (feldweise; Lizenznr nur wenn Ziel leer;
 *       Labels werden gemerged statt ersetzt) oder INSERT_NEU.</li>
 *   <li>Vereinsmannschaften: Identität über Verein und Name; fehlende werden
 *       angelegt.</li>
 *   <li>Mannschafts-Zuordnung: AKTUALISIEREN ersetzt die bisherige Mannschaft,
 *       sonst bleibt eine vorhandene. Eine Mannschaft aus einem anderen Verein
 *       als dem des Spielers wird mit Warnung übersprungen.</li>
 * </ul>
 */
public final class SpielerDbImporter {

    private static final Logger logger = LogManager.getLogger(SpielerDbImporter.class);
    private static final String SQL_SPIELER_BY_VEREIN_NULL =
            "SELECT NR, VORNAME, NACHNAME, VEREIN_NR, LIZENZNR FROM SPIELER WHERE VEREIN_NR IS NULL";
    private static final String SQL_SPIELER_BY_VEREIN_NR =
            "SELECT NR, VORNAME, NACHNAME, VEREIN_NR, LIZENZNR FROM SPIELER WHERE VEREIN_NR = ?";

    private final SpielerDbConnection dbConn;

    public SpielerDbImporter(SpielerDbConnection dbConn) {
        this.dbConn = dbConn;
    }

    public ImportErgebnis importiere(ValidierteDaten daten, ImportRequest request)
            throws SpielerDbException {
        Connection con = dbConn.getConnection();
        ImportIdMapping mapping = new ImportIdMapping();
        Counter counter = new Counter();
        List<ImportWarnung> warnungen = new ArrayList<>(daten.warnungen());

        boolean vorigerAutoCommit = true;
        try {
            vorigerAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);

            verarbeiteVereine(con, daten.vereine(), mapping, counter, request.modus());
            verarbeiteMannschaften(con, daten.mannschaften(), mapping, counter);
            verarbeiteVereinsdaten(daten, mapping, request.modus());
            verarbeiteLabels(con, daten.labels(), mapping, counter, request.modus());
            verarbeiteSpieler(con, daten.spieler(), mapping, counter, warnungen, request.modus());
            verarbeiteJunction(con, daten.spielerLabels(), mapping, counter, request.modus());
            verarbeiteMannschaftZuordnungen(con, daten.spielerMannschaften(), mapping, counter, warnungen,
                    request.modus());

            if (request.dryRun()) {
                con.rollback();
            } else {
                con.commit();
            }
            return counter.zuErgebnis(request.dryRun(), warnungen);
        } catch (SQLException e) {
            rollback(con);
            throw new SpielerDbException("Import fehlgeschlagen", e);
        } catch (SpielerDbException e) {
            // ohne Rollback schriebe setAutoCommit(true) im finally den halben Import fest
            rollback(con);
            throw e;
        } finally {
            try {
                con.setAutoCommit(vorigerAutoCommit);
            } catch (SQLException e) {
                logger.warn("AutoCommit-Wiederherstellung fehlgeschlagen", e);
            }
        }
    }

    private static void rollback(Connection con) {
        try {
            con.rollback();
        } catch (SQLException rb) {
            logger.warn("Rollback fehlgeschlagen", rb);
        }
    }

    // ---- Vereine -----------------------------------------------------------

    /**
     * Vereine werden über ihren Namen wiedererkannt ({@link VereinRepository#findByName}), auch wenn sie in der DB noch
     * unbereinigt (z. B. mit doppeltem Leerzeichen) stehen. Jeder Verein der Datei bekommt einen eigenen DB-Verein:
     * „Boule-Club: West“ und „Boule-Club West“ haben dieselbe bereinigte Form, bleiben aber getrennt – sonst fielen
     * ihre Spieler (z. B. je ein „Hans Müller“) stillschweigend zusammen. Deshalb werden zuerst alle Vereine mit
     * gleichem gespeicherten Wortlaut zugeordnet, danach die übrigen über die bereinigte Form; ein schon vergebener
     * DB-Verein wird kein zweites Mal genommen. Läuft auf derselben Verbindung, also in der Import-Transaktion.
     */
    private void verarbeiteVereine(Connection con, List<ValVerein> vereine,
            ImportIdMapping mapping, Counter counter, ImportModus modus) throws SQLException, SpielerDbException {
        VereinZuordnung zuordnung = new VereinZuordnung(con, new VereinRepository(dbConn), vereine, mapping, counter,
                modus);
        List<ValVerein> offen = new ArrayList<>();
        for (ValVerein v : vereine) {
            if (!zuordnung.uebernimm(v, zuordnung.repo.findByWortlaut(v.name()))) {
                offen.add(v);
            }
        }
        for (ValVerein v : offen) {
            if (!zuordnung.uebernimm(v, zuordnung.repo.findByName(v.name()))) {
                zuordnung.legeAn(v);
            }
        }
    }

    /** Zustand der Vereins-Zuordnung eines Imports: welche DB-Vereine schon vergeben sind. */
    private static final class VereinZuordnung {

        private final Connection con;
        private final VereinRepository repo;
        private final List<ValVerein> vereine;
        private final ImportIdMapping mapping;
        private final Counter counter;
        private final ImportModus modus;
        private final Set<Integer> vergeben = new HashSet<>();

        VereinZuordnung(Connection con, VereinRepository repo, List<ValVerein> vereine, ImportIdMapping mapping,
                Counter counter, ImportModus modus) {
            this.con = con;
            this.repo = repo;
            this.vereine = vereine;
            this.mapping = mapping;
            this.counter = counter;
            this.modus = modus;
        }

        /** Ordnet {@code v} dem gefundenen DB-Verein zu, sofern er nicht schon einem anderen Verein gehört. */
        boolean uebernimm(ValVerein v, Optional<VereinDatensatz> gefunden) throws SQLException, SpielerDbException {
            Integer nr = gefunden.map(VereinDatensatz::nr).filter(n -> !vergeben.contains(n)).orElse(null);
            if (nr == null) {
                return false;
            }
            vergeben.add(nr);
            if (modus == ImportModus.AKTUALISIEREN) {
                String name = bereinigterName(v.name());
                if (istNameFrei(name, nr) && !gehoertAnderemDateiVerein(name, v)) {
                    aktualisiereVereinName(con, nr, name);
                }
                counter.vereineAktualisiert++;
            } else {
                counter.vereineUebersprungen++;
            }
            mapping.merkeVerein(v.altNr(), nr);
            return true;
        }

        /**
         * Legt {@code v} neu an, mit bereinigtem Namen. Ist der schon vergeben oder Name eines anderen Vereins der
         * Datei, bleibt die Schreibweise der Datei erhalten – so wie beide Vereine in der Quelle nebeneinander standen.
         */
        void legeAn(ValVerein v) throws SQLException, SpielerDbException {
            String name = bereinigterName(v.name());
            if (repo.findByWortlaut(name).isPresent() || gehoertAnderemDateiVerein(name, v)) {
                name = v.name().strip();
            }
            int neueNr = insertVerein(con, name);
            vergeben.add(neueNr);
            counter.vereineEingefuegt++;
            mapping.merkeVerein(v.altNr(), neueNr);
        }

        /**
         * Gehört {@code name} keinem anderen Verein als {@code nr}? Bei Altbeständen wie „Boule-Club: West“ neben
         * „Boule-Club West“ ist die bereinigte Form des einen der Name des anderen; das Umbenennen verletzte dann die
         * Eindeutigkeit und bräche den ganzen Import ab. Der Verein behält in dem Fall seinen Namen.
         */
        private boolean istNameFrei(String name, int nr) throws SpielerDbException {
            return repo.findByName(name).map(VereinDatensatz::nr).map(belegt -> belegt == nr).orElse(true);
        }

        /** Trägt ein anderer Verein der Datei genau diesen Namen? Dann ist er für {@code v} tabu. */
        private boolean gehoertAnderemDateiVerein(String name, ValVerein v) {
            String schluessel = SpielerMatchKeyNormalizer.vereinSchluessel(name);
            return vereine.stream().anyMatch(andere -> andere != v
                    && SpielerMatchKeyNormalizer.vereinSchluessel(andere.name()).equals(schluessel));
        }
    }

    /**
     * Vereinsnamen kommen wie bei jedem anderen Schreibpfad bereinigt in die DB ({@link VereinsName}). Bliebe dabei
     * nichts übrig, wird der getrimmte Name übernommen – der Validator hat ihn als nicht leer geprüft.
     */
    private static String bereinigterName(String name) {
        String bereinigt = VereinsName.bereinige(name);
        return bereinigt.isEmpty() ? name.strip() : bereinigt;
    }

    private static int insertVerein(Connection con, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO VEREIN (NAME) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Verein-Insert lieferte keinen Schlüssel");
                }
                return keys.getInt(1);
            }
        }
    }

    private static void aktualisiereVereinName(Connection con, int nr, String name)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE VEREIN SET NAME = ? WHERE NR = ?")) {
            ps.setString(1, name);
            ps.setInt(2, nr);
            ps.executeUpdate();
        }
    }

    // ---- Vereinsdaten ------------------------------------------------------

    /**
     * Angaben, Logo und Lieblingsbahnen kommen in die DB, wenn dort noch keine stehen oder beim Aktualisieren. In den
     * vollständigen Bereichen der Datei entfernt „Aktualisieren“ außerdem, was fehlt (z. B. ein gelöschtes Logo). Läuft
     * auf derselben Verbindung, also in der Import-Transaktion.
     */
    private void verarbeiteVereinsdaten(ValidierteDaten daten, ImportIdMapping mapping, ImportModus modus)
            throws SpielerDbException {
        VereinsdatenBestand bestand = daten.vereinsdaten();
        boolean ueberschreiben = modus == ImportModus.AKTUALISIEREN;
        VereinDatenRepository repo = new VereinDatenRepository(dbConn);
        VereinsmannschaftRepository mannschaftRepo = new VereinsmannschaftRepository(dbConn);
        if (ueberschreiben) {
            leereFehlendeVereinsdaten(daten, mapping, repo, mannschaftRepo);
        }
        for (VereinDatenRepository.Eintrag eintrag : bestand.daten()) {
            Integer vereinNr = mapping.neueVereinNr(eintrag.vereinNr());
            if (vereinNr == null) {
                continue;
            }
            if (ueberschreiben || repo.findDaten(vereinNr).equals(VereinDaten.LEER)) {
                repo.speichereDaten(vereinNr, eintrag.daten());
            }
            if (ueberschreiben || !repo.findBahnen(vereinNr).istAngegeben()) {
                repo.speichereBahnen(vereinNr, eintrag.bahnen());
            }
        }
        for (MannschaftsBahnen eintrag : bestand.mannschaftsBahnen()) {
            Integer mannschaftNr = mapping.neueMannschaftNr(eintrag.mannschaftNr());
            if (mannschaftNr != null
                    && (ueberschreiben || mannschaftRepo.findLieblingsbahnen(mannschaftNr).isEmpty())) {
                mannschaftRepo.speichereLieblingsbahnen(mannschaftNr, eintrag.bahnen());
            }
        }
        for (VereinDatenRepository.LogoEintrag eintrag : bestand.logos()) {
            Integer vereinNr = mapping.neueVereinNr(eintrag.vereinNr());
            if (vereinNr != null && (ueberschreiben || repo.findLogo(vereinNr).isEmpty())) {
                repo.speichereLogo(vereinNr, eintrag.logo());
            }
        }
    }

    /**
     * Leert bei den Vereinen und Mannschaften der Datei, was dort fehlt: Angaben und Bahnen, Logo, Lieblingsbahnen –
     * jeweils nur, wenn die Datei diesen Bereich vollständig enthält.
     * Was die Datei enthält, schreibt {@link #verarbeiteVereinsdaten} danach. Ein übersprungenes (ungültiges) Logo
     * oder übersprungene Lieblingsbahnen fehlen nicht, sondern bleiben unverändert.
     */
    private static void leereFehlendeVereinsdaten(ValidierteDaten daten, ImportIdMapping mapping,
            VereinDatenRepository repo, VereinsmannschaftRepository mannschaftRepo) throws SpielerDbException {
        VereinsdatenBestand bestand = daten.vereinsdaten();
        Set<Integer> mitDaten = new HashSet<>();
        bestand.daten().forEach(e -> mitDaten.add(e.vereinNr()));
        // übersprungene Angaben stehen in der Datei, fehlen also nicht
        Set<Integer> mitLogo = new HashSet<>(bestand.logosUebersprungen());
        bestand.logos().forEach(e -> mitLogo.add(e.vereinNr()));
        Set<Integer> mitBahnen = new HashSet<>(bestand.bahnenUebersprungen());
        bestand.mannschaftsBahnen().forEach(e -> mitBahnen.add(e.mannschaftNr()));

        for (ValVerein v : daten.vereine()) {
            Integer altNr = v.altNr();
            Integer vereinNr = altNr == null ? null : mapping.neueVereinNr(altNr);
            if (vereinNr == null) {
                continue;
            }
            if (bestand.vollstaendig().contains(VereinsdatenBereich.ANGABEN) && !mitDaten.contains(altNr)) {
                repo.speichereDaten(vereinNr, VereinDaten.LEER);
                repo.speichereBahnen(vereinNr, VereinBahnen.KEINE);
            }
            if (bestand.vollstaendig().contains(VereinsdatenBereich.LOGOS) && !mitLogo.contains(altNr)) {
                repo.loescheLogo(vereinNr);
            }
        }
        if (!bestand.vollstaendig().contains(VereinsdatenBereich.LIEBLINGSBAHNEN)) {
            return;
        }
        for (ValMannschaft m : daten.mannschaften()) {
            Integer altNr = m.altNr();
            Integer mannschaftNr = altNr == null ? null : mapping.neueMannschaftNr(altNr);
            if (mannschaftNr != null && !mitBahnen.contains(altNr)) {
                mannschaftRepo.speichereLieblingsbahnen(mannschaftNr, "");
            }
        }
    }

    // ---- Vereinsmannschaften ------------------------------------------------

    private static void verarbeiteMannschaften(Connection con, List<ValMannschaft> mannschaften,
            ImportIdMapping mapping, Counter counter) throws SQLException {
        for (ValMannschaft m : mannschaften) {
            Integer vereinNr = mapping.neueVereinNr(m.altVereinNr());
            if (vereinNr == null) {
                counter.mannschaftenUebersprungen++;
                continue;
            }
            Optional<Integer> bestehend = findeMannschaft(con, vereinNr, m.name());
            if (bestehend.isPresent()) {
                counter.mannschaftenUebersprungen++;
                mapping.merkeMannschaft(m.altNr(), bestehend.get());
            } else {
                counter.mannschaftenEingefuegt++;
                mapping.merkeMannschaft(m.altNr(), insertMannschaft(con, vereinNr, m.name()));
            }
        }
    }

    private static Optional<Integer> findeMannschaft(Connection con, int vereinNr, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT NR FROM VEREINSMANNSCHAFT "
                + "WHERE VEREIN_NR = ? AND JAVA_LOWER(TRIM(NAME)) = JAVA_LOWER(TRIM(?))")) {
            ps.setInt(1, vereinNr);
            ps.setString(2, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        }
    }

    private static int insertMannschaft(Connection con, int vereinNr, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO VEREINSMANNSCHAFT (VEREIN_NR, NAME) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, vereinNr);
            ps.setString(2, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Mannschaft-Insert lieferte keinen Schlüssel");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Schreibt die Mannschafts-Zuordnungen. Beim Aktualisieren ersetzt die Datei die bestehende Zuordnung; eine
     * ausdrücklich fehlende Mannschaft ({@code altMannschaftNr == null}) entfernt sie. Sonst bleiben bestehende
     * Zuordnungen unangetastet.
     */
    private static void verarbeiteMannschaftZuordnungen(Connection con, List<ValSpielerMannschaft> zuordnungen,
            ImportIdMapping mapping, Counter counter, List<ImportWarnung> warnungen, ImportModus modus)
            throws SQLException {
        boolean aktualisieren = modus == ImportModus.AKTUALISIEREN;
        String sql = (aktualisieren ? "INSERT OR REPLACE" : "INSERT OR IGNORE")
                + " INTO SPIELER_MANNSCHAFT (SPIELER_NR, MANNSCHAFT_NR) VALUES (?, ?)";
        try (PreparedStatement zuordnen = con.prepareStatement(sql);
                PreparedStatement entfernen = con.prepareStatement(
                        "DELETE FROM SPIELER_MANNSCHAFT WHERE SPIELER_NR = ?")) {
            for (ValSpielerMannschaft z : zuordnungen) {
                Integer sNr = mapping.neueSpielerNr(z.altSpielerNr());
                if (sNr == null) {
                    continue;
                }
                Integer altMannschaftNr = z.altMannschaftNr();
                if (altMannschaftNr == null) {
                    if (aktualisieren) {
                        entfernen.setInt(1, sNr);
                        entfernen.executeUpdate();
                    }
                    continue;
                }
                Integer mNr = mapping.neueMannschaftNr(altMannschaftNr);
                if (mNr != null) {
                    ordneZu(zuordnen, sNr, mNr, counter, warnungen);
                }
            }
        }
    }

    private static void ordneZu(PreparedStatement zuordnen, int sNr, int mNr, Counter counter,
            List<ImportWarnung> warnungen) throws SQLException {
        zuordnen.setInt(1, sNr);
        zuordnen.setInt(2, mNr);
        try {
            counter.mannschaftZuordnungen += zuordnen.executeUpdate();
        } catch (SQLException e) {
            if (!istMannschaftAusFremdemVerein(e)) {
                throw e;
            }
            logger.debug("Mannschafts-Zuordnung abgelehnt", e);
            warnungen.add(ImportWarnung.von("mannschaft_fremder_verein", sNr));
        }
    }

    private static boolean istMannschaftAusFremdemVerein(SQLException e) {
        String msg = e.getMessage();
        return msg != null && msg.contains(SpielerDbConnection.FEHLER_MANNSCHAFT_FREMDER_VEREIN);
    }

    // ---- Labels ------------------------------------------------------------

    private static void verarbeiteLabels(Connection con, List<ValLabel> labels,
            ImportIdMapping mapping, Counter counter, ImportModus modus) throws SQLException {
        for (ValLabel l : labels) {
            Optional<Integer> bestehend = findeLabelByName(con, l.name());
            if (bestehend.isPresent()) {
                int nr = bestehend.get();
                if (modus == ImportModus.AKTUALISIEREN) {
                    aktualisiereLabelName(con, nr, l.name());
                    counter.labelsAktualisiert++;
                } else {
                    counter.labelsUebersprungen++;
                }
                mapping.merkeLabel(l.altNr(), nr);
            } else {
                int neueNr = insertLabel(con, l.name());
                counter.labelsEingefuegt++;
                mapping.merkeLabel(l.altNr(), neueNr);
            }
        }
    }

    private static Optional<Integer> findeLabelByName(Connection con, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT NR FROM LABEL WHERE JAVA_LOWER(NAME) = JAVA_LOWER(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        }
    }

    private static int insertLabel(Connection con, String name) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO LABEL (NAME) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Label-Insert lieferte keinen Schlüssel");
                }
                return keys.getInt(1);
            }
        }
    }

    private static void aktualisiereLabelName(Connection con, int nr, String name)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE LABEL SET NAME = ? WHERE NR = ?")) {
            ps.setString(1, name);
            ps.setInt(2, nr);
            ps.executeUpdate();
        }
    }

    // ---- Spieler -----------------------------------------------------------

    private record DbSpieler(int nr, String vorname, String nachname,
            @Nullable Integer vereinNr, @Nullable String lizenznr) { }

    private static void verarbeiteSpieler(Connection con, List<ValSpieler> spieler,
            ImportIdMapping mapping, Counter counter, List<ImportWarnung> warnungen,
            ImportModus modus) throws SQLException {
        for (ValSpieler s : spieler) {
            Integer neueVereinNr = mapping.neueVereinNr(s.altVereinNr());
            Optional<DbSpieler> bestehend = findeSpieler(con, s, neueVereinNr);

            if (bestehend.isEmpty()) {
                int neueNr = insertSpieler(con, s.vorname(), s.nachname(),
                        neueVereinNr, s.lizenznr());
                counter.spielerEingefuegt++;
                mapping.merkeSpieler(s.altNr(), neueNr);
                continue;
            }

            DbSpieler db = bestehend.get();
            switch (modus) {
                case NUR_NEUE -> {
                    counter.spielerUebersprungen++;
                    mapping.merkeSpieler(s.altNr(), db.nr());
                }
                case AKTUALISIEREN -> {
                    aktualisiereSpielerMerge(con, db, s, neueVereinNr, warnungen);
                    counter.spielerAktualisiert++;
                    mapping.merkeSpieler(s.altNr(), db.nr());
                }
                case DUPLIKATE_SEPARAT -> {
                    Optional<Integer> neu = versucheInsertSpieler(con, s.vorname(), s.nachname(),
                            neueVereinNr, s.lizenznr(), s.quellZeile(), warnungen);
                    if (neu.isPresent()) {
                        counter.spielerEingefuegt++;
                        mapping.merkeSpieler(s.altNr(), neu.get());
                    } else {
                        counter.spielerUebersprungen++;
                    }
                }
            }
        }
    }

    private static Optional<DbSpieler> findeSpieler(Connection con, ValSpieler s,
            @Nullable Integer neueVereinNr) throws SQLException {
        if (s.lizenznr() != null && !s.lizenznr().isEmpty()) {
            Optional<DbSpieler> perLizenz = findeSpielerByLizenz(con, s.lizenznr());
            if (perLizenz.isPresent()) {
                return perLizenz;
            }
        }
        return findeSpielerByNameUndVerein(con, s.vorname(), s.nachname(), neueVereinNr);
    }

    private static Optional<DbSpieler> findeSpielerByLizenz(Connection con, String lizenznr)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT NR, VORNAME, NACHNAME, VEREIN_NR, LIZENZNR FROM SPIELER WHERE LIZENZNR = ?")) {
            ps.setString(1, lizenznr);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapDb(rs)) : Optional.empty();
            }
        }
    }

    private static Optional<DbSpieler> findeSpielerByNameUndVerein(Connection con,
            String vorname, String nachname, @Nullable Integer vereinNr) throws SQLException {
        // Suche per normalisiertem Schlüssel; SQL-LOWER + Java-Whitespace-Collapse
        // auf Datenbankseite ist nicht trivial — daher load-and-compare.
        String suchKey = SpielerMatchKeyNormalizer.spielerSchluesselMitVereinNr(
                vorname, nachname, vereinNr);
        if (vereinNr == null) {
            try (PreparedStatement ps = con.prepareStatement(SQL_SPIELER_BY_VEREIN_NULL)) {
                return findeSpielerMitPreparedStatement(ps, suchKey);
            }
        }
        try (PreparedStatement ps = con.prepareStatement(SQL_SPIELER_BY_VEREIN_NR)) {
            ps.setInt(1, vereinNr);
            return findeSpielerMitPreparedStatement(ps, suchKey);
        }
    }

    private static Optional<DbSpieler> findeSpielerMitPreparedStatement(PreparedStatement ps,
            String suchKey) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                DbSpieler db = mapDb(rs);
                String dbKey = SpielerMatchKeyNormalizer.spielerSchluesselMitVereinNr(
                        db.vorname(), db.nachname(), db.vereinNr());
                if (dbKey.equals(suchKey)) {
                    return Optional.of(db);
                }
            }
        }
        return Optional.empty();
    }

    private static DbSpieler mapDb(ResultSet rs) throws SQLException {
        int nr = rs.getInt(1);
        String vorname = rs.getString(2);
        String nachname = rs.getString(3);
        int vereinNrRaw = rs.getInt(4);
        Integer vereinNr = rs.wasNull() ? null : vereinNrRaw;
        String lizenz = rs.getString(5);
        return new DbSpieler(nr, vorname, nachname, vereinNr, lizenz);
    }

    private static int insertSpieler(Connection con, String vorname, String nachname,
            @Nullable Integer vereinNr, @Nullable String lizenznr) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO SPIELER (VORNAME, NACHNAME, VEREIN_NR, LIZENZNR) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, vorname);
            ps.setString(2, nachname);
            if (vereinNr == null) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, vereinNr);
            }
            if (lizenznr == null || lizenznr.isEmpty()) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, lizenznr);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Spieler-Insert lieferte keinen Schlüssel");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Variante mit defensiver Behandlung von UNIQUE-Verletzungen — Lizenznr
     * kann von einem anderen, nicht gematchten Spieler bereits belegt sein.
     */
    private static Optional<Integer> versucheInsertSpieler(Connection con, String vorname,
            String nachname, @Nullable Integer vereinNr, @Nullable String lizenznr,
            @Nullable Integer quellZeile, List<ImportWarnung> warnungen) throws SQLException {
        try {
            return Optional.of(insertSpieler(con, vorname, nachname, vereinNr, lizenznr));
        } catch (SQLException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            if (msg.contains("unique") || msg.contains("constraint")) {
                warnungen.add(ImportWarnung.von("spieler_nicht_eingefuegt", ImportWarnung.zeilenPraefix(quellZeile),
                        vorname + " " + nachname));
                return Optional.empty();
            }
            throw e;
        }
    }

    private static void aktualisiereSpielerMerge(Connection con, DbSpieler db, ValSpieler s,
            @Nullable Integer neueVereinNr, List<ImportWarnung> warnungen) throws SQLException {
        // Feldweise:
        // - Vorname/Nachname/Verein: überschreiben
        // - Lizenznr: nur setzen, wenn Ziel leer
        @Nullable String neueLizenz = db.lizenznr();
        if ((neueLizenz == null || neueLizenz.isEmpty())
                && s.lizenznr() != null && !s.lizenznr().isEmpty()) {
            neueLizenz = s.lizenznr();
        } else if (s.lizenznr() != null && !s.lizenznr().isEmpty()
                && !s.lizenznr().equals(db.lizenznr())) {
            warnungen.add(ImportWarnung.von("lizenz_bleibt", ImportWarnung.zeilenPraefix(s.quellZeile()),
                    s.vorname() + " " + s.nachname(), Objects.toString(db.lizenznr(), ""), s.lizenznr()));
        }

        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE SPIELER SET VORNAME = ?, NACHNAME = ?, VEREIN_NR = ?, LIZENZNR = ? "
                        + "WHERE NR = ?")) {
            ps.setString(1, s.vorname());
            ps.setString(2, s.nachname());
            if (neueVereinNr == null) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, neueVereinNr);
            }
            if (neueLizenz == null || neueLizenz.isEmpty()) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, neueLizenz);
            }
            ps.setInt(5, db.nr());
            ps.executeUpdate();
        }
    }

    // ---- Junction ----------------------------------------------------------

    private static void verarbeiteJunction(Connection con, List<ValSpielerLabel> junction,
            ImportIdMapping mapping, Counter counter, ImportModus modus) throws SQLException {
        // Bei NUR_NEUE und DUPLIKATE_SEPARAT könnte man Junction-Inserts überspringen
        // für übersprungene Spieler — aber das mapping liefert dann eh null.
        // INSERT OR IGNORE macht doppelte Einträge zum No-Op (Merge-Semantik).
        Map<Integer, Integer> inserted = new HashMap<>();
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT OR IGNORE INTO SPIELER_LABEL (SPIELER_NR, LABEL_NR) VALUES (?, ?)")) {
            for (ValSpielerLabel j : junction) {
                Integer sNr = mapping.neueSpielerNr(j.altSpielerNr());
                Integer lNr = mapping.neueLabelNr(j.altLabelNr());
                if (sNr == null || lNr == null) {
                    continue;
                }
                ps.setInt(1, sNr);
                ps.setInt(2, lNr);
                int n = ps.executeUpdate();
                if (n > 0) {
                    counter.junctionEingefuegt++;
                    inserted.merge(sNr, 1, Integer::sum);
                }
            }
        }
        // Stille Verwendung von modus — vermeidet "unused parameter"-Warnungen
        // und dokumentiert, dass das aktuelle Verhalten modus-unabhängig ist.
        logger.debug("Junction-Phase abgeschlossen, Modus={}, neue Einträge={}",
                modus, inserted.size());
    }

    // ---- Counter -----------------------------------------------------------

    private static final class Counter {
        int spielerEingefuegt;
        int spielerAktualisiert;
        int spielerUebersprungen;
        int vereineEingefuegt;
        int vereineAktualisiert;
        int vereineUebersprungen;
        int labelsEingefuegt;
        int labelsAktualisiert;
        int labelsUebersprungen;
        int junctionEingefuegt;
        int mannschaftenEingefuegt;
        int mannschaftenUebersprungen;
        int mannschaftZuordnungen;

        ImportErgebnis zuErgebnis(boolean dryRun, List<ImportWarnung> warnungen) {
            return new ImportErgebnis(spielerEingefuegt, spielerAktualisiert, spielerUebersprungen,
                    vereineEingefuegt, vereineAktualisiert, vereineUebersprungen,
                    labelsEingefuegt, labelsAktualisiert, labelsUebersprungen,
                    junctionEingefuegt, mannschaftenEingefuegt, mannschaftenUebersprungen,
                    mannschaftZuordnungen, dryRun, warnungen);
        }
    }
}
