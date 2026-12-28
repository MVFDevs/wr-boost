package com.martin.wrboost;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

// Widget de un toque: reaplica el ultimo perfil aplicado y cierra las apps de fondo.
public class OptimizarWidget extends AppWidgetProvider {
    static final String ACTION_RUN = "com.martin.wrboost.action.OPTIMIZAR_WIDGET";
    private static int estadoSeq = 0;

    private static final class Res {
        final String toast, estado;

        Res(String toast, String estado) {
            this.toast = toast;
            this.estado = estado;
        }
    }

    private static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_optimizar);
        Intent run = new Intent(c, OptimizarWidget.class).setAction(ACTION_RUN);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, run,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.widget_root, pi);
        return v;
    }

    private static void setEstado(Context c, String texto, boolean trabajando) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, OptimizarWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews v = views(c);
        v.setTextViewText(R.id.widget_subtitle, texto);
        v.setViewVisibility(R.id.widget_icon, trabajando ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.widget_spinner, trabajando ? View.VISIBLE : View.GONE);
        for (int id : ids) mgr.updateAppWidget(id, v);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        RemoteViews v = views(context);
        for (int id : ids) manager.updateAppWidget(id, v);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (!ACTION_RUN.equals(intent.getAction())) return;
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        final int gen = ++estadoSeq;
        final String sub = app.getString(R.string.widget_sub);
        setEstado(app, app.getString(R.string.widget_state_working), true);
        new Thread(() -> {
            Res res;
            try {
                res = ejecutar(app);
            } catch (Throwable t) {
                Diag.log(app, "widget", "fallo: " + t);
                res = new Res(app.getString(R.string.widget_fail), app.getString(R.string.widget_state_fail));
            }
            final Res r = res;
            main.post(() -> {
                if (gen == estadoSeq) {
                    setEstado(app, r.estado, false);
                    main.postDelayed(() -> {
                        if (gen == estadoSeq) setEstado(app, sub, false);
                    }, 3000);
                }
                Toast.makeText(app, r.toast, Toast.LENGTH_LONG).show();
                pending.finish();
            });
        }, "wrboost-widget").start();
    }

    private static Res ejecutar(Context c) {
        if (!esperarShizuku()) {
            Diag.log(c, "widget", "omitido: Shizuku no listo");
            return new Res(c.getString(R.string.widget_no_shizuku), c.getString(R.string.widget_state_no_shizuku));
        }
        SharedPreferences prefs = c.getSharedPreferences(Cat.PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("applied", false)) {
            Diag.log(c, "widget", "omitido: sin perfil aplicado");
            return new Res(c.getString(R.string.widget_no_profile), c.getString(R.string.widget_state_no_profile));
        }
        String pkg = prefs.getString("lastGame", "");
        if (pkg == null || pkg.isEmpty()) {
            return new Res(c.getString(R.string.widget_no_profile), c.getString(R.string.widget_state_no_profile));
        }
        int preset = prefs.getInt("lastPreset", 60);
        float escala = prefs.getFloat("lastScale", 0.70f);
        DeviceProfile dp = DeviceProfile.load(c);
        if (!Cat.aplicar(c, dp, pkg, preset, escala)) {
            return new Res(c.getString(R.string.widget_apply_fail), c.getString(R.string.widget_state_fail));
        }
        if (PerfilService.soportado(dp)) PerfilService.start(c);

        List<String> pkgs = new ArrayList<>();
        for (Fondo.App a : Fondo.listar(c, pkg)) pkgs.add(a.pkg);
        int n = pkgs.size();
        boolean closed = n == 0 || Fondo.cerrar(pkgs);
        Diag.log(c, "widget", "perfil reaplicado pkg=" + pkg + " preset=" + preset + " cerradas=" + n + " ok=" + closed);
        if (!closed) {
            return new Res(c.getString(R.string.widget_close_fail), c.getString(R.string.widget_state_close_fail));
        }
        return new Res(c.getString(R.string.widget_done, n), c.getString(R.string.widget_state_done, n));
    }

    // Al abrir el proceso desde el widget, Shizuku entrega el binder unos ms despues; esperar antes de rendirse.
    private static boolean esperarShizuku() {
        long deadline = SystemClock.elapsedRealtime() + 3000;
        while (!Sh.ready() && SystemClock.elapsedRealtime() < deadline) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return false;
            }
        }
        return Sh.ready();
    }
}
