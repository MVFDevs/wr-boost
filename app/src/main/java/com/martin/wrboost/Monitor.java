package com.martin.wrboost;

import android.content.ContentValues;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Display;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Monitor {
    static final class Muestra {
        String time = "";
        double fpsAvg, fpsMin, fpsMax, fpsQueue, frameMed, frameP95, jank;
        int gpuLoadAvg, gpuLoadMax, gpuFreqAvg, gpuFreqMax;
        int thermal, tempCpu, tempGpu, tempSkin, battTemp10, pss, ramFree, activeHz, running;
        int swapUsedMb, zramPhysMb, gameSwapMb, memAvailMb;
        double kswapdPct;
    }

    static final String CSV_HEADER = "time,fps_avg,fps_min,fps_max,fps_queue,frame_med_ms,frame_p95_ms,jank_pct,"
            + "gpu_load_avg,gpu_load_max,gpu_freq_avg,gpu_freq_max,thermal_status,temp_cpu,temp_gpu,temp_skin,"
            + "battery_temp_c,pss_mb,ram_free_mb,active_hz,game_running,"
            + "swap_used_mb,zram_phys_mb,game_swap_mb,mem_avail_mb,kswapd_pct";

    private Monitor() {}

    static Muestra muestrear(Context c, String pkg) {
        if (!Sh.ready() || pkg == null || pkg.isEmpty()) return null;
        Muestra m = new Muestra();
        m.time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());

        int pid = 0;
        String pidOut = Sh.shell("pidof " + pkg);
        if (pidOut != null) {
            Matcher pm = Pattern.compile("(\\d+)").matcher(pidOut);
            if (pm.find()) {
                try { pid = Integer.parseInt(pm.group(1)); } catch (Throwable ignored) {}
            }
        }
        m.running = pid > 0 ? 1 : 0;

        // 1) atrace de 1 s solo si el juego esta corriendo: FPS, GPU y frame pacing.
        if (pid > 0) {
            String tr = Sh.shell("atrace -t 1 gfx 2>/dev/null | grep -E 'RenderRate|gpu_3d_loading|gpu_freq|QueuedBuffer'");
            if (tr != null) parseTrace(tr, pid, m);
        }

        // 2) Estado termico, memoria, refresco y bateria en una sola llamada (un solo dumpsys de cada tipo).
        String st = Sh.shell(
                "TS=$(dumpsys thermalservice); "
                        + "echo TH:$(echo \"$TS\" | grep -m1 'Thermal Status')\n"
                        + "echo \"$TS\" | grep -E 'mName=CPU|mName=GPU|mName=SKIN' | sed 's/^/TMP:/'\n"
                        + (pid > 0 ? "echo PSS:$(dumpsys meminfo " + pkg + " 2>/dev/null | grep -m1 'TOTAL PSS')\n" : "")
                        + "MI=$(dumpsys meminfo); "
                        + "echo FREE:$(echo \"$MI\" | grep -m1 'Free RAM')\n"
                        + "echo ZR:$(echo \"$MI\" | grep -m1 'ZRAM:')\n"
                        + "echo HZ:$(dumpsys display | grep -m1 mActiveRenderFrameRate)\n"
                        + "echo BT:$(dumpsys battery | grep -m1 temperature)\n"
                        + "echo SWT:$(grep -m1 SwapTotal /proc/meminfo)\n"
                        + "echo SWF:$(grep -m1 SwapFree /proc/meminfo)\n"
                        + "echo MAV:$(grep -m1 MemAvailable /proc/meminfo)\n"
                        + "echo KS:$(dumpsys cpuinfo | grep -m1 'kswapd0')");
        if (st != null) parseStatus(st, m);
        // Respaldo para Android 11/OEM sin mActiveRenderFrameRate en dumpsys display.
        if (m.activeHz <= 0 && c != null) {
            try {
                DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
                Display d = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
                if (d != null) m.activeHz = Math.round(d.getRefreshRate());
            } catch (Throwable ignored) {}
        }
        return m;
    }

    static void parseTrace(String tr, int pid, Muestra m) {
        List<Integer> rates = new ArrayList<>();
        List<Integer> loads = new ArrayList<>();
        List<Integer> freqs = new ArrayList<>();
        List<Double> qtimes = new ArrayList<>();
        Pattern pRate = Pattern.compile("C\\|" + pid + "\\|RenderRate\\|(\\d+)");
        Pattern pLoad = Pattern.compile("C\\|" + pid + "\\|gpu_3d_loading\\|(\\d+)");
        Pattern pFreq = Pattern.compile("C\\|\\d+\\|gpu_freq\\|(\\d+)");
        Pattern pQ = Pattern.compile("C\\|" + pid + "\\|QueuedBuffer");
        Pattern pTime = Pattern.compile("(\\d+\\.\\d+): tracing_mark_write");
        for (String l : tr.split("\n")) {
            Matcher mr = pRate.matcher(l);
            if (mr.find()) { try { rates.add(Integer.parseInt(mr.group(1))); } catch (Throwable ignored) {} continue; }
            Matcher ml = pLoad.matcher(l);
            if (ml.find()) { try { loads.add(Integer.parseInt(ml.group(1))); } catch (Throwable ignored) {} continue; }
            Matcher mf = pFreq.matcher(l);
            if (mf.find()) { try { freqs.add(Integer.parseInt(mf.group(1))); } catch (Throwable ignored) {} continue; }
            if (pQ.matcher(l).find()) {
                Matcher mt = pTime.matcher(l);
                if (mt.find()) { try { qtimes.add(Double.parseDouble(mt.group(1))); } catch (Throwable ignored) {} }
            }
        }
        if (!rates.isEmpty()) {
            double sum = 0; int min = Integer.MAX_VALUE, max = 0;
            for (int r : rates) { sum += r; if (r < min) min = r; if (r > max) max = r; }
            m.fpsAvg = sum / rates.size();
            m.fpsMin = min;
            m.fpsMax = max;
        }
        if (!loads.isEmpty()) {
            long sum = 0; int max = 0;
            for (int v : loads) { sum += v; if (v > max) max = v; }
            m.gpuLoadAvg = (int) Math.round((double) sum / loads.size());
            m.gpuLoadMax = max;
        }
        if (!freqs.isEmpty()) {
            long sum = 0; int max = 0;
            for (int v : freqs) { sum += v; if (v > max) max = v; }
            m.gpuFreqAvg = (int) Math.round((double) sum / freqs.size());
            m.gpuFreqMax = max;
        }
        if (qtimes.size() > 2) {
            List<Double> times = new ArrayList<>(new java.util.TreeSet<>(qtimes));
            List<Double> starts = new ArrayList<>();
            double curStart = times.get(0), last = times.get(0);
            starts.add(curStart);
            for (int i = 1; i < times.size(); i++) {
                double t = times.get(i);
                if (t - last > 0.005) {
                    curStart = t;
                    starts.add(curStart);
                }
                last = t;
            }
            if (starts.size() > 2) {
                double span = starts.get(starts.size() - 1) - starts.get(0);
                if (span > 0) m.fpsQueue = (starts.size() - 1) / span;
                List<Double> deltas = new ArrayList<>();
                for (int i = 1; i < starts.size(); i++) deltas.add((starts.get(i) - starts.get(i - 1)) * 1000.0);
                if (!deltas.isEmpty()) {
                    Collections.sort(deltas);
                    double med = deltas.get(deltas.size() / 2);
                    double p95 = deltas.get(Math.min(deltas.size() - 1, (int) (deltas.size() * 0.95)));
                    int jankN = 0;
                    for (double d : deltas) if (d > 1.5 * med) jankN++;
                    m.frameMed = med;
                    m.frameP95 = p95;
                    m.jank = 100.0 * jankN / deltas.size();
                }
            }
        }
    }

    static void parseStatus(String st, Muestra m) {
        long swapTotalKb = 0, swapFreeKb = 0;
        for (String line : st.split("\n")) {
            if (line.startsWith("SWT:")) {
                Matcher mt = Pattern.compile("SwapTotal:\\s*(\\d+)").matcher(line);
                if (mt.find()) {
                    try { swapTotalKb = Long.parseLong(mt.group(1)); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("SWF:")) {
                Matcher mt = Pattern.compile("SwapFree:\\s*(\\d+)").matcher(line);
                if (mt.find()) {
                    try { swapFreeKb = Long.parseLong(mt.group(1)); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("MAV:")) {
                Matcher mt = Pattern.compile("MemAvailable:\\s*(\\d+)").matcher(line);
                if (mt.find()) {
                    try { m.memAvailMb = (int) (Long.parseLong(mt.group(1)) / 1024); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("ZR:")) {
                Matcher mt = Pattern.compile("ZRAM:\\s*([\\d,]+)K").matcher(line);
                if (mt.find()) {
                    try { m.zramPhysMb = (int) (Long.parseLong(mt.group(1).replace(",", "")) / 1024); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("KS:")) {
                Matcher mt = Pattern.compile("([\\d.]+)%\\s+\\d+/kswapd0").matcher(line);
                if (mt.find()) {
                    try { m.kswapdPct = Double.parseDouble(mt.group(1)); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("TH:")) {
                Matcher mt = Pattern.compile("Thermal Status:\\s*(\\d+)").matcher(line);
                if (mt.find()) { try { m.thermal = Integer.parseInt(mt.group(1)); } catch (Throwable ignored) {} }
            } else if (line.startsWith("TMP:")) {
                Matcher mt = Pattern.compile("mValue=([\\d.]+),.*mName=(\\w+)").matcher(line);
                if (mt.find()) {
                    int v = 0;
                    try { v = (int) Math.round(Double.parseDouble(mt.group(1))); } catch (Throwable ignored) {}
                    if ("CPU".equals(mt.group(2))) m.tempCpu = v;
                    else if ("GPU".equals(mt.group(2))) m.tempGpu = v;
                    else if ("SKIN".equals(mt.group(2))) m.tempSkin = v;
                }
            } else if (line.startsWith("PSS:")) {
                Matcher mp = Pattern.compile("TOTAL PSS:\\s*([\\d,]+)").matcher(line);
                if (mp.find()) {
                    try { m.pss = (int) (Long.parseLong(mp.group(1).replace(",", "")) / 1024); } catch (Throwable ignored) {}
                }
                Matcher msw = Pattern.compile("TOTAL SWAP PSS:\\s*([\\d,]+)").matcher(line);
                if (msw.find()) {
                    try { m.gameSwapMb = (int) (Long.parseLong(msw.group(1).replace(",", "")) / 1024); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("FREE:")) {
                Matcher mf = Pattern.compile("Free RAM:\\s*([\\d,]+)K").matcher(line);
                if (mf.find()) {
                    try { m.ramFree = (int) (Long.parseLong(mf.group(1).replace(",", "")) / 1024); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("HZ:")) {
                Matcher mh = Pattern.compile("mActiveRenderFrameRate=([\\d.]+)").matcher(line);
                if (mh.find()) {
                    try { m.activeHz = (int) Math.round(Double.parseDouble(mh.group(1))); } catch (Throwable ignored) {}
                }
            } else if (line.startsWith("BT:")) {
                Matcher mb = Pattern.compile("temperature:\\s*(\\d+)").matcher(line);
                if (mb.find()) {
                    try { m.battTemp10 = Integer.parseInt(mb.group(1)); } catch (Throwable ignored) {}
                }
            }
        }
        if (swapTotalKb > 0) {
            long used = Math.max(0, swapTotalKb - swapFreeKb);
            m.swapUsedMb = (int) (used / 1024);
        }
    }

    static String csv(Muestra m) {
        return String.format(Locale.US,
                "%s,%.1f,%d,%d,%.1f,%.2f,%.2f,%.1f,%d,%d,%d,%d,%d,%d,%d,%d,%.1f,%d,%d,%d,%d,%d,%d,%d,%d,%.1f",
                m.time, m.fpsAvg, (int) m.fpsMin, (int) m.fpsMax, m.fpsQueue, m.frameMed, m.frameP95, m.jank,
                m.gpuLoadAvg, m.gpuLoadMax, m.gpuFreqAvg, m.gpuFreqMax, m.thermal,
                m.tempCpu, m.tempGpu, m.tempSkin, m.battTemp10 / 10.0, m.pss, m.ramFree, m.activeHz, m.running,
                m.swapUsedMb, m.zramPhysMb, m.gameSwapMb, m.memAvailMb, m.kswapdPct);
    }

    // Guarda el CSV en Descargas/WRBoost (API 29+) o en la carpeta externa de la app. Devuelve la ruta visible o null.
    static String publicar(Context c, String csvTexto, String name) {
        byte[] data = csvTexto.getBytes(StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            Uri uri = null;
            try {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "text/csv");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/WRBoost");
                uri = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (OutputStream os = c.getContentResolver().openOutputStream(uri)) {
                        if (os != null) {
                            os.write(data);
                            return "Downloads/WRBoost/" + name;
                        }
                    }
                    c.getContentResolver().delete(uri, null, null);
                }
            } catch (Throwable t) {
                if (uri != null) {
                    try {
                        c.getContentResolver().delete(uri, null, null);
                    } catch (Throwable ignored) {}
                }
            }
        }
        return publicarExterno(c, data, name);
    }

    private static String publicarExterno(Context c, byte[] data, String name) {
        try {
            File dir = c.getExternalFilesDir("monitor");
            if (dir == null) return null;
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(data);
            }
            return f.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }
}
