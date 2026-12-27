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

    static final class RestaurarPlan {
        final String cmd;
        final List<String> pkgPkgs;

        RestaurarPlan(String cmd, List<String> pkgPkgs) {
            this.cmd = cmd;
            this.pkgPkgs = pkgPkgs;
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

    // ---------- lectura ----------

    private static void line(StringBuilder sb, String k, String cmd) {
        // Entre comillas: sin ellas el shell expande globs como "[standard,custom]" (p. ej. a "d" en /).
        sb.append("echo ").append(k).append("=\"$(").append(cmd).append(" | tr -d '\\r')\"\n");
    }

    private static boolean esOplus(DeviceProfile dp) {
        return dp != null && "OPLUS".equals(dp.oem);
    }

    // Version sin perfil: lee todo (util para pruebas); la app usa la version con DeviceProfile.
    static String cmdLectura(String pkg) {
        return cmdLectura(pkg, null);
    }

    // Solo consulta en el equipo lo que existe en su OEM/API/capacidades; no busca ajustes Oplus en otras marcas.
    static String cmdLectura(String pkg, DeviceProfile dp) {
        StringBuilder sb = new StringBuilder();
        line(sb, "wifi", "settings get global wifi_scan_always_enabled");
        line(sb, "ble", "settings get global ble_scan_always_enabled");
        line(sb, "thr", "settings get global wifi_scan_throttle_enabled");
        line(sb, "mob", "settings get global mobile_data_always_active");
        line(sb, "wanim", "settings get global window_animation_scale");
        line(sb, "tanim", "settings get global transition_animation_scale");
        line(sb, "aanim", "settings get global animator_duration_scale");
        if (dp == null || dp.sdk >= 30) {
            line(sb, "min", "settings get system min_refresh_rate");
            line(sb, "peak", "settings get system peak_refresh_rate");
        }
        if (dp == null || dp.matchContent) {
            line(sb, "match", "cmd display get-match-content-frame-rate-pref 2>/dev/null");
        }
        if (dp == null || esOplus(dp)) {
            line(sb, "shelf", "settings get global assistant_space_enable");
            line(sb, "net", "settings get global oplus.game.assistant.esports_network_enhancement_switch");
            line(sb, "hp", "settings get system high_performance_mode_on");
        }
        line(sb, "zen", "settings get global zen_mode");
        if (pkg != null && !pkg.isEmpty() && (dp == null || dp.cmdGame)) {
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
        String raw = Sh.shell(cmdLectura(pkg, dp));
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

        if (esOplus(dp)) {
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

    private static void addChecked(StringBuilder sb, String cmd) {
        sb.append(cmd).append(" || fail=1; ");
    }

    private static String checkedWrap(String body) {
        return "fail=0; " + body + "exit $fail";
    }

    // En OxygenOS escribir el mismo valor no re-evalúa el refresco (la pantalla queda
    // en 60/120 tras el boost de cambio de app); pasar por 0.0 fuerza a elegir el modo.
    static String refreshOps(int ui) {
        StringBuilder sb = new StringBuilder();
        addChecked(sb, "settings put system min_refresh_rate 0.0");
        addChecked(sb, "settings put system peak_refresh_rate 0.0");
        addChecked(sb, "settings put system min_refresh_rate " + ui + ".0");
        addChecked(sb, "settings put system peak_refresh_rate " + ui + ".0");
        return sb.toString();
    }

    private static String sistemaOps(DeviceProfile dp, int preset) {
        int ui = uiHz(dp, preset);
        StringBuilder sb = new StringBuilder();
        addChecked(sb, "settings put global wifi_scan_always_enabled 0");
        addChecked(sb, "settings put global ble_scan_always_enabled 0");
        addChecked(sb, "settings put global wifi_scan_throttle_enabled 1");
        addChecked(sb, "settings put global mobile_data_always_active 0");
        addChecked(sb, "settings put global window_animation_scale 0.5");
        addChecked(sb, "settings put global transition_animation_scale 0.5");
        addChecked(sb, "settings put global animator_duration_scale 0.5");
        if (dp.matchContent) addChecked(sb, "cmd display set-match-content-frame-rate-pref 1");
        sb.append(refreshOps(ui));
        if ("OPLUS".equals(dp.oem)) {
            addChecked(sb, "settings put global assistant_space_enable 0");
            addChecked(sb, "settings put global oplus.game.assistant.esports_network_enhancement_switch 1");
            addChecked(sb, "settings put system high_performance_mode_on 1");
        }
        return sb.toString();
    }

    private static String juegoOps(String pkg, int preset, DeviceProfile dp, float escalaObj) {
        StringBuilder sb = new StringBuilder();
        if (dp.cmdGameInterventions) {
            addChecked(sb, "cmd game set --fps " + preset
                    + " --downscale " + fmtDownscale(escalaObj) + " " + pkg);
        }
        if (dp.cmdGame) addChecked(sb, "cmd game mode custom " + pkg);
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
            if (known && customOk) si.add(c.getString(R.string.cap_game_custom));
            else if (known) no.add(c.getString(R.string.cap_game_custom_no_game));
            else no.add(c.getString(R.string.cap_game_custom_unknown));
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

    // Lee todos los backups faltantes en una sola llamada de shell. Devuelve false si no se pudo leer.
    static boolean respaldar(SharedPreferences prefs, DeviceProfile dp, String pkg) {
        StringBuilder script = new StringBuilder();
        List<String[]> pending = new ArrayList<>();
        int idx = 0;
        for (String[] kv : SYS_KEYS) {
            String bk = "bk:" + kv[0] + ":" + kv[1];
            if (prefs.contains(bk)) continue;
            String key = "k" + idx++;
            line(script, key, "settings get " + kv[0] + " " + kv[1]);
            pending.add(new String[]{bk, key});
        }
        boolean wantMatch = !prefs.contains("bk:display:match");
        String matchKey = "k" + idx++;
        if (wantMatch) line(script, matchKey, "cmd display get-match-content-frame-rate-pref 2>/dev/null");

        boolean gameBackup = dp != null && dp.cmdGame && pkg != null && !pkg.isEmpty()
                && !prefs.contains("bk:game:mode:" + pkg);
        if (gameBackup) {
            line(script, "gmode", "cmd game list-modes " + pkg + " 2>/dev/null | grep -m1 'current mode'");
            line(script, "gcfg", "cmd game list-configs " + pkg + " 2>/dev/null | grep -m1 'Scaling'");
        }
        if (pending.isEmpty() && !wantMatch && !gameBackup) return true;

        Sh.Result r = Sh.exec(script.toString());
        if (r.code == -1 || r.code == -2) return false;
        Map<String, String> v = parse(r.out);
        for (String[] p : pending) {
            String val = v.get(p[1]);
            if (val == null || val.isEmpty()) return false;
        }
        SharedPreferences.Editor ed = prefs.edit();
        for (String[] p : pending) ed.putString(p[0], v.get(p[1]).trim());
        if (wantMatch) {
            String mv = v.get(matchKey);
            if (mv != null) {
                Matcher mm = Pattern.compile("(\\d+)\\s*$").matcher(mv.trim());
                if (mm.find()) ed.putString("bk:display:match", mm.group(1));
            }
        }
        if (gameBackup) {
            String modes = v.get("gmode");
            if (modes != null) {
                Matcher mm = Pattern.compile("current mode:\\s*([A-Za-z]+)").matcher(modes);
                if (mm.find()) ed.putString("bk:game:mode:" + pkg, mm.group(1));
            }
            String cfg = v.get("gcfg");
            if (cfg != null) {
                Matcher mf = Pattern.compile("Fps:(\\d+)").matcher(cfg);
                Matcher ms = Pattern.compile("Scaling:([\\d.]+)").matcher(cfg);
                if (mf.find() && ms.find()) {
                    ed.putString("bk:game:fps:" + pkg, mf.group(1));
                    ed.putString("bk:game:scale:" + pkg, ms.group(1));
                }
            }
        }
        ed.apply();
        return true;
    }

    static boolean aplicar(Context c, DeviceProfile dp, String pkg, int preset, float escalaObj) {
        if (!Sh.ready() || dp == null) {
            Diag.log(c, "aplicar", "omitido: shizuku_listo=" + Sh.ready() + " perfil=" + (dp != null));
            return false;
        }
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!respaldar(prefs, dp, pkg)) {
            Diag.log(c, "aplicar", "fallo el respaldo de valores originales pkg=" + pkg);
            return false;
        }
        StringBuilder body = new StringBuilder(sistemaOps(dp, preset));
        if ((dp.cmdGame || dp.cmdGameInterventions) && pkg != null && !pkg.isEmpty()) {
            body.append(juegoOps(pkg, preset, dp, escalaObj));
        }
        Diag.log(c, "aplicar", "pkg=" + pkg + " preset=" + preset + " escala=" + fmtDownscale(escalaObj)
                + " oem=" + dp.oem + " cmdGame=" + dp.cmdGame);
        Sh.Result r = Sh.exec(checkedWrap(body.toString()));
        if (!r.ok()) {
            Diag.log(c, "aplicar", "fallo rc=" + r.code + " err=" + r.err);
            return false;
        }
        prefs.edit().putBoolean("applied", true).putInt("lastPreset", preset)
                .putFloat("lastScale", escalaObj)
                .putString("lastGame", pkg == null ? "" : pkg).apply();
        Diag.log(c, "aplicar", "ok");
        return true;
    }

    // Arma el script de restauracion a partir de las preferencias (funcion pura para pruebas).
    static RestaurarPlan planRestaurar(Map<String, ?> all) {
        StringBuilder body = new StringBuilder();
        Set<String> gamePkgs = new LinkedHashSet<>();
        Set<String> pkgPkgs = new LinkedHashSet<>();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            if (k == null || !k.startsWith("bk:")) continue;
            String val = e.getValue() == null ? "null" : String.valueOf(e.getValue());
            if (k.startsWith("bk:pkg:")) {
                String pkg = k.substring("bk:pkg:".length());
                if (!Debloat.esCritico(pkg)) pkgPkgs.add(pkg);
            } else if (k.equals("bk:display:match")) {
                if (val.matches("\\d+")) addChecked(body, "cmd display set-match-content-frame-rate-pref " + val);
            } else if (k.startsWith("bk:game:mode:")) {
                String pkg = k.substring("bk:game:mode:".length());
                if (pkg.matches("[A-Za-z0-9_.]+")) gamePkgs.add(pkg);
            } else if (k.startsWith("bk:game:fps:") || k.startsWith("bk:game:scale:")) {
                int i = k.indexOf(':', 8);
                if (i > 0) {
                    String pkg = k.substring(i + 1);
                    if (pkg.matches("[A-Za-z0-9_.]+")) gamePkgs.add(pkg);
                }
            } else {
                String rest = k.substring(3);
                int i = rest.indexOf(':');
                if (i <= 0) continue;
                String ns = rest.substring(0, i), key = rest.substring(i + 1);
                if (!ns.matches("[a-z]+") || !key.matches("[A-Za-z0-9_.]+")) continue;
                if (val.isEmpty() || "null".equals(val)) {
                    addChecked(body, "settings delete " + ns + " " + key);
                } else {
                    addChecked(body, "settings put " + ns + " " + key + " '" + val.replace("'", "'\\''") + "'");
                }
            }
        }
        for (String pkg : gamePkgs) {
            String mode = all.get("bk:game:mode:" + pkg) == null ? null : String.valueOf(all.get("bk:game:mode:" + pkg));
            String fps = all.get("bk:game:fps:" + pkg) == null ? null : String.valueOf(all.get("bk:game:fps:" + pkg));
            String scale = all.get("bk:game:scale:" + pkg) == null ? null : String.valueOf(all.get("bk:game:scale:" + pkg));
            try {
                if (fps != null && scale != null && Integer.parseInt(fps) > 0 && scale.matches("[0-9.]+")
                        && Float.parseFloat(scale) > 0f) {
                    addChecked(body, "cmd game set --fps " + Integer.parseInt(fps) + " --downscale " + scale + " " + pkg);
                }
            } catch (Throwable ignored) {}
            if (mode != null && mode.matches("[A-Za-z]+")) {
                addChecked(body, "cmd game mode " + mode + " " + pkg);
            }
        }
        return new RestaurarPlan(checkedWrap(body.toString()), new ArrayList<>(pkgPkgs));
    }

    static boolean restaurar(Context c) {
        if (!Sh.ready()) {
            Diag.log(c, "restaurar", "omitido: Shizuku no listo");
            return false;
        }
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        RestaurarPlan plan = planRestaurar(prefs.getAll());
        Diag.log(c, "restaurar", "inicio paquetes_debloat=" + plan.pkgPkgs.size()
                + " copias=" + (plan.cmd.length() > "fail=0; exit $fail".length()));
        Sh.Result r = Sh.exec(plan.cmd);
        if (!r.ok()) {
            Diag.log(c, "restaurar", "ajustes/juego rc=" + r.code + " err=" + r.err);
            return false;
        }
        if (!plan.pkgPkgs.isEmpty()) {
            int enabled = Debloat.habilitar(c, plan.pkgPkgs);
            if (enabled != plan.pkgPkgs.size()) {
                Diag.log(c, "restaurar", "debloat " + enabled + "/" + plan.pkgPkgs.size() + " pkgs=" + plan.pkgPkgs);
                return false;
            }
        }
        SharedPreferences.Editor ed = prefs.edit().putBoolean("applied", false);
        for (String k : new ArrayList<>(prefs.getAll().keySet())) {
            if (k.startsWith("bk:")) ed.remove(k);
        }
        ed.apply();
        Diag.log(c, "restaurar", "ok");
        return true;
    }
}
