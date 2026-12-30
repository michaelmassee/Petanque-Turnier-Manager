/*
 * 
 * Erstellung : 24.03.2018 / Michael Massee
 **/

package de.petanqueturniermanager;

import static com.google.common.base.Preconditions.checkNotNull;

import java.util.OptionalLong;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.sun.star.lang.DisposedException;
import com.sun.star.lang.EventObject;
import com.sun.star.lang.XComponent;
import com.sun.star.lang.XEventListener;
import com.sun.star.sheet.XCalculatable;
import com.sun.star.uno.XComponentContext;
import com.sun.star.util.XModifiable;

import de.petanqueturniermanager.basesheet.konfiguration.IKonfigurationSheet;
import de.petanqueturniermanager.basesheet.meldeliste.MeldelisteBlockade;
import de.petanqueturniermanager.comp.DokumentKontext;
import de.petanqueturniermanager.comp.GlobalProperties;
import de.petanqueturniermanager.comp.PetanqueTurnierMngrSingleton;
import de.petanqueturniermanager.comp.WorkingSpreadsheet;
import de.petanqueturniermanager.comp.kompatibilitaet.DokumentKompatibilitaet;
import de.petanqueturniermanager.webserver.WebServerManager;
import de.petanqueturniermanager.exception.AltesDokumentException;
import de.petanqueturniermanager.exception.DoppelterNameException;
import de.petanqueturniermanager.exception.GenerateException;
import de.petanqueturniermanager.helper.DocumentPropertiesHelper;
import de.petanqueturniermanager.helper.Lo;
import de.petanqueturniermanager.helper.Neuberechnung;
import de.petanqueturniermanager.helper.LoMainThread;
import de.petanqueturniermanager.helper.RueckgaengigSperre;
import de.petanqueturniermanager.helper.i18n.I18n;
import de.petanqueturniermanager.helper.msgbox.MessageBox;
import de.petanqueturniermanager.helper.msgbox.MessageBoxTypeEnum;
import de.petanqueturniermanager.helper.perflog.PerfLog;
import de.petanqueturniermanager.helper.msgbox.ProcessBox;
import de.petanqueturniermanager.helper.sheet.ControllerLock;
import de.petanqueturniermanager.helper.sheet.SheetHelper;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzManager;
import de.petanqueturniermanager.helper.sheet.blattschutz.BlattschutzRegistry;
import de.petanqueturniermanager.helper.sheet.io.BackUp;
import de.petanqueturniermanager.basesheet.meldeliste.TurnierSystem;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveAusloeser;
import de.petanqueturniermanager.ptmonline.PtmOnlineLiveBeobachter;
import de.petanqueturniermanager.toolbar.TurnierModus;

public abstract class SheetRunner extends Thread {

	private static final Logger logger = LogManager.getLogger(SheetRunner.class);

	static final String VERARBEITUNG_ABGEBROCHEN = "Verarbeitung abgebrochen";
	private final WorkingSpreadsheet workingSpreadsheet;
	private final SheetHelper sheetHelper;
	private final TurnierSystem turnierSystem;
	// package-private: damit SheetRunnerTest den Koordinator austauschen kann.
	// volatile garantiert Sichtbarkeit zwischen Threads.
	// Kein vollständiger Thread-Safety-Mechanismus!
	// Ausreichend, da Setzen nur in Tests vor Start erfolgt.
	static volatile SheetRunnerKoordinator koordinator = new SheetRunnerKoordinator();

	/**
	 * Gesetzt von {@link #start()}, um anzuzeigen dass der Koordinator bereits
	 * vor dem Thread-Start vorgemerkt wurde. Verhindert die Race-Condition zwischen
	 * {@code Thread.start()} und dem eigentlichen {@code run()}-Aufruf, in der
	 * {@code isRunning()} fälschlicherweise {@code false} zurückgibt.
	 */
	private volatile boolean koordinatorVorgekoppelt = false;

	/**
	 * Gesetzt von {@link #startSilent()}: Listener-/Hintergrund-Lauf ohne ProcessBox-Popup
	 * und ohne Busy-MessageBox bei Kollision. Verhalten in {@link #run()} entspricht
	 * dem Listener-Pfad, aber mit asynchroner Ausführung (geschlossene Race über
	 * vorab gesetztes {@code Laeuft}-Flag).
	 */
	private volatile boolean silentBackground = false;

	/**
	 * Gesetzt von {@link #start()}, wenn beim Klick gerade nur ein stiller Hintergrundlauf aktiv war (Sheet-Sync,
	 * Webserver, PTM-Online): Der Thread wartet in {@link #run()} auf dessen Ende, statt sofort „Verarbeitung läuft“
	 * zu melden. Gewartet wird im eigenen Thread, nie auf dem Main-Thread.
	 */
	private volatile boolean wartetAufHintergrundlauf = false;

	/** Höchstens so lange wartet ein Anwender-Lauf auf einen stillen Hintergrundlauf. */
	private static final long MAX_WARTEZEIT_HINTERGRUNDLAUF_MS = 30_000;

	private String logPrefix = null;

	protected String getLogPrefix() {
		return logPrefix;
	}

	private volatile boolean backupDocumentAfterRun;

	/**
	 * Gesetzt von {@link #ohneRueckgaengig()}: {@code doRun()} läuft mit gesperrter Rückgängig-Liste
	 * ({@link RueckgaengigSperre}), z.&nbsp;B. für den automatischen Neuaufbau durch die Sheet-Synchronisation.
	 */
	private volatile boolean ohneRueckgaengig;

	/** Gesetzt von {@link #eingabeschonend()}: {@code doRun()} läuft ohne explizite Neuberechnungen. */
	private volatile boolean eingabeschonend;

