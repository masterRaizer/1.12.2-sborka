package blackbox.core;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;

/** config/blackbox.properties */
public final class Nastroyki {
    public boolean openFolder = true, lagLog = true;
    public int keep = 10, hangSeconds = 10, freezeMs = 400, lowFps = 25;
    public double lowTps = 15;

    public static Nastroyki load(File gameDir) {
        Nastroyki n = new Nastroyki();
        try {
            File f = new File(gameDir, "config/blackbox.properties");
            if (!f.isFile()) {
                Files.createDirectories(f.getParentFile().toPath());
                Files.write(f.toPath(), ("# Чёрный ящик. Изменения действуют после перезапуска игры.\n"
                        + "# Открывать папку с архивом сразу после вылета\nopenFolder=true\n"
                        + "# Сколько последних архивов хранить\nkeep=10\n"
                        + "# Через сколько секунд без ответа считать, что игра зависла\nhangSeconds=10\n"
                        + "# Писать лог просадок в vylety/prosadki\nlagLog=true\n"
                        + "# Подвисание кадра в миллисекундах, FPS и TPS, ниже которых писать просадку\nfreezeMs=400\nlowFps=25\nlowTps=15\n").getBytes(StandardCharsets.UTF_8));
                return n;
            }
            Properties p = new Properties();
            try (InputStreamReader r = new InputStreamReader(Files.newInputStream(f.toPath()), StandardCharsets.UTF_8)) { p.load(r); }
            n.openFolder = !"false".equalsIgnoreCase(p.getProperty("openFolder", "true").trim());
            n.lagLog = !"false".equalsIgnoreCase(p.getProperty("lagLog", "true").trim());
            n.keep = num(p, "keep", 10, 1, 1000);
            n.hangSeconds = num(p, "hangSeconds", 10, 3, 600);
            n.freezeMs = num(p, "freezeMs", 400, 100, 60000);
            n.lowFps = num(p, "lowFps", 25, 1, 1000);
            n.lowTps = num(p, "lowTps", 15, 1, 20);
        } catch (Throwable ignored) {}
        return n;
    }

    private static int num(Properties p, String k, int def, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(k, "" + def).trim()))); } catch (NumberFormatException e) { return def; }
    }
}
