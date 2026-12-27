package com.martin.wrboost;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.util.concurrent.atomic.AtomicInteger;

// Game Space de Oplus revierte "cmd game mode custom" al abrir el juego y lo deja en 60 fps;
// este servicio lo reaplica mientras el juego esta en primer plano.
public class PerfilService extends Service {
    private static final String CHANNEL = "wrboost_perfil";
    private static final int NOTIF_ID = 8;
    private static final long PERIOD_MS = 3000;

    private final Object stateLock = new Object();
    private final AtomicInteger runSeq = new AtomicInteger(0);
    private volatile boolean running = false;
    private Thread worker;
    private SharedPreferences prefs;
    private PowerManager power;

    static void start(Context c) {
        try {
            Intent i = new Intent(c, PerfilService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {}
    }

    static void stop(Context c) {
        try {
            c.stopService(new Intent(c, PerfilService.class));
        } catch (Throwable ignored) {}
    }

    static boolean soportado(DeviceProfile dp) {
        return dp != null && "OPLUS".equals(dp.oem) && dp.cmdGame;
    }

    // Si el juego esta en primer plano y perdio el modo custom, lo reaplica con los fps/escala dados.
    static String enforceCmd(String pkg, int preset, float escala) {
        if (pkg == null || !pkg.matches("[A-Za-z0-9_.]+") || preset <= 0 || escala <= 0f) return null;
        String scale = Cat.fmtDownscale(escala);
        return "pidof " + pkg + " >/dev/null 2>&1 || exit 0; "
                + "top=$(dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity); "
                + "case \"$top\" in *" + pkg + "*) ;; *) exit 0;; esac; "
                + "cmd game list-modes " + pkg + " 2>/dev/null | grep -q 'current mode: custom' && exit 0; "
                + "cmd game set --fps " + preset + " --downscale " + scale + " " + pkg + " >/dev/null 2>&1; "
                + "cmd game mode custom " + pkg + " >/dev/null 2>&1; echo REAPLICADO; exit 0";
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences(Cat.PREFS, MODE_PRIVATE);
        power = (PowerManager) getSystemService(Context.POWER_SERVICE);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        synchronized (stateLock) {
            if (!prefs.getBoolean("applied", false)) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            crearCanal();
            try {
                startForeground(NOTIF_ID, buildNotification());
            } catch (Throwable ignored) {}
            if (!running) {
                running = true;
                final int myRun = runSeq.incrementAndGet();
                worker = new Thread(() -> loop(myRun), "wrboost-perfil");
                worker.start();
                Diag.log(this, "perfil", "servicio iniciado");
            }
        }
        return START_STICKY;
    }

    private void loop(int myRun) {
        while (running && runSeq.get() == myRun) {
            try {
                if (!prefs.getBoolean("applied", false)) {
                    synchronized (stateLock) {
                        running = false;
                    }
                    stopSelf();
                    break;
                }
                if (Sh.ready() && (power == null || power.isInteractive())) tick();
            } catch (Throwable ignored) {}
            try {
                Thread.sleep(PERIOD_MS);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void tick() {
        String pkg = prefs.getString("lastGame", "");
        int preset = prefs.getInt("lastPreset", 60);
        float escala = prefs.getFloat("lastScale", Cat.escala(preset));
        String cmd = enforceCmd(pkg, preset, escala);
        if (cmd == null) return;
        Sh.Result r = Sh.exec(cmd, 4000);
        if (r.out.contains("REAPLICADO")) {
            Diag.log(this, "perfil", "reaplicado pkg=" + pkg + " preset=" + preset + " escala=" + Cat.fmtDownscale(escala));
        } else if (r.code == -2) {
            Diag.log(this, "perfil", "timeout al reaplicar pkg=" + pkg);
        }
    }

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL,
                        getString(R.string.perfil_channel), NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(getString(R.string.perfil_notif_title))
                .setContentText(getString(R.string.perfil_notif_text))
                .setContentIntent(pi)
                .setOngoing(true);
        return b.build();
    }

    @Override
    public void onDestroy() {
        synchronized (stateLock) {
            if (running) Diag.log(this, "perfil", "servicio detenido");
            running = false;
            runSeq.incrementAndGet();
        }
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }
}
