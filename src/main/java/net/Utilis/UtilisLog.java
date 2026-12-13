package net.Utilis;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Utilis' own log, written to {@code <.minecraft>/utilis/latest.log} (previous run: previous.log).
 * Messages are NOT sent to the Minecraft log; only a pointer line at start-up and one line per error.
 * Supports SLF4J-style {@code {}} placeholders and a trailing Throwable.
 */
public final class UtilisLog {

    private static final Logger MC = LogManager.getLogger(Reference.MOD_NAME);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static PrintWriter out;
    private static File file;

    private UtilisLog() {
    }

    public static synchronized void init(File root) {
        File dir = root; // <.minecraft>/utilis
        dir.mkdirs();
        file = new File(dir, "latest.log");
        try {
            if (file.isFile()) {
                Files.move(file.toPath(), new File(dir, "previous.log").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)));
        } catch (IOException e) {
            out = null;
            MC.warn("Could not open the Utilis log file {}", file, e);
            return;
        }
        MC.info("Utilis log file: {}", file.getAbsolutePath());
        info("Utilis {} | Java {} | {} {}", Reference.VERSION, System.getProperty("java.version"),
                System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    public static void info(String message, Object... args) {
        write("INFO", message, args);
    }

    /** Logs how long something took: {@code [perf] what: 12.3 ms}. {@code startNanos} comes from System.nanoTime(). */
    public static void perf(String what, long startNanos) {
        if (!net.Utilis.client.UtilisConfig.INSTANCE.perfLog) {
            return;
        }
        write("PERF", "{}: {} ms", new Object[] {what, String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - startNanos) / 1.0e6)});
    }

    public static void warn(String message, Object... args) {
        write("WARN", message, args);
    }

    public static void error(String message, Object... args) {
        write("ERROR", message, args);
        if (out != null) {
            MC.error("Utilis reported an error; details are in {}", file.getAbsolutePath());
        } else {
            MC.error(format(message, args));
        }
    }

    private static String format(String message, Object[] args) {
        StringBuilder sb = new StringBuilder();
        int arg = 0;
        int i = 0;
        while (i < message.length()) {
            int p = message.indexOf("{}", i);
            if (p < 0 || arg >= args.length) {
                break;
            }
            sb.append(message, i, p).append(String.valueOf(args[arg++]));
            i = p + 2;
        }
        sb.append(message.substring(i));
        if (arg < args.length && args[args.length - 1] instanceof Throwable) {
            StringWriter sw = new StringWriter();
            ((Throwable) args[args.length - 1]).printStackTrace(new PrintWriter(sw));
            sb.append('\n').append(sw.toString().trim());
        }
        return sb.toString();
    }

    private static synchronized void write(String level, String message, Object[] args) {
        if (out == null) {
            return;
        }
        out.println("[" + LocalDateTime.now().format(TIME) + "] [" + Thread.currentThread().getName() + "/" + level
                + "]: " + format(message, args));
        out.flush();
    }
}
