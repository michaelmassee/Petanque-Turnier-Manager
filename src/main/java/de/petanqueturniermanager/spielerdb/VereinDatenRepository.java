/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.spielerdb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Daten eines Vereins aus den Tabellen {@code VEREIN_DETAIL} (Darstellung, Kontakt, Bahnen) und
 * {@code VEREIN_LOGO}. Ein Verein ohne Eintrag hat {@link VereinDaten#LEER}, {@link VereinBahnen#KEINE} und kein
 * Logo. Speichern legt den Eintrag an oder ändert nur die betroffenen Spalten.
 */
public final class VereinDatenRepository {

	/** Alle Angaben eines Vereins, für Export und Import. */
	public record Eintrag(int vereinNr, VereinDaten daten, VereinBahnen bahnen) {
	}

	/** Logo eines Vereins, für Export und Import. */
	public record LogoEintrag(int vereinNr, VereinLogo logo) {
	}

	private static final String SPALTEN = "VEREIN_NR, KUERZEL, FARBE, ANSPRECHPARTNER, EMAIL, TELEFON, WEBSEITE, "
			+ "STRASSE, PLZ, ORT, ANZAHL_BAHNEN, GESPERRTE_BAHNEN";

	private final Connection connection;

	public VereinDatenRepository(SpielerDbConnection conn) {
		this.connection = conn.getConnection();
	}

	public VereinDaten findDaten(int vereinNr) throws SpielerDbException {
		return findEintrag(vereinNr).map(Eintrag::daten).orElse(VereinDaten.LEER);
	}

	public VereinBahnen findBahnen(int vereinNr) throws SpielerDbException {
		return findEintrag(vereinNr).map(Eintrag::bahnen).orElse(VereinBahnen.KEINE);
	}

	public List<Eintrag> findAlle() throws SpielerDbException {
		List<Eintrag> ergebnis = new ArrayList<>();
		try (PreparedStatement ps = connection.prepareStatement(
				"SELECT " + SPALTEN + " FROM VEREIN_DETAIL ORDER BY VEREIN_NR");
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				ergebnis.add(mapEintrag(rs));
			}
			return ergebnis;
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinsdaten laden fehlgeschlagen", e);
		}
	}

	/** Speichert Darstellung und Kontakt; die Bahnen bleiben unverändert. */
	public void speichereDaten(int vereinNr, VereinDaten daten) throws SpielerDbException {
		String sql = """
				INSERT INTO VEREIN_DETAIL (VEREIN_NR, KUERZEL, FARBE, ANSPRECHPARTNER, EMAIL, TELEFON, WEBSEITE,
				  STRASSE, PLZ, ORT) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT(VEREIN_NR) DO UPDATE SET KUERZEL = excluded.KUERZEL, FARBE = excluded.FARBE,
				  ANSPRECHPARTNER = excluded.ANSPRECHPARTNER, EMAIL = excluded.EMAIL, TELEFON = excluded.TELEFON,
				  WEBSEITE = excluded.WEBSEITE, STRASSE = excluded.STRASSE, PLZ = excluded.PLZ, ORT = excluded.ORT
				""";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setInt(1, vereinNr);
			ps.setString(2, daten.kuerzel());
			if (daten.farbe() == null) {
				ps.setNull(3, Types.INTEGER);
			} else {
				ps.setInt(3, daten.farbe());
			}
			ps.setString(4, daten.ansprechpartner());
			ps.setString(5, daten.email());
			ps.setString(6, daten.telefon());
			ps.setString(7, daten.webseite());
			ps.setString(8, daten.strasse());
			ps.setString(9, daten.plz());
			ps.setString(10, daten.ort());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinsdaten speichern fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	/** Speichert die Bahnen; Darstellung und Kontakt bleiben unverändert. */
	public void speichereBahnen(int vereinNr, VereinBahnen bahnen) throws SpielerDbException {
		String sql = """
				INSERT INTO VEREIN_DETAIL (VEREIN_NR, ANZAHL_BAHNEN, GESPERRTE_BAHNEN) VALUES (?, ?, ?)
				ON CONFLICT(VEREIN_NR) DO UPDATE SET ANZAHL_BAHNEN = excluded.ANZAHL_BAHNEN,
				  GESPERRTE_BAHNEN = excluded.GESPERRTE_BAHNEN
				""";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setInt(1, vereinNr);
			ps.setInt(2, bahnen.anzahl());
			ps.setString(3, bahnen.gesperrte());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinsbahnen speichern fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	public Optional<VereinLogo> findLogo(int vereinNr) throws SpielerDbException {
		try (PreparedStatement ps = connection.prepareStatement(
				"SELECT MIME_TYP, DATEN FROM VEREIN_LOGO WHERE VEREIN_NR = ?")) {
			ps.setInt(1, vereinNr);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? Optional.of(new VereinLogo(rs.getString(1), rs.getBytes(2))) : Optional.empty();
			}
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinslogo laden fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	public List<LogoEintrag> findAlleLogos() throws SpielerDbException {
		List<LogoEintrag> ergebnis = new ArrayList<>();
		try (PreparedStatement ps = connection.prepareStatement(
				"SELECT VEREIN_NR, MIME_TYP, DATEN FROM VEREIN_LOGO ORDER BY VEREIN_NR");
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				ergebnis.add(new LogoEintrag(rs.getInt(1), new VereinLogo(rs.getString(2), rs.getBytes(3))));
			}
			return ergebnis;
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinslogos laden fehlgeschlagen", e);
		}
	}

	public void speichereLogo(int vereinNr, VereinLogo logo) throws SpielerDbException {
		String sql = """
				INSERT INTO VEREIN_LOGO (VEREIN_NR, MIME_TYP, DATEN) VALUES (?, ?, ?)
				ON CONFLICT(VEREIN_NR) DO UPDATE SET MIME_TYP = excluded.MIME_TYP, DATEN = excluded.DATEN
				""";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setInt(1, vereinNr);
			ps.setString(2, logo.mimeTyp());
			ps.setBytes(3, logo.daten());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinslogo speichern fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	public void loescheLogo(int vereinNr) throws SpielerDbException {
		try (PreparedStatement ps = connection.prepareStatement("DELETE FROM VEREIN_LOGO WHERE VEREIN_NR = ?")) {
			ps.setInt(1, vereinNr);
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinslogo löschen fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	private Optional<Eintrag> findEintrag(int vereinNr) throws SpielerDbException {
		try (PreparedStatement ps = connection.prepareStatement(
				"SELECT " + SPALTEN + " FROM VEREIN_DETAIL WHERE VEREIN_NR = ?")) {
			ps.setInt(1, vereinNr);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? Optional.of(mapEintrag(rs)) : Optional.empty();
			}
		} catch (SQLException e) {
			throw new SpielerDbException("Vereinsdaten laden fehlgeschlagen: verein=" + vereinNr, e);
		}
	}

	private static Eintrag mapEintrag(ResultSet rs) throws SQLException {
		int farbe = rs.getInt("FARBE");
		Integer farbeOderNull = rs.wasNull() ? null : farbe;
		VereinDaten daten = new VereinDaten(rs.getString("KUERZEL"), farbeOderNull, rs.getString("ANSPRECHPARTNER"),
				rs.getString("EMAIL"), rs.getString("TELEFON"), rs.getString("WEBSEITE"), rs.getString("STRASSE"),
				rs.getString("PLZ"), rs.getString("ORT"));
		return new Eintrag(rs.getInt("VEREIN_NR"), daten,
				new VereinBahnen(rs.getInt("ANZAHL_BAHNEN"), rs.getString("GESPERRTE_BAHNEN")));
	}
}
