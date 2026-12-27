package com.martin.wrboost;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;

// Pestana Monitor: vista en vivo, grabacion en segundo plano y muestreo periodico.
final class MonitorPage {
    interface Listener {
        DeviceProfile profile();
        String activeGame();
        int activePreset();
        float escalaActiva();
        boolean liveVisible();
        boolean analysisVisible();
        boolean isDestroyed();
        String gameLabel();
        void onAnalysisRequested();
    }

    private static final long MON_PERIOD_MS = 9000;

    private final Ui ui;
    private final SharedPreferences prefs;
    private final ExecutorService sampleExecutor;
    private final Listener listener;
    final LinearLayout root;
    private final Button btnMon;
    private final TextView monState;
    private final Map<String, View[]> monRows = new LinkedHashMap<>();

    private boolean sampleBusy = false, wasRecording = false, pendingStart = false;
    private boolean monAvisoAnalisis = false;
    private long lastSampleAt = 0;
    private Monitor.Muestra lastMuestra, lastRendered;

    MonitorPage(Ui ui, SharedPreferences prefs, ExecutorService sampleExecutor, Listener l) {
        this.ui = ui;
        this.prefs = prefs;
        this.sampleExecutor = sampleExecutor;
        this.listener = l;
        root = ui.page();
        root.addView(ui.section(ui.str(R.string.section_monitor)));
        btnMon = ui.button(ui.str(R.string.mon_btn_start), true);
        btnMon.setOnClickListener(v -> toggleRecording());
        root.addView(btnMon, ui.lpBtn(ui.dp(8)));
        monState = ui.text("", Ui.C_MUTED, 13, false);
        monState.setPadding(0, 0, 0, ui.dp(12));
        root.addView(monState);
        LinearLayout monBox = ui.page();
        root.addView(monBox);
        String[] monKeys = {"mon_fps", "mon_frame", "mon_gpu", "mon_thermal", "mon_temps", "mon_pss", "mon_ram", "mon_hz",
                "mon_swap", "mon_memavail", "mon_kswapd"};
        int[] monTitles = {R.string.mon_fps, R.string.mon_frame, R.string.mon_gpu, R.string.mon_thermal,
                R.string.mon_temps, R.string.mon_pss, R.string.mon_ram, R.string.mon_hz,
                R.string.mon_swap, R.string.mon_memavail, R.string.mon_kswapd};
        int[] monDescs = {R.string.desc_mon_fps, R.string.desc_mon_frame, R.string.desc_mon_gpu, R.string.desc_mon_thermal,
                R.string.desc_mon_temps, R.string.desc_mon_pss, R.string.desc_mon_ram, R.string.desc_mon_hz,
                R.string.desc_mon_swap, R.string.desc_mon_memavail, R.string.desc_mon_kswapd};
        for (int i = 0; i < monKeys.length; i++) {
            View[] arr = ui.addCheckRow(monBox, monRows, monKeys[i], ui.str(monTitles[i]), ui.str(monDescs[i]));
            ui.setCheckRow(arr, Ui.ST_INFO, ui.str(R.string.none_dash));
        }
    }

    void setPendingStart(boolean pending) {
        pendingStart = pending;
    }

    boolean pendingStart() {
        return pendingStart;
    }

    void onTabShown() {
        lastSampleAt = 0;
        updateState();
    }

    void clearAnalysisNotice() {
        monAvisoAnalisis = false;
    }

    void invalidateSample() {
        lastMuestra = null;
    }

