package com.martin.wrboost;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 4242;
    private static final int ST_OK = 0, ST_BAD = 1, ST_INFO = 2;
    private static final long MON_PERIOD_MS = 9000;
    private static final long TICK_MS = 2000;
    private static final int WIZ_STEPS = 4;
    private static final String ACTION_INSTALL_RESULT = "com.martin.wrboost.action.INSTALL_RESULT";
    private static final String UPDATE_API = "https://api.github.com/repos/MVFDevs/wr-boost/releases/latest";
    private static final int UPDATE_OK = 0, UPDATE_NET = 1, UPDATE_NO_ASSET = 2;
    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String SHIZUKU_ASSET = "shizuku.apk";
    private static final String SHIZUKU_SHA256 = "6e273ab0e991c4e79bc8b1bbb9b9dd739ccac1a8712a541a214078886b7b790f";
    private static final String EXTRA_INSTALL_KIND = "install_kind";
    private static final String KIND_UPDATE = "update", KIND_SHIZUKU = "shizuku";

    private static final int C_BG = 0xFF0B1015;
    private static final int C_CARD = 0xFF121A22;
    private static final int C_CARD_2 = 0xFF1A2530;
    private static final int C_CARD_SEL = 0xFF12303E;
    private static final int C_OUTLINE = 0xFF243240;
    private static final int C_OUTLINE_SEL = 0xFF2A607A;
    private static final int C_TEXT = 0xFFECF2F8;
    private static final int C_TEXT_2 = 0xFFB3C2D1;
    private static final int C_MUTED = 0xFF8FA1B3;
    private static final int C_GREEN = 0xFF56D364;
    private static final int C_RED = 0xFFFF7B72;
    private static final int C_RED_OUTLINE = 0xFF6B2F2D;
    private static final int C_AMBER = 0xFFE8A33D;
    private static final int C_AMBER_BG = 0xFF2A2114;
    private static final int C_AMBER_OUTLINE = 0xFF5A421C;
    private static final int C_ACCENT = 0xFF4AC5F2;
    private static final int C_ON_ACCENT = 0xFF042330;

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
    private final Map<String, View[]> statusRows = new LinkedHashMap<>();
    private final Map<String, View[]> monRows = new LinkedHashMap<>();
    private final Set<String> presentIds = new HashSet<>();

    private TextView permView, tabStatus, tabGames, tabDevice, tabMonitor, tabAnalysis, presetTitle, gamesNote, monState, anInfo;
    private TextView profileTitle, profileState, anRecsTitle;
    private LinearLayout mainContent, statusPage, gamesPage, devicePage, monitorPage, analysisPage;
    private LinearLayout wizardBox;
    private TextView wizPerm;
    private int wizardStep = 0;
    private LinearLayout statusRowsBox, gamesBox, presetsBox, deviceBox, monBox, anRowsBox, anRecsBox, anEmptyBox, anDataBox;
    private Button btnApply, btnRestore, btnBg, btnDnd, btnMon, btnAnAction, btnApplyNow, btnAnClose, btnAnGoMonitor;
    private View btnFullReset, btnCheckUpdate;
    private boolean updateCheckBusy = false;

    private static final class UpdateInfo {
        final String tag, notes, apkUrl;

        UpdateInfo(String tag, String notes, String apkUrl) {
            this.tag = tag;
            this.notes = notes;
            this.apkUrl = apkUrl;
        }
    }

    private static final class UpdateResult {
        final UpdateInfo info;
        final int error;

        UpdateResult(UpdateInfo info, int error) {
            this.info = info;
            this.error = error;
        }
    }

    private final BroadcastReceiver installReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            boolean shizuku = KIND_SHIZUKU.equals(intent.getStringExtra(EXTRA_INSTALL_KIND));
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
                    openShizuku();
                } else {
                    Toast.makeText(MainActivity.this, R.string.update_installed, Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(MainActivity.this, failMsg, Toast.LENGTH_LONG).show();
            }
        }
    };
    private TextView applyHint;
    private final Map<String, View[]> anRows = new LinkedHashMap<>();
    private boolean analisisBusy = false;
    private String anAccionTipo;
    private int anAccionPreset;
    private float anAccionEscala;
    private boolean loading = false, evalBusy = false, requestedShizuku = false, lastReady = false;
    private volatile boolean destroyed = false;
    private AlertDialog accionLoading;
    private Runnable accionLoadingRunnable;
    private boolean monAvisoAnalisis = false;
    private boolean pendingRecordStart = false;
    private boolean dndOn = false, sampleBusy = false, wasRecording = false;
    private long lastSampleAt = 0;
    private Monitor.Muestra lastMuestra, lastRendered;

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
        getWindow().setStatusBarColor(C_BG);
        getWindow().setNavigationBarColor(C_BG);
        prefs = getSharedPreferences(Cat.PREFS, MODE_PRIVATE);
        activeGame = prefs.getString("activeGame", "");
        activePreset = prefs.getInt("preset:" + activeGame, 60);
        if (savedInstanceState != null) {
            pendingRecordStart = savedInstanceState.getBoolean("pending_record_start", false);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(C_BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pad = dp(18);
        root.setPadding(pad, dp(18), pad, dp(36));
        int contentW = Math.min(getResources().getDisplayMetrics().widthPixels, dp(820));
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
            scroll.setPadding(left, top + dp(4), right, bottom);
            return insets;
        });

        mainContent = page();
        root.addView(mainContent);
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.addView(iconView(R.drawable.wrboost_glyph, 30, 30));
        TextView titleTv = text(getString(R.string.title_app), C_TEXT, 21, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.setMargins(dp(10), 0, 0, 0);
        headerRow.addView(titleTv, titleLp);
        mainContent.addView(headerRow);

        TextView sub = text(getString(R.string.subtitle), C_MUTED, 13, false);
        sub.setPadding(0, dp(4), 0, dp(12));
        mainContent.addView(sub);

        permView = text("", C_MUTED, 12, false);
        permView.setLineSpacing(0, 1.15f);
        permView.setPadding(dp(12), dp(9), dp(12), dp(9));
        permView.setBackground(shapeBg(C_CARD, C_OUTLINE, 10));
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        permLp.setMargins(0, 0, 0, dp(14));
        mainContent.addView(permView, permLp);

        // Tabs
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackground(shapeBg(C_CARD, C_OUTLINE, 14));
        tabBar.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabStatus = tabView(R.string.tab_status, 0);
        tabGames = tabView(R.string.tab_games, 1);
        tabDevice = tabView(R.string.tab_device, 2);
        tabMonitor = tabView(R.string.tab_monitor, 3);
        tabAnalysis = tabView(R.string.tab_analysis, 4);
        tabBar.addView(tabStatus);
        tabBar.addView(tabGames);
        tabBar.addView(tabDevice);
        tabBar.addView(tabMonitor);
        tabBar.addView(tabAnalysis);
        LinearLayout.LayoutParams tabBarLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabBarLp.setMargins(0, 0, 0, dp(14));
        mainContent.addView(tabBar, tabBarLp);

        // Pages
        statusPage = page();
        gamesPage = page();
        devicePage = page();
        monitorPage = page();
        analysisPage = page();
        mainContent.addView(statusPage);
        mainContent.addView(gamesPage);
        mainContent.addView(devicePage);
        mainContent.addView(monitorPage);
        mainContent.addView(analysisPage);

        // ---- Status page ----
        LinearLayout profileCard = groupCard();
        profileCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        profileTitle = text("", C_TEXT, 16, true);
        profileCard.addView(profileTitle);
        profileState = text("", C_MUTED, 12, true);
        profileState.setPadding(0, dp(3), 0, dp(12));
        profileCard.addView(profileState);
        btnApply = button(getString(R.string.btn_apply_changes), true);
        btnApply.setOnClickListener(v -> confirmApply());
        profileCard.addView(btnApply, lpBtn(0));
        statusPage.addView(profileCard, lpBtn(dp(10)));

        LinearLayout utilRow = new LinearLayout(this);
        utilRow.setOrientation(LinearLayout.HORIZONTAL);
        btnBg = buttonTonal(getString(R.string.btn_bg_apps));
        btnBg.setOnClickListener(v -> showBgDialog());
        btnDnd = buttonTonal(getString(R.string.btn_dnd_on));
        btnDnd.setOnClickListener(v -> toggleDnd());
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.setMargins(0, 0, dp(4), 0);
        utilRow.addView(btnBg, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMargins(dp(4), 0, 0, 0);
        utilRow.addView(btnDnd, half2);
        statusPage.addView(utilRow, lpBtn(dp(10)));

        btnRestore = buttonDanger(getString(R.string.btn_restore));
        btnRestore.setOnClickListener(v -> confirmRestore());
        statusPage.addView(btnRestore, lpBtn(dp(4)));

        statusPage.addView(section(getString(R.string.section_status)));
        statusRowsBox = new LinearLayout(this);
        statusRowsBox.setOrientation(LinearLayout.VERTICAL);
        statusPage.addView(statusRowsBox);
        resetStatusRows();

        // ---- Games page ----
        gamesPage.addView(centeredLogo(68));
        gamesPage.addView(section(getString(R.string.section_games)));
        gamesBox = new LinearLayout(this);
        gamesBox.setOrientation(LinearLayout.VERTICAL);
        gamesPage.addView(gamesBox);

        presetTitle = section("");
        gamesPage.addView(presetTitle);
        presetsBox = new LinearLayout(this);
        presetsBox.setOrientation(LinearLayout.VERTICAL);
        gamesPage.addView(presetsBox);

        gamesNote = text("", C_MUTED, 12, false);
        gamesNote.setPadding(0, dp(8), 0, 0);
        gamesNote.setLineSpacing(0, 1.15f);
        gamesPage.addView(gamesNote);

        applyHint = text("", C_AMBER, 13, true);
        applyHint.setLineSpacing(0, 1.15f);
        applyHint.setVisibility(View.GONE);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(12);
        gamesPage.addView(applyHint, hintLp);
        btnApplyNow = button(getString(R.string.btn_apply_now), true);
        btnApplyNow.setVisibility(View.GONE);
        btnApplyNow.setOnClickListener(v -> doApply());
        LinearLayout.LayoutParams applyLp = lpBtn(dp(6));
        applyLp.topMargin = dp(10);
        gamesPage.addView(btnApplyNow, applyLp);

        // ---- Device page ----
        devicePage.addView(section(getString(R.string.section_device)));
        deviceBox = new LinearLayout(this);
        deviceBox.setOrientation(LinearLayout.VERTICAL);
        devicePage.addView(deviceBox);

        // ---- Monitor page ----
        monitorPage.addView(section(getString(R.string.section_monitor)));
        btnMon = button(getString(R.string.mon_btn_start), true);
        btnMon.setOnClickListener(v -> toggleRecording());
        monitorPage.addView(btnMon, lpBtn(dp(8)));
        monState = text("", C_MUTED, 13, false);
        monState.setPadding(0, 0, 0, dp(12));
        monitorPage.addView(monState);
        monBox = new LinearLayout(this);
        monBox.setOrientation(LinearLayout.VERTICAL);
        monitorPage.addView(monBox);
        String[] monKeys = {"mon_fps", "mon_frame", "mon_gpu", "mon_thermal", "mon_temps", "mon_pss", "mon_ram", "mon_hz",
                "mon_swap", "mon_memavail", "mon_kswapd"};
        int[] monTitles = {R.string.mon_fps, R.string.mon_frame, R.string.mon_gpu, R.string.mon_thermal,
                R.string.mon_temps, R.string.mon_pss, R.string.mon_ram, R.string.mon_hz,
                R.string.mon_swap, R.string.mon_memavail, R.string.mon_kswapd};
        for (int i = 0; i < monKeys.length; i++) {
            View[] arr = addCheckRow(monBox, monRows, monKeys[i], getString(monTitles[i]));
            setCheckRow(arr, ST_INFO, getString(R.string.none_dash));
        }

        // ---- Analysis page ----
        analysisPage.addView(section(getString(R.string.section_analysis)));
        anEmptyBox = groupCard();
        anEmptyBox.setPadding(dp(16), dp(16), dp(16), dp(14));
        TextView anEmptyMsg = text(getString(R.string.an_none), C_MUTED, 13, false);
        anEmptyMsg.setLineSpacing(0, 1.2f);
        anEmptyBox.addView(anEmptyMsg);
        btnAnGoMonitor = buttonTonal(getString(R.string.an_go_monitor));
        btnAnGoMonitor.setOnClickListener(v -> showTab(3));
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        goLp.topMargin = dp(12);
        anEmptyBox.addView(btnAnGoMonitor, goLp);
        analysisPage.addView(anEmptyBox);

        anDataBox = page();
        anDataBox.setVisibility(View.GONE);
        analysisPage.addView(anDataBox);
        anInfo = text(getString(R.string.an_none), C_MUTED, 13, false);
        anInfo.setLineSpacing(0, 1.15f);
        anInfo.setPadding(0, dp(2), 0, dp(10));
        anDataBox.addView(anInfo);
        anRowsBox = new LinearLayout(this);
        anRowsBox.setOrientation(LinearLayout.VERTICAL);
        anDataBox.addView(anRowsBox);
        anRecsTitle = section(getString(R.string.an_recs));
        anDataBox.addView(anRecsTitle);
        anRecsBox = new LinearLayout(this);
        anRecsBox.setOrientation(LinearLayout.VERTICAL);
        anDataBox.addView(anRecsBox);
        btnAnAction = button(getString(R.string.an_btn_apply), true);
        btnAnAction.setVisibility(View.GONE);
        btnAnAction.setOnClickListener(v -> aplicarRecomendacion());
        LinearLayout.LayoutParams anBtnLp = lpBtn(dp(8));
        anBtnLp.topMargin = dp(8);
        anDataBox.addView(btnAnAction, anBtnLp);
        btnAnClose = buttonTonal(getString(R.string.btn_bg_apps));
        btnAnClose.setVisibility(View.GONE);
        btnAnClose.setOnClickListener(v -> showBgDialog());
        anDataBox.addView(btnAnClose, lpBtn(dp(4)));

        wizardBox = page();
        wizardBox.setVisibility(View.GONE);
        root.addView(wizardBox);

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

        IntentFilter installFilter = new IntentFilter(ACTION_INSTALL_RESULT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(installReceiver, installFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(installReceiver, installFilter);

        if (prefs.getBoolean("auto_update_check", true)) {
            handler.postDelayed(() -> {
                if (!destroyed) checkUpdate(false);
            }, 600);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
        boolean canInstall = getPackageManager().canRequestPackageInstalls();
        String pendingUrl = prefs.getString("update_pending_url", "");
        if (!pendingUrl.isEmpty() && canInstall) {
            prefs.edit().remove("update_pending_url").apply();
            startUpdateDownload(pendingUrl);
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
        outState.putBoolean("pending_record_start", pendingRecordStart);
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
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(24), dp(20), dp(24), dp(20));
        box.addView(new ProgressBar(this));
        TextView tv = text(msg, C_TEXT, 14, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), 0, 0, 0);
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

    private void setTxt(TextView tv, CharSequence s) {
        if (tv == null || s == null) return;
        CharSequence cur = tv.getText();
        if (cur != null && cur.toString().contentEquals(s)) return;
        tv.setText(s);
    }

    private void setTxt(TextView tv, int res) {
        setTxt(tv, getString(res));
    }

    private void setPerm(TextView tv, boolean bind, boolean ready) {
        if (tv == null) return;
        setTxt(tv, getString(ready ? R.string.shizuku_ok : (bind ? R.string.shizuku_perm : R.string.shizuku_off)));
        int color = ready ? C_MUTED : C_AMBER;
        if (tv.getCurrentTextColor() != color) tv.setTextColor(color);
    }

    // ---------- helpers UI ----------

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(String s, int color, float sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private LinearLayout page() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    private TextView section(String label) {
        TextView tv = text(label, C_MUTED, 11, true);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(0, dp(20), 0, dp(8));
        return tv;
    }

    private TextView tabView(int res, int idx) {
        TextView tv = text(getString(res), C_MUTED, 13, true);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setMinHeight(dp(48));
        tv.setPadding(dp(2), dp(10), dp(2), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> showTab(idx));
        return tv;
    }

    private LinearLayout.LayoutParams lpBtn(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, bottom);
        return lp;
    }

    private GradientDrawable shapeBg(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private Drawable ripple(int rippleColor, int fill, int stroke, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                shapeBg(fill, stroke, radiusDp), shapeBg(Color.WHITE, 0, radiusDp));
    }

    private LinearLayout groupCard() {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(shapeBg(C_CARD, C_OUTLINE, 14));
        g.setClipToOutline(true);
        return g;
    }

    private Drawable rowPressBg() {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, shapeBg(Color.WHITE, 0, 10));
    }

    private Button baseButton(String label, int fill, int stroke, int textColor, int rippleColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setBackground(ripple(rippleColor, fill, stroke, 14));
        b.setPadding(dp(16), dp(13), dp(16), dp(13));
        b.setMinHeight(dp(48));
        b.setStateListAnimator(null);
        return b;
    }

    private Button button(String label, boolean primary) {
        return baseButton(label, C_ACCENT, 0, C_ON_ACCENT, 0x33000000);
    }

    private Button buttonTonal(String label) {
        return baseButton(label, C_CARD_2, C_OUTLINE, C_TEXT, 0x33FFFFFF);
    }

    private Button buttonDanger(String label) {
        return baseButton(label, C_CARD, C_RED_OUTLINE, C_RED, 0x33FF7B72);
    }

    private void addDivider(LinearLayout parent) {
        if (parent.getChildCount() == 0) return;
        View d = new View(this);
        d.setBackgroundColor(0xFF1C2833);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(dp(14), 0, dp(14), 0);
        parent.addView(d, lp);
    }

    private LinearLayout actionRow(String label, String sub, int labelColor, View trailing, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(14), dp(12), dp(12), dp(12));
        row.setBackground(rowPressBg());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(label, labelColor, 14, true));
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, C_MUTED, 12, false);
            s.setPadding(0, dp(2), 0, 0);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(dp(10), 0, dp(6), 0);
            row.addView(trailing, tlp);
        }
        row.setOnClickListener(v -> {
            if (v.isEnabled()) action.run();
        });
        return row;
    }

    private LinearLayout addActionRow(LinearLayout parent, String label, String sub, int labelColor, Runnable action) {
        addDivider(parent);
        ImageView chev = iconView(R.drawable.ic_chevron, 18, 18);
        chev.setColorFilter(labelColor == C_RED ? C_RED : C_MUTED);
        LinearLayout row = actionRow(label, sub, labelColor, chev, action);
        parent.addView(row);
        return row;
    }

    private LinearLayout addValueRow(LinearLayout parent, String label, String sub, int labelColor,
                                     View valueView, Runnable action) {
        addDivider(parent);
        LinearLayout row = actionRow(label, sub, labelColor, valueView, action);
        parent.addView(row);
        return row;
    }

    private void showTab(int idx) {
        tab = idx;
        statusPage.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        gamesPage.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        devicePage.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        monitorPage.setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
        analysisPage.setVisibility(idx == 4 ? View.VISIBLE : View.GONE);
        TextView[] tabs = {tabStatus, tabGames, tabDevice, tabMonitor, tabAnalysis};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(i == idx ? shapeBg(C_CARD_SEL, C_OUTLINE_SEL, 10) : null);
            tabs[i].setTextColor(i == idx ? C_ACCENT : C_MUTED);
        }
        if (idx == 1) rebuildGames();
        if (idx == 2) rebuildDevice();
        if (idx == 3) {
            lastSampleAt = 0;
            updateMonState();
        }
        if (idx == 4) {
            monAvisoAnalisis = false;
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
                rebuildDevice();
                rebuildGames();
                resetStatusRows();
                tick();
                syncPerfilService();
                if (isWizardActive() && wizardStep == 2) renderWizard();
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
                StringBuilder sb = new StringBuilder();
                sb.append(getString(R.string.cap_yes_header)).append('\n');
                for (String s : fsi) sb.append("\u2713 ").append(s).append('\n');
                if (!fno.isEmpty()) {
                    sb.append('\n').append(getString(R.string.cap_no_header)).append('\n');
                    for (String s : fno) sb.append("\u2717 ").append(s).append('\n');
                }
                new AlertDialog.Builder(this)
                        .setTitle(R.string.cap_title)
                        .setMessage(sb.toString().trim())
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
            resetStatusRows();
        }
        lastReady = ready;

        setPerm(permView, bind, ready);
        setPerm(wizPerm, bind, ready);
        updateProfileUi();

        if (dp != null && !evalBusy && !isWizardActive() && tab == 0 && mainContent.getVisibility() == View.VISIBLE) {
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
                    if (!destroyed && fc != null) showChecks(fc);
                });
            });
        }
        maybeSample(ready);
        syncMonitor();
    }

    private void resetStatusRows() {
        statusRowsBox.removeAllViews();
        statusRows.clear();
        presentIds.clear();
        View[] wait = addCheckRow(statusRowsBox, statusRows, "wait", getString(R.string.row_wait));
        setCheckRow(wait, ST_INFO, getString(R.string.none_dash));
    }

    private View[] addCheckRow(LinearLayout parent, Map<String, View[]> map, String key, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(shapeBg(C_CARD, C_OUTLINE, 12));
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));

        ImageView icon = iconView(R.drawable.ic_dot, 18, 18);
        icon.setColorFilter(C_MUTED);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconLp.setMargins(0, 0, dp(8), 0);
        row.addView(icon, iconLp);

        TextView name = text(label, C_TEXT_2, 14, false);
        row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView value = text("", C_TEXT, 14, true);
        value.setGravity(Gravity.END);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        valueLp.setMargins(dp(8), 0, 0, 0);
        row.addView(value, valueLp);

        parent.addView(row, lp);
        View[] arr = new View[]{icon, value, row};
        map.put(key, arr);
        return arr;
    }

    private void setCheckRow(View[] arr, int state, String valueText) {
        if (arr == null) return;
        ImageView icon = (ImageView) arr[0];
        TextView value = (TextView) arr[1];
        int res, color;
        if (state == ST_OK) {
            res = R.drawable.ic_check;
            color = C_GREEN;
        } else if (state == ST_BAD) {
            res = R.drawable.ic_close;
            color = C_RED;
        } else {
            res = R.drawable.ic_dot;
            color = C_MUTED;
        }
        icon.setImageResource(res);
        icon.setColorFilter(color);
        setTxt(value, valueText);
    }

    private void showChecks(List<Cat.Check> checks) {
        presentIds.clear();
        dndOn = false;
        for (Cat.Check ch : checks) {
            presentIds.add(ch.id);
            if ("dnd".equals(ch.id) && ch.estado == Cat.OK) dndOn = true;
            View[] arr = statusRows.get(ch.id);
            if (arr == null) {
                arr = addCheckRow(statusRowsBox, statusRows, ch.id, ch.titulo);
            } else {
                TextView label = (TextView) ((LinearLayout) arr[2]).getChildAt(1);
                if (!ch.titulo.contentEquals(label.getText())) label.setText(ch.titulo);
            }
            int st = ch.estado == Cat.OK ? ST_OK : (ch.estado == Cat.BAD ? ST_BAD : ST_INFO);
            setCheckRow(arr, st, ch.valor);
        }
        for (Map.Entry<String, View[]> e : statusRows.entrySet()) {
            e.getValue()[2].setVisibility(presentIds.contains(e.getKey()) ? View.VISIBLE : View.GONE);
        }
        setTxt(btnDnd, dndOn ? R.string.btn_dnd_off : R.string.btn_dnd_on);
    }

    // ---------- acciones utilitarias: apps de fondo y DND ----------

    private void showBgDialog() {
        if (!Sh.ready()) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        btnBg.setEnabled(false);
        final AlertDialog loading = buildLoadingDialog(getString(R.string.bg_loading));
        loading.show();
        final String fg = activeGame;
        runBg(() -> {
            final List<Fondo.App> apps = Fondo.listar(this, fg);
            runOnUiThread(() -> {
                btnBg.setEnabled(true);
                try {
                    loading.dismiss();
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
        final boolean turnOff = dndOn;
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

    private void toggleRecording() {
        if (!Sh.ready()) {
            Toast.makeText(this, R.string.mon_need_shizuku, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!MonitorService.recording) {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                pendingRecordStart = true;
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 99);
                return;
            }
            startRecordingNow();
        } else {
            MonitorService.stop(this);
        }
    }

    private void startRecordingNow() {
        lastRendered = null;
        lastMuestra = null;
        monAvisoAnalisis = false;
        prefs.edit().putInt("rec_preset", activePreset).putFloat("rec_scale", escalaActiva).apply();
        MonitorService.start(this);
        setTxt(btnMon, R.string.mon_btn_stop);
        updateMonState();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != 99) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        boolean start = pendingRecordStart;
        pendingRecordStart = false;
        if (granted) {
            if (start) startRecordingNow();
        } else if (start) {
            Toast.makeText(this, R.string.mon_need_notif, Toast.LENGTH_LONG).show();
        }
    }

    // Sincroniza la UI con el servicio de grabacion (que sigue muestreando aunque la app este en segundo plano).
    private void syncMonitor() {
        boolean rec = MonitorService.recording;
        setTxt(btnMon, rec ? R.string.mon_btn_stop : R.string.mon_btn_start);
        if (rec) {
            Monitor.Muestra m = MonitorService.lastMuestra;
            if (m != null && m != lastRendered) {
                lastRendered = m;
                lastMuestra = m;
                renderMuestra(m);
            }
            setTxt(monState, getString(R.string.mon_recording, MonitorService.sampleCount));
        } else if (wasRecording) {
            String path = MonitorService.lastSavedPath;
            String msg = path != null ? getString(R.string.mon_saved, path) : getString(R.string.mon_save_fail);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            monAvisoAnalisis = path != null;
            updateMonState();
            if (tab == 4) analizarUltima();
        }
        wasRecording = rec;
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
                if (!destroyed && fres != null) mostrarAnalisis(fres, fname);
            });
        });
    }

    private void mostrarAnalisis(Analisis.Resultado r, String name) {
        anRowsBox.removeAllViews();
        anRows.clear();
        anRecsBox.removeAllViews();
        anAccionTipo = null;
        btnAnAction.setVisibility(View.GONE);
        if (btnAnClose != null) btnAnClose.setVisibility(View.GONE);
        if (!r.hayDatos) {
            anEmptyBox.setVisibility(View.VISIBLE);
            anDataBox.setVisibility(View.GONE);
            return;
        }
        anEmptyBox.setVisibility(View.GONE);
        anDataBox.setVisibility(View.VISIBLE);
        anInfo.setText(getString(R.string.an_info_file,
                name == null || name.isEmpty() ? getString(R.string.none_dash) : name,
                String.valueOf(r.presetsUsados), Cat.fmtEscala(r.escalaUsada)));

        addAnRow("an_samples", getString(R.string.an_samples), ST_INFO, r.total + " \u00b7 " + r.enJuego);
        boolean fpsOk = r.conFps > 0 && r.fpsAvg >= r.presetsUsados - 4 && r.fpsMin >= Math.max(25, r.presetsUsados * 0.85);
        if (r.conFps > 0) {
            addAnRow("an_fps", getString(R.string.an_fps), fpsOk ? ST_OK : ST_BAD,
                    String.format(Locale.US, "%.1f \u00b7 %.1f", r.fpsAvg, r.fpsMin));
            addAnRow("an_jank", getString(R.string.an_jank), r.jankAvg <= 8 ? ST_OK : ST_BAD,
                    String.format(Locale.US, "%.1f %%", r.jankAvg));
        }
        if (r.gpuAvg > 0 || r.gpuMax > 0) {
            boolean gpuOk = r.gpuAvg < 85 && r.gpuMax < 97;
            addAnRow("an_gpu", getString(R.string.an_gpu), gpuOk ? ST_OK : ST_BAD,
                    String.format(Locale.US, "%.1f %% \u00b7 %.1f %%", r.gpuAvg, r.gpuMax));
        }
        boolean calorOk = r.thermalMax <= 1 && r.pctCalor < 15;
        addAnRow("an_thermal", getString(R.string.an_thermal), calorOk ? ST_OK : ST_BAD,
                r.thermalMax + " \u00b7 " + String.format(Locale.US, "%.1f %%", r.pctCalor));
        addAnRow("an_temps", getString(R.string.an_temps), ST_INFO,
                String.format(Locale.US, "%.0f \u00b7 %.0f \u00b0C", r.cpuMax, r.skinMax));
        if (r.ramMin > 0) {
            addAnRow("an_ram", getString(R.string.an_ram), r.ramMin >= 600 ? ST_OK : ST_BAD,
                    Math.round(r.ramMin) + " MB");
        }
        if (r.swapUsedMax > 0 || r.gameSwapMax > 0) {
            boolean swapOk = r.gameSwapMax < 300 && r.kswapdMax < 5.0 && (r.memAvailMin <= 0 || r.memAvailMin >= 600);
            addAnRow("an_swap", getString(R.string.mon_swap), swapOk ? ST_OK : ST_BAD,
                    fmtMb((int) Math.round(r.swapUsedMax)) + " \u00b7 " + fmtMb((int) Math.round(r.gameSwapMax)));
            if (r.kswapdMax > 0) {
                int kst = r.kswapdMax <= 2.0 ? ST_OK : (r.kswapdMax >= 5.0 ? ST_BAD : ST_INFO);
                addAnRow("an_kswapd", getString(R.string.mon_kswapd), kst, String.format(Locale.US, "%.1f %%", r.kswapdMax));
            }
            if (r.memAvailMin > 0) {
                addAnRow("an_memavail", getString(R.string.mon_memavail), r.memAvailMin >= 600 ? ST_OK : ST_BAD,
                        fmtMb((int) Math.round(r.memAvailMin)));
            }
        }
        if (r.hz > 0) addAnRow("an_hz", getString(R.string.an_hz), ST_INFO, r.hz + " Hz");

        for (String rec : r.recomendaciones) {
            TextView card = text(rec, C_TEXT_2, 14, false);
            card.setLineSpacing(0, 1.2f);
            card.setBackground(shapeBg(C_CARD, C_OUTLINE, 12));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            anRecsBox.addView(card, lp);
        }
        if (r.accionTipo != null && r.accionTexto != null) {
            anAccionTipo = r.accionTipo;
            anAccionPreset = r.accionPreset;
            anAccionEscala = r.accionEscala;
            btnAnAction.setText(r.accionTexto);
            btnAnAction.setEnabled(true);
            btnAnAction.setVisibility(View.VISIBLE);
        }
        if (r.sugerirCerrarApps && btnAnClose != null) {
            btnAnClose.setVisibility(View.VISIBLE);
        }
    }

    private void addAnRow(String key, String label, int state, String value) {
        View[] arr = addCheckRow(anRowsBox, anRows, key, label);
        setCheckRow(arr, state, value);
    }

    private void aplicarRecomendacion() {
        if (anAccionTipo == null) return;
        if ("preset".equals(anAccionTipo)) {
            activePreset = anAccionPreset;
            prefs.edit().putInt("preset:" + activeGame, activePreset).remove("scale:" + activeGame).apply();
            escalaActiva = Cat.escala(activePreset);
        } else if ("scale".equals(anAccionTipo)) {
            escalaActiva = anAccionEscala;
            prefs.edit().putFloat("scale:" + activeGame, escalaActiva).apply();
        } else {
            return;
        }
        btnAnAction.setEnabled(false);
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
                btnAnAction.setEnabled(true);
                btnAnAction.setVisibility(View.GONE);
                resetStatusRows();
                rebuildGames();
                if (ok) syncPerfilService();
                Toast.makeText(this, ok ? R.string.an_applied : R.string.err_apply_fail, Toast.LENGTH_LONG).show();
                tick();
            });
        });
    }

    private void maybeSample(boolean ready) {
        boolean want = ready && dp != null && !activeGame.isEmpty() && !MonitorService.recording && tab == 3;
        if (!want || sampleBusy) return;
        long now = SystemClock.elapsedRealtime();
        if (lastSampleAt != 0 && now - lastSampleAt < MON_PERIOD_MS) return;
        sampleBusy = true;
        lastSampleAt = now;
        final String fg = activeGame;
        runSample(() -> {
            Monitor.Muestra m = null;
            try {
                m = Monitor.muestrear(this, fg);
            } catch (Throwable ignored) {}
            final Monitor.Muestra fm = m;
            runOnUiThread(() -> {
                sampleBusy = false;
                if (destroyed || fm == null) return;
                lastMuestra = fm;
                lastRendered = fm;
                renderMuestra(fm);
                updateMonState();
            });
        });
    }

    private void renderMuestra(Monitor.Muestra m) {
        if (m.fpsAvg > 0) {
            boolean ok = m.fpsAvg >= Math.max(30, activePreset - 3);
            setCheckRow(monRows.get("mon_fps"), ok ? ST_OK : ST_BAD,
                    String.format(Locale.US, "%.1f (min %d / max %d)", m.fpsAvg, (int) m.fpsMin, (int) m.fpsMax));
        } else {
            setCheckRow(monRows.get("mon_fps"), ST_INFO, getString(R.string.none_dash));
        }
        if (m.frameMed > 0) {
            setCheckRow(monRows.get("mon_frame"), m.jank <= 10 ? ST_OK : ST_BAD,
                    String.format(Locale.US, "%.1f ms \u00b7 p95 %.1f \u00b7 %.1f%%", m.frameMed, m.frameP95, m.jank));
        } else {
            setCheckRow(monRows.get("mon_frame"), ST_INFO, getString(R.string.none_dash));
        }
        if (m.gpuLoadAvg > 0 || m.gpuFreqAvg > 0) {
            setCheckRow(monRows.get("mon_gpu"), ST_INFO, m.gpuLoadAvg + "% \u00b7 " + m.gpuFreqAvg + " MHz");
        } else {
            setCheckRow(monRows.get("mon_gpu"), ST_INFO, getString(R.string.none_dash));
        }
        setCheckRow(monRows.get("mon_thermal"), m.thermal <= 1 ? ST_OK : ST_BAD, m.thermal + " \u00b7 " + thermalName(m.thermal));
        setCheckRow(monRows.get("mon_temps"), ST_INFO, m.tempCpu + " \u00b7 " + m.tempGpu + " \u00b7 " + m.tempSkin + " \u00b0C");
        setCheckRow(monRows.get("mon_pss"), ST_INFO, m.pss > 0 ? m.pss + " MB" : getString(R.string.none_dash));
        setCheckRow(monRows.get("mon_ram"), ST_INFO, m.ramFree + " MB");
        setCheckRow(monRows.get("mon_hz"), ST_INFO, m.activeHz + " Hz");
        boolean swapOk = m.gameSwapMb < 300 && m.kswapdPct < 5.0 && (m.memAvailMb == 0 || m.memAvailMb >= 600);
        setCheckRow(monRows.get("mon_swap"), swapOk ? ST_OK : ST_BAD,
                fmtMb(m.swapUsedMb) + " \u00b7 " + fmtMb(m.gameSwapMb));
        setCheckRow(monRows.get("mon_memavail"), m.memAvailMb <= 0 ? ST_INFO : (m.memAvailMb >= 600 ? ST_OK : ST_BAD), fmtMb(m.memAvailMb));
        setCheckRow(monRows.get("mon_kswapd"), m.kswapdPct <= 2.0 ? ST_OK : (m.kswapdPct >= 5.0 ? ST_BAD : ST_INFO),
                String.format(Locale.US, "%.1f %%", m.kswapdPct));
    }

    private String fmtMb(int mb) {
        if (mb >= 1024) return String.format(Locale.US, "%.1f GB", mb / 1024.0);
        return mb + " MB";
    }

    private String thermalName(int t) {
        int res;
        switch (t) {
            case 0: res = R.string.thermal_0; break;
            case 1: res = R.string.thermal_1; break;
            case 2: res = R.string.thermal_2; break;
            case 3: res = R.string.thermal_3; break;
            case 4: res = R.string.thermal_4; break;
            default: return String.valueOf(t);
        }
        return getString(res);
    }

    private void updateMonState() {
        if (monState == null) return;
        if (!Sh.ready()) {
            setTxt(monState, R.string.mon_need_shizuku);
            return;
        }
        if (MonitorService.recording) {
            setTxt(monState, getString(R.string.mon_recording, MonitorService.sampleCount));
            return;
        }
        if (monAvisoAnalisis) {
            setTxt(monState, R.string.mon_go_analysis);
            return;
        }
        if (lastMuestra != null && lastMuestra.running == 0) {
            Juegos.Juego g = findGame(activeGame);
            String label = g != null ? g.label : activeGame;
            setTxt(monState, getString(R.string.mon_game_closed, label));
        } else {
            setTxt(monState, R.string.mon_idle);
        }
    }

    // ---------- pagina juegos ----------

    private void rebuildGames() {
        gamesBox.removeAllViews();
        if (games.isEmpty()) {
            TextView empty = text(getString(R.string.no_games), C_MUTED, 13, false);
            empty.setPadding(0, dp(4), 0, dp(4));
            gamesBox.addView(empty);
        } else {
            for (Juegos.Juego g : games) gamesBox.addView(gameRow(g));
        }
        rebuildPresets();
    }

    private View gameRow(Juegos.Juego g) {
        boolean sel = g.pkg.equals(activeGame);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(sel ? shapeBg(C_CARD_SEL, C_OUTLINE_SEL, 14) : shapeBg(C_CARD, C_OUTLINE, 14));
        row.setPadding(dp(12), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));

        row.addView(iconView(R.drawable.wrboost_glyph, 30, 30));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(g.label, C_TEXT, 15, true));
        col.addView(text(g.pkg, C_MUTED, 12, false));
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMargins(dp(10), 0, 0, 0);
        row.addView(col, colLp);

        int gp = prefs.getInt("preset:" + g.pkg, 60);
        TextView right = text(getString(Cat.presetNombreRes(gp)), sel ? C_ACCENT : C_MUTED, 12, true);
        row.addView(right);
        row.setOnClickListener(v -> selectGame(g.pkg));
        return row;
    }

    private void selectGame(String pkg) {
        activeGame = pkg;
        prefs.edit().putString("activeGame", pkg).apply();
        activePreset = prefs.getInt("preset:" + pkg, 60);
        if (!Cat.presetSoportado(dp, activePreset)) activePreset = 60;
        escalaActiva = escalaEfectiva(dp, pkg, activePreset);
        lastMuestra = null;
        rebuildGames();
        resetStatusRows();
        tick();
        updateMonState();
    }

    private boolean esPendiente() {
        if (!prefs.getBoolean("applied", false)) return true;
        if (!activeGame.equals(prefs.getString("lastGame", ""))) return true;
        if (prefs.getInt("lastPreset", -1) != activePreset) return true;
        return Math.abs(prefs.getFloat("lastScale", -1f) - escalaActiva) > 0.001f;
    }

    private void updateProfileUi() {
        if (profileTitle == null || btnApply == null) return;
        boolean applied = prefs.getBoolean("applied", false);
        Juegos.Juego g = findGame(activeGame);
        String title;
        if (activeGame.isEmpty()) title = getString(R.string.profile_no_game);
        else title = getString(Cat.presetNombreRes(activePreset)) + " \u00b7 " + (g != null ? g.label : activeGame);
        setTxt(profileTitle, title);
        boolean pendiente = activeGame.isEmpty() || esPendiente();
        setTxt(profileState, getString(pendiente ? R.string.profile_pending : R.string.profile_applied));
        int stateColor = pendiente ? C_AMBER : C_ACCENT;
        if (profileState.getCurrentTextColor() != stateColor) profileState.setTextColor(stateColor);
        setTxt(btnApply, getString(applied ? R.string.btn_reapply : R.string.btn_apply_changes));
        if (btnRestore != null) btnRestore.setVisibility(applied || tieneBackups() ? View.VISIBLE : View.GONE);
    }

    private void updateApplyHint() {
        updateProfileUi();
        if (applyHint == null || btnApplyNow == null) return;
        if (findGame(activeGame) == null) {
            applyHint.setVisibility(View.GONE);
            btnApplyNow.setVisibility(View.GONE);
            return;
        }
        boolean pend = esPendiente();
        applyHint.setVisibility(View.VISIBLE);
        applyHint.setPadding(dp(12), dp(10), dp(12), dp(10));
        if (pend) {
            applyHint.setText(R.string.apply_hint_pending);
            applyHint.setTextColor(C_AMBER);
            applyHint.setBackground(shapeBg(C_AMBER_BG, C_AMBER_OUTLINE, 12));
            btnApplyNow.setVisibility(View.VISIBLE);
        } else {
            applyHint.setText(R.string.apply_hint_ok);
            applyHint.setTextColor(C_MUTED);
            applyHint.setBackground(shapeBg(C_CARD, C_OUTLINE, 12));
            btnApplyNow.setVisibility(View.GONE);
        }
    }

    private void rebuildPresets() {
        presetsBox.removeAllViews();
        Juegos.Juego g = findGame(activeGame);
        if (g == null || dp == null) {
            presetTitle.setVisibility(View.GONE);
            gamesNote.setVisibility(View.GONE);
            updateApplyHint();
            return;
        }
        presetTitle.setVisibility(View.VISIBLE);
        gamesNote.setVisibility(View.VISIBLE);
        presetTitle.setText(getString(R.string.section_presets, g.label));
        gamesNote.setText(dp.cmdGame ? R.string.note_preset_start : R.string.note_ingame);

        for (int p : Cat.PRESETS) {
            final int preset = p;
            boolean supported = Cat.presetSoportado(dp, preset);
            boolean selected = preset == activePreset;
            String detail = supported
                    ? getString(R.string.preset_detail, preset, Cat.fmtEscala(Cat.escala(preset)), Cat.uiHz(dp, preset))
                    : getString(R.string.preset_unsupported, dp.panelMaxHz);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(selected
                    ? ripple(0x33FFFFFF, C_CARD_SEL, C_OUTLINE_SEL, 14)
                    : ripple(0x22FFFFFF, C_CARD, C_OUTLINE, 14));
            card.setEnabled(supported);
            card.setAlpha(supported ? 1f : 0.5f);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(getString(Cat.presetNombreRes(preset)), selected ? C_ACCENT : C_TEXT, 15, true));
            TextView tDetail = text(detail, selected ? C_TEXT_2 : C_MUTED, 12, false);
            tDetail.setPadding(0, dp(2), 0, 0);
            texts.addView(tDetail);
            card.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(selected ? C_ACCENT : 0x00000000);
            dg.setStroke(dp(1), selected ? C_ACCENT : C_OUTLINE);
            dot.setBackground(dg);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(14), dp(14));
            dotLp.setMargins(dp(10), 0, 0, 0);
            card.addView(dot, dotLp);

            card.setOnClickListener(v -> {
                if (!supported) return;
                activePreset = preset;
                prefs.edit().putInt("preset:" + activeGame, preset).remove("scale:" + activeGame).apply();
                escalaActiva = Cat.escala(preset);
                lastMuestra = null;
                rebuildGames();
                resetStatusRows();
                tick();
                updateMonState();
            });
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.setMargins(0, 0, 0, dp(8));
            presetsBox.addView(card, cardLp);
        }

        // Barra de escalado: solo con los valores que el sistema acepta para --downscale.
        if (dp.cmdGameInterventions && dp.downscaleOpciones.length > 1) {
            final float[] opts = dp.downscaleOpciones;
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(shapeBg(C_CARD, C_OUTLINE, 14));
            box.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams boxLp = lpBtn(dp(6));
            boxLp.topMargin = dp(4);

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(text(getString(R.string.scale_title), C_TEXT_2, 14, false),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            final TextView val = text("", C_ACCENT, 15, true);
            head.addView(val);
            box.addView(head);

            SeekBar sb = new SeekBar(this);
            sb.setMax(opts.length - 1);
            int idx = 0;
            for (int i = 0; i < opts.length; i++) {
                if (Math.abs(opts[i] - escalaActiva) < 0.001f) idx = i;
            }
            sb.setProgress(idx);
            val.setText(getString(R.string.scale_value, Cat.fmtEscala(opts[idx]), Math.round(opts[idx] * 100)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    escalaActiva = opts[progress];
                    val.setText(getString(R.string.scale_value, Cat.fmtEscala(escalaActiva), Math.round(escalaActiva * 100)));
                    if (fromUser) {
                        prefs.edit().putFloat("scale:" + activeGame, escalaActiva).apply();
                        lastMuestra = null;
                        updateApplyHint();
                        resetStatusRows();
                        tick();
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    rebuildGames();
                }
            });
            box.addView(sb);

            float paso = opts.length > 1 ? opts[1] - opts[0] : 0.05f;
            TextView rango = text(getString(R.string.scale_range,
                    Cat.fmtEscala(opts[0]), Cat.fmtEscala(opts[opts.length - 1]), Cat.fmtEscala(paso)), C_MUTED, 12, false);
            box.addView(rango);
            presetsBox.addView(box, boxLp);
        }
        updateApplyHint();
    }

    // ---------- pagina equipo ----------

    private String skinLabel(DeviceProfile p) {
        switch (p.oem) {
            case "OPLUS": return getString(R.string.skin_oplus);
            case "XIAOMI": return getString(R.string.skin_xiaomi);
            case "SAMSUNG": return getString(R.string.skin_samsung);
            case "GOOGLE": return getString(R.string.skin_google);
            default: return getString(R.string.skin_aosp);
        }
    }

    private void rebuildDevice() {
        deviceBox.removeAllViews();
        if (dp != null) {
            LinearLayout info = groupCard();
            addInfoRow(info, getString(R.string.dev_version), versionInstalada());
            addInfoRow(info, getString(R.string.dev_model), dp.model);
            addInfoRow(info, getString(R.string.dev_oem), skinLabel(dp) + " \u00b7 " + dp.manufacturer);
            addInfoRow(info, getString(R.string.dev_soc), dp.soc);
            addInfoRow(info, getString(R.string.dev_ram), getString(R.string.ram_format, dp.ramMb));
            addInfoRow(info, getString(R.string.dev_android), getString(R.string.android_format, dp.androidRel, dp.sdk));
            addInfoRow(info, getString(R.string.dev_panel), getString(R.string.panel_format, dp.panelMaxHz));
            StringBuilder modes = new StringBuilder();
            for (int hz : dp.panelHz) {
                if (modes.length() > 0) modes.append(", ");
                modes.append(hz);
            }
            addInfoRow(info, getString(R.string.dev_modes), modes.length() > 0 ? modes + " Hz" : getString(R.string.val_na));
            addInfoRow(info, getString(R.string.dev_active), getString(R.string.active_format, dp.activeHz));
            String capUnknown = getString(R.string.cap_unknown);
            String yes = getString(R.string.cap_yes), no = getString(R.string.cap_no);
            addInfoRow(info, getString(R.string.dev_cap_game), !dp.shizuku ? capUnknown : (dp.cmdGame ? yes : no));
            addInfoRow(info, getString(R.string.dev_cap_interv), !dp.shizuku ? capUnknown : (dp.cmdGameInterventions ? yes : no));
            addInfoRow(info, getString(R.string.dev_cap_match), !dp.shizuku ? capUnknown : (dp.matchContent ? yes : no));
            addInfoRow(info, getString(R.string.dev_cap_dnd), !dp.shizuku ? capUnknown : (dp.dnd ? yes : no));
            addInfoRow(info, getString(R.string.dev_cap_atrace), !dp.shizuku ? capUnknown : (dp.atraceGfx ? yes : no));
            addInfoRow(info, getString(R.string.dev_cap_thermal), !dp.shizuku ? capUnknown : (dp.thermal ? yes : no));
            addInfoRow(info, getString(R.string.dev_games), String.valueOf(games.size()));
            deviceBox.addView(info, lpBtn(dp(10)));
        } else {
            LinearLayout empty = groupCard();
            empty.setPadding(dp(16), dp(16), dp(16), dp(16));
            TextView msg = text(getString(R.string.equipo_need_shizuku), C_MUTED, 13, false);
            msg.setLineSpacing(0, 1.2f);
            empty.addView(msg);
            deviceBox.addView(empty, lpBtn(dp(10)));
        }

        deviceBox.addView(section(getString(R.string.section_tools)));
        LinearLayout tools = groupCard();
        if (dp != null) {
            addActionRow(tools, getString(R.string.btn_caps), getString(R.string.tool_caps_sub), C_TEXT,
                    () -> showCapsDialog(true));
            addActionRow(tools, getString(R.string.debloat_btn), getString(R.string.tool_debloat_sub), C_TEXT,
                    this::showDebloatDialog);
        }
        addActionRow(tools, getString(R.string.wiz_reopen), getString(R.string.tool_guide_sub), C_TEXT,
                this::startWizard);
        deviceBox.addView(tools, lpBtn(dp(10)));

        deviceBox.addView(section(getString(R.string.section_maintenance)));
        LinearLayout maint = groupCard();
        btnCheckUpdate = addActionRow(maint, getString(R.string.btn_check_update), getString(R.string.tool_update_sub),
                C_TEXT, () -> checkUpdate(true));
        final TextView autoVal = text("", C_ACCENT, 13, true);
        final Runnable toggleAuto = () -> {
            boolean now = !prefs.getBoolean("auto_update_check", true);
            prefs.edit().putBoolean("auto_update_check", now).apply();
            setTxt(autoVal, getString(now ? R.string.toggle_on : R.string.toggle_off));
            autoVal.setTextColor(now ? C_ACCENT : C_MUTED);
        };
        addValueRow(maint, getString(R.string.dev_auto_update), getString(R.string.dev_auto_update_sub), C_TEXT,
                autoVal, toggleAuto);
        boolean autoOn = prefs.getBoolean("auto_update_check", true);
        setTxt(autoVal, getString(autoOn ? R.string.toggle_on : R.string.toggle_off));
        autoVal.setTextColor(autoOn ? C_ACCENT : C_MUTED);
        addActionRow(maint, getString(R.string.dev_diag), getString(R.string.tool_diag_sub), C_TEXT,
                this::showDiagDialog);
        addActionRow(maint, getString(R.string.dev_about), getString(R.string.tool_about_sub), C_TEXT,
                this::showAboutDialog);
        deviceBox.addView(maint, lpBtn(dp(10)));

        LinearLayout danger = groupCard();
        btnFullReset = addActionRow(danger, getString(R.string.btn_full_reset), getString(R.string.tool_reset_sub),
                C_RED, this::confirmFullReset);
        deviceBox.addView(danger, lpBtn(0));
    }

    private void showDiagDialog() {
        final String log = Diag.leer(this);
        TextView tv = text(log.isEmpty() ? getString(R.string.diag_empty) : log, C_TEXT, 12, false);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        tv.setLineSpacing(0, 1.1f);
        tv.setPadding(dp(20), dp(8), dp(20), dp(4));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(R.string.diag_title)
                .setView(sv)
                .setPositiveButton(R.string.diag_copy, (d, w) -> {
                    try {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("WR Boost log", log));
                        Toast.makeText(this, R.string.diag_copied, Toast.LENGTH_SHORT).show();
                    } catch (Throwable t) {
                        Toast.makeText(this, R.string.toast_action_fail, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton(R.string.diag_clear, (d, w) -> {
                    Diag.limpiar(this);
                    Toast.makeText(this, R.string.diag_cleared, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.diag_close, null)
                .show();
    }

    private void showAboutDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), dp(4));
        TextView body = text(getString(R.string.about_body, versionInstalada()), C_TEXT, 14, false);
        body.setLineSpacing(0, 1.15f);
        box.addView(body);
        TextView repo = text(getString(R.string.about_link_repo), C_ACCENT, 14, true);
        repo.setPaintFlags(repo.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        repo.setPadding(0, dp(14), 0, dp(4));
        repo.setOnClickListener(v -> openUrl("https://github.com/MVFDevs/wr-boost"));
        box.addView(repo);
        TextView shizuku = text(getString(R.string.about_link_shizuku), C_ACCENT, 14, true);
        shizuku.setPaintFlags(shizuku.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        shizuku.setPadding(0, dp(8), 0, dp(4));
        shizuku.setOnClickListener(v -> openUrl("https://shizuku.rikka.app/"));
        box.addView(shizuku);
        TextView licenses = text(getString(R.string.about_link_licenses), C_ACCENT, 14, true);
        licenses.setPaintFlags(licenses.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        licenses.setPadding(0, dp(8), 0, dp(4));
        licenses.setOnClickListener(v -> showLicensesDialog());
        box.addView(licenses);
        new AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setView(box)
                .setPositiveButton(R.string.cap_ok, null)
                .show();
    }

    private void showLicensesDialog() {
        StringBuilder sb = new StringBuilder(getString(R.string.about_licenses_body));
        String license = "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(getAssets().open("shizuku_LICENSE.txt"), StandardCharsets.UTF_8))) {
            StringBuilder tmp = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) tmp.append(line).append('\n');
            license = tmp.toString().trim();
        } catch (Throwable ignored) {}
        if (!license.isEmpty()) sb.append("\n\n").append(license);
        TextView tv = text(sb.toString(), C_TEXT, 12, false);
        tv.setLineSpacing(0, 1.1f);
        tv.setPadding(dp(20), dp(8), dp(20), dp(4));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(R.string.about_licenses_title)
                .setView(sv)
                .setPositiveButton(R.string.cap_ok, null)
                .show();
    }

    private void addInfoRow(LinearLayout parent, String label, String value) {
        addDivider(parent);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        row.addView(text(label, C_MUTED, 13, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(value, C_TEXT, 13, true);
        v.setGravity(Gravity.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(dp(12), 0, 0, 0);
        row.addView(v, vlp);
        parent.addView(row, lp);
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
        btnApply.setEnabled(false);
        if (btnApplyNow != null) btnApplyNow.setEnabled(false);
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
                btnApply.setEnabled(true);
                if (btnApplyNow != null) btnApplyNow.setEnabled(true);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                if (ok) {
                    rebuildGames();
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
        btnRestore.setEnabled(false);
        beginActionLoading(getString(R.string.loading_restore));
        runBg(() -> {
            final boolean ok = Cat.restaurar(this);
            final String msg = getString(ok ? R.string.toast_restored : R.string.err_restore_fail);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                btnRestore.setEnabled(true);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                Diag.log(this, "accion", "restaurar ok=" + ok);
                if (ok) {
                    PerfilService.stop(this);
                    rebuildGames();
                }
                tick();
            });
        });
    }

    // ---------- wizard inicial (solo la primera vez; se puede repetir desde Equipo) ----------

    private boolean isWizardActive() {
        return wizardBox != null && wizardBox.getVisibility() == View.VISIBLE;
    }

    private void showMain(int idx) {
        mainContent.setVisibility(View.VISIBLE);
        wizardBox.setVisibility(View.GONE);
        showTab(idx);
    }

    private void startWizard() {
        wizardStep = 0;
        mainContent.setVisibility(View.GONE);
        wizardBox.setVisibility(View.VISIBLE);
        renderWizard();
    }

    private void finishWizard(int tabIdx) {
        prefs.edit().putBoolean("wizard_done", true).apply();
        showMain(tabIdx);
    }

    private Button buttonGhost(String label) {
        return buttonTonal(label);
    }

    private ImageView iconView(int res, int widthDp, int heightDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), dp(heightDp)));
        return iv;
    }

    private ImageView centeredLogo(int heightDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.wrboost_logo);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        float ratio = 3.6f;
        try {
            android.graphics.drawable.Drawable d = getResources().getDrawable(R.drawable.wrboost_logo, null);
            if (d != null && d.getIntrinsicHeight() > 0) {
                ratio = d.getIntrinsicWidth() / (float) d.getIntrinsicHeight();
            }
        } catch (Throwable ignored) {}
        float density = getResources().getDisplayMetrics().density;
        int screenDp = Math.round(getResources().getDisplayMetrics().widthPixels / density);
        int availDp = Math.max(120, screenDp - 72);
        int h = Math.min(heightDp, Math.max(40, (int) (availDp / ratio)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(h));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, dp(2), 0, dp(8));
        iv.setLayoutParams(lp);
        return iv;
    }

    private View wizTitle(String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(iconView(R.drawable.wrboost_glyph, 30, 30));
        TextView tv = text(title, C_TEXT, 20, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(10), 0, 0, 0);
        row.addView(tv, lp);
        return row;
    }

    private LinearLayout wizardCol() {
        LinearLayout col = page();
        col.setBackground(shapeBg(C_CARD, C_OUTLINE, 16));
        col.setPadding(dp(18), dp(18), dp(18), dp(18));
        return col;
    }

    private TextView wizBody(String s) {
        TextView tv = text(s, C_TEXT, 14, false);
        tv.setLineSpacing(0, 1.2f);
        tv.setPadding(0, dp(10), 0, dp(14));
        return tv;
    }

    private void wizAddButton(LinearLayout col, String label, boolean primary, Runnable action) {
        Button b = primary ? button(label, true) : buttonGhost(label);
        b.setOnClickListener(v -> action.run());
        col.addView(b, lpBtn(dp(8)));
    }

    private void renderWizard() {
        wizardBox.removeAllViews();
        TextView step = text(getString(R.string.wiz_step, wizardStep + 1, WIZ_STEPS), C_MUTED, 12, true);
        step.setPadding(0, 0, 0, dp(6));
        wizardBox.addView(step);
        wizPerm = text("", C_MUTED, 12, false);
        wizPerm.setLineSpacing(0, 1.15f);
        wizPerm.setPadding(dp(12), dp(9), dp(12), dp(9));
        wizPerm.setBackground(shapeBg(C_CARD, C_OUTLINE, 10));
        LinearLayout.LayoutParams wizPermLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wizPermLp.setMargins(0, 0, 0, dp(12));
        wizardBox.addView(wizPerm, wizPermLp);
        setPerm(wizPerm, Sh.binder(), Sh.ready());

        if (wizardStep == 0) {
            LinearLayout col = wizardCol();
            wizardBox.addView(col);
            col.addView(centeredLogo(92));
            col.addView(wizTitle(getString(R.string.wiz_intro_title)));
            col.addView(wizBody(getString(R.string.wiz_intro_body)));
            wizAddButton(col, getString(R.string.wiz_start), true, this::wizStartClicked);
            wizAddButton(col, getString(R.string.wiz_skip), false, this::confirmSkipWizard);
        } else if (wizardStep == 1) {
            LinearLayout col = wizardCol();
            wizardBox.addView(col);
            col.addView(wizTitle(getString(R.string.wiz_debloat_title)));
            col.addView(wizBody(getString(R.string.wiz_debloat_body)));
            wizAddButton(col, getString(R.string.wiz_debloat_do), true, this::showDebloatDialog);
            wizAddButton(col, getString(R.string.wiz_next), false, () -> { wizardStep = 2; renderWizard(); });
            wizAddButton(col, getString(R.string.wiz_back), false, () -> { wizardStep = 0; renderWizard(); });
        } else if (wizardStep == 2) {
            renderWizardCaps();
        } else {
            LinearLayout col = wizardCol();
            wizardBox.addView(col);
            col.addView(wizTitle(getString(R.string.wiz_done_title)));
            col.addView(wizBody(getString(R.string.wiz_done_body)));
            wizAddButton(col, getString(R.string.wiz_done_go), true, () -> finishWizard(1));
            wizAddButton(col, getString(R.string.wiz_done_status), false, () -> finishWizard(0));
            wizAddButton(col, getString(R.string.wiz_back), false, () -> { wizardStep = 2; renderWizard(); });
        }
    }

    private void renderWizardCaps() {
        LinearLayout col = wizardCol();
        wizardBox.addView(col);
        col.addView(wizTitle(getString(R.string.wiz_caps_title)));
        col.addView(wizBody(getString(R.string.wiz_caps_body)));
        if (!Sh.ready() || dp == null) {
            TextView wait = text(getString(R.string.wiz_caps_wait), C_AMBER, 13, false);
            wait.setLineSpacing(0, 1.15f);
            wait.setPadding(0, 0, 0, dp(12));
            col.addView(wait);
        } else {
            final DeviceProfile p = dp;
            TextView summary = text(p.manufacturer + " " + p.model + " \u00b7 " + skinLabel(p) + "\n"
                    + p.soc + " \u00b7 " + getString(R.string.ram_format, p.ramMb) + " \u00b7 "
                    + getString(R.string.android_format, p.androidRel, p.sdk) + "\n"
                    + getString(R.string.panel_format, p.panelMaxHz), C_MUTED, 13, false);
            summary.setLineSpacing(0, 1.15f);
            summary.setPadding(0, 0, 0, dp(8));
            col.addView(summary);
            final LinearLayout capsBox = page();
            col.addView(capsBox);
            capsBox.addView(text(getString(R.string.wiz_caps_loading), C_MUTED, 13, false));
            final String fg = activeGame;
            runBg(() -> {
                final List<String> si = new ArrayList<>();
                final List<String> no = new ArrayList<>();
                Cat.capacidades(this, p, fg, si, no);
                runOnUiThread(() -> {
                    if (destroyed || !isWizardActive() || wizardStep != 2 || dp != p) return;
                    capsBox.removeAllViews();
                    capsBox.addView(section(getString(R.string.cap_yes_header)));
                    for (String s : si) capsBox.addView(wizCapRow(true, s));
                    if (!no.isEmpty()) {
                        capsBox.addView(section(getString(R.string.cap_no_header)));
                        for (String s : no) capsBox.addView(wizCapRow(false, s));
                    }
                });
            });
        }
        wizAddButton(col, getString(R.string.wiz_next), true, () -> { wizardStep = 3; renderWizard(); });
        wizAddButton(col, getString(R.string.wiz_back), false, () -> { wizardStep = 1; renderWizard(); });
    }

    private boolean isShizukuInstalled() {
        try {
            getPackageManager().getPackageInfo(SHIZUKU_PKG, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_no_link, Toast.LENGTH_SHORT).show();
        }
    }

    private void openPlayStore(String pkg) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)));
        } catch (Throwable t) {
            openUrl("https://play.google.com/store/apps/details?id=" + pkg);
        }
    }

    private void openShizuku() {
        Intent i = getPackageManager().getLaunchIntentForPackage(SHIZUKU_PKG);
        if (i != null) {
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Throwable ignored) {}
        }
        openPlayStore(SHIZUKU_PKG);
    }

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
                    installApk(out, SHIZUKU_PKG, KIND_SHIZUKU);
                } catch (Throwable t) {
                    Diag.log(this, "shizuku", "fallo PackageInstaller: " + t);
                    Toast.makeText(this, R.string.shizuku_install_fail, Toast.LENGTH_LONG).show();
                }
            });
        }, "wrboost-shizuku-install").start();
    }

    // Al comenzar la guia, avisa si Shizuku no esta listo y ofrece instalarlo o ver la guia oficial.
    private void wizStartClicked() {
        if (Sh.ready()) {
            wizardStep = 1;
            renderWizard();
            return;
        }
        final boolean installed = isShizukuInstalled();
        final boolean hasBinder = Sh.binder();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), dp(4));
        String msg;
        if (!installed) {
            msg = getString(R.string.wiz_shizuku_body) + "\n\n" + getString(R.string.wiz_shizuku_not_installed);
        } else if (hasBinder) {
            msg = getString(R.string.wiz_shizuku_perm_body);
        } else {
            msg = getString(R.string.wiz_shizuku_body) + "\n\n" + getString(R.string.wiz_shizuku_installed_inactive);
        }
        TextView body = text(msg, C_TEXT, 14, false);
        body.setLineSpacing(0, 1.15f);
        box.addView(body);
        final AlertDialog[] dlg = new AlertDialog[1];
        if (!installed) {
            Button btnInstall = button(getString(R.string.wiz_btn_install_shizuku), true);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = dp(14);
            btnInstall.setOnClickListener(v -> {
                if (dlg[0] != null) dlg[0].dismiss();
                installBundledShizuku();
            });
            box.addView(btnInstall, ilp);
        }
        TextView link = text(getString(installed ? R.string.wiz_link_guide : R.string.wiz_link_install_store), C_ACCENT, 14, true);
        link.setPaintFlags(link.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        link.setPadding(0, dp(14), 0, dp(4));
        link.setOnClickListener(v -> {
            if (installed) openUrl("https://shizuku.rikka.app/guide/setup/#start-via-wireless-debugging");
            else openPlayStore(SHIZUKU_PKG);
        });
        box.addView(link);
        dlg[0] = new AlertDialog.Builder(this)
                .setTitle(R.string.wiz_shizuku_title)
                .setView(box)
                .setPositiveButton(R.string.wiz_continue_anyway, (d, w) -> {
                    wizardStep = 1;
                    renderWizard();
                })
                .setNegativeButton(R.string.dlg_cancel, null)
                .show();
    }

    private void confirmSkipWizard() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.skip_title)
                .setMessage(R.string.skip_msg)
                .setPositiveButton(R.string.skip_continue, null)
                .setNegativeButton(R.string.skip_confirm, (d, w) -> finishWizard(0))
                .show();
    }

    private View wizCapRow(boolean ok, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));
        ImageView icon = iconView(ok ? R.drawable.ic_check : R.drawable.ic_close, 16, 16);
        icon.setColorFilter(ok ? C_GREEN : C_MUTED);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(16), dp(16));
        ilp.setMargins(0, 0, dp(10), 0);
        row.addView(icon, ilp);
        row.addView(text(label, ok ? C_TEXT_2 : C_MUTED, 14, false),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    // ---------- debloat (lista curada, reversible) ----------

    private void showDebloatDialog() {
        if (!Sh.ready() || dp == null) {
            Toast.makeText(this, R.string.toast_apply_fail, Toast.LENGTH_SHORT).show();
            return;
        }
        final AlertDialog loading = buildLoadingDialog(getString(R.string.debloat_loading));
        loading.show();
        final DeviceProfile fdp = dp;
        runBg(() -> {
            final List<Debloat.Item> items = Debloat.listar(fdp);
            runOnUiThread(() -> {
                try {
                    loading.dismiss();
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
                if (isWizardActive() && wizardStep == 1) renderWizard();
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
        btnFullReset.setEnabled(false);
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
                    btnFullReset.setEnabled(true);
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
                btnFullReset.setEnabled(true);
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
        lastMuestra = null;
        lastRendered = null;
        lastSampleAt = 0;
        monAvisoAnalisis = false;
        wasRecording = false;
        dndOn = false;
        anAccionTipo = null;
        MonitorService.lastMuestra = null;
        MonitorService.lastSavedPath = null;
        MonitorService.sampleCount = 0;
        resetStatusRows();
        for (Map.Entry<String, View[]> e : monRows.entrySet()) {
            setCheckRow(e.getValue(), ST_INFO, getString(R.string.none_dash));
        }
        anInfo.setText(R.string.an_none);
        anEmptyBox.setVisibility(View.VISIBLE);
        anDataBox.setVisibility(View.GONE);
        anRowsBox.removeAllViews();
        anRows.clear();
        anRecsBox.removeAllViews();
        btnAnAction.setVisibility(View.GONE);
        btnAnClose.setVisibility(View.GONE);
        gamesBox.removeAllViews();
        presetsBox.removeAllViews();
        deviceBox.removeAllViews();
        updateMonState();
    }

    // ---------- actualizaciones desde GitHub Releases ----------

    private String versionInstalada() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Throwable t) {
            return "";
        }
    }

    private UpdateResult fetchLatestRelease() {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(UPDATE_API).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "WRBoost");
            if (conn.getResponseCode() != 200) return new UpdateResult(null, UPDATE_NET);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            JSONObject o = new JSONObject(sb.toString());
            String tag = o.optString("tag_name", "");
            String notes = o.optString("body", "");
            String expected = Update.assetName(tag);
            String apkUrl = null;
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    String name = a.optString("name", "");
                    if (expected.equalsIgnoreCase(name)) {
                        apkUrl = a.optString("browser_download_url", "");
                        break;
                    }
                }
            }
            if (tag.isEmpty() || apkUrl == null || apkUrl.isEmpty()) return new UpdateResult(null, UPDATE_NO_ASSET);
            return new UpdateResult(new UpdateInfo(tag, notes, apkUrl), UPDATE_OK);
        } catch (Throwable t) {
            return new UpdateResult(null, UPDATE_NET);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // manual=true muestra siempre el resultado; automatico solo avisa una vez por version nueva.
    private void checkUpdate(boolean manual) {
        if (updateCheckBusy) return;
        updateCheckBusy = true;
        if (manual && btnCheckUpdate != null) btnCheckUpdate.setEnabled(false);
        final String actual = versionInstalada();
        new Thread(() -> {
            final UpdateResult result = fetchLatestRelease();
            runOnUiThread(() -> {
                updateCheckBusy = false;
                if (btnCheckUpdate != null) btnCheckUpdate.setEnabled(true);
                if (destroyed) return;
                if (result.error != UPDATE_OK || result.info == null) {
                    Diag.log(this, "update", "consulta fallo error=" + result.error + " manual=" + manual);
                    if (manual) {
                        int msg = result.error == UPDATE_NO_ASSET ? R.string.update_error_asset : R.string.update_error;
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                final UpdateInfo info = result.info;
                if (!Version.isNewer(info.tag, actual)) {
                    if (manual) Toast.makeText(this, getString(R.string.update_none, actual), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!manual && info.tag.equals(prefs.getString("last_update_notified", ""))) return;
                Diag.log(this, "update", "nueva version " + info.tag + " (actual " + actual + ")");
                prefs.edit().putString("last_update_notified", info.tag).apply();
                showUpdateDialog(info, actual);
            });
        }, "wrboost-update-check").start();
    }

    private void showUpdateDialog(final UpdateInfo info, String actual) {
        String notes = info.notes == null ? "" : info.notes.trim();
        String msg = getString(R.string.update_msg, info.tag, actual) + (notes.isEmpty() ? "" : "\n\n" + notes);
        new AlertDialog.Builder(this)
                .setTitle(R.string.update_title)
                .setMessage(msg)
                .setPositiveButton(R.string.update_now, (d, w) -> downloadAndInstall(info.apkUrl))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private void downloadAndInstall(String apkUrl) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            prefs.edit().putString("update_pending_url", apkUrl).apply();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                Toast.makeText(this, R.string.update_permission_msg, Toast.LENGTH_LONG).show();
            } catch (Throwable t) {
                Toast.makeText(this, R.string.update_error, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        startUpdateDownload(apkUrl);
    }

    private void startUpdateDownload(String apkUrl) {
        beginActionLoading(getString(R.string.loading_update));
        new Thread(() -> {
            final File out = new File(getCacheDir(), "wrboost_update.apk");
            final boolean ok = downloadApk(apkUrl, out);
            runOnUiThread(() -> {
                if (destroyed) return;
                endActionLoading();
                if (!ok) {
                    Diag.log(this, "update", "descarga fallo url=" + apkUrl);
                    Toast.makeText(this, R.string.update_download_fail, Toast.LENGTH_LONG).show();
                    return;
                }
                Diag.log(this, "update", "descarga ok, lanzando PackageInstaller");
                try {
                    installApk(out, getPackageName(), KIND_UPDATE);
                } catch (Throwable t) {
                    Diag.log(this, "update", "PackageInstaller fallo: " + t);
                    Toast.makeText(this, R.string.update_install_fail, Toast.LENGTH_LONG).show();
                }
            });
        }, "wrboost-update-download").start();
    }

    private boolean downloadApk(String urlStr, File out) {
        if (urlStr == null || !urlStr.startsWith("https://")) return false;
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            for (int redirects = 0; redirects < 5; redirects++) {
                if (!"https".equalsIgnoreCase(url.getProtocol())) return false;
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("User-Agent", "WRBoost");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null) return false;
                    url = new URL(url, loc);
                    continue;
                }
                if (code != 200) return false;
                long declared = conn.getContentLengthLong();
                if (declared > 0 && !Update.fitsSize(declared)) return false;
                long total = 0;
                try (InputStream in = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) > 0) {
                        total += r;
                        if (!Update.fitsSize(total)) {
                            out.delete();
                            return false;
                        }
                        fos.write(buf, 0, r);
                    }
                }
                return out.length() > 0;
            }
            return false;
        } catch (Throwable t) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void installApk(File apk, String expectedPkg, String kind) throws Exception {
        PackageInfo ai = getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (ai == null || !expectedPkg.equals(ai.packageName)) {
            throw new IllegalStateException("APK invalido");
        }
        PackageInstaller installer = getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setSize(apk.length());
        int sessionId = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(sessionId);
        boolean committed = false;
        try {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("wrboost.apk", 0, apk.length())) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                session.fsync(out);
            }
            Intent intent = new Intent(ACTION_INSTALL_RESULT).setPackage(getPackageName())
                    .putExtra(EXTRA_INSTALL_KIND, kind);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(this, sessionId, intent, flags);
            session.commit(pi.getIntentSender());
            committed = true;
        } finally {
            try {
                session.close();
            } catch (Throwable ignored) {}
            if (!committed) {
                try {
                    installer.abandonSession(sessionId);
                } catch (Throwable ignored) {}
            }
        }
    }
}
