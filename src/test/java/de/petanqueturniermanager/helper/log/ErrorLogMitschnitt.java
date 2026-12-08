/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.helper.log;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

/**
 * Schneidet in Unit-Tests alle ERROR-/FATAL-Logs des Plugins mit, solange die Instanz offen ist.
 * <p>
 * Gedacht für Regressionstests, die sicherstellen, dass ein regulärer Ablauf keine Fehler loggt:
 *
 * <pre>
 * try (var mitschnitt = ErrorLogMitschnitt.starte()) {
 *     ...
 *     assertThat(mitschnitt.meldungen()).isEmpty();
 * }
 * </pre>
 */
public final class ErrorLogMitschnitt implements AutoCloseable {

	private static final String PLUGIN_LOGGER_PRAEFIX = "de.petanqueturniermanager";

	private final LoggerContext context;
	private final MitschnittAppender appender;

	private ErrorLogMitschnitt() {
		context = (LoggerContext) LogManager.getContext(false);
		appender = new MitschnittAppender();
		appender.start();
		Configuration config = context.getConfiguration();
		config.addAppender(appender);
		config.getRootLogger().addAppender(appender, Level.ERROR, null);
		context.updateLoggers();
	}

	public static ErrorLogMitschnitt starte() {
		return new ErrorLogMitschnitt();
	}

	/**
	 * @return die bisher mitgeschnittenen Meldungen im Format {@code Loggername - Meldung}
	 */
	public List<String> meldungen() {
		return appender.meldungen.stream().toList();
	}

	@Override
	public void close() {
		Configuration config = context.getConfiguration();
		config.getRootLogger().removeAppender(appender.getName());
		config.getAppenders().remove(appender.getName());
		context.updateLoggers();
		appender.stop();
	}

	private static final class MitschnittAppender extends AbstractAppender {

		private final ConcurrentLinkedQueue<String> meldungen = new ConcurrentLinkedQueue<>();

		private MitschnittAppender() {
			super("ptm-unit-test-error-mitschnitt", (Filter) null,
					PatternLayout.newBuilder().withPattern("%m").build(), true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent event) {
			String loggerName = event.getLoggerName();
			if (event.getLevel().isMoreSpecificThan(Level.ERROR) && loggerName != null
					&& loggerName.startsWith(PLUGIN_LOGGER_PRAEFIX)) {
				meldungen.add(loggerName + " - " + event.getMessage().getFormattedMessage());
			}
		}
	}
}
