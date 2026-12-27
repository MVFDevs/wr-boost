package com.martin.wrboost;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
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

// Actualizador desde GitHub Releases + instalacion de APK via PackageInstaller (compartido con Shizuku).
final class Updater {
    static final String ACTION_INSTALL_RESULT = "com.martin.wrboost.action.INSTALL_RESULT";
    static final String EXTRA_INSTALL_KIND = "install_kind";
    static final String KIND_UPDATE = "update", KIND_SHIZUKU = "shizuku";

    private static final String UPDATE_API = "https://api.github.com/repos/MVFDevs/wr-boost/releases/latest";
    private static final int UPDATE_OK = 0, UPDATE_NET = 1, UPDATE_NO_ASSET = 2;

    interface Listener {
        void onCheckBusy(boolean busy);
        void beginLoading(int msgRes);
        void endLoading();
        boolean isDestroyed();
    }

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

    private final Activity a;
    private final Ui ui;
    private final SharedPreferences prefs;
    private final Listener listener;
    private boolean updateCheckBusy = false;

    Updater(Activity a, Ui ui, SharedPreferences prefs, Listener l) {
        this.a = a;
        this.ui = ui;
        this.prefs = prefs;
        this.listener = l;
    }

    void startPendingDownload(String apkUrl) {
        startUpdateDownload(apkUrl);
    }

    // manual=true muestra siempre el resultado; automatico solo avisa una vez por version nueva.
    void check(boolean manual) {
        if (updateCheckBusy) return;
        updateCheckBusy = true;
        listener.onCheckBusy(true);
        final String actual = ui.versionInstalada();
        new Thread(() -> {
            final UpdateResult result = fetchLatestRelease();
            a.runOnUiThread(() -> {
                updateCheckBusy = false;
                listener.onCheckBusy(false);
                if (listener.isDestroyed()) return;
                if (result.error != UPDATE_OK || result.info == null) {
                    Diag.log(a, "update", "consulta fallo error=" + result.error + " manual=" + manual);
                    if (manual) {
                        int msg = result.error == UPDATE_NO_ASSET ? R.string.update_error_asset : R.string.update_error;
                        Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                final UpdateInfo info = result.info;
                if (!Version.isNewer(info.tag, actual)) {
                    if (manual) Toast.makeText(a, ui.str(R.string.update_none, actual), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!manual && info.tag.equals(prefs.getString("last_update_notified", ""))) return;
                Diag.log(a, "update", "nueva version " + info.tag + " (actual " + actual + ")");
                prefs.edit().putString("last_update_notified", info.tag).apply();
                showUpdateDialog(info, actual);
            });
        }, "wrboost-update-check").start();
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
                    JSONObject asset = assets.getJSONObject(i);
                    String name = asset.optString("name", "");
                    if (expected.equalsIgnoreCase(name)) {
                        apkUrl = asset.optString("browser_download_url", "");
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

    private void showUpdateDialog(final UpdateInfo info, String actual) {
        String notes = info.notes == null ? "" : info.notes.trim();
        String msg = ui.str(R.string.update_msg, info.tag, actual) + (notes.isEmpty() ? "" : "\n\n" + notes);
        new AlertDialog.Builder(a)
                .setTitle(R.string.update_title)
                .setMessage(msg)
                .setPositiveButton(R.string.update_now, (d, w) -> downloadAndInstall(info.apkUrl))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private void downloadAndInstall(String apkUrl) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            prefs.edit().putString("update_pending_url", apkUrl).apply();
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
                Toast.makeText(a, R.string.update_permission_msg, Toast.LENGTH_LONG).show();
            } catch (Throwable t) {
                Toast.makeText(a, R.string.update_error, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        startUpdateDownload(apkUrl);
    }

    private void startUpdateDownload(String apkUrl) {
        listener.beginLoading(R.string.loading_update);
        new Thread(() -> {
            final File out = new File(a.getCacheDir(), "wrboost_update.apk");
            final boolean ok = downloadApk(apkUrl, out);
            a.runOnUiThread(() -> {
                if (listener.isDestroyed()) return;
                listener.endLoading();
                if (!ok) {
                    Diag.log(a, "update", "descarga fallo url=" + apkUrl);
                    Toast.makeText(a, R.string.update_download_fail, Toast.LENGTH_LONG).show();
                    return;
                }
                Diag.log(a, "update", "descarga ok, lanzando PackageInstaller");
                try {
                    installApk(out, a.getPackageName(), KIND_UPDATE);
                } catch (Throwable t) {
                    Diag.log(a, "update", "PackageInstaller fallo: " + t);
                    Toast.makeText(a, R.string.update_install_fail, Toast.LENGTH_LONG).show();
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

    void installApk(File apk, String expectedPkg, String kind) throws Exception {
        PackageInfo ai = a.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (ai == null || !expectedPkg.equals(ai.packageName)) {
            throw new IllegalStateException("APK invalido");
        }
        PackageInstaller installer = a.getPackageManager().getPackageInstaller();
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
            Intent intent = new Intent(ACTION_INSTALL_RESULT).setPackage(a.getPackageName())
                    .putExtra(EXTRA_INSTALL_KIND, kind);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(a, sessionId, intent, flags);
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
