package com.martin.wrboost;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Registro de diagnostico local (sin telemetria): archivo rotativo files/wrboost.log + copia .1.
final class Diag {
    static final long MAX_BYTES = 256 * 1024;
    private static final int MAX_LEER = 100_000;
    private static final Object LOCK = new Object();
    private static final SimpleDateFormat FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

    private Diag() {}

    static void log(Context c, String area, String msg) {
        if (c == null) return;
        try {
            String texto = msg == null ? "" : msg.replace('\n', ' ').replace('\r', ' ');
            synchronized (LOCK) {
                String line = FMT.format(new Date()) + " [" + area + "] " + texto + "\n";
                Log.i("WRBoost", area + ": " + texto);
                append(new File(c.getApplicationContext().getFilesDir(), "wrboost.log"), line, MAX_BYTES);
            }
        } catch (Throwable ignored) {}
    }

    static void append(File f, String line, long maxBytes) {
        synchronized (LOCK) {
            try {
                File dir = f.getParentFile();
                if (dir != null && !dir.exists()) dir.mkdirs();
                byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
                if (f.length() > 0 && f.length() + bytes.length > maxBytes) {
                    File old = new File(f.getPath() + ".1");
                    if (old.exists()) old.delete();
                    f.renameTo(old);
                }
                try (FileOutputStream os = new FileOutputStream(f, true)) {
                    os.write(bytes);
                }
            } catch (Throwable ignored) {}
        }
    }

    static String leer(Context c) {
        if (c == null) return "";
        try {
            File dir = c.getApplicationContext().getFilesDir();
            String s = readFile(new File(dir, "wrboost.log.1")) + readFile(new File(dir, "wrboost.log"));
            if (s.length() > MAX_LEER) s = s.substring(s.length() - MAX_LEER);
            return s.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    static void limpiar(Context c) {
        if (c == null) return;
        synchronized (LOCK) {
            try {
                File dir = c.getApplicationContext().getFilesDir();
                new File(dir, "wrboost.log").delete();
                new File(dir, "wrboost.log.1").delete();
            } catch (Throwable ignored) {}
        }
    }

    private static String readFile(File f) {
        if (!f.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String l;
            while ((l = br.readLine()) != null) sb.append(l).append('\n');
        } catch (Throwable ignored) {}
        return sb.toString();
    }
}
