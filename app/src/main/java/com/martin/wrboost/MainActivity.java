package com.martin.wrboost;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

// Coordinador de la pantalla principal: ciclo de vida, Shizuku, acciones, actualizador e instalador.
// La UI de cada pestana vive en su propia clase (EstadoPage, JuegosPage, EquipoPage, MonitorPage,
// AnalisisPage, WizardPage) y los estilos compartidos en Ui.
public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 4242;
    private static final long TICK_MS = 2000;
    static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String SHIZUKU_ASSET = "shizuku.apk";
    private static final String SHIZUKU_SHA256 = "6e273ab0e991c4e79bc8b1bbb9b9dd739ccac1a8712a541a214078886b7b790f";

    private Ui ui;
    private SharedPreferences prefs;
    private DeviceProfile dp;
    private List<Juegos.Juego> games = new ArrayList<>();
    private String activeGame = "";
    private int activePreset = 60;
    private float escalaActiva = 0.70f;
    private int tab = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService statusExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService sampleExecutor = Executors.newSingleThreadExecutor();

    private TextView permView, tabOptimize, tabMonitor, tabDevice, subLive, subAnalysis;
    private LinearLayout mainContent, monitorPage;
    private OptimizarPage optimizar;
    private EquipoPage equipo;
    private MonitorPage monitor;
    private AnalisisPage analisis;
    private WizardPage wizard;
    private Updater updater;
    private int monitorSub = 0;

    private boolean loading = false, evalBusy = false, requestedShizuku = false, lastReady = false;
    private volatile boolean destroyed = false;
    private AlertDialog accionLoading;
    private Runnable accionLoadingRunnable;
    private boolean analisisBusy = false;

    private final BroadcastReceiver installReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            boolean shizuku = Updater.KIND_SHIZUKU.equals(intent.getStringExtra(Updater.EXTRA_INSTALL_KIND));
            int failMsg = shizuku ? R.string.shizuku_install_fail : R.string.update_install_fail;
            Diag.log(MainActivity.this, "instalar", (shizuku ? "shizuku" : "update") + " status=" + status
                    + " msg=" + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    try {
                        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(confirm);
                    } catch (Throwable t) {
                        Toast.makeText(MainActivity.this, failMsg, Toast.LENGTH_LONG).show();
                    }
                }
            } else if (status == PackageInstaller.STATUS_SUCCESS) {
                if (shizuku) {
                    Toast.makeText(MainActivity.this, R.string.shizuku_installed_open, Toast.LENGTH_LONG).show();
                    ui.openShizuku();
                } else {
                    Toast.makeText(MainActivity.this, R.string.update_installed, Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(MainActivity.this, failMsg, Toast.LENGTH_LONG).show();
            }
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            handler.postDelayed(this, TICK_MS);
        }
    };

    private final Shizuku.OnBinderReceivedListener binderReceived = () -> runOnUiThread(this::onShizukuChanged);
    private final Shizuku.OnBinderDeadListener binderDead = () -> runOnUiThread(this::onShizukuChanged);
    private final Shizuku.OnRequestPermissionResultListener permResult = (code, grant) -> runOnUiThread(this::onShizukuChanged);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);
        getWindow().setStatusBarColor(Ui.C_BG);
        getWindow().setNavigationBarColor(Ui.C_BG);
        prefs = getSharedPreferences(Cat.PREFS, MODE_PRIVATE);
        activeGame = prefs.getString("activeGame", "");
        activePreset = prefs.getInt("preset:" + activeGame, 60);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.C_BG);
        LinearLayout root = ui.page();
        final int pad = ui.dp(20);
        root.setPadding(pad, ui.dp(20), pad, ui.dp(36));
        int contentW = Math.min(getResources().getDisplayMetrics().widthPixels, ui.dp(820));
        ScrollView.LayoutParams rootLp = new ScrollView.LayoutParams(contentW, ScrollView.LayoutParams.WRAP_CONTENT);
        rootLp.gravity = Gravity.CENTER_HORIZONTAL;
        scroll.addView(root, rootLp);
        scroll.setClipToPadding(true);
        // targetSdk 36 dibuja borde a borde: separar el scroll de las barras del sistema.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom, left, right;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = bars.top; bottom = bars.bottom; left = bars.left; right = bars.right;
            } else {
                top = insets.getSystemWindowInsetTop(); bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft(); right = insets.getSystemWindowInsetRight();
            }
            scroll.setPadding(left, top + ui.dp(4), right, bottom);
            return insets;
        });

        mainContent = ui.page();
        root.addView(mainContent);
        LinearLayout headerRow = ui.row();
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.addView(ui.iconView(R.drawable.wrboost_glyph, 30, 30));
        TextView titleTv = ui.text(getString(R.string.title_app), Ui.C_TEXT, 20, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.setMargins(ui.dp(12), 0, 0, 0);
        headerRow.addView(titleTv, titleLp);
        mainContent.addView(headerRow);

        TextView sub = ui.text(getString(R.string.subtitle), Ui.C_MUTED, 13, false);
        sub.setPadding(0, ui.dp(4), 0, ui.dp(12));
        mainContent.addView(sub);

        permView = ui.text("", Ui.C_MUTED, 12, false);
        permView.setLineSpacing(0, 1.15f);
        permView.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        permView.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 10));
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permLp.setMargins(0, 0, 0, ui.dp(16));
        mainContent.addView(permView, permLp);

        LinearLayout tabBar = ui.row();
        tabBar.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 14));
        tabBar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        tabOptimize = tabView(R.string.tab_optimize, 0);
        tabMonitor = tabView(R.string.tab_monitor, 1);
        tabDevice = tabView(R.string.tab_device, 2);
        tabBar.addView(tabOptimize);
        tabBar.addView(tabMonitor);
        tabBar.addView(tabDevice);
        LinearLayout.LayoutParams tabBarLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabBarLp.setMargins(0, 0, 0, ui.dp(16));
        mainContent.addView(tabBar, tabBarLp);

        optimizar = new OptimizarPage(ui, new OptimizarPage.Listener() {
            @Override public void onApply() { confirmApply(); }
            @Override public void onRestore() { confirmRestore(); }
            @Override public void onCloseApps() { showBgDialog(); }
            @Override public void onToggleDnd() { toggleDnd(); }
            @Override public void onPresetSelected(int preset) {
                activePreset = preset;
                prefs.edit().putInt("preset:" + activeGame, preset).remove("scale:" + activeGame).apply();
                escalaActiva = Cat.escala(preset);
                monitor.invalidateSample();
                rebuildOptimizar();
                tick();
                monitor.updateState();
            }
            @Override public void onScaleChanged(float scale, boolean commit) {
                if (commit) {
                    rebuildOptimizar();
                    return;
                }
                escalaActiva = scale;
                prefs.edit().putFloat("scale:" + activeGame, scale).apply();
                monitor.invalidateSample();
                updateApplyHint();
                tick();
            }
        });
        equipo = new EquipoPage(ui, prefs, new EquipoPage.Listener() {
            @Override public void onShowCaps() { showCapsDialog(true); }
            @Override public void onDebloat() { showDebloatDialog(); }
            @Override public void onReplayGuide() { startWizard(); }
            @Override public void onCheckUpdate() { updater.check(true); }
            @Override public void onFullReset() { confirmFullReset(); }
        });
        monitor = new MonitorPage(ui, prefs, sampleExecutor, new MonitorPage.Listener() {
            @Override public DeviceProfile profile() { return dp; }
            @Override public String activeGame() { return activeGame; }
            @Override public int activePreset() { return activePreset; }
            @Override public float escalaActiva() { return escalaActiva; }
            @Override public boolean liveVisible() { return tab == 1 && monitorSub == 0; }
            @Override public boolean analysisVisible() { return tab == 1 && monitorSub == 1; }
            @Override public boolean isDestroyed() { return destroyed; }
            @Override public String gameLabel() {
                Juegos.Juego g = findGame(activeGame);
                return g != null ? g.label : activeGame;
            }
            @Override public void onAnalysisRequested() { analizarUltima(); }
        });
        if (savedInstanceState != null) {
            monitor.setPendingStart(savedInstanceState.getBoolean("pending_record_start", false));
        }
        analisis = new AnalisisPage(ui, new AnalisisPage.Listener() {
            @Override public void onGoMonitor() { monitorSub = 0; showTab(1); }
            @Override public void onApplyRecommendation(String tipo, int preset, float escala) {
                aplicarRecomendacion(tipo, preset, escala);
            }
            @Override public void onCloseApps() { showBgDialog(); }
        });
        mainContent.addView(optimizar.root);

        // Destino Monitor: vista en vivo y analisis como dos sub-vistas del mismo destino.
        monitorPage = ui.page();
        LinearLayout subBar = ui.row();
        subBar.setBackground(ui.shapeBg(Ui.C_CARD, Ui.C_OUTLINE, 14));
        subBar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        subLive = subTabView(R.string.mon_live_tab, 0);
        subAnalysis = subTabView(R.string.mon_analysis_tab, 1);
        subBar.addView(subLive);
        subBar.addView(subAnalysis);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, 0, 0, ui.dp(16));
        monitorPage.addView(subBar, subLp);
        monitorPage.addView(monitor.root);
        monitorPage.addView(analisis.root);
        mainContent.addView(monitorPage);
        mainContent.addView(equipo.root);

        wizard = new WizardPage(ui, new WizardPage.Listener() {
            @Override public void onDebloat() { showDebloatDialog(); }
            @Override public void onCapabilities(DeviceProfile p, String fg,
                                                 java.util.function.BiConsumer<List<String>, List<String>> cb) {
                runBg(() -> {
                    final List<String> si = new ArrayList<>();
                    final List<String> no = new ArrayList<>();
                    try {
                        Cat.capacidades(MainActivity.this, p, fg, si, no);
                    } catch (Throwable ignored) {}
                    runOnUiThread(() -> {
                        if (!destroyed) cb.accept(si, no);
                    });
                });
            }
            @Override public void onInstallShizuku() { installBundledShizuku(); }
            @Override public void onFinish(int tabIdx) { finishWizard(tabIdx); }
        });
        root.addView(wizard.root);

        updater = new Updater(this, ui, prefs, new Updater.Listener() {
            @Override public void onCheckBusy(boolean busy) { equipo.setCheckUpdateEnabled(!busy); }
            @Override public void beginLoading(int msgRes) { beginActionLoading(getString(msgRes)); }
            @Override public void endLoading() { endActionLoading(); }
            @Override public boolean isDestroyed() { return destroyed; }
        });

        setContentView(scroll);
        updateProfileUi();
        if (prefs.getBoolean("wizard_done", false)) showMain(0);
        else startWizard();

        // Si el proceso murio mientras grababa, publicar el CSV pendiente en Descargas.
        runBg(() -> {
            final String[] rec = MonitorService.recover(getApplicationContext());
            if (rec != null) {
                runOnUiThread(() -> {
                    if (!destroyed) {
                        Toast.makeText(this, getString(R.string.mon_recovered, Integer.parseInt(rec[1]), rec[0]), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        Shizuku.addBinderReceivedListenerSticky(binderReceived);
        Shizuku.addBinderDeadListener(binderDead);
        Shizuku.addRequestPermissionResultListener(permResult);

        IntentFilter installFilter = new IntentFilter(Updater.ACTION_INSTALL_RESULT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(installReceiver, installFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(installReceiver, installFilter);

        if (prefs.getBoolean("auto_update_check", true)) {
            handler.postDelayed(() -> {
                if (!destroyed) updater.check(false);
            }, 600);
        }
    }

    private TextView tabView(int res, int idx) {
        TextView tv = ui.text(ui.str(res), Ui.C_MUTED, 13, true);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setMinHeight(ui.dp(48));
        tv.setPadding(ui.dp(2), ui.dp(10), ui.dp(2), ui.dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(ui.dp(2), 0, ui.dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> showTab(idx));
        return tv;
    }

    private TextView subTabView(int res, int idx) {
        TextView tv = ui.text(ui.str(res), Ui.C_MUTED, 13, true);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setMinHeight(ui.dp(48));
        tv.setPadding(ui.dp(2), ui.dp(10), ui.dp(2), ui.dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(ui.dp(2), 0, ui.dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> showMonitorSub(idx));
        return tv;
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
        boolean canInstall = getPackageManager().canRequestPackageInstalls();
        String pendingUrl = prefs.getString("update_pending_url", "");
        if (!pendingUrl.isEmpty() && canInstall) {
            prefs.edit().remove("update_pending_url").apply();
            updater.startPendingDownload(pendingUrl);
        }
        if (prefs.getBoolean("shizuku_install_pending", false) && canInstall) {
            prefs.edit().remove("shizuku_install_pending").apply();
            installBundledShizuku();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("pending_record_start", monitor != null && monitor.pendingStart());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        destroyed = true;
        endActionLoading();
        Shizuku.removeBinderReceivedListener(binderReceived);
        Shizuku.removeBinderDeadListener(binderDead);
        Shizuku.removeRequestPermissionResultListener(permResult);
        try {
            unregisterReceiver(installReceiver);
        } catch (Throwable ignored) {}
        executor.shutdownNow();
        statusExecutor.shutdownNow();
        sampleExecutor.shutdownNow();
    }

    private void runOn(ExecutorService ex, Runnable r) {
        if (destroyed) return;
        try {
            ex.execute(r);
        } catch (Throwable ignored) {}
    }

    private void runBg(Runnable r) {
        runOn(executor, r);
    }

    private void runStatus(Runnable r) {
        runOn(statusExecutor, r);
    }

    private void runSample(Runnable r) {
        runOn(sampleExecutor, r);
    }

    private AlertDialog buildLoadingDialog(String msg) {
        LinearLayout box = ui.row();
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(ui.dp(24), ui.dp(20), ui.dp(24), ui.dp(20));
        box.addView(new ProgressBar(this));
        TextView tv = ui.text(msg, Ui.C_TEXT, 14, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(ui.dp(16), 0, 0, 0);
        box.addView(tv, lp);
        return new AlertDialog.Builder(this).setView(box).setCancelable(false).create();
    }

    // Muestra el spinner solo si la accion tarda mas de 1 segundo (evita parpadeo en acciones rapidas).
    private void beginActionLoading(final String msg) {
        endActionLoading();
        accionLoadingRunnable = new Runnable() {
            @Override
            public void run() {
                if (destroyed || accionLoading != null) return;
                try {
                    accionLoading = buildLoadingDialog(msg);
                    accionLoading.show();
                } catch (Throwable ignored) {
                    accionLoading = null;
                }
            }
        };
        handler.postDelayed(accionLoadingRunnable, 1000);
    }

    private void endActionLoading() {
        if (accionLoadingRunnable != null) {
            handler.removeCallbacks(accionLoadingRunnable);
            accionLoadingRunnable = null;
        }
        if (accionLoading != null) {
            try {
                accionLoading.dismiss();
            } catch (Throwable ignored) {}
            accionLoading = null;
        }
    }

    private void showTab(int idx) {
        tab = idx;
        optimizar.root.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        monitorPage.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        equipo.root.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        TextView[] tabs = {tabOptimize, tabMonitor, tabDevice};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(i == idx ? ui.shapeBg(Ui.C_CARD_SEL, Ui.C_OUTLINE_SEL, 10) : null);
            tabs[i].setTextColor(i == idx ? Ui.C_TEXT : Ui.C_MUTED);
        }
        if (idx == 0) rebuildOptimizar();
        if (idx == 1) showMonitorSub(monitorSub);
        if (idx == 2) rebuildDevice();
    }

    private void showMonitorSub(int sub) {
        monitorSub = sub;
        monitor.root.setVisibility(sub == 0 ? View.VISIBLE : View.GONE);
        analisis.root.setVisibility(sub == 1 ? View.VISIBLE : View.GONE);
        TextView[] tabs = {subLive, subAnalysis};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(i == sub ? ui.shapeBg(Ui.C_CARD_SEL, Ui.C_OUTLINE_SEL, 10) : null);
            tabs[i].setTextColor(i == sub ? Ui.C_TEXT : Ui.C_MUTED);
        }
        if (sub == 0) monitor.onTabShown();
        else {
            monitor.clearAnalysisNotice();
            analizarUltima();
        }
    }

    // ---------- estado / shizuku ----------

    private void onShizukuChanged() {
        if (Sh.ready() && !loading) loadProfile();
        tick();
    }

    private void loadProfile() {
        if (loading) return;
        loading = true;
        runBg(() -> {
            DeviceProfile p = null;
            List<Juegos.Juego> js = new ArrayList<>();
            try {
                p = DeviceProfile.load(this);
                js = Juegos.listar(this);
            } catch (Throwable t) {
                Diag.log(this, "equipo", "loadProfile fallo: " + t);
            }
            final DeviceProfile fp = p;
            final List<Juegos.Juego> fjs = js;
            runOnUiThread(() -> {
                loading = false;
                if (destroyed) return;
                if (fp == null) {
                    lastReady = false;
                    return;
                }
                lastReady = Sh.ready();
                dp = fp;
                games = fjs;
                if (activeGame.isEmpty() || findGame(activeGame) == null) {
                    activeGame = fjs.isEmpty() ? "" : fjs.get(0).pkg;
                    prefs.edit().putString("activeGame", activeGame).apply();
                }
                activePreset = prefs.getInt("preset:" + activeGame, 60);
                if (!Cat.presetSoportado(fp, activePreset)) activePreset = 60;
                escalaActiva = escalaEfectiva(fp, activeGame, activePreset);
                wizard.setProfile(fp, activeGame);
                rebuildDevice();
                rebuildOptimizar();
                optimizar.resetRows();
                tick();
                syncPerfilService();
                wizard.onProfileLoaded();
            });
        });
    }

    // En Oplus, Game Space revierte el modo custom al abrir el juego; el servicio lo reaplica.
    private void syncPerfilService() {
        if (prefs.getBoolean("applied", false) && PerfilService.soportado(dp)) {
            PerfilService.start(this);
        }
    }

    private void showCapsDialog(boolean fresh) {
        if (!Sh.ready() || dp == null) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        final String fg = activeGame;
        final DeviceProfile base = dp;
        runBg(() -> {
            DeviceProfile p = null;
            List<String> si = new ArrayList<>();
            List<String> no = new ArrayList<>();
            try {
                p = fresh ? DeviceProfile.load(this) : base;
                Cat.capacidades(this, p, fg, si, no);
            } catch (Throwable ignored) {}
            final DeviceProfile fp = p;
            final List<String> fsi = si;
            final List<String> fno = no;
            runOnUiThread(() -> {
                if (destroyed) return;
                if (fresh && fp != null) {
                    dp = fp;
                    rebuildDevice();
                    tick();
                }
                LinearLayout box = ui.page();
                box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(4));
                box.addView(ui.section(getString(R.string.cap_yes_header)));
                for (String s : fsi) box.addView(ui.capRow(true, s));
                if (!fno.isEmpty()) {
                    box.addView(ui.section(getString(R.string.cap_no_header)));
                    for (String s : fno) box.addView(ui.capRow(false, s));
                }
                ScrollView sv = new ScrollView(this);
                sv.addView(box);
                new AlertDialog.Builder(this)
                        .setTitle(R.string.cap_title)
                        .setView(sv)
                        .setPositiveButton(R.string.cap_ok, null)
                        .show();
            });
        });
    }

    private Juegos.Juego findGame(String pkg) {
        for (Juegos.Juego g : games) if (g.pkg.equals(pkg)) return g;
        return null;
    }

    // Escala activa: la personalizada guardada para el juego si es una opcion valida del sistema; si no, la del preset.
    private float escalaEfectiva(DeviceProfile p, String pkg, int preset) {
        float def = Cat.escala(preset);
        if (pkg == null || pkg.isEmpty() || !prefs.contains("scale:" + pkg)) return def;
        float v = prefs.getFloat("scale:" + pkg, def);
        if (p != null && p.downscaleOpciones.length > 0) {
            for (float o : p.downscaleOpciones) if (Math.abs(o - v) < 0.001f) return v;
            return def;
        }
        return v;
    }

    private void tick() {
        if (destroyed) return;
        boolean bind = Sh.binder();
        boolean ready = Sh.ready();
        if (bind && !ready && !requestedShizuku) {
            requestedShizuku = true;
            try {
                Shizuku.requestPermission(REQ_SHIZUKU);
            } catch (Throwable ignored) {}
        }
        if (ready && !lastReady && !loading) loadProfile();
        if (!ready && lastReady) {
            lastReady = false;
            optimizar.resetRows();
        }
        lastReady = ready;

        ui.setPerm(permView, bind, ready);
        updateProfileUi();

        if (dp != null && !evalBusy && !wizard.isActive() && tab == 0 && mainContent.getVisibility() == View.VISIBLE) {
            evalBusy = true;
            final DeviceProfile fdp = dp;
            final String fg = activeGame;
            final int fp = activePreset;
            final float fs = escalaActiva;
            runStatus(() -> {
                List<Cat.Check> checks = null;
                try {
                    checks = Cat.evaluar(this, fdp, fg, fp, fs);
                } catch (Throwable ignored) {}
                final List<Cat.Check> fc = checks;
                runOnUiThread(() -> {
                    evalBusy = false;
                    if (!destroyed && fc != null) optimizar.showChecks(fc);
                });
            });
        }
        monitor.maybeSample(ready);
        monitor.syncMonitor();
    }

    // ---------- acciones utilitarias: apps de fondo y DND ----------

    private void showBgDialog() {
        if (!Sh.ready()) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        final AlertDialog loadingDialog = buildLoadingDialog(getString(R.string.bg_loading));
        loadingDialog.show();
        final String fg = activeGame;
        runBg(() -> {
            final List<Fondo.App> apps = Fondo.listar(this, fg);
            runOnUiThread(() -> {
                try {
                    loadingDialog.dismiss();
                } catch (Throwable ignored) {}
                if (destroyed) return;
                if (apps.isEmpty()) {
                    Toast.makeText(this, R.string.dlg_bg_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                CharSequence[] items = new CharSequence[apps.size()];
                final boolean[] checked = new boolean[apps.size()];
                for (int i = 0; i < apps.size(); i++) {
                    items[i] = apps.get(i).label + "  \u00b7  " + apps.get(i).mb + " MB";
                    checked[i] = true;
                }
                new AlertDialog.Builder(this)
                        .setTitle(R.string.dlg_bg_title)
                        .setMultiChoiceItems(items, checked, (d, which, isChecked) -> checked[which] = isChecked)
                        .setPositiveButton(R.string.dlg_bg_ok, (d, w) -> {
                            final List<String> pkgs = new ArrayList<>();
                            int mb = 0;
                            for (int i = 0; i < apps.size(); i++) {
                                if (checked[i]) {
                                    pkgs.add(apps.get(i).pkg);
                                    mb += apps.get(i).mb;
                                }
                            }
                            if (pkgs.isEmpty()) {
                                Toast.makeText(this, R.string.toast_bg_none, Toast.LENGTH_SHORT).show();
                                return;
                            }
                            final int fmb = mb;
                            beginActionLoading(getString(R.string.loading_close_apps));
                            runBg(() -> {
                                final boolean ok = Fondo.cerrar(pkgs);
                                final String msg = ok
                                        ? getString(R.string.toast_bg_done, pkgs.size(), fmb)
                                        : getString(R.string.toast_action_fail);
                                runOnUiThread(() -> {
                                    if (destroyed) return;
                                    endActionLoading();
                                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                                    tick();
                                });
                            });
                        })
                        .setNegativeButton(R.string.dlg_cancel, null)
                        .show();
            });
        });
    }

    private void toggleDnd() {
        if (!Sh.ready()) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean turnOff = optimizar.isDndOn();
        beginActionLoading(getString(R.string.loading_dnd));
        runBg(() -> {
            final boolean ok = Sh.exec(turnOff ? "cmd notification set_dnd off" : "cmd notification set_dnd priority").ok();
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                if (!ok) Toast.makeText(this, R.string.toast_action_fail, Toast.LENGTH_SHORT).show();
                tick();
            });
        });
    }

    // ---------- monitor ----------

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (monitor != null) monitor.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    // ---------- analisis de la ultima grabacion ----------

    private void analizarUltima() {
        if (analisisBusy) return;
        analisisBusy = true;
        final DeviceProfile fdp = dp;
        runBg(() -> {
            final android.content.Context app = getApplicationContext();
            Analisis.Resultado res = null;
            String name = "";
            try {
                final List<Monitor.Muestra> ms = Analisis.leerCsv(app);
                final int rp = prefs.getInt("rec_preset", activePreset);
                final float rs = prefs.getFloat("rec_scale", escalaActiva);
                name = prefs.getString("last_monitor_name", "");
                res = Analisis.analizar(app, ms, fdp, rp, rs);
            } catch (Throwable ignored) {}
            final Analisis.Resultado fres = res;
            final String fname = name;
            runOnUiThread(() -> {
                analisisBusy = false;
                if (!destroyed && fres != null) analisis.render(fres, fname);
            });
        });
    }

    private void aplicarRecomendacion(String tipo, final int preset, final float escala) {
        if ("preset".equals(tipo)) {
            activePreset = preset;
            prefs.edit().putInt("preset:" + activeGame, activePreset).remove("scale:" + activeGame).apply();
            escalaActiva = Cat.escala(activePreset);
        } else if ("scale".equals(tipo)) {
            escalaActiva = escala;
            prefs.edit().putFloat("scale:" + activeGame, escalaActiva).apply();
        } else {
            return;
        }
        analisis.setActionEnabled(false);
        beginActionLoading(getString(R.string.loading_apply));
        final DeviceProfile fdp = dp;
        final String fg = activeGame;
        final int fp = activePreset;
        final float fs = escalaActiva;
        runBg(() -> {
            final boolean ok = Cat.aplicar(this, fdp, fg, fp, fs);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                analisis.setActionEnabled(true);
                analisis.hideAction();
                rebuildOptimizar();
                if (ok) syncPerfilService();
                Toast.makeText(this, ok ? R.string.an_applied : R.string.err_apply_fail, Toast.LENGTH_LONG).show();
                tick();
            });
        });
    }

    // ---------- optimizar / perfil ----------

    private void rebuildOptimizar() {
        optimizar.renderProfiles(dp, findGame(activeGame), activePreset, escalaActiva);
        updateProfileUi();
    }

    private boolean esPendiente() {
        if (!prefs.getBoolean("applied", false)) return true;
        if (!activeGame.equals(prefs.getString("lastGame", ""))) return true;
        if (prefs.getInt("lastPreset", -1) != activePreset) return true;
        return Math.abs(prefs.getFloat("lastScale", -1f) - escalaActiva) > 0.001f;
    }

    private void updateProfileUi() {
        if (optimizar == null) return;
        boolean applied = prefs.getBoolean("applied", false);
        Juegos.Juego g = findGame(activeGame);
        boolean hayJuego = !activeGame.isEmpty();
        String label = g != null ? g.label : (Juegos.WILD_RIFT.equals(activeGame) ? "Wild Rift" : activeGame);
        String title;
        if (!hayJuego) title = getString(R.string.profile_no_game);
        else title = getString(Cat.presetNombreRes(activePreset)) + " \u00b7 " + label;
        boolean pendiente = !hayJuego || esPendiente();
        String state = getString(pendiente ? R.string.profile_pending : R.string.profile_applied);
        int stateColor = pendiente ? Ui.C_AMBER : Ui.C_ACCENT;
        String applyLabel = getString(applied && !pendiente ? R.string.btn_reapply : R.string.btn_apply_changes);
        boolean showRestore = applied || tieneBackups();
        optimizar.updateProfile(title, state, stateColor, applyLabel, showRestore);
    }

    private void updateApplyHint() {
        updateProfileUi();
    }

    // ---------- equipo / acciones ----------

    private void rebuildDevice() {
        equipo.rebuild(dp, games.size(), ui.versionInstalada());
    }

    // ---------- aplicar / restaurar ----------

    private void confirmApply() {
        if (dp == null) return;
        if (!Sh.ready()) {
            Diag.log(this, "accion", "aplicar omitido: Shizuku no listo");
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        String presetName = getString(Cat.presetNombreRes(activePreset));
        new AlertDialog.Builder(this)
                .setTitle(R.string.dlg_apply_title)
                .setMessage(getString(R.string.dlg_apply_msg, presetName))
                .setPositiveButton(R.string.dlg_yes_apply, (d, w) -> doApply())
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void doApply() {
        optimizar.setApplyEnabled(false);
        beginActionLoading(getString(R.string.loading_apply));
        final DeviceProfile fdp = dp;
        final String fg = activeGame;
        final int fp = activePreset;
        final float fs = escalaActiva;
        runBg(() -> {
            final boolean ok = Cat.aplicar(this, fdp, fg, fp, fs);
            final boolean conJuego = ok && fdp != null && fdp.cmdGame && fg != null && !fg.isEmpty();
            final int msgRes = ok ? (conJuego ? R.string.toast_applied : R.string.toast_applied_sys) : R.string.err_apply_fail;
            final String msg = getString(msgRes);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                optimizar.setApplyEnabled(true);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                if (ok) {
                    rebuildOptimizar();
                    syncPerfilService();
                }
                tick();
            });
        });
    }

    private void confirmRestore() {
        if (!Sh.ready()) {
            Diag.log(this, "accion", "restaurar omitido: Shizuku no listo");
            Toast.makeText(this, R.string.toast_restore_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.dlg_restore_title)
                .setMessage(R.string.dlg_restore_msg)
                .setPositiveButton(R.string.dlg_yes_restore, (d, w) -> doRestore())
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void doRestore() {
        optimizar.setRestoreEnabled(false);
        beginActionLoading(getString(R.string.loading_restore));
        runBg(() -> {
            final boolean ok = Cat.restaurar(this);
            final String msg = getString(ok ? R.string.toast_restored : R.string.err_restore_fail);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                optimizar.setRestoreEnabled(true);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                Diag.log(this, "accion", "restaurar ok=" + ok);
                if (ok) {
                    PerfilService.stop(this);
                    rebuildOptimizar();
                }
                tick();
            });
        });
    }

    // ---------- wizard inicial (solo la primera vez; se puede repetir desde Equipo) ----------

    private void showMain(int idx) {
        mainContent.setVisibility(View.VISIBLE);
        wizard.hide();
        showTab(idx);
        // Sin Shizuku igual se detectan juego y panel; al conectarse se recargan capacidades shell.
        loadProfile();
    }

    private void startWizard() {
        mainContent.setVisibility(View.GONE);
        wizard.start();
    }

    private void finishWizard(int tabIdx) {
        prefs.edit().putBoolean("wizard_done", true).apply();
        showMain(0);
    }

    // ---------- instalador de Shizuku incluido ----------

    // Instala el APK oficial de Shizuku incluido en assets (sin modificar ni re-firmar).
    private void installBundledShizuku() {
        if (!getPackageManager().canRequestPackageInstalls()) {
            prefs.edit().putBoolean("shizuku_install_pending", true).apply();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                Toast.makeText(this, R.string.update_permission_msg, Toast.LENGTH_LONG).show();
            } catch (Throwable t) {
                Diag.log(this, "shizuku", "no se pudo abrir permiso apps desconocidas: " + t);
                Toast.makeText(this, R.string.shizuku_install_fail, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        Diag.log(this, "shizuku", "instalando APK incluido");
        beginActionLoading(getString(R.string.loading_shizuku));
        new Thread(() -> {
            final File out = new File(getCacheDir(), "shizuku.apk");
            boolean ok = false;
            try (InputStream in = getAssets().open(SHIZUKU_ASSET)) {
                ok = Update.copyVerified(in, out, SHIZUKU_SHA256);
            } catch (Throwable t) {
                Diag.log(this, "shizuku", "no se pudo leer asset: " + t);
            }
            final boolean fok = ok;
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                if (!fok) {
                    Diag.log(this, "shizuku", "fallo copia/verificacion SHA-256");
                    Toast.makeText(this, R.string.shizuku_install_fail, Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    updater.installApk(out, SHIZUKU_PKG, Updater.KIND_SHIZUKU);
                } catch (Throwable t) {
                    Diag.log(this, "shizuku", "fallo PackageInstaller: " + t);
                    Toast.makeText(this, R.string.shizuku_install_fail, Toast.LENGTH_LONG).show();
                }
            });
        }, "wrboost-shizuku-install").start();
    }

    // ---------- debloat (lista curada, reversible) ----------

    private void showDebloatDialog() {
        if (!Sh.ready() || dp == null) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        final AlertDialog loadingDialog = buildLoadingDialog(getString(R.string.debloat_loading));
        loadingDialog.show();
        final DeviceProfile fdp = dp;
        runBg(() -> {
            final List<Debloat.Item> items = Debloat.listar(fdp);
            runOnUiThread(() -> {
                try {
                    loadingDialog.dismiss();
                } catch (Throwable ignored) {}
                if (destroyed) return;
                List<Debloat.Item> on = new ArrayList<>(), off = new ArrayList<>();
                for (Debloat.Item it : items) {
                    if (it.habilitado) on.add(it);
                    else off.add(it);
                }
                if (on.isEmpty() && off.isEmpty()) {
                    Toast.makeText(this, R.string.debloat_none, Toast.LENGTH_SHORT).show();
                } else if (on.isEmpty()) {
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.debloat_done_title)
                            .setMessage(R.string.debloat_done_msg)
                            .setPositiveButton(R.string.cap_ok, null)
                            .show();
                } else {
                    showDisableDialog(on);
                }
            });
        });
    }

    private CharSequence[] debloatLabels(List<Debloat.Item> items) {
        CharSequence[] labels = new CharSequence[items.size()];
        for (int i = 0; i < items.size(); i++) labels[i] = items.get(i).label + "\n" + items.get(i).pkg;
        return labels;
    }

    private void showDisableDialog(List<Debloat.Item> on) {
        final boolean[] checked = new boolean[on.size()];
        new AlertDialog.Builder(this)
                .setTitle(R.string.debloat_title)
                .setMultiChoiceItems(debloatLabels(on), checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.debloat_disable, (d, w) -> {
                    List<String> pkgs = new ArrayList<>();
                    for (int i = 0; i < on.size(); i++) if (checked[i]) pkgs.add(on.get(i).pkg);
                    if (pkgs.isEmpty()) {
                        Toast.makeText(this, R.string.debloat_none_selected, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    runDebloat(pkgs);
                })
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void runDebloat(List<String> pkgs) {
        beginActionLoading(getString(R.string.loading_debloat));
        runBg(() -> {
            final int n = Debloat.deshabilitar(this, pkgs);
            final String msg = n > 0 ? getString(R.string.debloat_done, n) : getString(R.string.toast_action_fail);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                wizard.onDebloatDone();
                tick();
            });
        });
    }

    // ---------- reiniciar todo (restaurar cambios + borrar preferencias + wizard de cero) ----------

    private boolean tieneBackups() {
        for (String k : prefs.getAll().keySet()) {
            if (k.startsWith("bk:")) return true;
        }
        return false;
    }

    private void confirmFullReset() {
        final boolean restore = tieneBackups();
        if (restore && !Sh.ready()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.reset_title)
                    .setMessage(R.string.reset_msg_no_shizuku)
                    .setPositiveButton(R.string.cap_ok, null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.reset_title)
                .setMessage(R.string.reset_msg)
                .setPositiveButton(R.string.reset_confirm, (d, w) -> doFullReset(restore))
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void doFullReset(boolean restore) {
        equipo.setFullResetEnabled(false);
        PerfilService.stop(this);
        if (MonitorService.recording) {
            stopService(new Intent(this, MonitorService.class));
            MonitorService.recording = false;
        }
        beginActionLoading(getString(R.string.loading_reset));
        runBg(() -> {
            final boolean ok = !restore || Cat.restaurar(this);
            if (!ok) {
                Diag.log(this, "reinicio", "restaurar fallo; no se reinicia");
                runOnUiThread(() -> {
                    if (destroyed) return;
                    endActionLoading();
                    equipo.setFullResetEnabled(true);
                    Toast.makeText(this, R.string.reset_fail, Toast.LENGTH_LONG).show();
                    tick();
                });
                return;
            }
            deleteFile("last_monitor.csv");
            deleteFile("monitor_pending.csv");
            prefs.edit().clear().apply();
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                equipo.setFullResetEnabled(true);
                resetUiState();
                startWizard();
                if (Sh.ready()) loadProfile();
            });
        });
    }

    private void resetUiState() {
        activeGame = "";
        activePreset = 60;
        escalaActiva = 0.70f;
        games = new ArrayList<>();
        dp = null;
        optimizar.resetRows();
        monitor.reset();
        analisis.reset();
        optimizar.renderProfiles(null, null, activePreset, escalaActiva);
        equipo.rebuild(null, 0, ui.versionInstalada());
        monitor.updateState();
        updateProfileUi();
    }

}
