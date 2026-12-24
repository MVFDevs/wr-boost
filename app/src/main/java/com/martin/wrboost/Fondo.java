package com.martin.wrboost;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Fondo {
    static final class App {
        final String label, pkg;
        final int mb;

        App(String label, String pkg, int mb) {
            this.label = label;
            this.pkg = pkg;
            this.mb = mb;
        }
    }

    private Fondo() {}

    private static Set<String> protegidos(Context c, String juego) {
        Set<String> s = new HashSet<>();
        s.add(c.getPackageName());
        s.add("moe.shizuku.privileged.api");
        s.add("com.android.systemui");
        s.add("com.android.settings");
        s.add("com.android.phone");
        s.add("com.android.bluetooth");
        s.add("com.android.vending");
        s.add("com.google.android.gms");
        s.add("com.google.android.gms.ui");
        s.add("com.google.android.packageinstaller");
        s.add("com.google.android.permissioncontroller");
        s.add("com.android.permissioncontroller");
        // Game Space / Asistente de juegos: es parte del perfil de rendimiento, no se ofrece para cerrar.
        s.add("com.oplus.games");
        if (juego != null && !juego.isEmpty()) s.add(juego);
        PackageManager pm = c.getPackageManager();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        try {
            ResolveInfo ri = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) s.add(ri.activityInfo.packageName);
        } catch (Throwable ignored) {}
        try {
            String ime = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime != null && ime.contains("/")) s.add(ime.substring(0, ime.indexOf('/')));
        } catch (Throwable ignored) {}
        return s;
    }

    // Apps con icono en el launcher que estan consumiendo RAM en segundo plano (top PSS, sin sistema ni el juego).
    static List<App> listar(Context c, String juego) {
        List<App> out = new ArrayList<>();
        if (!Sh.ready()) return out;
        String raw = Sh.shell("dumpsys meminfo 2>/dev/null | grep -E '^ +[0-9,]+K: ' | head -40");
        if (raw == null) return out;

        PackageManager pm = c.getPackageManager();
        Map<String, String> labels = new HashMap<>();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        if (ris != null) {
            for (ResolveInfo ri : ris) {
                ApplicationInfo ai = ri.activityInfo != null ? ri.activityInfo.applicationInfo : null;
                if (ai != null) labels.put(ai.packageName, String.valueOf(ai.loadLabel(pm)));
            }
        }

        Set<String> prot = protegidos(c, juego);
        Map<String, Integer> pss = new HashMap<>();
        Pattern p = Pattern.compile("^\\s*([0-9,]+)K:\\s+([A-Za-z0-9_.:]+)");
        for (String line : raw.split("\n")) {
            Matcher m = p.matcher(line);
            if (!m.find()) continue;
            long kb;
            try {
                kb = Long.parseLong(m.group(1).replace(",", ""));
            } catch (Throwable t) {
                continue;
            }
            String proc = m.group(2);
            int colon = proc.indexOf(':');
            String pkg = colon > 0 ? proc.substring(0, colon) : proc;
            pss.merge(pkg, (int) (kb / 1024), Integer::sum);
        }
        for (Map.Entry<String, Integer> e : pss.entrySet()) {
            String pkg = e.getKey();
            if (prot.contains(pkg) || !labels.containsKey(pkg)) continue;
            if (e.getValue() < 30) continue;
            out.add(new App(labels.get(pkg), pkg, e.getValue()));
        }
        out.sort((a, b) -> Integer.compare(b.mb, a.mb));
        if (out.size() > 8) out = new ArrayList<>(out.subList(0, 8));
        return out;
    }

    static boolean cerrar(List<String> pkgs) {
        if (pkgs == null || pkgs.isEmpty()) return false;
        StringBuilder sb = new StringBuilder("fail=0; ");
        for (String pkg : pkgs) {
            if (pkg == null || !pkg.matches("[A-Za-z0-9_.]+")) continue;
            sb.append("am force-stop ").append(pkg).append(" || fail=1; ");
        }
        return Sh.exec(sb.append("exit $fail").toString()).ok();
    }
}
