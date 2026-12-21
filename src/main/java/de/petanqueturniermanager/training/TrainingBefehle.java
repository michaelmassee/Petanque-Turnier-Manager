/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.training;

import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.ui.dialogs.ExecutableDialogResults;
import com.sun.star.ui.dialogs.FilePicker;
import com.sun.star.ui.dialogs.FolderPicker;
import com.sun.star.ui.dialogs.TemplateDescription;
import com.sun.star.ui.dialogs.XFilePicker3;
import com.sun.star.ui.dialogs.XFolderPicker2;
import com.sun.star.uno.XComponentContext;

import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.i18n.SheetNamen;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxResult;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.spielerdb.LabelRepository;
import de.petanqueturniermanager.spielerdb.MeldelisteZiel.MeldelisteSchreibException;
import de.petanqueturniermanager.spielerdb.SpielerDbConnection;
import de.petanqueturniermanager.spielerdb.SpielerDbException;
import de.petanqueturniermanager.spielerdb.SpielerDbUebernahmeZiel;
import de.petanqueturniermanager.spielerdb.SpielerMitVerein;
import de.petanqueturniermanager.spielerdb.SpielerRepository;
import de.petanqueturniermanager.spielerdb.VereinDatensatz;
import de.petanqueturniermanager.spielerdb.VereinRepository;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftDatensatz;
import de.petanqueturniermanager.spielerdb.VereinsmannschaftRepository;
import de.petanqueturniermanager.spielerdb.ui.MeinVereinVorbelegung;
import de.petanqueturniermanager.spielerdb.ui.SpielerDbDispatcher;
import de.petanqueturniermanager.spielerdb.ui.SpielerSucheDialog;
import de.petanqueturniermanager.spielerdb.ui.VereinsmannschaftAuswahlDialog;

/**
 * Startet die Befehle des Menüs „Training“ und die Gäste-Übernahme aus der Spieler-DB. Dialoge, Datei- und
 * Ordnerauswahl sowie das Lesen der Spieler-DB laufen hier, also auf dem LO-Main-Thread des Dispatch, bevor der
 * jeweilige SheetRunner startet.
 */
public final class TrainingBefehle {

	private static final Logger logger = LogManager.getLogger(TrainingBefehle.class);
	private static final String FILTER_TABELLEN = "*.ods;*.xlsx";

	private TrainingBefehle() {
	}

	/**
	 * Fragt Verein und Mannschaften ab, liest deren Spieler aus der Spieler-DB und baut das Blatt „Teilnehmer“ neu
	 * auf. Gibt es schon einen Trainingstag, fragt der PTM vorher nach.
	 */
	public static void trainingstagVorbereiten(WorkingSpreadsheet ws) throws GenerateException {
		XComponentContext ctx = ws.getxContext();
		if (!istLeerOderTraining(ws) || !neuerTagBestaetigt(ws)) {
			return;
		}
		Optional<SpielerDbConnection> conn = SpielerDbDispatcher.oeffneOderMelde(ctx);
		if (conn.isEmpty()) {
			return;
		}
		DocumentPropertiesHelper eigenschaften = new DocumentPropertiesHelper(ws);
		int gemerkterVerein = eigenschaften.getIntProperty(TrainingTagVorbereiten.PROPERTY_VEREIN, 0);
		Integer vorgabeVerein = gemerkterVerein != 0 ? Integer.valueOf(gemerkterVerein)
				: MeinVereinVorbelegung.verein(new VereinRepository(conn.get())).map(VereinDatensatz::nr)
						.orElse(null);
		Optional<VereinsmannschaftAuswahlDialog.Auswahl> auswahl = waehleMannschaften(ctx, conn.get(),
				vorgabeVerein,
				leseNummern(eigenschaften.getStringProperty(TrainingTagVorbereiten.PROPERTY_MANNSCHAFTEN, "")));
		if (auswahl.isEmpty()) {
			return;
		}
		new TrainingTagVorbereiten(ws, ladeSpieler(conn.get(), auswahl.get())).backUpDocument().start();
	}

	/** Lost die Runde nach der letzten aus und legt dafür ein eigenes Blatt an. */
	public static void naechsteRunde(WorkingSpreadsheet ws) throws GenerateException {
		rundeAuslosen(ws, TrainingRundeAuslosen.Modus.NAECHSTE_RUNDE);
	}

	/** Lost die letzte Runde nach Rückfrage neu aus; ohne Runde wie {@link #naechsteRunde}. */
	public static void letzteRundeNeuAuslosen(WorkingSpreadsheet ws) throws GenerateException {
		rundeAuslosen(ws, TrainingRundeAuslosen.Modus.LETZTE_RUNDE_NEU);
	}

