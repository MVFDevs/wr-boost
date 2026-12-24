package com.martin.wrboost;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Analiza la ultima grabacion del monitor y arma recomendaciones de perfil (preset / escala).
final class Analisis {
    static final class Resultado {
        boolean hayDatos = false;
        int total = 0, enJuego = 0, conFps = 0;
        double fpsAvg = 0, fpsMin = 0, jankAvg = 0, gpuAvg = 0, gpuMax = 0;
        double skinMax = 0, cpuMax = 0, ramMin = 0, pssMax = 0, pctCalor = 0;
        double swapUsedMax = 0, gameSwapMax = 0, kswapdMax = 0, memAvailMin = 0;
        int thermalMax = 0, hz = 0;
        int presetsUsados = 60;
        float escalaUsada = 0.70f;
        final List<String> recomendaciones = new ArrayList<>();
        String accionTipo = null; // "preset" | "scale"
        int accionPreset = 0;
        float accionEscala = 0f;
        String accionTexto = null;
        boolean sugerirCerrarApps = false;
    }

    private Analisis() {}

    static List<Monitor.Muestra> leerCsv(Context c) {
        File f = new File(c.getFilesDir(), "last_monitor.csv");
        if (!f.exists()) return new ArrayList<>();
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int off = 0, r;
            while (off < buf.length && (r = fis.read(buf, off, buf.length - off)) > 0) off += r;
            return parseCsv(new String(buf, 0, off, StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }
    }

    // Parser puro del CSV (compatible con archivos viejos de 21 columnas y nuevos de 26).
    static List<Monitor.Muestra> parseCsv(String s) {
        List<Monitor.Muestra> out = new ArrayList<>();
        if (s == null) return out;
        String[] lines = s.split("\n");
        for (int i = 1; i < lines.length; i++) {
            String ln = lines[i].trim();
            if (ln.isEmpty()) continue;
            String[] col = ln.split(",");
            if (col.length < 21) continue;
            Monitor.Muestra m = new Monitor.Muestra();
            m.time = col[0];
            m.fpsAvg = d(col[1]);
            m.fpsMin = d(col[2]);
            m.fpsMax = d(col[3]);
            m.fpsQueue = d(col[4]);
            m.frameMed = d(col[5]);
            m.frameP95 = d(col[6]);
            m.jank = d(col[7]);
            m.gpuLoadAvg = (int) d(col[8]);
            m.gpuLoadMax = (int) d(col[9]);
            m.gpuFreqAvg = (int) d(col[10]);
            m.gpuFreqMax = (int) d(col[11]);
            m.thermal = (int) d(col[12]);
            m.tempCpu = (int) d(col[13]);
            m.tempGpu = (int) d(col[14]);
            m.tempSkin = (int) d(col[15]);
            m.battTemp10 = (int) Math.round(d(col[16]) * 10);
            m.pss = (int) d(col[17]);
            m.ramFree = (int) d(col[18]);
            m.activeHz = (int) d(col[19]);
            m.running = (int) d(col[20]);
            if (col.length >= 26) {
                m.swapUsedMb = (int) d(col[21]);
                m.zramPhysMb = (int) d(col[22]);
                m.gameSwapMb = (int) d(col[23]);
                m.memAvailMb = (int) d(col[24]);
                m.kswapdPct = d(col[25]);
            }
            out.add(m);
        }
        return out;
    }

    private static double d(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String f1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String txt(Context c, int res, Object... args) {
        if (c == null) return "";
        return args.length == 0 ? c.getString(res) : c.getString(res, args);
    }

    private static int bajarPreset(DeviceProfile dp, int preset) {
        if (preset >= 120) return Cat.presetSoportado(dp, 90) ? 90 : 60;
        if (preset >= 90) return 60;
        return 60;
    }

    private static int subirPreset(DeviceProfile dp, int preset) {
        if (preset < 90 && Cat.presetSoportado(dp, 90)) return 90;
        if (preset < 120 && Cat.presetSoportado(dp, 120)) return 120;
        return preset;
    }

    private static float bajarEscala(DeviceProfile dp, float escala) {
        if (dp == null || dp.downscaleOpciones.length == 0) return 0f;
        float best = 0f;
        for (float o : dp.downscaleOpciones) {
            if (o < escala - 0.001f && o > best) best = o;
        }
        return best;
    }

    private static float subirEscala(DeviceProfile dp, float escala) {
        if (dp == null || dp.downscaleOpciones.length == 0) return 0f;
        float best = 0f;
        for (float o : dp.downscaleOpciones) {
            if (o > escala + 0.001f && (best == 0f || o < best)) best = o;
        }
        return best;
    }

    static Resultado analizar(Context c, List<Monitor.Muestra> ms, DeviceProfile dp, int preset, float escala) {
        Resultado r = new Resultado();
        r.presetsUsados = preset;
        r.escalaUsada = escala;
        if (ms == null || ms.isEmpty()) return r;
        r.hayDatos = true;
        r.total = ms.size();

        List<Monitor.Muestra> juego = new ArrayList<>();
        for (Monitor.Muestra m : ms) if (m.running == 1) juego.add(m);
        r.enJuego = juego.size();
        List<Monitor.Muestra> base = r.enJuego > 0 ? juego : ms;

        double sumFps = 0, sumMin = 0, sumJank = 0, sumGpu = 0;
        double ramMin = Double.MAX_VALUE;
        int nFps = 0, nJank = 0, nGpu = 0, calor = 0, sumHz = 0, nHz = 0;
        for (Monitor.Muestra m : base) {
            if (m.tempSkin > r.skinMax) r.skinMax = m.tempSkin;
            if (m.tempCpu > r.cpuMax) r.cpuMax = m.tempCpu;
            if (m.thermal > r.thermalMax) r.thermalMax = m.thermal;
            if (m.thermal >= 2) calor++;
            if (m.ramFree > 0 && m.ramFree < ramMin) ramMin = m.ramFree;
            if (m.pss > r.pssMax) r.pssMax = m.pss;
            if (m.activeHz > 0) {
                sumHz += m.activeHz;
                nHz++;
            }
            if (m.swapUsedMb > r.swapUsedMax) r.swapUsedMax = m.swapUsedMb;
            if (m.gameSwapMb > r.gameSwapMax) r.gameSwapMax = m.gameSwapMb;
            if (m.kswapdPct > r.kswapdMax) r.kswapdMax = m.kswapdPct;
            if (m.memAvailMb > 0 && (r.memAvailMin == 0 || m.memAvailMb < r.memAvailMin)) r.memAvailMin = m.memAvailMb;
            if (m.gpuLoadAvg > 0 || m.gpuLoadMax > 0) {
                sumGpu += m.gpuLoadAvg;
                if (m.gpuLoadMax > r.gpuMax) r.gpuMax = m.gpuLoadMax;
                nGpu++;
            }
            if (m.fpsAvg > 0) {
                sumFps += m.fpsAvg;
                sumMin += m.fpsMin;
                sumJank += m.jank;
                nFps++;
                nJank++;
            }
        }
        r.conFps = nFps;
        if (nFps > 0) {
            r.fpsAvg = sumFps / nFps;
            r.fpsMin = sumMin / nFps;
            r.jankAvg = nJank > 0 ? sumJank / nJank : 0;
        }
        if (nGpu > 0) r.gpuAvg = sumGpu / nGpu;
        if (ramMin != Double.MAX_VALUE) r.ramMin = ramMin;
        if (nHz > 0) r.hz = Math.round((float) sumHz / nHz);
        r.pctCalor = base.isEmpty() ? 0 : 100.0 * calor / base.size();

        boolean inestable = nFps > 0 && (r.fpsAvg < preset - 4
                || r.fpsMin < Math.max(25, preset * 0.85)
                || r.jankAvg > 8);
        boolean calorAlto = r.thermalMax >= 2 || r.skinMax >= 47 || r.pctCalor >= 15;
        boolean gpuAlta = nGpu > 0 && (r.gpuAvg >= 85 || r.gpuMax >= 97);
        boolean gpuHolgada = nGpu > 0 && r.gpuAvg <= 55 && !calorAlto;

        if (r.enJuego < 3) {
            r.recomendaciones.add(txt(c, R.string.rec_few, String.valueOf(r.enJuego)));
        } else if (nFps == 0) {
            r.recomendaciones.add(txt(c, R.string.rec_no_fps));
        } else if (inestable || calorAlto || gpuAlta) {
            if (preset > 60) {
                int lower = bajarPreset(dp, preset);
                String nombre = txt(c, Cat.presetNombreRes(lower));
                r.recomendaciones.add(txt(c, R.string.rec_lower_preset,
                        f1(r.fpsAvg), f1(r.fpsMin), f1(r.jankAvg), f1(r.gpuAvg), nombre));
                r.accionTipo = "preset";
                r.accionPreset = lower;
                r.accionTexto = txt(c, R.string.an_action_preset, nombre);
            } else {
                float lower = bajarEscala(dp, escala);
                if (lower > 0f && lower < escala) {
                    r.recomendaciones.add(txt(c, R.string.rec_lower_scale,
                            f1(r.gpuAvg), f1(r.skinMax), Cat.fmtEscala(escala), Cat.fmtEscala(lower)));
                    r.accionTipo = "scale";
                    r.accionEscala = lower;
                    r.accionTexto = txt(c, R.string.an_action_scale, Cat.fmtEscala(lower));
                } else {
                    r.recomendaciones.add(txt(c, R.string.rec_maxed));
                }
            }
        } else if (gpuHolgada) {
            int higher = subirPreset(dp, preset);
            if (higher > preset) {
                String nombre = txt(c, Cat.presetNombreRes(higher));
                r.recomendaciones.add(txt(c, R.string.rec_raise_preset, f1(r.gpuAvg), nombre));
                r.accionTipo = "preset";
                r.accionPreset = higher;
                r.accionTexto = txt(c, R.string.an_action_preset, nombre);
            } else {
                float up = subirEscala(dp, escala);
                if (up > 0f) {
                    r.recomendaciones.add(txt(c, R.string.rec_raise_scale,
                            f1(r.gpuAvg), Cat.fmtEscala(escala), Cat.fmtEscala(up)));
                    r.accionTipo = "scale";
                    r.accionEscala = up;
                    r.accionTexto = txt(c, R.string.an_action_scale, Cat.fmtEscala(up));
                } else {
                    r.recomendaciones.add(txt(c, R.string.rec_stable,
                            f1(r.fpsAvg), f1(r.gpuAvg), String.valueOf(r.thermalMax)));
                }
            }
        } else {
            r.recomendaciones.add(txt(c, R.string.rec_stable,
                    f1(r.fpsAvg), f1(r.gpuAvg), String.valueOf(r.thermalMax)));
        }

        if (r.ramMin > 0 && r.ramMin < 600) {
            r.recomendaciones.add(txt(c, R.string.rec_ram, String.valueOf(Math.round(r.ramMin))));
        }
        if (r.gameSwapMax >= 300 || r.kswapdMax >= 5.0 || (r.memAvailMin > 0 && r.memAvailMin < 600)) {
            r.sugerirCerrarApps = true;
            r.recomendaciones.add(txt(c, R.string.rec_swap,
                    String.valueOf(Math.round(r.gameSwapMax)), String.valueOf(Math.round(r.swapUsedMax)),
                    f1(r.kswapdMax), String.valueOf(Math.round(r.memAvailMin))));
        }
        return r;
    }
}
