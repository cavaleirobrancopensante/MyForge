package forge.web;

import org.tinylog.Level;
import org.tinylog.format.MessageFormatter;
import org.tinylog.provider.ContextProvider;
import org.tinylog.provider.LoggingProvider;
import org.tinylog.provider.NopContextProvider;

import java.util.function.Supplier;

/**
 * Writes Forge's warnings to the browser's console when Forge runs inside a page. The usual provider asks Java which class is logging.
 * In the page's Java runtime that sometimes fails, and its error then ends the work that was being logged. play/pages/build.py makes
 * this one a service in the page's jar alone, so no other Forge uses it.
 */
public final class PageLoggingProvider implements LoggingProvider {
    private static final Level LEAST = Level.valueOf(System.getProperty("forge.page.log", "WARN"));

    private final ContextProvider context = new NopContextProvider();

    @Override
    public ContextProvider getContextProvider() {
        return context;
    }

    @Override
    public Level getMinimumLevel() {
        return LEAST;
    }

    @Override
    public Level getMinimumLevel(final String tag) {
        return LEAST;
    }

    @Override
    public boolean isEnabled(final int depth, final String tag, final Level level) {
        return level.ordinal() >= LEAST.ordinal();
    }

    @Override
    public boolean isEnabled(final String loggerClassName, final String tag, final Level level) {
        return level.ordinal() >= LEAST.ordinal();
    }

    @Override
    public void log(final int depth, final String tag, final Level level, final Throwable exception, final MessageFormatter formatter,
            final Object obj, final Object... arguments) {
        if (level.ordinal() < LEAST.ordinal()) {
            return;
        }
        final Object said = obj instanceof Supplier<?> s ? s.get() : obj;
        final StringBuilder line = new StringBuilder("[").append(level).append("] ");
        line.append(formatter == null || arguments == null || arguments.length == 0 ? said : formatter.format(String.valueOf(said), arguments));
        for (Throwable t = exception; t != null; t = t.getCause()) {
            line.append("\n  ").append(t);
            for (final StackTraceElement e : t.getStackTrace()) {
                line.append("\n    at ").append(e.getClassName()).append('.').append(e.getMethodName());
            }
        }
        System.out.println(line);
    }

    @Override
    public void log(final String loggerClassName, final String tag, final Level level, final Throwable exception, final MessageFormatter formatter,
            final Object obj, final Object... arguments) {
        log(0, tag, level, exception, formatter, obj, arguments);
    }

    @Override
    public void shutdown() {
    }
}
