package laglog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/** laglog.log and older laglog.1.log ... with a size limit. Used by the watcher thread only. */
final class LogFile {

    private final File dir;
    private final long limit;
    private final int files;
    private boolean failed;

    LogFile(File dir, long limit, int files) {
        this.dir = dir;
        this.limit = limit;
        this.files = files;
    }

    void write(String text) {
        try {
            File file = file(0);
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir);
            if (file.length() > limit) rotate();
            try (Writer out = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                out.write(text);
            }
            failed = false;
        } catch (IOException e) {
            if (!failed) LagLog.LOG.error("Cannot write the lag log", e);
            failed = true;
        }
    }

    private File file(int n) {
        return new File(dir, n == 0 ? "laglog.log" : "laglog." + n + ".log");
    }

    private void rotate() throws IOException {
        File oldest = file(files - 1);
        if (oldest.exists() && !oldest.delete()) throw new IOException("cannot delete " + oldest);
        for (int n = files - 2; n >= 0; n--) {
            File from = file(n);
            if (from.exists() && !from.renameTo(file(n + 1))) throw new IOException("cannot rename " + from);
        }
    }
}
