package com.martin.wrboost;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Cat {
    static final int OK = 0, BAD = 1, INFO = 2;
    static final int[] PRESETS = {60, 90, 120};
    static final String PREFS = "wrboost";

    // Claves que se respaldan antes de la primera aplicacion (namespace, key).
    private static final String[][] SYS_KEYS = {
            {"global", "wifi_scan_always_enabled"},
            {"global", "ble_scan_always_enabled"},
            {"global", "wifi_scan_throttle_enabled"},
            {"global", "mobile_data_always_active"},
            {"global", "window_animation_scale"},
            {"global", "transition_animation_scale"},
            {"global", "animator_duration_scale"},
            {"system", "min_refresh_rate"},
            {"system", "peak_refresh_rate"},
            {"global", "assistant_space_enable"},
            {"global", "oplus.game.assistant.esports_network_enhancement_switch"},
            {"system", "high_performance_mode_on"}
    };

    static final class Check {
        final String id, titulo, valor;
        final int estado;

        Check(String id, String titulo, String valor, int estado) {
            this.id = id;
            this.titulo = titulo;
            this.valor = valor;
            this.estado = estado;
        }
    }

    private Cat() {}

    static float escala(int preset) {
        if (preset >= 120) return 0.60f;
        if (preset >= 90) return 0.65f;
        return 0.70f;
    }

    static String fmtEscala(float v) {
        return String.format(Locale.US, "%.2f", v);
    }

    // Formato que acepta --downscale (sin ceros finales: 0.7, 0.65, 0.6).
    static String fmtDownscale(float v) {
        String s = String.format(Locale.US, "%.2f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    static boolean presetSoportado(DeviceProfile dp, int preset) {
        if (dp == null) return false;
        if (preset == 60) return true;
        return dp.soportaHz(preset);
    }

    // Hz de UI/sistema para el preset: para 60 busca 120/90/60; para 90/120 usa el mismo si existe.
    static int uiHz(DeviceProfile dp, int preset) {
        if (dp == null) return 60;
        if (preset == 120 && dp.panelHz.contains(120)) return 120;
        if (preset == 90 && dp.panelHz.contains(90)) return 90;
        if (dp.panelHz.contains(120)) return 120;
        if (dp.panelHz.contains(90)) return 90;
        return 60;
    }

    static int presetNombreRes(int preset) {
        if (preset >= 120) return R.string.preset_120;
        if (preset >= 90) return R.string.preset_90;
        return R.string.preset_60;
    }

    static int uiHzActual(DeviceProfile dp, int preset) {
        return uiHz(dp, preset);
    }

    // ---------- lectura ----------

    private static void line(StringBuilder sb, String k, String cmd) {
        sb.append("echo ").append(k).append("=$(").append(cmd).append(" | tr -d '\\r')\n");
    }

    static String cmdLectura(String pkg) {
        StringBuilder sb = new StringBuilder();
        line(sb, "wifi", "settings get global wifi_scan_always_enabled");
        line(sb, "ble", "settings get global ble_scan_always_enabled");
        line(sb, "thr", "settings get global wifi_scan_throttle_enabled");
        line(sb, "mob", "settings get global mobile_data_always_active");
        line(sb, "wanim", "settings get global window_animation_scale");
        line(sb, "tanim", "settings get global transition_animation_scale");
        line(sb, "aanim", "settings get global animator_duration_scale");
        line(sb, "min", "settings get system min_refresh_rate");
        line(sb, "peak", "settings get system peak_refresh_rate");
        line(sb, "match", "cmd display get-match-content-frame-rate-pref 2>/dev/null");
        line(sb, "shelf", "settings get global assistant_space_enable");
        line(sb, "net", "settings get global oplus.game.assistant.esports_network_enhancement_switch");
        line(sb, "hp", "settings get system high_performance_mode_on");
        line(sb, "zen", "settings get global zen_mode");
        if (pkg != null && !pkg.isEmpty()) {
            line(sb, "modes", "cmd game list-modes " + pkg + " 2>/dev/null | grep -m1 'current mode'");
            line(sb, "cfg", "cmd game list-configs " + pkg + " 2>/dev/null | grep -m1 'Scaling'");
        }
        return sb.toString();
    }

    static Map<String, String> parse(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null) return m;
        for (String line : raw.split("\n")) {
            int i = line.indexOf('=');
            if (i > 0) m.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
        }
        return m;
    }

    private static float parseF(String s, float def) {
        if (s == null) return def;
        try {
            return Float.parseFloat(s.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    static List<Check> evaluar(Context c, DeviceProfile dp, String pkg, int preset, float escalaObj) {
        List<Check> list = new ArrayList<>();
        if (dp == null) return list;
        if (!Sh.ready()) {
            list.add(new Check("wait", c.getString(R.string.row_wait), c.getString(R.string.none_dash), INFO));
            return list;
        }
        String raw = Sh.shell(cmdLectura(pkg));
        if (raw == null) {
            list.add(new Check("wait", c.getString(R.string.row_wait), c.getString(R.string.none_dash), INFO));
            return list;
        }
        Map<String, String> v = parse(raw);
        int uiHz = uiHz(dp, preset);

        boolean redOk = "0".equals(v.get("wifi")) && "0".equals(v.get("ble")) && "1".equals(v.get("thr"));
        list.add(new Check("red", c.getString(R.string.row_red),
                redOk ? c.getString(R.string.val_off) : c.getString(R.string.val_on), redOk ? OK : BAD));

        String mob = v.get("mob");
        boolean mobOk = mob == null || "0".equals(mob); // si no existe, el valor por defecto es desactivado
        list.add(new Check("mob", c.getString(R.string.row_mobile),
                mobOk ? c.getString(R.string.val_off) : c.getString(R.string.val_on), mobOk ? OK : BAD));

        float wa = parseF(v.get("wanim"), -1f), ta = parseF(v.get("tanim"), -1f), aa = parseF(v.get("aanim"), -1f);
        boolean animOk = Math.abs(wa - 0.5f) < 0.01f && Math.abs(ta - 0.5f) < 0.01f && Math.abs(aa - 0.5f) < 0.01f;
        String animVal = animOk ? "0.5x" : (fmtEscala(Math.max(wa, 0f)) + " / " + fmtEscala(Math.max(ta, 0f)) + " / " + fmtEscala(Math.max(aa, 0f)));
        list.add(new Check("anim", c.getString(R.string.row_anim), animVal, animOk ? OK : BAD));

        if (dp.matchContent) {
            String match = v.get("match");
            String matchNum = null;
            if (match != null) {
                Matcher mm = Pattern.compile("(\\d+)\\s*$").matcher(match);
                if (mm.find()) matchNum = mm.group(1);
            }
            boolean matchOk = "1".equals(matchNum);
            list.add(new Check("match", c.getString(R.string.row_match),
                    matchNum == null ? c.getString(R.string.val_na) : matchNum, matchOk ? OK : BAD));
        }

        // min_refresh_rate / peak_refresh_rate existen desde Android 11 (API 30).
        if (dp.sdk >= 30) {
            float min = parseF(v.get("min"), 0f), peak = parseF(v.get("peak"), 0f);
            boolean refOk = Math.abs(min - uiHz) <= 1f && Math.abs(peak - uiHz) <= 1f;
            String refVal = Math.round(min) + " / " + Math.round(peak) + " Hz";
            list.add(new Check("refresh", c.getString(R.string.row_refresh), refVal, refOk ? OK : BAD));
        }

        if ("OPLUS".equals(dp.oem)) {
            boolean shelfOk = "0".equals(v.get("shelf"));
            list.add(new Check("shelf", c.getString(R.string.row_shelf),
                    shelfOk ? c.getString(R.string.val_off) : c.getString(R.string.val_on), shelfOk ? OK : BAD));

            boolean netOk = "1".equals(v.get("net"));
            list.add(new Check("net", c.getString(R.string.row_esports),
                    netOk ? c.getString(R.string.val_on) : c.getString(R.string.val_off), netOk ? OK : BAD));

            boolean hpOk = "1".equals(v.get("hp"));
            list.add(new Check("hp", c.getString(R.string.row_hp),
                    hpOk ? c.getString(R.string.val_on) : c.getString(R.string.val_off), hpOk ? OK : BAD));
        }

        String zen = v.get("zen");
        boolean dndOk = "1".equals(zen) || "2".equals(zen) || "3".equals(zen);
        list.add(new Check("dnd", c.getString(R.string.row_dnd),
                dndOk ? c.getString(R.string.val_on) : c.getString(R.string.val_off), dndOk ? OK : INFO));

        if (pkg == null || pkg.isEmpty()) {
            list.add(new Check("game", c.getString(R.string.row_game), c.getString(R.string.val_choose_game), INFO));
        } else if (dp.cmdGame) {
            int fpsObj = preset;
            float scObj = escalaObj;

            String mode = null;
            String modes = v.get("modes");
            if (modes != null) {
                Matcher mm = Pattern.compile("current mode:\\s*([A-Za-z]+)").matcher(modes);
                if (mm.find()) mode = mm.group(1);
            }
            if (mode == null) {
                list.add(new Check("gnone", c.getString(R.string.row_game_gs_none), c.getString(R.string.val_na), INFO));
            } else {
                boolean customDisponible = true;
                int ai = modes.indexOf("available game modes");
                if (ai >= 0) customDisponible = modes.substring(ai).toLowerCase(Locale.US).contains("custom");

                if (!customDisponible) {
                    list.add(new Check("gmode", c.getString(R.string.row_game_no_custom), mode, INFO));
                    return list;
                }
                boolean modeOk = "custom".equals(mode);
                list.add(new Check("gmode", c.getString(R.string.row_game_mode), mode, modeOk ? OK : BAD));
                if (!dp.cmdGameInterventions) {
                    list.add(new Check("gcfg", c.getString(R.string.row_game_no_interv), c.getString(R.string.val_na), INFO));
                    return list;
                }

                int cfps = 0;
                float csc = 0f;
                String cfg = v.get("cfg");
                if (cfg != null) {
                    Matcher mf = Pattern.compile("Fps:(\\d+)").matcher(cfg);
                    if (mf.find()) {
                        try { cfps = Integer.parseInt(mf.group(1)); } catch (Throwable ignored) {}
                    }
                    Matcher ms = Pattern.compile("Scaling:([\\d.]+)").matcher(cfg);
                    if (ms.find()) csc = parseF(ms.group(1), 0f);
                }
                if (cfps > 0) {
                    boolean cfgOk = cfps == fpsObj && Math.abs(csc - scObj) < 0.02f;
                    String cfgVal = cfps + " fps \u00b7 " + fmtEscala(csc);
                    list.add(new Check("gcfg", c.getString(R.string.row_game_cfg), cfgVal, cfgOk ? OK : BAD));
                } else {
                    list.add(new Check("gcfg", c.getString(R.string.row_game_cfg), c.getString(R.string.val_no_override), INFO));
                }
            }
        } else {
            list.add(new Check("ghint", c.getString(R.string.row_game_ingame), c.getString(R.string.val_manual), INFO));
        }
        return list;
    }

    // ---------- aplicar ----------

    static String cmdAplicarSistema(DeviceProfile dp, int preset) {
        int ui = uiHz(dp, preset);
        StringBuilder sb = new StringBuilder();
        sb.append("settings put global wifi_scan_always_enabled 0; ");
        sb.append("settings put global ble_scan_always_enabled 0; ");
        sb.append("settings put global wifi_scan_throttle_enabled 1; ");
        sb.append("settings put global mobile_data_always_active 0; ");
        sb.append("settings put global window_animation_scale 0.5; ");
        sb.append("settings put global transition_animation_scale 0.5; ");
        sb.append("settings put global animator_duration_scale 0.5; ");
        if (dp.matchContent) sb.append("cmd display set-match-content-frame-rate-pref 1; ");
        sb.append("settings put system min_refresh_rate ").append(ui).append(".0; ");
        sb.append("settings put system peak_refresh_rate ").append(ui).append(".0; ");
        if (dp.matchContent && dp.screenW > 0 && dp.screenH > 0) {
            sb.append("cmd display set-user-preferred-display-mode ")
                    .append(dp.screenW).append(' ').append(dp.screenH).append(' ').append(ui).append(" 0; ");
        }
        if ("OPLUS".equals(dp.oem)) {
            sb.append("settings put global assistant_space_enable 0; ");
            sb.append("settings put global oplus.game.assistant.esports_network_enhancement_switch 1; ");
            sb.append("settings put system high_performance_mode_on 1; ");
        }
        return sb.toString();
    }

    static String cmdAplicarJuego(String pkg, int preset, DeviceProfile dp, float escalaObj) {
        StringBuilder sb = new StringBuilder();
        if (dp.cmdGameInterventions) {
            sb.append("cmd game set --fps ").append(preset)
                    .append(" --downscale ").append(fmtDownscale(escalaObj)).append(' ').append(pkg).append("; ");
        }
        if (dp.cmdGame) sb.append("cmd game mode custom ").append(pkg).append("; ");
        return sb.toString();
    }

    // Lista para el aviso de capacidades: que se puede hacer en este equipo y que no.
    static void capacidades(Context c, DeviceProfile dp, String pkg, List<String> si, List<String> no) {
        if (dp.cmdGameInterventions && dp.cmdGame) {
            si.add(c.getString(R.string.cap_game_full));
        } else if (dp.cmdGame) {
            si.add(c.getString(R.string.cap_game_mode_only));
            no.add(c.getString(R.string.cap_game_interv_no));
        } else {
            no.add(c.getString(R.string.cap_game_full_no));
        }
        if (dp.cmdGame) {
            boolean customOk = true;
            boolean known = false;
            if (pkg != null && !pkg.isEmpty()) {
                String raw = Sh.shell("cmd game list-modes " + pkg + " 2>/dev/null | grep -m1 'available game modes'");
                if (raw != null && raw.contains("available game modes")) {
                    known = true;
                    customOk = raw.toLowerCase(Locale.US).contains("custom");
                }
            }
            if (known && !customOk) no.add(c.getString(R.string.cap_game_custom_no_game));
            else si.add(c.getString(R.string.cap_game_custom));
        } else {
            no.add(c.getString(R.string.cap_game_custom_no));
        }
        if (dp.matchContent) si.add(c.getString(R.string.cap_match));
        else no.add(c.getString(R.string.cap_match_no));
        if (dp.sdk >= 30) si.add(c.getString(R.string.cap_refresh));
        else no.add(c.getString(R.string.cap_refresh_no));
        if ("OPLUS".equals(dp.oem)) si.add(c.getString(R.string.cap_oplus));
        else no.add(c.getString(R.string.cap_oplus_no));
        si.add(c.getString(R.string.cap_bg));
        if (dp.dnd) si.add(c.getString(R.string.cap_dnd));
        else no.add(c.getString(R.string.cap_dnd_no));
        if (dp.atraceGfx) si.add(c.getString(R.string.cap_monitor));
        else no.add(c.getString(R.string.cap_monitor_no));
        if (dp.thermal) si.add(c.getString(R.string.cap_thermal));
        else no.add(c.getString(R.string.cap_thermal_no));
        si.add(c.getString(R.string.cap_backup));
    }

    static void respaldar(SharedPreferences prefs, DeviceProfile dp, String pkg) {
        SharedPreferences.Editor ed = prefs.edit();
        for (String[] kv : SYS_KEYS) {
            String bk = "bk:" + kv[0] + ":" + kv[1];
            if (prefs.contains(bk)) continue;
            String val = Sh.shell("settings get " + kv[0] + " " + kv[1]);
            ed.putString(bk, val == null ? "null" : val.trim());
        }
        if (!prefs.contains("bk:display:match")) {
            String mv = Sh.shell("cmd display get-match-content-frame-rate-pref 2>/dev/null");
            if (mv != null) {
                Matcher mm = Pattern.compile("(\\d+)\\s*$").matcher(mv.trim());
                if (mm.find()) ed.putString("bk:display:match", mm.group(1));
            }
        }
        ed.apply();
        if (dp.cmdGame && dp.oem != null && pkg != null && !pkg.isEmpty()) {
            String raw = Sh.shell(cmdLectura(pkg));
            Map<String, String> v = parse(raw);
            SharedPreferences.Editor ed2 = prefs.edit();
            String modes = v.get("modes");
            if (modes != null && !prefs.contains("bk:game:mode:" + pkg)) {
                Matcher mm = Pattern.compile("current mode:\\s*([A-Za-z]+)").matcher(modes);
                if (mm.find()) ed2.putString("bk:game:mode:" + pkg, mm.group(1));
            }
            String cfg = v.get("cfg");
            if (cfg != null && !prefs.contains("bk:game:fps:" + pkg)) {
                Matcher mf = Pattern.compile("Fps:(\\d+)").matcher(cfg);
                Matcher ms = Pattern.compile("Scaling:([\\d.]+)").matcher(cfg);
                if (mf.find() && ms.find()) {
                    ed2.putString("bk:game:fps:" + pkg, mf.group(1));
                    ed2.putString("bk:game:scale:" + pkg, ms.group(1));
                }
            }
            ed2.apply();
        }
    }

    static boolean aplicar(Context c, DeviceProfile dp, String pkg, int preset, float escalaObj) {
        if (!Sh.ready() || dp == null) return false;
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        respaldar(prefs, dp, pkg);
        StringBuilder cmd = new StringBuilder(cmdAplicarSistema(dp, preset));
        if ((dp.cmdGame || dp.cmdGameInterventions) && pkg != null && !pkg.isEmpty()) cmd.append(cmdAplicarJuego(pkg, preset, dp, escalaObj));
        String out = Sh.shell(cmd.toString());
        if (out == null) return false;
        prefs.edit().putBoolean("applied", true).putInt("lastPreset", preset)
                .putFloat("lastScale", escalaObj)
                .putString("lastGame", pkg == null ? "" : pkg).apply();
        return true;
    }

    static boolean restaurar(Context c) {
        if (!Sh.ready()) return false;
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        StringBuilder cmd = new StringBuilder();
        Set<String> gamePkgs = new LinkedHashSet<>();
        Set<String> pkgPkgs = new LinkedHashSet<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            String k = e.getKey();
            if (!k.startsWith("bk:")) continue;
            String val = String.valueOf(e.getValue());
            if (k.startsWith("bk:pkg:")) {
                pkgPkgs.add(k.substring("bk:pkg:".length()));
            } else if (k.equals("bk:display:match")) {
                if (!val.isEmpty() && !"null".equals(val)) {
                    cmd.append("cmd display set-match-content-frame-rate-pref ").append(val).append("; ");
                }
            } else if (k.startsWith("bk:game:mode:")) {
                gamePkgs.add(k.substring("bk:game:mode:".length()));
            } else if (k.startsWith("bk:game:fps:") || k.startsWith("bk:game:scale:")) {
                int i = k.indexOf(':', 8);
                if (i > 0) gamePkgs.add(k.substring(i + 1));
            } else {
                String rest = k.substring(3);
                int i = rest.indexOf(':');
                if (i <= 0) continue;
                String ns = rest.substring(0, i), key = rest.substring(i + 1);
                if (val.isEmpty() || "null".equals(val)) {
                    cmd.append("settings delete ").append(ns).append(' ').append(key).append("; ");
                } else {
                    cmd.append("settings put ").append(ns).append(' ').append(key)
                            .append(" '").append(val.replace("'", "'\\''")).append("'; ");
                }
            }
        }
        for (String pkg : gamePkgs) {
            String mode = prefs.getString("bk:game:mode:" + pkg, null);
            String fps = prefs.getString("bk:game:fps:" + pkg, "0");
            String scale = prefs.getString("bk:game:scale:" + pkg, "0");
            try {
                if (Integer.parseInt(fps) > 0 && Float.parseFloat(scale) > 0f) {
                    cmd.append("cmd game set --fps ").append(fps).append(" --downscale ").append(scale)
                            .append(' ').append(pkg).append("; ");
                }
            } catch (Throwable ignored) {}
            if (mode != null && !mode.isEmpty()) {
                cmd.append("cmd game mode ").append(mode).append(' ').append(pkg).append("; ");
            }
        }
        for (String pkg : pkgPkgs) {
            if (!Debloat.esCritico(pkg)) cmd.append("pm enable --user 0 ").append(pkg).append("; ");
        }
        if (cmd.length() == 0) return true;
        String out = Sh.shell(cmd.toString());
        if (out == null) return false;
        SharedPreferences.Editor ed = prefs.edit().putBoolean("applied", false);
        for (String pkg : pkgPkgs) ed.remove("bk:pkg:" + pkg);
        ed.apply();
        return true;
    }
}