	/**
	 * Wird {@code true}, sobald das Dokument während der Laufzeit des Runners disposed wird
	 * (entweder via UNO-Disposing-Listener oder durch eine gefangene {@link DisposedException}).
	 * Verhindert weitere UNO-Aufrufe auf das tote Proxy-Objekt.
	 */
	private volatile boolean documentDisposed = false;

	/**
	 * Gesetzt am Ende von {@link #run()}, wenn {@code doRun()} mit einer nicht als
	 * Abbruch gewerteten Exception fehlgeschlagen ist. Erlaubt Aufrufern, die per
	 * {@code start()}+{@code join()} synchron auf den Runner warten (z.B. der
	 * NotebookLM-Export in {@code ProtocolHandler}), den Erfolg zu prüfen, statt
	 * anschließend blind einen Erfolgsdialog zu zeigen.
	 */
	private volatile boolean istFehlgeschlagen = false;

	private final XEventListener disposingListener = new XEventListener() {
		@Override
		public void disposing(EventObject event) {
			documentDisposed = true;
			logger.debug("Dokument disposed während SheetRunner läuft");
		}
	};

	protected SheetRunner(WorkingSpreadsheet workingSpreadsheet, TurnierSystem spielSystem, String logPrefix) {
		this.workingSpreadsheet = checkNotNull(workingSpreadsheet, "WorkingSpreadsheet==null");
		turnierSystem = checkNotNull(spielSystem, "SpielSystem==null");
		sheetHelper = new SheetHelper(workingSpreadsheet);
		this.logPrefix = logPrefix;
		this.backupDocumentAfterRun = false;
	}

	protected SheetRunner(WorkingSpreadsheet workingSpreadsheet, TurnierSystem spielSystem) {
		this(workingSpreadsheet, spielSystem, null);
	}

	/**
	 * wenn thread is interrupted dann ein Abbruch Exception werfen
	 *
	 * @throws GenerateException
	 */

	public static final void testDoCancelTask() throws GenerateException {
		koordinator.abbrechenPruefen();
	}

	/**
	 * Abbruch-Exception wie aus {@link #testDoCancelTask()}: für Runner, die eine Unterbrechung selbst
	 * erkannt und das Interrupt-Flag dabei verbraucht haben (z.&nbsp;B. {@link InterruptedException} aus
	 * einem blockierenden HTTP-Aufruf, damit die UNO-Aufräumaufrufe nicht auf einem noch unterbrochenen
	 * Thread laufen), und für Code im Runner, bei dem der Anwender per Rückfrage abbricht.
	 */
	public static GenerateException verarbeitungAbgebrochen() {
		return new GenerateException(VERARBEITUNG_ABGEBROCHEN);
	}

	/** Ob die Exception einen Abbruch durch den Anwender (Stop-Knopf) meldet, keinen Fehler. */
	public static boolean istAbbruch(GenerateException e) {
		return VERARBEITUNG_ABGEBROCHEN.equals(e.getMessage());
	}

	public static final void cancelRunner() {
		koordinator.abbrechen();
	}

	public static void addStateChangeListener(Runnable listener) {
		koordinator.addZustandsListener(listener);
	}

	public static void removeStateChangeListener(Runnable listener) {
		koordinator.removeZustandsListener(listener);
	}

