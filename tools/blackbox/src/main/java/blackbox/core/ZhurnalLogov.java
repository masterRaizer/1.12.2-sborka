package blackbox.core;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;

/** Copies warnings and errors into the journal, so they stand next to what the player was doing. */
public final class ZhurnalLogov extends AbstractAppender {
    private long second;
    private int inSecond;

    private ZhurnalLogov() { super("BlackBox", null, null); }

    static void install() {
        try {
            ZhurnalLogov a = new ZhurnalLogov();
            a.start();
            LoggerContext c = (LoggerContext) LogManager.getContext(false);
            c.getConfiguration().getRootLogger().addAppender(a, Level.WARN, null);
            c.updateLoggers();
        } catch (Throwable t) {
            BB.line("Ошибки из лога в журнал не попадут: " + t);
        }
    }

    /** Where the memory ran out first; the later errors are only echoes. */
    private void firstOom(Throwable t) {
        if (oomSaved) return;
        oomSaved = true;
        StringBuilder s = new StringBuilder(t.toString()).append('\n');
        for (StackTraceElement f : t.getStackTrace()) s.append("\tat ").append(f).append('\n');
        BB.file("pamyat.txt", s.toString());
    }
    private boolean oomSaved;

    @Override public void append(LogEvent e) {
        try {
            Throwable t = e.getThrown();
            String m = e.getMessage() == null ? "" : e.getMessage().getFormattedMessage();
            for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) if (c instanceof OutOfMemoryError) { BB.oom(); firstOom(c); }
            if (m != null && m.contains("OutOfMemoryError")) BB.oom();
            if (m != null && m.startsWith("Potentially Dangerous alternative prefix")) return; // hundreds of these on every start
            long s = System.currentTimeMillis() / 1000;
            if (s != second) { second = s; inSecond = 0; }
            if (++inSecond > 10) return;
            if (m == null) m = "";
            if (m.length() > 300) m = m.substring(0, 300) + "…";
            BB.line("[лог " + e.getLevel() + ", " + e.getLoggerName() + "] " + m + (t == null ? "" : " | " + t));
        } catch (Throwable ignored) {}
    }
}