    void toggleRecording() {
        if (!Sh.ready()) {
            ui.toast(R.string.mon_need_shizuku);
            return;
        }
        if (!MonitorService.recording) {
            if (Build.VERSION.SDK_INT >= 33
                    && ui.a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                pendingStart = true;
                ui.a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 99);
                return;
            }
            startRecordingNow();
        } else {
            MonitorService.stop(ui.a);
        }
    }

    private void startRecordingNow() {
        lastRendered = null;
        lastMuestra = null;
        monAvisoAnalisis = false;
        prefs.edit().putInt("rec_preset", listener.activePreset())
                .putFloat("rec_scale", listener.escalaActiva()).apply();
        MonitorService.start(ui.a);
        setRecording(true);
        updateState();
    }

    void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode != 99) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        boolean start = pendingStart;
        pendingStart = false;
        if (granted) {
            if (start) startRecordingNow();
        } else if (start) {
            ui.toastLong(R.string.mon_need_notif);
        }
    }

    // Sincroniza la UI con el servicio de grabacion (que sigue muestreando aunque la app este en segundo plano).
    void syncMonitor() {
        boolean rec = MonitorService.recording;
        setRecording(rec);
        if (rec) {
            Monitor.Muestra m = MonitorService.lastMuestra;
            if (m != null && m != lastRendered) {
                lastRendered = m;
                lastMuestra = m;
                renderMuestra(m, listener.activePreset());
            }
            setMessage(ui.str(R.string.mon_recording, MonitorService.sampleCount));
        } else if (wasRecording) {
            String path = MonitorService.lastSavedPath;
            String msg = path != null ? ui.str(R.string.mon_saved, path) : ui.str(R.string.mon_save_fail);
            ui.toastLongMsg(msg);
            monAvisoAnalisis = path != null;
            updateState();
            if (listener.analysisVisible()) listener.onAnalysisRequested();
        }
        wasRecording = rec;
    }

    void maybeSample(boolean ready) {
        boolean want = ready && listener.profile() != null && !listener.activeGame().isEmpty()
                && !MonitorService.recording && listener.liveVisible();
        if (!want || sampleBusy) return;
        long now = SystemClock.elapsedRealtime();
        if (lastSampleAt != 0 && now - lastSampleAt < MON_PERIOD_MS) return;
        sampleBusy = true;
        lastSampleAt = now;
        final String fg = listener.activeGame();
        try {
            sampleExecutor.execute(() -> {
                Monitor.Muestra m = null;
                try {
                    m = Monitor.muestrear(ui.a, fg);
                } catch (Throwable ignored) {}
                final Monitor.Muestra fm = m;
                ui.a.runOnUiThread(() -> {
                    sampleBusy = false;
                    if (listener.isDestroyed() || fm == null) return;
                    lastMuestra = fm;
                    lastRendered = fm;
                    renderMuestra(fm, listener.activePreset());
                    updateState();
                });
            });
        } catch (Throwable ignored) {
            sampleBusy = false;
        }
    }

    void updateState() {
        if (!Sh.ready()) {
            setMessage(ui.str(R.string.mon_need_shizuku));
            return;
        }
        if (MonitorService.recording) {
            setMessage(ui.str(R.string.mon_recording, MonitorService.sampleCount));
            return;
        }
        if (monAvisoAnalisis) {
            setMessage(ui.str(R.string.mon_go_analysis));
            return;
        }
        if (lastMuestra != null && lastMuestra.running == 0) {
            setMessage(ui.str(R.string.mon_game_closed, listener.gameLabel()));
        } else {
            setMessage(ui.str(R.string.mon_idle));
        }
    }

    void reset() {
        lastMuestra = null;
        lastRendered = null;
        lastSampleAt = 0;
        monAvisoAnalisis = false;
        wasRecording = false;
        pendingStart = false;
        sampleBusy = false;
        MonitorService.lastMuestra = null;
        MonitorService.lastSavedPath = null;
        MonitorService.sampleCount = 0;
        for (Map.Entry<String, View[]> e : monRows.entrySet()) {
            ui.setCheckRow(e.getValue(), Ui.ST_INFO, ui.str(R.string.none_dash));
        }
        updateState();
    }

    private void setRecording(boolean rec) {
        ui.setTxt(btnMon, ui.str(rec ? R.string.mon_btn_stop : R.string.mon_btn_start));
    }

    private void setMessage(String msg) {
        ui.setTxt(monState, msg);
    }

    void renderMuestra(Monitor.Muestra m, int activePreset) {
        if (m.fpsAvg > 0) {
            boolean ok = m.fpsAvg >= Math.max(30, activePreset - 3);
            ui.setCheckRow(monRows.get("mon_fps"), ok ? Ui.ST_OK : Ui.ST_BAD,
                    String.format(Locale.US, "%.1f (min %d / max %d)", m.fpsAvg, (int) m.fpsMin, (int) m.fpsMax));
        } else {
            ui.setCheckRow(monRows.get("mon_fps"), Ui.ST_INFO, ui.str(R.string.none_dash));
        }
        if (m.frameMed > 0) {
            ui.setCheckRow(monRows.get("mon_frame"), m.jank <= 10 ? Ui.ST_OK : Ui.ST_BAD,
                    String.format(Locale.US, "%.1f ms \u00b7 p95 %.1f \u00b7 %.1f%%", m.frameMed, m.frameP95, m.jank));
        } else {
            ui.setCheckRow(monRows.get("mon_frame"), Ui.ST_INFO, ui.str(R.string.none_dash));
        }
        if (m.gpuLoadAvg > 0 || m.gpuFreqAvg > 0) {
            ui.setCheckRow(monRows.get("mon_gpu"), Ui.ST_INFO, m.gpuLoadAvg + "% \u00b7 " + m.gpuFreqAvg + " MHz");
        } else {
            ui.setCheckRow(monRows.get("mon_gpu"), Ui.ST_INFO, ui.str(R.string.none_dash));
        }
        ui.setCheckRow(monRows.get("mon_thermal"), m.thermal <= 1 ? Ui.ST_OK : Ui.ST_BAD, m.thermal + " \u00b7 " + ui.thermalName(m.thermal));
        ui.setCheckRow(monRows.get("mon_temps"), Ui.ST_INFO, m.tempCpu + " \u00b7 " + m.tempGpu + " \u00b7 " + m.tempSkin + " \u00b0C");
        ui.setCheckRow(monRows.get("mon_pss"), Ui.ST_INFO, m.pss > 0 ? m.pss + " MB" : ui.str(R.string.none_dash));
        ui.setCheckRow(monRows.get("mon_ram"), Ui.ST_INFO, m.ramFree + " MB");
        ui.setCheckRow(monRows.get("mon_hz"), Ui.ST_INFO, m.activeHz + " Hz");
        boolean swapOk = m.gameSwapMb < 300 && m.kswapdPct < 5.0 && (m.memAvailMb == 0 || m.memAvailMb >= 600);
        ui.setCheckRow(monRows.get("mon_swap"), swapOk ? Ui.ST_OK : Ui.ST_BAD,
                ui.fmtMb(m.swapUsedMb) + " \u00b7 " + ui.fmtMb(m.gameSwapMb));
        ui.setCheckRow(monRows.get("mon_memavail"), m.memAvailMb <= 0 ? Ui.ST_INFO : (m.memAvailMb >= 600 ? Ui.ST_OK : Ui.ST_BAD), ui.fmtMb(m.memAvailMb));
        ui.setCheckRow(monRows.get("mon_kswapd"), m.kswapdPct <= 2.0 ? Ui.ST_OK : (m.kswapdPct >= 5.0 ? Ui.ST_BAD : Ui.ST_INFO),
                String.format(Locale.US, "%.1f %%", m.kswapdPct));
    }
}