	private static void rundeAuslosen(WorkingSpreadsheet ws, TrainingRundeAuslosen.Modus modus)
			throws GenerateException {
		new TrainingRundeAuslosen(ws, modus).testTurnierSystem(TurnierSystem.TRAINING).backUpDocument().start();
	}

	/** Toolbar „Checkin“: das Blatt „Teilnehmer“ als Anwesenheitsliste neu schreiben und anzeigen. */
	public static void teilnehmerAktualisieren(WorkingSpreadsheet ws) throws GenerateException {
		if (teilnehmerBlattVorhanden(ws)) {
			new TrainingTeilnehmerAktualisieren(ws).testTurnierSystem(TurnierSystem.TRAINING).start();
		}
	}

	public static void spielfuehrerDateienErstellen(WorkingSpreadsheet ws) throws GenerateException {
		if (!teilnehmerBlattVorhanden(ws)) {
			return;
		}
		Optional<Path> ordner = waehleOrdner(ws.getxContext());
		if (ordner.isPresent()) {
			new TrainingSpielfuehrerDateienErstellen(ws, ordner.get()).testTurnierSystem(TurnierSystem.TRAINING)
					.start();
		}
	}

	public static void spielfuehrerDateienEinlesen(WorkingSpreadsheet ws) throws GenerateException {
		if (!teilnehmerBlattVorhanden(ws)) {
			return;
		}
		List<Path> dateien = waehleDateien(ws.getxContext());
		if (!dateien.isEmpty()) {
			new TrainingSpielfuehrerDateienEinlesen(ws, dateien).testTurnierSystem(TurnierSystem.TRAINING)
					.backUpDocument().start();
		}
	}

	/**
	 * Toolbar „Spieler-DB: Meldungen übernehmen“ im Training: Wie bei einer Meldeliste trägt jeder Doppelklick im
	 * Such-Dialog den Spieler sofort als anwesend ins Blatt „Teilnehmer“ ein.
	 */
	public static void gaesteAusSpielerDb(WorkingSpreadsheet ws) throws GenerateException {
		XComponentContext ctx = ws.getxContext();
		if (!teilnehmerBlattVorhanden(ws)) {
			return;
		}
		Optional<SpielerDbConnection> conn = SpielerDbDispatcher.oeffneOderMelde(ctx);
		if (conn.isEmpty()) {
			return;
		}
		var dokument = ws.getWorkingSpreadsheetDocument();
		TrainingGaesteUebernehmen uebernahme = new TrainingGaesteUebernehmen(ws);
		TrainingTeilnehmerZiel ziel = new TrainingTeilnehmerZiel(
				TrainingTeilnehmerBlatt.lese(TrainingTeilnehmerBlatt.findeOderFehler(dokument), dokument),
				new DocumentPropertiesHelper(ws).getIntProperty(TrainingTagVorbereiten.PROPERTY_VEREIN, 0),
				eintraege -> {
					try {
						return uebernahme.uebernehme(eintraege).teilnehmer();
					} catch (GenerateException e) {
						logger.error("Spieler ins Training übernehmen fehlgeschlagen", e);
						throw new MeldelisteSchreibException(e.getMessage(), e);
					}
				});
		ProcessBox pb = ProcessBox.from();
		boolean warSichtbar = pb.istSichtbar();
		if (warSichtbar) {
			pb.hide();
		}
		try {
			new SpielerSucheDialog(ctx, new SpielerRepository(conn.get()), new VereinRepository(conn.get()),
					new LabelRepository(conn.get()), new VereinsmannschaftRepository(conn.get()),
					List.of(new SpielerDbUebernahmeZiel(SpielerDbUebernahmeZiel.Art.TRAINING_TEILNEHMER, ziel)),
					neu -> { /* nur ein Ziel */ }).zeigen();
		} catch (com.sun.star.uno.Exception e) {
			logger.error("Spieler-Suche-Dialog (Training) fehlgeschlagen", e);
			throw new GenerateException(e.getMessage());
		} finally {
			if (warSichtbar) {
				pb.visibleWennAutomatisch();
			}
		}
	}

	// ── Trainingstag vorbereiten ─────────────────────────────────────────────────────────────

	/** Training braucht ein eigenes Dokument; ein Turnier-Dokument wird abgelehnt. */
	private static boolean istLeerOderTraining(WorkingSpreadsheet ws) {
		TurnierSystem vorhanden = new DocumentPropertiesHelper(ws).getTurnierSystemAusDocument();
		if (vorhanden == TurnierSystem.KEIN || vorhanden == TurnierSystem.TRAINING) {
			return true;
		}
		MessageBox.from(ws.getxContext(), MessageBoxTypeEnum.ERROR_OK)
				.caption(I18n.get("msg.caption.turnier.bereits.vorhanden"))
				.message(I18n.get("msg.text.turnier.bereits.vorhanden", vorhanden.getBezeichnung())).show();
		return false;
	}

