package com.martin.wrboost;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class Debloat {
    static final class Item {
        final String pkg, label;
        final boolean habilitado;

        Item(String pkg, String label, boolean habilitado) {
            this.pkg = pkg;
            this.label = label;
            this.habilitado = habilitado;
        }
    }

    // Lista curada y conservadora: {paquete, etiqueta, OEM ("" = cualquier equipo)}.
    // Solo se muestran los que estan instalados. Ampliar solo tras probar en un equipo real.
    private static final String[][] LISTA = {
            {"com.google.android.videos", "Google TV", ""},
            {"com.google.android.apps.tachyon", "Google Meet", ""},
            {"com.google.android.apps.podcasts", "Google Podcasts", ""},
            {"com.google.android.apps.magazines", "Google News", ""},
            {"com.google.android.feedback", "Google Feedback", ""},
            {"com.heytap.browser", "HeyTap Browser", "OPLUS"},
            {"com.heytap.themestore", "HeyTap Themes", "OPLUS"},
            {"com.oneplus.community", "OnePlus Community", "OPLUS"},
            {"net.oneplus.forums", "OnePlus Forums", "OPLUS"},
            {"com.xiaomi.mipicks", "GetApps", "XIAOMI"},
            {"com.xiaomi.glgm", "Xiaomi Games", "XIAOMI"},
            {"com.xiaomi.midrop", "ShareMe (Mi Drop)", "XIAOMI"},
            {"com.miui.player", "Mi Music", "XIAOMI"},
            {"com.miui.video", "Mi Video", "XIAOMI"}
    };

    // Lista negra: nunca se deshabilitan (ni aunque aparezcan en backups o en la lista).
    private static final Set<String> CRITICOS = new HashSet<>(Arrays.asList(
            "com.android.systemui", "com.android.settings", "com.android.phone",
            "com.android.bluetooth", "com.android.vending", "com.android.providers.media",
            "com.google.android.gms", "com.google.android.gms.ui",
            "com.google.android.packageinstaller", "com.google.android.permissioncontroller",
            "com.android.permissioncontroller", "moe.shizuku.privileged.api",
            "com.martin.wrboost", "com.riotgames.league.wildrift",
            "com.oplus.games", "com.oplus.safecenter", "com.coloros.safecenter",
            "com.oplus.securitypermission", "com.oplus.phonemanager", "com.oplus.battery",
            "com.miui.securitycenter", "com.miui.gamebooster",
            "com.samsung.android.game.gamehome"));

    private Debloat() {}

    static boolean esCritico(String pkg) {
        if (pkg == null || !pkg.matches("[A-Za-z0-9_.]+")) return true;
        if (CRITICOS.contains(pkg)) return true;
        return pkg.startsWith("com.android.") || pkg.startsWith("com.google.android.gms");
    }

    static List<Item> listar(DeviceProfile dp) {
        List<Item> out = new ArrayList<>();
        if (!Sh.ready()) return out;
        String raw = Sh.shell("pm list packages; echo '#D'; pm list packages -d");
        if (raw == null) return out;
        Set<String> inst = new HashSet<>(), dis = new HashSet<>();
        boolean d = false;
        for (String line : raw.split("\n")) {
            line = line.trim();
            if (line.equals("#D")) {
                d = true;
                continue;
            }
            if (!line.startsWith("package:")) continue;
            String pkg = line.substring("package:".length()).trim();
            if (d) dis.add(pkg);
            else inst.add(pkg);
        }
        String oem = dp == null ? "" : dp.oem;
        for (String[] e : LISTA) {
            String pkg = e[0];
            if (esCritico(pkg)) continue;
            if (!e[2].isEmpty() && !e[2].equals(oem)) continue;
            if (!inst.contains(pkg)) continue;
            out.add(new Item(pkg, e[1], !dis.contains(pkg)));
        }
        return out;
    }

    static String cmdPaquetes(Set<String> ok, boolean habilitar) {
        StringBuilder cmd = new StringBuilder("fail=0; ");
        for (String pkg : ok) {
            cmd.append(habilitar ? "pm enable --user 0 " : "pm disable-user --user 0 ")
                    .append(pkg).append(" || fail=1; ");
        }
        return cmd.append("pm list packages -d; exit $fail").toString();
    }

    static Set<String> parseDeshabilitados(String out) {
        Set<String> dis = new HashSet<>();
        if (out == null) return dis;
        for (String line : out.split("\n")) {
            line = line.trim();
            if (line.startsWith("package:")) dis.add(line.substring("package:".length()).trim());
        }
        return dis;
    }

    static int deshabilitar(Context c, List<String> pkgs) {
        return ejecutar(c, pkgs, false);
    }

    static int habilitar(Context c, List<String> pkgs) {
        return ejecutar(c, pkgs, true);
    }

    // Deshabilita/habilita solo paquetes validos y no criticos; verifica con "pm list packages -d".
    private static int ejecutar(Context c, List<String> pkgs, boolean habilitar) {
        if (!Sh.ready() || pkgs == null) {
            Diag.log(c, "debloat", (habilitar ? "habilitar" : "deshabilitar") + " omitido: Shizuku no listo");
            return 0;
        }
        Set<String> ok = new LinkedHashSet<>();
        for (String pkg : pkgs) if (pkg != null && !esCritico(pkg)) ok.add(pkg);
        if (ok.isEmpty()) return 0;
        Sh.Result res = Sh.exec(cmdPaquetes(ok, habilitar));
        if (res.code == -1 || res.code == -2) {
            Diag.log(c, "debloat", (habilitar ? "habilitar" : "deshabilitar") + " rc=" + res.code + " err=" + res.err);
            return 0;
        }
        Set<String> dis = parseDeshabilitados(res.out);
        SharedPreferences.Editor ed = c.getSharedPreferences(Cat.PREFS, Context.MODE_PRIVATE).edit();
        int n = 0;
        StringBuilder fallidos = new StringBuilder();
        for (String pkg : ok) {
            if (habilitar ? !dis.contains(pkg) : dis.contains(pkg)) {
                if (habilitar) ed.remove("bk:pkg:" + pkg);
                else ed.putString("bk:pkg:" + pkg, "1");
                n++;
            } else {
                if (fallidos.length() > 0) fallidos.append(',');
                fallidos.append(pkg);
            }
        }
        ed.apply();
        Diag.log(c, "debloat", (habilitar ? "habilitados " : "deshabilitados ") + n + "/" + ok.size()
                + (fallidos.length() > 0 ? " fallaron=" + fallidos + " rc=" + res.code + " err=" + res.err : ""));
        return n;
    }
}