	/**
	 * Startet den SheetRunner asynchron als Thread und schließt dabei die Race-Condition,
	 * die zwischen {@code Thread.start()} und dem eigentlichen {@code run()}-Einstieg entsteht:
	 * In diesem Zeitfenster sah {@code isRunning()} fälschlicherweise {@code false}, was
	 * dazu führen konnte, dass der {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncListener}
	 * parallel einen zweiten Runner startete und damit das Prozess-Fenster zweimal öffnete.
	 * <p>
	 * Durch {@link #koordinatorVorgekoppelt} erkennt {@link #run()}, dass der Koordinator
	 * bereits gesetzt wurde, und überspringt die erneute Prüfung.
	 */
	@Override
	public final synchronized void start() {
		verbieteStartInLaufendemRunner();
		switch (koordinator.belegeFuerAnwender()) {
			case BELEGT -> {
				koordinatorVorgekoppelt = true;
				super.start();
			}
			case HINTERGRUNDLAUF_AKTIV -> {
				logger.debug("Warte auf Hintergrundlauf {} vor {}", koordinator.getRunnerName(),
						getClass().getSimpleName());
				wartetAufHintergrundlauf = true;
				super.start();
			}
			case BESETZT -> MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_OK)
					.caption(I18n.get("msg.caption.aktive.verarbeitung"))
					.message(I18n.get("msg.text.verarbeitung.laeuft")).show();
		}
	}

	/**
	 * Startet den Runner asynchron im Hintergrund ohne sichtbare ProcessBox-Animation
	 * und ohne Busy-MessageBox bei Kollision. Vorgesehen für Listener-getriggerte
	 * Refreshes (z.B. Tab-Wechsel zur Rangliste): Der aufrufende UI-Event-Handler
	 * kehrt sofort zurück, sodass LO den Tab-Wechsel ungestört abschließen kann.
	 * <p>
	 * Wie {@link #start()} setzt diese Methode den {@code Laeuft}-Flag synchron vor dem
	 * Thread-Start und schließt damit das Race-Fenster für Doppel-Trigger. Wenn der
	 * Koordinator bereits läuft, wird stillschweigend nichts getan (kein Popup).
	 */
	public final synchronized void startSilent() {
		verbieteStartInLaufendemRunner();
		if (koordinator.belege(true)) {
			koordinatorVorgekoppelt = true;
			silentBackground = true;
			super.start();
		}
	}

	@Override
	public final void run() {
		verbieteStartInLaufendemRunner();
		if (wartetAufHintergrundlauf) {
			koordinatorVorgekoppelt = warteAufHintergrundlauf();
		}
		boolean laueftJetzt = koordinatorVorgekoppelt || !wartetAufHintergrundlauf && !koordinator.getAndSetLaeuft(true);
		if (laueftJetzt) {
			logger.debug("Start SheetRunner");
			long runStartNs = System.nanoTime();
			logger.trace("[FOKUS-TRACE] SheetRunner.run START class={} workingDoc={} silentBackground={} thread={}",
					this.getClass().getSimpleName(),
					de.petanqueturniermanager.comp.ProtocolHandler.beschreibeDokument(
							workingSpreadsheet.getWorkingSpreadsheetDocument()),
					silentBackground, Thread.currentThread().getName());
			PerfLog.log(logger, "[WORKER-TIMING] SheetRunner.run START class={} thread={}",
					this.getClass().getSimpleName(), Thread.currentThread().getName());
			registerDisposingListener();
			koordinator.setRunner(this);
			koordinator.benachrichtigeListener(); // Menü deaktivieren
			boolean isFehler = false;

			// Vor-Lauf-Modified-Zustand erfassen, BEVOR der ControllerLock (Paint-Lock) und
			// irgendwelche Schreibvorgänge laufen. Für transparente Läufe wird er unten – nach
			// dem unlockControllers() – wiederhergestellt (siehe istModifiedFlagTransparent()).
			final boolean docModifiedVorRun = istModifiedFlagTransparent() && istDokumentModified();

			// Renderpfad des Calc-Dokuments für die Dauer des Laufs sperren: LO
			// unterdrückt das Repaint zwischen den (potentiell hunderten) UNO-
			// Property-Writes. Auf Windows mit D3D-Backend ist das die Schutzklammer
			// gegen native Renderer-Crashes (scfiltlo / D3DScreenUpdateManager,
			// nachgewiesen via Minidump beim Anwender). Der Lock umschließt
			// bewusst auch das finally – endCommandScope() macht den Großteil
			// der Protect/Unprotect- und CellStyle-Last und muss ebenfalls unter
			// dem Lock laufen.
			try (ControllerLock _ = ControllerLock.lock(workingSpreadsheet.getWorkingSpreadsheetDocument())) {
				try {
					if (koordinatorVorgekoppelt && !silentBackground) {
						processBox().run(); // Nur Menü-Aktionen: ProcessBox animieren und sichtbar halten
					}
					// DokumentKontext setzen: Leser wie TurnierModus nehmen das ThreadLocal vorrangig vor einem
					// Fallback ohne Dokumentbezug, damit sie – auch schon in updateKonfigurationSheet(), nicht erst
					// in doRun() – dieses Dokument meinen, wenn gerade ein anderes den UI-Fokus hält (z.B.
					// während des Anlegens eines neuen Turniers).
					DokumentKontext.mitKontextWerfend(workingSpreadsheet.getWorkingSpreadsheetDocument(), () -> {
						// Vor jeder Änderung: nicht mehr aktualisierbare Dokumente brechen ab, migrierbare werden umgestellt.
						if (turnierSystem != TurnierSystem.KEIN && isDocumentAlive()) {
							DokumentKompatibilitaet.stelleAktualisierbarSicher(workingSpreadsheet);
						}
						if (turnierSystem != TurnierSystem.KEIN && isUpdateKonfigurationSheetBeforeDoRun()
								&& isDocumentAlive()) {
							updateKonfigurationSheet();
						}
						// Lazy-Unprotect-Scope öffnen: ein einziges entsperren/schuetzen pro Kommando
						// statt mehrfaches Toggle in jeder Sub-Operation. Echte Entsperrung passiert
						// erst beim ersten Style-/CF-Trigger (ConditionalFormatHelper / RangeHelper.clearRange).
						if (isBlattschutzScopeBeforeDoRun() && turnierSystem != TurnierSystem.KEIN
								&& TurnierModus.get().istAktiv(workingSpreadsheet)) {
							BlattschutzRegistry.fuer(turnierSystem)
									.ifPresent(k -> BlattschutzManager.get().beginCommandScope(k, workingSpreadsheet));
						}
						if (!benoetigtLebendesDokument() || isDocumentAlive()) {
							fuehreDoRunAus();
							if (isDocumentAlive()) {
								WebServerManager.get().sseRefreshSenden(workingSpreadsheet);
								// Während des Runners eingetroffene Modify-Events wurden vom Listener
								// zwar als dirty markiert, aber nicht eingeplant. Hier nachholen,
								// damit kein Benutzer-Event verloren geht.
								WebServerManager.get().getModifyListener().markDirtyAndSchedule();
								if (this instanceof PtmOnlineLiveAusloeser) {
									PtmOnlineLiveBeobachter.anstossen(workingSpreadsheet.getWorkingSpreadsheetDocument());
								}
							}
						}
					});
				} catch (DisposedException e) {
					documentDisposed = true;
					// Aus UI-Sicht ein sauberer Abbruch (kein ERROR-Log), aber die eigentliche
					// Arbeit wurde nicht abgeschlossen – für start()+join()-Aufrufer wie den
					// NotebookLM-Export zählt das als Fehlschlag (isLetzterLaufFehlgeschlagen()).
					istFehlgeschlagen = true;
					logger.debug("Dokument disposed während SheetRunner – sauberer Abbruch", e);
				} catch (AltesDokumentException e) {
					istFehlgeschlagen = true;
					if (silentBackground) {
						// Hintergrundlauf (z. B. Tabwechsel): kein Dialog bei jedem Tabwechsel.
						logger.info("Altes Dokument, Hintergrundlauf {} übersprungen", getClass().getSimpleName());
					} else {
						handleGenerateException(e);
					}
				} catch (DoppelterNameException e) {
					istFehlgeschlagen = true;
					if (silentBackground) {
						// Hintergrundlauf: Infoleiste statt Meldung, bis der Name bereinigt ist.
						getLogger().warn(e.getMessage());
						MeldelisteBlockade.gemeldet(workingSpreadsheet, e);
					} else {
						handleGenerateException(e);
					}
				} catch (GenerateException e) {
					istFehlgeschlagen = true;
					handleGenerateException(e);
				} catch (Exception e) {
					if (!isDocumentAlive()) {
						// Dokument wurde während des Laufs geschlossen: die UNO-Bridge wirft dann
						// teils eine generische com.sun.star.uno.RuntimeException (keine
						// DisposedException). Kein echter Fehler → sauberer Abbruch wie bei
						// DisposedException, damit kein ERROR-Log entsteht (z.B. async
						// SpielplanFormatiererSheetRunner beim Test-/Fenster-Teardown).
						documentDisposed = true;
						istFehlgeschlagen = true;
						logger.debug("Dokument disposed während SheetRunner (generische UNO-Exception) – sauberer Abbruch", e);
					} else {
						isFehler = true;
						processBox().fehler(I18n.get("processbox.interner.fehler", e.getClass().getName())).fehler(e.getMessage())
								.fehler(I18n.get("processbox.log.hinweis"));
						getLogger().error(e.getMessage(), e);
					}
				} finally {
					istFehlgeschlagen = istFehlgeschlagen || isFehler;
					try {
						// Lazy-Unprotect-Scope schließen: wenn unterwegs entsperrt wurde, jetzt einmal schützen.
						// Idempotent (No-Op falls kein Scope offen war), eigene try/finally-Robustheit im Manager.
						// Noch als laufend markiert: Ein folgender Lauf (z. B. der PTM-Online-Beobachter) würde
						// sonst schon schreiben, während dieser Lauf die Blätter wieder sperrt – setFormulaArray
						// & Co. scheitern dann mit einer leeren RuntimeException (Bereich nicht editierbar).
						if (isCloseBlattschutzScopeAfterDoRun()) {
							BlattschutzManager.get().endCommandScope();
						}
					} finally {
						koordinator.setLaeuft(false); // in jedem Fall zurücksetzen, sonst bleibt PTM gesperrt
					}
					koordinator.setRunner(null);
					koordinator.benachrichtigeListener(); // Menü reaktivieren
					if (documentDisposed) {
						logger.debug("SheetRunner-Cleanup: Dokument bereits disposed, keine UI-Updates");
					} else if ((koordinatorVorgekoppelt && !silentBackground) || isFehler) {
						// Menü-Aktion oder Fehler: ProcessBox-Fenster sichtbar zeigen
						if (isFehler) {
							processBox().visible().fehler(I18n.get("processbox.fehler.status")).ready();
						} else {
							processBox().visibleWennAutomatisch().info(I18n.get("processbox.fertig.status")).ready();
						}
					} else if (silentBackground) {
						// Ein Hintergrundlauf darf den Auto-Close-Timer eines sichtbaren Kommando-Logs nicht verlängern.
						logger.debug("{}: {}", logPrefix, I18n.get("processbox.fertig.status"));
					} else {
						processBox().info(I18n.get("processbox.fertig.status"));
					}
					if (isDocumentAlive()) {
						try {
							getxCalculatable().enableAutomaticCalculation(true); // falls abgeschaltet wurde
						} catch (DisposedException e) {
							documentDisposed = true;
							logger.debug("Dokument disposed bei enableAutomaticCalculation", e);
						}
					}
				}
			}
			// Während des Laufs koaleszierte TurnierEvents jetzt einmal feuern.
			// isRunning() ist hier bereits false (im finally gesetzt), der Dispatch
			// erfolgt über AsyncCallback auf den LO-Main-Thread und kollidiert daher
			// nicht mit den Aufräumarbeiten dieses Worker-Threads.
			if (isDocumentAlive()) {
				try {
					PetanqueTurnierMngrSingleton.flushPendingTurnierEvent();
				} catch (RuntimeException e) {
					getLogger().warn("Fehler beim flushPendingTurnierEvent: " + e.getMessage(), e);
				}
			}
			if (isDocumentAlive()) {
				try {
					autoSave();
					if (!isFehler && backupDocumentAfterRun) {
						backUpDocument("2"); // after run
					}
				} catch (DisposedException e) {
					documentDisposed = true;
					logger.debug("Dokument disposed während Post-Run-Operationen", e);
				} catch (Exception e) {
					getLogger().warn("Fehler bei Post-Run-Operationen: " + e.getMessage(), e);
				}
			}
			unregisterDisposingListener();

			if (istModifiedFlagTransparent() && isDocumentAlive()) {
				// Der ControllerLock ist hier bereits freigegeben → das beim unlockControllers()
				// nachgeholte, Paint-Lock-aufgeschobene SetDocumentModified() wurde angewandt.
				// Erst JETZT lässt sich der Vor-Lauf-Zustand verlässlich wiederherstellen, damit
				// ein reiner Formatier-/Tab-Wechsel-Lauf das Dokument nicht als geändert markiert.
				setzeDokumentModified(docModifiedVorRun);
			}

			if (istTurnierModusAutomatikAusloeser()) {
				// Fire-and-forget: kein Warten auf den Main-Thread – Aufrufer mit start()+join()
				// können selbst auf dem Main-Thread blockieren (Deadlock-Gefahr).
				LoMainThread.post(getxContext(), this::aktiviereTurnierModusAutomatisch);
			}

			// Hinweis: ehemals folgte hier ein fokussiereArbeitsDokument()-Aufruf,
			// der via XFrame.activate() + XTopWindow.toFront() aus dem Worker-Thread
			// den Fokus auf das Arbeits-Dokument zurückbringen sollte. Auf Wayland
			// führt dieser UNO-Call auf Frame-/Top-Window-Objekte vom Nicht-Main-
			// Thread reproduzierbar zu LO-Crashes (siehe Vorfall-Logs vom 22.05.2026).
			// Stabilität wird höher gewichtet als die Fokus-Korrektur — die Folge
			// (Fokus springt nach Sheet-Operationen auf das älteste sichtbare
			// Calc-Fenster, nicht auf das bearbeitete Doc) ist als bekannte
			// Einschränkung in README.md dokumentiert.

			long gesamtMs = (System.nanoTime() - runStartNs) / 1_000_000L;
			PerfLog.log(logger, "[WORKER-TIMING] SheetRunner.run ENDE class={} dauer={} ms fehler={}",
					this.getClass().getSimpleName(), gesamtMs, isFehler);

		} else {
			MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_OK)
					.caption(I18n.get("msg.caption.aktive.verarbeitung"))
					.message(I18n.get("msg.text.verarbeitung.laeuft")).show();
		}
	}

	private boolean warteAufHintergrundlauf() {
		try {
			return koordinator.warteUndBelege(MAX_WARTEZEIT_HINTERGRUNDLAUF_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			logger.warn("Warten auf Hintergrundlauf unterbrochen: {}", getClass().getSimpleName(), e);
			return false;
		}
	}

	/**
	 * Ein SheetRunner darf nicht aus einem laufenden SheetRunner heraus gestartet werden – weder per
	 * {@link #start()}/{@link #startSilent()} noch per direktem {@link #run()}. Der Koordinator lässt nur
	 * einen Lauf zu: Der innere würde abgelehnt oder still übersprungen, und der Aufrufer liefe weiter, als
	 * wäre die Arbeit erledigt ({@code join()} auf den nie gestarteten Thread kehrt sofort zurück). Das ist
	 * ein Programmierfehler; stattdessen die Arbeit synchron aufrufen (öffentliche Methode, auf die
	 * {@code doRun()} delegiert).
	 *
	 * @throws IllegalStateException wenn der aufrufende Thread gerade einen SheetRunner-Lauf ausführt
	 */
	private void verbieteStartInLaufendemRunner() {
		if (koordinator.fuehrtLaufAus(Thread.currentThread())) {
			throw new IllegalStateException(I18n.get("processbox.fehler.runner.verschachtelt",
					getClass().getSimpleName(), koordinator.getRunnerName()));
		}
	}

	private void fuehreDoRunAus() throws GenerateException {
		RueckgaengigSperre.Aktion lauf = ohneRueckgaengig
				? () -> RueckgaengigSperre.ohneRueckgaengig(workingSpreadsheet.getWorkingSpreadsheetDocument(),
						this::doRun)
				: this::doRun;
		if (eingabeschonend) {
			Neuberechnung.eingabeschonend(lauf::ausfuehren);
		} else {
			lauf.ausfuehren();
		}
	}

	/**
	 * Der Lauf darf eine gerade laufende Zelleingabe des Anwenders nicht abbrechen (automatischer Hintergrundlauf
	 * während der Ergebniserfassung): explizite Neuberechnungen entfallen, die automatische Berechnung bleibt an
	 * (siehe {@link Neuberechnung}). Auch das angezeigte Blatt wechselt der Lauf nicht.
	 */
	public SheetRunner eingabeschonend() {
		eingabeschonend = true;
		return this;
	}

	/**
	 * Der Lauf soll nicht in der Rückgängig-Liste des Dokuments landen (automatischer Neuaufbau, den der Anwender
	 * nicht selbst ausgelöst hat).
	 */
	public SheetRunner ohneRueckgaengig() {
		ohneRueckgaengig = true;
		return this;
	}

	/**
	 * Führt die Arbeit dieses Runners synchron im bereits laufenden SheetRunner des aufrufenden Threads aus – ohne
	 * eigenen Lauf, Koordinator, Blattschutz-Scope oder Nachlauf (diese stellt der äußere Runner). Für generische
	 * Aufrufer wie den {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncNachzieher}, die nur eine
	 * Runner-Fabrik kennen; ein verschachteltes {@link #start()} wäre unzulässig.
	 */
	public final void fuehreInLaufendemRunnerAus() throws GenerateException {
		doRun();
	}

	public SheetRunner backupDocumentAfterRun() {
		backupDocumentAfterRun = true;
		return this;
	}

	/**
	 * prüft ob ein Turnier vorhanden. Wenn nicht dann Fehlermeldung und Exception. Abbruch.
	 * 
	 * @return
	 * @throws GenerateException
	 */
	public SheetRunner testTurnierVorhanden() throws GenerateException {
		TurnierSystem turnierSystemAusDocument = new DocumentPropertiesHelper(workingSpreadsheet)
				.getTurnierSystemAusDocument();

		if (turnierSystemAusDocument == TurnierSystem.KEIN) {
			MessageBox.from(workingSpreadsheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.kein.turnier.dok"))
					.message(I18n.get("msg.text.kein.turnier")).show();
			throw new GenerateException(VERARBEITUNG_ABGEBROCHEN);
		}
		return this;
	}

	/**
	 * Prüft ob das Dokument kein Turnier eines <em>anderen</em> Typs enthält. Wird vor
	 * „Neues Turnier"-/Testdaten-Befehlen aufgerufen, damit User-Klicks in der nun dauerhaft
	 * aktiven Toolbar (siehe LO-Bug tdf#172207-Workaround) kein bestehendes Turnier eines
	 * fremden Systems überschreiben.
	 * <p>
	 * Ein bereits vorhandenes Turnier <em>desselben</em> Typs ist hier ausdrücklich erlaubt –
	 * dieser Fall wird anschließend in {@code doRun()} über den
	 * {@link de.petanqueturniermanager.helper.NewTestDatenValidator} mit einer Ja/Nein-Abfrage
	 * („Daten überschreiben?") behandelt.
	 *
	 * @throws GenerateException wenn ein Turnier eines anderen Typs bereits vorhanden ist
	 */
	public SheetRunner testKeinAnderesTurnierVorhanden() throws GenerateException {
		TurnierSystem turnierSystemAusDocument = new DocumentPropertiesHelper(workingSpreadsheet)
				.getTurnierSystemAusDocument();
		if (turnierSystemAusDocument != TurnierSystem.KEIN && turnierSystemAusDocument != getTurnierSystem()) {
			MessageBox.from(workingSpreadsheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.turnier.bereits.vorhanden"))
					.message(I18n.get("msg.text.turnier.bereits.vorhanden",
							turnierSystemAusDocument.getBezeichnung()))
					.show();
			throw new GenerateException(VERARBEITUNG_ABGEBROCHEN);
		}
		return this;
	}

	/**
	 * Prüft ob das Dokument das erwartete Turniersystem hat ODER noch keins
	 * (= darf von „Neues Turnier"-Befehlen überschrieben werden ist Sache des
	 * separaten {@link #testKeinAnderesTurnierVorhanden}). Schützt vor System-Mismatch
	 * bei normalen Aktionen wie „Spielrunde", „Rangliste" usw.
	 *
	 * @param erwartet Erwartetes Turniersystem; muss != {@code KEIN} sein
	 * @throws GenerateException wenn das Doc kein Turnier hat oder das falsche
	 */
	public SheetRunner testTurnierSystem(TurnierSystem erwartet) throws GenerateException {
		TurnierSystem turnierSystemAusDocument = new DocumentPropertiesHelper(workingSpreadsheet)
				.getTurnierSystemAusDocument();
		if (turnierSystemAusDocument != erwartet) {
			MessageBox.from(workingSpreadsheet.getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.falsches.turniersystem"))
					.message(I18n.get("msg.text.falsches.turniersystem",
							erwartet.getBezeichnung(),
							turnierSystemAusDocument.getBezeichnung()))
					.show();
			throw new GenerateException(VERARBEITUNG_ABGEBROCHEN);
		}
		return this;
	}

	/**
	 * https://api.libreoffice.org/docs/idl/ref/interfacecom_1_1sun_1_1star_1_1frame_1_1XStorable.html#af5d1fdcbfe78592afb590a4c244acf20
	 * https://wikinew.openoffice.org/wiki/Documentation/DevGuide/Spreadsheets/Saving_Spreadsheet_Documents#Storing
	 */

	public SheetRunner backUpDocument() {
		backUpDocument("1"); // before run
		return this;
	}

	private void backUpDocument(String backupPrefix) {
		if (GlobalProperties.get().isCreateBackup()) {
			BackUp.from(workingSpreadsheet).prefix1(backupPrefix).prefix2(logPrefix).doBackUp();
		}
	}

	/**
	 * Überschreibbar für Runner, deren {@link #doRun()} nicht auf ein konkretes
	 * Calc-Dokument angewiesen ist (z.B. {@code DirectUpdate}: lädt/installiert die
	 * Extension unabhängig vom aktuell fokussierten Fenster). Default {@code true}
	 * erhält das bisherige Verhalten für alle dokumentgebundenen Runner.
	 */
	protected boolean benoetigtLebendesDokument() {
		return true;
	}

	/**
	 * Prüft, ob das zugrundeliegende UNO-Dokument noch lebt. Kombiniert den intern via
	 * Disposing-Listener gesetzten Flag mit einem leichten UNO-Probe-Aufruf, damit auch
	 * Dispose-Ereignisse erkannt werden, die zwischen Listener-Registrierung und Lauf
	 * passieren oder bei denen der Listener nicht zustande kam.
	 */
	private boolean isDocumentAlive() {
		if (documentDisposed) {
			return false;
		}
		try {
			var doc = workingSpreadsheet.getWorkingSpreadsheetDocument();
			if (doc == null) {
				return false;
			}
			doc.getSheets();
			return true;
		} catch (com.sun.star.uno.RuntimeException e) {
			// Beim Schließen des Dokuments wirft die UNO-Bridge statt einer DisposedException
			// teils eine generische com.sun.star.uno.RuntimeException (leere Message). Beides
			// bedeutet: Dokument nicht mehr nutzbar. Als disposed behandeln – die Probe darf
			// niemals propagieren.
			documentDisposed = true;
			return false;
		}
	}

	private void registerDisposingListener() {
		try {
			XComponent xComp = Lo.qi(XComponent.class, workingSpreadsheet.getWorkingSpreadsheetDocument());
			if (xComp != null) {
				xComp.addEventListener(disposingListener);
			}
		} catch (DisposedException e) {
			documentDisposed = true;
		} catch (Exception e) {
			logger.debug("Konnte Disposing-Listener nicht registrieren", e);
		}
	}

	private void unregisterDisposingListener() {
		try {
			XComponent xComp = Lo.qi(XComponent.class, workingSpreadsheet.getWorkingSpreadsheetDocument());
			if (xComp != null) {
				xComp.removeEventListener(disposingListener);
			}
		} catch (DisposedException e) {
			// Dokument bereits weg – nichts zu tun
		} catch (Exception e) {
			logger.debug("Konnte Disposing-Listener nicht entfernen", e);
		}
	}

	private void autoSave() {
		if (istModifiedFlagTransparent()) {
			// Transparente Läufe (reiner Spielplan-Formatierer beim Tab-Wechsel) dürfen das
			// Dokument niemals speichern – sie verändern den Speicher-Zustand nicht.
			return;
		}
		if (silentBackground) {
			// Stille Hintergrundläufe (PTM-Online, Webserver, Sheet-Sync) speichern nie: Das Modified-Flag
			// stammt meist von der Zelleingabe des Anwenders, sonst würde bei jeder Eingabe gespeichert.
			return;
		}
		if (!GlobalProperties.get().isAutoSave()) {
			return;
		}
		// Nur speichern, wenn der Lauf das Dokument tatsächlich verändert hat. Idempotente bzw.
		// reine Infrastruktur-Läufe (z.B. der Spielplan-Formatierer oder ein Sheet-Sync-Verify
		// beim Tab-Wechsel) lassen das Modified-Flag über ohneModifiedFlag() auf false – dann gibt
		// es nichts zu sichern und eine Phantom-Speicherung bei jedem Tab-Wechsel unterbleibt.
		if (!istDokumentModified()) {
			return;
		}
		BackUp.from(workingSpreadsheet).doSave();
	}

	/**
	 * Hook für „transparente" Läufe, die den Modified-/Speicher-Zustand des Dokuments NICHT
	 * verändern dürfen – z.B. der {@code SpielplanFormatiererSheetRunner}, der bei jedem
	 * Tab-Wechsel rein formatierend (Zebra + editierbare-Felder-CF) läuft. Für solche Läufe
	 * wird (a) {@link #autoSave()} unterdrückt und (b) der Modified-Flag-Zustand von vor dem
	 * Lauf in {@link #run()} <em>nach</em> dem Freigeben des {@link ControllerLock}
	 * wiederhergestellt.
	 * <p>
	 * <b>Warum erst nach dem Unlock?</b> Unter aktivem {@link ControllerLock} hält LibreOffice
	 * einen Paint-Lock ({@code ScModelObj::lockControllers()} → {@code LockPaint()}). Solange
	 * der greift, schiebt {@code ScDocShell::SetDocumentModified()} jede Markierung nur in
	 * {@code m_pPaintLockData} auf und kehrt sofort zurück; erst {@code UnlockPaint} ruft beim
	 * Entsperren erneut {@code SetDocumentModified()}. Ein {@code setModified(false)}
	 * <em>innerhalb</em> des Locks (wie {@code DocumentPropertiesHelper.ohneModifiedFlag()})
	 * wird dadurch beim Unlock wieder überschrieben. Deshalb muss der Vor-Lauf-Zustand erst
	 * nach dem Unlock zurückgesetzt werden.
	 *
	 * @return {@code false} (Standard); transparente Runner überschreiben mit {@code true}
	 */
	protected boolean istModifiedFlagTransparent() {
		return false;
	}

	private boolean istDokumentModified() {
		XModifiable xModifiable = Lo.qi(XModifiable.class, workingSpreadsheet.getWorkingSpreadsheetDocument());
		return xModifiable != null && xModifiable.isModified();
	}

	private void setzeDokumentModified(boolean modified) {
		XModifiable xModifiable = Lo.qi(XModifiable.class, workingSpreadsheet.getWorkingSpreadsheetDocument());
		if (xModifiable == null || xModifiable.isModified() == modified) {
			return;
		}
		try {
			xModifiable.setModified(modified);
		} catch (com.sun.star.beans.PropertyVetoException e) {
			logger.warn("Modified-Flag konnte nicht auf {} gesetzt werden", modified, e);
		}
	}

	protected void handleGenerateException(GenerateException e) {
		if (istAbbruch(e)) {
			processBox().info(I18n.get("msg.text.verarbeitung.abgebrochen"));
			MessageBox.from(getxContext(), MessageBoxTypeEnum.WARN_OK)
					.caption(I18n.get("msg.caption.abbruch"))
					.message(I18n.get("msg.text.verarbeitung.abgebrochen")).show();
		} else {
			processBox().fehler(e.getMessage());
			if (e.istNurWarnung()) {
				// Erwartbare Eingabe-Validierung (Anwender muss selbst etwas korrigieren),
				// kein Plugin-Fehler – daher nur als Warnung protokollieren, nicht als ERROR.
				getLogger().warn(e.getMessage());
			} else {
				getLogger().error(e.getMessage(), e);
			}
			MessageBox.from(getxContext(), MessageBoxTypeEnum.ERROR_OK)
					.caption(I18n.get("msg.caption.fehler"))
					.message(e.getMessage()).show();
		}
	}

	protected abstract IKonfigurationSheet getKonfigurationSheet();

	/**
	 * Hintergrundläufe mit einer reinen Lesephase können den Scope erst vor einer tatsächlichen
	 * Dokumentänderung öffnen. Der zentrale finally-Block schließt auch diesen expliziten Scope.
	 */
	protected boolean isBlattschutzScopeBeforeDoRun() {
		return true;
	}

	/** Ein Lauf mit bedarfsabhängigem Scope darf ohne eigenen Scope keinen äußeren Scope schließen. */
	protected boolean isCloseBlattschutzScopeAfterDoRun() {
		return true;
	}

	/**
	 * Steuert, ob {@link #updateKonfigurationSheet()} VOR {@code doRun()} aufgerufen wird.
	 * <p>
	 * Standardmäßig {@code true} – bestehende Turniersysteme ändern ihr Verhalten nicht.
	 * Subklassen, die in {@code doRun()} einen Bestätigungsdialog zeigen, können {@code false}
	 * zurückgeben und {@link #getKonfigurationSheet()}{@code .update()} selbst nach der
	 * Bestätigung aufrufen.
	 */
	protected boolean isUpdateKonfigurationSheetBeforeDoRun() {
		return true;
	}

	private void updateKonfigurationSheet() throws GenerateException {
		IKonfigurationSheet konfigurationSheet = getKonfigurationSheet();
		if (konfigurationSheet != null) {
			konfigurationSheet.update();
		}
	}

	public Logger getLogger() {
		return LogManager.getLogger(this.getClass());
	}

	protected abstract void doRun() throws GenerateException;

	public SheetHelper getSheetHelper() throws GenerateException {
		SheetRunner.testDoCancelTask();
		return sheetHelper;
	}

	public XComponentContext getxContext() {
		return getWorkingSpreadsheet().getxContext();
	}

	public XCalculatable getxCalculatable() {
		return getWorkingSpreadsheet().getxCalculatable();
	}

	/**
	 * Nur erfolgreiche Benutzer-Aktionen (Menü/Toolbar via {@link #start()}) schalten den
	 * Turniermodus automatisch ein – Hintergrundläufe wie der Tabwechsel-Refresh nicht, sonst
	 * würde ein manuell ausgeschalteter Turniermodus schon beim nächsten Tabwechsel zurückkehren.
	 */
	private boolean istTurnierModusAutomatikAusloeser() {
		return koordinatorVorgekoppelt && !silentBackground && !istFehlgeschlagen && !documentDisposed
				&& isDocumentAlive();
	}

	/**
	 * Läuft auf dem LO-Main-Thread. Betrifft nur das Dokument dieses Runners, nie das
	 * gerade fokussierte. Startet inzwischen ein neuer Lauf, wird übersprungen – dessen Ende
	 * prüft erneut.
	 */
	private void aktiviereTurnierModusAutomatisch() {
		if (isRunning() || !isDocumentAlive()) {
			return;
		}
		if (TurnierModus.get().aktiviereAutomatischFallsNoetig(workingSpreadsheet)) {
			koordinator.benachrichtigeListener(); // Turniermodus-Haken in der Toolbar aktualisieren
		}
	}

	public static boolean isRunning() {
		return koordinator.isRunning();
	}

	/**
	 * Für Hintergrund-Leser außerhalb eines Laufs: Stand vor dem Lesen merken und danach mit
	 * {@link #unveraendertSeit(long)} prüfen, ob zwischendurch ein Runner geschrieben haben kann.
	 *
	 * @return leer, solange ein Lauf aktiv ist
	 */
	public static OptionalLong ruhenderLaufStand() {
		return koordinator.ruhenderLaufStand();
	}

	/** Ob seit {@code stand} (aus {@link #ruhenderLaufStand()}) kein Lauf begonnen hat und keiner aktiv ist. */
	public static boolean unveraendertSeit(long stand) {
		return koordinator.unveraendertSeit(stand);
	}

	/**
	 * @return {@code true}, wenn der (bereits abgeschlossene) Lauf mit einer Exception
	 *         fehlgeschlagen ist. Nur nach {@code start()}+{@code join()} aussagekräftig.
	 */
	public boolean isLetzterLaufFehlgeschlagen() {
		return istFehlgeschlagen;
	}

	/**
	 * Signalisiert, dass das nächste {@code selectionChanged}-Ereignis zur Rangliste
	 * vom {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncListener}
	 * ignoriert werden soll.
	 * <p>
	 * Muss direkt nach {@code getSheetHelper().setActiveSheet(sheet)} aufgerufen werden,
	 * wenn das Sheet die Rangliste ist. LibreOffice feuert {@code selectionChanged}
	 * asynchron – das Ereignis kann nach {@code setLaeuft(false)} ankommen und würde
	 * sonst einen unerwünschten zweiten Neuaufbau auslösen.
	 */
	public static void unterdrückeNaechstesSelectionChange() {
		koordinator.unterdrückeNaechstesSelectionChange();
	}

	/**
	 * Liest und löscht das Unterdrückungs-Flag atomar.
	 * Wird vom {@link de.petanqueturniermanager.helper.sheetsync.SheetSyncListener} genutzt.
	 *
	 * @return {@code true} wenn das nächste selectionChanged ignoriert werden soll
	 */
	public static boolean consumeSelectionChangeSuppression() {
		return koordinator.consumeSelectionChangeSuppression();
	}

	// for mocking
	public void processBoxinfo(String i18nKey, Object... args) {
		processBox().info(I18n.get(i18nKey, args));
	}

	public ProcessBox processBox() {
		logger.debug("processBox() angefordert (Thread={}, dokument={})",
				Thread.currentThread().getName(), workingSpreadsheet.getWorkingSpreadsheetDocument());
		return ProcessBox.from().prefix(logPrefix);
	}

	/**
	 * @return the workingSpreadsheet
	 */
	public WorkingSpreadsheet getWorkingSpreadsheet() {
		return workingSpreadsheet;
	}

	/**
	 * @return the TurnierSystem
	 */
	public final TurnierSystem getTurnierSystem() {
		return turnierSystem;
	}
}
