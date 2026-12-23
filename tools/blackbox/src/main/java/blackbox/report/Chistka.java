package blackbox.report;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cuts private data out of text: login tokens, the Windows user, IP addresses, the server address, e-mails. */
public final class Chistka {
    private static final Set<String> COMMON = new HashSet<>(Arrays.asList("user", "users", "admin", "administrator", "root", "home", "windows", "minecraft",
            "player", "java", "javaw", "client", "server", "game", "games", "gamer", "test", "owner", "public", "default", "desktop", "laptop", "forge", "mods", "prism",
            "пользователь", "админ", "администратор", "игрок", "main", "local", "system", "computer", "world"));

    private final List<String[]> literals = new ArrayList<>();
    private final List<Pattern> names = new ArrayList<>();

    private static final Pattern PATH = Pattern.compile("(?i)([\\\\/](?:Users|home|Documents and Settings)[\\\\/]+)(?!Public[\\\\/]|Default[\\\\/]|All Users[\\\\/])((?:[^\\\\/\"<>|:*?\\s]| (?=[^\\\\/\"<>|:*?\\r\\n]{0,40}[\\\\/]))+)");
    private static final Pattern ENV = Pattern.compile("\\b(USERNAME|USERDOMAIN|USERDOMAIN_ROAMINGPROFILE|COMPUTERNAME|LOGNAME|USER|HOSTNAME|LOGONSERVER)=.*");
    private static final Pattern JWT = Pattern.compile("eyJ[\\w-]{8,}\\.[\\w-]+(?:\\.[\\w-]*)?");
    private static final Pattern TOKEN = Pattern.compile("(?i)((?:access|refresh|client|auth|session|id|bot)[_-]?token|passwd|password|secret|api[_-]?key|authorization|xuid)([\"']?\\s*[:=,\\s]\\s*[\"']?(?:Bearer\\s+)?)[^\\s\"',;}\\]]{4,}");
    private static final Pattern SESSION = Pattern.compile("(?i)token:[^\\s)\\]]+");
    private static final Pattern MAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)*\\.[A-Za-zА-Яа-я]{2,}(?![\\w.]*\\()");
    private static final Pattern IP4 = Pattern.compile("(?<![\\w.@+-])(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?![\\w-]|\\.\\w)(?::\\d{1,5})?");
    private static final Pattern IP6 = Pattern.compile("(?i)(?<![\\w:.])(?:(?:[0-9a-f]{1,4}:){5,7}[0-9a-f]{1,4}|(?:[0-9a-f]{1,4}:){1,6}:(?:[0-9a-f]{1,4}(?::[0-9a-f]{1,4})*)?)(?![\\w:])(?:%\\w+)?");
    private static final Pattern MAC = Pattern.compile("(?i)(?<![\\w:-])(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}(?![\\w:-])");
    private static final Pattern STEAM_ADDR = Pattern.compile("(?i)[\\w-]*\\d{6,}[\\w-]*\\.steam\\b");
    private static final Pattern STEAM_ID = Pattern.compile("(?<!\\d)7656\\d{13}(?!\\d)");
    private static final Pattern CONNECT = Pattern.compile("(Connecting to )\\S+, \\d+");
    private static final Pattern LAST_SERVER = Pattern.compile("^(lastServer:).+");

    public Chistka() {
        String home = System.getProperty("user.home", "");
        name(new File(home).getName(), "<пользователь>");
        name(System.getProperty("user.name"), "<пользователь>");
        name(System.getenv("USERNAME"), "<пользователь>");
        name(System.getenv("COMPUTERNAME"), "<компьютер>");
    }

    private void name(String n, String with) {
        if (n == null || n.trim().length() < 3 || COMMON.contains(n.trim().toLowerCase(Locale.ROOT))) return;
        names.add(Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])" + Pattern.quote(n.trim()) + "(?:~\\d)?(?![\\p{L}\\p{N}_])"));
    }

    public void token(String s) { literal(s, "<токен вырезан>"); }

    /** host, host:port, or anything typed into the direct connect field. */
    public void address(String s) {
        if (s == null) return;
        s = s.trim();
        literal(s, "<адрес сервера>");
        int c = s.lastIndexOf(':');
        if (c > 0 && s.indexOf(':') == c) literal(s.substring(0, c), "<адрес сервера>");
    }

    private synchronized void literal(String s, String with) {
        if (s == null || s.length() < 5 || s.equalsIgnoreCase("localhost") || s.startsWith("127.")) return;
        for (String[] l : literals) if (l[0].equalsIgnoreCase(s)) return;
        literals.add(new String[]{s, with, s.toLowerCase(Locale.ROOT)});
        literals.sort((a, b) -> b[0].length() - a[0].length());
    }

    /** Saved server list and the last typed address. */
    public void addressesFrom(File gameDir) {
        try {
            byte[] b = Files.readAllBytes(new File(gameDir, "servers.dat").toPath());
            for (int i = 0; i + 7 < b.length; i++) { // TAG_String "ip"
                if (b[i] != 8 || b[i + 1] != 0 || b[i + 2] != 2 || b[i + 3] != 'i' || b[i + 4] != 'p') continue;
                int len = (b[i + 5] & 255) << 8 | b[i + 6] & 255;
                if (i + 7 + len <= b.length) address(new String(b, i + 7, len, StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
        try {
            for (String l : Files.readAllLines(new File(gameDir, "options.txt").toPath(), StandardCharsets.UTF_8)) if (l.startsWith("lastServer:")) address(l.substring(11));
        } catch (Exception ignored) {}
    }

    private static String sub(Pattern p, String s, String with) {
        Matcher m = p.matcher(s);
        return m.find() ? m.replaceAll(with) : s;
    }

    public synchronized String line(String s) {
        if (s.isEmpty()) return s;
        boolean lowered = false;
        String low = null;
        for (String[] l : literals) {
            if (!lowered) { low = s.toLowerCase(Locale.ROOT); lowered = true; }
            if (low.contains(l[2])) { s = Pattern.compile(Pattern.quote(l[0]), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(s).replaceAll(l[1]); lowered = false; }
        }
        boolean slash = false, digit = false, dot = false, at = false, colon = false, eq = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\') slash = true;
            else if (c >= '0' && c <= '9') digit = true;
            else if (c == '.') dot = true;
            else if (c == '@') at = true;
            else if (c == ':') colon = true;
            else if (c == '=') eq = true;
        }
        if (slash) s = sub(PATH, s, "$1<пользователь>");
        if (eq) s = sub(ENV, s, "$1=<вырезано>");
        for (Pattern p : names) s = sub(p, s, "<пользователь>");
        if (dot && s.contains("eyJ")) s = sub(JWT, s, "<токен вырезан>");
        String l = s.toLowerCase(Locale.ROOT);
        if (l.contains("token") || l.contains("passw") || l.contains("secret") || l.contains("key") || l.contains("authoriz") || l.contains("xuid")) {
            s = sub(SESSION, s, "<токен вырезан>");
            s = sub(TOKEN, s, "$1$2<вырезано>");
        }
        if (at && dot) s = sub(MAIL, s, "<почта>");
        if (digit) {
            if (dot) {
                if (l.contains(".steam")) s = sub(STEAM_ADDR, s, "<адрес сервера>");
                s = sub(IP4, s, "<IP>");
            }
            if (colon) s = sub(IP6, s, "<IP>");
            s = sub(MAC, s, "<MAC>");
            if (s.contains("7656")) s = sub(STEAM_ID, s, "<SteamID>");
            if (s.contains("Connecting to ")) s = sub(CONNECT, s, "$1<адрес сервера>");
        }
        if (s.startsWith("lastServer:")) s = sub(LAST_SERVER, s, "$1<адрес сервера>");
        return s;
    }

    public String text(String t) {
        StringBuilder o = new StringBuilder(t.length());
        for (String l : t.split("\n", -1)) o.append(line(l)).append('\n');
        if (o.length() > 0) o.setLength(o.length() - 1);
        return o.toString();
    }
}