	private static boolean neuerTagBestaetigt(WorkingSpreadsheet ws) {
		var dokument = ws.getWorkingSpreadsheetDocument();
		boolean hatTeilnehmer = TrainingTeilnehmerBlatt.finde(dokument)
				.map(blatt -> !TrainingTeilnehmerBlatt.lese(blatt, dokument).isEmpty()).orElse(false);
		return !hatTeilnehmer || MessageBox.from(ws.getxContext(), MessageBoxTypeEnum.QUESTION_YES_NO)
				.caption(I18n.get("training.vorbereiten.titel")).message(I18n.get("training.vorbereiten.neuer.tag"))
				.show() == MessageBoxResult.YES;
	}

	private static Optional<VereinsmannschaftAuswahlDialog.Auswahl> waehleMannschaften(XComponentContext ctx,
			SpielerDbConnection conn, Integer gemerkterVerein, Set<Integer> gemerkteMannschaften)
			throws GenerateException {
		try {
			return new VereinsmannschaftAuswahlDialog(ctx, new VereinRepository(conn),
					new VereinsmannschaftRepository(conn), gemerkterVerein, gemerkteMannschaften).zeigen();
		} catch (com.sun.star.uno.Exception e) {
			logger.error("Auswahl der Vereinsmannschaften fehlgeschlagen", e);
			throw new GenerateException(e.getMessage());
		}
	}

	private static TrainingVorbereitung ladeSpieler(SpielerDbConnection conn,
			VereinsmannschaftAuswahlDialog.Auswahl auswahl) throws GenerateException {
		SpielerRepository spielerRepo = new SpielerRepository(conn);
		Map<String, List<SpielerMitVerein>> spielerJeMannschaft = new LinkedHashMap<>();
		List<String> vereinsmannschaften;
		try {
			vereinsmannschaften = new VereinsmannschaftRepository(conn).findByVerein(auswahl.verein().nr()).stream()
					.map(VereinsmannschaftDatensatz::name).toList();
			for (VereinsmannschaftDatensatz mannschaft : auswahl.mannschaften()) {
				spielerJeMannschaft.put(mannschaft.name(), spielerRepo.findByMannschaft(mannschaft.nr()));
			}
		} catch (SpielerDbException e) {
			logger.error("Spieler der Mannschaften laden fehlgeschlagen", e);
			throw new GenerateException(I18n.get("spielerdb.fehler.dbinit", e.getMessage()));
		}
		return TrainingVorbereitung.aus(auswahl.verein().nr(), auswahl.verein().name(),
				auswahl.mannschaften().stream().map(VereinsmannschaftDatensatz::nr).toList(), vereinsmannschaften,
				spielerJeMannschaft);
	}

	/** Liest eine durch Komma getrennte Nummernliste; Unlesbares wird übergangen. */
	static Set<Integer> leseNummern(String liste) {
		return Arrays.stream(liste.split(",")).map(String::strip).filter(teil -> teil.matches("\\d+"))
				.map(Integer::valueOf).collect(Collectors.toUnmodifiableSet());
	}

	// ── Hilfen ───────────────────────────────────────────────────────────────────────────────

	private static boolean teilnehmerBlattVorhanden(WorkingSpreadsheet ws) {
		if (TrainingTeilnehmerBlatt.finde(ws.getWorkingSpreadsheetDocument()).isPresent()) {
			return true;
		}
		MessageBox.from(ws.getxContext(), MessageBoxTypeEnum.WARN_OK).caption(I18n.get("training.vorbereiten.titel"))
				.message(I18n.get("training.fehler.kein.teilnehmer", SheetNamen.trainingTeilnehmer())).show();
		return false;
	}

	private static Optional<Path> waehleOrdner(XComponentContext xContext) {
		XFolderPicker2 auswahl = FolderPicker.create(xContext);
		auswahl.setTitle(I18n.get("training.dateien.ordner.titel"));
		if (auswahl.execute() != ExecutableDialogResults.OK) {
			return Optional.empty();
		}
		return Optional.of(Path.of(URI.create(auswahl.getDirectory())));
	}

	private static List<Path> waehleDateien(XComponentContext xContext) {
		XFilePicker3 auswahl = FilePicker.createWithMode(xContext, TemplateDescription.FILEOPEN_SIMPLE);
		auswahl.setTitle(I18n.get("training.dateien.waehlen.titel"));
		auswahl.setMultiSelectionMode(true);
		auswahl.appendFilter(I18n.get("training.dateien.filter"), FILTER_TABELLEN);
		if (auswahl.execute() != ExecutableDialogResults.OK) {
			return List.of();
		}
		return Arrays.stream(auswahl.getSelectedFiles()).map(url -> Path.of(URI.create(url))).toList();
	}
}
