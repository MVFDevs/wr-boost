package com.martin.wrboost;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DeviceProfile {
    String manufacturer = "", model = "", soc = "", androidRel = "", oem = "AOSP";
    int sdk, ramMb, panelMaxHz, activeHz, screenW, screenH;
    final List<Integer> panelHz = new ArrayList<>();
    float[] downscaleOpciones = new float[0];
    boolean shizuku, cmdGame, cmdGameInterventions, matchContent, dnd, atraceGfx, thermal;

    static DeviceProfile load(Context c) {
        DeviceProfile p = new DeviceProfile();
        p.manufacturer = safe(Build.MANUFACTURER);
        p.model = safe(Build.MODEL);
        p.soc = safe(Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : Build.HARDWARE);
        p.androidRel = safe(Build.VERSION.RELEASE);
        p.sdk = Build.VERSION.SDK_INT;

        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            p.ramMb = (int) (mi.totalMem / (1024L * 1024L));
        }

        DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
        Display d = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        if (d != null) {
            TreeSet<Integer> hz = new TreeSet<>();
            for (Display.Mode m : d.getSupportedModes()) hz.add(Math.round(m.getRefreshRate()));
            p.panelHz.addAll(hz);
            p.activeHz = Math.round(d.getRefreshRate());
            p.panelMaxHz = hz.isEmpty() ? p.activeHz : hz.last();
            Display.Mode cur = d.getMode();
            if (cur != null) {
                p.screenW = cur.getPhysicalWidth();
                p.screenH = cur.getPhysicalHeight();
            }
        }

        PackageManager pm = c.getPackageManager();
        if (hasPkg(pm, "com.oplus.games") || hasPkg(pm, "com.oplus.safecenter")
                || hasPkg(pm, "com.coloros.safecenter") || hasPkg(pm, "com.oplus.securitypermission")) {
            p.oem = "OPLUS";
        } else if (hasPkg(pm, "com.miui.securitycenter") || hasPkg(pm, "com.miui.gamebooster")) {
            p.oem = "XIAOMI";
        } else if (hasPkg(pm, "com.samsung.android.game.gamehome")) {
            p.oem = "SAMSUNG";
        } else if ("google".equalsIgnoreCase(p.manufacturer)) {
            p.oem = "GOOGLE";
        }

        // Las capacidades que dependen de shell solo se detectan con Shizuku activo.
        p.shizuku = Sh.ready();
        if (p.shizuku) {
            String script = "echo @@GAME; cmd game help 2>&1; "
                    + "echo @@DISP; cmd display help 2>&1; "
                    + "echo @@NOTIF; cmd notification help 2>&1; "
                    + "echo @@ATRACE; atrace --list_categories 2>/dev/null; "
                    + "echo @@THERM; dumpsys thermalservice 2>/dev/null | grep -m1 'Thermal Status'; "
                    + "echo @@END";
            Sh.Result r = Sh.exec(script);
            String raw = (r.code == -1 || r.code == -2) ? "" : r.out;
            String game = section(raw, "@@GAME", "@@DISP");
            String disp = section(raw, "@@DISP", "@@NOTIF");
            String notif = section(raw, "@@NOTIF", "@@ATRACE");
            String atrace = section(raw, "@@ATRACE", "@@THERM");
            String therm = section(raw, "@@THERM", "@@END");

            p.cmdGame = game.contains("list-modes") && game.contains("set [intervention");
            p.cmdGameInterventions = game.contains("--fps") && game.contains("downscale");
            // Opciones de --downscale que acepta el sistema (p. ej. 0.3 .. 0.9 en pasos de 0.05).
            TreeSet<Float> downs = new TreeSet<>();
            if (p.cmdGameInterventions) {
                Matcher md = Pattern.compile("--downscale\\s*\\[([^\\]]*)\\]", Pattern.DOTALL).matcher(game);
                if (md.find()) {
                    for (String tok : md.group(1).split("\\|")) {
                        String t = tok.trim();
                        if (t.matches("\\d+(\\.\\d+)?")) {
                            try {
                                float v = Float.parseFloat(t);
                                if (v > 0f && v <= 1f) downs.add(v);
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            }
            if (downs.isEmpty() && p.cmdGameInterventions) {
                for (int i = 6; i <= 18; i++) downs.add(i * 0.05f);
            }
            p.downscaleOpciones = new float[downs.size()];
            int di = 0;
            for (float v : downs) p.downscaleOpciones[di++] = v;
            p.matchContent = disp.contains("set-match-content-frame-rate-pref");
            p.dnd = notif.contains("set_dnd");
            p.atraceGfx = atrace.contains("gfx");
            p.thermal = !therm.trim().isEmpty();
        }
        return p;
    }

    private static String section(String raw, String start, String end) {
        int a = raw.indexOf(start);
        if (a < 0) return "";
        a += start.length();
        int b = raw.indexOf(end, a);
        return b < 0 ? raw.substring(a) : raw.substring(a, b);
    }

    boolean soportaHz(int hz) {
        return !panelHz.isEmpty() && panelHz.contains(hz);
    }

    private static boolean hasPkg(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
